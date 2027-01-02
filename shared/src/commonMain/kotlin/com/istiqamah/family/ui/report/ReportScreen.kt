package com.istiqamah.family.ui.report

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
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.istiqamah.family.data.ChildWeek
import com.istiqamah.family.domain.Prayer
import com.istiqamah.family.domain.PrayerDot
import com.istiqamah.family.domain.Track
import com.istiqamah.family.i18n.ltr
import com.istiqamah.family.i18n.plural
import com.istiqamah.family.i18n.t
import com.istiqamah.family.ui.components.ChildAvatar
import com.istiqamah.family.ui.components.IfCard
import com.istiqamah.family.ui.components.Lantern
import com.istiqamah.family.ui.components.Pill
import com.istiqamah.family.ui.components.Symbol
import com.istiqamah.family.ui.pin.LocalParentUnlock
import com.istiqamah.family.ui.pin.PinDialog
import com.istiqamah.family.ui.quran.TopBar
import com.istiqamah.family.ui.theme.IfColors
import kotlinx.coroutines.flow.MutableStateFlow
import org.koin.compose.viewmodel.koinViewModel
import org.koin.core.parameter.parametersOf

private val MissedColour = Color(0xFFC98B7B)

/** The parent's weekly report. Opening it needs no PIN; showing missed prayers does. */
@Composable
fun ReportScreen(
    weeksBack: Int,
    verifyPin: suspend (String) -> Boolean,
    onBack: () -> Unit,
    viewModel: ReportViewModel = koinViewModel { parametersOf(weeksBack) },
) {
    val ui by viewModel.state.collectAsStateWithLifecycle()
    var showMissed by remember { mutableStateOf(false) }
    var askPin by remember { mutableStateOf(false) }
    // Missed prayers hide again as soon as the parent unlock ends (timeout, Lock now, background).
    val unlock = LocalParentUnlock.current
    val unlockedUntil by (unlock?.until ?: MutableStateFlow(null)).collectAsStateWithLifecycle()
    LaunchedEffect(unlockedUntil) { if (unlockedUntil == null) showMissed = false }

    LazyColumn(
        Modifier.fillMaxSize().background(IfColors.Cream),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        item { TopBar(title = t("Weekly report"), subtitle = ui.week.title, onBack = onBack) }
        item {
            WeekSwitcher(
                label = when {
                    ui.isThisWeek -> t("This week · {0} of 7 days so far", ui.week.daysSoFar(ui.today))
                    ui.week.next().contains(ui.today) -> t("Last week")
                    else -> t("Earlier week")
                },
                canGoLater = ui.canGoLater,
                onEarlier = viewModel::earlier,
                onLater = viewModel::later,
            )
        }
        val report = ui.report
        if (report == null) {
            item {
                Box(Modifier.fillMaxWidth().padding(32.dp), contentAlignment = Alignment.Center) {
                    CircularProgressIndicator(color = IfColors.Emerald)
                }
            }
        } else {
            item {
                Text(
                    report.familyLine,
                    Modifier.padding(horizontal = 20.dp),
                    style = MaterialTheme.typography.titleMedium,
                    color = IfColors.Emerald,
                )
            }
            if (report.children.any { Track.SALAH in it.child.tracks }) {
                item {
                    MissedToggle(showMissed) { wanted -> if (wanted) askPin = true else showMissed = false }
                }
            }
            items(report.children, key = { it.child.id }) { child ->
                ChildWeekCard(child, daysSoFar = report.daysSoFar, showMissed = showMissed)
            }
        }
        item { Spacer(Modifier.navigationBarsPadding().height(16.dp)) }
    }

    if (askPin) {
        PinDialog(
            action = t("show missed prayers"),
            verify = verifyPin,
            onUnlocked = {
                askPin = false
                showMissed = true
            },
            onDismiss = { askPin = false },
        )
    }
}

