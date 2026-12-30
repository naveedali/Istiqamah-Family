package com.istiqamah.family.ui.deeds

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.istiqamah.family.ui.components.LocalStarRules
import com.istiqamah.family.data.DeedsDay
import com.istiqamah.family.data.db.GoodDeedEntity
import com.istiqamah.family.domain.DeedDraft
import com.istiqamah.family.domain.GoodDeedRules
import com.istiqamah.family.ui.components.IfCard
import com.istiqamah.family.ui.pin.PinDialog
import com.istiqamah.family.ui.quran.TopBar
import com.istiqamah.family.ui.theme.IfColors
import org.koin.compose.viewmodel.koinViewModel
import org.koin.core.parameter.parametersOf

/** Parent screen: choose a child's habits. Ticking needs no PIN; changing the list does. */
@Composable
fun GoodDeedsScreen(
    childId: Long,
    verifyPin: suspend (String) -> Boolean,
    onBack: () -> Unit,
    viewModel: GoodDeedsViewModel = koinViewModel(key = "deeds-$childId") { parametersOf(childId) },
) {
    val day by viewModel.day.collectAsStateWithLifecycle()
    var pending by remember { mutableStateOf<(() -> Unit)?>(null) }
    val data = day ?: return

    GoodDeedsContent(
        data = data,
        onBack = onBack,
        onToggle = viewModel::toggle,
        onEnabled = { on -> pending = { viewModel.setEnabled(on) } },
        onAdd = { draft -> pending = { viewModel.add(draft) } },
        onArchive = { id -> pending = { viewModel.archive(id) } },
        onMove = { id, by -> pending = { viewModel.move(id, by) } },
    )

    pending?.let { action ->
        PinDialog(
            action = "change ${data.child.name}'s good deeds",
            verify = verifyPin,
            onUnlocked = {
                pending = null
                action()
            },
            onDismiss = { pending = null },
        )
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun GoodDeedsContent(
    data: DeedsDay,
    onBack: () -> Unit,
    onToggle: (Long, Boolean) -> Unit,
    onEnabled: (Boolean) -> Unit,
    onAdd: (DeedDraft) -> Unit,
    onArchive: (Long) -> Unit,
    onMove: (Long, Int) -> Unit,
) {
    Column(Modifier.fillMaxSize().background(IfColors.Cream).verticalScroll(rememberScrollState())) {
        TopBar(title = data.child.name, subtitle = "Good deeds", onBack = onBack)
        Column(Modifier.padding(horizontal = 16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            IfCard {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Column(Modifier.weight(1f)) {
                        Text("Good deeds and duas", style = MaterialTheme.typography.titleSmall, color = IfColors.Ink)
                        Text(
                            "${data.child.name} sees these in kid mode." + when (val stars = LocalStarRules.current.goodDeed) {
                                0 -> ""
                                1 -> " Each habit earns 1 star a day."
                                else -> " Each habit earns $stars stars a day."
                            },
                            style = MaterialTheme.typography.bodySmall,
                            color = IfColors.Muted,
                        )
                    }
                    Switch(
                        checked = data.enabled,
                        onCheckedChange = onEnabled,
                        colors = SwitchDefaults.colors(checkedTrackColor = IfColors.Emerald, checkedThumbColor = IfColors.Card),
                    )
                }
            }
            if (data.enabled) {
                Text("${data.child.name}'s habits", style = MaterialTheme.typography.titleMedium)
                if (data.active.isEmpty()) {
                    Text("Pick one or two to start with. Small and regular is best.", style = MaterialTheme.typography.bodyMedium, color = IfColors.Muted)
                }
                data.active.forEachIndexed { i, deed ->
                    HabitRow(
                        deed = deed,
                        done = deed.id in data.done,
                        first = i == 0,
                        last = i == data.active.lastIndex,
                        onToggle = { onToggle(deed.id, deed.id in data.done) },
                        onMove = { onMove(deed.id, it) },
                        onArchive = { onArchive(deed.id) },
                    )
                }
                if (data.active.size >= GoodDeedRules.MAX_ACTIVE) {
                    Text(
                        "That's ${GoodDeedRules.MAX_ACTIVE} habits, the most at one time. Remove one to add another.",
                        style = MaterialTheme.typography.bodySmall,
                        color = IfColors.Muted,
                    )
                } else {
                    if (data.suggestions.isNotEmpty()) {
                        Text("Suggestions", style = MaterialTheme.typography.titleMedium)
                        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            data.suggestions.forEach { s ->
                                Text(
                                    "+ ${s.emoji} ${s.title}",
                                    Modifier.clip(RoundedCornerShape(50)).background(IfColors.Chip).clickable { onAdd(s) }
                                        .padding(horizontal = 14.dp, vertical = 10.dp),
                                    style = MaterialTheme.typography.labelLarge,
                                    color = IfColors.Ink,
                                )
                            }
                        }
                    }
                    OwnHabit(onAdd)
                }
            }
            Spacer(Modifier.navigationBarsPadding().height(16.dp))
        }
    }
}

@Composable
private fun HabitRow(
    deed: GoodDeedEntity,
    done: Boolean,
    first: Boolean,
    last: Boolean,
    onToggle: () -> Unit,
    onMove: (Int) -> Unit,
    onArchive: () -> Unit,
) {
    Row(
        Modifier.fillMaxWidth().clip(RoundedCornerShape(16.dp)).background(if (done) IfColors.Mint else IfColors.Card)
            .padding(start = 12.dp, end = 4.dp, top = 6.dp, bottom = 6.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Row(
            Modifier.weight(1f).clip(RoundedCornerShape(12.dp)).clickable(onClick = onToggle).semantics { selected = done }.padding(vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(if (done) "✓" else deed.emoji, Modifier.width(28.dp), style = MaterialTheme.typography.titleMedium, color = IfColors.Emerald)
            Column {
                Text(deed.title, style = MaterialTheme.typography.titleSmall, color = IfColors.Ink)
                Text(if (done) "Done today" else "Tap when done today", style = MaterialTheme.typography.bodySmall, color = IfColors.Muted)
            }
        }
        RowButton("↑", "Move ${deed.title} up", enabled = !first) { onMove(-1) }
        RowButton("↓", "Move ${deed.title} down", enabled = !last) { onMove(1) }
        RowButton("✕", "Remove ${deed.title}", enabled = true, onClick = onArchive)
    }
}

@Composable
private fun RowButton(symbol: String, description: String, enabled: Boolean, onClick: () -> Unit) {
    Box(
        Modifier.size(40.dp).alpha(if (enabled) 1f else 0.25f).clip(CircleShape).clickable(enabled = enabled, onClick = onClick)
            .semantics { contentDescription = description },
        contentAlignment = Alignment.Center,
    ) { Text(symbol, style = MaterialTheme.typography.titleMedium, color = IfColors.Muted) }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun OwnHabit(onAdd: (DeedDraft) -> Unit) {
    var title by remember { mutableStateOf("") }
    var emoji by remember { mutableStateOf(GoodDeedRules.EMOJIS.first()) }
    IfCard {
        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Text("Your own habit", style = MaterialTheme.typography.titleSmall)
            OutlinedTextField(
                title,
                { title = it.take(GoodDeedRules.MAX_TITLE) },
                Modifier.fillMaxWidth(),
                label = { Text("Name, such as “Feed the cat”") },
                singleLine = true,
            )
            FlowRow(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                GoodDeedRules.EMOJIS.forEach { e ->
                    Box(
                        Modifier.size(40.dp).clip(CircleShape).background(if (e == emoji) IfColors.GoldSoft else IfColors.Card)
                            .border(1.5.dp, if (e == emoji) IfColors.Gold else IfColors.Line, CircleShape).clickable { emoji = e }
                            .semantics { selected = e == emoji },
                        contentAlignment = Alignment.Center,
                    ) { Text(e) }
                }
            }
            TextButton(
                onClick = {
                    onAdd(DeedDraft(title.trim(), emoji))
                    title = ""
                },
                modifier = Modifier.align(Alignment.End),
                enabled = GoodDeedRules.isValidTitle(title),
            ) { Text("Add habit", color = if (GoodDeedRules.isValidTitle(title)) IfColors.Emerald else IfColors.Muted) }
        }
    }
}

/** Kid mode's habits for today, as chips to tap. Tapping a ticked one takes it back. */
@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun KidDeeds(data: DeedsDay, onToggle: (Long, Boolean) -> Unit) {
    FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        data.active.forEach { deed ->
            val done = deed.id in data.done
            Text(
                if (done) "✓ ${deed.title}" else "${deed.emoji} ${deed.title}",
                Modifier.clip(RoundedCornerShape(50)).background(if (done) IfColors.Emerald else IfColors.Card)
                    .border(1.5.dp, if (done) IfColors.Emerald else IfColors.Line, RoundedCornerShape(50))
                    .clickable { onToggle(deed.id, done) }.semantics { selected = done }
                    .padding(horizontal = 16.dp, vertical = 12.dp),
                style = MaterialTheme.typography.titleSmall,
                color = if (done) IfColors.Card else IfColors.Ink,
            )
        }
    }
}
