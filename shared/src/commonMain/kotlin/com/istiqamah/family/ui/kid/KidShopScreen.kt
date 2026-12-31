package com.istiqamah.family.ui.kid

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import androidx.lifecycle.ViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewModelScope
import com.istiqamah.family.data.GoalItem
import com.istiqamah.family.data.KidShop
import com.istiqamah.family.data.RewardsRepository
import com.istiqamah.family.data.ShopItem
import com.istiqamah.family.domain.Praise
import com.istiqamah.family.domain.RewardRules
import com.istiqamah.family.i18n.t
import com.istiqamah.family.ui.components.Symbol
import com.istiqamah.family.ui.quran.Stepper
import com.istiqamah.family.ui.quran.Toast
import com.istiqamah.family.ui.rewards.ProgressBar
import com.istiqamah.family.ui.theme.IfColors
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import org.koin.compose.viewmodel.koinViewModel
import org.koin.core.parameter.parametersOf

class KidShopViewModel(private val childId: Long, private val rewards: RewardsRepository) : ViewModel() {
    val shop: StateFlow<KidShop?> = rewards.shop(childId).stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), null)

    private val _message = MutableStateFlow<String?>(null)
    val message: StateFlow<String?> = _message.asStateFlow()

    fun clearMessage() {
        _message.value = null
    }

    fun ask(rewardId: Long) = run { rewards.requestRedemption(childId, rewardId); t("Sent to Baba or Mama to check") }

    fun addStars(rewardId: Long, stars: Int) = run { rewards.contribute(childId, rewardId, stars); t("Sent to Baba or Mama to check") }

    private fun run(block: suspend () -> String) {
        viewModelScope.launch {
            _message.value = try {
                block()
            } catch (e: IllegalArgumentException) {
                e.message ?: t("Not right now")
            }
        }
    }
}

/**
 * The kid shop. It only lists the family's own rewards: no links, settings or purchases.
 * Asking sends a request; stars move only when a parent approves.
 */
@Composable
fun KidShopScreen(
    childId: Long,
    onBack: () -> Unit,
    viewModel: KidShopViewModel = koinViewModel(key = "shop-$childId") { parametersOf(childId) },
) {
    val shop by viewModel.shop.collectAsStateWithLifecycle()
    val message by viewModel.message.collectAsStateWithLifecycle()
    val data = shop ?: return
    Box(Modifier.fillMaxSize().kidBackdrop()) {
        Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState())) {
            Column(
                Modifier.fillMaxWidth().clip(RoundedCornerShape(bottomStart = 32.dp, bottomEnd = 32.dp)).background(IfColors.Emerald)
                    .statusBarsPadding().padding(20.dp),
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Box(
                        Modifier.size(40.dp).clip(CircleShape).clickable(onClick = onBack).semantics { contentDescription = t("Back to my day") },
                        contentAlignment = Alignment.Center,
                    ) { Symbol("‹", style = MaterialTheme.typography.headlineMedium, color = IfColors.Card) }
                    Column(Modifier.weight(1f)) {
                        Text(t("{0}'s shop", data.child.name), color = IfColors.Gold, style = MaterialTheme.typography.labelMedium)
                        Text(t("★ {0} stars", data.balance), color = IfColors.Card, style = MaterialTheme.typography.headlineMedium)
                    }
                }
                Spacer(Modifier.height(12.dp))
                Row(
                    Modifier.fillMaxWidth().clip(RoundedCornerShape(16.dp)).background(IfColors.EmeraldSoft).padding(12.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Symbol("🤍")
                    Spacer(Modifier.width(10.dp))
                    Text(Praise.intention, style = MaterialTheme.typography.bodyMedium, color = IfColors.Card)
                }
            }
            Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                if (data.items.isEmpty() && data.goals.isEmpty()) {
                    Text(t("No rewards yet. Your stars are saved safely!"), Modifier.kidPaper(), style = MaterialTheme.typography.bodyLarge, color = IfColors.Muted)
                }
                data.goals.forEach { goal -> GoalCard(data, goal, onAdd = { viewModel.addStars(goal.progress.reward.id, it) }) }
                data.items.forEach { item -> ShopCard(data, item, onAsk = { viewModel.ask(item.reward.id) }) }
                Spacer(Modifier.navigationBarsPadding().height(16.dp))
            }
        }
        message?.let { text ->
            LaunchedEffect(text) {
                delay(2_500)
                viewModel.clearMessage()
            }
            Toast(text, Modifier.align(Alignment.BottomCenter))
        }
    }
}

