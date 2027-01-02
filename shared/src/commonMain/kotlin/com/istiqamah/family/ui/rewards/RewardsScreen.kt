package com.istiqamah.family.ui.rewards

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
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.istiqamah.family.data.GoalProgress
import com.istiqamah.family.data.PendingItem
import com.istiqamah.family.data.RewardsOverview
import com.istiqamah.family.data.db.ChildEntity
import com.istiqamah.family.data.db.RewardEntity
import com.istiqamah.family.domain.Garden
import com.istiqamah.family.domain.RewardDraft
import com.istiqamah.family.domain.RewardRules
import com.istiqamah.family.domain.RewardScope
import com.istiqamah.family.domain.SalahStatus
import com.istiqamah.family.i18n.ltr
import com.istiqamah.family.i18n.t
import com.istiqamah.family.ui.components.EqualGrid
import com.istiqamah.family.ui.components.IfCard
import com.istiqamah.family.ui.components.Pill
import com.istiqamah.family.ui.components.SectionTitle
import com.istiqamah.family.ui.components.Symbol
import com.istiqamah.family.ui.format.formatTime
import com.istiqamah.family.ui.quran.Toast
import com.istiqamah.family.ui.setup.IfChip
import com.istiqamah.family.ui.theme.IfColors
import kotlin.time.Instant
import kotlinx.coroutines.delay
import kotlinx.datetime.TimeZone
import kotlinx.datetime.toLocalDateTime
import org.koin.compose.viewmodel.koinViewModel

private data class Editing(val reward: RewardEntity?)

