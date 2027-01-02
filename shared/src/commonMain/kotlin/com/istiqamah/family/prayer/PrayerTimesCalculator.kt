package com.istiqamah.family.prayer

import com.batoulapps.adhan2.CalculationMethod
import com.batoulapps.adhan2.Coordinates
import com.batoulapps.adhan2.HighLatitudeRule
import com.batoulapps.adhan2.Madhab
import com.batoulapps.adhan2.PrayerTimes
import com.batoulapps.adhan2.data.DateComponents
import com.istiqamah.family.domain.AsrTime
import com.istiqamah.family.domain.Prayer
import kotlinx.datetime.DatePeriod
import kotlinx.datetime.LocalDate
import kotlinx.datetime.LocalTime
import kotlinx.datetime.TimeZone
import kotlinx.datetime.atStartOfDayIn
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
        asrTime: AsrTime,
    ): DayPrayerTimes {
        val pt = adhanTimes(date, latitude, longitude, method, asrTime)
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
    private fun adhanTimes(date: LocalDate, latitude: Double, longitude: Double, method: CalculationMethod, asrTime: AsrTime): PrayerTimes {
        val day = DateComponents(date.year, date.month.ordinal + 1, date.day)
        fun at(usable: Double): PrayerTimes {
            val coordinates = Coordinates(usable, longitude)
            val parameters = method.parameters.copy(madhab = asrTime.madhab, highLatitudeRule = HighLatitudeRule.recommendedFor(coordinates))
            return PrayerTimes(coordinates, day, parameters)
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
        asrTime: AsrTime,
    ): NextPrayer {
        val today = now.toLocalDateTime(timeZone).date
        val todayTimes = timesFor(today, latitude, longitude, method, asrTime)
        val upcoming = todayTimes.times.entries.sortedBy { it.value }.firstOrNull { it.value > now }
        val (prayer, at) = upcoming?.let { it.key to it.value }
            ?: (Prayer.FAJR to timesFor(today.plus(DatePeriod(days = 1)), latitude, longitude, method, asrTime).times.getValue(Prayer.FAJR))
        return NextPrayer(prayer, at, at.toLocalDateTime(timeZone).time)
    }

    /** Today's Asr for each choice, on the clock in [timeZone], to help a parent choose. */
    fun asrToday(now: Instant, timeZone: TimeZone, latitude: Double, longitude: Double, method: CalculationMethod): Map<AsrTime, LocalTime> {
        val today = now.toLocalDateTime(timeZone).date
        return AsrTime.entries.associateWith {
            timesFor(today, latitude, longitude, method, it).times.getValue(Prayer.ASR).toLocalDateTime(timeZone).time
        }
    }

    /**
     * When each prayer of [date] can first be marked: at its start. In the far north Isha can start after
     * midnight, when that day's page is already gone, so a prayer that starts after the day is over opens
     * with the last one that starts before. [phoneZone] decides when the day is over.
     */
    fun markableFrom(
        date: LocalDate,
        phoneZone: TimeZone,
        latitude: Double,
        longitude: Double,
        method: CalculationMethod,
        asrTime: AsrTime,
    ): Map<Prayer, Instant> {
        val dayStarts = date.atStartOfDayIn(phoneZone)
        val dayEnds = date.plus(DatePeriod(days = 1)).atStartOfDayIn(phoneZone)
        val starts = timesFor(date, latitude, longitude, method, asrTime).times
        val lastOpening = starts.values.filter { it < dayEnds }.maxOrNull() ?: dayStarts
        return starts.mapValues { (_, start) -> minOf(start, lastOpening) }
    }

    private val AsrTime.madhab: Madhab
        get() = when (this) {
            AsrTime.HANAFI -> Madhab.HANAFI
            AsrTime.EARLIER -> Madhab.SHAFI
        }

    private companion object {
        const val POLAR_REGION_STARTS = 60.0
        const val LATITUDE_STEP = 0.25
    }
}
