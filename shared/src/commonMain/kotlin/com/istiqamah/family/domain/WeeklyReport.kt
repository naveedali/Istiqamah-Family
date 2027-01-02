package com.istiqamah.family.domain

import com.istiqamah.family.i18n.plural
import com.istiqamah.family.i18n.t
import kotlinx.datetime.DatePeriod
import kotlinx.datetime.DayOfWeek
import kotlinx.datetime.LocalDate
import kotlinx.datetime.LocalDateTime
import kotlinx.datetime.daysUntil
import kotlinx.datetime.minus
import kotlinx.datetime.plus

/** A Monday-to-Sunday week, as the lanterns count it. */
data class ReportWeek(val start: LocalDate) {
    init {
        require(start.dayOfWeek == DayOfWeek.MONDAY) { "A report week starts on Monday" }
    }

    val end: LocalDate get() = start.plus(DatePeriod(days = 6))
    val days: List<LocalDate> get() = (0 until 7).map { start.plus(DatePeriod(days = it)) }

    fun contains(date: LocalDate): Boolean = date in start..end

    /** "Week of 21–27 Dec", or "Week of 28 Dec – 3 Jan" across months. */
    val title: String
        get() = if (start.month == end.month) {
            t("Week of {0}–{1} {2}", start.day, end.day, monthName(end))
        } else {
            t("Week of {0} {1} – {2} {3}", start.day, monthName(start), end.day, monthName(end))
        }

    /** Days of this week that have begun by [today]: 7 for past weeks. */
    fun daysSoFar(today: LocalDate): Int = (start.daysUntil(today) + 1).coerceIn(0, 7)

    fun previous(): ReportWeek = ReportWeek(start.minus(DatePeriod(days = 7)))
    fun next(): ReportWeek = ReportWeek(start.plus(DatePeriod(days = 7)))

    /** No future weeks. */
    fun hasNext(today: LocalDate): Boolean = next().start <= today

    companion object {
        fun of(date: LocalDate): ReportWeek = ReportWeek(Lanterns.weekOf(date).first())

        /** 0 is this week, -1 last week, and so on. */
        fun offset(today: LocalDate, weeksBack: Int): ReportWeek =
            ReportWeek(of(today).start.minus(DatePeriod(days = 7 * weeksBack.coerceAtLeast(0))))
    }
}

/** One dot in the week's Salah grid. Missed is private: shown only when the parent asks. */
enum class PrayerDot { PRAYED, WITH_FAMILY, LATE, NOT_LOGGED, MISSED }

object PrayerDots {
    /**
     * Only approved logs count. A missed prayer reads as "not logged" unless [showMissed]:
     * the default view, and anything a child could see, never singles it out.
     */
    fun dot(status: SalahStatus?, approved: Boolean, showMissed: Boolean = false): PrayerDot = when {
        status == null || !approved -> PrayerDot.NOT_LOGGED
        status == SalahStatus.PRAYED -> PrayerDot.PRAYED
        status == SalahStatus.PRAYED_WITH_FAMILY -> PrayerDot.WITH_FAMILY
        status == SalahStatus.PRAYED_LATE -> PrayerDot.LATE
        showMissed -> PrayerDot.MISSED
        else -> PrayerDot.NOT_LOGGED
    }

    val PrayerDot.counts: Boolean get() = this == PrayerDot.PRAYED || this == PrayerDot.WITH_FAMILY || this == PrayerDot.LATE
}

/** Everything the focus rules need about one child's week, without any database types. */
data class FocusInput(
    val name: String,
    val tracks: Set<Track>,
    val targetPrayers: Set<Prayer>,
    /** Days of the week that have begun (7 for a past week). */
    val daysSoFar: Int,
    /** For each target prayer, on how many days it counted. */
    val prayerDays: Map<Prayer, Int>,
    val overdueRevisions: Int,
    /** Days since the last Quran session up to the end of the week (or today); null if never. */
    val daysSinceQuran: Int?,
    val storiesHeard: Int,
    val fullLanternWeek: Boolean,
    /** False when the child has heard every story that is open, so there is no new one to suggest. */
    val storiesLeft: Boolean = true,
)

