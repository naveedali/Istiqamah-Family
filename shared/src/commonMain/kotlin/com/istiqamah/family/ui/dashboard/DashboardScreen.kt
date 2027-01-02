package com.istiqamah.family.ui.dashboard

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
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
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
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LifecycleEventEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.istiqamah.family.data.ChildSummary
import com.istiqamah.family.data.CoachingRepository
import com.istiqamah.family.data.ReminderSettingsRepository
import com.istiqamah.family.data.SupportRepository
import com.istiqamah.family.data.db.SalahLogEntity
import com.istiqamah.family.domain.CoachingGuide
import com.istiqamah.family.domain.Garden
import com.istiqamah.family.domain.Prayer
import com.istiqamah.family.domain.ReportReminder
import com.istiqamah.family.domain.SalahStatus
import com.istiqamah.family.domain.Track
import com.istiqamah.family.i18n.placeName
import com.istiqamah.family.i18n.plural
import com.istiqamah.family.i18n.t
import com.istiqamah.family.ui.coaching.CoachingCard
import com.istiqamah.family.ui.coaching.MissedPrayerDialog
import com.istiqamah.family.ui.components.EqualGrid
import com.istiqamah.family.ui.components.FamilyPicture
import com.istiqamah.family.ui.components.PictureIcon
import com.istiqamah.family.ui.components.PrayerLandscape
import com.istiqamah.family.ui.components.ChildAvatar
import com.istiqamah.family.ui.components.IfCard
import com.istiqamah.family.ui.components.LocalStarRules
import com.istiqamah.family.ui.components.Pill
import com.istiqamah.family.ui.components.StarCount
import com.istiqamah.family.ui.components.Symbol
import com.istiqamah.family.ui.components.starsLabel
import com.istiqamah.family.ui.format.formatDayHeader
import com.istiqamah.family.ui.format.formatTime
import com.istiqamah.family.ui.format.notStartedText
import com.istiqamah.family.ui.pin.PinDialog
import com.istiqamah.family.ui.reminders.rememberReminderPermission
import com.istiqamah.family.ui.support.SupportCard
import com.istiqamah.family.ui.theme.IfColors
import org.koin.compose.koinInject
import org.koin.compose.viewmodel.koinViewModel
import kotlinx.datetime.LocalTime

private data class PinRequest(val reason: String, val action: () -> Unit)

