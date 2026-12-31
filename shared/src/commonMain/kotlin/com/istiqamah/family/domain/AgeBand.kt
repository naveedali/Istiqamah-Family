package com.istiqamah.family.domain

import com.istiqamah.family.i18n.msg
import com.istiqamah.family.i18n.t

/**
 * Age bands from the product plan. Targets rise with age, following the hadith that
 * children are taught Salah at seven and held firmer to it at ten (Abu Dawud 495).
 */
enum class AgeBand(private val english: String, val minAge: Int, val maxAge: Int) {
    EARLY_LEARNER(msg("Early learner"), 4, 6),
    SALAH_LEARNER(msg("Salah learner"), 7, 9),
    YOUNG_PRACTISER(msg("Young practiser"), 10, 14),
    ;

    val label: String get() = t(english)

    /** From ten, a child may log their own prayers in kid mode, pending parent approval. */
    val canSelfLog: Boolean get() = this == YOUNG_PRACTISER

    /** Early learners pick one or two practice prayers; everyone else practises all five. */
    val defaultTargetPrayers: Set<Prayer>
        get() = when (this) {
            EARLY_LEARNER -> setOf(Prayer.DHUHR, Prayer.MAGHRIB)
            else -> Prayer.entries.toSet()
        }

    companion object {
        /** Age reached during [currentYear]. Under-fours sit in the first band, over-fourteens in the last. */
        fun forBirthYear(birthYear: Int, currentYear: Int): AgeBand {
            val age = currentYear - birthYear
            return entries.firstOrNull { age in it.minAge..it.maxAge }
                ?: if (age < EARLY_LEARNER.minAge) EARLY_LEARNER else YOUNG_PRACTISER
        }

        fun ageOf(birthYear: Int, currentYear: Int): Int = currentYear - birthYear
    }
}

/** Practice prayers must stay between one and two for early learners. */
fun AgeBand.isValidTarget(prayers: Set<Prayer>): Boolean = when (this) {
    AgeBand.EARLY_LEARNER -> prayers.size in 1..2
    else -> prayers.size == Prayer.entries.size
}
