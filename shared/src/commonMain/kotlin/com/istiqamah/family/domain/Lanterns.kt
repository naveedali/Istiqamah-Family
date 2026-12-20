package com.istiqamah.family.domain

import kotlinx.datetime.DatePeriod
import kotlinx.datetime.DayOfWeek
import kotlinx.datetime.LocalDate
import kotlinx.datetime.minus
import kotlinx.datetime.plus

/**
 * Lanterns are computed from logs, never stored, so changing a rule never corrupts history.
 * A day's lantern lights once every target prayer for that day counts (prayed, with family, or late)
 * and has been approved.
 */
object Lanterns {
    const val FULL_WEEK_DAYS = 5

    fun isLit(targetPrayers: Set<Prayer>, counted: Set<Prayer>): Boolean =
        targetPrayers.isNotEmpty() && counted.containsAll(targetPrayers)

    /** Monday-to-Sunday week containing [date], matching the kid-mode lantern row. */
    fun weekOf(date: LocalDate): List<LocalDate> {
        val monday = date.minus(DatePeriod(days = date.dayOfWeek.ordinal - DayOfWeek.MONDAY.ordinal))
        return (0 until 7).map { monday.plus(DatePeriod(days = it)) }
    }

    /** Five lit days in a week earns a Full Lantern Week medal. */
    fun isFullLanternWeek(litDays: Int): Boolean = litDays >= FULL_WEEK_DAYS
}
