package com.istiqamah.family.data

import com.istiqamah.family.data.db.AppDatabase
import com.istiqamah.family.data.db.ChildEntity
import com.istiqamah.family.data.db.SalahLogEntity
import com.istiqamah.family.domain.Focus
import com.istiqamah.family.domain.FocusInput
import com.istiqamah.family.domain.Lanterns
import com.istiqamah.family.domain.Prayer
import com.istiqamah.family.domain.PrayerDot
import com.istiqamah.family.domain.PrayerDots
import com.istiqamah.family.domain.PrayerDots.counts
import com.istiqamah.family.domain.QuranSessionType
import com.istiqamah.family.domain.RangeStage
import com.istiqamah.family.domain.ReportWeek
import com.istiqamah.family.domain.SalahStatus
import com.istiqamah.family.domain.SeerahRules
import com.istiqamah.family.domain.Targets
import com.istiqamah.family.domain.WeeklyFocus
import com.istiqamah.family.i18n.plural
import kotlin.time.Clock
import kotlinx.datetime.LocalDate
import kotlinx.datetime.LocalDateTime
import kotlinx.datetime.TimeZone
import kotlinx.datetime.daysUntil
import kotlinx.datetime.toLocalDateTime

/**
 * The parent's weekly report, computed from the existing tables. One query per table for the
 * whole family, so it stays quick with six children. Children keep their usual order; nobody
 * is ranked.
 */
class ReportRepository(
    private val db: AppDatabase,
    private val clock: Clock = Clock.System,
    private val timeZone: () -> TimeZone = { TimeZone.currentSystemDefault() },
    private val stories: SeerahContent = SeerahContent(),
) {
    fun now(): LocalDateTime = clock.now().toLocalDateTime(timeZone())
    fun today(): LocalDate = now().date

    suspend fun week(week: ReportWeek): WeeklyReport {
        val today = today()
        val from = week.start
        val to = week.end
        val children = db.childDao().getAll()
        val logs = db.salahLogDao().between(from, to).groupBy { it.childId }
        val ledger = db.starLedgerDao().between(from, to).groupBy { it.childId }
        val balances = db.starLedgerDao().balancesUpTo(to).associate { it.childId to it.balance }
        val sessions = db.quranDao().sessionsBetween(from, to).groupBy { it.childId }
        val lastQuran = db.quranDao().lastSessionDates(minOf(to, today)).associate { it.childId to it.date }
        val ranges = db.quranDao().allRanges().groupBy { it.childId }
        val seerah = db.seerahDao().allProgress().groupBy { it.childId }
        val deeds = db.goodDeedDao().logsBetween(from, to).groupingBy { it.childId }.eachCount()
        val duas = db.duaDao().allProgress().filter { it.memorisedOn?.let(week::contains) == true }.groupingBy { it.childId }.eachCount()
        val salahSteps = db.salahLearningDao().allProgress().filter { it.learntOn?.let(week::contains) == true }.groupingBy { it.childId }.eachCount()
        val quizzes = db.quizDao().doneBetween(from, to).groupingBy { it.childId }.eachCount()
        val pastTargets = db.backupDao().pastTargets().groupBy { it.childId }
        val daysSoFar = week.daysSoFar(today)
        val lookFrom = minOf(to, today)
        val library = stories.library()

        val reports = children.map { child ->
            val childLogs = logs[child.id].orEmpty()
            val grid = SalahGrid(week.days, childLogs)
            val targets = child.targets(pastTargets[child.id].orEmpty())
            val litDays = week.days.map { day -> Lanterns.isLit(targets.on(day), grid.counted(day)) }
            val childSessions = sessions[child.id].orEmpty().filter { it.amount > 0 }
            val childRanges = ranges[child.id].orEmpty()
            val memorised = childRanges.filter { it.stage == RangeStage.MEMORISED }
            val childSeerah = seerah[child.id].orEmpty()
            val entries = ledger[child.id].orEmpty()
            val quran = QuranWeek(
                sessions = childSessions.size,
                readingPages = childSessions.filter { it.type == QuranSessionType.READING }.sumOf { it.amount },
                qaidaDays = childSessions.count { it.type == QuranSessionType.QAIDA },
                hifzDays = childSessions.count { it.type == QuranSessionType.HIFZ_PRACTICE },
                revisionsDone = childSessions.count { it.type == QuranSessionType.REVISION },
                memorisedThisWeek = memorised.filter { it.memorisedOn?.let(week::contains) == true }.map { it.label },
                dueNow = memorised.count { r -> r.nextReview?.let { it == today } == true },
                overdueNow = memorised.count { r -> r.nextReview?.let { it < today } == true },
            )
            val seerahWeek = SeerahWeek(
                heard = childSeerah.count { it.heardOn?.let(week::contains) == true },
                answered = childSeerah.count { it.answeredOn?.let(week::contains) == true },
                activities = childSeerah.count { it.activityOn?.let(week::contains) == true },
                quizzes = quizzes[child.id] ?: 0,
            )
            val stars = StarsWeek(
                earned = entries.filter { it.stars > 0 }.sumOf { it.stars },
                spent = -entries.filter { it.stars < 0 }.sumOf { it.stars },
                balance = balances[child.id] ?: 0,
            )
            val prayerDays = Prayer.entries.associateWith { p -> week.days.count { day -> p in grid.counted(day) } }
            val full = Lanterns.isFullLanternWeek(litDays.count { it })
            ChildWeek(
                child = child,
                days = week.days,
                targets = targets,
                lanterns = litDays,
                grid = grid,
                prayerDays = prayerDays,
                quran = quran,
                seerah = seerahWeek,
                goodDeeds = GoodDeedsWeek(done = deeds[child.id] ?: 0, duasMemorised = duas[child.id] ?: 0),
                salahStepsLearnt = salahSteps[child.id] ?: 0,
                stars = stars,
                focus = WeeklyFocus.pick(
                    FocusInput(
                        name = child.name,
                        tracks = child.tracks,
                        targetPrayers = child.targetPrayers,
                        daysSoFar = daysSoFar,
                        prayerDays = prayerDays.filterKeys { it in child.targetPrayers },
                        overdueRevisions = quran.overdueNow,
                        daysSinceQuran = lastQuran[child.id]?.daysUntil(lookFrom),
                        storiesHeard = seerahWeek.heard,
                        storiesLeft = SeerahRules.nextLesson(library, childSeerah.map { it.toRule() }) != null,
                        fullLanternWeek = full,
                    ),
                ),
            )
        }
        return WeeklyReport(week, daysSoFar, reports)
    }
}

