package com.istiqamah.family.ui.quiz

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
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.istiqamah.family.data.LogResult
import com.istiqamah.family.data.QuizJourney
import com.istiqamah.family.domain.Quiz
import com.istiqamah.family.domain.QuizKind
import com.istiqamah.family.domain.QuizPlay
import com.istiqamah.family.domain.QuizQuestion
import com.istiqamah.family.i18n.plural
import com.istiqamah.family.i18n.t
import com.istiqamah.family.ui.components.IfCard
import com.istiqamah.family.ui.components.LocalStarRules
import com.istiqamah.family.ui.components.SectionTitle
import com.istiqamah.family.ui.components.Symbol
import com.istiqamah.family.ui.components.starsLabel
import com.istiqamah.family.ui.kid.KidPalette
import com.istiqamah.family.ui.kid.SprinklesBox
import com.istiqamah.family.ui.kid.SprinklesState
import com.istiqamah.family.ui.kid.kidPaper
import com.istiqamah.family.ui.kid.modeBackground
import com.istiqamah.family.ui.quran.TopBar
import com.istiqamah.family.ui.theme.IfColors
import org.koin.compose.viewmodel.koinViewModel
import org.koin.core.parameter.parametersOf

// ---- List ---------------------------------------------------------------------------------------

/** Every quiz, in any order. In kid mode they are played; a parent sees the answers instead. */
@Composable
fun QuizListScreen(
    childId: Long,
    kidMode: Boolean,
    onOpenQuiz: (String) -> Unit,
    onBack: () -> Unit,
    viewModel: QuizViewModel = koinViewModel(key = "quizzes-$childId") { parametersOf(childId) },
) {
    val journey by viewModel.journey.collectAsStateWithLifecycle()
    QuizList(journey ?: return, kidMode, onOpenQuiz, onBack)
}

@Composable
internal fun QuizList(data: QuizJourney, kidMode: Boolean, onOpenQuiz: (String) -> Unit, onBack: () -> Unit) {
    fun LazyListScope.section(title: String, quizzes: List<Quiz>) {
        item(key = title) { SectionTitle(title, Modifier.padding(horizontal = 20.dp).padding(top = 8.dp)) }
        items(quizzes, key = { it.id }) { quiz -> QuizRow(quiz, data.best[quiz.id], onClick = { onOpenQuiz(quiz.id) }) }
    }
    LazyColumn(Modifier.fillMaxSize().modeBackground(kidMode), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        item {
            TopBar(title = t("{0} of {1} quizzes finished", data.finished, data.library.quizzes.size), subtitle = t("Prophet quizzes"), onBack = onBack)
        }
        section(t("Prophets in the Quran"), data.library.prophets)
        section(t("Prophet Muhammad ﷺ"), data.library.seerah)
        item { Spacer(Modifier.navigationBarsPadding().height(16.dp)) }
    }
}

