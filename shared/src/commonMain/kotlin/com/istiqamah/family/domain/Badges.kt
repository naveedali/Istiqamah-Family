package com.istiqamah.family.domain

import com.istiqamah.family.i18n.t
import kotlinx.datetime.LocalDate

/**
 * Badges are computed from the logs every time and never stored, so changing a rule never
 * corrupts history. Each earned badge carries the day it was achieved. Nothing compares siblings.
 */
data class Badge(
    val id: String,
    val emoji: String,
    val title: String,
    val earnedOn: LocalDate?,
    /** Gentle progress for a locked badge, such as "Fajr: 12 of 40 days". */
    val progress: String,
    /** How many times it was earned, for badges that can repeat (Full Lantern Week). */
    val times: Int = if (earnedOn != null) 1 else 0,
) {
    val earned: Boolean get() = earnedOn != null
}

/** One child's history, as the badge rules need it. */
data class BadgeInput(
    val targets: Targets,
    /** For each day, the prayers that count (prayed in any way, and approved). Missed prayers simply aren't here. */
    val counted: Map<LocalDate, Set<Prayer>>,
    val surahsDone: Map<Int, LocalDate>,
    val firstStoryHeard: LocalDate?,
    val units: List<SeerahUnit>,
    val unitsDone: Map<Int, LocalDate>,
    /** Stories heard in each unit, and the unit's size, for progress. */
    val unitProgress: Map<Int, Pair<Int, Int>>,
)

object Badges {
    const val FAJR_DAYS = 40
    val JUZ_AMMA = 78..114

    fun all(input: BadgeInput): List<Badge> = listOf(
        firstFullDay(input),
        firstSurah(input),
        firstStory(input),
        fullLanternWeek(input),
        fajrDays(input),
        juzAmma(input),
    ) + input.units.sortedBy { it.number }.map { seerahUnit(input, it) }

    fun firstFullDay(input: BadgeInput): Badge {
        val all = Prayer.entries.toSet()
        val day = input.counted.filterValues { it.containsAll(all) }.keys.minOrNull()
        val best = input.counted.values.maxOfOrNull { it.size } ?: 0
        return Badge("full_day", "☀️", t("All five prayers in one day"), day, t("Best day so far: {0} of 5 prayers", best))
    }

    fun firstSurah(input: BadgeInput) = Badge(
        "first_surah", "🌸", t("First surah memorised"), input.surahsDone.values.minOrNull(),
        t("Memorise your first surah to grow your first flower"),
    )

    fun firstStory(input: BadgeInput) = Badge(
        "first_story", "🌙", t("First Seerah story heard"), input.firstStoryHeard,
        t("Listen to your first story of the Prophet ﷺ"),
    )

    /**
     * Five lit lanterns in a Monday-to-Sunday week. Earned on the day the fifth lantern lit in
     * the first such week; [Badge.times] counts every such week.
     */
    fun fullLanternWeek(input: BadgeInput): Badge {
        val litDays = input.counted.filter { (day, prayers) -> Lanterns.isLit(input.targets.on(day), prayers) }.keys.sorted()
        // litDays is sorted, so the weeks come out in order too.
        val weeks = litDays.groupBy { Lanterns.weekOf(it).first() }
        val full = weeks.filterValues { Lanterns.isFullLanternWeek(it.size) }
        val first = full.values.firstOrNull()?.get(Lanterns.FULL_WEEK_DAYS - 1)
        val best = weeks.values.maxOfOrNull { it.size } ?: 0
        return Badge("lantern_week", "🏅", t("Full Lantern Week"), first, t("Best week so far: {0} of {1} lanterns", best, Lanterns.FULL_WEEK_DAYS), times = full.size)
    }

    /** A total, not a streak: a missed or unlogged Fajr never takes a day away. */
    fun fajrDays(input: BadgeInput): Badge {
        val days = input.counted.filterValues { Prayer.FAJR in it }.keys.sorted()
        return Badge(
            "fajr_40", "🌅", t("40 days of Fajr"), days.getOrNull(FAJR_DAYS - 1),
            t("Fajr: {0} of {1} days", minOf(days.size, FAJR_DAYS), FAJR_DAYS),
        )
    }

    fun juzAmma(input: BadgeInput): Badge {
        val done = JUZ_AMMA.mapNotNull { input.surahsDone[it] }
        val total = JUZ_AMMA.count()
        return Badge(
            "juz_amma", "📖", t("Juz Amma complete"), if (done.size == total) done.max() else null,
            t("{0} of {1} surahs of Juz Amma", done.size, total),
        )
    }

    fun seerahUnit(input: BadgeInput, unit: SeerahUnit): Badge {
        val (heard, size) = input.unitProgress[unit.number] ?: (0 to 0)
        return Badge(
            "unit_${unit.number}", "🌳", t("Seerah unit {0}: {1}", unit.number, unit.title), input.unitsDone[unit.number],
            t("{0} of {1} stories heard", heard, size),
        )
    }

    /** Badges to celebrate: earned, and not yet shown. A Full Lantern Week is celebrated each new time. */
    fun unseen(badges: List<Badge>, seenIds: Set<String>, lanternWeeksSeen: Int): List<Badge> = badges.filter { b ->
        b.earned && (if (b.id == "lantern_week") b.times > lanternWeeksSeen else b.id !in seenIds)
    }

    /** Praise first, then the badge. */
    fun celebration(name: String, badge: Badge): String =
        if (badge.id == "lantern_week" && badge.times > 1) t("MashaAllah, {0}! Another Full Lantern Week. That's {1}!", name, badge.times)
        else t("MashaAllah, {0}! You earned a new badge.", name)
}
