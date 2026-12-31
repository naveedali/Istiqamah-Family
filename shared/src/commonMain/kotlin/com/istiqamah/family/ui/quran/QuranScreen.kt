package com.istiqamah.family.ui.quran

import androidx.compose.foundation.Canvas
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
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.istiqamah.family.data.DueItem
import com.istiqamah.family.data.QuranJourney
import com.istiqamah.family.domain.QuranMode
import com.istiqamah.family.domain.QuranRules
import com.istiqamah.family.domain.QuranSessionType
import com.istiqamah.family.domain.QuranTabState
import com.istiqamah.family.domain.RangeProposal
import com.istiqamah.family.domain.Surahs
import com.istiqamah.family.i18n.ltr
import com.istiqamah.family.i18n.plural
import com.istiqamah.family.i18n.t
import com.istiqamah.family.ui.components.IfCard
import com.istiqamah.family.ui.components.LocalStarRules
import com.istiqamah.family.ui.components.Pill
import com.istiqamah.family.ui.components.SectionTitle
import com.istiqamah.family.ui.components.Symbol
import com.istiqamah.family.ui.pin.PinDialog
import com.istiqamah.family.ui.theme.IfColors
import kotlinx.coroutines.delay
import org.koin.compose.viewmodel.koinViewModel
import org.koin.core.parameter.parametersOf

