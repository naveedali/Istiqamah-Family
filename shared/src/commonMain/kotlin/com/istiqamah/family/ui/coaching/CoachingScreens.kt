package com.istiqamah.family.ui.coaching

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
import androidx.compose.foundation.layout.offset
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
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.istiqamah.family.data.CoachingRepository
import com.istiqamah.family.domain.CoachingLesson
import com.istiqamah.family.i18n.t
import com.istiqamah.family.ui.components.Pill
import com.istiqamah.family.ui.components.Symbol
import com.istiqamah.family.ui.setup.PrimaryButton
import com.istiqamah.family.ui.theme.IfColors
import org.koin.compose.koinInject

private val CoralPaper = Color(0xFFFDE6DF)
private val CoralInk = Color(0xFFA8452F)
private val TealPaper = Color(0xFFCDEBE3)
private val TealInk = Color(0xFF12685C)

/** Each stop on the lesson path has its own colour. */
private val StopColours = listOf(
    Color(0xFFBFE3F2), Color(0xFFFBCBB4), Color(0xFFD9CCF3), Color(0xFFF8C9D4), Color(0xFFC9E6B6), Color(0xFFBDC6F0),
)

/** How far in each stop sits, so that the path winds. */
private val Bends = listOf(0.dp, 34.dp, 56.dp, 34.dp)
/** How far a page sits over the foot of its scene. */
internal val SheetOverlap = 24.dp

private val StopSize = 68.dp

/** The parent lessons as stops on a winding path. Nothing here is private, so it needs no PIN. */
@Composable
fun CoachingScreen(onOpenLesson: (Int) -> Unit, onBack: () -> Unit, repository: CoachingRepository = koinInject()) {
    val lessons by repository.lessons.collectAsStateWithLifecycle(emptyList())
    val progress by repository.progress.collectAsStateWithLifecycle()
    val next = lessons.firstOrNull { it.id !in progress.read }
    Column(Modifier.fillMaxSize().background(IfColors.Cream).verticalScroll(rememberScrollState())) {
        SceneHeader(FriendMoment.WALK, FriendSky.SUNSET, 250.dp, onBack)
        Sheet {
            Text(t("Be their friend"), style = MaterialTheme.typography.headlineMedium, color = IfColors.Emerald)
            Text(
                t("Children keep going when it feels warm. Each lesson takes about a minute and gives you words to try today."),
                style = MaterialTheme.typography.bodyMedium,
                color = IfColors.Muted,
            )
            if (lessons.isNotEmpty()) {
                val read = lessons.count { it.id in progress.read }
                Box(Modifier.fillMaxWidth().height(10.dp).clip(CircleShape).background(IfColors.Chip)) {
                    Box(Modifier.fillMaxWidth(read / lessons.size.toFloat()).height(10.dp).clip(CircleShape).background(IfColors.Gold))
                }
                Text(t("{0} of {1} lessons read", read, lessons.size), style = MaterialTheme.typography.titleSmall, color = IfColors.Emerald)
            }
            Column {
                lessons.forEachIndexed { i, lesson ->
                    Stop(
                        lesson = lesson,
                        colour = StopColours[i % StopColours.size],
                        read = lesson.id in progress.read,
                        isNext = lesson == next,
                        bend = Bends[i % Bends.size],
                        before = if (i > 0) Bends[(i - 1) % Bends.size] else null,
                        after = if (i < lessons.lastIndex) Bends[(i + 1) % Bends.size] else null,
                    ) { onOpenLesson(lesson.id) }
                }
            }
            Spacer(Modifier.navigationBarsPadding())
        }
    }
}

