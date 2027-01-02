package com.istiqamah.family.prayer

import com.batoulapps.adhan2.CalculationMethod
import com.istiqamah.family.domain.AsrTime
import com.istiqamah.family.domain.Prayer
import kotlinx.coroutines.runBlocking
import kotlinx.datetime.LocalDate
import kotlinx.datetime.TimeZone
import kotlin.math.abs
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotNull
import kotlin.test.assertTrue

class CityDirectoryTest {
    private val cities get() = directory

    private fun first(query: String) = cities.search(query).firstOrNull()?.label

    @Test fun findsPlacesOutsideTheShortList() {
        assertTrue(cities.size > 150_000)
        assertEquals("Sialkot, Punjab, Pakistan", first("sialkot"))
        assertEquals("Mississauga, Ontario, Canada", first("Mississauga"))
        assertEquals("Dewsbury, England, United Kingdom", first("dewsbury"))
        assertEquals("Gaza, Gaza Strip, Palestine", first("Gaza"))
    }

    @Test fun sameNameIsToldApartByRegionAndCountry() {
        val springfields = cities.search("Springfield")
        assertEquals(springfields.size, springfields.distinctBy { it.label }.size)
        assertTrue(springfields.any { it.label == "Springfield, Illinois, United States" })
        assertEquals("Springfield, Illinois, United States", first("springfield illinois"))
        assertEquals("Hyderabad, Sindh, Pakistan", first("Hyderabad, Pakistan"))
        assertEquals("Birmingham, England, United Kingdom", first("birmingham uk"))
        assertEquals("Birmingham, Alabama, United States", first("birmingham usa"))
    }

    @Test fun acceptsOtherSpellingsAccentsAndScripts() {
        assertEquals("Makkah, Mecca Region, Saudi Arabia", first("Mecca"))
        assertEquals("Köln, North Rhine-Westphalia, Germany", first("Cologne"))
        assertEquals("Köln, North Rhine-Westphalia, Germany", first("koln"))
        assertEquals("Lahore, Punjab, Pakistan", first("لاہور"))
        assertEquals("Lahore, Punjab, Pakistan", first("  LAHORE "))
    }

    @Test fun aCountryListsItsBiggestCities() {
        assertEquals(setOf("Karachi", "Lahore"), cities.search("Pakistan").take(2).map { it.name }.toSet())
    }

    @Test fun oddQueriesAreSafe() {
        assertEquals(emptyList(), cities.search("  "))
        assertEquals(emptyList(), cities.search("..."))
        assertEquals(emptyList(), cities.search("zzqqxx"))
        assertEquals(50, cities.search("a").size)
    }

    /** The short list and the directory must give a family the same prayer times. */
    @Test fun theShortListAgreesWithTheDirectory() {
        Cities.all.forEach { known ->
            val found = cities.search("${known.name} ${known.country}")
                .firstOrNull { abs(it.latitude - known.latitude) < 0.2 && abs(it.longitude - known.longitude) < 0.2 }
            assertNotNull(found, "${known.label} is not in the directory")
            assertEquals(known.method, found.method, known.label)
            assertEquals(known.timeZoneId, found.timeZoneId, known.label)
            assertEquals(known.country, found.country)
        }
    }

    /** The Kotlin and Python versions of fold must agree, or a place could not be found by its own name. */
    @Test fun everyPlaceIsValid() {
        val zones = mutableSetOf<String>()
        for (line in 0 until cities.size) {
            val city = cities.cityAt(line)
            assertEquals(cities.storedNameAt(line), CityDirectory.fold(city.name), city.label)
            assertTrue(city.latitude in -90.0..90.0 && city.longitude in -180.0..180.0, city.label)
            zones += city.timeZoneId
        }
        zones.forEach { TimeZone.of(it) }
        // Newer than Android 8's time zone data, so an old phone would crash on them.
        assertTrue(zones.none { it in setOf("Europe/Kyiv", "America/Nuuk", "America/Ciudad_Juarez", "America/Coyhaique", "Asia/Qostanay") })
    }

    /** The directory has places above the Arctic Circle, where the sun may not rise or set. */
    @Test fun farNorthAlwaysHasPrayerTimesInOrder() {
        val calculator = PrayerTimesCalculator()
        val far = (0 until cities.size).map(cities::cityAt).filter { abs(it.latitude) > 60 }.distinctBy { it.latitude.toInt() }
        assertTrue(far.any { it.latitude > 75 })
        for (city in far) for (month in 1..12) for (day in listOf(1, 11, 21)) {
            for (method in listOf(city.method, CalculationMethod.MUSLIM_WORLD_LEAGUE)) for (asr in AsrTime.entries) {
                val times = calculator.timesFor(LocalDate(2026, month, day), city.latitude, city.longitude, method, asr).times
                val inOrder = Prayer.entries.map(times::getValue)
                assertEquals(inOrder.sorted(), inOrder, "${city.label} 2026-$month-$day $method $asr")
            }
        }
    }

    private companion object {
        val directory by lazy { runBlocking { CityDirectory.load() } }
    }
}