@Composable
fun QuranScreen(
    childId: Long,
    verifyPin: suspend (String) -> Boolean,
    onBack: () -> Unit,
    onOpenPath: () -> Unit,
    onOpenGarden: () -> Unit,
    viewModel: QuranViewModel = koinViewModel(key = "quran-$childId") { parametersOf(childId) },
) {
    val journey by viewModel.journey.collectAsStateWithLifecycle()
    val message by viewModel.message.collectAsStateWithLifecycle()
    val plants by viewModel.gardenPlants.collectAsStateWithLifecycle()
    // The tab being looked at; the daily plan only changes through the explicit button.
    var viewed by remember { mutableStateOf<QuranMode?>(null) }
    var confirmMode by remember { mutableStateOf<QuranMode?>(null) }
    var pendingMode by remember { mutableStateOf<QuranMode?>(null) }
    var proposal by remember { mutableStateOf<RangeProposal?>(null) }

    val data = journey ?: return
    Box(Modifier.fillMaxSize().background(IfColors.Cream)) {
        Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState())) {
            TopBar(title = t("{0}'s Quran", data.child.name), subtitle = t("Daily plan: {0}", data.mode.label), onBack = onBack)
            val tab = QuranTabState(viewed = viewed ?: data.mode, plan = data.mode)
            Column(Modifier.padding(horizontal = 16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                ModeTabs(viewed = tab.viewed, plan = tab.plan, onView = { viewed = it })
                PlanStatus(tab, data.child.name, onMakePlan = { confirmMode = tab.viewed })
                when (tab.viewed) {
                    QuranMode.HIFZ -> HifzContent(data, plants, viewModel, canLog = tab.canLog, onStartNext = { proposal = it }, onOpenPath = onOpenPath, onOpenGarden = onOpenGarden)
                    QuranMode.QAIDA -> QaidaContent(data, viewModel, canLog = tab.canLog)
                    QuranMode.READING -> ReadingContent(data, viewModel, canLog = tab.canLog)
                }
                if (tab.isCurrentPlan) TeacherNote(data.teacherNote, onSave = viewModel::saveNote)
                data.learning.firstOrNull()?.takeIf { tab.isCurrentPlan && data.mode == QuranMode.HIFZ }?.let { range ->
                    GoldButton(t("Mark {0} memorised", range.label) + points(LocalStarRules.current.hifzMemorised, " · ")) { viewModel.markMemorised(range.id) }
                }
                Spacer(Modifier.navigationBarsPadding().height(24.dp))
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

    confirmMode?.let { mode ->
        AlertDialog(
            onDismissRequest = { confirmMode = null },
            containerColor = IfColors.Cream,
            title = { Text(t("Make {0} {1}'s daily plan?", mode.label, data.child.name), style = MaterialTheme.typography.titleLarge) },
            text = { Text(QuranTabState(viewed = mode, plan = data.mode).confirmText(data.child.name), style = MaterialTheme.typography.bodyMedium) },
            confirmButton = {
                TextButton(onClick = {
                    confirmMode = null
                    pendingMode = mode
                }) { Text(t("Make it the plan"), color = IfColors.Emerald) }
            },
            dismissButton = { TextButton(onClick = { confirmMode = null }) { Text(t("Cancel"), color = IfColors.Muted) } },
        )
    }

    pendingMode?.let { mode ->
        PinDialog(
            action = t("make {0} {1}'s daily Quran plan", mode.label, data.child.name),
            verify = verifyPin,
            onUnlocked = {
                pendingMode = null
                viewed = mode
                viewModel.setMode(mode)
            },
            onDismiss = { pendingMode = null },
        )
    }

    proposal?.let { p ->
        StartRangeDialog(
            proposal = p,
            onStart = {
                proposal = null
                viewModel.startRange(it)
            },
            onDismiss = { proposal = null },
        )
    }
}

@Composable
internal fun TopBar(title: String, subtitle: String, onBack: () -> Unit, action: (@Composable () -> Unit)? = null) {
    Row(
        Modifier.fillMaxWidth().statusBarsPadding().padding(horizontal = 8.dp, vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(
            Modifier.size(44.dp).clip(CircleShape).clickable(onClick = onBack).semantics { contentDescription = t("Back") },
            contentAlignment = Alignment.Center,
        ) { Symbol("‹", style = MaterialTheme.typography.headlineMedium, color = IfColors.Emerald) }
        Column(Modifier.weight(1f)) {
            Text(title, style = MaterialTheme.typography.labelMedium, color = IfColors.Muted)
            Text(subtitle, style = MaterialTheme.typography.headlineSmall, color = IfColors.Ink)
        }
        action?.invoke()
    }
}

/** " · +10" on a button, or nothing when the parent set it to zero. */
private fun points(stars: Int, before: String) = if (stars > 0) before + ltr("+$stars") else ""

/** Tabs only change what is shown. A gold dot marks the daily plan. */
@Composable
private fun ModeTabs(viewed: QuranMode, plan: QuranMode, onView: (QuranMode) -> Unit) {
    Row(
        Modifier.fillMaxWidth().clip(RoundedCornerShape(14.dp)).background(IfColors.Chip).padding(4.dp),
        horizontalArrangement = Arrangement.spacedBy(4.dp),
    ) {
        listOf(QuranMode.QAIDA, QuranMode.READING, QuranMode.HIFZ).forEach { mode ->
            val selected = mode == viewed
            Row(
                Modifier.weight(1f).clip(RoundedCornerShape(11.dp))
                    .background(if (selected) IfColors.Card else Color.Transparent)
                    .clickable { onView(mode) }.padding(vertical = 10.dp)
                    .semantics { contentDescription = if (mode == plan) t("{0}, daily plan", mode.label) else mode.label },
                horizontalArrangement = Arrangement.Center,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                if (mode == plan) {
                    Box(Modifier.size(8.dp).clip(CircleShape).background(IfColors.Gold))
                    Spacer(Modifier.width(6.dp))
                }
                Text(mode.label, style = MaterialTheme.typography.labelLarge, color = if (selected) IfColors.Emerald else IfColors.Muted)
            }
        }
    }
}

/** Says plainly whether this tab is the daily plan, and offers the switch when it isn't. */
@Composable
private fun PlanStatus(tab: QuranTabState, childName: String, onMakePlan: () -> Unit) {
    if (tab.isCurrentPlan) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Pill(t("✓ Current plan: {0}", tab.plan.label), IfColors.Mint, IfColors.Emerald)
            Spacer(Modifier.width(8.dp))
            Text(t("Shown in kid mode and on the dashboard"), style = MaterialTheme.typography.bodySmall, color = IfColors.Muted)
        }
    } else {
        Column(
            Modifier.fillMaxWidth().clip(RoundedCornerShape(16.dp)).background(IfColors.GoldSoft).padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Text(
                t("You're looking at {0}. {1}'s daily plan is {2}. Progress here is kept.", tab.viewed.label, childName, tab.plan.label),
                style = MaterialTheme.typography.bodyMedium,
                color = IfColors.Ink,
            )
            GoldButton(tab.changeLabel(childName).orEmpty(), onClick = onMakePlan)
        }
    }
}

// ---- Hifz ----------------------------------------------------------------------------------------

@Composable
private fun HifzContent(data: QuranJourney, plants: Int, viewModel: QuranViewModel, canLog: Boolean, onStartNext: (RangeProposal) -> Unit, onOpenPath: () -> Unit, onOpenGarden: () -> Unit) {
    ProgressCard(
        value = data.memorisedSurahs,
        total = data.pathSize,
        title = t("{0} of {1} surahs", data.memorisedSurahs, data.pathSize),
        subtitle = if (data.isDefaultPath) t("Juz Amma, from An-Nas upward") else t("Your own path"),
        footer = plural(plants, "🌱 {0} garden plant grown this month ›", "🌱 {0} garden plants grown this month ›"),
        onFooterClick = onOpenGarden,
    )
    Row(verticalAlignment = Alignment.CenterVertically) {
        SectionTitle(t("Due today"), Modifier.weight(1f))
        TextButton(onClick = onOpenPath) { Text(t("Edit path ›"), color = IfColors.Emerald) }
    }
    if (!canLog) return
    val due = data.dueToday
    if (due.isEmpty()) {
        Text(t("Nothing due today. Start the next part of the path below."), style = MaterialTheme.typography.bodySmall, color = IfColors.Muted)
    }
    due.forEach { item ->
        DueRow(item, onCheck = { if (item.revise) viewModel.markRevised(item.range.id) else viewModel.practiseHifz() })
    }
    data.nextProposal?.let { next ->
        NextRangeCard(next, onStart = { onStartNext(next) })
    } ?: Text(t("The whole path is started, MashaAllah. Add surahs in Edit path."), style = MaterialTheme.typography.bodySmall, color = IfColors.Muted)
}

@Composable
private fun DueRow(item: DueItem, onCheck: () -> Unit) {
    IfCard {
        Row(verticalAlignment = Alignment.CenterVertically) {
            if (item.revise) Pill(t("Revise"), IfColors.Mint, IfColors.Emerald) else Pill(t("Learning"), IfColors.GoldSoft, IfColors.Emerald)
            Spacer(Modifier.width(12.dp))
            Column(Modifier.weight(1f)) {
                Text(item.range.label, style = MaterialTheme.typography.titleSmall)
                Text(item.detail, style = MaterialTheme.typography.bodySmall, color = IfColors.Muted)
            }
            CheckButton(
                done = item.doneToday,
                label = if (item.revise) t("Mark {0} revised", item.range.label) else t("Log practice of {0}", item.range.label),
                onClick = onCheck,
            )
        }
    }
}

@Composable
internal fun CheckButton(done: Boolean, label: String, onClick: () -> Unit) {
    Box(
        Modifier.size(40.dp).clip(CircleShape)
            .background(if (done) IfColors.Emerald else IfColors.Card)
            .border(1.5.dp, IfColors.Emerald, CircleShape)
            .clickable(enabled = !done, onClick = onClick)
            .semantics { contentDescription = if (done) t("{0}: done", label) else label },
        contentAlignment = Alignment.Center,
    ) { Symbol("✓", color = if (done) IfColors.Card else IfColors.Emerald, style = MaterialTheme.typography.titleMedium) }
}

@Composable
internal fun NextRangeCard(next: RangeProposal, onStart: () -> Unit) {
    Row(
        Modifier.fillMaxWidth().clip(RoundedCornerShape(18.dp)).border(1.5.dp, IfColors.Line, RoundedCornerShape(18.dp))
            .clickable(onClick = onStart).padding(14.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(Modifier.weight(1f)) {
            Text(t("Next on the path"), style = MaterialTheme.typography.labelMedium, color = IfColors.Muted)
            Text(QuranRules.label(next.surah, next.ayahFrom, next.ayahTo), style = MaterialTheme.typography.titleSmall)
        }
        Text(t("Start ›"), style = MaterialTheme.typography.labelLarge, color = IfColors.Emerald)
    }
}

/** The parent can narrow or widen the proposed ayahs before starting. */
@Composable
internal fun StartRangeDialog(proposal: RangeProposal, onStart: (RangeProposal) -> Unit, onDismiss: () -> Unit) {
    val surah = Surahs.get(proposal.surah)
    var from by remember(proposal) { mutableIntStateOf(proposal.ayahFrom) }
    var to by remember(proposal) { mutableIntStateOf(proposal.ayahTo) }
    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = IfColors.Cream,
        title = { Text(t("Start {0}", surah.name), style = MaterialTheme.typography.titleLarge) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Text(t("{0} ayahs in all", surah.ayahCount), style = MaterialTheme.typography.bodySmall, color = IfColors.Muted)
                Stepper(t("From ayah"), from, onChange = { from = it.coerceIn(1, to) })
                Stepper(t("To ayah"), to, onChange = { to = it.coerceIn(from, surah.ayahCount) })
            }
        },
        confirmButton = {
            TextButton(onClick = { onStart(proposal.copy(ayahFrom = from, ayahTo = to)) }) {
                Text(t("Start learning"), color = IfColors.Emerald)
            }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text(t("Cancel"), color = IfColors.Muted) } },
    )
}

