package com.istiqamah.family.data

import androidx.room.immediateTransaction
import androidx.room.useWriterConnection
import com.istiqamah.family.data.db.AppDatabase
import com.istiqamah.family.data.db.SeerahProgressEntity
import com.istiqamah.family.domain.LessonProgress
import com.istiqamah.family.domain.Praise
import com.istiqamah.family.domain.SeerahLesson
import com.istiqamah.family.domain.SeerahLibrary
import com.istiqamah.family.domain.SeerahRules
import com.istiqamah.family.domain.SeerahStep
import com.istiqamah.family.domain.StarRules
import com.istiqamah.family.i18n.AppLanguage
import com.istiqamah.family.i18n.Language
import com.istiqamah.family.i18n.t
import com.istiqamah.family.resources.Res
import kotlin.time.Clock
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.datetime.LocalDate
import kotlinx.datetime.TimeZone
import kotlinx.datetime.toLocalDateTime

/** Loads the bundled lessons once per language. A teacher\'s reviewed file can replace en.json or ur.json without code changes. */
class SeerahContent(
    /** The stories that can be opened; null for all of them. */
    private val open: IntRange? = null,
    private val load: suspend (Language) -> String = { Res.readBytes(path(it)).decodeToString() },
) {
    private val mutex = Mutex()
    private val cached = mutableMapOf<Language, SeerahLibrary>()

    /** Changing the language only changes the words: ids, order and Arabic are the same in every file. */
    suspend fun library(language: Language = AppLanguage.current): SeerahLibrary = mutex.withLock {
        cached.getOrPut(language) { SeerahLibrary.parse(load(language)).let { if (open == null) it else it.opened(open) } }
    }

    /** The library in the app's language, again each time that changes. */
    val libraryFlow: Flow<SeerahLibrary> = AppLanguage.changes.map { library(it) }

    companion object {
        fun path(language: Language) = "files/seerah/${language.code}.json"
    }
}

/**
 * Seerah stories: a child hears a lesson, answers its questions and does its activity.
 * Each step earns stars once. Only a parent (behind the PIN) can undo a step.
 */
