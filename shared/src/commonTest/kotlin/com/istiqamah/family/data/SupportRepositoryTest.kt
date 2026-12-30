package com.istiqamah.family.data

import com.istiqamah.family.domain.SupportTiming
import com.istiqamah.family.domain.SupportTip
import com.istiqamah.family.domain.TipOutcome
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.runTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue
import kotlin.time.Clock
import kotlin.time.Duration
import kotlin.time.Duration.Companion.days
import kotlin.time.Duration.Companion.hours
import kotlin.time.Instant

class FakeSupportStore(var outcome: TipOutcome = TipOutcome.THANKS, var settles: Boolean = true) : SupportStore {
    override val completedTips = MutableSharedFlow<String>()
    var settleCalls = 0
    override suspend fun tips() = listOf(SupportTip("support_small", "£1.99"))
    override suspend fun buy(productId: String) = outcome
    override suspend fun settle(): Boolean {
        settleCalls++
        return settles
    }
}

class SupportRepositoryTest {
    private val clock = object : Clock {
        var time = Instant.parse("2026-12-30T10:00:00Z")
        override fun now() = time
    }
    private val settings = InMemorySettingsStore()
    private val store = FakeSupportStore()

    /** A new one each time, as after an app restart. */
    private fun open() = SupportRepository(settings, store, clock).also { it.refreshReminder() }
    private fun showsAfter(wait: Duration): Boolean {
        clock.time += wait
        return open().reminderVisible.value
    }

    @Test fun firstAskComesAfter30DaysAndSurvivesRestarts() {
        assertFalse(open().reminderVisible.value)
        assertFalse(showsAfter(30.days - 1.hours))
        assertTrue(showsAfter(1.hours))
        assertTrue(showsAfter(1.days), "it stays up while nobody has answered")
    }

    @Test fun anIgnoredAskGoesAwayAndReturnsAfter90Days() {
        open()
        assertTrue(showsAfter(30.days))
        assertFalse(showsAfter(SupportTiming.VISIBLE_FOR))
        assertFalse(showsAfter(82.days))
        assertTrue(showsAfter(1.days), "90 days after it first appeared")
    }

    @Test fun maybeLaterHidesItFor90Days() {
        open()
        clock.time += 30.days
        val repo = open()
        repo.dismissReminder()
        assertFalse(repo.reminderVisible.value)
        assertFalse(showsAfter(1.days))
        assertFalse(showsAfter(88.days))
        assertTrue(showsAfter(1.days))
    }

    @Test fun dontAskAgainIsForGood() {
        open()
        clock.time += 30.days
        val repo = open()
        repo.neverAskAgain()
        assertFalse(repo.reminderVisible.value)
        assertFalse(showsAfter(1000.days))
    }

    @Test fun aTipStopsTheAskingForGood() = runTest {
        val repo = open()
        assertEquals(TipOutcome.THANKS, repo.buy("support_small"))
        assertTrue(repo.hasTipped.value)
        assertTrue(open().hasTipped.value)
        assertFalse(showsAfter(1000.days))
        assertNull(settings.getLong(SupportRepository.UNSETTLED))
    }

    @Test fun cancelledFailedAndPendingTipsDontCountAsTips() = runTest {
        val repo = open()
        for (outcome in listOf(TipOutcome.CANCELLED, TipOutcome.FAILED, TipOutcome.PENDING)) {
            store.outcome = outcome
            assertEquals(outcome, repo.buy("support_small"))
            assertFalse(repo.hasTipped.value)
        }
        assertTrue(showsAfter(30.days))
    }

    @OptIn(ExperimentalCoroutinesApi::class)
    @Test fun aPendingTipIsSettledOnTheNextLaunchAndThenCounts() = runTest {
        store.outcome = TipOutcome.PENDING
        store.settles = false
        open().buy("support_small")
        assertEquals(1, store.settleCalls)

        store.settles = true
        val next = open()
        val job = launch(UnconfinedTestDispatcher(testScheduler)) { next.keepSettled() }
        assertEquals(2, store.settleCalls)
        assertNull(settings.getLong(SupportRepository.UNSETTLED))
        store.completedTips.emit("support_small")
        assertTrue(next.hasTipped.value)
        job.cancel()
    }

    @OptIn(ExperimentalCoroutinesApi::class)
    @Test fun theStoreIsNotContactedAtLaunchWithoutAnUnfinishedTip() = runTest {
        val job = launch(UnconfinedTestDispatcher(testScheduler)) { open().keepSettled() }
        assertEquals(0, store.settleCalls)
        job.cancel()
    }
}