// ---- Qaida ---------------------------------------------------------------------------------------

@Composable
private fun QaidaContent(data: QuranJourney, viewModel: QuranViewModel, canLog: Boolean) {
    val lesson = data.plan.qaidaLesson
    ProgressCard(
        value = lesson - 1,
        total = QuranRules.QAIDA_LESSONS,
        title = t("Lesson {0} of {1}", lesson, QuranRules.QAIDA_LESSONS),
        subtitle = t("Noorani Qaida"),
        footer = if (lesson == QuranRules.QAIDA_LESSONS) t("Last lesson! Reading mode comes next.") else t("{0} lessons after this one", QuranRules.QAIDA_LESSONS - lesson),
    )
    if (!canLog) return
    val practised = data.practisedToday(QuranSessionType.QAIDA)
    GoldButton(if (practised) t("Practised today ✓") else t("Practised today") + points(LocalStarRules.current.quranSession, " "), enabled = !practised, onClick = viewModel::practiseQaida)
    if (lesson < QuranRules.QAIDA_LESSONS) {
        OutlineButton(t("Lesson complete, move to lesson {0}", lesson + 1), onClick = viewModel::completeLesson)
    }
}

// ---- Reading -------------------------------------------------------------------------------------

@Composable
private fun ReadingContent(data: QuranJourney, viewModel: QuranViewModel, canLog: Boolean) {
    var pages by remember(data.readingPagesToday) { mutableIntStateOf(data.readingPagesToday) }
    val goal = data.plan.dailyGoal
    ProgressCard(
        value = minOf(pages, goal),
        total = goal,
        title = plural(goal, "{1} of {0} page today", "{1} of {0} pages today", pages),
        subtitle = t("Daily reading"),
        footer = if (data.readingPagesToday >= goal) t("Today's goal is met, MashaAllah") else t("A little every day"),
    )
    if (!canLog) return
    IfCard {
        Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
            Stepper(t("Pages read today"), pages, onChange = { pages = it.coerceIn(0, 604) })
            Stepper(t("Daily goal"), goal, onChange = { viewModel.setGoal(it.coerceIn(1, 604)) })
        }
    }
    GoldButton(
        if (pages == data.readingPagesToday && pages > 0) t("Saved ✓") else t("Save pages") + points(LocalStarRules.current.quranSession, " · "),
        enabled = pages != data.readingPagesToday,
        onClick = { viewModel.savePages(pages) },
    )
}