@Composable
private fun QuizRow(quiz: Quiz, best: Int?, onClick: () -> Unit) {
    val tint = KidPalette.Quiz
    val shape = RoundedCornerShape(18.dp)
    Row(
        Modifier.padding(horizontal = 16.dp).fillMaxWidth().clip(shape).background(if (best != null) IfColors.Mint else IfColors.Card)
            .border(1.5.dp, if (best != null) IfColors.Mint else tint.ring, shape).clickable(onClick = onClick).padding(12.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(Modifier.size(48.dp).clip(CircleShape).background(tint.ring), contentAlignment = Alignment.Center) { Symbol(quiz.emoji, fontSize = 24.sp) }
        Spacer(Modifier.width(12.dp))
        Column(Modifier.weight(1f)) {
            Text(quiz.title, style = MaterialTheme.typography.titleSmall, color = IfColors.Ink)
            Text(
                if (best != null) t("{0} of {1} right first time", best, quiz.questions.size) else plural(quiz.questions.size, "{0} question", "{0} questions"),
                style = MaterialTheme.typography.bodySmall,
                color = IfColors.Muted,
            )
        }
        Symbol(if (best != null) "✓" else "›", style = MaterialTheme.typography.titleLarge, color = IfColors.Emerald)
    }
}

// ---- One quiz -----------------------------------------------------------------------------------

@Composable
fun QuizScreen(
    childId: Long,
    quizId: String,
    kidMode: Boolean,
    onBack: () -> Unit,
    viewModel: QuizViewModel = koinViewModel(key = "quiz-$childId-$quizId") { parametersOf(childId) },
) {
    val journey by viewModel.journey.collectAsStateWithLifecycle()
    val play by viewModel.play.collectAsStateWithLifecycle()
    val result by viewModel.result.collectAsStateWithLifecycle()
    val data = journey ?: return
    val quiz = data.library.find(quizId) ?: return
    if (!kidMode) {
        QuizAnswers(quiz, onBack)
        return
    }
    val now = play
    val done = result
    when {
        now == null -> QuizIntro(quiz, alreadyFinished = data.isFinished(quiz), onStart = { viewModel.start(quiz) }, onBack = onBack)
        done != null -> QuizDone(now, done, onAgain = { viewModel.start(quiz) }, onBack = onBack)
        else -> QuizQuestionPage(now, onTap = viewModel::tap, onNext = viewModel::next, onBack = onBack)
    }
}

@Composable
private fun Page(quiz: Quiz, kidMode: Boolean, onBack: () -> Unit, button: (@Composable () -> Unit)? = null, scrollKey: Any? = null, content: @Composable () -> Unit) {
    Column(Modifier.fillMaxSize().modeBackground(kidMode)) {
        TopBar(title = t("Prophet quizzes"), subtitle = quiz.title, onBack = onBack)
        // Each question starts at the top, however far the last one was scrolled.
        key(scrollKey) {
            Column(Modifier.weight(1f).verticalScroll(rememberScrollState()).padding(horizontal = 16.dp, vertical = 8.dp)) { content() }
        }
        if (button != null) {
            Box(Modifier.fillMaxWidth().navigationBarsPadding().padding(16.dp)) { button() }
        }
    }
}

@Composable
private fun BigButton(label: String, onClick: () -> Unit) {
    Box(
        Modifier.fillMaxWidth().clip(RoundedCornerShape(18.dp)).background(IfColors.Emerald).clickable(role = Role.Button, onClick = onClick).padding(16.dp),
        contentAlignment = Alignment.Center,
    ) { Text(label, style = MaterialTheme.typography.titleMedium, color = IfColors.Card, textAlign = TextAlign.Center) }
}

/** A few lines of the story first, so a child who hasn't heard it can still play. */
@Composable
internal fun QuizIntro(quiz: Quiz, alreadyFinished: Boolean, onStart: () -> Unit, onBack: () -> Unit) {
    val stars = LocalStarRules.current.quizFinished
    Page(
        quiz,
        kidMode = true,
        onBack = onBack,
        button = { BigButton(if (alreadyFinished) t("Play again") else listOf(t("Start the quiz"), starsLabel(stars)).filter { it.isNotEmpty() }.joinToString("  "), onStart) },
    ) {
        Column(Modifier.kidPaper()) {
            Symbol(quiz.emoji, Modifier.align(Alignment.CenterHorizontally), fontSize = 56.sp)
            Spacer(Modifier.height(12.dp))
            quiz.intro.forEach {
                Text(it, style = MaterialTheme.typography.bodyLarge, color = IfColors.Ink)
                Spacer(Modifier.height(12.dp))
            }
            ReviewNote(quiz)
        }
    }
}

@Composable
internal fun QuizQuestionPage(play: QuizPlay, onTap: (Int) -> Unit, onNext: () -> Unit, onBack: () -> Unit) {
    val sprinkles = remember(play.index) { SprinklesState() }
    LaunchedEffect(play.index, play.answered) {
        if (play.answered) sprinkles.burstFrom(play.tapped.last())
    }
    val question = play.question
    SprinklesBox(sprinkles) {
        Page(
            play.quiz,
            kidMode = true,
            onBack = onBack,
            button = if (play.answered) ({ BigButton(if (play.isLast) t("Finish") else t("Next question"), onNext) }) else null,
            scrollKey = play.index,
        ) {
            ProgressDots(play)
            Spacer(Modifier.height(12.dp))
            Column(Modifier.kidPaper(), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text(question.ask, style = MaterialTheme.typography.titleLarge, color = IfColors.Ink)
                if (question.kind == QuizKind.ORDER) {
                    Text(t("Tap what happened first, then what came next."), style = MaterialTheme.typography.bodyMedium, color = IfColors.Muted)
                }
                play.shown.forEach { option ->
                    key(play.index, option) { OptionCard(play, option, Modifier.then(sprinkles.anchor(option)), onClick = { onTap(option) }) }
                }
                if (!play.answered && play.wrong.isNotEmpty()) {
                    Text(
                        t("Not quite. Have another try!"),
                        Modifier.semantics { liveRegion = LiveRegionMode.Polite },
                        style = MaterialTheme.typography.titleSmall,
                        color = IfColors.Emerald,
                    )
                }
            }
            if (play.answered) {
                Spacer(Modifier.height(12.dp))
                WhyCard(question)
            }
        }
    }
}

@Composable
private fun ProgressDots(play: QuizPlay) {
    val total = play.quiz.questions.size
    val label = t("Question {0} of {1}", play.index + 1, total)
    Row(Modifier.fillMaxWidth().semantics(mergeDescendants = true) {}, verticalAlignment = Alignment.CenterVertically) {
        Text(label, Modifier.weight(1f), style = MaterialTheme.typography.labelLarge, color = IfColors.Emerald)
        repeat(total) { i ->
            Box(
                Modifier.padding(start = 6.dp).size(12.dp).clip(CircleShape)
                    .background(if (i < play.index || (i == play.index && play.answered)) IfColors.Emerald else if (i == play.index) IfColors.Gold else IfColors.Card)
                    .border(1.dp, IfColors.Emerald, CircleShape),
            )
        }
    }
}

private fun QuizQuestion.label(option: Int): String =
    if (kind == QuizKind.TRUE_FALSE) (if (option == 0) t("True") else t("False")) else options[option]

/** A right answer turns green, and a wrong one fades. Nothing is red and nothing is lost. */
@Composable
private fun OptionCard(play: QuizPlay, option: Int, modifier: Modifier, onClick: () -> Unit) {
    val right = option in play.tapped
    val wrong = option in play.wrong
    val order = play.question.kind == QuizKind.ORDER
    val shape = RoundedCornerShape(16.dp)
    val state = when {
        right && order -> t("Number {0}", play.tapped.indexOf(option) + 1)
        right -> t("Right answer")
        wrong -> t("Not this one")
        else -> ""
    }
    Row(
        modifier.fillMaxWidth().clip(shape)
            .background(if (right) IfColors.Mint else if (wrong) IfColors.Chip else KidPalette.Quiz.paper)
            .border(1.5.dp, if (right) IfColors.Emerald else if (wrong) IfColors.Line else KidPalette.Quiz.ring, shape)
            .clickable(enabled = !play.answered && !right && !wrong, role = Role.Button, onClick = onClick)
            .semantics { stateDescription = state }.padding(14.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(
            play.question.label(option),
            Modifier.weight(1f),
            style = MaterialTheme.typography.titleSmall,
            color = if (wrong) IfColors.Muted else IfColors.Ink,
        )
        if (right) {
            Spacer(Modifier.width(8.dp))
            Box(Modifier.size(28.dp).clip(CircleShape).background(IfColors.Emerald), contentAlignment = Alignment.Center) {
                Symbol(if (order) "${play.tapped.indexOf(option) + 1}" else "✓", style = MaterialTheme.typography.labelLarge, color = IfColors.Card)
            }
        }
    }
}

@Composable
private fun WhyCard(question: QuizQuestion) {
    Column(
        Modifier.fillMaxWidth().clip(RoundedCornerShape(18.dp)).background(IfColors.GoldSoft).border(1.dp, IfColors.Gold, RoundedCornerShape(18.dp))
            .semantics { liveRegion = LiveRegionMode.Polite }.padding(14.dp),
    ) {
        Text(t("That's right!"), style = MaterialTheme.typography.titleMedium, color = IfColors.Emerald)
        Spacer(Modifier.height(4.dp))
        Text(question.why, style = MaterialTheme.typography.bodyLarge, color = IfColors.Ink)
        Spacer(Modifier.height(4.dp))
        Text(question.source, style = MaterialTheme.typography.bodySmall, color = IfColors.Muted)
    }
}

@Composable
internal fun QuizDone(play: QuizPlay, result: LogResult, onAgain: () -> Unit, onBack: () -> Unit) {
    Page(play.quiz, kidMode = true, onBack = onBack, button = { BigButton(t("More quizzes"), onBack) }) {
        Column(Modifier.kidPaper(), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(12.dp)) {
            Symbol(play.quiz.emoji, fontSize = 56.sp)
            Text(result.praise, style = MaterialTheme.typography.headlineSmall, color = IfColors.Emerald, textAlign = TextAlign.Center)
            if (result.starsAwarded > 0) {
                Text(starsLabel(result.starsAwarded), style = MaterialTheme.typography.displaySmall, color = IfColors.Gold)
            } else if (result.cappedBy > 0) {
                Text(t("All of today's stars are collected!"), textAlign = TextAlign.Center)
            }
            Text(
                t("{0} of {1} right first time", play.rightFirstTime, play.quiz.questions.size),
                style = MaterialTheme.typography.titleSmall,
                color = IfColors.Ink,
            )
            Text(
                t("Play again"),
                Modifier.clip(RoundedCornerShape(50)).clickable(role = Role.Button, onClick = onAgain).padding(horizontal = 20.dp, vertical = 12.dp),
                style = MaterialTheme.typography.titleSmall,
                color = IfColors.Emerald,
            )
        }
    }
}

/** For parents: what the child is asked and taught, with the answers and where they come from. */
@Composable
internal fun QuizAnswers(quiz: Quiz, onBack: () -> Unit) {
    Page(quiz, kidMode = false, onBack = onBack) {
        Column(Modifier.navigationBarsPadding(), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            Text(t("Your child plays this in kid mode. These are the answers."), style = MaterialTheme.typography.bodySmall, color = IfColors.Muted)
            IfCard {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    quiz.intro.forEach { Text(it, style = MaterialTheme.typography.bodyMedium) }
                    ReviewNote(quiz)
                }
            }
            quiz.questions.forEach { question ->
                IfCard {
                    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        Text(question.ask, style = MaterialTheme.typography.titleSmall)
                        question.solution.forEachIndexed { i, option ->
                            val mark = if (question.kind == QuizKind.ORDER) "${i + 1}" else "✓"
                            Row {
                                Symbol(mark, Modifier.width(22.dp).semantics { if (mark == "✓") contentDescription = t("Right answer") }, color = IfColors.Emerald, style = MaterialTheme.typography.labelLarge)
                                Text(question.label(option), Modifier.weight(1f), style = MaterialTheme.typography.bodyMedium, color = IfColors.Emerald)
                            }
                        }
                        Text(question.why, style = MaterialTheme.typography.bodyMedium)
                        Text(question.source, style = MaterialTheme.typography.bodySmall, color = IfColors.Muted)
                    }
                }
            }
        }
    }
}

@Composable
private fun ReviewNote(quiz: Quiz) {
    if (!quiz.reviewed) Text(t("To be reviewed by a teacher"), style = MaterialTheme.typography.bodySmall, color = IfColors.Muted)
}
