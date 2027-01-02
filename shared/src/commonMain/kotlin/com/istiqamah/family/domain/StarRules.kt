package com.istiqamah.family.domain

import com.istiqamah.family.i18n.msg
import com.istiqamah.family.i18n.t

/**
 * What earns stars, and how many. The defaults come from the product plan; parents can change them
 * in Settings. A change only affects stars earned from then on: the ledger is never rewritten.
 */
data class StarRules(
    val prayed: Int = 2,
    val prayedWithFamily: Int = 3,
    val prayedLate: Int = 1,
    val quranSession: Int = 2,
    val hifzMemorised: Int = 10,
    val revisionOnTime: Int = 2,
    val seerahHeard: Int = 2,
    val seerahAnswered: Int = 2,
    val seerahActivity: Int = 3,
    val quizFinished: Int = 3,
    val goodDeed: Int = 1,
    val duaMemorised: Int = 5,
    val salahStepLearnt: Int = 2,
    val dailyCap: Int = DEFAULT_DAILY_CAP,
) {
    /** Missed prayers never cost stars: they simply earn none. */
    fun starsFor(status: SalahStatus): Int = when (status) {
        SalahStatus.PRAYED -> prayed
        SalahStatus.PRAYED_WITH_FAMILY -> prayedWithFamily
        SalahStatus.PRAYED_LATE -> prayedLate
        SalahStatus.MISSED -> 0
    }

    val isValid: Boolean
        get() = StarValue.entries.all { it.of(this) in 0..MAX_VALUE } && dailyCap in MIN_DAILY_CAP..MAX_DAILY_CAP

    companion object {
        const val DEFAULT_DAILY_CAP = 30
        const val MAX_VALUE = 50
        const val MIN_DAILY_CAP = 5
        const val MAX_DAILY_CAP = 200
    }
}

/** Each value a parent can change, in the order Settings shows them. Zero means "no stars for this". */
enum class StarValue(
    private val englishGroup: String,
    private val englishLabel: String,
    val of: (StarRules) -> Int,
    val with: (StarRules, Int) -> StarRules,
) {
    PRAYED(msg("Salah"), msg("Prayed"), { it.prayed }, { r, v -> r.copy(prayed = v) }),
    PRAYED_WITH_FAMILY(msg("Salah"), msg("With family or at the masjid"), { it.prayedWithFamily }, { r, v -> r.copy(prayedWithFamily = v) }),
    PRAYED_LATE(msg("Salah"), msg("Prayed late"), { it.prayedLate }, { r, v -> r.copy(prayedLate = v) }),
    SALAH_STEP(msg("Salah"), msg("Learning to pray: a step learnt"), { it.salahStepLearnt }, { r, v -> r.copy(salahStepLearnt = v) }),
    QURAN_SESSION(msg("Quran"), msg("Practice or reading for the day"), { it.quranSession }, { r, v -> r.copy(quranSession = v) }),
    HIFZ_MEMORISED(msg("Quran"), msg("New ayahs memorised"), { it.hifzMemorised }, { r, v -> r.copy(hifzMemorised = v) }),
    REVISION(msg("Quran"), msg("Revision done when due"), { it.revisionOnTime }, { r, v -> r.copy(revisionOnTime = v) }),
    SEERAH_HEARD(msg("Seerah"), msg("Reading a story"), { it.seerahHeard }, { r, v -> r.copy(seerahHeard = v) }),
    SEERAH_ANSWERED(msg("Seerah"), msg("Questions answered"), { it.seerahAnswered }, { r, v -> r.copy(seerahAnswered = v) }),
    SEERAH_ACTIVITY(msg("Seerah"), msg("Family activity done"), { it.seerahActivity }, { r, v -> r.copy(seerahActivity = v) }),
    QUIZ(msg("Seerah"), msg("Prophet quiz finished"), { it.quizFinished }, { r, v -> r.copy(quizFinished = v) }),
    GOOD_DEED(msg("Good deeds and duas"), msg("Good deed ticked"), { it.goodDeed }, { r, v -> r.copy(goodDeed = v) }),
    DUA_MEMORISED(msg("Good deeds and duas"), msg("Dua memorised"), { it.duaMemorised }, { r, v -> r.copy(duaMemorised = v) }),
    ;

    val group: String get() = t(englishGroup)
    val label: String get() = t(englishLabel)
}

/**
 * Applies the daily cap. [earnedTodayElsewhere] is what the child has already earned today
 * from other sources, so correcting one log never double-counts.
 */
fun capStars(requested: Int, earnedTodayElsewhere: Int, dailyCap: Int): Int {
    if (requested <= 0) return 0
    val room = (dailyCap - earnedTodayElsewhere).coerceAtLeast(0)
    return minOf(requested, room)
}
