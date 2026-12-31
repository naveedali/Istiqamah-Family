package com.istiqamah.family.ui.kid

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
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
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.ExperimentalComposeUiApi
import androidx.compose.ui.Modifier
import androidx.compose.ui.backhandler.BackHandler
import androidx.compose.ui.draw.clip
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.istiqamah.family.data.ChildToday
import com.istiqamah.family.data.KidTask
import com.istiqamah.family.data.LogResult
import com.istiqamah.family.domain.Praise
import com.istiqamah.family.domain.Prayer
import com.istiqamah.family.domain.SalahStatus
import com.istiqamah.family.domain.Track
import com.istiqamah.family.i18n.plural
import com.istiqamah.family.i18n.t
import com.istiqamah.family.ui.components.Lantern
import com.istiqamah.family.ui.components.LocalStarRules
import com.istiqamah.family.ui.components.Symbol
import com.istiqamah.family.ui.components.starsLabel
import com.istiqamah.family.ui.deeds.KidDeeds
import com.istiqamah.family.ui.format.daysShort
import com.istiqamah.family.ui.garden.BadgeCelebration
import com.istiqamah.family.ui.pin.PinDialog
import com.istiqamah.family.ui.theme.IfColors
import org.koin.compose.viewmodel.koinViewModel
import org.koin.core.parameter.parametersOf

/**
 * Little Lanterns kid mode. It cannot open settings, links or purchases; leaving it needs the parent PIN.
 */
