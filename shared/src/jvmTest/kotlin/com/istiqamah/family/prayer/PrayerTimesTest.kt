package com.istiqamah.family.prayer

import com.istiqamah.family.domain.AsrTime
import com.istiqamah.family.domain.Prayer
import kotlinx.datetime.LocalDate
import kotlinx.datetime.TimeZone
import kotlinx.datetime.toLocalDateTime
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.acos
import kotlin.math.atan
import kotlin.math.cos
import kotlin.math.sin
import kotlin.math.tan
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue
import kotlin.time.Instant

class PrayerTimesTest {
    private val calc = PrayerTimesCalculator()
    private val london = Cities.all.first { it.name == "London" }

    @Test fun londonWinterTimesAreInOrderAndPlausible() {
        val day = calc.timesFor(LocalDate(2026, 12, 20), london.latitude, london.longitude, london.method, AsrTime.EARLIER)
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
        val next = calc.nextPrayer(lateNight, TimeZone.of(london.timeZoneId), london.latitude, london.longitude, london.method, AsrTime.EARLIER)
        assertEquals(Prayer.FAJR, next.prayer)
        assertTrue(next.at > lateNight)
    }

    @Test fun everyPrayerCanBeMarkedBeforeItsDayIsOver() {
        for (city in Cities.all) for (month in 1..12) {
            val date = LocalDate(2026, month, 20)
            val zone = TimeZone.of(city.timeZoneId)
            val starts = calc.timesFor(date, city.latitude, city.longitude, city.method, AsrTime.HANAFI).times
            val opens = calc.markableFrom(date, zone, city.latitude, city.longitude, city.method, AsrTime.HANAFI)
            for (prayer in Prayer.entries) {
                val start = starts.getValue(prayer)
                val open = opens.getValue(prayer)
                assertEquals(date, open.toLocalDateTime(zone).date, "${city.label} $month $prayer")
                if (start.toLocalDateTime(zone).date == date) assertEquals(start, open, "${city.label} $month $prayer")
            }
        }
    }

    @Test fun ishaAfterMidnightOpensWithMaghrib() {
        val zone = TimeZone.of("Atlantic/Reykjavik")
        val date = LocalDate(2026, 6, 20)
        val starts = calc.timesFor(date, 64.15, -21.94, london.method, AsrTime.HANAFI).times
        assertTrue(starts.getValue(Prayer.ISHA).toLocalDateTime(zone).date > date)
        val opens = calc.markableFrom(date, zone, 64.15, -21.94, london.method, AsrTime.HANAFI)
        assertEquals(opens.getValue(Prayer.MAGHRIB), opens.getValue(Prayer.ISHA))
        assertEquals(date, opens.getValue(Prayer.ISHA).toLocalDateTime(zone).date)
    }

    @Test fun hanafiAsrIsLaterAndNothingElseChanges() {
        for (city in Cities.all) for (month in listOf(3, 6, 12)) {
            fun times(asr: AsrTime) = calc.timesFor(LocalDate(2026, month, 20), city.latitude, city.longitude, city.method, asr).times
            val earlier = times(AsrTime.EARLIER)
            val hanafi = times(AsrTime.HANAFI)
            assertTrue(hanafi.getValue(Prayer.ASR) > earlier.getValue(Prayer.ASR), "${city.label} $month")
            assertTrue(hanafi.getValue(Prayer.ASR) < hanafi.getValue(Prayer.MAGHRIB), "${city.label} $month")
            assertEquals(earlier - Prayer.ASR, hanafi - Prayer.ASR, city.label)
        }
    }

    @Test fun lahoreAsrFollowsTheShadowLengthForEachChoice() {
        val lahore = Cities.all.first { it.name == "Lahore" }
        val zone = TimeZone.of(lahore.timeZoneId)
        val now = Instant.parse("2026-12-20T07:00:00Z")
        val today = calc.asrToday(now, zone, lahore.latitude, lahore.longitude, lahore.method)
        // Worked out separately from the sun's height: tan(zenith) = tan(latitude - declination) + 1 or 2.
        val expected = mapOf(AsrTime.EARLIER to shadowAsr(lahore, 1), AsrTime.HANAFI to shadowAsr(lahore, 2))
        for ((choice, minutes) in expected) {
            val time = today.getValue(choice)
            assertTrue(abs(time.hour * 60 + time.minute - minutes) <= 3, "$choice was $time, expected about minute $minutes")
        }
    }

    /** Minutes after midnight in Pakistan (UTC+5) on 20 December, when the sun is at -23.43° and about 2.5 minutes ahead of the clock. */
    private fun shadowAsr(city: City, shadow: Int): Int {
        val lat = city.latitude * PI / 180
        val dec = -23.43 * PI / 180
        val height = atan(1 / (shadow + tan(lat - dec)))
        val hours = acos((sin(height) - sin(lat) * sin(dec)) / (cos(lat) * cos(dec))) * 12 / PI
        val noon = 12 + 5 - city.longitude / 15 - 2.5 / 60
        return ((noon + hours) * 60).toInt()
    }

    @Test fun everyCityHasAValidTimeZone() {
        Cities.all.forEach { TimeZone.of(it.timeZoneId) }
    }
}