@Composable
private fun WeekSwitcher(label: String, canGoLater: Boolean, onEarlier: () -> Unit, onLater: () -> Unit) {
    Row(
        Modifier.padding(horizontal = 16.dp).fillMaxWidth().clip(RoundedCornerShape(14.dp)).background(IfColors.Chip).padding(4.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        WeekArrow("‹", t("Earlier week"), enabled = true, onClick = onEarlier)
        Text(label, Modifier.weight(1f), textAlign = TextAlign.Center, style = MaterialTheme.typography.labelLarge, color = IfColors.Ink)
        WeekArrow("›", t("Later week"), enabled = canGoLater, onClick = onLater)
    }
}

@Composable
private fun WeekArrow(symbol: String, description: String, enabled: Boolean, onClick: () -> Unit) {
    Box(
        Modifier.size(44.dp).clip(RoundedCornerShape(11.dp))
            .background(if (enabled) IfColors.Card else Color.Transparent)
            .clickable(enabled = enabled, onClick = onClick)
            .semantics { contentDescription = description },
        contentAlignment = Alignment.Center,
    ) {
        Symbol(symbol, style = MaterialTheme.typography.headlineSmall, color = if (enabled) IfColors.Emerald else IfColors.Line)
    }
}

@Composable
private fun MissedToggle(showMissed: Boolean, onChange: (Boolean) -> Unit) {
    Row(Modifier.padding(horizontal = 20.dp).fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
        Column(Modifier.weight(1f)) {
            Text(t("Show missed prayers"), style = MaterialTheme.typography.bodyMedium, color = IfColors.Ink)
            Text(t("Only you see these. Children never do."), style = MaterialTheme.typography.bodySmall, color = IfColors.Muted)
        }
        Switch(
            checked = showMissed,
            onCheckedChange = onChange,
            colors = SwitchDefaults.colors(checkedTrackColor = IfColors.Emerald, checkedThumbColor = IfColors.Card),
        )
    }
}

@Composable
private fun ChildWeekCard(week: ChildWeek, daysSoFar: Int, showMissed: Boolean) {
    val child = week.child
    IfCard(Modifier.padding(horizontal = 16.dp)) {
        Column(verticalArrangement = Arrangement.spacedBy(14.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                ChildAvatar(child)
                Spacer(Modifier.width(12.dp))
                Text(child.name, Modifier.weight(1f), style = MaterialTheme.typography.titleMedium)
                if (week.fullLanternWeek) Pill(t("Full Lantern Week 🏅"), IfColors.GoldSoft, IfColors.Emerald)
            }
            if (Track.SALAH in child.tracks) {
                Section(t("Lanterns · {0} lit", week.litDays)) { LanternRow(week, daysSoFar) }
                Section(t("Salah")) { SalahGrid(week, daysSoFar, showMissed) }
                Text(salahLine(week, daysSoFar, showMissed), style = MaterialTheme.typography.bodySmall, color = IfColors.Muted)
                if (week.salahStepsLearnt > 0) {
                    Text(
                        plural(week.salahStepsLearnt, "Learning to pray: {0} step learnt", "Learning to pray: {0} steps learnt"),
                        style = MaterialTheme.typography.bodySmall,
                        color = IfColors.Muted,
                    )
                }
            }
            if (Track.QURAN in child.tracks) Section(t("Quran")) { Lines(quranLines(week)) }
            if (Track.SEERAH in child.tracks) Section(t("Seerah")) { Lines(listOf(seerahLine(week))) }
            if (Track.GOOD_DEEDS in child.tracks) Section(t("Good deeds")) { Lines(listOf(goodDeedsLine(week))) }
            Section(t("Stars")) {
                Lines(listOf(t("{0} earned · {1} spent · balance ★ {2}", ltr("+${week.stars.earned}"), week.stars.spent, week.stars.balance)))
            }
            FocusBox(week.focus.text)
        }
    }
}

@Composable
private fun Section(title: String, content: @Composable () -> Unit) {
    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
        Text(title, style = MaterialTheme.typography.labelLarge, color = IfColors.Emerald)
        content()
    }
}

@Composable
private fun Lines(lines: List<String>) {
    lines.forEach { Text(it, style = MaterialTheme.typography.bodyMedium, color = IfColors.Ink) }
}

/** One letter per day, Monday first. */
private val DayLetters: List<String> get() = t("M T W T F S S").split(' ')

@Composable
private fun LanternRow(week: ChildWeek, daysSoFar: Int) {
    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
        week.lanterns.forEachIndexed { i, lit ->
            Column(Modifier.alpha(if (i < daysSoFar) 1f else 0.35f), horizontalAlignment = Alignment.CenterHorizontally) {
                Lantern(lit)
                Text(DayLetters[i], style = MaterialTheme.typography.labelSmall, color = IfColors.Muted)
            }
        }
    }
}

/** Rows are prayers, columns the days Monday to Sunday. Prayers that aren't targets, and days to come, are dimmed. */
@Composable
private fun SalahGrid(week: ChildWeek, daysSoFar: Int, showMissed: Boolean) {
    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
        Prayer.entries.forEach { prayer ->
            val target = prayer in week.child.targetPrayers
            Row(
                Modifier.fillMaxWidth().alpha(if (target) 1f else 0.35f),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(prayer.displayName, Modifier.width(64.dp), style = MaterialTheme.typography.labelMedium, color = IfColors.Ink)
                Row(Modifier.weight(1f), horizontalArrangement = Arrangement.SpaceBetween) {
                    week.days.forEachIndexed { i, day ->
                        // Days still to come are faded, so they don't read as "not logged".
                        Box(Modifier.alpha(if (i < daysSoFar) 1f else 0.3f)) { Dot(week.grid.dot(day, prayer, showMissed)) }
                    }
                }
            }
        }
        Row(horizontalArrangement = Arrangement.spacedBy(12.dp), verticalAlignment = Alignment.CenterVertically) {
            Legend(PrayerDot.PRAYED, t("Prayed"))
            Legend(PrayerDot.WITH_FAMILY, t("Together"))
            Legend(PrayerDot.LATE, t("Late"))
            if (showMissed) Legend(PrayerDot.MISSED, t("Missed")) else Legend(PrayerDot.NOT_LOGGED, t("Not logged"))
        }
    }
}

