package com.istiqamah.family.domain

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue
import kotlin.time.Clock
import kotlin.time.Duration.Companion.minutes
import kotlin.time.Duration.Companion.seconds
import kotlin.time.Instant

class ParentUnlockTest {
    private var now = Instant.parse("2026-12-29T16:00:00Z")
    private val clock = object : Clock {
        override fun now(): Instant = this@ParentUnlockTest.now
    }
    private val unlock = ParentUnlock(clock)

    @Test fun lockedUntilThePinIsEntered() {
        assertFalse(unlock.isUnlocked())
        assertFalse(unlock.tryPass(), "the first parent action asks for the PIN")
    }

    @Test fun staysUnlockedForFiveMinutesSinceTheLastAction() {
        unlock.unlock()
        now += 4.minutes
        assertTrue(unlock.tryPass(), "a second action needs no PIN")
        now += 4.minutes
        assertTrue(unlock.tryPass(), "each action restarts the 5 minutes")
        now += 5.minutes
        assertFalse(unlock.tryPass(), "5 minutes with nothing done locks it")
        assertNull(unlock.until.value)
    }

    @Test fun expiresExactlyAtTheWindow() {
        unlock.unlock()
        now += 5.minutes - 1.seconds
        assertTrue(unlock.isUnlocked())
        now += 1.seconds
        assertFalse(unlock.isUnlocked())
    }

    @Test fun lockEndsItAtOnce() {
        // Called when kid mode opens, when the app is backgrounded, and by "Lock now".
        unlock.unlock()
        unlock.lock()
        assertFalse(unlock.tryPass())
        assertNull(unlock.until.value)
    }

    @Test fun untilShowsWhenItEnds() {
        unlock.unlock()
        assertEquals(now + 5.minutes, unlock.until.value)
    }
}

class QuranTabStateTest {
    @Test fun thePlanTabLogsAndOffersNoSwitch() {
        val tab = QuranTabState(viewed = QuranMode.HIFZ, plan = QuranMode.HIFZ)
        assertTrue(tab.isCurrentPlan)
        assertTrue(tab.canLog)
        assertNull(tab.changeLabel("Hassan"))
    }

    @Test fun otherTabsAreViewOnlyWithAnExplicitSwitch() {
        val tab = QuranTabState(viewed = QuranMode.READING, plan = QuranMode.QAIDA)
        assertFalse(tab.isCurrentPlan)
        assertFalse(tab.canLog, "looking at a tab never changes or logs the plan")
        assertEquals("Make Reading Hassan's daily plan", tab.changeLabel("Hassan"))
        assertTrue("progress in Qaida, Reading and Hifz is all kept" in tab.confirmText("Hassan"))
    }
}
