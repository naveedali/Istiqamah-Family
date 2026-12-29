package com.istiqamah.family.ui.rewards

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.istiqamah.family.data.ApproveResult
import com.istiqamah.family.data.FamilyRepository
import com.istiqamah.family.data.PendingItem
import com.istiqamah.family.data.RewardsOverview
import com.istiqamah.family.data.RewardsRepository
import com.istiqamah.family.domain.RewardDraft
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
                    "${item.redemption.price} stars added to ${item.reward.title}"
                } else {
                    "Approved: ${item.reward.title} for ${item.child.name}"
                }
                is ApproveResult.NotEnoughStars ->
                    _message.value = "${item.child.name} has ${result.balance} stars now, not enough for ${result.price}"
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
        _message.value = "Saved ${draft.title.trim()}"
    }

    fun archive(id: Long) = run {
        rewards.archiveReward(id)
        _message.value = "Reward archived"
    }

    fun raisePrices(childId: Long, name: String) = run {
        val count = rewards.raiseChildPrices(childId)
        _message.value = if (count == 0) "$name has no rewards of their own yet" else "Raised $count of $name's prices by 25%"
    }

    private fun run(block: suspend () -> Unit) {
        viewModelScope.launch {
            try {
                block()
            } catch (e: IllegalArgumentException) {
                _message.value = e.message ?: "That didn't work"
            }
        }
    }
}
