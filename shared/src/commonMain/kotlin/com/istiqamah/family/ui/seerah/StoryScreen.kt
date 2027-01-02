package com.istiqamah.family.ui.seerah

import androidx.compose.animation.Crossfade
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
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
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.positionInWindow
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalWindowInfo
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.istiqamah.family.data.LogResult
import com.istiqamah.family.data.SeerahJourney
import com.istiqamah.family.domain.LessonProgress
import com.istiqamah.family.domain.SeerahLesson
import com.istiqamah.family.domain.SeerahRules
import com.istiqamah.family.domain.SeerahStep
import com.istiqamah.family.i18n.AppLanguage
import com.istiqamah.family.i18n.ltr
import com.istiqamah.family.i18n.plural
import com.istiqamah.family.i18n.t
import com.istiqamah.family.ui.components.EqualGrid
import com.istiqamah.family.ui.components.LocalStarRules
import com.istiqamah.family.ui.components.Symbol
import com.istiqamah.family.ui.components.starsLabel
import com.istiqamah.family.ui.kid.SprinklesBox
import com.istiqamah.family.ui.kid.SprinklesState
import com.istiqamah.family.ui.kid.afterSprinkles
import com.istiqamah.family.ui.pin.PinDialog
import com.istiqamah.family.ui.theme.IfColors
import org.koin.compose.viewmodel.koinViewModel
import org.koin.core.parameter.parametersOf

/** The colours of a story page: cream by day, and deep green with warm, soft text at night. */
private data class PageColors(
    val page: Color,
    val panel: Color,
    val highlight: Color,
    val text: Color,
    val muted: Color,
    val heading: Color,
    val accent: Color,
    val line: Color,
    val done: Color,
    val onDone: Color,
)

private val dayPage = PageColors(
    page = IfColors.Cream, panel = IfColors.Card, highlight = IfColors.GoldSoft, text = IfColors.Ink, muted = IfColors.Muted,
    heading = IfColors.Emerald, accent = Color(0xFF8A6A22), line = IfColors.Line, done = IfColors.Emerald, onDone = IfColors.Card,
)

private val nightPage = PageColors(
    page = Color(0xFF0C1715), panel = Color(0xFF15241F), highlight = Color(0xFF1C2E27), text = Color(0xFFE4DAC4), muted = Color(0xFFA39F90),
    heading = Color(0xFFF0DFB4), accent = IfColors.Gold, line = Color(0xFF2B4039), done = Color(0xFF2A5A4B), onDone = Color(0xFFF3EBD6),
)

/** Changing between day and night fades instead of flashing, which matters in a dark bedroom. */
@Composable
private fun pageColors(night: Boolean): PageColors {
    val to = if (night) nightPage else dayPage

    @Composable
    fun fade(color: Color): Color = animateColorAsState(color, tween(FADE_MS)).value
    return PageColors(
        fade(to.page), fade(to.panel), fade(to.highlight), fade(to.text), fade(to.muted),
        fade(to.heading), fade(to.accent), fade(to.line), fade(to.done), fade(to.onDone),
    )
}

