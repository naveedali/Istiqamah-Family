package com.istiqamah.family.domain

import com.istiqamah.family.data.GardenSeenStore
import com.istiqamah.family.data.InMemorySettingsStore
import kotlinx.datetime.DatePeriod
import kotlinx.datetime.LocalDate
import kotlinx.datetime.plus
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue

private fun d(m: Int, day: Int, y: Int = 2026) = LocalDate(y, m, day)
private val all = Prayer.entries.toSet()

class GardenTest {
    private val units = mapOf(1 to "Makkah childhood", 2 to "Revelation")

    @Test fun plantsInTheOrderTheyGrew() {
        val plants = Garden.plants(
            surahsDone = mapOf(114 to d(12, 12), 113 to d(12, 20), 112 to d(12, 12)),
            unitsDone = mapOf(2 to d(1, 3, 2027), 1 to d(12, 12)),
        ) { units.getValue(it) }
        assertEquals(listOf("surah:112", "surah:114", "unit:1", "surah:113", "unit:2"), plants.map { it.key })
        assertEquals("An-Nas · memorised 12 Dec", plants[1].label)
        assertEquals("Unit 2 · Revelation · completed 3 Jan", plants.last().label)
        assertEquals(PlantKind.SEERAH_UNIT, plants.last().kind)
        assertEquals(2, plants.last().variant)
    }

    @Test fun placementIsTheSameEveryTimeAndWrapsIntoRows() {
        val plants = Garden.plants((100..114).associateWith { d(12, it - 99) }, emptyMap()) { "" }
        val a = Garden.layout(plants)
        assertEquals(a, Garden.layout(plants))
        assertEquals(listOf(0, 0, 0, 0, 0, 1), a.take(6).map { it.row })
        assertEquals(listOf(0, 1, 2, 3, 4, 0), a.take(6).map { it.column })
        assertEquals(2, a.last().row)
        assertTrue(a.all { it.dx in -0.15f..0.15f && it.dy in -0.1f..0.1f && it.scale in 0.9f..1.1f })
        // A plant keeps its nudge when more plants grow after it.
        assertEquals(a.take(5), Garden.layout(plants.take(5)))
    }

    @Test fun unseenPlantsAreTheNewestOnes() {
        val plants = Garden.plants(mapOf(114 to d(12, 1), 113 to d(12, 2), 112 to d(12, 3)), emptyMap()) { "" }
        assertEquals(listOf("surah:113", "surah:112"), Garden.unseen(plants, seen = 1).map { it.key })
        assertEquals(emptyList(), Garden.unseen(plants, seen = 3))
        assertEquals(3, Garden.unseen(plants, seen = -1).size)
        assertEquals("MashaAllah! A new plant grew in your garden 🌱", Garden.growLine(1))
    }

    @Test fun hashIsStable() {
        assertEquals(Garden.hash("surah:114"), Garden.hash("surah:114"))
        assertTrue(Garden.hash("surah:114") != Garden.hash("surah:113"))
    }
}

class BadgesTest {
    private val seerahUnits = (1..8).map { SeerahUnit(it, "Unit $it") }
    private fun input(
        counted: Map<LocalDate, Set<Prayer>> = emptyMap(),
        targets: Set<Prayer> = all,
        surahs: Map<Int, LocalDate> = emptyMap(),
        firstStory: LocalDate? = null,
        unitsDone: Map<Int, LocalDate> = emptyMap(),
    ) = BadgeInput(Targets(targets), counted, surahs, firstStory, seerahUnits, unitsDone, (1..8).associateWith { 2 to 5 })

    private fun badge(i: BadgeInput, id: String) = Badges.all(i).first { it.id == id }

    @Test fun fourteenBadgesInAFixedOrder() {
        assertEquals(GardenSeenStore.IDS, Badges.all(input()).map { it.id })
    }

    @Test fun firstFullDayOfFivePrayers() {
        val i = input(mapOf(d(12, 1) to all - Prayer.ASR, d(12, 3) to all, d(12, 9) to all))
        assertEquals(d(12, 3), badge(i, "full_day").earnedOn)
        val none = input(mapOf(d(12, 1) to setOf(Prayer.FAJR, Prayer.DHUHR, Prayer.ASR)))
        assertNull(badge(none, "full_day").earnedOn)
        assertEquals("Best day so far: 3 of 5 prayers", badge(none, "full_day").progress)
    }

    @Test fun fortyDaysOfFajrCountsTotalsNotStreaks() {
        // Fajr on every other day: 40 Fajr days take 79 days, with gaps that never reset the count.
        val start = d(1, 1)
        val counted = (0 until 79).associate { start.plus(DatePeriod(days = it)) to (if (it % 2 == 0) setOf(Prayer.FAJR) else setOf(Prayer.DHUHR)) }
        val b = badge(input(counted), "fajr_40")
        assertEquals(start.plus(DatePeriod(days = 78)), b.earnedOn)
        val partial = badge(input(counted.filterKeys { it < d(1, 24) }), "fajr_40")
        assertEquals("Fajr: 12 of 40 days", partial.progress)
        assertFalse(partial.earned)
    }

