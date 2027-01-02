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
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalWindowInfo
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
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
import com.istiqamah.family.ui.components.FamilyPicture
import com.istiqamah.family.ui.components.PictureIcon
import com.istiqamah.family.ui.components.Lantern
import com.istiqamah.family.ui.components.LocalStarRules
import com.istiqamah.family.ui.components.Symbol
import com.istiqamah.family.ui.components.starsLabel
import com.istiqamah.family.ui.deeds.KidDeeds
import com.istiqamah.family.ui.format.daysShort
import com.istiqamah.family.ui.format.notStartedText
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
    onOpenQuizzes: () -> Unit,
    onOpenShop: () -> Unit,
    onOpenGarden: () -> Unit,
    viewModel: KidTodayViewModel = koinViewModel(key = "kid-$childId") { parametersOf(childId) },
) {
    val today by viewModel.today.collectAsStateWithLifecycle()
    val notStarted by viewModel.notStarted.collectAsStateWithLifecycle()
    val celebration by viewModel.celebration.collectAsStateWithLifecycle()
    val learning by viewModel.learning.collectAsStateWithLifecycle()
    val story by viewModel.story.collectAsStateWithLifecycle()
    val deeds by viewModel.deeds.collectAsStateWithLifecycle()
    var askingPin by remember { mutableStateOf(false) }
    var choosingFor by remember { mutableStateOf<Prayer?>(null) }
    val sprinkles = remember { SprinklesState() }
    // The task just completed: a prayer, the Quran row or a good deed's id.
    var completed by remember { mutableStateOf<Any?>(null) }
    val praise = afterSprinkles(sprinkles, celebration, completed)

    BackHandler { askingPin = true }

    val data = today ?: return
    val rules = LocalStarRules.current
    SprinklesBox(sprinkles) {
        Column(Modifier.fillMaxSize().kidBackdrop()) {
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
                                started = prayer !in notStarted,
                                modifier = Modifier.weight(1f).then(sprinkles.anchor(prayer)),
                                // One celebration at a time.
                                onClick = { if (celebration == null && data.logs[prayer] == null) choosingFor = prayer },
                            )
                        }
                    }
                    if (Track.SALAH in data.child.tracks) {
                        Spacer(Modifier.height(10.dp))
                        LinkRow(FamilyPicture.PRAYER, KidPalette.Pray, t("Learn to pray"), t("Wudu, adhan and prayer, step by step"), onOpenSalahLearning)
                    }
                    val task = learning?.takeIf { Track.QURAN in data.child.tracks }?.kidTask
                    val storyJourney = story?.takeIf { Track.SEERAH in data.child.tracks }
                    val storyTask = storyJourney?.kidStory
                    val storyLesson = storyJourney?.kidLessonId
                    val habits = deeds?.takeIf { it.enabled }
                    if (task != null || storyJourney != null || habits != null) {
                        Spacer(Modifier.height(20.dp))
                        Text(t("Today's learning"), style = MaterialTheme.typography.titleMedium)
                        Spacer(Modifier.height(10.dp))
                        task?.let {
                            LearningRow(
                                it, icon = FamilyPicture.QURAN, tint = KidPalette.Quran, stars = rules.quranSession, iconModifier = sprinkles.anchor(Track.QURAN),
                                onClick = {
                                    if (celebration == null) {
                                        completed = Track.QURAN
                                        viewModel.logLearning()
                                    }
                                },
                            )
                        }
                        if (task != null && storyTask != null) Spacer(Modifier.height(8.dp))
                        if (storyTask != null && storyLesson != null) {
                            // A heard story can still be opened to answer its questions or do its activity.
                            LearningRow(storyTask, icon = FamilyPicture.STORY, tint = KidPalette.Story, stars = rules.seerahHeard, alwaysOpen = true, onClick = { onOpenStory(storyLesson) })
                        }
                        if (storyJourney != null) {
                            if (task != null || storyTask != null) Spacer(Modifier.height(8.dp))
                            LinkRow(FamilyPicture.QUIZ, KidPalette.Quiz, t("Prophet quizzes"), t("What do you know about the prophets?"), onOpenQuizzes)
                        }
                        if (habits != null) {
                            if (task != null || storyJourney != null) Spacer(Modifier.height(8.dp))
                            LinkRow(FamilyPicture.DUAS, KidPalette.Duas, t("My duas"), t("Read and learn everyday duas"), onOpenDuas)
                        }
                    }
                    if (habits != null && habits.active.isNotEmpty()) {
                        Spacer(Modifier.height(20.dp))
                        Text(t("Good deeds"), style = MaterialTheme.typography.titleMedium)
                        Spacer(Modifier.height(10.dp))
                        KidDeeds(
                            habits,
                            onToggle = { id, done ->
                                if (celebration == null) {
                                    completed = id
                                    viewModel.toggleDeed(id, done)
                                }
                            },
                            chipModifier = { sprinkles.anchor(it) },
                        )
                    }
                    Spacer(Modifier.height(16.dp))
                    LinkRow(FamilyPicture.GARDEN, KidPalette.Garden, t("My garden"), t("See your plants and badges"), onOpenGarden)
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
    }
    // New badges wait until the sprinkles and praise are over.
    if (celebration == null) BadgeCelebration(childId)

    choosingFor?.let { prayer ->
        val opensAt = notStarted[prayer]
        val log = { status: SalahStatus ->
            completed = prayer
            viewModel.log(prayer, status)
            choosingFor = null
        }
        AlertDialog(
            onDismissRequest = { choosingFor = null },
            containerColor = IfColors.Cream,
            title = { Text(t("{0} prayer", prayer.displayName), style = MaterialTheme.typography.titleLarge) },
            text = {
                if (opensAt != null) {
                    Text(notStartedText(prayer, opensAt), style = MaterialTheme.typography.bodyLarge, color = IfColors.Ink)
                } else {
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        KidChoice(t("I prayed 🤲")) { log(SalahStatus.PRAYED) }
                        KidChoice(t("With my family or at the masjid 🕌")) { log(SalahStatus.PRAYED_WITH_FAMILY) }
                        KidChoice(t("A little late ⏰")) { log(SalahStatus.PRAYED_LATE) }
                    }
                }
            },
            confirmButton = { TextButton(onClick = { choosingFor = null }) { Text(if (opensAt != null) t("Close") else t("Not yet"), color = IfColors.Emerald) } },
        )
    }

    praise?.let { result -> Celebration(result, data.child.name, onDone = viewModel::dismissCelebration) }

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