@Composable
private fun Dot(dot: PrayerDot, size: Int = 18) {
    val shape = CircleShape
    val base = Modifier.size(size.dp).clip(shape)
    val description = when (dot) {
        PrayerDot.PRAYED -> t("prayed")
        PrayerDot.WITH_FAMILY -> t("prayed together")
        PrayerDot.LATE -> t("prayed late")
        PrayerDot.NOT_LOGGED -> t("not logged")
        PrayerDot.MISSED -> t("missed")
    }
    val modifier = when (dot) {
        PrayerDot.PRAYED -> base.background(IfColors.Emerald)
        PrayerDot.WITH_FAMILY -> base.background(IfColors.Gold)
        PrayerDot.LATE -> base.background(IfColors.Mint).border(2.dp, IfColors.Emerald, shape)
        PrayerDot.NOT_LOGGED -> base.background(IfColors.Chip)
        PrayerDot.MISSED -> base.background(MissedColour)
    }
    Box(modifier.semantics { contentDescription = description })
}

@Composable
private fun Legend(dot: PrayerDot, label: String) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        Dot(dot, size = 10)
        Spacer(Modifier.width(4.dp))
        Text(label, style = MaterialTheme.typography.labelSmall, color = IfColors.Muted)
    }
}

@Composable
private fun FocusBox(text: String) {
    Column(
        Modifier.fillMaxWidth().clip(RoundedCornerShape(14.dp)).background(IfColors.GoldSoft).padding(12.dp),
        verticalArrangement = Arrangement.spacedBy(4.dp),
    ) {
        Text(t("This week's focus"), style = MaterialTheme.typography.labelMedium, color = IfColors.Emerald)
        Text(text, style = MaterialTheme.typography.bodyMedium, color = IfColors.Ink)
    }
}

private fun salahLine(week: ChildWeek, daysSoFar: Int, showMissed: Boolean): String {
    val (counted, possible) = week.targetPrayersCounted(daysSoFar)
    val parts = mutableListOf(t("{0} of {1} target prayers", counted, possible))
    if (Prayer.FAJR in week.child.targetPrayers) parts += t("Fajr {0} of {1} days", week.prayerDays[Prayer.FAJR] ?: 0, daysSoFar)
    if (showMissed) parts += t("{0} missed", week.grid.missedCount())
    return parts.joinToString(" · ")
}

private fun quranLines(week: ChildWeek): List<String> {
    val q = week.quran
    val lines = mutableListOf<String>()
    lines += if (q.sessions == 0) t("No sessions logged") else plural(q.sessions, "{0} session", "{0} sessions")
    if (q.qaidaDays > 0) lines += plural(q.qaidaDays, "Qaida practised on {0} day", "Qaida practised on {0} days")
    if (q.readingPages > 0) lines += plural(q.readingPages, "{0} page read", "{0} pages read")
    if (q.hifzDays > 0) lines += plural(q.hifzDays, "Hifz practice on {0} day", "Hifz practice on {0} days")
    if (q.memorisedThisWeek.isNotEmpty()) lines += t("Memorised: {0}", q.memorisedThisWeek.joinToString(t(", ")))
    if (q.revisionsDone > 0) lines += plural(q.revisionsDone, "{0} revision done", "{0} revisions done")
    if (q.dueNow > 0 || q.overdueNow > 0) lines += t("Now: {0} due today · {1} overdue", q.dueNow, q.overdueNow)
    return lines
}

private fun seerahLine(week: ChildWeek): String {
    val s = week.seerah
    val quizzes = if (s.quizzes == 0) "" else " · " + plural(s.quizzes, "{0} prophet quiz", "{0} prophet quizzes")
    return plural(s.activities, "{1} heard · {2} answered · {0} activity", "{1} heard · {2} answered · {0} activities", s.heard, s.answered) + quizzes
}

private fun goodDeedsLine(week: ChildWeek): String {
    val g = week.goodDeeds
    val duas = if (g.duasMemorised == 0) "" else " · " + plural(g.duasMemorised, "{0} dua memorised", "{0} duas memorised")
    return t("{0} this week{1}", g.done, duas)
}
