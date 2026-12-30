package com.istiqamah.family.data

import androidx.room.immediateTransaction
import androidx.room.useWriterConnection
import com.istiqamah.family.data.db.AppDatabase
import com.istiqamah.family.data.db.ChildEntity
import com.istiqamah.family.data.db.QuranPlanEntity
import com.istiqamah.family.data.db.QuranRangeEntity
import com.istiqamah.family.data.db.QuranSessionEntity
import com.istiqamah.family.domain.Praise
import com.istiqamah.family.domain.QuranMode
import com.istiqamah.family.domain.QuranRules
import com.istiqamah.family.domain.QuranSessionType
import com.istiqamah.family.domain.RangeProposal
import com.istiqamah.family.domain.RangeStage
import com.istiqamah.family.domain.StarRules
import com.istiqamah.family.domain.StarSource
import com.istiqamah.family.domain.Surahs
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.combine
import kotlinx.datetime.LocalDate
import kotlinx.datetime.TimeZone
import kotlinx.datetime.toLocalDateTime
import kotlin.time.Clock

/**
 * The Quran tracker: Qaida lessons, daily reading and hifz with spaced revision.
 * Plans, starting ranges and marking them memorised are parent actions; kid mode only logs practice.
 */
class QuranRepository(
    private val db: AppDatabase,
    private val clock: Clock = Clock.System,
    private val timeZone: () -> TimeZone = { TimeZone.currentSystemDefault() },
    defaults: StarRules = StarRules(),
) {
    private val childDao = db.childDao()
    private val quranDao = db.quranDao()
    private val stars = StarAwarder(db, defaults)

    fun today(): LocalDate = clock.now().toLocalDateTime(timeZone()).date

    // ---- Read models -------------------------------------------------------------------------

    fun journey(childId: Long, date: LocalDate): Flow<QuranJourney?> = combine(
        childDao.observe(childId),
        quranDao.observePlan(childId),
        quranDao.observeRanges(childId),
        quranDao.observeSessionsOn(childId, date),
    ) { child, plan, ranges, sessions ->
        child ?: return@combine null
        QuranJourney(child, plan ?: defaultPlan(child), ranges, sessions, date)
    }

    /** One line per child for the dashboard, such as "Quran: An-Naba 1-15 learning". */
    fun summaries(date: LocalDate): Flow<Map<Long, String>> = combine(
        childDao.observeAll(),
        quranDao.observePlans(),
        quranDao.observeAllRanges(),
        quranDao.observeAllSessionsOn(date),
    ) { kids, plans, ranges, sessions ->
        val planBy = plans.associateBy { it.childId }
        val rangesBy = ranges.groupBy { it.childId }
        val sessionsBy = sessions.groupBy { it.childId }
        kids.associate { child ->
            val journey = QuranJourney(
                child,
                planBy[child.id] ?: defaultPlan(child),
                rangesBy[child.id].orEmpty(),
                sessionsBy[child.id].orEmpty(),
                date,
            )
            child.id to journey.summary
        }
    }

    // ---- Plan (parent) -----------------------------------------------------------------------

    suspend fun setMode(childId: Long, mode: QuranMode) = write {
        val child = requireNotNull(childDao.get(childId)) { "No child $childId" }
        childDao.update(child.copy(quranMode = mode))
        quranDao.upsertPlan(planFor(child).copy(mode = mode))
    }

    suspend fun setDailyGoal(childId: Long, pages: Int) = write {
        require(pages in 1..604) { "Daily goal must be between 1 and 604 pages" }
        quranDao.upsertPlan(planFor(childId).copy(dailyGoal = pages))
    }

    /** Moves a surah on the hifz path one place up (-1) or down (+1). */
    suspend fun movePath(childId: Long, index: Int, by: Int) = write {
        val plan = planFor(childId)
        quranDao.upsertPlan(plan.copy(hifzPath = QuranRules.move(plan.hifzPath, index, by)))
    }

    suspend fun resetPath(childId: Long) = write {
        quranDao.upsertPlan(planFor(childId).copy(hifzPath = QuranRules.DEFAULT_HIFZ_PATH))
    }

    /** Moves Qaida on to the next lesson. No stars: practice already earned them. */
    suspend fun completeQaidaLesson(childId: Long) = write {
        val plan = planFor(childId)
        quranDao.upsertPlan(plan.copy(qaidaLesson = (plan.qaidaLesson + 1).coerceAtMost(QuranRules.QAIDA_LESSONS)))
    }

    /** Saved on today's session for the child's mode; creating it earns nothing until practice is logged. */
    suspend fun saveTeacherNote(childId: Long, note: String) = write {
        val date = today()
        val type = planFor(childId).mode.sessionType
        val existing = quranDao.session(childId, date, type)
        quranDao.upsertSession(
            existing?.copy(teacherNote = note.trim())
                ?: QuranSessionEntity(childId = childId, date = date, type = type, amount = 0, teacherNote = note.trim()),
        )
    }

    // ---- Hifz (parent) -----------------------------------------------------------------------

    suspend fun nextRange(childId: Long): RangeProposal? {
        val plan = planFor(childId)
        return QuranRules.nextRange(plan.hifzPath, quranDao.ranges(childId).map { it.toRule() })
    }

    suspend fun startRange(childId: Long, surah: Int, ayahFrom: Int, ayahTo: Int): Long = write {
        require(QuranRules.isValidRange(surah, ayahFrom, ayahTo)) { "Not a valid range of ${Surahs.name(surah)}" }
        val overlaps = quranDao.ranges(childId).any { it.surah == surah && it.ayahFrom <= ayahTo && ayahFrom <= it.ayahTo }
        require(!overlaps) { "Part of that range has already been started" }
        val path = planFor(childId).hifzPath
        quranDao.insertRange(
            QuranRangeEntity(
                childId = childId,
                surah = surah,
                ayahFrom = ayahFrom,
                ayahTo = ayahTo,
                stage = RangeStage.LEARNING,
                startedOn = today(),
                pathOrder = path.indexOf(surah).takeIf { it >= 0 } ?: path.size,
            ),
        )
    }

    /** +10 once per range. Its first revision is due the next day. */
    suspend fun markMemorised(rangeId: Long): Int = write {
        val range = requireNotNull(quranDao.range(rangeId)) { "No range $rangeId" }
        require(range.stage == RangeStage.LEARNING) { "Already memorised" }
        val date = today()
        quranDao.updateRange(
            range.copy(stage = RangeStage.MEMORISED, memorisedOn = date, nextReview = QuranRules.firstReview(date), reviewStep = 0),
        )
        stars.award(range.childId, date, StarSource.HIFZ_MEMORISED, memorisedSourceId(rangeId), stars.rules().hifzMemorised)
    }

    /**
     * Marks a revision done and schedules the next. It earns +2 when it was due, late or not.
     * A revision done early still moves the schedule on, but earns nothing.
     */
    suspend fun markRevised(rangeId: Long): Int = write {
        val range = requireNotNull(quranDao.range(rangeId)) { "No range $rangeId" }
        require(range.stage == RangeStage.MEMORISED) { "Only memorised ranges are revised" }
        val date = today()
        val due = QuranRules.isDue(range.nextReview, date)
        val (step, next) = QuranRules.afterRevision(range.reviewStep, date)
        quranDao.updateRange(range.copy(reviewStep = step, nextReview = next))
        quranDao.upsertSession(QuranSessionEntity(childId = range.childId, date = date, type = QuranSessionType.REVISION, amount = 1, rangeId = rangeId))
        if (due) {
            stars.award(range.childId, date, StarSource.REVISION, revisionSourceId(rangeId, range.reviewStep), stars.rules().revisionOnTime)
        } else {
            0
        }
    }

    // ---- Sessions (parent or child) ----------------------------------------------------------

    suspend fun logQaidaPractice(childId: Long): LogResult = write {
        logSession(childId, QuranSessionType.QAIDA, amount = planFor(childId).qaidaLesson)
    }

    suspend fun logHifzPractice(childId: Long): LogResult = write {
        val learning = quranDao.ranges(childId).filter { it.stage == RangeStage.LEARNING }.minByOrNull { it.pathOrder }
        logSession(childId, QuranSessionType.HIFZ_PRACTICE, amount = 1, rangeId = learning?.id)
    }

    /** Sets today's pages read. Zero pages takes the session's stars back. */
    suspend fun saveReadingPages(childId: Long, pages: Int): LogResult = write {
        require(pages >= 0) { "Pages can't be negative" }
        logSession(childId, QuranSessionType.READING, amount = pages)
    }

    /** Kid mode's single "Today's learning" row: practice for whatever the child's mode is. */
    suspend fun logKidLearning(childId: Long): LogResult = write {
        val plan = planFor(childId)
        when (plan.mode) {
            QuranMode.QAIDA -> logSession(childId, QuranSessionType.QAIDA, amount = plan.qaidaLesson)
            QuranMode.READING -> {
                val already = quranDao.session(childId, today(), QuranSessionType.READING)?.amount ?: 0
                logSession(childId, QuranSessionType.READING, amount = maxOf(already, plan.dailyGoal))
            }
            QuranMode.HIFZ -> {
                val learning = quranDao.ranges(childId).filter { it.stage == RangeStage.LEARNING }.minByOrNull { it.pathOrder }
                logSession(childId, QuranSessionType.HIFZ_PRACTICE, amount = 1, rangeId = learning?.id)
            }
        }
    }

    /** One session row per type per day; its +2 is keyed by date and type so it can't stack. */
    private suspend fun logSession(childId: Long, type: QuranSessionType, amount: Int, rangeId: Long? = null): LogResult {
        val date = today()
        val existing = quranDao.session(childId, date, type)
        val id = quranDao.upsertSession(
            existing?.copy(amount = amount, rangeId = rangeId ?: existing.rangeId)
                ?: QuranSessionEntity(childId = childId, date = date, type = type, amount = amount, rangeId = rangeId),
        )
        val requested = if (amount > 0) stars.rules().quranSession else 0
        val awarded = stars.award(childId, date, StarSource.QURAN, sessionSourceId(date, type), requested)
        // Logging again the same day keeps the one entry, so it shows no new stars.
        val alreadyEarned = (existing?.amount ?: 0) > 0 && amount > 0
        return LogResult(
            praise = if (amount > 0) Praise.quranLineFor(id.toInt() + type.ordinal) else "Saved. Let's read a little tomorrow, in sha Allah.",
            starsAwarded = if (alreadyEarned) 0 else awarded,
            waitingForApproval = false,
            cappedBy = if (alreadyEarned) 0 else requested - awarded,
            lanternLit = false,
        )
    }

    // ---- Helpers -----------------------------------------------------------------------------

    private suspend fun <T> write(block: suspend () -> T): T =
        db.useWriterConnection { tx -> tx.immediateTransaction { block() } }

    private suspend fun planFor(childId: Long): QuranPlanEntity =
        quranDao.plan(childId) ?: planFor(requireNotNull(childDao.get(childId)) { "No child $childId" })

    /** Children added before version 2 have no plan row yet: one is made from their Quran mode. */
    private suspend fun planFor(child: ChildEntity): QuranPlanEntity =
        quranDao.plan(child.id) ?: defaultPlan(child).also { quranDao.upsertPlan(it) }

    private fun defaultPlan(child: ChildEntity) = QuranPlanEntity(childId = child.id, mode = child.quranMode)

    companion object {
        fun sessionSourceId(date: LocalDate, type: QuranSessionType) = "$date:${type.name}"
        fun memorisedSourceId(rangeId: Long) = "range:$rangeId"
        fun revisionSourceId(rangeId: Long, step: Int) = "range:$rangeId:review:$step"
    }
}

