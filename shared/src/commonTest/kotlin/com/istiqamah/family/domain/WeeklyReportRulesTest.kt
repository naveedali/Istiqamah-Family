package com.istiqamah.family.domain

import kotlinx.datetime.LocalDate
import kotlinx.datetime.LocalDateTime
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue

class ReportWeekTest {
    @Test fun weeksRunMondayToSunday() {
        val week = ReportWeek.of(LocalDate(2026, 12, 27)) // a Sunday
        assertEquals(LocalDate(2026, 12, 21), week.start)
        assertEquals(LocalDate(2026, 12, 27), week.end)
        assertEquals(week, ReportWeek.of(LocalDate(2026, 12, 21)), "Monday is in its own week")
        assertEquals(LocalDate(2026, 12, 28), ReportWeek.of(LocalDate(2026, 12, 28)).start, "the next Monday starts a new week")
        assertFailsWith<IllegalArgumentException> { ReportWeek(LocalDate(2026, 12, 22)) }
    }

    @Test fun titles() {
        assertEquals("Week of 21–27 Dec", ReportWeek(LocalDate(2026, 12, 21)).title)
        assertEquals("Week of 28 Dec – 3 Jan", ReportWeek(LocalDate(2026, 12, 28)).title)
    }

    @Test fun noFutureWeeksAndDaysSoFar() {
        val today = LocalDate(2026, 12, 29) // Tuesday
        val thisWeek = ReportWeek.offset(today, 0)
        assertEquals(LocalDate(2026, 12, 28), thisWeek.start)
        assertFalse(thisWeek.hasNext(today))
        assertTrue(thisWeek.previous().hasNext(today))
        assertEquals(2, thisWeek.daysSoFar(today))
        assertEquals(7, thisWeek.previous().daysSoFar(today))
        assertEquals(LocalDate(2026, 12, 21), ReportWeek.offset(today, 1).start)
    }
}

class PrayerDotsTest {
    @Test fun missedIsHiddenByDefault() {
        assertEquals(PrayerDot.NOT_LOGGED, PrayerDots.dot(SalahStatus.MISSED, approved = true))
        assertEquals(PrayerDot.MISSED, PrayerDots.dot(SalahStatus.MISSED, approved = true, showMissed = true))
    }

    @Test fun onlyApprovedLogsShow() {
        assertEquals(PrayerDot.NOT_LOGGED, PrayerDots.dot(SalahStatus.PRAYED, approved = false))
        assertEquals(PrayerDot.PRAYED, PrayerDots.dot(SalahStatus.PRAYED, approved = true))
        assertEquals(PrayerDot.WITH_FAMILY, PrayerDots.dot(SalahStatus.PRAYED_WITH_FAMILY, approved = true))
        assertEquals(PrayerDot.LATE, PrayerDots.dot(SalahStatus.PRAYED_LATE, approved = true))
        assertEquals(PrayerDot.NOT_LOGGED, PrayerDots.dot(null, approved = false))
    }
}

class WeeklyFocusTest {
    private val all = Prayer.entries.toSet()
    private fun input(
        tracks: Set<Track> = setOf(Track.SALAH, Track.QURAN, Track.SEERAH),
        days: Map<Prayer, Int> = all.associateWith { 7 },
        daysSoFar: Int = 7,
        overdue: Int = 0,
        sinceQuran: Int? = 0,
        stories: Int = 1,
        full: Boolean = false,
    ) = FocusInput("Hassan", tracks, all, daysSoFar, days, overdue, sinceQuran, stories, full)

    @Test fun weakestTargetPrayerComesFirst() {
        val f = WeeklyFocus.pick(input(days = all.associateWith { 7 } + (Prayer.FAJR to 2) + (Prayer.ISHA to 3), overdue = 2))
        assertEquals(FocusKind.PRAYER, f.kind)
        assertEquals("Fajr was logged 2 of 7 days. Try praying Fajr together this week.", f.text)
    }

    @Test fun fajrWinsATie() {
        val f = WeeklyFocus.pick(input(days = all.associateWith { 7 } + (Prayer.ISHA to 1) + (Prayer.FAJR to 1)))
        assertTrue(f.text.startsWith("Fajr"))
    }

    @Test fun fourDaysLoggedIsNotANudge() {
        assertNull(WeeklyFocus.prayer(input(days = all.associateWith { 4 })))
    }

    @Test fun tooEarlyInTheWeekForAPrayerNudge() {
        assertNull(WeeklyFocus.prayer(input(days = all.associateWith { 0 }, daysSoFar = 3)))
        assertEquals(FocusKind.PRAYER, WeeklyFocus.prayer(input(days = all.associateWith { 0 }, daysSoFar = 4))?.kind)
    }

    @Test fun overdueRevisionsNext() {
        val f = WeeklyFocus.pick(input(overdue = 2))
        assertEquals(FocusKind.REVISION, f.kind)
        assertTrue(f.text.startsWith("2 revisions are overdue"))
        assertTrue(WeeklyFocus.pick(input(overdue = 1)).text.startsWith("1 revision is overdue"))
    }

    @Test fun quranGapOfFourDays() {
        assertNull(WeeklyFocus.quranGap(input(sinceQuran = 3)))
        assertEquals("No Quran practice for 4 days. Even a few minutes a day helps it stay in the heart.", WeeklyFocus.pick(input(sinceQuran = 4)).text)
        assertEquals(FocusKind.QURAN_GAP, WeeklyFocus.pick(input(sinceQuran = null)).kind)
    }

    @Test fun noStoryThisWeek() {
        assertEquals(FocusKind.SEERAH, WeeklyFocus.pick(input(stories = 0)).kind)
    }

    @Test fun rulesOnlyApplyToTheChildsTracks() {
        val f = WeeklyFocus.pick(input(tracks = setOf(Track.SALAH), overdue = 3, sinceQuran = null, stories = 0))
        assertEquals(FocusKind.PRAISE, f.kind)
    }

    @Test fun warmPraiseWhenNothingApplies() {
        assertEquals("A Full Lantern Week, MashaAllah! Tell Hassan how proud you are.", WeeklyFocus.pick(input(full = true)).text)
        assertEquals(FocusKind.PRAISE, WeeklyFocus.pick(input()).kind)
    }
}

class ReportReminderTest {
    @Test fun sundayEveningAndMonday() {
        assertNull(ReportReminder.weeksBack(LocalDateTime(2026, 12, 27, 17, 59)))
        assertEquals(0, ReportReminder.weeksBack(LocalDateTime(2026, 12, 27, 18, 0)))
        assertEquals(1, ReportReminder.weeksBack(LocalDateTime(2026, 12, 28, 0, 1)))
        assertEquals(1, ReportReminder.weeksBack(LocalDateTime(2026, 12, 28, 23, 59)))
        assertNull(ReportReminder.weeksBack(LocalDateTime(2026, 12, 29, 9, 0)))
    }
}
