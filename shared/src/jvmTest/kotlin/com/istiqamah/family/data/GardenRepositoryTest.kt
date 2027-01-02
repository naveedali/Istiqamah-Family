package com.istiqamah.family.data

import com.istiqamah.family.data.db.ChildEntity
import com.istiqamah.family.data.db.SalahLogEntity
import com.istiqamah.family.domain.AgeBand
import com.istiqamah.family.domain.Avatar
import com.istiqamah.family.domain.HifzRange
import com.istiqamah.family.domain.LessonProgress
import com.istiqamah.family.domain.LoggedBy
import com.istiqamah.family.domain.Prayer
import com.istiqamah.family.domain.QuranMode
import com.istiqamah.family.domain.RangeStage
import com.istiqamah.family.domain.SalahStatus
import com.istiqamah.family.domain.SeerahLibrary
import com.istiqamah.family.domain.Track
import kotlinx.datetime.LocalDate
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull

class GardenRepositoryTest {
    private val child = ChildEntity(
        id = 1, name = "Hassan", avatar = Avatar.TREE, birthYear = 2019, ageBand = AgeBand.SALAH_LEARNER,
        tracks = setOf(Track.SALAH, Track.QURAN, Track.SEERAH), targetPrayers = Prayer.entries.toSet(),
        quranMode = QuranMode.HIFZ, colour = 0, selfLogging = false, sortOrder = 0,
    )
    private val library = SeerahLibrary.parse(SeerahFixtures.JSON)
    private fun log(date: LocalDate, prayer: Prayer, status: SalahStatus = SalahStatus.PRAYED, approved: Boolean = true) =
        SalahLogEntity(childId = 1, date = date, prayer = prayer, status = status, loggedBy = LoggedBy.PARENT, approved = approved, loggedAtEpochMs = 0)

    @Test fun aUnitWithStoriesStillToOpenIsNoGoalButAFinishedOneStays() {
        val progress = listOf(1, 3, 4).map { LessonProgress(it, heardOn = LocalDate(2026, 12, 20)) }
        val state = GardenRepository.build(child, emptyList(), emptyList(), progress, library.opened(1..1))
        assertEquals(listOf("unit:2"), state.plants.map { it.key })
        assertEquals(listOf("unit_2"), state.badges.map { it.id }.filter { it.startsWith("unit_") })
    }

    @Test fun plantsComeFromWholeSurahsAndWholeUnits() {
        val ranges = listOf(
            HifzRange(114, 1, 6, RangeStage.MEMORISED, LocalDate(2026, 12, 12)),
            // An-Naba only half memorised: no plant yet.
            HifzRange(78, 1, 20, RangeStage.MEMORISED, LocalDate(2026, 12, 13)),
            // Al-Falaq in two ranges: the plant grows on the day of the second.
            HifzRange(113, 1, 2, RangeStage.MEMORISED, LocalDate(2026, 12, 14)),
            HifzRange(113, 3, 5, RangeStage.MEMORISED, LocalDate(2026, 12, 18)),
            HifzRange(112, 1, 4, RangeStage.LEARNING),
        )
        val progress = listOf(
            LessonProgress(1, heardOn = LocalDate(2026, 12, 20)),
            LessonProgress(2, heardOn = LocalDate(2027, 1, 3)),
            LessonProgress(3, heardOn = LocalDate(2026, 12, 21)),
        )
        val g = GardenRepository.build(child, emptyList(), ranges, progress, library)
        assertEquals(listOf("An-Nas · memorised 12 Dec", "Al-Falaq · memorised 18 Dec", "Unit 1 · Makkah childhood · completed 3 Jan"), g.plants.map { it.label })
        assertEquals(LocalDate(2026, 12, 12), g.badges.first { it.id == "first_surah" }.earnedOn)
        assertEquals(LocalDate(2026, 12, 20), g.badges.first { it.id == "first_story" }.earnedOn)
        assertEquals(LocalDate(2027, 1, 3), g.badges.first { it.id == "unit_1" }.earnedOn)
        assertNull(g.badges.first { it.id == "unit_2" }.earnedOn)
        assertEquals(8, g.badges.size, "6 badges plus one per unit in this 2-unit library")
    }

    @Test fun onlyApprovedPrayersCountAndMissedNeverReducesFajr() {
        val day = LocalDate(2026, 12, 1)
        val logs = Prayer.entries.map { log(day, it) } +
            log(LocalDate(2026, 12, 2), Prayer.FAJR, approved = false) +
            log(LocalDate(2026, 12, 3), Prayer.FAJR, SalahStatus.MISSED) +
            log(LocalDate(2026, 12, 4), Prayer.FAJR, SalahStatus.PRAYED_LATE)
        val g = GardenRepository.build(child, logs, emptyList(), emptyList(), library)
        assertEquals(day, g.badges.first { it.id == "full_day" }.earnedOn)
        assertEquals("Fajr: 2 of 40 days", g.badges.first { it.id == "fajr_40" }.progress)
    }
}