@Composable
private fun Stop(
    lesson: CoachingLesson,
    colour: Color,
    read: Boolean,
    isNext: Boolean,
    bend: Dp,
    before: Dp?,
    after: Dp?,
    onClick: () -> Unit,
) {
    Row(
        Modifier.fillMaxWidth()
            .drawBehind {
                // The path from the stop above to the one below; each row draws its own half.
                fun x(at: Dp) = (at + StopSize / 2).toPx().let { if (layoutDirection == LayoutDirection.Rtl) size.width - it else it }
                val dashes = PathEffect.dashPathEffect(floatArrayOf(1f, 12.dp.toPx()))
                val middle = Offset(x(bend), size.height / 2)
                listOfNotNull(before?.let { Offset(x((bend + it) / 2), 0f) }, after?.let { Offset(x((bend + it) / 2), size.height) }).forEach {
                    drawLine(IfColors.Gold, middle, it, strokeWidth = 5.dp.toPx(), cap = StrokeCap.Round, pathEffect = dashes)
                }
            }
            .clip(RoundedCornerShape(24.dp)).clickable(onClick = onClick).padding(vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Spacer(Modifier.width(bend))
        Box {
            Box(
                Modifier.size(StopSize).clip(CircleShape).background(colour)
                    .border(4.dp, if (read || isNext) IfColors.Gold else IfColors.Card, CircleShape),
                contentAlignment = Alignment.Center,
            ) { Symbol(lesson.emoji, fontSize = 30.sp) }
            if (read) {
                Box(
                    Modifier.align(Alignment.BottomEnd).size(24.dp).clip(CircleShape).background(IfColors.Emerald)
                        .semantics { contentDescription = t("Read") },
                    contentAlignment = Alignment.Center,
                ) { Symbol("✓", color = IfColors.Gold, fontSize = 13.sp) }
            }
        }
        Spacer(Modifier.width(14.dp))
        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Text(lesson.title, style = MaterialTheme.typography.titleMedium, color = if (read) IfColors.Muted else IfColors.Ink)
            if (isNext) Pill(t("Up next"), IfColors.Emerald, IfColors.Gold)
        }
    }
}

@Composable
fun CoachingLessonScreen(lessonId: Int, onBack: () -> Unit, repository: CoachingRepository = koinInject()) {
    val lessons by repository.lessons.collectAsStateWithLifecycle(emptyList())
    val (moment, sky) = sceneFor(lessonId)
    Column(Modifier.fillMaxSize().background(IfColors.Cream).verticalScroll(rememberScrollState())) {
        SceneHeader(moment, sky, 290.dp, onBack)
        lessons.firstOrNull { it.id == lessonId }?.let { lesson ->
            Sheet {
                Text(lesson.title, style = MaterialTheme.typography.headlineMedium, color = IfColors.Emerald)
                Text(lesson.idea, style = MaterialTheme.typography.bodyLarge, color = IfColors.Ink)
                WordSwap(lesson.insteadOf, lesson.trySaying)
                Row(
                    Modifier.fillMaxWidth().clip(RoundedCornerShape(22.dp))
                        .background(Brush.horizontalGradient(listOf(Color(0xFFFFE9A8), Color(0xFFFBD0A0)))).padding(16.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Symbol(lesson.emoji, fontSize = 34.sp)
                    Spacer(Modifier.width(14.dp))
                    Column(Modifier.weight(1f)) {
                        Text(t("Try this today"), style = MaterialTheme.typography.labelLarge, color = CoralInk)
                        Text(lesson.today, style = MaterialTheme.typography.titleSmall, color = IfColors.Ink)
                    }
                }
                lesson.teaching?.let { Teaching(it, lesson.note, lesson.source) }
                PrimaryButton(t("I'll try this")) {
                    repository.markRead(lesson.id)
                    onBack()
                }
                Spacer(Modifier.navigationBarsPadding())
            }
        }
    }
}

@Composable
private fun Teaching(text: String, note: String?, source: String?) {
    Column(
        Modifier.fillMaxWidth().clip(RoundedCornerShape(22.dp)).background(IfColors.Emerald)
            .border(1.5.dp, IfColors.Gold, RoundedCornerShape(22.dp)).padding(18.dp),
        verticalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        Text(t("From our deen"), style = MaterialTheme.typography.labelLarge, color = IfColors.Gold)
        Text(text, style = MaterialTheme.typography.bodyLarge, color = IfColors.Card)
        note?.let { Text(it, style = MaterialTheme.typography.bodySmall, color = IfColors.Card.copy(alpha = 0.8f)) }
        source?.let { Text(it, style = MaterialTheme.typography.labelMedium, color = IfColors.Gold) }
    }
}

/** What to say, under what it replaces, as two speech bubbles. Also used on the first-run pages. */
@Composable
internal fun WordSwap(insteadOf: String, trySaying: String) {
    Column(Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(10.dp)) {
        Bubble("🌧️", t("Instead of"), insteadOf, CoralPaper, CoralInk, Modifier.padding(end = 28.dp))
        TrySaying(trySaying, Modifier.padding(start = 28.dp))
    }
}

@Composable
private fun TrySaying(words: String, modifier: Modifier = Modifier) = Bubble("🌈", t("Try saying"), words, TealPaper, TealInk, modifier, fromEnd = true)

/** A speech bubble whose tight corner points at whoever is speaking. */
@Composable
private fun Bubble(emoji: String, label: String, words: String, paper: Color, ink: Color, modifier: Modifier, fromEnd: Boolean = false) {
    val round = 22.dp
    val shape = RoundedCornerShape(topStart = round, topEnd = round, bottomStart = if (fromEnd) round else 4.dp, bottomEnd = if (fromEnd) 4.dp else round)
    Row(modifier.fillMaxWidth().clip(shape).background(paper).padding(16.dp), verticalAlignment = Alignment.CenterVertically) {
        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
            Text(label, style = MaterialTheme.typography.labelLarge, color = ink)
            Text(t("“{0}”", words), style = MaterialTheme.typography.titleMedium, color = IfColors.Ink)
        }
        Spacer(Modifier.width(10.dp))
        Symbol(emoji, fontSize = 26.sp)
    }
}

