package com.istiqamah.family.ui.seerah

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
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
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
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.istiqamah.family.data.LogResult
import com.istiqamah.family.data.SeerahJourney
import com.istiqamah.family.domain.LessonProgress
import com.istiqamah.family.domain.SeerahLesson
import com.istiqamah.family.domain.SeerahRules
import com.istiqamah.family.domain.SeerahStep
import com.istiqamah.family.i18n.ltr
import com.istiqamah.family.i18n.plural
import com.istiqamah.family.i18n.t
import com.istiqamah.family.ui.components.EqualGrid
import com.istiqamah.family.ui.components.IfCard
import com.istiqamah.family.ui.components.LocalStarRules
import com.istiqamah.family.ui.components.SectionTitle
import com.istiqamah.family.ui.components.Symbol
import com.istiqamah.family.ui.components.starsLabel
import com.istiqamah.family.ui.kid.SprinklesBox
import com.istiqamah.family.ui.kid.SprinklesState
import com.istiqamah.family.ui.kid.afterSprinkles
import com.istiqamah.family.ui.kid.kidPaper
import com.istiqamah.family.ui.kid.modeBackground
import com.istiqamah.family.ui.pin.PinDialog
import com.istiqamah.family.ui.quran.TopBar
import com.istiqamah.family.ui.theme.IfColors
import kotlin.random.Random
import org.koin.compose.viewmodel.koinViewModel
import org.koin.core.parameter.parametersOf

// ---- Library ------------------------------------------------------------------------------------

