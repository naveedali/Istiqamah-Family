package com.istiqamah.family.ui.format

import com.istiqamah.family.domain.Prayer
import com.istiqamah.family.domain.monthName
import com.istiqamah.family.i18n.AppLanguage
import com.istiqamah.family.i18n.Language
import com.istiqamah.family.i18n.msg
import com.istiqamah.family.i18n.t
import kotlinx.datetime.LocalDate
import kotlinx.datetime.LocalTime

private val daysLong =
    listOf(msg("Monday"), msg("Tuesday"), msg("Wednesday"), msg("Thursday"), msg("Friday"), msg("Saturday"), msg("Sunday"))

/** Monday first, as the lanterns are. */
val daysShort: List<String> get() = t("Mon Tue Wed Thu Fri Sat Sun").split(' ')

/** "SUNDAY 20 DEC", as in the dashboard header. */
fun formatDayHeader(date: LocalDate): String =
    "${t(daysLong[date.dayOfWeek.ordinal])} ${date.day} ${monthName(date)}".uppercase()

/** 12-hour time such as "2:31 PM". Urdu names the part of the day instead: "دوپہر 2:31". */
fun formatTime(time: LocalTime): String {
    val hour12 = when (val h = time.hour % 12) { 0 -> 12; else -> h }
    val clock = "$hour12:${time.minute.toString().padStart(2, '0')}"
    return when (AppLanguage.current) {
        Language.ENGLISH -> "$clock ${if (time.hour < 12) "AM" else "PM"}"
        Language.URDU -> "${urduDayPart(time.hour)} $clock"
    }
}

private fun urduDayPart(hour: Int): String = when (hour) {
    in 4..11 -> "صبح"
    in 12..15 -> "دوپہر"
    in 16..17 -> "سہ پہر"
    in 18..19 -> "شام"
    else -> "رات"
}

/** "20 Dec 2026". */
fun formatDate(date: LocalDate): String = "${date.day} ${monthName(date)} ${date.year}"

/** Shown instead of the choices when a prayer's time hasn't started. */
fun notStartedText(prayer: Prayer, opensAt: LocalTime): String =
    t("It isn't time for {0} yet. You can mark it from {1}.", prayer.displayName, formatTime(opensAt))
