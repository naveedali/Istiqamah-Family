package com.istiqamah.family.data

import androidx.room.immediateTransaction
import androidx.room.useWriterConnection
import com.istiqamah.family.data.db.AppDatabase
import com.istiqamah.family.data.db.ChildEntity
import com.istiqamah.family.data.db.ChildStarTotals
import com.istiqamah.family.data.db.RedemptionEntity
import com.istiqamah.family.data.db.RewardEntity
import com.istiqamah.family.data.db.StarLedgerEntity
import com.istiqamah.family.domain.AgeBand
import com.istiqamah.family.domain.RedemptionStatus
import com.istiqamah.family.domain.RewardDraft
import com.istiqamah.family.domain.RewardRules
import com.istiqamah.family.domain.RewardScope
import com.istiqamah.family.domain.StarSource
import com.istiqamah.family.i18n.joinNames
import com.istiqamah.family.i18n.t
import kotlin.time.Clock
import kotlin.time.Instant
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.combine
import kotlinx.datetime.LocalDate
import kotlinx.datetime.TimeZone
import kotlinx.datetime.toLocalDateTime

/** What happened when a parent approved a request. */
sealed interface ApproveResult {
    data object Approved : ApproveResult

    /** The balance no longer covers the price; the request stays pending for the parent to decide. */
    data class NotEnoughStars(val balance: Int, val price: Int) : ApproveResult

    data object NotPending : ApproveResult
}

/**
 * Parent rewards. Children ask; parents approve. Only an approved redemption spends stars, as one
 * SPEND ledger entry, so earned, spent and balance always come from the ledger.
 */
