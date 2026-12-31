package com.istiqamah.family.ui.garden

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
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
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.MaterialTheme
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
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.istiqamah.family.data.GardenRepository
import com.istiqamah.family.data.GardenState
import com.istiqamah.family.domain.Badge
import com.istiqamah.family.domain.Badges
import com.istiqamah.family.domain.Garden
import com.istiqamah.family.domain.PlantKind
import com.istiqamah.family.i18n.plural
import com.istiqamah.family.i18n.t
import com.istiqamah.family.ui.components.IfCard
import com.istiqamah.family.ui.components.Symbol
import com.istiqamah.family.ui.kid.kidPaper
import com.istiqamah.family.ui.kid.modeBackground
import com.istiqamah.family.ui.quran.TopBar
import com.istiqamah.family.ui.theme.IfColors
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import org.koin.compose.koinInject
import org.koin.compose.viewmodel.koinViewModel
import org.koin.core.parameter.parametersOf

/**
 * A child's Jannah garden and badges. In kid mode, plants the child hasn't seen grow in with a
 * line of praise and are then marked seen; a parent's look never uses up the surprise.
 */
@Composable
fun GardenScreen(
    childId: Long,
    kidMode: Boolean,
    onBack: () -> Unit,
    viewModel: GardenViewModel = koinViewModel(key = "garden-$childId-$kidMode") { parametersOf(childId) },
) {
    val state by viewModel.garden.collectAsStateWithLifecycle()
    val garden = state ?: return
    var tab by remember { mutableStateOf(0) }
    var selected by remember { mutableStateOf<Int?>(null) }
    val plants = garden.plants
    val firstNew = if (kidMode) viewModel.seenAtOpen.coerceIn(0, plants.size) else plants.size
    val newCount = plants.size - firstNew
    // One growth value per plant: old plants are fully grown, new ones grow in one after another.
    val growth = remember(plants.size) { List(plants.size) { i -> Animatable(if (i < firstNew) 1f else 0f) } }
    LaunchedEffect(plants.size) {
        if (newCount > 0) {
            delay(400)
            for (i in firstNew until plants.size) {
                launch { growth[i].animateTo(1f, tween(1200, easing = FastOutSlowInEasing)) }
                delay(500)
            }
            viewModel.markPlantsSeen(plants.size)
        }
    }

    Column(Modifier.fillMaxSize().modeBackground(kidMode).verticalScroll(rememberScrollState())) {
        TopBar(
            title = if (kidMode) t("My garden") else t("{0}'s garden", garden.child.name),
            subtitle = plural(plants.size, "{0} plant", "{0} plants") + " · " + plural(garden.earned.size, "{0} badge", "{0} badges"),
            onBack = onBack,
        )
        Tabs(tab) { tab = it }
        Spacer(Modifier.height(12.dp))
        if (tab == 0) {
            Column(Modifier.padding(horizontal = 16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                if (newCount > 0) {
                    Text(
                        Garden.growLine(newCount),
                        Modifier.fillMaxWidth().clip(RoundedCornerShape(14.dp)).background(IfColors.GoldSoft).padding(12.dp),
                        style = MaterialTheme.typography.titleSmall,
                        color = IfColors.Emerald,
                    )
                }
                Box(Modifier.clip(RoundedCornerShape(20.dp))) {
                    GardenCanvas(plants, grow = { growth.getOrNull(it)?.value ?: 1f }, selected = selected, onTap = { selected = it })
                    if (plants.isEmpty()) {
                        Text(
                            Garden.EMPTY_LINE,
                            Modifier.align(Alignment.Center).padding(24.dp),
                            textAlign = TextAlign.Center,
                            style = MaterialTheme.typography.bodyMedium,
                            color = IfColors.Emerald,
                        )
                    }
                }
                val plant = selected?.let { plants.getOrNull(it) }
                Column(if (kidMode) Modifier.kidPaper() else Modifier, verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    if (plants.isNotEmpty()) {
                        Text(
                            when {
                                plant != null -> "${if (plant.kind == PlantKind.SURAH) "🌸" else "🌳"} ${plant.label}"
                                else -> t("Tap a plant to see what it grew from.")
                            },
                            style = if (plant != null) MaterialTheme.typography.titleSmall else MaterialTheme.typography.bodySmall,
                            color = if (plant != null) IfColors.Ink else IfColors.Muted,
                        )
                    }
                    Text(
                        t("Flowers and palms grow for each surah you memorise. Big trees grow for each Seerah unit you finish. Nothing in your garden ever wilts."),
                        style = MaterialTheme.typography.bodySmall,
                        color = IfColors.Muted,
                    )
                }
            }
        } else {
            BadgeList(garden)
        }
        Spacer(Modifier.navigationBarsPadding().height(16.dp))
    }
}

@Composable
private fun Tabs(selected: Int, onSelect: (Int) -> Unit) {
    Row(
        Modifier.padding(horizontal = 16.dp).fillMaxWidth().clip(RoundedCornerShape(14.dp)).background(IfColors.Chip).padding(4.dp),
        horizontalArrangement = Arrangement.spacedBy(4.dp),
    ) {
        listOf(t("🌱 Garden"), t("🏅 Badges")).forEachIndexed { i, label ->
            Text(
                label,
                Modifier.weight(1f).clip(RoundedCornerShape(11.dp))
                    .background(if (i == selected) IfColors.Card else IfColors.Chip)
                    .clickable { onSelect(i) }
                    .semantics {
                        role = Role.Tab
                        this.selected = i == selected
                    }
                    .padding(vertical = 10.dp),
                textAlign = TextAlign.Center,
                style = MaterialTheme.typography.labelLarge,
                color = IfColors.Ink,
            )
        }
    }
}

@Composable
private fun BadgeList(garden: GardenState) {
    Column(Modifier.padding(horizontal = 16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
        if (garden.earned.isNotEmpty()) {
            Text(t("Earned"), style = MaterialTheme.typography.titleMedium, color = IfColors.Ink)
            garden.earned.forEach { BadgeRow(it) }
        }
        if (garden.locked.isNotEmpty()) {
            Text(t("Still growing"), style = MaterialTheme.typography.titleMedium, color = IfColors.Ink, modifier = Modifier.padding(top = 6.dp))
            garden.locked.forEach { BadgeRow(it) }
        }
    }
}

@Composable
private fun BadgeRow(badge: Badge) {
    IfCard {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Box(
                Modifier.size(48.dp).clip(CircleShape).background(if (badge.earned) IfColors.GoldSoft else IfColors.Chip).alpha(if (badge.earned) 1f else 0.5f),
                contentAlignment = Alignment.Center,
            ) { Symbol(badge.emoji, style = MaterialTheme.typography.titleLarge, modifier = Modifier.alpha(if (badge.earned) 1f else 0.45f)) }
            Spacer(Modifier.width(12.dp))
            Column(Modifier.weight(1f)) {
                Text(badge.title, style = MaterialTheme.typography.titleSmall, color = IfColors.Ink)
                Text(
                    badgeLine(badge),
                    style = MaterialTheme.typography.bodySmall,
                    color = if (badge.earned) IfColors.Emerald else IfColors.Muted,
                )
            }
        }
    }
}

private fun badgeLine(badge: Badge): String {
    val date = badge.earnedOn ?: return badge.progress
    return if (badge.times > 1) t("Earned {0} times · first on {1}", badge.times, Garden.shortDate(date)) else t("Earned {0}", Garden.shortDate(date))
}

/** In kid mode: a badge not seen yet is celebrated once, praise first. */
@Composable
fun BadgeCelebration(childId: Long, repository: GardenRepository = koinInject()) {
    val state by remember(childId) { repository.garden(childId) }.collectAsStateWithLifecycle(null)
    val garden = state ?: return
    var dismissed by remember { mutableStateOf(false) }
    val fresh = remember(garden) { repository.unseenBadges(garden) }
    if (dismissed || fresh.isEmpty()) return
    val close = {
        repository.markBadgesSeen(garden)
        dismissed = true
    }
    AlertDialog(
        onDismissRequest = close,
        containerColor = IfColors.Cream,
        title = {
            Text(
                Badges.celebration(garden.child.name, fresh.first()),
                style = MaterialTheme.typography.titleLarge,
                textAlign = TextAlign.Center,
                modifier = Modifier.fillMaxWidth(),
            )
        },
        text = {
            Column(Modifier.fillMaxWidth(), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(8.dp)) {
                fresh.forEach { badge ->
                    Symbol(badge.emoji, style = MaterialTheme.typography.displaySmall)
                    Text(badge.title, style = MaterialTheme.typography.titleMedium, color = IfColors.Emerald, textAlign = TextAlign.Center)
                }
            }
        },
        confirmButton = { TextButton(onClick = close) { Text(t("Alhamdulillah!"), color = IfColors.Emerald) } },
    )
}