@Composable
private fun KidHeader(data: ChildToday, onLock: () -> Unit) {
    Column(
        Modifier.fillMaxWidth()
            .clip(RoundedCornerShape(bottomStart = 32.dp, bottomEnd = 32.dp))
            .background(Brush.verticalGradient(listOf(IfColors.Emerald, androidx.compose.ui.graphics.Color(0xFF246555))))
            .statusBarsPadding()
            .padding(start = 20.dp, top = 20.dp, end = 20.dp),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Box(
                Modifier.size(64.dp).clip(CircleShape).background(IfColors.GoldSoft).border(3.dp, IfColors.Gold, CircleShape),
                contentAlignment = Alignment.Center,
            ) {
                Symbol(data.child.avatar.emoji, fontSize = 32.sp)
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
        // The week's lanterns hang from one string.
        Box(Modifier.fillMaxWidth().height(1.5.dp).background(IfColors.Gold.copy(alpha = 0.6f)))
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
            data.lanterns.forEachIndexed { i, day ->
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Lantern(lit = day.lit, modifier = Modifier.size(width = 30.dp, height = 44.dp))
                    Spacer(Modifier.height(4.dp))
                    Text(
                        daysShort[i],
                        color = if (day.isToday) IfColors.Gold else IfColors.Card.copy(alpha = 0.8f),
                        style = MaterialTheme.typography.labelSmall,
                    )
                }
            }
        }
        // A short phone keeps the room for the prayers.
        val windowHeight = with(LocalDensity.current) { LocalWindowInfo.current.containerSize.height.toDp() }
        if (windowHeight >= 700.dp) {
            Spacer(Modifier.height(14.dp))
            KidSkyline(Modifier.fillMaxWidth().height(58.dp))
            Spacer(Modifier.height(10.dp))
        } else {
            Spacer(Modifier.height(20.dp))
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
private fun PrayerTile(prayer: Prayer, data: ChildToday, started: Boolean, modifier: Modifier, onClick: () -> Unit) {
    val log = data.logs[prayer]
    val isTarget = prayer in data.child.targetPrayers
    val done = log != null && log.status.counts && log.approved
    val waiting = log != null && !log.approved
    val sky = KidPalette.sky(prayer)
    val shape = RoundedCornerShape(18.dp)
    val ink = if (done) IfColors.Card else IfColors.Ink
    val border = when {
        done || waiting -> IfColors.Gold
        else -> sky.ring
    }
    Column(
        modifier.alpha(if (log != null || (isTarget && started)) 1f else 0.6f).clip(shape)
            .background(if (done) SolidColor(IfColors.Emerald) else Brush.verticalGradient(listOf(sky.ring, sky.paper)))
            .border(if (done || waiting) 2.dp else 1.5.dp, border, shape).clickable(onClick = onClick)
            .padding(vertical = 10.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(4.dp),
    ) {
        Symbol(KidPalette.skyEmoji(prayer), color = IfColors.Gold, fontSize = 24.sp)
        Symbol(
            when {
                done -> "✓"
                waiting -> "…"
                log?.status == SalahStatus.MISSED -> "·"
                !started -> "⏳"
                else -> "+"
            },
            color = if (done) IfColors.Gold else IfColors.Emerald,
            style = MaterialTheme.typography.titleLarge,
        )
        Text(
            prayer.displayName,
            color = ink,
            style = MaterialTheme.typography.labelSmall,
            letterSpacing = 0.sp, // "Maghrib" just fits on a narrow phone.
            textAlign = TextAlign.Center,
            maxLines = 1,
        )
    }
}

/** The big round picture at the start of a row. */
@Composable
private fun KidIcon(icon: FamilyPicture, tint: KidTint, modifier: Modifier = Modifier) {
    Box(modifier.size(52.dp).clip(CircleShape).background(tint.ring), contentAlignment = Alignment.Center) {
        PictureIcon(icon, Modifier.size(40.dp))
    }
}

@Composable
private fun LearningRow(
    task: KidTask,
    icon: FamilyPicture,
    tint: KidTint,
    stars: Int,
    alwaysOpen: Boolean = false,
    iconModifier: Modifier = Modifier,
    onClick: () -> Unit,
) {
    Row(
        Modifier.fillMaxWidth().clip(RoundedCornerShape(18.dp))
            .background(if (task.doneToday) IfColors.Mint else tint.paper)
            .border(1.5.dp, if (task.doneToday) IfColors.Mint else tint.ring, RoundedCornerShape(18.dp))
            .clickable(enabled = alwaysOpen || !task.doneToday, onClick = onClick).padding(14.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        KidIcon(icon, tint, iconModifier)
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
private fun LinkRow(icon: FamilyPicture, tint: KidTint, title: String, subtitle: String, onClick: () -> Unit) {
    Row(
        Modifier.fillMaxWidth().clip(RoundedCornerShape(18.dp)).background(tint.paper)
            .border(1.5.dp, tint.ring, RoundedCornerShape(18.dp)).clickable(onClick = onClick).padding(14.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        KidIcon(icon, tint)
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
