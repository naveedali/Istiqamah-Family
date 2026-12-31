package com.istiqamah.family.domain

import com.istiqamah.family.i18n.msg
import com.istiqamah.family.i18n.t
import kotlinx.datetime.LocalDate

private val months = listOf(
    msg("Jan"), msg("Feb"), msg("Mar"), msg("Apr"), msg("May"), msg("Jun"),
    msg("Jul"), msg("Aug"), msg("Sep"), msg("Oct"), msg("Nov"), msg("Dec"),
)

/** "Dec", or the full name in languages that don't shorten months. */
fun monthName(date: LocalDate): String = t(months[date.month.ordinal])