/** Parent Rewards: what's waiting, the rewards on offer, and each child's stars. Behind the PIN. */
@Composable
fun RewardsScreen(onBack: () -> Unit, viewModel: RewardsViewModel = koinViewModel()) {
    val pending by viewModel.pending.collectAsStateWithLifecycle()
    val overview by viewModel.overview.collectAsStateWithLifecycle()
    val message by viewModel.message.collectAsStateWithLifecycle()
    var editing by remember { mutableStateOf<Editing?>(null) }
    val data = overview

    Box(Modifier.fillMaxSize().background(IfColors.Cream)) {
        LazyColumn(Modifier.fillMaxSize(), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            item {
                Row(Modifier.statusBarsPadding().padding(horizontal = 8.dp, vertical = 8.dp), verticalAlignment = Alignment.CenterVertically) {
                    Box(
                        Modifier.size(44.dp).clip(CircleShape).clickable(onClick = onBack).semantics { contentDescription = t("Back") },
                        contentAlignment = Alignment.Center,
                    ) { Symbol("‹", style = MaterialTheme.typography.headlineMedium, color = IfColors.Emerald) }
                    Text(t("Rewards"), Modifier.weight(1f), style = MaterialTheme.typography.headlineSmall)
                    Pill(t("Parent PIN on"), IfColors.Chip, IfColors.Muted, Modifier.padding(end = 8.dp))
                }
            }
            item { SectionTitle(t("Waiting for you ({0})", pending.size), Modifier.padding(horizontal = 16.dp)) }
            if (pending.isEmpty()) {
                item { Text(t("Nothing waiting. Alhamdulillah!"), Modifier.padding(horizontal = 16.dp), style = MaterialTheme.typography.bodyMedium, color = IfColors.Muted) }
            }
            items(pending, key = { it.key }) { item ->
                PendingCard(item, onApprove = { viewModel.approve(item) }, onDecline = { viewModel.decline(item) })
            }
            if (data != null) {
                data.fadingTips.forEach { tip ->
                    item(key = "tip-${tip.child.id}") {
                        FadingTipCard(tip.child, tip.childRewardCount, onRaise = { viewModel.raisePrices(tip.child.id, tip.child.name) })
                    }
                }
                item {
                    Row(Modifier.padding(horizontal = 16.dp).padding(top = 8.dp), verticalAlignment = Alignment.CenterVertically) {
                        SectionTitle(t("Rewards"), Modifier.weight(1f))
                        TextButton(onClick = { editing = Editing(null) }) { Text(t("+ Add reward"), color = IfColors.Emerald) }
                    }
                }
                rewardGroups(data).forEach { (title, rewards) ->
                    item(key = "group-$title") { Text(title, Modifier.padding(horizontal = 16.dp), style = MaterialTheme.typography.labelLarge, color = IfColors.Muted) }
                    items(rewards, key = { "reward-${it.id}" }) { reward ->
                        val goal = data.goals.firstOrNull { it.reward.id == reward.id }
                        RewardRow(reward, goal, onClick = { editing = Editing(reward) })
                    }
                }
                if (data.rewards.isEmpty()) {
                    item { Text(t("No rewards yet. Add one, or let praise lead for now."), Modifier.padding(horizontal = 16.dp), style = MaterialTheme.typography.bodySmall, color = IfColors.Muted) }
                }
                item { SectionTitle(t("Stars"), Modifier.padding(horizontal = 16.dp).padding(top = 8.dp)) }
                items(data.children, key = { "stars-${it.child.id}" }) { summary ->
                    IfCard(Modifier.padding(horizontal = 16.dp)) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Text(summary.child.name, Modifier.weight(1f), style = MaterialTheme.typography.titleSmall)
                            StarFigure(t("Earned"), summary.totals.earned)
                            StarFigure(t("Spent"), summary.totals.spent)
                            StarFigure(t("Balance"), summary.totals.balance)
                        }
                    }
                }
                if (data.recentSpending.isNotEmpty()) {
                    item { SectionTitle(t("Recent spending"), Modifier.padding(horizontal = 16.dp).padding(top = 8.dp)) }
                    items(data.recentSpending.withIndex().toList(), key = { "spend-${it.index}" }) { (_, line) ->
                        Row(Modifier.padding(horizontal = 20.dp), verticalAlignment = Alignment.CenterVertically) {
                            Text("${line.emoji}  ${line.childName} · ${RewardRules.displayTitle(line.title)}", Modifier.weight(1f), style = MaterialTheme.typography.bodyMedium)
                            Text(ltr("−${line.stars} ★"), style = MaterialTheme.typography.labelLarge, color = IfColors.Muted)
                        }
                    }
                }
            }
            item { Spacer(Modifier.navigationBarsPadding().height(24.dp)) }
        }
        message?.let { text ->
            LaunchedEffect(text) {
                delay(2_500)
                viewModel.clearMessage()
            }
            Toast(text, Modifier.align(Alignment.BottomCenter))
        }
    }

    editing?.let { e ->
        RewardEditor(
            reward = e.reward,
            children = data?.children?.map { it.child }.orEmpty(),
            onSave = { draft ->
                viewModel.save(e.reward?.id, draft)
                editing = null
            },
            onArchive = e.reward?.let { r -> { viewModel.archive(r.id); editing = null } },
            onDismiss = { editing = null },
        )
    }
}

private val PendingItem.key: String
    get() = when (this) {
        is PendingItem.Prayer -> "log-${approval.log.id}"
        is PendingItem.Redemption -> "redemption-${redemption.id}"
    }

private fun rewardGroups(data: RewardsOverview): List<Pair<String, List<RewardEntity>>> = buildList {
    data.shared.takeIf { it.isNotEmpty() }?.let { add(t("For everyone") to it) }
    data.goals.map { it.reward }.takeIf { it.isNotEmpty() }?.let { add(t("Family goals") to it) }
    data.children.forEach { c -> data.forChild(c.child.id).takeIf { it.isNotEmpty() }?.let { add(t("For {0}", c.child.name) to it) } }
}