private const val FADE_MS = 450
private val COVER_HEIGHT = 290.dp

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
    val night by viewModel.night.collectAsStateWithLifecycle()
    var undo by remember { mutableStateOf<SeerahStep?>(null) }
    var askingPin by remember { mutableStateOf(false) }
    val sprinkles = remember { SprinklesState() }
    // Sprinkles are for the child, so a parent ticking a step goes straight to the praise.
    var completed by remember { mutableStateOf<SeerahStep?>(null) }
    val praise = afterSprinkles(sprinkles, celebration, completed.takeIf { kidMode })
    val data = journey ?: return
    val lesson = data.library.lessons.firstOrNull { it.id == lessonId } ?: return
    val progress = data.progressFor(lessonId)
    val colors = pageColors(night)
    DarkNavigationBar(night)

    SprinklesBox(sprinkles) {
        Column(Modifier.fillMaxSize().background(colors.page)) {
            StoryPage(data, lesson, colors, night, onNight = viewModel::setNight, onBack = onBack, modifier = Modifier.weight(1f))
            StepBar(
                progress = progress,
                activityLabel = lesson.activity.label,
                colors = colors,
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
            containerColor = colors.panel,
            titleContentColor = colors.heading,
            textContentColor = colors.text,
            title = { Text(t("Undo {0}?", step.label.lowercase()), style = MaterialTheme.typography.titleLarge) },
            text = { Text(t("For a step ticked by mistake. Its stars will be taken back.")) },
            confirmButton = {
                TextButton(onClick = { askingPin = true }) { Text(t("Undo with PIN"), color = colors.heading) }
            },
            dismissButton = { TextButton(onClick = { undo = null }) { Text(t("Keep it"), color = colors.muted) } },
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
    praise?.let { StoryCelebration(it, colors, onDone = viewModel::dismissCelebration) }
}

/** The picture, with the story on a page that slides up over it. */
@Composable
private fun StoryPage(
    data: SeerahJourney,
    lesson: SeerahLesson,
    colors: PageColors,
    night: Boolean,
    onNight: (Boolean) -> Unit,
    onBack: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val scroll = rememberScrollState()
    val coverPx = with(LocalDensity.current) { COVER_HEIGHT.toPx() }
    val coverVisible by remember(coverPx) { derivedStateOf { scroll.value < coverPx } }
    val pictures = StoryPictures.forLesson(lesson.id)
    val unit = data.library.unit(lesson.unit)

    Box(modifier.fillMaxWidth()) {
        Box(Modifier.fillMaxSize().verticalScroll(scroll)) {
            // The cover moves more slowly than the page, and rests once it is covered.
            FadingPicture(
                pictures.cover, night, moving = coverVisible,
                Modifier.fillMaxWidth().height(COVER_HEIGHT).graphicsLayer { translationY = scroll.value.coerceAtMost(coverPx.toInt()) * 0.45f },
            )
            Column(
                Modifier.padding(top = COVER_HEIGHT - 30.dp).fillMaxWidth()
                    .clip(RoundedCornerShape(topStart = 30.dp, topEnd = 30.dp)).background(colors.page)
                    .padding(horizontal = 22.dp).padding(top = 24.dp, bottom = 24.dp),
            ) {
                Text(
                    t("Unit {0} · {1} · Lesson {2} of {3}", unit.number, unit.title, lesson.order, data.library.lessons.size),
                    style = MaterialTheme.typography.labelMedium,
                    color = colors.accent,
                )
                Spacer(Modifier.height(4.dp))
                Text(lesson.title, style = MaterialTheme.typography.headlineMedium, color = colors.heading)
                Spacer(Modifier.height(12.dp))
                Row(
                    Modifier.clip(RoundedCornerShape(50)).background(colors.highlight).padding(horizontal = 14.dp, vertical = 8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Symbol("📖")
                    Spacer(Modifier.width(8.dp))
                    Text(
                        plural(lesson.readMinutes, "Read aloud together · about {0} minute", "Read aloud together · about {0} minutes"),
                        style = MaterialTheme.typography.labelLarge,
                        color = colors.heading,
                    )
                }
                Spacer(Modifier.height(20.dp))
                StoryText(lesson, pictures, colors, night)
                Questions(lesson, colors)
            }
        }
        StoryTopBar(lesson.title, colors, night, scrolled = { scroll.value / coverPx }, progress = { if (scroll.maxValue == 0) 0f else scroll.value / scroll.maxValue.toFloat() }, onNight, onBack)
    }
}

/** Larger than the rest of the app, with open lines, for reading aloud from a little way off. */
@Composable
private fun storyStyle(): TextStyle {
    val body = MaterialTheme.typography.bodyLarge
    return if (AppLanguage.current.nastaliq) body.copy(fontSize = 19.sp) else body.copy(fontSize = 19.sp, lineHeight = 31.sp, letterSpacing = 0.1.sp)
}

@Composable
private fun StoryText(lesson: SeerahLesson, pictures: StoryPictures, colors: PageColors, night: Boolean) {
    val style = storyStyle()
    lesson.story.forEachIndexed { i, paragraph ->
        if (i == lesson.story.lastIndex) {
            // Every story ends with what it teaches.
            Text(
                paragraph,
                Modifier.fillMaxWidth().clip(RoundedCornerShape(20.dp)).background(colors.highlight).padding(18.dp),
                style = style,
                color = colors.text,
            )
        } else {
            Text(paragraph, style = style, color = colors.text)
        }
        Spacer(Modifier.height(18.dp))
        pictures.after[i]?.let {
            FadingPicture(it, night, moving = false, Modifier.appearOnScroll().fillMaxWidth().aspectRatio(ART_WIDTH / ART_HEIGHT).clip(RoundedCornerShape(22.dp)))
            Spacer(Modifier.height(20.dp))
        }
    }
    Text(
        if (lesson.reviewed) t("Source: {0}", lesson.source) else t("Source: {0} · to be reviewed by a teacher", lesson.source),
        style = MaterialTheme.typography.bodySmall,
        color = colors.muted,
    )
}

@Composable
private fun Questions(lesson: SeerahLesson, colors: PageColors) {
    Text(t("Talk about it"), Modifier.padding(top = 24.dp, bottom = 8.dp), style = MaterialTheme.typography.titleMedium, color = colors.heading)
    lesson.questions.forEachIndexed { i, question ->
        Row(Modifier.padding(vertical = 6.dp)) {
            Box(Modifier.size(26.dp).clip(CircleShape).background(colors.highlight), contentAlignment = Alignment.Center) {
                Symbol("${i + 1}", style = MaterialTheme.typography.labelMedium, color = colors.heading)
            }
            Spacer(Modifier.width(12.dp))
            Text(question, Modifier.weight(1f), style = MaterialTheme.typography.bodyLarge, color = colors.text)
        }
    }
    Text(t("Family activity"), Modifier.padding(top = 18.dp, bottom = 8.dp), style = MaterialTheme.typography.titleMedium, color = colors.heading)
    Column(
        Modifier.fillMaxWidth().clip(RoundedCornerShape(20.dp)).background(colors.panel).border(1.dp, colors.line, RoundedCornerShape(20.dp)).padding(16.dp),
    ) {
        Text(lesson.activity.label, style = MaterialTheme.typography.titleSmall, color = colors.accent)
        Spacer(Modifier.height(4.dp))
        Text(lesson.activity.text, style = MaterialTheme.typography.bodyLarge, color = colors.text)
    }
}

@Composable
private fun FadingPicture(picture: StoryPicture, night: Boolean, moving: Boolean, modifier: Modifier) {
    Crossfade(night, modifier, tween(FADE_MS)) { StoryPictureView(picture, Modifier.fillMaxSize(), it, moving) }
}

/** Rises gently into place the first time it is scrolled to. */
@Composable
private fun Modifier.appearOnScroll(): Modifier {
    var seen by rememberSaveable { mutableStateOf(false) }
    val windowHeight = LocalWindowInfo.current.containerSize.height
    val shown by animateFloatAsState(if (seen) 1f else 0f, tween(600))
    return onGloballyPositioned { if (!seen && it.positionInWindow().y < windowHeight * 0.85f) seen = true }
        .graphicsLayer {
            alpha = shown
            translationY = (1 - shown) * 28.dp.toPx()
        }
}

/** Floats over the picture, then turns into a bar with the title and a line that fills as the story is read. */
@Composable
private fun StoryTopBar(
    title: String,
    colors: PageColors,
    night: Boolean,
    scrolled: () -> Float,
    progress: () -> Float,
    onNight: (Boolean) -> Unit,
    onBack: () -> Unit,
) {
    val solid = { ((scrolled() - 0.55f) / 0.25f).coerceIn(0f, 1f) }
    val isBar by remember { derivedStateOf { solid() > 0.5f } }
    Row(
        Modifier.fillMaxWidth().drawBehind {
            drawRect(colors.page, alpha = solid())
            val line = 3.dp.toPx()
            val width = size.width * progress()
            val left = if (layoutDirection == LayoutDirection.Rtl) size.width - width else 0f
            drawRect(colors.line, Offset(0f, size.height - line), Size(size.width, line), alpha = solid())
            drawRect(IfColors.Gold, Offset(left, size.height - line), Size(width, line), alpha = solid())
        }.statusBarsPadding().padding(horizontal = 10.dp, vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        val button = if (isBar) colors.highlight else Color(0x8C0B1F1A)
        val onButton = if (isBar) colors.heading else Color.White
        Box(
            Modifier.size(44.dp).clip(CircleShape).background(button).clickable(onClick = onBack).semantics { contentDescription = t("Back") },
            contentAlignment = Alignment.Center,
        ) { Symbol("‹", style = MaterialTheme.typography.headlineMedium, color = onButton) }
        // The title is read from the page itself, so a screen reader hears it once.
        Text(
            title,
            Modifier.weight(1f).padding(horizontal = 12.dp).graphicsLayer { alpha = solid() }.clearAndSetSemantics {},
            style = MaterialTheme.typography.titleSmall,
            color = colors.heading,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
        val label = if (night) t("Day mode") else t("Night mode")
        Row(
            Modifier.heightIn(min = 44.dp).clip(RoundedCornerShape(50)).background(button).clickable { onNight(!night) }
                .semantics(mergeDescendants = true) { contentDescription = label }.padding(horizontal = 13.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Symbol(if (night) "☀️" else "🌙", Modifier.clearAndSetSemantics {})
            if (!isBar) Text(label, Modifier.padding(start = 8.dp).clearAndSetSemantics {}, style = MaterialTheme.typography.labelLarge, color = onButton)
        }
    }
}

/** "✓ Story read", "Answered +2", "<activity> +3": done steps are filled, the next is outlined in gold. */
@Composable
private fun StepBar(
    progress: LessonProgress,
    activityLabel: String,
    colors: PageColors,
    onStep: (SeerahStep) -> Unit,
    stepModifier: (SeerahStep) -> Modifier,
) {
    val next = progress.nextStep
    val rules = LocalStarRules.current
    EqualGrid(
        columns = SeerahStep.entries.size,
        Modifier.fillMaxWidth().background(colors.panel).navigationBarsPadding().padding(12.dp),
    ) {
        SeerahStep.entries.forEach { step ->
            val done = progress.isDone(step)
            val label = when (step) {
                SeerahStep.HEARD -> t("Story read")
                SeerahStep.ANSWERED -> t("Answered")
                SeerahStep.ACTIVITY -> activityLabel
            }
            val stars = SeerahRules.starsFor(step, rules)
            val shape = RoundedCornerShape(14.dp)
            Box(
                stepModifier(step).clip(shape)
                    .background(if (done) colors.done else colors.panel)
                    .border(1.5.dp, if (done) colors.done else if (step == next) IfColors.Gold else colors.line, shape)
                    .clickable { onStep(step) }
                    .semantics { contentDescription = if (done) t("{0}: done", label) else if (stars > 0) t("{0}, earns {1} stars", label, stars) else label }
                    .padding(vertical = 12.dp, horizontal = 6.dp),
                contentAlignment = Alignment.Center,
            ) {
                Text(
                    if (done) "✓ $label" else if (stars > 0) "$label " + ltr("+$stars") else label,
                    style = MaterialTheme.typography.labelLarge,
                    color = if (done) colors.onDone else colors.heading,
                    textAlign = TextAlign.Center,
                    maxLines = 2,
                )
            }
        }
    }
}

@Composable
private fun StoryCelebration(result: LogResult, colors: PageColors, onDone: () -> Unit) {
    AlertDialog(
        onDismissRequest = onDone,
        containerColor = colors.panel,
        title = { Text(result.praise, style = MaterialTheme.typography.headlineSmall, color = colors.heading, textAlign = TextAlign.Center) },
        text = {
            Column(Modifier.fillMaxWidth(), horizontalAlignment = Alignment.CenterHorizontally) {
                when {
                    result.starsAwarded > 0 -> Text(starsLabel(result.starsAwarded), style = MaterialTheme.typography.displaySmall, color = IfColors.Gold)
                    result.cappedBy > 0 -> Text(t("All of today's stars are collected!"), color = colors.text, textAlign = TextAlign.Center)
                }
            }
        },
        confirmButton = { TextButton(onClick = onDone) { Text(t("Alhamdulillah"), color = colors.heading) } },
    )
}
