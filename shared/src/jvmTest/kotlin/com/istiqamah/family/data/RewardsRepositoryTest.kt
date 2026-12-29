package com.istiqamah.family.data

import androidx.room.Room
import com.istiqamah.family.data.db.AppDatabase
import com.istiqamah.family.data.db.configured
import com.istiqamah.family.domain.Avatar
import com.istiqamah.family.domain.LoggedBy
import com.istiqamah.family.domain.Prayer
import com.istiqamah.family.domain.RedemptionStatus
import com.istiqamah.family.domain.RewardDraft
import com.istiqamah.family.domain.RewardRules
import com.istiqamah.family.domain.RewardScope
import com.istiqamah.family.domain.SalahStatus
import com.istiqamah.family.domain.StarSource
import com.istiqamah.family.prayer.Cities
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.runTest
import kotlinx.datetime.TimeZone
import kotlin.test.AfterTest
import kotlin.test.BeforeTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertIs
import kotlin.test.assertNotNull
import kotlin.test.assertTrue
import kotlin.time.Clock
import kotlin.time.Duration.Companion.minutes
import kotlin.time.Instant

class RewardsRepositoryTest {
    private var now = Instant.parse("2026-12-20T14:00:00Z")
    private val clock = object : Clock {
        override fun now(): Instant = this@RewardsRepositoryTest.now
    }
    private lateinit var db: AppDatabase
    private lateinit var family: FamilyRepository
    private lateinit var rewards: RewardsRepository
    private var ali = 0L
    private var yusuf = 0L

    @BeforeTest fun setUp() = runTest {
        db = Room.inMemoryDatabaseBuilder<AppDatabase>().configured()
        family = FamilyRepository(db, clock, { TimeZone.UTC })
        rewards = RewardsRepository(db, family, clock, { TimeZone.UTC })
        family.completeSetup(
            pin = "1234",
            city = Cities.all.first { it.name == "London" },
            children = listOf(ChildDraft("Ali", Avatar.STAR, birthYear = 2015), ChildDraft("Yusuf", Avatar.MOON, birthYear = 2018)),
        )
        val ids = db.childDao().getAll().associate { it.name to it.id }
        ali = ids.getValue("Ali")
        yusuf = ids.getValue("Yusuf")
    }

    @AfterTest fun tearDown() = db.close()

    /** Gives a child stars through the ledger, as earning would. */
    private suspend fun give(childId: Long, stars: Int) {
        db.starLedgerDao().put(
            com.istiqamah.family.data.db.StarLedgerEntity(childId = childId, date = rewards.today(), source = StarSource.GOOD_DEED, sourceId = "test-${childId}-$stars", stars = stars),
        )
    }

    private suspend fun totals(childId: Long) = db.starLedgerDao().observeTotals().first().first { it.childId == childId }
    private suspend fun shared(title: String = "Park trip", price: Int = 80) =
        rewards.addReward(RewardDraft(title, "🌳", price, RewardScope.SHARED))

    @Test fun approvingSpendsStarsAndKeepsHistory() = runTest {
        give(ali, 86)
        val park = shared()
        val id = rewards.requestRedemption(ali, park)
        assertEquals(86, totals(ali).balance, "asking spends nothing")
        assertIs<ApproveResult.Approved>(rewards.approve(id))
        val t = totals(ali)
        assertEquals(86, t.earned)
        assertEquals(80, t.spent)
        assertEquals(6, t.balance)
        val spend = db.starLedgerDao().observeHistory(ali).first().single { it.source == StarSource.SPEND }
        assertEquals(-80, spend.stars)
        assertEquals(RewardsRepository.spendSourceId(id), spend.sourceId)
        assertEquals("Park trip", rewards.overview.first().recentSpending.single().title)
        assertIs<ApproveResult.NotPending>(rewards.approve(id), "approving twice spends once")
        assertEquals(80, totals(ali).spent)
    }

    @Test fun decliningMovesNoStars() = runTest {
        give(ali, 100)
        val id = rewards.requestRedemption(ali, shared())
        rewards.decline(id)
        assertEquals(RedemptionStatus.DECLINED, db.rewardDao().redemption(id)?.status)
        assertEquals(0, totals(ali).spent)
        assertEquals(100, totals(ali).balance)
    }

    @Test fun approvalRechecksTheBalance() = runTest {
        give(ali, 50)
        val book = shared("New Islamic book", 40)
        val id = rewards.requestRedemption(ali, book)
        // The stars were spent elsewhere before the parent got to it.
        db.starLedgerDao().put(com.istiqamah.family.data.db.StarLedgerEntity(childId = ali, date = rewards.today(), source = StarSource.SPEND, sourceId = "other", stars = -20))
        val result = assertIs<ApproveResult.NotEnoughStars>(rewards.approve(id))
        assertEquals(30, result.balance)
        assertEquals(RedemptionStatus.PENDING, db.rewardDao().redemption(id)?.status, "left for the parent to decide")
        assertTrue(totals(ali).balance >= 0, "nothing else goes negative")
    }

    @Test fun noDuplicatePendingRequestAndNoAskingBeyondTheBalance() = runTest {
        give(ali, 100)
        val park = shared()
        rewards.requestRedemption(ali, park)
        assertFailsWith<IllegalArgumentException> { rewards.requestRedemption(ali, park) }
        val dinner = shared("Choose Friday dinner", 40)
        assertFailsWith<IllegalArgumentException>("80 is already waiting, so only 20 are free") { rewards.requestRedemption(ali, dinner) }
        give(yusuf, 90)
        rewards.requestRedemption(yusuf, park) // shared: each child redeems on their own
    }