@OptIn(ExperimentalComposeUiApi::class)
@Composable
fun KidTodayScreen(
    childId: Long,
    verifyPin: suspend (String) -> Boolean,
    onExit: () -> Unit,
    onOpenDuas: () -> Unit,
    onOpenSalahLearning: () -> Unit,
    onOpenStory: (Int) -> Unit,
    onOpenShop: () -> Unit,
    onOpenGarden: () -> Unit,
    viewModel: KidTodayViewModel = koinViewModel(key = "kid-$childId") { parametersOf(childId) },
) {
    val today by viewModel.today.collectAsStateWithLifecycle()
    val celebration by viewModel.celebration.collectAsStateWithLifecycle()
    val learning by viewModel.learning.collectAsStateWithLifecycle()
    val story by viewModel.story.collectAsStateWithLifecycle()
    val deeds by viewModel.deeds.collectAsStateWithLifecycle()
    var askingPin by remember { mutableStateOf(false) }
    var choosingFor by remember { mutableStateOf<Prayer?>(null) }

    BackHandler { askingPin = true }

    val data = today ?: return
    val rules = LocalStarRules.current
    Column(Modifier.fillMaxSize().background(IfColors.Cream)) {
        Column(Modifier.weight(1f).verticalScroll(rememberScrollState())) {
            KidHeader(data, onLock = { askingPin = true })
            Column(Modifier.padding(horizontal = 16.dp, vertical = 12.dp)) {
                if (data.firstStarOfDay) IntentionCard()
                Spacer(Modifier.height(12.dp))
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(t("My prayers"), Modifier.weight(1f), style = MaterialTheme.typography.titleMedium)
                    Text(t("{0} of {1} done", data.prayersDone, data.child.targetPrayers.size), style = MaterialTheme.typography.bodySmall, color = IfColors.Muted)
                }
                Spacer(Modifier.height(10.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Prayer.entries.forEach { prayer ->
                        PrayerTile(
                            prayer = prayer,
                            data = data,
                            modifier = Modifier.weight(1f),
                            onClick = { if (data.logs[prayer] == null) choosingFor = prayer },
                        )
                    }
                }
                if (Track.SALAH in data.child.tracks) {
                    Spacer(Modifier.height(10.dp))
                    LinkRow("🕌", t("Learn to pray"), t("Wudu, adhan and prayer, step by step"), onOpenSalahLearning)
                }
                val task = learning?.takeIf { Track.QURAN in data.child.tracks }?.kidTask
                val storyJourney = story?.takeIf { Track.SEERAH in data.child.tracks }
                val storyTask = storyJourney?.kidStory
                val storyLesson = storyJourney?.kidLessonId
                val habits = deeds?.takeIf { it.enabled }
                if (task != null || storyTask != null || habits != null) {
                    Spacer(Modifier.height(20.dp))
                    Text(t("Today's learning"), style = MaterialTheme.typography.titleMedium)
                    Spacer(Modifier.height(10.dp))
                    task?.let { LearningRow(it, icon = "📖", stars = rules.quranSession, onClick = viewModel::logLearning) }
                    if (task != null && storyTask != null) Spacer(Modifier.height(8.dp))
                    if (storyTask != null && storyLesson != null) {
                        // A heard story can still be opened to answer its questions or do its activity.
                        LearningRow(storyTask, icon = "🌙", stars = rules.seerahHeard, alwaysOpen = true, onClick = { onOpenStory(storyLesson) })
                    }
                    if (habits != null) {
                        if (task != null || storyTask != null) Spacer(Modifier.height(8.dp))
                        LinkRow("🤲", t("My duas"), t("Read and learn everyday duas"), onOpenDuas)
                    }
                }
                if (habits != null && habits.active.isNotEmpty()) {
                    Spacer(Modifier.height(20.dp))
                    Text(t("Good deeds"), style = MaterialTheme.typography.titleMedium)
                    Spacer(Modifier.height(10.dp))
                    KidDeeds(habits, onToggle = viewModel::toggleDeed)
                }
                Spacer(Modifier.height(16.dp))
                GardenEntry(onOpenGarden)
                if (data.fullLanternWeek) {
                    Spacer(Modifier.height(16.dp))
                    Text(
                        t("🏅 Full Lantern Week! MashaAllah!"),
                        style = MaterialTheme.typography.titleMedium,
                        color = IfColors.Emerald,
                    )
                }
            }
        }
        StarsBar(data, onShop = onOpenShop)
    }
    BadgeCelebration(childId)

    choosingFor?.let { prayer ->
        AlertDialog(
            onDismissRequest = { choosingFor = null },
            containerColor = IfColors.Cream,
            title = { Text(t("{0} prayer", prayer.displayName), style = MaterialTheme.typography.titleLarge) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    KidChoice(t("I prayed 🤲")) { viewModel.log(prayer, SalahStatus.PRAYED); choosingFor = null }
                    KidChoice(t("With my family or at the masjid 🕌")) { viewModel.log(prayer, SalahStatus.PRAYED_WITH_FAMILY); choosingFor = null }
                    KidChoice(t("A little late ⏰")) { viewModel.log(prayer, SalahStatus.PRAYED_LATE); choosingFor = null }
                }
            },
            confirmButton = { TextButton(onClick = { choosingFor = null }) { Text(t("Not yet"), color = IfColors.Emerald) } },
        )
    }

    celebration?.let { result -> Celebration(result, data.child.name, onDone = viewModel::dismissCelebration) }

    if (askingPin) {
        PinDialog(
            action = t("leave kid mode"),
            alwaysAsk = true,
            verify = verifyPin,
            onUnlocked = {
                askingPin = false
                onExit()
            },
            onDismiss = { askingPin = false },
        )
    }
}

/** "My garden 🌱": the child's plants and badges. */
@Composable
private fun GardenEntry(onClick: () -> Unit) {
    Row(
        Modifier.fillMaxWidth().clip(RoundedCornerShape(18.dp)).background(IfColors.Mint).clickable(onClick = onClick).padding(16.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Symbol("🌱", style = MaterialTheme.typography.headlineSmall)
        Spacer(Modifier.width(12.dp))
        Column(Modifier.weight(1f)) {
            Text(t("My garden"), style = MaterialTheme.typography.titleMedium, color = IfColors.Ink)
            Text(t("See your plants and badges"), style = MaterialTheme.typography.bodySmall, color = IfColors.Muted)
        }
        Symbol("›", style = MaterialTheme.typography.headlineSmall, color = IfColors.Emerald)
    }
}

@Composable
private fun KidHeader(data: ChildToday, onLock: () -> Unit) {
    Column(
        Modifier.fillMaxWidth()
            .clip(RoundedCornerShape(bottomStart = 32.dp, bottomEnd = 32.dp))
            .background(IfColors.Emerald)
            .statusBarsPadding()
            .padding(20.dp),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Box(Modifier.size(48.dp).clip(CircleShape).background(IfColors.GoldSoft), contentAlignment = Alignment.Center) {
                Text(data.child.avatar.emoji, style = MaterialTheme.typography.titleLarge)
            }
            Spacer(Modifier.width(12.dp))
            Column(Modifier.weight(1f)) {
                Text(t("Little Lanterns"), color = IfColors.Gold, style = MaterialTheme.typography.labelMedium)
                Text(t("Hi {0}!", data.child.name), color = IfColors.Card, style = MaterialTheme.typography.headlineMedium)
            }
            Box(
                Modifier.size(40.dp).clip(CircleShape).border(1.dp, IfColors.Card.copy(alpha = 0.4f), CircleShape)
                    .clickable(onClick = onLock).semantics { contentDescription = t("Parent lock") },
                contentAlignment = Alignment.Center,
            ) { Symbol("🔒") }
        }
        Spacer(Modifier.height(16.dp))
        Text(t("My lanterns this week"), color = IfColors.Card.copy(alpha = 0.8f), style = MaterialTheme.typography.labelMedium)
        Spacer(Modifier.height(8.dp))
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
            data.lanterns.forEachIndexed { i, day ->
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Lantern(lit = day.lit)
                    Spacer(Modifier.height(4.dp))
                    Text(
                        daysShort[i],
                        color = if (day.isToday) IfColors.Gold else IfColors.Card.copy(alpha = 0.8f),
                        style = MaterialTheme.typography.labelSmall,
                    )
                }
            }
        }
    }
}