@Composable
private fun PendingCard(item: PendingItem, onApprove: () -> Unit, onDecline: () -> Unit) {
    IfCard(Modifier.padding(horizontal = 16.dp)) {
        Column {
            when (item) {
                is PendingItem.Prayer -> {
                    val log = item.approval.log
                    Text(loggedText(item.child.name, log.prayer.displayName, log.status), style = MaterialTheme.typography.titleSmall)
                    Text(
                        t("{0} · {1} stars if approved", whenText(log.loggedAtEpochMs), ltr("+${item.approval.starsIfApproved}")),
                        style = MaterialTheme.typography.bodySmall,
                        color = IfColors.Muted,
                    )
                }
                is PendingItem.Redemption -> {
                    Text(
                        if (item.isContribution) t("{0} wants to add {1} stars to {2}", item.child.name, item.redemption.price, RewardRules.displayTitle(item.reward.title))
                        else t("{0} wants {1} {2}", item.child.name, item.reward.emoji, RewardRules.displayTitle(item.reward.title)),
                        style = MaterialTheme.typography.titleSmall,
                    )
                    Text(
                        if (item.isContribution) t("balance {0}", item.balance) else t("{0} stars · balance {1}", item.redemption.price, item.balance),
                        style = MaterialTheme.typography.bodySmall,
                        color = if (item.balance < item.redemption.price) IfColors.Ink else IfColors.Muted,
                    )
                }
            }
            Spacer(Modifier.height(10.dp))
            EqualGrid(columns = 2, spacing = 10.dp) {
                Box(
                    Modifier.clip(RoundedCornerShape(12.dp)).background(IfColors.Emerald).clickable(onClick = onApprove).padding(12.dp),
                    contentAlignment = Alignment.Center,
                ) { Text(t("Approve"), color = IfColors.Card, style = MaterialTheme.typography.labelLarge) }
                Box(
                    Modifier.clip(RoundedCornerShape(12.dp)).border(1.dp, IfColors.Line, RoundedCornerShape(12.dp))
                        .clickable(onClick = onDecline).padding(12.dp),
                    contentAlignment = Alignment.Center,
                ) {
                    Text(
                        if (item is PendingItem.Prayer) t("Ask {0}", item.child.name) else t("Not now"),
                        color = IfColors.Ink,
                        style = MaterialTheme.typography.labelLarge,
                    )
                }
            }
        }
    }
}

private fun loggedText(name: String, prayer: String, status: SalahStatus): String = when (status) {
    SalahStatus.PRAYED_WITH_FAMILY -> t("{0} logged {1} at the masjid or with family", name, prayer)
    SalahStatus.PRAYED_LATE -> t("{0} logged {1} (a little late)", name, prayer)
    else -> t("{0} logged {1}", name, prayer)
}

private fun whenText(epochMs: Long): String {
    val tz = TimeZone.currentSystemDefault()
    val at = Instant.fromEpochMilliseconds(epochMs).toLocalDateTime(tz)
    val today = kotlin.time.Clock.System.now().toLocalDateTime(tz).date
    val day = if (at.date == today) t("Today") else Garden.shortDate(at.date)
    return "$day ${formatTime(at.time)}"
}

@Composable
private fun FadingTipCard(child: ChildEntity, childRewardCount: Int, onRaise: () -> Unit) {
    Column(
        Modifier.padding(horizontal = 16.dp).fillMaxWidth().clip(RoundedCornerShape(18.dp)).background(IfColors.Mint).padding(14.dp),
    ) {
        Text(
            t("{0} is 10+. Consider raising star prices and leaning on praise, so rewards slowly step back.", child.name),
            style = MaterialTheme.typography.bodyMedium,
            color = IfColors.Ink,
        )
        if (childRewardCount > 0) {
            TextButton(onClick = onRaise) { Text(t("Raise {0}'s prices by 25%", child.name), color = IfColors.Emerald) }
        }
    }
}

@Composable
private fun RewardRow(reward: RewardEntity, goal: GoalProgress?, onClick: () -> Unit) {
    IfCard(Modifier.padding(horizontal = 16.dp).clickable(onClick = onClick)) {
        Column {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Symbol(reward.emoji, style = MaterialTheme.typography.titleLarge)
                Spacer(Modifier.width(12.dp))
                Text(RewardRules.displayTitle(reward.title), Modifier.weight(1f), style = MaterialTheme.typography.titleSmall)
                Text("${reward.price} ★", style = MaterialTheme.typography.labelLarge, color = IfColors.Emerald)
            }
            if (goal != null) {
                Spacer(Modifier.height(8.dp))
                ProgressBar(goal.fraction)
                Text(
                    if (goal.reached) t("Reached, MashaAllah! {0} of {1} stars", goal.pooled, goal.target)
                    else if (goal.pending > 0) t("{0} of {1} stars pooled · {2} waiting", goal.pooled, goal.target, goal.pending)
                    else t("{0} of {1} stars pooled", goal.pooled, goal.target),
                    style = MaterialTheme.typography.bodySmall,
                    color = IfColors.Muted,
                )
            }
        }
    }
}