    @Test fun childRewardsAreOnlyForThatChild() = runTest {
        give(yusuf, 100)
        val bike = rewards.addReward(RewardDraft("Bike ride with Baba", "🚲", 30, RewardScope.CHILD, ali))
        assertFailsWith<IllegalArgumentException> { rewards.requestRedemption(yusuf, bike) }
        assertTrue(rewards.shop(yusuf).first()!!.items.none { it.reward.id == bike })
        assertTrue(rewards.shop(ali).first()!!.items.any { it.reward.id == bike })
    }

    @Test fun familyGoalPoolsApprovedContributions() = runTest {
        give(ali, 100)
        give(yusuf, 60)
        val outing = rewards.addReward(RewardDraft("Family outing", "🏕️", 300, RewardScope.FAMILY_GOAL))
        assertFailsWith<IllegalArgumentException> { rewards.requestRedemption(ali, outing) }
        val a = rewards.contribute(ali, outing, 70)
        val y = rewards.contribute(yusuf, outing, 50)
        assertFailsWith<IllegalArgumentException> { rewards.contribute(yusuf, outing, 5) }
        assertFailsWith<IllegalArgumentException> { rewards.contribute(ali, outing, 0) }

        var goal = rewards.overview.first().goals.single()
        assertEquals(0, goal.pooled)
        assertEquals(120, goal.pending)
        rewards.approve(a)
        rewards.approve(y)
        goal = rewards.overview.first().goals.single()
        assertEquals(120, goal.pooled)
        assertEquals(180, goal.remaining)
        assertEquals(0.4f, goal.fraction)
        assertEquals(30, totals(ali).balance)
        assertEquals(10, totals(yusuf).balance)
        val shop = assertNotNull(rewards.shop(ali).first())
        assertEquals(30, shop.maxContribution(shop.goals.single()), "limited to the child's balance")
    }

    @Test fun raisingPricesOnlyTouchesThatChildsOwnRewards() = runTest {
        val bike = rewards.addReward(RewardDraft("Bike ride", "🚲", 40, RewardScope.CHILD, ali))
        val yusufs = rewards.addReward(RewardDraft("Ice cream", "🍦", 40, RewardScope.CHILD, yusuf))
        val park = shared(price = 80)
        assertEquals(1, rewards.raiseChildPrices(ali))
        assertEquals(50, db.rewardDao().reward(bike)?.price)
        assertEquals(40, db.rewardDao().reward(yusufs)?.price)
        assertEquals(80, db.rewardDao().reward(park)?.price)
        val tips = rewards.overview.first().fadingTips
        assertEquals(listOf("Ali"), tips.map { it.child.name }, "Ali is 11; Yusuf is 8")
    }

    @Test fun archivingDeclinesPendingRequests() = runTest {
        give(ali, 100)
        val park = shared()
        val id = rewards.requestRedemption(ali, park)
        rewards.archiveReward(park)
        assertEquals(RedemptionStatus.DECLINED, db.rewardDao().redemption(id)?.status)
        assertTrue(rewards.shop(ali).first()!!.items.isEmpty())
        assertFailsWith<IllegalArgumentException> { rewards.requestRedemption(ali, park) }
    }

    @Test fun pendingListMergesPrayersAndRequestsInOrder() = runTest {
        give(ali, 100)
        family.setSelfLogging(ali, true)
        family.logSalah(ali, Prayer.DHUHR, SalahStatus.PRAYED_WITH_FAMILY, LoggedBy.CHILD)
        now += 5.minutes
        val park = shared()
        rewards.requestRedemption(ali, park)
        val items = rewards.pending.first()
        assertEquals(2, items.size)
        assertIs<PendingItem.Prayer>(items[0])
        val request = assertIs<PendingItem.Redemption>(items[1])
        assertEquals(100, request.balance)
        assertEquals("Ali asked to log Dhuhr and redeem ‘Park trip’", pendingSummary(items))

        give(yusuf, 50)
        val outing = rewards.addReward(RewardDraft("Family outing", "🏕️", 300, RewardScope.FAMILY_GOAL))
        rewards.contribute(yusuf, outing, 20)
        assertEquals("Ali asked to log Dhuhr and redeem ‘Park trip’ · 1 more", pendingSummary(rewards.pending.first()))
    }

    @Test fun firstRunRewardsAreSavedWithSetup() = runTest {
        val db2 = Room.inMemoryDatabaseBuilder<AppDatabase>().configured()
        try {
            FamilyRepository(db2, clock, { TimeZone.UTC }).completeSetup(
                pin = "1234",
                city = Cities.all.first { it.name == "London" },
                children = listOf(ChildDraft("Maryam", Avatar.FLOWER, birthYear = 2020)),
                rewards = RewardRules.SUGGESTIONS.take(2) + RewardRules.SUGGESTIONS.last().copy(price = 250),
            )
            val saved = db2.rewardDao().observeRewards().first()
            assertEquals(listOf(40, 80, 250), saved.map { it.price })
            assertEquals(RewardScope.FAMILY_GOAL, saved.last().scope)
        } finally {
            db2.close()
        }
    }

    @Test fun invalidRewardsAreRefused() = runTest {
        assertFailsWith<IllegalArgumentException> { rewards.addReward(RewardDraft(" ", "🎁", 10, RewardScope.SHARED)) }
        assertFailsWith<IllegalArgumentException> { rewards.addReward(RewardDraft("Gift", "🎁", 0, RewardScope.SHARED)) }
        assertFailsWith<IllegalArgumentException> { rewards.addReward(RewardDraft("Gift", "🎁", 10, RewardScope.CHILD, null)) }
    }
}