    @Test fun aMissedFajrNeverReducesTheCount() {
        // Missed prayers aren't in "counted" at all, so adding missed days changes nothing.
        val days = (1..12).associate { d(1, it) to setOf(Prayer.FAJR) }
        val withMissedDays = days + (13..20).associate { d(1, it) to emptySet<Prayer>() }
        assertEquals(badge(input(days), "fajr_40").progress, badge(input(withMissedDays), "fajr_40").progress)
    }

    @Test fun fullLanternWeekWithItsDateAndTimes() {
        // Week of Mon 7 Dec: lit Mon, Tue, Thu, Fri, Sat; the fifth lantern lit on Sat 12 Dec.
        val week1 = listOf(7, 8, 10, 11, 12).associate { d(12, it) to setOf(Prayer.FAJR, Prayer.MAGHRIB) }
        // Week of Mon 14 Dec: only 4. Week of 21 Dec: 5 again.
        val week2 = (14..17).associate { d(12, it) to setOf(Prayer.FAJR, Prayer.MAGHRIB) }
        val week3 = (21..25).associate { d(12, it) to setOf(Prayer.FAJR, Prayer.MAGHRIB) }
        val b = badge(input(week1 + week2 + week3, targets = setOf(Prayer.FAJR, Prayer.MAGHRIB)), "lantern_week")
        assertEquals(d(12, 12), b.earnedOn)
        assertEquals(2, b.times)
        val locked = badge(input(week2, targets = setOf(Prayer.FAJR, Prayer.MAGHRIB)), "lantern_week")
        assertEquals("Best week so far: 4 of 5 lanterns", locked.progress)
        assertEquals(0, locked.times)
    }

    @Test fun juzAmmaNeedsEverySurahFrom78To114() {
        val all37 = (78..114).associateWith { d(11, 1) } + (78 to d(12, 30))
        assertEquals(d(12, 30), badge(input(surahs = all37), "juz_amma").earnedOn)
        val missingOne = all37 - 90
        assertNull(badge(input(surahs = missingOne), "juz_amma").earnedOn)
        assertEquals("36 of 37 surahs of Juz Amma", badge(input(surahs = missingOne), "juz_amma").progress)
    }

    @Test fun firstSurahAndFirstStory() {
        val i = input(surahs = mapOf(114 to d(12, 5), 113 to d(12, 2)), firstStory = d(11, 30))
        assertEquals(d(12, 2), badge(i, "first_surah").earnedOn)
        assertEquals(d(11, 30), badge(i, "first_story").earnedOn)
        assertNull(badge(input(), "first_surah").earnedOn)
    }

    @Test fun oneBadgePerSeerahUnit() {
        val b = Badges.all(input(unitsDone = mapOf(2 to d(1, 3, 2027))))
        assertEquals(d(1, 3, 2027), b.first { it.id == "unit_2" }.earnedOn)
        assertNull(b.first { it.id == "unit_1" }.earnedOn)
        assertEquals("2 of 5 stories heard", b.first { it.id == "unit_1" }.progress)
        assertEquals(8, b.count { it.id.startsWith("unit_") })
    }

    @Test fun unseenBadgesAndRepeatedLanternWeeks() {
        val badges = Badges.all(input(surahs = mapOf(114 to d(12, 1)), firstStory = d(12, 2)))
        assertEquals(listOf("first_surah", "first_story"), Badges.unseen(badges, emptySet(), 0).map { it.id })
        assertEquals(listOf("first_story"), Badges.unseen(badges, setOf("first_surah"), 0).map { it.id })
        val lantern = Badge("lantern_week", "🏅", "Full Lantern Week", d(12, 12), "", times = 2)
        assertEquals(1, Badges.unseen(listOf(lantern), setOf("lantern_week"), lanternWeeksSeen = 1).size)
        assertEquals(0, Badges.unseen(listOf(lantern), setOf("lantern_week"), lanternWeeksSeen = 2).size)
        assertEquals("MashaAllah, Hassan! You earned a new badge.", Badges.celebration("Hassan", badges.first { it.earned }))
    }
}

class GardenSeenStoreTest {
    @Test fun remembersPlantsAndBadgesPerChild() {
        val store = GardenSeenStore(InMemorySettingsStore())
        store.markPlants(1, 3)
        assertEquals(3, store.plants(1))
        assertEquals(0, store.plants(2))
        val earned = listOf(
            Badge("first_surah", "", "", d(12, 1), ""),
            Badge("unit_8", "", "", d(12, 1), ""),
            Badge("lantern_week", "", "", d(12, 1), "", times = 3),
        )
        store.markBadges(1, earned)
        assertEquals(setOf("first_surah", "unit_8", "lantern_week"), store.badgeIds(1))
        assertEquals(3, store.lanternWeeks(1))
        assertEquals(emptySet(), store.badgeIds(2))
    }
}
