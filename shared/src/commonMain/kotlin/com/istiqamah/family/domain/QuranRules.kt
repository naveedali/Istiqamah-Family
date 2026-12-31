package com.istiqamah.family.domain

import com.istiqamah.family.i18n.t
import kotlinx.datetime.DatePeriod
import kotlinx.datetime.LocalDate
import kotlinx.datetime.daysUntil
import kotlinx.datetime.plus

/** A hifz range is learnt first, then kept fresh with spaced revision. */
enum class RangeStage { LEARNING, MEMORISED }

/** What a Quran session was for. Each earns stars at most once per child per day, except revision. */
enum class QuranSessionType { QAIDA, READING, HIFZ_PRACTICE, REVISION }

/** A surah and ayah span, as the rules see it. */
data class HifzRange(
    val surah: Int,
    val ayahFrom: Int,
    val ayahTo: Int,
    val stage: RangeStage,
    val memorisedOn: LocalDate? = null,
) {
    val ayahs: IntRange get() = ayahFrom..ayahTo
}

/** A proposed next range: the parent can adjust [ayahFrom] and [ayahTo] before starting. */
data class RangeProposal(val surah: Int, val ayahFrom: Int, val ayahTo: Int, val pathOrder: Int)

object QuranRules {
    const val QAIDA_LESSONS = 17
    const val DEFAULT_DAILY_PAGES = 2

    /** Surahs of this length or shorter are learnt whole. */
    const val WHOLE_SURAH_MAX_AYAHS = 20

    /** Longer surahs are learnt in chunks of up to this many ayahs. */
    const val CHUNK_AYAHS = 15

    /** Days after memorising (then after each revision) until the next revision is due. */
    val REVISION_INTERVALS = listOf(1, 3, 7, 14, 30)

    /** Al-Fatiha first, then Juz Amma from An-Nas (114) back to An-Naba (78). */
    val DEFAULT_HIFZ_PATH: List<Int> = listOf(1) + (114 downTo 78)

    /** The next part of the path to learn: the first surah not yet fully covered by any range. */
    fun nextRange(path: List<Int>, ranges: List<HifzRange>): RangeProposal? {
        val bySurah = ranges.groupBy { it.surah }
        path.forEachIndexed { order, surahNumber ->
            val surah = Surahs.get(surahNumber)
            val covered = bySurah[surahNumber].orEmpty().flatMap { it.ayahs }.toSet()
            val firstGap = (1..surah.ayahCount).firstOrNull { it !in covered } ?: return@forEachIndexed
            if (covered.isEmpty() && surah.ayahCount <= WHOLE_SURAH_MAX_AYAHS) {
                return RangeProposal(surahNumber, 1, surah.ayahCount, order)
            }
            var end = firstGap
            while (end < surah.ayahCount && end - firstGap + 1 < CHUNK_AYAHS && (end + 1) !in covered) end++
            return RangeProposal(surahNumber, firstGap, end, order)
        }
        return null
    }

    /** Days from [from] until the next revision, for the revision at [step] (0-based). */
    fun revisionInterval(step: Int): Int = REVISION_INTERVALS.getOrElse(step) { REVISION_INTERVALS.last() }

    /** First revision date after memorising on [memorisedOn]. */
    fun firstReview(memorisedOn: LocalDate): LocalDate = memorisedOn + DatePeriod(days = revisionInterval(0))

    /**
     * After a revision at [step] done on [doneOn], the next step and its date. The next interval
     * counts from the day it was done, so a late revision is never penalised.
     */
    fun afterRevision(step: Int, doneOn: LocalDate): Pair<Int, LocalDate> {
        val next = step + 1
        return next to doneOn + DatePeriod(days = revisionInterval(next))
    }

    fun isDue(nextReview: LocalDate?, today: LocalDate): Boolean = nextReview != null && nextReview <= today

    /** "1-day review", "7-day review", then "30-day review" for every later one. */
    fun reviewLabel(step: Int): String = t("{0}-day review", revisionInterval(step))

    /** "Day 4 of learning": the start day counts as day 1. */
    fun learningDay(startedOn: LocalDate, today: LocalDate): Int = (startedOn.daysUntil(today) + 1).coerceAtLeast(1)

    /** A surah is memorised once every ayah is inside a memorised range. */
    fun isSurahMemorised(surah: Int, ranges: List<HifzRange>): Boolean = completedOn(surah, ranges) != null

    /** The day the last ayah of [surah] was memorised, or null if some ayah isn't yet. */
    fun completedOn(surah: Int, ranges: List<HifzRange>): LocalDate? {
        val memorised = ranges.filter { it.surah == surah && it.stage == RangeStage.MEMORISED }
        val covered = memorised.flatMap { it.ayahs }.toSet()
        if ((1..Surahs.get(surah).ayahCount).any { it !in covered }) return null
        return memorised.mapNotNull { it.memorisedOn }.maxOrNull()
    }

    fun memorisedSurahs(path: List<Int>, ranges: List<HifzRange>): Int = path.count { isSurahMemorised(it, ranges) }

    /** Garden plants: surahs completed in the same month as [today]. Computed, never stored. */
    fun plantsThisMonth(ranges: List<HifzRange>, today: LocalDate): Int =
        ranges.map { it.surah }.distinct().count { surah ->
            completedOn(surah, ranges)?.let { it.year == today.year && it.month == today.month } == true
        }

    /** Moves the surah at [index] one place up (-1) or down (+1). Out-of-range moves change nothing. */
    fun move(path: List<Int>, index: Int, by: Int): List<Int> {
        val target = index + by
        if (index !in path.indices || target !in path.indices) return path
        return path.toMutableList().apply { add(target, removeAt(index)) }
    }

    /** "An-Naba 1-15", or just "Al-Fil" when the range is the whole surah. */
    fun label(surah: Int, ayahFrom: Int, ayahTo: Int): String {
        val s = Surahs.get(surah)
        return if (ayahFrom == 1 && ayahTo == s.ayahCount) s.name else t("{0} {1}-{2}", s.name, ayahFrom, ayahTo)
    }

    fun isValidRange(surah: Int, ayahFrom: Int, ayahTo: Int): Boolean =
        surah in 1..114 && ayahFrom >= 1 && ayahTo >= ayahFrom && ayahTo <= Surahs.get(surah).ayahCount
}