/** Units with progress and every lesson in order. Any lesson can be opened. */
@Composable
fun SeerahLibraryScreen(
    childId: Long,
    onBack: () -> Unit,
    onOpenLesson: (Int) -> Unit,
    onOpenQuizzes: () -> Unit,
    onOpenGarden: () -> Unit,
    viewModel: SeerahViewModel = koinViewModel(key = "seerah-$childId") { parametersOf(childId) },
) {
    val journey by viewModel.journey.collectAsStateWithLifecycle()
    val data = journey ?: return
    val next = data.nextLesson
    LazyColumn(Modifier.fillMaxSize().background(IfColors.Cream), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        item { TopBar(title = t("{0} · Seerah", data.childName), subtitle = t("Seerah stories"), onBack = onBack) }
        item {
            Column(
                Modifier.padding(horizontal = 16.dp).fillMaxWidth().clip(RoundedCornerShape(22.dp)).background(IfColors.Emerald).padding(18.dp),
            ) {
                Text(t("{0} of {1} stories heard", data.heardCount, data.library.lessons.size), style = MaterialTheme.typography.titleLarge, color = IfColors.Card)
                Text(
                    next?.let { t("Next: {0}", it.title) } ?: t("Every story heard, MashaAllah!"),
                    style = MaterialTheme.typography.bodySmall,
                    color = IfColors.Card.copy(alpha = 0.75f),
                )
                Spacer(Modifier.height(6.dp))
                Text(
                    plural(data.completedUnits, "🌱 {0} unit complete · {1} grown this month ›", "🌱 {0} units complete · {1} grown this month ›", data.unitsCompletedThisMonth),
                    Modifier.clip(RoundedCornerShape(50)).clickable(onClick = onOpenGarden).padding(vertical = 6.dp),
                    style = MaterialTheme.typography.labelMedium,
                    color = IfColors.Gold,
                )
            }
        }
        item {
            Row(
                Modifier.padding(horizontal = 16.dp).fillMaxWidth().clip(RoundedCornerShape(16.dp)).background(IfColors.GoldSoft)
                    .clickable(onClick = onOpenQuizzes).padding(14.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Symbol("🧩")
                Spacer(Modifier.width(12.dp))
                Column(Modifier.weight(1f)) {
                    Text(t("Prophet quizzes"), style = MaterialTheme.typography.titleSmall)
                    Text(t("See the questions, the answers and how {0} is doing", data.childName), style = MaterialTheme.typography.bodySmall, color = IfColors.Muted)
                }
                Symbol("›", style = MaterialTheme.typography.titleLarge, color = IfColors.Emerald)
            }
        }
        data.library.units.forEach { unit ->
            val lessons = data.library.lessonsIn(unit.number)
            item(key = "unit-${unit.number}") {
                Row(Modifier.padding(horizontal = 16.dp).padding(top = 12.dp), verticalAlignment = Alignment.CenterVertically) {
                    SectionTitle(t("Unit {0} · {1}", unit.number, unit.title), Modifier.weight(1f))
                    Text(t("{0} of {1} heard", data.heardIn(unit.number), lessons.size), style = MaterialTheme.typography.labelMedium, color = IfColors.Muted)
                }
            }
            items(lessons, key = { it.id }) { lesson ->
                LessonRow(lesson, data.progressFor(lesson.id), isNext = lesson.id == next?.id, onClick = { onOpenLesson(lesson.id) })
            }
        }
        item { Spacer(Modifier.navigationBarsPadding().height(16.dp)) }
    }
}

@Composable
private fun LessonRow(lesson: SeerahLesson, progress: LessonProgress, isNext: Boolean, onClick: () -> Unit) {
    Row(
        Modifier.padding(horizontal = 16.dp).fillMaxWidth().clip(RoundedCornerShape(16.dp)).background(IfColors.Card)
            .then(if (isNext) Modifier.border(1.5.dp, IfColors.Gold, RoundedCornerShape(16.dp)) else Modifier)
            .clickable(onClick = onClick).padding(horizontal = 14.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text("${lesson.order}", Modifier.width(30.dp), style = MaterialTheme.typography.labelLarge, color = IfColors.Muted)
        Column(Modifier.weight(1f)) {
            Text(lesson.title, style = MaterialTheme.typography.titleSmall)
            Text(if (isNext) t("Next story · about {0} min", lesson.readMinutes) else t("About {0} min", lesson.readMinutes), style = MaterialTheme.typography.bodySmall, color = IfColors.Muted)
        }
        Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
            SeerahStep.entries.forEach { step ->
                val done = progress.isDone(step)
                Box(
                    Modifier.size(12.dp).clip(CircleShape)
                        .background(if (done) IfColors.Emerald else IfColors.Chip)
                        .semantics { contentDescription = if (done) t("{0}: done", step.label) else t("{0}: not yet", step.label) },
                )
            }
        }
    }
}

// ---- Lesson -------------------------------------------------------------------------------------

/**
 * One story. In kid mode the child can tick steps (praise first, then stars) but never undo;
 * a parent undoes a step by tapping it and entering the PIN.
 */
@Composable
fun SeerahLessonScreen(
    childId: Long,
    lessonId: Int,
    kidMode: Boolean,
    verifyPin: suspend (String) -> Boolean,
    onBack: () -> Unit,
    viewModel: SeerahViewModel = koinViewModel(key = "seerah-lesson-$childId-$kidMode") { parametersOf(childId) },
) {
    val journey by viewModel.journey.collectAsStateWithLifecycle()
    val celebration by viewModel.celebration.collectAsStateWithLifecycle()
    var undo by remember { mutableStateOf<SeerahStep?>(null) }
    var askingPin by remember { mutableStateOf(false) }
    val sprinkles = remember { SprinklesState() }
    // Sprinkles are for the child, so a parent ticking a step goes straight to the praise.
    var completed by remember { mutableStateOf<SeerahStep?>(null) }
    val praise = afterSprinkles(sprinkles, celebration, completed.takeIf { kidMode })
    val data = journey ?: return
    val lesson = data.library.lessons.firstOrNull { it.id == lessonId } ?: return
    val progress = data.progressFor(lessonId)

    SprinklesBox(sprinkles) {
        Column(Modifier.fillMaxSize().modeBackground(kidMode)) {
            Column(Modifier.weight(1f).verticalScroll(rememberScrollState())) {
                LessonHeader(data, lesson, onBack)
                Column(if (kidMode) Modifier.padding(12.dp).kidPaper() else Modifier.padding(horizontal = 20.dp, vertical = 16.dp)) {
                    Row(
                        Modifier.fillMaxWidth().clip(RoundedCornerShape(14.dp)).background(IfColors.GoldSoft).padding(12.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Symbol("📖")
                        Spacer(Modifier.width(10.dp))
                        Text(
                            plural(lesson.readMinutes, "Read aloud together · about {0} minute", "Read aloud together · about {0} minutes"),
                            style = MaterialTheme.typography.titleSmall,
                            color = IfColors.Emerald,
                        )
                    }
                    Spacer(Modifier.height(16.dp))
                    lesson.story.forEach { paragraph ->
                        Text(paragraph, style = MaterialTheme.typography.bodyLarge, color = IfColors.Ink)
                        Spacer(Modifier.height(12.dp))
                    }
                    Text(
                        if (lesson.reviewed) t("Source: {0}", lesson.source) else t("Source: {0} · to be reviewed by a teacher", lesson.source),
                        style = MaterialTheme.typography.bodySmall,
                        color = IfColors.Muted,
                    )
                    Spacer(Modifier.height(12.dp))
                    SectionTitle(t("Talk about it"))
                    lesson.questions.forEachIndexed { i, question ->
                        Row(Modifier.padding(vertical = 4.dp)) {
                            Box(Modifier.size(24.dp).clip(CircleShape).background(IfColors.Mint), contentAlignment = Alignment.Center) {
                                Text("${i + 1}", style = MaterialTheme.typography.labelMedium, color = IfColors.Emerald)
                            }
                            Spacer(Modifier.width(10.dp))
                            Text(question, Modifier.weight(1f), style = MaterialTheme.typography.bodyMedium)
                        }
                    }
                    Spacer(Modifier.height(12.dp))
                    SectionTitle(t("Family activity"))
                    IfCard {
                        Column {
                            Text(lesson.activity.label, style = MaterialTheme.typography.titleSmall, color = IfColors.Emerald)
                            Spacer(Modifier.height(4.dp))
                            Text(lesson.activity.text, style = MaterialTheme.typography.bodyMedium)
                        }
                    }
                }
            }
            StepBar(
                progress = progress,
                activityLabel = lesson.activity.label,
                onStep = { step ->
                    when {
                        celebration != null -> Unit // One celebration at a time.
                        !progress.isDone(step) -> {
                            completed = step
                            viewModel.markStep(lessonId, step)
                        }
                        !kidMode -> undo = step
                    }
                },
                stepModifier = { sprinkles.anchor(it) },
            )
        }
    }

    undo?.let { step ->
        AlertDialog(
            onDismissRequest = { undo = null },
            containerColor = IfColors.Cream,
            title = { Text(t("Undo {0}?", step.label.lowercase()), style = MaterialTheme.typography.titleLarge) },
            text = { Text(t("For a step ticked by mistake. Its stars will be taken back.")) },
            confirmButton = {
                TextButton(onClick = { askingPin = true }) { Text(t("Undo with PIN"), color = IfColors.Emerald) }
            },
            dismissButton = { TextButton(onClick = { undo = null }) { Text(t("Keep it"), color = IfColors.Muted) } },
        )
    }
    if (askingPin) {
        PinDialog(
            action = t("undo a step on this story"),
            verify = verifyPin,
            onUnlocked = {
                askingPin = false
                undo?.let { viewModel.undoStep(lessonId, it) }
                undo = null
            },
            onDismiss = { askingPin = false },
        )
    }
    praise?.let { StoryCelebration(it, onDone = viewModel::dismissCelebration) }
}

@Composable
private fun LessonHeader(data: SeerahJourney, lesson: SeerahLesson, onBack: () -> Unit) {
    val unit = data.library.unit(lesson.unit)
    Column(
        Modifier.fillMaxWidth().clip(RoundedCornerShape(bottomStart = 28.dp, bottomEnd = 28.dp)).background(IfColors.Emerald)
            .statusBarsPadding().padding(bottom = 16.dp),
    ) {
        Box(
            Modifier.padding(8.dp).size(44.dp).clip(CircleShape).clickable(onClick = onBack).semantics { contentDescription = t("Back") },
            contentAlignment = Alignment.Center,
        ) { Symbol("‹", style = MaterialTheme.typography.headlineMedium, color = IfColors.Card) }
        Column(Modifier.padding(horizontal = 20.dp)) {
            Text(
                t("Unit {0} · {1} · Lesson {2} of {3}", unit.number, unit.title, lesson.order, data.library.lessons.size).uppercase(),
                style = MaterialTheme.typography.labelMedium,
                color = IfColors.Gold,
            )
            Spacer(Modifier.height(4.dp))
            Text(lesson.title, style = MaterialTheme.typography.headlineMedium, color = IfColors.Card)
            Spacer(Modifier.height(14.dp))
            NightScene(seed = lesson.unit, modifier = Modifier.fillMaxWidth().height(130.dp).clip(RoundedCornerShape(18.dp)))
        }
    }
}

/** A quiet night: stars, a crescent and mountains. The unit number varies the scene a little. */
@Composable
fun NightScene(seed: Int, modifier: Modifier = Modifier) {
    Canvas(modifier.semantics { contentDescription = t("A night sky over mountains") }) {
        val w = size.width
        val h = size.height
        drawRect(Brush.verticalGradient(listOf(Color(0xFF041A15), IfColors.EmeraldSoft)))
        val random = Random(seed * 7919)
        repeat(26) {
            val x = random.nextFloat() * w
            val y = random.nextFloat() * h * 0.6f
            drawCircle(Color(0xFFFFF4D6).copy(alpha = 0.4f + random.nextFloat() * 0.6f), radius = 1f + random.nextFloat() * 2.2f, center = Offset(x, y))
        }
        // Crescent: a gold moon with the sky drawn over one side.
        val moon = Offset(w * (0.68f + (seed % 3) * 0.08f), h * 0.3f)
        val r = h * 0.16f
        drawCircle(IfColors.Gold, radius = r, center = moon)
        drawCircle(Color(0xFF0A2A22), radius = r * 0.85f, center = moon + Offset(r * 0.45f, -r * 0.2f))
        // Two ranges of mountains, the near one darker.
        fun ridge(base: Float, peaks: Int, height: Float, color: Color) {
            val path = Path().apply {
                moveTo(0f, h)
                lineTo(0f, base)
                val step = w / peaks
                for (i in 0 until peaks) {
                    val peakY = base - height * (0.5f + random.nextFloat() * 0.5f)
                    lineTo(step * i + step / 2, peakY)
                    lineTo(step * (i + 1), base)
                }
                lineTo(w, h)
                close()
            }
            drawPath(path, color)
        }
        ridge(base = h * 0.8f, peaks = 3 + seed % 2, height = h * 0.35f, color = Color(0xFF1C5446))
        ridge(base = h * 0.95f, peaks = 2 + seed % 3, height = h * 0.3f, color = Color(0xFF0B2E25))
    }
}

/** "✓ Heard +2", "Answered +2", "<activity> +3": done steps are emerald, the next is outlined in gold. */
@Composable
private fun StepBar(progress: LessonProgress, activityLabel: String, onStep: (SeerahStep) -> Unit, stepModifier: (SeerahStep) -> Modifier) {
    val next = progress.nextStep
    val rules = LocalStarRules.current
    EqualGrid(
        columns = SeerahStep.entries.size,
        Modifier.fillMaxWidth().background(IfColors.Card).navigationBarsPadding().padding(12.dp),
    ) {
        SeerahStep.entries.forEach { step ->
            val done = progress.isDone(step)
            val label = when (step) {
                SeerahStep.HEARD -> t("Heard")
                SeerahStep.ANSWERED -> t("Answered")
                SeerahStep.ACTIVITY -> activityLabel
            }
            val stars = SeerahRules.starsFor(step, rules)
            val shape = RoundedCornerShape(14.dp)
            Box(
                stepModifier(step).clip(shape)
                    .background(if (done) IfColors.Emerald else IfColors.Card)
                    .border(1.5.dp, if (done) IfColors.Emerald else if (step == next) IfColors.Gold else IfColors.Line, shape)
                    .clickable { onStep(step) }
                    .semantics { contentDescription = if (done) t("{0}: done", label) else if (stars > 0) t("{0}, earns {1} stars", label, stars) else label }
                    .padding(vertical = 12.dp, horizontal = 6.dp),
                contentAlignment = Alignment.Center,
            ) {
                Text(
                    if (done) "✓ $label" else if (stars > 0) "$label " + ltr("+$stars") else label,
                    style = MaterialTheme.typography.labelLarge,
                    color = if (done) IfColors.Card else IfColors.Emerald,
                    textAlign = TextAlign.Center,
                    maxLines = 2,
                )
            }
        }
    }
}

@Composable
private fun StoryCelebration(result: LogResult, onDone: () -> Unit) {
    AlertDialog(
        onDismissRequest = onDone,
        containerColor = IfColors.Cream,
        title = { Text(result.praise, style = MaterialTheme.typography.headlineSmall, color = IfColors.Emerald, textAlign = TextAlign.Center) },
        text = {
            Column(Modifier.fillMaxWidth(), horizontalAlignment = Alignment.CenterHorizontally) {
                when {
                    result.starsAwarded > 0 -> Text(starsLabel(result.starsAwarded), style = MaterialTheme.typography.displaySmall, color = IfColors.Gold)
                    result.cappedBy > 0 -> Text(t("All of today's stars are collected!"), textAlign = TextAlign.Center)
                }
            }
        },
        confirmButton = { TextButton(onClick = onDone) { Text(t("Alhamdulillah"), color = IfColors.Emerald) } },
    )
}