class SeerahRepository(
    private val db: AppDatabase,
    private val content: SeerahContent = SeerahContent(),
    private val clock: Clock = Clock.System,
    private val timeZone: () -> TimeZone = { TimeZone.currentSystemDefault() },
    defaults: StarRules = StarRules(),
) {
    private val childDao = db.childDao()
    private val seerahDao = db.seerahDao()
    private val stars = StarAwarder(db, defaults)

    fun today(): LocalDate = clock.now().toLocalDateTime(timeZone()).date

    suspend fun library(): SeerahLibrary = content.library()

    private val libraryFlow: Flow<SeerahLibrary> = content.libraryFlow

    /** Everything the library, lesson and kid screens need for one child. */
    fun journey(childId: Long, date: LocalDate): Flow<SeerahJourney?> =
        combine(childDao.observe(childId), seerahDao.observeProgress(childId), libraryFlow) { child, rows, library ->
            child ?: return@combine null
            SeerahJourney(child.name, library, rows.map { it.toRule() }, date)
        }

    /** One line per child for the dashboard, such as "Seerah: Revelation, lesson 8". */
    fun summaries(): Flow<Map<Long, String>> =
        combine(childDao.observeAll(), seerahDao.observeAllProgress(), libraryFlow) { kids, rows, library ->
            val byChild = rows.groupBy { it.childId }
            kids.associate { child ->
                val next = SeerahRules.nextLesson(library, byChild[child.id].orEmpty().map { it.toRule() })
                child.id to (
                    next?.let { t("Seerah: {0}, lesson {1}", library.unit(it.unit).title, it.order) }
                        ?: t("Seerah: all {0} lessons heard", library.lessons.size)
                    )
            }
        }

    /** Garden plants from Seerah this month: units whose last lesson was heard this month. */
    fun unitsCompletedThisMonth(childId: Long, date: LocalDate): Flow<Int> =
        combine(seerahDao.observeProgress(childId), libraryFlow) { rows, library ->
            SeerahRules.unitsCompletedInMonth(library, rows.map { it.toRule() }, date)
        }

    /** Ticks a step. Ticking a done step again changes nothing and shows no new stars. */
    suspend fun markStep(childId: Long, lessonId: Int, step: SeerahStep): LogResult {
        content.library().lesson(lessonId) // fails for an unknown lesson
        return db.useWriterConnection { tx ->
            tx.immediateTransaction {
                requireNotNull(childDao.get(childId)) { "No child $childId" }
                val date = today()
                val row = seerahDao.progress(childId, lessonId) ?: SeerahProgressEntity(childId, lessonId)
                if (row.toRule().isDone(step)) {
                    LogResult(Praise.storyLineFor(lessonId + step.ordinal), 0, waitingForApproval = false, cappedBy = 0, lanternLit = false)
                } else {
                    seerahDao.upsert(row.with(step, date))
                    val requested = SeerahRules.starsFor(step, stars.rules())
                    val awarded = stars.award(childId, date, SeerahRules.source(step), SeerahRules.sourceId(lessonId, step), requested)
                    LogResult(Praise.storyLineFor(lessonId + step.ordinal), awarded, waitingForApproval = false, cappedBy = requested - awarded, lanternLit = false)
                }
            }
        }
    }

    /** Parent-only correction for a step ticked by mistake: the step and its stars are removed. */
    suspend fun undoStep(childId: Long, lessonId: Int, step: SeerahStep) {
        db.useWriterConnection { tx ->
            tx.immediateTransaction {
                val row = seerahDao.progress(childId, lessonId) ?: return@immediateTransaction
                seerahDao.upsert(row.with(step, null))
                stars.remove(childId, SeerahRules.source(step), SeerahRules.sourceId(lessonId, step))
            }
        }
    }

    private fun SeerahProgressEntity.with(step: SeerahStep, date: LocalDate?) = when (step) {
        SeerahStep.HEARD -> copy(heardOn = date)
        SeerahStep.ANSWERED -> copy(answeredOn = date)
        SeerahStep.ACTIVITY -> copy(activityOn = date)
    }
}

data class SeerahJourney(
    val childName: String,
    val library: SeerahLibrary,
    /** Also holds stories that aren't open now, such as ones from a restored backup. They still count for the garden. */
    private val allProgress: List<LessonProgress>,
    val date: LocalDate,
) {
    val progress: List<LessonProgress> = library.lessons.map { it.id }.toSet().let { open -> allProgress.filter { it.lessonId in open } }
    private val byLesson = progress.associateBy { it.lessonId }

    fun progressFor(lessonId: Int): LessonProgress = byLesson[lessonId] ?: LessonProgress(lessonId)

    val nextLesson: SeerahLesson? get() = SeerahRules.nextLesson(library, progress)
    val heardCount: Int get() = progress.count { it.heardOn != null }
    val completedUnits: Int get() = SeerahRules.completedUnits(library, allProgress)
    val unitsCompletedThisMonth: Int get() = SeerahRules.unitsCompletedInMonth(library, allProgress, date)

    fun heardIn(unit: Int): Int = SeerahRules.heardIn(library, unit, progress)

    /** Kid mode's story row: today's heard lesson (done), else the next one. */
    val kidStory: KidTask?
        get() {
            val heardToday = progress.filter { it.heardOn == date }.maxByOrNull { it.lessonId }
            if (heardToday != null) return KidTask(t("Story: {0}", library.lesson(heardToday.lessonId).title), t("Heard tonight, MashaAllah"), doneToday = true)
            val next = nextLesson ?: return null
            return KidTask(t("Story: {0}", next.title), t("Listen tonight with Baba or Mama"), doneToday = false)
        }

    /** The lesson kid mode opens: the one heard today, else the next. */
    val kidLessonId: Int?
        get() = progress.filter { it.heardOn == date }.maxByOrNull { it.lessonId }?.lessonId ?: nextLesson?.id
}