class RewardsRepository(
    private val db: AppDatabase,
    private val family: FamilyRepository,
    private val clock: Clock = Clock.System,
    private val timeZone: () -> TimeZone = { TimeZone.currentSystemDefault() },
) {
    private val childDao = db.childDao()
    private val rewardDao = db.rewardDao()
    private val ledgerDao = db.starLedgerDao()

    private fun nowMs(): Long = clock.now().toEpochMilliseconds()
    fun today(): LocalDate = clock.now().toLocalDateTime(timeZone()).date

    // ---- Parent: rewards ---------------------------------------------------------------------

    suspend fun addReward(draft: RewardDraft): Long = write { insert(draft) }

    suspend fun addRewards(drafts: List<RewardDraft>) = write { drafts.forEach { insert(it) } }

    suspend fun updateReward(id: Long, draft: RewardDraft) = write {
        val reward = requireNotNull(rewardDao.reward(id)) { "No reward $id" }
        validate(draft)
        rewardDao.updateReward(
            reward.copy(title = RewardRules.storedTitle(draft.title.trim()), emoji = draft.emoji, price = draft.price, scope = draft.scope, childId = draft.childId.takeIf { draft.scope == RewardScope.CHILD }),
        )
    }

    /** Archived rewards leave the shop. Their pending requests are declined; no stars move. */
    suspend fun archiveReward(id: Long) = write {
        val reward = requireNotNull(rewardDao.reward(id)) { "No reward $id" }
        rewardDao.updateReward(reward.copy(active = false))
        rewardDao.pendingForReward(id).forEach { rewardDao.updateRedemption(it.copy(status = RedemptionStatus.DECLINED, decidedAt = nowMs())) }
    }

    /** The fading tip's one tap: only this child's own rewards, never shared ones or goals. */
    suspend fun raiseChildPrices(childId: Long): Int = write {
        val rewards = rewardDao.childRewards(childId)
        rewards.forEach { rewardDao.updateReward(it.copy(price = RewardRules.raisedPrice(it.price))) }
        rewards.size
    }

    private suspend fun insert(draft: RewardDraft): Long {
        validate(draft)
        return rewardDao.insertReward(
            RewardEntity(
                title = RewardRules.storedTitle(draft.title.trim()),
                emoji = draft.emoji,
                price = draft.price,
                scope = draft.scope,
                childId = draft.childId.takeIf { draft.scope == RewardScope.CHILD },
                createdAt = nowMs(),
            ),
        )
    }

    private suspend fun validate(draft: RewardDraft) {
        require(draft.title.isNotBlank()) { t("Give the reward a name") }
        require(RewardRules.isValidPrice(draft.price)) { t("Price must be between 1 and {0} stars", RewardRules.MAX_PRICE) }
        if (draft.scope == RewardScope.CHILD) {
            requireNotNull(draft.childId?.let { childDao.get(it) }) { t("Choose which child this reward is for") }
        }
    }

    // ---- Child: asking -----------------------------------------------------------------------

    /** Asks to redeem a reward. Nothing is spent until a parent approves. */
    suspend fun requestRedemption(childId: Long, rewardId: Long): Long = write {
        val reward = requireNotNull(rewardDao.reward(rewardId)) { "No reward $rewardId" }
        require(reward.scope != RewardScope.FAMILY_GOAL) { "Family goals take stars with Add stars" }
        ask(childId, reward, reward.price)
    }

    /** Adds stars to a family goal, waiting for a parent's approval like any request. */
    suspend fun contribute(childId: Long, rewardId: Long, stars: Int): Long = write {
        val reward = requireNotNull(rewardDao.reward(rewardId)) { "No reward $rewardId" }
        require(reward.scope == RewardScope.FAMILY_GOAL) { "Only family goals take contributions" }
        require(stars > 0) { t("Add at least one star") }
        ask(childId, reward, stars)
    }

    private suspend fun ask(childId: Long, reward: RewardEntity, stars: Int): Long {
        requireNotNull(childDao.get(childId)) { "No child $childId" }
        require(reward.active) { t("That reward isn't available any more") }
        require(RewardRules.isVisibleTo(reward.scope, reward.childId, childId)) { t("That reward is for someone else") }
        val pending = rewardDao.pendingFor(childId)
        require(pending.none { it.rewardId == reward.id }) { t("Already waiting for Baba or Mama") }
        val available = ledgerDao.balance(childId) - pending.sumOf { it.price }
        require(stars <= available) { t("Not enough stars yet") }
        return rewardDao.insertRedemption(RedemptionEntity(rewardId = reward.id, childId = childId, price = stars, requestedAt = nowMs()))
    }

    // ---- Parent: deciding --------------------------------------------------------------------

    /** Re-checks the balance, then spends: one SPEND entry of -price, keyed by the redemption. */
    suspend fun approve(redemptionId: Long): ApproveResult = write {
        val redemption = rewardDao.redemption(redemptionId)
        if (redemption == null || redemption.status != RedemptionStatus.PENDING) return@write ApproveResult.NotPending
        val balance = ledgerDao.balance(redemption.childId)
        if (balance < redemption.price) return@write ApproveResult.NotEnoughStars(balance, redemption.price)
        ledgerDao.put(
            StarLedgerEntity(
                childId = redemption.childId,
                date = today(),
                source = StarSource.SPEND,
                sourceId = spendSourceId(redemption.id),
                stars = -redemption.price,
            ),
        )
        rewardDao.updateRedemption(redemption.copy(status = RedemptionStatus.APPROVED, decidedAt = nowMs()))
        ApproveResult.Approved
    }

    /** "Not now": no stars move. */
    suspend fun decline(redemptionId: Long) = write {
        val redemption = rewardDao.redemption(redemptionId) ?: return@write
        if (redemption.status == RedemptionStatus.PENDING) {
            rewardDao.updateRedemption(redemption.copy(status = RedemptionStatus.DECLINED, decidedAt = nowMs()))
        }
    }

    // ---- Read models -------------------------------------------------------------------------

    /** Prayer logs and reward requests waiting for a parent, oldest first. */
    val pending: Flow<List<PendingItem>> = combine(
        family.pendingApprovals,
        rewardDao.observeRedemptions(),
        rewardDao.observeRewards(),
        childDao.observeAll(),
        ledgerDao.observeBalances(),
    ) { prayers, redemptions, rewards, kids, balances ->
        val rewardBy = rewards.associateBy { it.id }
        val kidBy = kids.associateBy { it.id }
        val balanceBy = balances.associate { it.childId to it.balance }
        val requests = redemptions.filter { it.status == RedemptionStatus.PENDING }.mapNotNull { r ->
            val reward = rewardBy[r.rewardId] ?: return@mapNotNull null
            val child = kidBy[r.childId] ?: return@mapNotNull null
            PendingItem.Redemption(r, reward, child, balanceBy[r.childId] ?: 0)
        }
        (prayers.map { PendingItem.Prayer(it) } + requests).sortedBy { it.at }
    }

    /** Everything the parent Rewards screen shows. */
    val overview: Flow<RewardsOverview> = combine(
        rewardDao.observeRewards(),
        rewardDao.observeRedemptions(),
        childDao.observeAll(),
        ledgerDao.observeTotals(),
    ) { rewards, redemptions, kids, totals ->
        val totalsBy = totals.associateBy { it.childId }
        val rewardBy = rewards.associateBy { it.id }
        val year = today().year
        RewardsOverview(
            rewards = rewards.filter { it.active },
            goals = rewards.filter { it.active && it.scope == RewardScope.FAMILY_GOAL }.map { goalProgress(it, redemptions) },
            children = kids.map { ChildRewardSummary(it, totalsBy[it.id] ?: ChildStarTotals(it.id, 0, 0)) },
            recentSpending = redemptions.filter { it.status == RedemptionStatus.APPROVED }.take(10).mapNotNull { r ->
                val reward = rewardBy[r.rewardId] ?: return@mapNotNull null
                val child = kids.firstOrNull { it.id == r.childId } ?: return@mapNotNull null
                SpendingLine(child.name, reward.emoji, reward.title, r.price, Instant.fromEpochMilliseconds(r.decidedAt ?: r.requestedAt))
            },
            fadingTips = kids.filter { AgeBand.ageOf(it.birthYear, year) >= RewardRules.FADING_AGE }.map { child ->
                FadingTip(child, rewards.count { it.active && it.scope == RewardScope.CHILD && it.childId == child.id })
            },
        )
    }

    /** The kid shop for one child: what they can see, what they're waiting for, and their balance. */
    fun shop(childId: Long): Flow<KidShop?> = combine(
        childDao.observe(childId),
        rewardDao.observeRewards(),
        rewardDao.observeRedemptions(),
        ledgerDao.observeBalance(childId),
    ) { child, rewards, redemptions, balance ->
        child ?: return@combine null
        val mine = redemptions.filter { it.childId == childId && it.status == RedemptionStatus.PENDING }
        val available = balance - mine.sumOf { it.price }
        val visible = rewards.filter { it.active && RewardRules.isVisibleTo(it.scope, it.childId, childId) }
        KidShop(
            child = child,
            balance = balance,
            available = available,
            items = visible.filter { it.scope != RewardScope.FAMILY_GOAL }.map { reward ->
                ShopItem(reward, waiting = mine.any { it.rewardId == reward.id })
            },
            goals = visible.filter { it.scope == RewardScope.FAMILY_GOAL }.map { reward ->
                GoalItem(goalProgress(reward, redemptions), waitingStars = mine.firstOrNull { it.rewardId == reward.id }?.price)
            },
        )
    }

    private fun goalProgress(goal: RewardEntity, redemptions: List<RedemptionEntity>): GoalProgress {
        val forGoal = redemptions.filter { it.rewardId == goal.id }
        return GoalProgress(
            reward = goal,
            pooled = forGoal.filter { it.status == RedemptionStatus.APPROVED }.sumOf { it.price },
            pending = forGoal.filter { it.status == RedemptionStatus.PENDING }.sumOf { it.price },
        )
    }

    private suspend fun <T> write(block: suspend () -> T): T =
        db.useWriterConnection { tx -> tx.immediateTransaction { block() } }

    companion object {
        fun spendSourceId(redemptionId: Long) = "redemption:$redemptionId"
    }
}

