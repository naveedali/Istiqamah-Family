package com.istiqamah.family.prayer

import com.batoulapps.adhan2.CalculationMethod
import com.batoulapps.adhan2.Coordinates
import com.batoulapps.adhan2.HighLatitudeRule
import com.batoulapps.adhan2.PrayerTimes
import com.batoulapps.adhan2.data.DateComponents
import com.istiqamah.family.domain.Prayer
import kotlinx.datetime.DatePeriod
import kotlinx.datetime.LocalDate
import kotlinx.datetime.LocalTime
import kotlinx.datetime.TimeZone
import kotlinx.datetime.plus
import kotlinx.datetime.toLocalDateTime
import kotlin.time.Instant

data class DayPrayerTimes(val date: LocalDate, val times: Map<Prayer, Instant>)

data class NextPrayer(val prayer: Prayer, val at: Instant, val localTime: LocalTime)

/**
 * Offline prayer times, so v1 never needs the network. A plain Kotlin class, the shared
 * equivalent of Istiqamah's rememberPrayerTimesState().
 */
class PrayerTimesCalculator {

    fun timesFor(
        date: LocalDate,
        latitude: Double,
        longitude: Double,
        method: CalculationMethod,
    ): DayPrayerTimes {
        val coordinates = Coordinates(latitude, longitude)
        val params = method.parameters.copy(highLatitudeRule = HighLatitudeRule.recommendedFor(coordinates))
        val pt = PrayerTimes(coordinates, DateComponents(date.year, date.month.ordinal + 1, date.day), params)
        return DayPrayerTimes(
            date = date,
            times = mapOf(
                Prayer.FAJR to pt.fajr,
                Prayer.DHUHR to pt.dhuhr,
                Prayer.ASR to pt.asr,
                Prayer.MAGHRIB to pt.maghrib,
                Prayer.ISHA to pt.isha,
            ),
        )
    }

    /** The next prayer after [now], rolling over to tomorrow's Fajr after Isha. */
    fun nextPrayer(
        now: Instant,
        timeZone: TimeZone,
        latitude: Double,
        longitude: Double,
        method: CalculationMethod,
    ): NextPrayer {
        val today = now.toLocalDateTime(timeZone).date
        val todayTimes = timesFor(today, latitude, longitude, method)
        val upcoming = todayTimes.times.entries.sortedBy { it.value }.firstOrNull { it.value > now }
        val (prayer, at) = upcoming?.let { it.key to it.value }
            ?: (Prayer.FAJR to timesFor(today.plus(DatePeriod(days = 1)), latitude, longitude, method).times.getValue(Prayer.FAJR))
        return NextPrayer(prayer, at, at.toLocalDateTime(timeZone).time)
    }
}