@Composable
fun DashboardScreen(
    verifyPin: suspend (String) -> Boolean,
    onOpenKidMode: (Long) -> Unit,
    onOpenGarden: (Long) -> Unit,
    onOpenQuran: (Long) -> Unit,
    onOpenSeerah: (Long) -> Unit,
    onOpenGoodDeeds: (Long) -> Unit,
    onOpenDuas: (Long) -> Unit,
    onOpenSalahLearning: (Long) -> Unit,
    onOpenApprovals: () -> Unit,
    onOpenReport: (weeksBack: Int) -> Unit,
    onOpenReminders: () -> Unit,
    onOpenSettings: () -> Unit,
    onOpenSupport: () -> Unit,
    onOpenCoaching: () -> Unit,
    onOpenCoachingLesson: (Int) -> Unit,
    viewModel: DashboardViewModel = koinViewModel(),
) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    val reminderSettings: ReminderSettingsRepository = koinInject()
    val cardDismissed by reminderSettings.cardDismissed.collectAsStateWithLifecycle()
    val permission = rememberReminderPermission()
    val support: SupportRepository = koinInject()
    val askForSupport by support.reminderVisible.collectAsStateWithLifecycle()
    val coaching: CoachingRepository = koinInject()
    val lesson by coaching.offer.collectAsStateWithLifecycle(null)
    LifecycleEventEffect(Lifecycle.Event.ON_RESUME) {
        support.refreshReminder()
        coaching.refreshDay()
    }
    var wordsAfterMissed by remember { mutableStateOf<String?>(null) }
    var sheetFor by remember { mutableStateOf<Pair<ChildSummary, Prayer>?>(null) }
    var pinRequest by remember { mutableStateOf<PinRequest?>(null) }

    LazyColumn(
        Modifier.fillMaxSize().background(IfColors.Cream),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        item { Header(state, onRewards = { pinRequest = PinRequest(t("open Rewards"), onOpenApprovals) }, onReport = { onOpenReport(0) }, onReminders = onOpenReminders, onSettings = { pinRequest = PinRequest(t("open Settings"), onOpenSettings) }) }
        if (!cardDismissed && permission.permitted == false) {
            item { ReminderCard(onTurnOn = permission.ask, onNotNow = reminderSettings::dismissCard) }
        }
        state.reportWeeksBack?.let { weeksBack ->
            item { ReportCard(ReportReminder.title(weeksBack), onOpen = { onOpenReport(weeksBack) }) }
        }
        if (state.pendingCount > 0) {
            item {
                ApprovalBanner(
                    count = state.pendingCount,
                    text = state.pendingSummary.orEmpty(),
                    onReview = { pinRequest = PinRequest(t("review your children's requests"), onOpenApprovals) },
                )
            }
        }
        lesson?.let { lesson ->
            item { CoachingCard(lesson, onOpen = { onOpenCoachingLesson(lesson.id) }, onLater = coaching::hideOffer) }
        }
        if (askForSupport) {
            item {
                SupportCard(
                    onOpen = {
                        pinRequest = PinRequest(t("open the store")) {
                            support.dismissReminder()
                            onOpenSupport()
                        }
                    },
                    onLater = support::dismissReminder,
                    onNever = support::neverAskAgain,
                )
            }
        }
        items(state.children, key = { it.child.id }) { summary ->
            ChildCard(
                summary = summary,
                notStarted = state.notStarted.keys,
                onPrayerTap = { prayer -> sheetFor = summary to prayer },
                quranLine = state.quranLines[summary.child.id],
                seerahLine = state.seerahLines[summary.child.id],
                deedsLine = state.deedLines[summary.child.id],
                duasMemorised = state.duasMemorised[summary.child.id] ?: 0,
                onKidMode = { onOpenKidMode(summary.child.id) },
                onGarden = { onOpenGarden(summary.child.id) },
                onQuran = { onOpenQuran(summary.child.id) },
                onSeerah = { onOpenSeerah(summary.child.id) },
                onGoodDeeds = { onOpenGoodDeeds(summary.child.id) },
                onDuas = { onOpenDuas(summary.child.id) },
                salahLearningLine = state.salahLearningLines[summary.child.id],
                onSalahLearning = { onOpenSalahLearning(summary.child.id) },
                onSelfLoggingChange = { enabled ->
                    pinRequest = PinRequest(
                        if (enabled) t("let {0} log their own prayers", summary.child.name) else t("stop {0} logging their own prayers", summary.child.name),
                    ) { viewModel.setSelfLogging(summary.child.id, enabled) }
                },
            )
        }
        item {
            Box(Modifier.fillMaxWidth(), contentAlignment = Alignment.Center) {
                TextButton(onClick = onOpenCoaching) { Text(t("🤝 Be their friend: lessons for parents"), color = IfColors.Emerald) }
            }
        }
        item {
            Box(Modifier.fillMaxWidth(), contentAlignment = Alignment.Center) {
                TextButton(onClick = { pinRequest = PinRequest(t("open the store"), onOpenSupport) }) { Text(t("💛 Support the app"), color = IfColors.Muted) }
            }
        }
        item { Spacer(Modifier.navigationBarsPadding().height(16.dp)) }
    }

    sheetFor?.let { (summary, prayer) ->
        StatusSheet(
            childName = summary.child.name,
            prayer = prayer,
            current = summary.logs[prayer],
            opensAt = state.notStarted[prayer],
            onPick = { status ->
                viewModel.log(summary.child.id, prayer, status)
                sheetFor = null
                if (status == SalahStatus.MISSED) wordsAfterMissed = coaching.wordsAfterMissed()
            },
            onClear = {
                viewModel.clear(summary.child.id, prayer)
                sheetFor = null
            },
            onDismiss = { sheetFor = null },
        )
    }

    wordsAfterMissed?.let { words ->
        MissedPrayerDialog(
            words = words,
            onRead = {
                wordsAfterMissed = null
                onOpenCoachingLesson(CoachingGuide.MISSED_PRAYER_LESSON)
            },
            onClose = { wordsAfterMissed = null },
        )
    }

    pinRequest?.let { request ->
        PinDialog(
            action = request.reason,
            verify = verifyPin,
            onUnlocked = {
                pinRequest = null
                request.action()
            },
            onDismiss = { pinRequest = null },
        )
    }
}