sealed interface PendingItem {
    val at: Long
    val child: ChildEntity

    data class Prayer(val approval: PendingApproval) : PendingItem {
        override val at: Long get() = approval.log.loggedAtEpochMs
        override val child: ChildEntity get() = approval.child
    }

    data class Redemption(val redemption: RedemptionEntity, val reward: RewardEntity, override val child: ChildEntity, val balance: Int) : PendingItem {
        override val at: Long get() = redemption.requestedAt
        val isContribution: Boolean get() = reward.scope == RewardScope.FAMILY_GOAL
    }
}

/**
 * The dashboard banner: "Ali asked to log Dhuhr and redeem ‘Park trip’", plus "and N more"
 * for requests from other children.
 */
fun pendingSummary(items: List<PendingItem>): String? {
    val first = items.firstOrNull() ?: return null
    val theirs = items.filter { it.child.id == first.child.id }
    val asks = theirs.map { item ->
        when (item) {
            is PendingItem.Prayer -> t("log {0}", item.approval.log.prayer.displayName)
            is PendingItem.Redemption ->
                if (item.isContribution) t("add {0} stars to ‘{1}’", item.redemption.price, RewardRules.displayTitle(item.reward.title))
                else t("redeem ‘{0}’", RewardRules.displayTitle(item.reward.title))
        }
    }
    val others = items.size - theirs.size
    return if (others > 0) t("{0} asked to {1} · {2} more", first.child.name, joinNames(asks), others)
    else t("{0} asked to {1}", first.child.name, joinNames(asks))
}