val QuranMode.sessionType: QuranSessionType
    get() = when (this) {
        QuranMode.QAIDA -> QuranSessionType.QAIDA
        QuranMode.READING -> QuranSessionType.READING
        QuranMode.HIFZ -> QuranSessionType.HIFZ_PRACTICE
    }

val QuranMode.label: String
    get() = when (this) {
        QuranMode.QAIDA -> "Qaida"
        QuranMode.READING -> "Reading"
        QuranMode.HIFZ -> "Hifz"
    }

/** A row in "Due today": a range being learnt, or a memorised one due for revision. */
data class DueItem(val range: QuranRangeEntity, val revise: Boolean, val detail: String, val doneToday: Boolean)

/** Everything the Quran journey screen and kid mode need for one child on one day. */
data class QuranJourney(
    val child: ChildEntity,
    val plan: QuranPlanEntity,
    val ranges: List<QuranRangeEntity>,
    val sessions: List<QuranSessionEntity>,
    val date: LocalDate,
) {
    private val rules get() = ranges.map { it.toRule() }

    val mode: QuranMode get() = plan.mode
    val pathSize: Int get() = plan.hifzPath.size
    val memorisedSurahs: Int get() = QuranRules.memorisedSurahs(plan.hifzPath, rules)
    val plantsThisMonth: Int get() = QuranRules.plantsThisMonth(rules, date)
    val isDefaultPath: Boolean get() = plan.hifzPath == QuranRules.DEFAULT_HIFZ_PATH

    val learning: List<QuranRangeEntity> get() = ranges.filter { it.stage == RangeStage.LEARNING }.sortedBy { it.pathOrder }
    val dueRevisions: List<QuranRangeEntity>
        get() = ranges.filter { it.stage == RangeStage.MEMORISED && QuranRules.isDue(it.nextReview, date) }.sortedBy { it.nextReview }

    fun session(type: QuranSessionType): QuranSessionEntity? = sessions.firstOrNull { it.type == type }
    fun practisedToday(type: QuranSessionType): Boolean = (session(type)?.amount ?: 0) > 0

    val teacherNote: String get() = session(mode.sessionType)?.teacherNote.orEmpty()
    val readingPagesToday: Int get() = session(QuranSessionType.READING)?.amount ?: 0
    val nextProposal: RangeProposal? get() = QuranRules.nextRange(plan.hifzPath, rules)

    val dueToday: List<DueItem>
        get() = learning.map {
            DueItem(it, revise = false, detail = "Day ${QuranRules.learningDay(it.startedOn, date)} of learning", doneToday = practisedToday(QuranSessionType.HIFZ_PRACTICE))
        } + dueRevisions.map {
            DueItem(it, revise = true, detail = QuranRules.reviewLabel(it.reviewStep), doneToday = false)
        }

    /** Kid mode's "Today's learning" row: a title, an optional second line, and whether it's done. */
    val kidTask: KidTask?
        get() = when (mode) {
            QuranMode.QAIDA -> KidTask("Practise Qaida lesson ${plan.qaidaLesson}", null, practisedToday(QuranSessionType.QAIDA))
            QuranMode.READING -> KidTask(
                "Read ${plan.dailyGoal} page${if (plan.dailyGoal == 1) "" else "s"} of Quran",
                null,
                readingPagesToday >= plan.dailyGoal,
            )
            QuranMode.HIFZ -> {
                val first = learning.firstOrNull()
                val revise = dueRevisions.firstOrNull()?.let { "Plus revise ${it.label}" }
                when {
                    first != null -> KidTask("Practise ${spoken(first)}", revise, practisedToday(QuranSessionType.HIFZ_PRACTICE))
                    revise != null -> KidTask("Revise ${dueRevisions.first().label}", null, practisedToday(QuranSessionType.HIFZ_PRACTICE))
                    else -> null
                }
            }
        }

    val summary: String
        get() = "Quran: " + when (mode) {
            QuranMode.QAIDA -> "Qaida lesson ${plan.qaidaLesson} of ${QuranRules.QAIDA_LESSONS}"
            QuranMode.READING -> "$readingPagesToday of ${plan.dailyGoal} pages today"
            QuranMode.HIFZ -> learning.firstOrNull()?.let { "${it.label} learning" }
                ?: "$memorisedSurahs of $pathSize surahs memorised"
        }

    private fun spoken(range: QuranRangeEntity): String {
        val s = Surahs.get(range.surah)
        return if (range.ayahFrom == 1 && range.ayahTo == s.ayahCount) s.name else "${s.name} ${range.ayahFrom} to ${range.ayahTo}"
    }
}

data class KidTask(val title: String, val subtitle: String?, val doneToday: Boolean)