@Composable
private fun IntentionCard() {
    Row(
        Modifier.fillMaxWidth().clip(RoundedCornerShape(18.dp)).background(IfColors.GoldSoft)
            .border(1.dp, IfColors.Gold, RoundedCornerShape(18.dp)).padding(14.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Symbol("🤍")
        Spacer(Modifier.width(10.dp))
        Text(Praise.intention, style = MaterialTheme.typography.titleSmall, color = IfColors.Ink)
    }
}

@Composable
private fun PrayerTile(prayer: Prayer, data: ChildToday, modifier: Modifier, onClick: () -> Unit) {
    val log = data.logs[prayer]
    val isTarget = prayer in data.child.targetPrayers
    val done = log != null && log.status.counts && log.approved
    val waiting = log != null && !log.approved
    val bg = when {
        done -> IfColors.Emerald
        waiting -> IfColors.GoldSoft
        else -> IfColors.Card
    }
    val border = when {
        done -> IfColors.Emerald
        waiting -> IfColors.Gold
        isTarget -> IfColors.Line
        else -> IfColors.Line.copy(alpha = 0.5f)
    }
    Column(
        modifier.aspectRatio(0.8f).clip(RoundedCornerShape(16.dp)).background(bg)
            .border(1.5.dp, border, RoundedCornerShape(16.dp)).clickable(onClick = onClick).padding(6.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center,
    ) {
        Text(
            when {
                done -> "✓"
                waiting -> "…"
                log?.status == SalahStatus.MISSED -> "·"
                else -> "+"
            },
            color = if (done) IfColors.Card else IfColors.Emerald,
            style = MaterialTheme.typography.titleLarge,
        )
        Text(
            prayer.displayName,
            color = if (done) IfColors.Card else IfColors.Ink.copy(alpha = if (isTarget) 1f else 0.5f),
            style = MaterialTheme.typography.labelSmall,
            textAlign = TextAlign.Center,
        )
    }
}

@Composable
private fun LearningRow(task: KidTask, icon: String, stars: Int, alwaysOpen: Boolean = false, onClick: () -> Unit) {
    Row(
        Modifier.fillMaxWidth().clip(RoundedCornerShape(18.dp))
            .background(if (task.doneToday) IfColors.Mint else IfColors.Card)
            .border(1.5.dp, if (task.doneToday) IfColors.Mint else IfColors.Line, RoundedCornerShape(18.dp))
            .clickable(enabled = alwaysOpen || !task.doneToday, onClick = onClick).padding(14.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(Modifier.size(40.dp).clip(CircleShape).background(IfColors.GoldSoft), contentAlignment = Alignment.Center) {
            Symbol(icon)
        }
        Spacer(Modifier.width(12.dp))
        Column(Modifier.weight(1f)) {
            Text(task.title, style = MaterialTheme.typography.titleSmall, color = IfColors.Ink)
            task.subtitle?.let { Text(it, style = MaterialTheme.typography.bodySmall, color = IfColors.Muted) }
        }
        Text(
            if (task.doneToday) "✓" else starsLabel(stars),
            style = MaterialTheme.typography.titleSmall,
            color = IfColors.Emerald,
        )
    }
}

@Composable
private fun LinkRow(icon: String, title: String, subtitle: String, onClick: () -> Unit) {
    Row(
        Modifier.fillMaxWidth().clip(RoundedCornerShape(18.dp)).background(IfColors.Card)
            .border(1.5.dp, IfColors.Line, RoundedCornerShape(18.dp)).clickable(onClick = onClick).padding(14.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(Modifier.size(40.dp).clip(CircleShape).background(IfColors.GoldSoft), contentAlignment = Alignment.Center) {
            Symbol(icon)
        }
        Spacer(Modifier.width(12.dp))
        Column(Modifier.weight(1f)) {
            Text(title, style = MaterialTheme.typography.titleSmall, color = IfColors.Ink)
            Text(subtitle, style = MaterialTheme.typography.bodySmall, color = IfColors.Muted)
        }
        Symbol("›", style = MaterialTheme.typography.titleLarge, color = IfColors.Emerald)
    }
}

@Composable
private fun StarsBar(data: ChildToday, onShop: () -> Unit) {
    val left = data.child.targetPrayers.count { p -> data.logs[p]?.let { it.approved && it.status.counts } != true }
    Row(
        Modifier.padding(16.dp).navigationBarsPadding().fillMaxWidth().clip(RoundedCornerShape(20.dp))
            .background(IfColors.Emerald).padding(16.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Symbol("★", color = IfColors.Gold, style = MaterialTheme.typography.headlineMedium)
        Spacer(Modifier.width(12.dp))
        Column(Modifier.weight(1f)) {
            Text(t("{0} stars today", data.earnedToday), color = IfColors.Card, style = MaterialTheme.typography.titleLarge)
            Text(
                if (left == 0) t("{0} saved · today's lantern is lit!", data.balance)
                else plural(left, "{1} saved · {0} more prayer lights today's lantern", "{1} saved · {0} more prayers light today's lantern", data.balance),
                color = IfColors.Card.copy(alpha = 0.75f),
                style = MaterialTheme.typography.bodySmall,
            )
        }
        Text(
            t("Shop"),
            Modifier.clip(RoundedCornerShape(50)).background(IfColors.Gold).clickable(onClick = onShop).padding(horizontal = 16.dp, vertical = 10.dp),
            color = IfColors.Emerald,
            style = MaterialTheme.typography.titleSmall,
        )
    }
}

@Composable
private fun KidChoice(label: String, onClick: () -> Unit) {
    Box(
        Modifier.fillMaxWidth().clip(RoundedCornerShape(14.dp)).background(IfColors.Card).clickable(onClick = onClick).padding(16.dp),
    ) { Text(label, style = MaterialTheme.typography.titleSmall) }
}

/** Praise first, then the stars. Waiting logs say a parent will check. */
@Composable
private fun Celebration(result: LogResult, name: String, onDone: () -> Unit) {
    AlertDialog(
        onDismissRequest = onDone,
        containerColor = IfColors.Cream,
        title = { Text(result.praise, style = MaterialTheme.typography.headlineSmall, color = IfColors.Emerald, textAlign = TextAlign.Center) },
        text = {
            Column(Modifier.fillMaxWidth(), horizontalAlignment = Alignment.CenterHorizontally) {
                when {
                    result.waitingForApproval -> Text(t("Sent to Baba or Mama to check, {0}.", name), textAlign = TextAlign.Center)
                    result.starsAwarded > 0 -> Text(starsLabel(result.starsAwarded), style = MaterialTheme.typography.displaySmall, color = IfColors.Gold)
                    result.cappedBy > 0 -> Text(t("You've collected all your stars for today!"), textAlign = TextAlign.Center)
                }
                if (result.lanternLit) {
                    Spacer(Modifier.height(12.dp))
                    Lantern(lit = true, modifier = Modifier.size(width = 36.dp, height = 52.dp))
                    Text(t("Today's lantern is lit!"), style = MaterialTheme.typography.titleMedium)
                }
            }
        },
        confirmButton = { TextButton(onClick = onDone) { Text(t("Alhamdulillah"), color = IfColors.Emerald) } },
    )
}