// ---- Shared pieces -------------------------------------------------------------------------------

/** Emerald card with a gold progress ring, as in the key screen. */
@Composable
private fun ProgressCard(value: Int, total: Int, title: String, subtitle: String, footer: String, onFooterClick: (() -> Unit)? = null) {
    Row(
        Modifier.fillMaxWidth().clip(RoundedCornerShape(22.dp)).background(IfColors.Emerald).padding(18.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        ProgressRing(fraction = if (total == 0) 0f else value.toFloat() / total, label = "$value", size = 72.dp)
        Spacer(Modifier.width(16.dp))
        Column(Modifier.weight(1f)) {
            Text(title, style = MaterialTheme.typography.titleLarge, color = IfColors.Card)
            Text(subtitle, style = MaterialTheme.typography.bodySmall, color = IfColors.Card.copy(alpha = 0.75f))
            Spacer(Modifier.height(6.dp))
            Text(
                footer,
                if (onFooterClick != null) Modifier.clip(RoundedCornerShape(50)).clickable(onClick = onFooterClick).padding(vertical = 6.dp) else Modifier,
                style = MaterialTheme.typography.labelMedium,
                color = IfColors.Gold,
            )
        }
    }
}

@Composable
private fun ProgressRing(fraction: Float, label: String, size: Dp) {
    Box(Modifier.size(size), contentAlignment = Alignment.Center) {
        Canvas(Modifier.size(size)) {
            val stroke = this.size.width * 0.11f
            val inset = stroke / 2
            val arcSize = Size(this.size.width - stroke, this.size.height - stroke)
            drawArc(IfColors.EmeraldSoft, 0f, 360f, false, Offset(inset, inset), arcSize, style = Stroke(stroke))
            drawArc(
                IfColors.Gold, -90f, 360f * fraction.coerceIn(0f, 1f), false, Offset(inset, inset), arcSize,
                style = Stroke(stroke, cap = StrokeCap.Round),
            )
        }
        Text(label, style = MaterialTheme.typography.titleLarge, color = IfColors.Card)
    }
}

@Composable
private fun TeacherNote(saved: String, onSave: (String) -> Unit) {
    var text by remember(saved) { mutableStateOf(saved) }
    Column {
        SectionTitle(t("Teacher's note"))
        OutlinedTextField(
            value = text,
            onValueChange = { text = it.take(500) },
            modifier = Modifier.fillMaxWidth(),
            placeholder = { Text(t("What the teacher said today"), color = IfColors.Muted) },
            minLines = 2,
            colors = OutlinedTextFieldDefaults.colors(
                focusedBorderColor = IfColors.Emerald,
                unfocusedBorderColor = IfColors.Line,
                focusedContainerColor = IfColors.Card,
                unfocusedContainerColor = IfColors.Card,
            ),
        )
        if (text.trim() != saved) {
            TextButton(onClick = { onSave(text) }, modifier = Modifier.align(Alignment.End)) {
                Text(t("Save note"), color = IfColors.Emerald)
            }
        }
    }
}

@Composable
internal fun Stepper(label: String, value: Int, onChange: (Int) -> Unit) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        Text(label, Modifier.weight(1f), style = MaterialTheme.typography.bodyMedium)
        StepButton("−", t("Fewer: {0}", label)) { onChange(value - 1) }
        Text("$value", Modifier.width(44.dp), style = MaterialTheme.typography.titleMedium, textAlign = TextAlign.Center)
        StepButton("+", t("More: {0}", label)) { onChange(value + 1) }
    }
}

