package com.istiqamah.family.data

import com.istiqamah.family.domain.CoachingGuide
import com.istiqamah.family.domain.CoachingProgress
import com.istiqamah.family.domain.ParentTips
import com.istiqamah.family.domain.ReminderSettings
import com.istiqamah.family.domain.TipFrequency
import com.istiqamah.family.domain.TipPlanner
import com.istiqamah.family.domain.TipTime
import com.istiqamah.family.i18n.Language
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotEquals
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue
import kotlin.time.Clock
import kotlin.time.Duration.Companion.days
import kotlin.time.Instant
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.runTest
import kotlinx.datetime.LocalDate
import kotlinx.datetime.TimeZone
import kotlinx.datetime.toLocalDateTime

class CoachingTest {
    private var now = Instant.parse("2027-01-04T10:00:00Z") // A Monday.
    private val clock = object : Clock {
        override fun now() = this@CoachingTest.now
    }
    private val store = InMemorySettingsStore()
    private fun repository() = CoachingRepository(store, clock = clock, timeZone = { TimeZone.UTC })

    @Test fun lessonsAreCompleteAndNumbered() = runTest {
        val lessons = CoachingContent().guide(Language.ENGLISH).lessons
        assertEquals((1..lessons.size).toList(), lessons.map { it.id })
        assertTrue(lessons.all { it.id in CoachingRepository.IDS && (it.teaching == null) == (it.source == null) })
        assertEquals("When a prayer is missed", lessons.first { it.id == CoachingGuide.MISSED_PRAYER_LESSON }.title)
    }

    @Test fun offersOneLessonADayInOrder() = runTest {
        val r = repository()
        assertEquals(1, r.offer.first()?.id)
        r.markRead(1)
        assertNull(r.offer.first(), "one a day")
        now += 1.days
        val reopened = repository()
        assertEquals(2, reopened.offer.first()?.id, "remembered after a restart")
        reopened.hideOffer()
        assertNull(reopened.offer.first())
        now += CoachingProgress.HIDE_DAYS.days
        reopened.refreshDay()
        assertEquals(2, reopened.offer.first()?.id)
        reopened.lessons.first().forEach { reopened.markRead(it.id) }
        now += 1.days
        reopened.refreshDay()
        assertNull(reopened.offer.first(), "nothing left to offer")
    }

    @Test fun kindWordsAfterAMissedPrayerComeOnceADay() {
        val r = repository()
        assertNotNull(r.wordsAfterMissed())
        assertNull(r.wordsAfterMissed())
        now += 1.days
        assertNotNull(r.wordsAfterMissed())
    }

    private fun plan(settings: ReminderSettings = ReminderSettings(), lastOpened: LocalDate? = null, zone: TimeZone = TimeZone.UTC) =
        TipPlanner.plan(now, zone, settings, lastOpened)

    @Test fun tipsFollowTheChosenDaysAndTime() {
        val three = plan()
        assertEquals(6, three.size)
        assertEquals(Instant.parse("2027-01-04T20:00:00Z"), three.first().at)
        assertTrue(three.all { it.prayer == null })
        assertEquals(2, plan(ReminderSettings(tips = TipFrequency.WEEKLY)).size, "a weekly tip is always planned")
        assertEquals(14, plan(ReminderSettings(tips = TipFrequency.DAILY)).size)
        assertEquals(emptyList(), plan(ReminderSettings(tips = TipFrequency.OFF)))
        assertEquals(6, plan(ReminderSettings(enabled = false)).size, "prayer reminders can be off on their own")
        val morning = plan(ReminderSettings(tipTime = TipTime.MORNING))
        assertEquals(Instant.parse("2027-01-06T09:00:00Z"), morning.first().at, "today's 9:00 has passed")
        val karachi = TimeZone.of("Asia/Karachi")
        assertEquals(20, plan(zone = karachi).first().at.toLocalDateTime(karachi).hour)
    }

    @Test fun oneKindTipAfterQuietDays() {
        val opened = LocalDate(2027, 1, 4)
        val kind = plan(lastOpened = opened).filter { it.title == ParentTips.welcomeBackTitle }
        assertEquals(listOf(LocalDate(2027, 1, 8)), kind.map { it.date }, "the first tip at least 3 days later")
        now += 5.days
        assertEquals(0, plan(lastOpened = opened).count { it.title == ParentTips.welcomeBackTitle }, "not repeated when planned again")
        TipFrequency.entries.filter { it != TipFrequency.OFF }.forEach { f ->
            now = Instant.parse("2027-01-04T10:00:00Z")
            assertEquals(1, plan(ReminderSettings(tips = f), opened).count { it.title == ParentTips.welcomeBackTitle }, "$f")
        }
    }

    @Test fun weeklyTipsGoThroughThemAll() {
        assertNotEquals(0, ParentTips.tips.size % 7)
        val first = LocalDate(2027, 1, 1).toEpochDays()
        assertEquals(ParentTips.tips.size, ParentTips.tips.indices.map { ParentTips.tipFor(LocalDate.fromEpochDays(first + 7 * it)) }.toSet().size)
    }

    @Test fun tipSettingsAreRemembered() {
        val chosen = ReminderSettings(tips = TipFrequency.WEEKLY, tipTime = TipTime.AFTERNOON)
        ReminderSettingsRepository(store).run {
            update(chosen)
            markOpened(LocalDate(2027, 1, 4))
        }
        val again = ReminderSettingsRepository(store)
        assertEquals(chosen, again.settings.value)
        assertEquals(LocalDate(2027, 1, 4), again.lastOpened.value)
    }
}