@Composable
internal fun ProgressBar(fraction: Float, modifier: Modifier = Modifier) {
    Box(modifier.fillMaxWidth().height(8.dp).clip(RoundedCornerShape(50)).background(IfColors.Chip)) {
        Box(Modifier.fillMaxWidth(fraction.coerceIn(0f, 1f)).height(8.dp).clip(RoundedCornerShape(50)).background(IfColors.Gold))
    }
}

@Composable
private fun StarFigure(label: String, value: Int) {
    Column(Modifier.width(64.dp), horizontalAlignment = Alignment.CenterHorizontally) {
        Text("$value", style = MaterialTheme.typography.titleSmall)
        Text(label, style = MaterialTheme.typography.labelSmall, color = IfColors.Muted)
    }
}

@Composable
private fun RewardEditor(
    reward: RewardEntity?,
    children: List<ChildEntity>,
    onSave: (RewardDraft) -> Unit,
    onArchive: (() -> Unit)?,
    onDismiss: () -> Unit,
) {
    var title by remember { mutableStateOf(reward?.title?.let(RewardRules::displayTitle).orEmpty()) }
    var emoji by remember { mutableStateOf(reward?.emoji ?: RewardRules.EMOJIS.first()) }
    var price by remember { mutableStateOf(reward?.price?.toString() ?: "50") }
    var scope by remember { mutableStateOf(reward?.scope ?: RewardScope.SHARED) }
    var childId by remember { mutableStateOf(reward?.childId ?: children.firstOrNull()?.id) }
    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = IfColors.Cream,
        title = { Text(if (reward == null) t("New reward") else t("Edit reward"), style = MaterialTheme.typography.titleLarge) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                OutlinedTextField(title, { title = it.take(60) }, label = { Text(t("Name")) }, singleLine = true)
                Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                    RewardRules.EMOJIS.take(6).forEach { EmojiChoice(it, it == emoji) { emoji = it } }
                }
                Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                    RewardRules.EMOJIS.drop(6).forEach { EmojiChoice(it, it == emoji) { emoji = it } }
                }
                OutlinedTextField(
                    price,
                    { price = it.filter(Char::isDigit).take(4) },
                    label = { Text(if (scope == RewardScope.FAMILY_GOAL) t("Stars to pool") else t("Price in stars")) },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                )
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    IfChip(t("Everyone"), scope == RewardScope.SHARED) { scope = RewardScope.SHARED }
                    IfChip(t("Family goal"), scope == RewardScope.FAMILY_GOAL) { scope = RewardScope.FAMILY_GOAL }
                }
                if (children.isNotEmpty()) {
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        children.forEach { c ->
                            IfChip(c.name, scope == RewardScope.CHILD && childId == c.id) {
                                scope = RewardScope.CHILD
                                childId = c.id
                            }
                        }
                    }
                }
                if (onArchive != null) {
                    TextButton(onClick = onArchive) { Text(t("Archive this reward"), color = IfColors.Muted) }
                }
            }
        },
        confirmButton = {
            TextButton(
                onClick = {
                    onSave(RewardDraft(title, emoji, price.toIntOrNull() ?: 0, scope, childId.takeIf { scope == RewardScope.CHILD }))
                },
            ) { Text(t("Save"), color = IfColors.Emerald) }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text(t("Cancel"), color = IfColors.Muted) } },
    )
}

@Composable
private fun EmojiChoice(emoji: String, selected: Boolean, onClick: () -> Unit) {
    Box(
        Modifier.size(38.dp).clip(CircleShape).background(if (selected) IfColors.GoldSoft else IfColors.Card)
            .border(1.5.dp, if (selected) IfColors.Gold else IfColors.Line, CircleShape).clickable(onClick = onClick),
        contentAlignment = Alignment.Center,
    ) { Symbol(emoji) }
}
