package com.istiqamah.family.ui.dashboard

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
import com.istiqamah.family.ui.components.ChildAvatar
import com.istiqamah.family.ui.components.IfCard
import com.istiqamah.family.ui.components.LocalStarRules
import com.istiqamah.family.ui.components.Pill
import com.istiqamah.family.ui.components.StarCount
import com.istiqamah.family.ui.components.Symbol
import com.istiqamah.family.ui.components.starsLabel
import com.istiqamah.family.ui.format.formatDayHeader
import com.istiqamah.family.ui.format.formatTime
import com.istiqamah.family.ui.pin.PinDialog
import com.istiqamah.family.ui.reminders.rememberReminderPermission
import com.istiqamah.family.ui.support.SupportCard
import com.istiqamah.family.ui.theme.IfColors
import org.koin.compose.koinInject
import org.koin.compose.viewmodel.koinViewModel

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
            .clip(RoundedCornerShape(bottomStart = 28.dp, bottomEnd = 28.dp))
            .background(IfColors.Emerald)
            .statusBarsPadding()
            .padding(20.dp),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(state.date?.let(::formatDayHeader).orEmpty(), Modifier.weight(1f), color = IfColors.Gold, style = MaterialTheme.typography.labelMedium)
            Box(
                Modifier.size(40.dp).clip(CircleShape).clickable(onClick = onReminders)
                    .semantics { contentDescription = t("Reminders") },
                contentAlignment = Alignment.Center,
            ) { Symbol("🔔", style = MaterialTheme.typography.titleMedium) }
            Box(
                Modifier.size(40.dp).clip(CircleShape).clickable(onClick = onSettings)
                    .semantics { contentDescription = t("Settings") },
                contentAlignment = Alignment.Center,
            ) { Symbol("⚙️", color = IfColors.Card, style = MaterialTheme.typography.titleMedium) }
        }
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(t("Our family today"), Modifier.weight(1f), color = IfColors.Card, style = MaterialTheme.typography.headlineMedium)
            Text(
                t("Report ›"),
                Modifier.clip(RoundedCornerShape(50)).clickable(onClick = onReport).padding(horizontal = 10.dp, vertical = 6.dp),
                color = IfColors.Gold,
                style = MaterialTheme.typography.labelLarge,
            )
            Text(
                t("Rewards ›"),
                Modifier.clip(RoundedCornerShape(50)).clickable(onClick = onRewards).padding(horizontal = 10.dp, vertical = 6.dp),
                color = IfColors.Gold,
                style = MaterialTheme.typography.labelLarge,
            )
        }
        Spacer(Modifier.height(14.dp))
        state.nextPrayer?.let { next ->
            Row(
                Modifier.fillMaxWidth().clip(RoundedCornerShape(16.dp)).background(IfColors.EmeraldSoft).padding(14.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Column(Modifier.weight(1f)) {
                    Text(t("Next prayer · {0}", placeName(state.cityName.substringBefore(','))), color = IfColors.Card.copy(alpha = 0.7f), style = MaterialTheme.typography.labelSmall)
                    Text("${next.prayer.displayName} · ${formatTime(next.localTime)}", color = IfColors.Card, style = MaterialTheme.typography.titleMedium)
                }
                state.minutesToNext?.let { Pill(inMinutes(it), IfColors.Gold, IfColors.Emerald) }
            }
        }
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
                ChildAvatar(child)
                Spacer(Modifier.width(12.dp))
                Column(Modifier.weight(1f)) {
                    Text(child.name, style = MaterialTheme.typography.titleMedium)
                    Text(t("Age {0} · {1}", summary.age, subtitle(summary)), style = MaterialTheme.typography.bodySmall, color = IfColors.Muted)
                }
                Text(
                    t("🌱 Garden ›"),
                    Modifier.clip(RoundedCornerShape(50)).clickable(onClick = onGarden).padding(horizontal = 8.dp, vertical = 6.dp),
                    style = MaterialTheme.typography.labelLarge,
                    color = IfColors.Emerald,
                )
                Spacer(Modifier.width(4.dp))
                StarCount(summary.balance)
            }
            Spacer(Modifier.height(12.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                Prayer.entries.forEach { prayer ->
                    PrayerChip(
                        prayer = prayer,
                        log = summary.logs[prayer],
                        isTarget = prayer in child.targetPrayers,
                        modifier = Modifier.weight(1f),
                        onClick = { onPrayerTap(prayer) },
                    )
                }
            }
            Spacer(Modifier.height(8.dp))
            ActivityRow(
                if (summary.lanternLit) t("Today's lantern is lit") else t("{0} to light today's lantern", remaining(summary)),
                t("Kid mode ›"),
                onKidMode,
            )
            if (Track.SALAH in child.tracks) ActivityRow(salahLearningLine.orEmpty(), t("Learn to pray ›"), onSalahLearning)
            if (Track.QURAN in child.tracks) ActivityRow(quranLine.orEmpty(), t("Quran ›"), onQuran)
            if (Track.SEERAH in child.tracks) ActivityRow(seerahLine.orEmpty(), t("Seerah ›"), onSeerah)
            if (Track.GOOD_DEEDS in child.tracks) {
                ActivityRow(deedsLine.orEmpty(), t("Good deeds ›"), onGoodDeeds)
                ActivityRow(t("Duas memorised: {0}", duasMemorised), t("Duas ›"), onDuas)
            } else {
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

/** One activity per row: where the child is, and the link that opens it. */
@Composable
private fun ActivityRow(line: String, link: String, onOpen: () -> Unit) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        Text(line, Modifier.weight(1f), style = MaterialTheme.typography.bodySmall, color = IfColors.Muted)
        TextButton(onClick = onOpen) { Text(link, color = IfColors.Emerald) }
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
private fun PrayerChip(prayer: Prayer, log: SalahLogEntity?, isTarget: Boolean, modifier: Modifier, onClick: () -> Unit) {
    val (bg, fg) = when {
        log == null -> (if (isTarget) IfColors.Chip else IfColors.Chip.copy(alpha = 0.5f)) to IfColors.Ink.copy(alpha = if (isTarget) 1f else 0.45f)
        !log.approved -> IfColors.GoldSoft to IfColors.Emerald
        log.status == SalahStatus.MISSED -> IfColors.Chip to IfColors.Muted
        log.status == SalahStatus.PRAYED_LATE -> IfColors.Gold to IfColors.Emerald
        else -> IfColors.Emerald to IfColors.Card
    }
    Box(
        modifier.clip(RoundedCornerShape(10.dp)).background(bg).clickable(onClick = onClick).padding(vertical = 8.dp),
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
    onPick: (SalahStatus) -> Unit,
    onClear: () -> Unit,
    onDismiss: () -> Unit,
) {
    val rules = LocalStarRules.current
    ModalBottomSheet(onDismissRequest = onDismiss, containerColor = IfColors.Cream) {
        Column(Modifier.padding(horizontal = 20.dp).padding(bottom = 28.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Text("$childName · ${prayer.displayName}", style = MaterialTheme.typography.titleLarge)
            if (current != null && !current.approved) {
                Text(t("{0} logged this. Picking a status approves it.", childName), style = MaterialTheme.typography.bodySmall, color = IfColors.Muted)
            }
            StatusOption(t("Prayed"), starsLabel(rules.prayed), current?.status == SalahStatus.PRAYED) { onPick(SalahStatus.PRAYED) }
            StatusOption(t("With family or at the masjid"), starsLabel(rules.prayedWithFamily), current?.status == SalahStatus.PRAYED_WITH_FAMILY) { onPick(SalahStatus.PRAYED_WITH_FAMILY) }
            StatusOption(t("Prayed late"), starsLabel(rules.prayedLate), current?.status == SalahStatus.PRAYED_LATE) { onPick(SalahStatus.PRAYED_LATE) }
            StatusOption(t("Missed"), t("Private, no stars lost"), current?.status == SalahStatus.MISSED) { onPick(SalahStatus.MISSED) }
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

