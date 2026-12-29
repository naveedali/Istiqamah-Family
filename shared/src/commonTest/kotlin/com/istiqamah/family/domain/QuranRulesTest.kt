package com.istiqamah.family.domain

import kotlinx.datetime.LocalDate
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue

class QuranRulesTest {
    private val day = LocalDate(2026, 12, 20)

    @Test fun surahDataCoversTheWholeQuran() {
        assertEquals(114, Surahs.all.size)
        assertEquals(6236, Surahs.all.sumOf { it.ayahCount })
        assertEquals("Al-Fatiha", Surahs.name(1))
        assertEquals("An-Naba", Surahs.name(78))
        assertEquals("An-Nas", Surahs.name(114))
        assertEquals(286, Surahs.get(2).ayahCount)
    }

    @Test fun defaultPathIsFatihaThenJuzAmmaFromAnNas() {
        val path = QuranRules.DEFAULT_HIFZ_PATH
        assertEquals(38, path.size)
        assertEquals(listOf(1, 114, 113, 112), path.take(4))
        assertEquals(78, path.last())
    }

    @Test fun shortSurahsAreLearntWhole() {
        val first = QuranRules.nextRange(QuranRules.DEFAULT_HIFZ_PATH, emptyList())
        assertEquals(RangeProposal(1, 1, 7, 0), first)

        val afterFatiha = QuranRules.nextRange(QuranRules.DEFAULT_HIFZ_PATH, listOf(HifzRange(1, 1, 7, RangeStage.LEARNING)))
        assertEquals(RangeProposal(114, 1, 6, 1), afterFatiha, "a started surah is skipped, even if not yet memorised")
    }

    @Test fun longSurahsAreLearntInChunksOfFifteen() {
        val path = listOf(78) // An-Naba, 40 ayahs
        assertEquals(RangeProposal(78, 1, 15, 0), QuranRules.nextRange(path, emptyList()))
        val done = listOf(HifzRange(78, 1, 15, RangeStage.MEMORISED, day))
        assertEquals(RangeProposal(78, 16, 30, 0), QuranRules.nextRange(path, done))
        val more = done + HifzRange(78, 16, 30, RangeStage.LEARNING)
        assertEquals(RangeProposal(78, 31, 40, 0), QuranRules.nextRange(path, more))
        assertNull(QuranRules.nextRange(path, more + HifzRange(78, 31, 40, RangeStage.LEARNING)))
    }

    @Test fun aChunkStopsAtTheNextStartedAyah() {
        // An-Nazi'at (46 ayahs) with 1-5 and 10-20 already started: the gap is 6-9.
        val ranges = listOf(HifzRange(79, 1, 5, RangeStage.LEARNING), HifzRange(79, 10, 20, RangeStage.LEARNING))
        assertEquals(RangeProposal(79, 6, 9, 0), QuranRules.nextRange(listOf(79), ranges))
    }

    @Test fun twentyAyahsIsStillWhole() {
        assertEquals(RangeProposal(90, 1, 20, 0), QuranRules.nextRange(listOf(90), emptyList())) // Al-Balad
        assertEquals(RangeProposal(92, 1, 15, 0), QuranRules.nextRange(listOf(92), emptyList())) // Al-Layl, 21
    }

    @Test fun revisionScheduleIsOneThreeSevenFourteenThirtyThenMonthly() {
        assertEquals(LocalDate(2026, 12, 21), QuranRules.firstReview(day))
        val expected = listOf(3, 7, 14, 30, 30, 30)
        expected.forEachIndexed { i, days ->
            val (step, next) = QuranRules.afterRevision(i, day)
            assertEquals(i + 1, step)
            assertEquals(days, (next.toEpochDays() - day.toEpochDays()).toInt(), "after revision ${i + 1}")
        }
    }

    @Test fun lateRevisionCountsFromTheDayItWasDone() {
        val late = LocalDate(2027, 1, 10)
        assertTrue(QuranRules.isDue(LocalDate(2026, 12, 21), late))
        val (_, next) = QuranRules.afterRevision(0, late)
        assertEquals(LocalDate(2027, 1, 13), next)
    }

    @Test fun dueMeansTodayOrEarlier() {
        assertTrue(QuranRules.isDue(day, day))
        assertFalse(QuranRules.isDue(LocalDate(2026, 12, 21), day))
        assertFalse(QuranRules.isDue(null, day))
    }

    @Test fun surahIsMemorisedOnlyWhenEveryAyahIs() {
        val half = listOf(HifzRange(78, 1, 20, RangeStage.MEMORISED, day))
        assertFalse(QuranRules.isSurahMemorised(78, half))
        val learning = half + HifzRange(78, 21, 40, RangeStage.LEARNING)
        assertFalse(QuranRules.isSurahMemorised(78, learning))
        val whole = half + HifzRange(78, 21, 40, RangeStage.MEMORISED, LocalDate(2026, 12, 28))
        assertTrue(QuranRules.isSurahMemorised(78, whole))
        assertEquals(LocalDate(2026, 12, 28), QuranRules.completedOn(78, whole))
    }

    @Test fun gardenCountsSurahsCompletedThisMonth() {
        val ranges = listOf(
            HifzRange(114, 1, 6, RangeStage.MEMORISED, LocalDate(2026, 12, 3)),
            HifzRange(113, 1, 5, RangeStage.MEMORISED, LocalDate(2026, 11, 28)),
            HifzRange(112, 1, 4, RangeStage.MEMORISED, LocalDate(2026, 12, 15)),
            HifzRange(111, 1, 5, RangeStage.LEARNING),
        )
        assertEquals(2, QuranRules.plantsThisMonth(ranges, day))
        assertEquals(3, QuranRules.memorisedSurahs(QuranRules.DEFAULT_HIFZ_PATH, ranges))
    }

    @Test fun pathCanBeReordered() {
        val path = listOf(1, 114, 113)
        assertEquals(listOf(114, 1, 113), QuranRules.move(path, 1, -1))
        assertEquals(listOf(1, 113, 114), QuranRules.move(path, 1, 1))
        assertEquals(path, QuranRules.move(path, 0, -1))
        assertEquals(path, QuranRules.move(path, 2, 1))
    }

    @Test fun labelsAndLearningDays() {
        assertEquals("Al-Fil", QuranRules.label(105, 1, 5))
        assertEquals("An-Naba 1-15", QuranRules.label(78, 1, 15))
        assertEquals(4, QuranRules.learningDay(LocalDate(2026, 12, 17), day))
        assertEquals("7-day review", QuranRules.reviewLabel(2))
        assertEquals("30-day review", QuranRules.reviewLabel(9))
        assertFalse(QuranRules.isValidRange(105, 1, 6))
        assertTrue(QuranRules.isValidRange(105, 2, 5))
    }
}
