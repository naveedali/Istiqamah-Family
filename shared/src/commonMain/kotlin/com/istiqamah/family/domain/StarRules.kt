package com.istiqamah.family.domain

/**
 * Default star values from the product plan. Parents can change them later; the values
 * are kept in one place so history in the ledger is never rewritten when they do.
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

    companion object {
        const val DEFAULT_DAILY_CAP = 30
    }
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
