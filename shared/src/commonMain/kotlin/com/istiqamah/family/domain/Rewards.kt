package com.istiqamah.family.domain

/**
 * Who can see a reward. [CHILD] is one child's own; [SHARED] is open to every child, each
 * redeeming on their own; [FAMILY_GOAL] is a pooled target the children add stars to together.
 */
enum class RewardScope { CHILD, SHARED, FAMILY_GOAL }

enum class RedemptionStatus { PENDING, APPROVED, DECLINED }

/** A reward the parent sets up, before it is saved. */
data class RewardDraft(
    val title: String,
    val emoji: String,
    val price: Int,
    val scope: RewardScope,
    val childId: Long? = null,
)

object RewardRules {
    /** A small set of friendly pictures; no brands, no links. */
    val EMOJIS = listOf("🎁", "🍕", "🌳", "📚", "🚲", "🍦", "🎨", "⚽", "🧸", "🕌", "🏕️", "🍰")

    const val MAX_PRICE = 5_000

    /** Suggested in the optional first-run step. All are shared, plus one family goal. */
    val SUGGESTIONS = listOf(
        RewardDraft("Choose Friday dinner", "🍕", 40, RewardScope.SHARED),
        RewardDraft("Park trip", "🌳", 80, RewardScope.SHARED),
        RewardDraft("New Islamic book", "📚", 150, RewardScope.SHARED),
        RewardDraft("Everyone completes a full lantern week · family outing", "🏕️", 300, RewardScope.FAMILY_GOAL),
    )

    /** Raised by 25%, rounded up to the next 5 stars so prices stay friendly: 40 → 50, 150 → 190. */
    fun raisedPrice(price: Int): Int = ((price * 125 + 499) / 500 * 5).coerceAtMost(MAX_PRICE)

    /** Rewards slowly step back from age ten; praise leads instead. */
    const val FADING_AGE = 10

    fun isValidPrice(price: Int): Boolean = price in 1..MAX_PRICE

    fun isVisibleTo(scope: RewardScope, rewardChildId: Long?, childId: Long): Boolean =
        scope != RewardScope.CHILD || rewardChildId == childId
}
