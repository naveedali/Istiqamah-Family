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
import kotlin.math.abs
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
        val pt = adhanTimes(date, latitude, longitude, method)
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

    /**
     * In the far north the sun may not rise or set for weeks. adhan2 then throws, or puts Asr before
     * Dhuhr when the sun barely clears the horizon. On those days this uses the nearest latitude, on
     * the same longitude, that gives a normal day.
     */
    private fun adhanTimes(date: LocalDate, latitude: Double, longitude: Double, method: CalculationMethod): PrayerTimes {
        val day = DateComponents(date.year, date.month.ordinal + 1, date.day)
        fun at(usable: Double): PrayerTimes {
            val coordinates = Coordinates(usable, longitude)
            return PrayerTimes(coordinates, day, method.parameters.copy(highLatitudeRule = HighLatitudeRule.recommendedFor(coordinates)))
        }
        var usable = latitude
        while (abs(usable) > POLAR_REGION_STARTS) {
            val times = try {
                at(usable)
            } catch (_: IllegalStateException) {
                null
            }
            if (times != null && times.fajr < times.dhuhr && times.dhuhr < times.asr && times.asr < times.maghrib && times.maghrib < times.isha) {
                return times
            }
            usable -= if (usable > 0) LATITUDE_STEP else -LATITUDE_STEP
        }
        return at(usable)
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

    private companion object {
        const val POLAR_REGION_STARTS = 60.0
        const val LATITUDE_STEP = 0.25
    }
}