@Composable
private fun StepButton(symbol: String, description: String, onClick: () -> Unit) {
    Box(
        Modifier.size(36.dp).clip(CircleShape).background(IfColors.Chip).clickable(onClick = onClick)
            .semantics { contentDescription = description },
        contentAlignment = Alignment.Center,
    ) { Symbol(symbol, style = MaterialTheme.typography.titleMedium, color = IfColors.Emerald) }
}

@Composable
internal fun GoldButton(text: String, enabled: Boolean = true, onClick: () -> Unit) {
    Box(
        Modifier.fillMaxWidth().clip(RoundedCornerShape(16.dp))
            .background(if (enabled) IfColors.Gold else IfColors.GoldSoft)
            .clickable(enabled = enabled, onClick = onClick).padding(vertical = 16.dp),
        contentAlignment = Alignment.Center,
    ) { Text(text, style = MaterialTheme.typography.titleSmall, color = IfColors.Emerald) }
}

@Composable
private fun OutlineButton(text: String, onClick: () -> Unit) {
    Box(
        Modifier.fillMaxWidth().clip(RoundedCornerShape(16.dp)).border(1.5.dp, IfColors.Emerald, RoundedCornerShape(16.dp))
            .clickable(onClick = onClick).padding(vertical = 14.dp),
        contentAlignment = Alignment.Center,
    ) { Text(text, style = MaterialTheme.typography.titleSmall, color = IfColors.Emerald) }
}

@Composable
internal fun Toast(text: String, modifier: Modifier = Modifier) {
    Box(
        modifier.navigationBarsPadding().padding(20.dp).clip(RoundedCornerShape(50)).background(IfColors.Ink)
            .padding(horizontal = 18.dp, vertical = 12.dp),
    ) { Text(text, color = IfColors.Card, style = MaterialTheme.typography.bodyMedium) }
}