enum class FocusKind { PRAYER, REVISION, QURAN_GAP, SEERAH, PRAISE }

data class Focus(val kind: FocusKind, val text: String)

/**
 * One gentle suggestion per child per week: the first rule that applies, in this order.
 * Never compares siblings.
 */
object WeeklyFocus {
    /** A target prayer counted on this many days or fewer, out of 7, needs a nudge. */
    const val PRAYER_DAYS_THRESHOLD = 3
    const val QURAN_GAP_DAYS = 4

    fun pick(input: FocusInput): Focus =
        prayer(input) ?: revision(input) ?: quranGap(input) ?: seerah(input) ?: praise(input)

    /** Missed 4 days or more of one target prayer: the one with fewest days, Fajr first on a tie. */
    fun prayer(input: FocusInput): Focus? {
        if (Track.SALAH !in input.tracks || input.daysSoFar < 7 - PRAYER_DAYS_THRESHOLD) return null
        val allowedMissing = 7 - PRAYER_DAYS_THRESHOLD
        val weakest = input.targetPrayers.sortedBy { it.ordinal }
            .map { it to (input.prayerDays[it] ?: 0) }
            .filter { (_, days) -> input.daysSoFar - days >= allowedMissing }
            .minByOrNull { (_, days) -> days } ?: return null
        val (prayer, days) = weakest
        return Focus(
            FocusKind.PRAYER,
            t("{0} was logged {1} of {2} days. Try praying {0} together this week.", prayer.displayName, days, input.daysSoFar),
        )
    }

    fun revision(input: FocusInput): Focus? {
        if (Track.QURAN !in input.tracks || input.overdueRevisions <= 0) return null
        val n = input.overdueRevisions
        return Focus(
            FocusKind.REVISION,
            plural(
                n,
                "{0} revision is overdue. A short revision together each day keeps what {1} has memorised strong.",
                "{0} revisions are overdue. A short revision together each day keeps what {1} has memorised strong.",
                input.name,
            ),
        )
    }

    fun quranGap(input: FocusInput): Focus? {
        if (Track.QURAN !in input.tracks) return null
        val gap = input.daysSinceQuran
        return when {
            gap == null -> Focus(FocusKind.QURAN_GAP, t("No Quran practice logged yet. Even a few minutes together each day is a beautiful start."))
            gap >= QURAN_GAP_DAYS -> Focus(FocusKind.QURAN_GAP, t("No Quran practice for {0} days. Even a few minutes a day helps it stay in the heart.", gap))
            else -> null
        }
    }

    fun seerah(input: FocusInput): Focus? {
        if (Track.SEERAH !in input.tracks || input.storiesHeard > 0 || !input.storiesLeft) return null
        return Focus(FocusKind.SEERAH, t("No Seerah story this week. Try one at bedtime together."))
    }

    fun praise(input: FocusInput): Focus = Focus(
        FocusKind.PRAISE,
        if (input.fullLanternWeek) t("A Full Lantern Week, MashaAllah! Tell {0} how proud you are.", input.name)
        else t("A steady week, MashaAllah. Keep encouraging {0} with warm praise.", input.name),
    )
}

/** When the dashboard offers the report: Sunday evening, and all of Monday for last week's. */
object ReportReminder {
    const val SUNDAY_FROM_HOUR = 18

    /** Weeks back to open (0 this week, 1 last week), or null when no card shows. */
    fun weeksBack(now: LocalDateTime): Int? = when {
        now.dayOfWeek == DayOfWeek.SUNDAY && now.hour >= SUNDAY_FROM_HOUR -> 0
        now.dayOfWeek == DayOfWeek.MONDAY -> 1
        else -> null
    }

    fun title(weeksBack: Int): String = if (weeksBack == 0) t("This week's report is ready") else t("Last week's report")
}