@Composable
private fun Header(state: DashboardState, onRewards: () -> Unit, onReport: () -> Unit, onReminders: () -> Unit, onSettings: () -> Unit) {
    Column(
        Modifier.fillMaxWidth()
            .clip(RoundedCornerShape(bottomStart = 32.dp, bottomEnd = 32.dp))
            .background(Brush.verticalGradient(listOf(IfColors.Emerald, Color(0xFF195447))))
            .statusBarsPadding()
            .padding(20.dp),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(state.date?.let(::formatDayHeader).orEmpty(), Modifier.weight(1f), color = IfColors.Gold, style = MaterialTheme.typography.labelLarge)
            HeaderAction("🔔", t("Reminders"), onReminders)
            Spacer(Modifier.width(8.dp))
            HeaderAction("⚙️", t("Settings"), onSettings)
        }
        Spacer(Modifier.height(8.dp))
        Text(t("Our family today"), color = IfColors.Card, style = MaterialTheme.typography.headlineMedium)
        Spacer(Modifier.height(14.dp))
        state.nextPrayer?.let { next ->
            Row(
                Modifier.fillMaxWidth().clip(RoundedCornerShape(22.dp)).background(IfColors.EmeraldSoft)
                    .border(1.dp, IfColors.Gold.copy(alpha = 0.35f), RoundedCornerShape(22.dp)),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Column(Modifier.weight(1f).padding(14.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Text(t("Next prayer · {0}", placeName(state.cityName.substringBefore(','))), color = IfColors.Card.copy(alpha = 0.8f), style = MaterialTheme.typography.labelSmall)
                    Text("${next.prayer.displayName} · ${formatTime(next.localTime)}", color = IfColors.Card, style = MaterialTheme.typography.titleMedium)
                    state.minutesToNext?.let { Pill(inMinutes(it), IfColors.Gold, IfColors.Emerald) }
                }
                PrayerLandscape(Modifier.width(112.dp).height(110.dp))
            }
            Spacer(Modifier.height(14.dp))
        }
        EqualGrid(columns = 2, spacing = 10.dp) {
            HeaderLink(FamilyPicture.REPORT, t("Report ›"), onReport)
            HeaderLink(FamilyPicture.REWARDS, t("Rewards ›"), onRewards)
        }
    }
}

@Composable
private fun HeaderAction(icon: String, label: String, onClick: () -> Unit) {
    Box(
        Modifier.size(44.dp).clip(CircleShape).background(IfColors.Card.copy(alpha = 0.12f))
            .clickable(onClick = onClick).semantics { contentDescription = label },
        contentAlignment = Alignment.Center,
    ) { Symbol(icon, style = MaterialTheme.typography.titleMedium) }
}

@Composable
private fun HeaderLink(picture: FamilyPicture, label: String, onClick: () -> Unit) {
    Row(
        Modifier.clip(RoundedCornerShape(16.dp)).background(IfColors.Card.copy(alpha = 0.12f))
            .clickable(onClick = onClick).padding(horizontal = 10.dp, vertical = 6.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        PictureIcon(picture, Modifier.size(30.dp))
        Spacer(Modifier.width(6.dp))
        Text(label, color = IfColors.Card, style = MaterialTheme.typography.labelLarge)
    }
}

private fun inMinutes(minutes: Long): String = when {
    minutes < 1 -> t("now")
    minutes < 60 -> t("in {0} min", minutes)
    else -> t("in {0} h {1} min", minutes / 60, minutes % 60)
}

/** Shown once, until dismissed or notifications are allowed. Never asks cold at launch. */
@Composable
private fun ReminderCard(onTurnOn: () -> Unit, onNotNow: () -> Unit) {
    Column(
        Modifier.padding(horizontal = 16.dp).fillMaxWidth().clip(RoundedCornerShape(18.dp))
            .background(IfColors.GoldSoft).padding(14.dp),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Symbol("🔔", style = MaterialTheme.typography.titleLarge)
            Spacer(Modifier.width(12.dp))
            Column(Modifier.weight(1f)) {
                Text(t("Prayer reminders"), style = MaterialTheme.typography.titleSmall, color = IfColors.Ink)
                Text(
                    t("Get a gentle reminder at each prayer time to check in with your children."),
                    style = MaterialTheme.typography.bodySmall,
                    color = IfColors.Muted,
                )
            }
        }
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
            TextButton(onClick = onNotNow) { Text(t("Not now"), color = IfColors.Muted) }
            TextButton(onClick = onTurnOn) { Text(t("Turn on"), color = IfColors.Emerald) }
        }
    }
}

