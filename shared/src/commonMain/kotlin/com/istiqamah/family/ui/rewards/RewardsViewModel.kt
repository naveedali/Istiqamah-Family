package com.istiqamah.family.ui.rewards

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.istiqamah.family.data.ApproveResult
import com.istiqamah.family.data.FamilyRepository
import com.istiqamah.family.data.PendingItem
import com.istiqamah.family.data.RewardsOverview
import com.istiqamah.family.data.RewardsRepository
import com.istiqamah.family.domain.RewardDraft
import com.istiqamah.family.domain.RewardRules
import com.istiqamah.family.i18n.t
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

/** The parent Rewards screen, reached only after the PIN. */
class RewardsViewModel(private val rewards: RewardsRepository, private val family: FamilyRepository) : ViewModel() {

    val pending: StateFlow<List<PendingItem>> = rewards.pending
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    val overview: StateFlow<RewardsOverview?> = rewards.overview
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), null)

    private val _message = MutableStateFlow<String?>(null)
    val message: StateFlow<String?> = _message.asStateFlow()

    fun clearMessage() {
        _message.value = null
    }

    fun approve(item: PendingItem) = run {
        when (item) {
            is PendingItem.Prayer -> family.approve(item.approval.log.id)
            is PendingItem.Redemption -> when (val result = rewards.approve(item.redemption.id)) {
                ApproveResult.Approved -> _message.value = if (item.isContribution) {
                    t("{0} stars added to {1}", item.redemption.price, RewardRules.displayTitle(item.reward.title))
                } else {
                    t("Approved: {0} for {1}", RewardRules.displayTitle(item.reward.title), item.child.name)
                }
                is ApproveResult.NotEnoughStars ->
                    _message.value = t("{0} has {1} stars now, not enough for {2}", item.child.name, result.balance, result.price)
                ApproveResult.NotPending -> Unit
            }
        }
    }

    /** "Ask Ali" for a prayer log, "Not now" for a reward. */
    fun decline(item: PendingItem) = run {
        when (item) {
            is PendingItem.Prayer -> family.decline(item.approval.log.id)
            is PendingItem.Redemption -> rewards.decline(item.redemption.id)
        }
    }

    fun save(id: Long?, draft: RewardDraft) = run {
        if (id == null) rewards.addReward(draft) else rewards.updateReward(id, draft)
        _message.value = t("Saved {0}", RewardRules.displayTitle(draft.title.trim()))
    }

    fun archive(id: Long) = run {
        rewards.archiveReward(id)
        _message.value = t("Reward archived")
    }

    fun raisePrices(childId: Long, name: String) = run {
        val count = rewards.raiseChildPrices(childId)
        _message.value = if (count == 0) t("{0} has no rewards of their own yet", name) else t("Raised {0} of {1}'s prices by 25%", count, name)
    }

    private fun run(block: suspend () -> Unit) {
        viewModelScope.launch {
            try {
                block()
            } catch (e: IllegalArgumentException) {
                _message.value = e.message ?: t("That didn't work")
            }
        }
    }
}