/** The week's prayers for one child, day by day. */
class SalahGrid(private val days: List<LocalDate>, logs: List<SalahLogEntity>) {
    private val byDay: Map<Pair<LocalDate, Prayer>, SalahLogEntity> = logs.associateBy { it.date to it.prayer }

    fun dot(day: LocalDate, prayer: Prayer, showMissed: Boolean = false): PrayerDot {
        val log = byDay[day to prayer]
        return PrayerDots.dot(log?.status, log?.approved == true, showMissed)
    }

    fun counted(day: LocalDate): Set<Prayer> = Prayer.entries.filter { dot(day, it).counts }.toSet()

    /** Missed prayers this week; shown only when the parent reveals them. */
    fun missedCount(): Int = byDay.values.count { it.approved && it.status == SalahStatus.MISSED }

    fun count(dot: PrayerDot): Int = days.sumOf { d -> Prayer.entries.count { p -> dot(d, p) == dot } }
}

data class QuranWeek(
    val sessions: Int,
    val readingPages: Int,
    val qaidaDays: Int,
    val hifzDays: Int,
    val revisionsDone: Int,
    val memorisedThisWeek: List<String>,
    val dueNow: Int,
    val overdueNow: Int,
)

data class SeerahWeek(val heard: Int, val answered: Int, val activities: Int, val quizzes: Int)
data class GoodDeedsWeek(val done: Int, val duasMemorised: Int)
data class StarsWeek(val earned: Int, val spent: Int, val balance: Int)

data class ChildWeek(
    val child: ChildEntity,
    val days: List<LocalDate>,
    val targets: Targets,
    val lanterns: List<Boolean>,
    val grid: SalahGrid,
    val prayerDays: Map<Prayer, Int>,
    val quran: QuranWeek,
    val seerah: SeerahWeek,
    val goodDeeds: GoodDeedsWeek,
    /** Steps of learning to pray that were learnt this week. */
    val salahStepsLearnt: Int,
    val stars: StarsWeek,
    val focus: Focus,
) {
    val litDays: Int get() = lanterns.count { it }
    val fullLanternWeek: Boolean get() = Lanterns.isFullLanternWeek(litDays)

    /** Target prayers that counted this week, out of the target prayers so far. */
    fun targetPrayersCounted(daysSoFar: Int): Pair<Int, Int> =
        days.sumOf { d -> targets.on(d).count { it in grid.counted(d) } } to days.take(daysSoFar).sumOf { targets.on(it).size }
}

data class WeeklyReport(val week: ReportWeek, val daysSoFar: Int, val children: List<ChildWeek>) {
    /** "3 children · 14 lanterns lit": the family together, never a ranking. */
    val familyLine: String
        get() {
            val n = children.size
            val lit = children.sumOf { it.litDays }
            return plural(n, "{0} child", "{0} children") + " · " + plural(lit, "{0} lantern lit", "{0} lanterns lit")
        }
}
