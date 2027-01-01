package com.istiqamah.family.ui.coaching

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.istiqamah.family.data.CoachingRepository
import com.istiqamah.family.domain.CoachingLesson
import com.istiqamah.family.i18n.t
import com.istiqamah.family.ui.components.IfCard
import com.istiqamah.family.ui.components.Symbol
import com.istiqamah.family.ui.quran.TopBar
import com.istiqamah.family.ui.setup.PrimaryButton
import com.istiqamah.family.ui.theme.IfColors
import org.koin.compose.koinInject

/** The parent lessons, one per row. Nothing here is private, so it needs no PIN. */
@Composable
fun CoachingScreen(onOpenLesson: (Int) -> Unit, onBack: () -> Unit, repository: CoachingRepository = koinInject()) {
    val lessons by repository.lessons.collectAsStateWithLifecycle(emptyList())
    val progress by repository.progress.collectAsStateWithLifecycle()
    Column(Modifier.fillMaxSize().background(IfColors.Cream).verticalScroll(rememberScrollState())) {
        TopBar(title = t("For parents"), subtitle = t("Be their friend"), onBack = onBack)
        Column(Modifier.padding(horizontal = 16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Text(
                t("Children keep going when it feels warm. Each lesson takes about a minute and gives you words to try today."),
                style = MaterialTheme.typography.bodyMedium,
                color = IfColors.Muted,
            )
            if (lessons.isNotEmpty()) {
                Text(
                    t("{0} of {1} lessons read", lessons.count { it.id in progress.read }, lessons.size),
                    style = MaterialTheme.typography.titleSmall,
                    color = IfColors.Emerald,
                )
            }
            lessons.forEach { lesson -> LessonRow(lesson, read = lesson.id in progress.read) { onOpenLesson(lesson.id) } }
            Spacer(Modifier.navigationBarsPadding().height(16.dp))
        }
    }
}

@Composable
private fun LessonRow(lesson: CoachingLesson, read: Boolean, onClick: () -> Unit) {
    Row(
        Modifier.fillMaxWidth().clip(RoundedCornerShape(18.dp)).background(if (read) IfColors.Mint else IfColors.Card)
            .clickable(onClick = onClick).padding(14.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Symbol(lesson.emoji, style = MaterialTheme.typography.titleLarge)
        Spacer(Modifier.width(12.dp))
        Text(lesson.title, Modifier.weight(1f), style = MaterialTheme.typography.titleSmall, color = IfColors.Ink)
        Symbol(
            if (read) "✓" else "›",
            if (read) Modifier.semantics { contentDescription = t("Read") } else Modifier,
            style = MaterialTheme.typography.titleLarge,
            color = IfColors.Emerald,
        )
    }
}

@Composable
fun CoachingLessonScreen(lessonId: Int, onBack: () -> Unit, repository: CoachingRepository = koinInject()) {
    val lessons by repository.lessons.collectAsStateWithLifecycle(emptyList())
    Column(Modifier.fillMaxSize().background(IfColors.Cream).verticalScroll(rememberScrollState())) {
        TopBar(title = t("Be their friend"), subtitle = lessons.firstOrNull { it.id == lessonId }?.title.orEmpty(), onBack = onBack)
        lessons.firstOrNull { it.id == lessonId }?.let { lesson ->
            Column(Modifier.padding(horizontal = 16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Text(lesson.idea, style = MaterialTheme.typography.bodyLarge, color = IfColors.Ink)
                WordSwap(lesson.insteadOf, lesson.trySaying)
                Part(t("Try this today"), lesson.today, IfColors.GoldSoft)
                lesson.teaching?.let { Part(t("From our deen"), it, IfColors.Card, lesson.note, lesson.source) }
                PrimaryButton(t("I'll try this")) {
                    repository.markRead(lesson.id)
                    onBack()
                }
                Spacer(Modifier.navigationBarsPadding().height(16.dp))
            }
        }
    }
}

/** What to say, under what it replaces. Also used on the first-run pages. */
@Composable
internal fun WordSwap(insteadOf: String, trySaying: String) {
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Part(t("Instead of"), t("“{0}”", insteadOf), IfColors.Chip, muted = true)
        Part(t("Try saying"), t("“{0}”", trySaying), IfColors.Mint)
    }
}

@Composable
private fun Part(label: String, text: String, background: Color, note: String? = null, source: String? = null, muted: Boolean = false) {
    Column(
        Modifier.fillMaxWidth().clip(RoundedCornerShape(18.dp)).background(background).padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(4.dp),
    ) {
        Text(label, style = MaterialTheme.typography.labelLarge, color = if (muted) IfColors.Muted else IfColors.Emerald)
        Text(text, style = MaterialTheme.typography.bodyLarge, color = if (muted) IfColors.Muted else IfColors.Ink)
        note?.let { Text(it, style = MaterialTheme.typography.bodySmall, color = IfColors.Muted) }
        source?.let { Text(it, style = MaterialTheme.typography.labelMedium, color = IfColors.Muted) }
    }
}

/** Today's lesson on the dashboard. */
@Composable
fun CoachingCard(lesson: CoachingLesson, onOpen: () -> Unit, onLater: () -> Unit) {
    IfCard(Modifier.padding(horizontal = 16.dp)) {
        Column {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Symbol(lesson.emoji, style = MaterialTheme.typography.titleLarge)
                Spacer(Modifier.width(12.dp))
                Column(Modifier.weight(1f)) {
                    Text(t("For you · one minute"), style = MaterialTheme.typography.labelMedium, color = IfColors.Muted)
                    Text(lesson.title, style = MaterialTheme.typography.titleSmall, color = IfColors.Ink)
                }
            }
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
                TextButton(onClick = onLater) { Text(t("Not now"), color = IfColors.Muted) }
                TextButton(onClick = onOpen) { Text(t("Read"), color = IfColors.Emerald) }
            }
        }
    }
}

/** After a parent marks a prayer missed: kind words for the conversation that comes next. */
@Composable
fun MissedPrayerDialog(words: String, onRead: () -> Unit, onClose: () -> Unit) {
    AlertDialog(
        onDismissRequest = onClose,
        containerColor = IfColors.Cream,
        title = { Text(t("One missed prayer isn't a failure"), style = MaterialTheme.typography.titleLarge) },
        text = { Part(t("Try saying"), t("“{0}”", words), IfColors.Mint) },
        confirmButton = { TextButton(onClick = onClose) { Text(t("I'll try this"), color = IfColors.Emerald) } },
        dismissButton = { TextButton(onClick = onRead) { Text(t("Read more"), color = IfColors.Muted) } },
    )
}
