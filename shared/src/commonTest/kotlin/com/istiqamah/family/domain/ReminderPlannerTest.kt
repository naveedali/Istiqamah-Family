package com.istiqamah.family.domain

import com.batoulapps.adhan2.CalculationMethod
import com.istiqamah.family.data.InMemorySettingsStore
import com.istiqamah.family.data.ReminderSettingsRepository
import com.istiqamah.family.i18n.joinNames
import com.istiqamah.family.prayer.PrayerTimesCalculator
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue
import kotlin.time.Duration.Companion.days
import kotlin.time.Duration.Companion.hours
import kotlin.time.Duration.Companion.minutes
import kotlin.time.Instant
import kotlinx.datetime.LocalDate
import kotlinx.datetime.LocalDateTime
import kotlinx.datetime.TimeZone
import kotlinx.datetime.toInstant
import kotlinx.datetime.toLocalDateTime

class ReminderPlannerTest {
    private val zone = TimeZone.UTC
    private val all = Prayer.entries.toSet()
    private val kids = listOf(
        ReminderChild("Ali", salahOn = true, targets = all),
        ReminderChild("Yusuf", salahOn = true, targets = all),
        ReminderChild("Maryam", salahOn = true, targets = setOf(Prayer.FAJR, Prayer.MAGHRIB)),
    )

    /** Fixed adhan times, the same every day. */
    private val times = mapOf(
        Prayer.FAJR to "05:00", Prayer.DHUHR to "12:30", Prayer.ASR to "15:45", Prayer.MAGHRIB to "18:10", Prayer.ISHA to "19:40",
    )
    private fun timesFor(date: LocalDate) = times.mapValues { (_, t) ->
        val (h, m) = t.split(":").map(String::toInt)
        LocalDateTime(date.year, date.month, date.day, h, m).toInstant(zone)
    }
    private fun at(s: String) = Instant.parse(s)

    private fun plan(now: Instant, settings: ReminderSettings = ReminderSettings(), children: List<ReminderChild> = kids, horizon: kotlin.time.Duration = 2.days) =
        ReminderPlanner.plan(now, now.toLocalDateTime(zone).date, horizon, settings, children, ::timesFor)

    @Test fun inPrayerOrderAcrossMidnight() {
        val r = plan(at("2027-01-04T20:00:00Z"), horizon = 1.days)
        assertEquals(listOf(Prayer.FAJR, Prayer.DHUHR, Prayer.ASR, Prayer.MAGHRIB, Prayer.ISHA), r.map { it.prayer })
        assertEquals(at("2027-01-05T05:00:00Z"), r.first().at, "after Isha, the next is tomorrow's Fajr")
        assertEquals(LocalDate(2027, 1, 5), r.first().date)
        assertTrue(r.zipWithNext().all { (a, b) -> a.at < b.at })
    }

    @Test fun onlyFutureAndWithinTheHorizon() {
        val r = plan(at("2027-01-04T12:30:00Z"), horizon = 2.days)
        assertEquals(Prayer.ASR, r.first().prayer, "a prayer exactly now is already past")
        assertTrue(r.last().at <= at("2027-01-06T12:30:00Z"))
        assertEquals(10, r.size)
    }

    @Test fun delayMovesEveryReminder() {
        val r = plan(at("2027-01-04T12:35:00Z"), ReminderSettings(delayMinutes = 10))
        assertEquals(Prayer.DHUHR, r.first().prayer, "Dhuhr plus 10 minutes is still ahead")
        assertEquals(at("2027-01-04T12:40:00Z"), r.first().at)
    }

    @Test fun perPrayerTogglesAndMasterSwitch() {
        val r = plan(at("2027-01-04T00:00:00Z"), ReminderSettings(prayers = setOf(Prayer.FAJR, Prayer.ISHA)))
        assertEquals(setOf(Prayer.FAJR, Prayer.ISHA), r.map { it.prayer }.toSet())
        assertEquals(emptyList(), plan(at("2027-01-04T00:00:00Z"), ReminderSettings(enabled = false)))
    }