@Composable
private fun ShopCard(shop: KidShop, item: ShopItem, onAsk: () -> Unit) {
    val reward = item.reward
    Column(Modifier.fillMaxWidth().clip(RoundedCornerShape(18.dp)).background(IfColors.Card).padding(14.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Symbol(reward.emoji, style = MaterialTheme.typography.headlineSmall)
            Spacer(Modifier.width(12.dp))
            Text(RewardRules.displayTitle(reward.title), Modifier.weight(1f), style = MaterialTheme.typography.titleSmall)
            Text("${reward.price} ★", style = MaterialTheme.typography.titleSmall, color = IfColors.Emerald)
        }
        Spacer(Modifier.height(8.dp))
        ProgressBar(shop.balance.toFloat() / reward.price)
        Spacer(Modifier.height(8.dp))
        when {
            item.waiting -> Text(t("Waiting for Baba or Mama"), style = MaterialTheme.typography.labelLarge, color = IfColors.Muted)
            shop.canAfford(item) -> GoldAction(t("Ask to redeem"), onAsk)
            else -> Text(t("{0} more stars to go", reward.price - shop.available), style = MaterialTheme.typography.bodySmall, color = IfColors.Muted)
        }
    }
}

@Composable
private fun GoalCard(shop: KidShop, goal: GoalItem, onAdd: (Int) -> Unit) {
    val progress = goal.progress
    val max = shop.maxContribution(goal)
    var stars by remember(max) { mutableIntStateOf(minOf(5, max)) }
    Column(
        Modifier.fillMaxWidth().clip(RoundedCornerShape(18.dp)).background(IfColors.GoldSoft)
            .border(1.dp, IfColors.Gold, RoundedCornerShape(18.dp)).padding(14.dp),
    ) {
        Text(t("Family goal"), style = MaterialTheme.typography.labelMedium, color = IfColors.Emerald)
        Row(verticalAlignment = Alignment.CenterVertically) {
            Symbol(progress.reward.emoji, style = MaterialTheme.typography.headlineSmall)
            Spacer(Modifier.width(12.dp))
            Text(RewardRules.displayTitle(progress.reward.title), Modifier.weight(1f), style = MaterialTheme.typography.titleSmall)
        }
        Spacer(Modifier.height(8.dp))
        ProgressBar(progress.fraction)
        Text(t("{0} of {1} stars together", progress.pooled, progress.target), style = MaterialTheme.typography.bodySmall, color = IfColors.Muted)
        Spacer(Modifier.height(8.dp))
        when {
            progress.reached -> Text(t("We did it together, MashaAllah!"), style = MaterialTheme.typography.labelLarge, color = IfColors.Emerald)
            goal.waitingStars != null -> Text(t("Your {0} stars are waiting for Baba or Mama", goal.waitingStars), style = MaterialTheme.typography.labelLarge, color = IfColors.Muted)
            max <= 0 -> Text(t("Collect more stars to add some"), style = MaterialTheme.typography.bodySmall, color = IfColors.Muted)
            else -> {
                Stepper(t("Stars to add"), stars, onChange = { stars = it.coerceIn(1, max) })
                Spacer(Modifier.height(6.dp))
                GoldAction(t("Add {0} stars", stars)) { onAdd(stars) }
            }
        }
    }
}

@Composable
private fun GoldAction(text: String, onClick: () -> Unit) {
    Box(
        Modifier.fillMaxWidth().clip(RoundedCornerShape(14.dp)).background(IfColors.Gold).clickable(onClick = onClick).padding(vertical = 12.dp),
        contentAlignment = Alignment.Center,
    ) { Text(text, style = MaterialTheme.typography.titleSmall, color = IfColors.Emerald) }
}