@Composable
private fun SceneHeader(moment: FriendMoment, sky: FriendSky, height: Dp, onBack: () -> Unit) {
    Box(Modifier.fillMaxWidth().height(height)) {
        FriendScene(moment, sky, Modifier.fillMaxSize(), covered = SheetOverlap)
        RoundBack(onBack, Modifier.statusBarsPadding().padding(12.dp))
    }
}

@Composable
internal fun RoundBack(onBack: () -> Unit, modifier: Modifier = Modifier) {
    Box(
        modifier.size(44.dp).clip(CircleShape).background(IfColors.Card.copy(alpha = 0.9f)).clickable(onClick = onBack)
            .semantics { contentDescription = t("Back") },
        contentAlignment = Alignment.Center,
    ) { Symbol("‹", style = MaterialTheme.typography.headlineMedium, color = IfColors.Emerald) }
}

/** The page under a scene, drawn a little over its foot. */
@Composable
private fun Sheet(content: @Composable () -> Unit) {
    Column(
        Modifier.offset(y = -SheetOverlap).fillMaxWidth().clip(RoundedCornerShape(topStart = 28.dp, topEnd = 28.dp))
            .background(IfColors.Cream).padding(20.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp),
    ) { content() }
}

/** Today's lesson on the dashboard. */
@Composable
fun CoachingCard(lesson: CoachingLesson, onOpen: () -> Unit, onLater: () -> Unit) {
    val (moment, sky) = sceneFor(lesson.id)
    Column(Modifier.padding(horizontal = 16.dp).fillMaxWidth().clip(RoundedCornerShape(20.dp)).background(IfColors.Card).clickable(onClick = onOpen)) {
        FriendScene(moment, sky, Modifier.fillMaxWidth().height(150.dp))
        Column(Modifier.padding(start = 16.dp, end = 8.dp, top = 12.dp, bottom = 8.dp)) {
            Text(t("For you · one minute"), style = MaterialTheme.typography.labelMedium, color = IfColors.Muted)
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(lesson.title, Modifier.weight(1f), style = MaterialTheme.typography.titleMedium, color = IfColors.Ink)
                TextButton(onClick = onLater) { Text(t("Not now"), color = IfColors.Muted) }
                Pill(t("Read"), IfColors.Gold, IfColors.Emerald, Modifier.padding(end = 8.dp))
            }
        }
    }
}

/** After a parent marks a prayer missed: kind words for the conversation that comes next. */
@Composable
fun MissedPrayerDialog(words: String, onRead: () -> Unit, onClose: () -> Unit) {
    Dialog(onDismissRequest = onClose) {
        Column(Modifier.fillMaxWidth().clip(RoundedCornerShape(28.dp)).background(IfColors.Cream).verticalScroll(rememberScrollState())) {
            FriendScene(FriendMoment.TALK, FriendSky.SUNSET, Modifier.fillMaxWidth().height(190.dp))
            Column(Modifier.padding(20.dp), verticalArrangement = Arrangement.spacedBy(14.dp)) {
                Text(t("One missed prayer isn't a failure"), style = MaterialTheme.typography.titleLarge, color = IfColors.Emerald)
                TrySaying(words)
                PrimaryButton(t("I'll try this"), onClick = onClose)
                TextButton(onClick = onRead, modifier = Modifier.fillMaxWidth()) { Text(t("Read more"), color = IfColors.Muted) }
            }
        }
    }
}
