package com.istiqamah.family.prayer

import com.istiqamah.family.domain.Prayer
import kotlinx.datetime.LocalDate
import kotlinx.datetime.TimeZone
import kotlinx.datetime.toLocalDateTime
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue
import kotlin.time.Instant

class PrayerTimesTest {
    private val calc = PrayerTimesCalculator()
    private val london = Cities.all.first { it.name == "London" }

    @Test fun londonWinterTimesAreInOrderAndPlausible() {
        val day = calc.timesFor(LocalDate(2026, 12, 20), london.latitude, london.longitude, london.method)
        val tz = TimeZone.of(london.timeZoneId)
        val times = Prayer.entries.map { day.times.getValue(it) }
        assertEquals(times.sorted(), times)
        val dhuhr = day.times.getValue(Prayer.DHUHR).toLocalDateTime(tz).time
        // Solar noon in London on 20 December is about 11:58; adhan adds a small safety margin.
        val dhuhrMinutes = dhuhr.hour * 60 + dhuhr.minute
        assertTrue(dhuhrMinutes in (11 * 60 + 50)..(12 * 60 + 10), "Dhuhr was $dhuhr")
        val maghrib = day.times.getValue(Prayer.MAGHRIB).toLocalDateTime(tz).time
        assertTrue(maghrib.hour == 15 || maghrib.hour == 16, "Maghrib was $maghrib")
    }

    @Test fun afterIshaTheNextPrayerIsTomorrowsFajr() {
        val lateNight = Instant.parse("2026-12-20T23:30:00Z")
        val next = calc.nextPrayer(lateNight, TimeZone.of(london.timeZoneId), london.latitude, london.longitude, london.method)
        assertEquals(Prayer.FAJR, next.prayer)
        assertTrue(next.at > lateNight)
    }

    @Test fun everyCityHasAValidTimeZone() {
        Cities.all.forEach { TimeZone.of(it.timeZoneId) }
    }
}