    @Test fun namesOnlyChildrenWithThatTarget() {
        val r = plan(at("2027-01-04T00:00:00Z"), horizon = 1.days)
        val fajr = r.first { it.prayer == Prayer.FAJR }
        assertEquals("Fajr is in", fajr.title)
        assertEquals("Check in with Ali, Yusuf and Maryam.", fajr.body)
        assertEquals("Check in with Ali and Yusuf.", r.first { it.prayer == Prayer.ASR }.body)
    }

    @Test fun skipsPrayersNoChildHasAndChildrenWithSalahOff() {
        val children = listOf(
            ReminderChild("Maryam", salahOn = true, targets = setOf(Prayer.MAGHRIB)),
            ReminderChild("Ali", salahOn = false, targets = all),
        )
        val r = plan(at("2027-01-04T00:00:00Z"), children = children, horizon = 1.days)
        assertEquals(listOf(Prayer.MAGHRIB), r.map { it.prayer })
        assertEquals("Check in with Maryam.", r.single().body)
        assertEquals(emptyList(), plan(at("2027-01-04T00:00:00Z"), children = emptyList()))
    }

    @Test fun joinsNamesNaturally() {
        assertEquals("Yusuf", joinNames(listOf("Yusuf")))
        assertEquals("Yusuf and Maryam", joinNames(listOf("Yusuf", "Maryam")))
        assertEquals("Ali, Yusuf and Maryam", joinNames(listOf("Ali", "Yusuf", "Maryam")))
    }

    @Test fun followsTheClocksChangingInTheFamilysZone() {
        // UK clocks go forward at 01:00 UTC on Sunday 28 March 2027.
        val london = TimeZone.of("Europe/London")
        val calc = PrayerTimesCalculator()
        val now = at("2027-03-27T00:00:00Z")
        val r = ReminderPlanner.plan(
            now, now.toLocalDateTime(london).date, 2.days, ReminderSettings(),
            listOf(ReminderChild("Yusuf", true, all)),
        ) { date -> calc.timesFor(date, 51.5074, -0.1278, CalculationMethod.MUSLIM_WORLD_LEAGUE, AsrTime.HANAFI).times }
        val dhuhrs = r.filter { it.prayer == Prayer.DHUHR }
        assertEquals(listOf(LocalDate(2027, 3, 27), LocalDate(2027, 3, 28)), dhuhrs.map { it.date })
        val (sat, sun) = dhuhrs.map { it.at.toLocalDateTime(london) }
        assertEquals(12, sat.hour)
        assertEquals(13, sun.hour, "the same Dhuhr reads an hour later on the clock")
        val gap = dhuhrs[1].at - dhuhrs[0].at
        assertTrue(gap in (24.hours - 2.minutes)..(24.hours), "but only about a day apart in real time: $gap")
    }
}

class ReminderSettingsTest {
    @Test fun defaultsAreAllOnWithNoDelay() {
        val s = ReminderSettingsRepository(InMemorySettingsStore()).settings.value
        assertEquals(ReminderSettings(enabled = true, prayers = Prayer.entries.toSet(), delayMinutes = 0), s)
    }

    @Test fun roundTrip() {
        val store = InMemorySettingsStore()
        val wanted = ReminderSettings(enabled = false, prayers = setOf(Prayer.FAJR, Prayer.ASR), delayMinutes = 20)
        ReminderSettingsRepository(store).update(wanted)
        assertEquals(wanted, ReminderSettingsRepository(store).settings.value)
    }

    @Test fun cardDismissalAndPermissionAskAreRemembered() {
        val store = InMemorySettingsStore()
        ReminderSettingsRepository(store).apply {
            dismissCard()
            askedPermission = true
        }
        val again = ReminderSettingsRepository(store)
        assertTrue(again.cardDismissed.value)
        assertTrue(again.askedPermission)
    }

    @Test fun anUnknownDelayFallsBackToNone() {
        val store = InMemorySettingsStore()
        store.putLong(ReminderSettingsRepository.DELAY, 7)
        assertEquals(0, ReminderSettingsRepository(store).settings.value.delayMinutes)
    }
}
