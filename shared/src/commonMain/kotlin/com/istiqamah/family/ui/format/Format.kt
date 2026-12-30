package com.istiqamah.family.ui.format

import kotlinx.datetime.LocalDate
import kotlinx.datetime.LocalTime

private val monthsShort = listOf("Jan", "Feb", "Mar", "Apr", "May", "Jun", "Jul", "Aug", "Sep", "Oct", "Nov", "Dec")
private val daysLong = listOf("Monday", "Tuesday", "Wednesday", "Thursday", "Friday", "Saturday", "Sunday")
val daysShort = listOf("Mon", "Tue", "Wed", "Thu", "Fri", "Sat", "Sun")

/** "SUNDAY 20 DEC", as in the dashboard header. */
fun formatDayHeader(date: LocalDate): String =
    "${daysLong[date.dayOfWeek.ordinal]} ${date.day} ${monthsShort[date.month.ordinal]}".uppercase()

/** 12-hour time such as "2:31 PM". */
fun formatTime(time: LocalTime): String {
    val hour12 = when (val h = time.hour % 12) { 0 -> 12; else -> h }
    val suffix = if (time.hour < 12) "AM" else "PM"
    return "$hour12:${time.minute.toString().padStart(2, '0')} $suffix"
}

/** "20 Dec 2026". */
fun formatDate(date: LocalDate): String = "${date.day} ${monthsShort[date.month.ordinal]} ${date.year}"