/** Sunday evening and Monday: the week's report, one tap away. */
@Composable
private fun ReportCard(title: String, onOpen: () -> Unit) {
    Row(
        Modifier.padding(horizontal = 16.dp).fillMaxWidth().clip(RoundedCornerShape(18.dp))
            .background(IfColors.Mint).clickable(onClick = onOpen).padding(14.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Symbol("📜", style = MaterialTheme.typography.titleLarge)
        Spacer(Modifier.width(12.dp))
        Column(Modifier.weight(1f)) {
            Text(title, style = MaterialTheme.typography.titleSmall, color = IfColors.Ink)
            Text(t("Each child's week and one gentle focus"), style = MaterialTheme.typography.bodySmall, color = IfColors.Muted)
        }
        Text(t("Open"), style = MaterialTheme.typography.labelLarge, color = IfColors.Emerald)
    }
}

@Composable
private fun ApprovalBanner(count: Int, text: String, onReview: () -> Unit) {
    Row(
        Modifier.padding(horizontal = 16.dp).fillMaxWidth().clip(RoundedCornerShape(18.dp))
            .background(IfColors.GoldSoft).clickable(onClick = onReview).padding(14.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(Modifier.size(30.dp).clip(CircleShape).background(IfColors.Gold), contentAlignment = Alignment.Center) {
            Text("$count", style = MaterialTheme.typography.labelLarge, color = IfColors.Emerald)
        }
        Spacer(Modifier.width(12.dp))
        Text(text, Modifier.weight(1f), style = MaterialTheme.typography.bodyMedium, color = IfColors.Ink)
        Text(t("Review"), style = MaterialTheme.typography.labelLarge, color = IfColors.Emerald)
    }
}

@Composable
private fun ChildCard(
    summary: ChildSummary,
    notStarted: Set<Prayer>,
    onPrayerTap: (Prayer) -> Unit,
    quranLine: String?,
    seerahLine: String?,
    deedsLine: String?,
    duasMemorised: Int,
    onKidMode: () -> Unit,
    onGarden: () -> Unit,
    onQuran: () -> Unit,
    onSeerah: () -> Unit,
    onGoodDeeds: () -> Unit,
    onDuas: () -> Unit,
    salahLearningLine: String?,
    onSalahLearning: () -> Unit,
    onSelfLoggingChange: (Boolean) -> Unit,
) {
    val child = summary.child
    IfCard(Modifier.padding(horizontal = 16.dp)) {
        Column {
            Row(verticalAlignment = Alignment.CenterVertically) {
                ChildAvatar(child, size = 54.dp)
                Spacer(Modifier.width(12.dp))
                Column(Modifier.weight(1f)) {
                    Text(child.name, style = MaterialTheme.typography.titleLarge, color = IfColors.Ink)
                    Text(t("Age {0} · {1}", summary.age, subtitle(summary)), style = MaterialTheme.typography.bodySmall, color = IfColors.Muted)
                }
                Box(
                    Modifier.clip(RoundedCornerShape(50)).background(IfColors.GoldSoft).padding(horizontal = 10.dp, vertical = 5.dp),
                ) { StarCount(summary.balance) }
            }
            Spacer(Modifier.height(16.dp))
            EqualGrid(columns = Prayer.entries.size, spacing = 6.dp) {
                Prayer.entries.forEach { prayer ->
                    PrayerChip(
                        prayer = prayer,
                        log = summary.logs[prayer],
                        isTarget = prayer in child.targetPrayers,
                        started = prayer !in notStarted,
                        onClick = { onPrayerTap(prayer) },
                    )
                }
            }
            Spacer(Modifier.height(14.dp))
            Row(
                Modifier.fillMaxWidth().clip(RoundedCornerShape(18.dp)).background(Color(0xFFE6F1EB))
                    .clickable(onClick = onKidMode).padding(12.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                PictureIcon(FamilyPicture.LANTERN, Modifier.size(40.dp))
                Spacer(Modifier.width(10.dp))
                Column(Modifier.weight(1f)) {
                    Text(t("Kid mode ›"), style = MaterialTheme.typography.titleSmall, color = IfColors.Emerald)
                    Text(
                        if (summary.lanternLit) t("Today's lantern is lit") else t("{0} to light today's lantern", remaining(summary)),
                        style = MaterialTheme.typography.bodySmall, color = IfColors.Muted,
                    )
                }
            }
            Spacer(Modifier.height(10.dp))
            val tiles = buildList {
                add(ActivityTile(FamilyPicture.GARDEN, t("🌱 Garden ›"), "", Color(0xFFF8E8E5), onGarden))
                if (Track.SALAH in child.tracks) add(ActivityTile(FamilyPicture.PRAYER, t("Learn to pray ›"), salahLearningLine.orEmpty(), Color(0xFFE6F1F8), onSalahLearning))
                if (Track.QURAN in child.tracks) add(ActivityTile(FamilyPicture.QURAN, t("Quran ›"), quranLine.orEmpty(), Color(0xFFE6F2E7), onQuran))
                if (Track.SEERAH in child.tracks) add(ActivityTile(FamilyPicture.STORY, t("Seerah ›"), seerahLine.orEmpty(), Color(0xFFF0EAF9), onSeerah))
                if (Track.GOOD_DEEDS in child.tracks) {
                    add(ActivityTile(FamilyPicture.DEEDS, t("Good deeds ›"), deedsLine.orEmpty(), Color(0xFFFFEAE2), onGoodDeeds))
                    add(ActivityTile(FamilyPicture.DUAS, t("Duas ›"), t("Duas memorised: {0}", duasMemorised), Color(0xFFFFF1D9), onDuas))
                }
            }
            EqualGrid(columns = 2) { tiles.forEach { tile -> ActivityCard(tile) } }
            Spacer(Modifier.height(8.dp))
            if (Track.GOOD_DEEDS !in child.tracks) {
                TextButton(onClick = onGoodDeeds) { Text(t("+ Add good deeds and duas"), color = IfColors.Muted) }
            }
            if (child.ageBand.canSelfLog) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(t("{0} logs their own prayers", child.name), Modifier.weight(1f), style = MaterialTheme.typography.bodySmall, color = IfColors.Ink)
                    Switch(
                        checked = child.selfLogging,
                        onCheckedChange = onSelfLoggingChange,
                        colors = SwitchDefaults.colors(checkedTrackColor = IfColors.Emerald),
                    )
                }
            }
        }
    }
}

private data class ActivityTile(
    val picture: FamilyPicture,
    val label: String,
    val detail: String,
    val background: Color,
    val open: () -> Unit,
)

@Composable
private fun ActivityCard(tile: ActivityTile) {
    Column(
        Modifier.clip(RoundedCornerShape(16.dp)).background(tile.background)
            .clickable(onClick = tile.open).padding(12.dp),
        verticalArrangement = Arrangement.spacedBy(4.dp),
    ) {
        PictureIcon(tile.picture, Modifier.size(36.dp))
        Text(tile.label.removePrefix("🌱 ").removeSuffix(" ›"), style = MaterialTheme.typography.titleSmall, color = IfColors.Emerald)
        if (tile.detail.isNotEmpty()) {
            Text(tile.detail, style = MaterialTheme.typography.bodySmall, color = IfColors.Muted)
        }
    }
}

private fun subtitle(summary: ChildSummary): String = when {
    summary.child.selfLogging -> t("logs own prayers")
    summary.child.targetPrayers.size == Prayer.entries.size -> t("practising all five")
    else -> plural(summary.child.targetPrayers.size, "{0} practice prayer", "{0} practice prayers")
}

private fun remaining(summary: ChildSummary): String {
    val left = summary.child.targetPrayers.count { p -> summary.logs[p]?.let { it.approved && it.status.counts } != true }
    return plural(left, "{0} more prayer", "{0} more prayers")
}

@Composable
private fun PrayerChip(prayer: Prayer, log: SalahLogEntity?, isTarget: Boolean, started: Boolean, onClick: () -> Unit) {
    val (bg, fg) = when {
        log == null && !started -> IfColors.Chip.copy(alpha = 0.5f) to IfColors.Ink.copy(alpha = 0.45f)
        log == null -> (if (isTarget) IfColors.Chip else IfColors.Chip.copy(alpha = 0.5f)) to IfColors.Ink.copy(alpha = if (isTarget) 1f else 0.45f)
        !log.approved -> IfColors.GoldSoft to IfColors.Emerald
        log.status == SalahStatus.MISSED -> IfColors.Chip to IfColors.Muted
        log.status == SalahStatus.PRAYED_LATE -> IfColors.Gold to IfColors.Emerald
        else -> IfColors.Emerald to IfColors.Card
    }
    Box(
        Modifier.clip(RoundedCornerShape(10.dp)).background(bg).clickable(onClick = onClick).padding(vertical = 8.dp),
        contentAlignment = Alignment.Center,
    ) {
        Text(prayer.displayName, color = fg, style = MaterialTheme.typography.labelSmall, textAlign = TextAlign.Center)
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun StatusSheet(
    childName: String,
    prayer: Prayer,
    current: SalahLogEntity?,
    opensAt: LocalTime?,
    onPick: (SalahStatus) -> Unit,
    onClear: () -> Unit,
    onDismiss: () -> Unit,
) {
    val rules = LocalStarRules.current
    ModalBottomSheet(onDismissRequest = onDismiss, containerColor = IfColors.Cream) {
        Column(Modifier.padding(horizontal = 20.dp).padding(bottom = 28.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Text("$childName · ${prayer.displayName}", style = MaterialTheme.typography.titleLarge)
            if (opensAt != null) {
                Text(notStartedText(prayer, opensAt), style = MaterialTheme.typography.bodyMedium, color = IfColors.Ink)
            } else {
                if (current != null && !current.approved) {
                    Text(t("{0} logged this. Picking a status approves it.", childName), style = MaterialTheme.typography.bodySmall, color = IfColors.Muted)
                }
                StatusOption(t("Prayed"), starsLabel(rules.prayed), current?.status == SalahStatus.PRAYED) { onPick(SalahStatus.PRAYED) }
                StatusOption(t("With family or at the masjid"), starsLabel(rules.prayedWithFamily), current?.status == SalahStatus.PRAYED_WITH_FAMILY) { onPick(SalahStatus.PRAYED_WITH_FAMILY) }
                StatusOption(t("Prayed late"), starsLabel(rules.prayedLate), current?.status == SalahStatus.PRAYED_LATE) { onPick(SalahStatus.PRAYED_LATE) }
                StatusOption(t("Missed"), t("Private, no stars lost"), current?.status == SalahStatus.MISSED) { onPick(SalahStatus.MISSED) }
            }
            if (current != null) {
                TextButton(onClick = onClear) { Text(t("Clear this log"), color = IfColors.Muted) }
            }
        }
    }
}

@Composable
private fun StatusOption(label: String, detail: String, selected: Boolean, onClick: () -> Unit) {
    Row(
        Modifier.fillMaxWidth().clip(RoundedCornerShape(14.dp))
            .background(if (selected) IfColors.Emerald else IfColors.Card)
            .clickable(onClick = onClick).padding(16.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        val fg = if (selected) IfColors.Card else IfColors.Ink
        Text(label, Modifier.weight(1f), style = MaterialTheme.typography.titleSmall, color = fg)
        Text(detail, style = MaterialTheme.typography.bodySmall, color = if (selected) IfColors.Gold else IfColors.Muted)
    }
}