data class GoalProgress(val reward: RewardEntity, val pooled: Int, val pending: Int) {
    val target: Int get() = reward.price
    val remaining: Int get() = (target - pooled).coerceAtLeast(0)
    val reached: Boolean get() = pooled >= target
    val fraction: Float get() = if (target == 0) 1f else (pooled.toFloat() / target).coerceIn(0f, 1f)
}

data class ChildRewardSummary(val child: ChildEntity, val totals: ChildStarTotals)
data class SpendingLine(val childName: String, val emoji: String, val title: String, val stars: Int, val at: Instant)
data class FadingTip(val child: ChildEntity, val childRewardCount: Int)

data class RewardsOverview(
    val rewards: List<RewardEntity>,
    val goals: List<GoalProgress>,
    val children: List<ChildRewardSummary>,
    val recentSpending: List<SpendingLine>,
    val fadingTips: List<FadingTip>,
) {
    val shared: List<RewardEntity> get() = rewards.filter { it.scope == RewardScope.SHARED }
    fun forChild(childId: Long): List<RewardEntity> = rewards.filter { it.scope == RewardScope.CHILD && it.childId == childId }
}

data class ShopItem(val reward: RewardEntity, val waiting: Boolean)
data class GoalItem(val progress: GoalProgress, val waitingStars: Int?)

data class KidShop(
    val child: ChildEntity,
    val balance: Int,
    /** Balance less what is already waiting for approval. */
    val available: Int,
    val items: List<ShopItem>,
    val goals: List<GoalItem>,
) {
    fun canAfford(item: ShopItem): Boolean = !item.waiting && item.reward.price <= available

    /** Most a child can add to a goal: their free stars, and no more than the goal still needs. */
    fun maxContribution(goal: GoalItem): Int =
        if (goal.waitingStars != null) 0 else minOf(available, goal.progress.remaining - goal.progress.pending).coerceAtLeast(0)
}
