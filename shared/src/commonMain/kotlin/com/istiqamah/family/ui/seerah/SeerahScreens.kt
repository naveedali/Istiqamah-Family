package com.istiqamah.family.ui.seerah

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
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.istiqamah.family.domain.LessonProgress
import com.istiqamah.family.domain.SeerahLesson
import com.istiqamah.family.domain.SeerahStep
import com.istiqamah.family.i18n.plural
import com.istiqamah.family.i18n.t
import com.istiqamah.family.ui.components.SectionTitle
import com.istiqamah.family.ui.components.Symbol
import com.istiqamah.family.ui.quran.TopBar
import com.istiqamah.family.ui.theme.IfColors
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
                Text(t("{0} of {1} stories read", data.heardCount, data.library.lessons.size), style = MaterialTheme.typography.titleLarge, color = IfColors.Card)
                Text(
                    next?.let { t("Next: {0}", it.title) } ?: t("Every story read, MashaAllah!"),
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
                    Text(t("{0} of {1} read", data.heardIn(unit.number), lessons.size), style = MaterialTheme.typography.labelMedium, color = IfColors.Muted)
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
            .clickable(onClick = onClick).padding(10.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(Modifier.size(width = 76.dp, height = 60.dp).clip(RoundedCornerShape(12.dp))) {
            // The title says what the story is, so a screen reader skips its picture.
            StoryPictureView(StoryPictures.forLesson(lesson.id).cover, Modifier.fillMaxSize().clearAndSetSemantics {})
            Box(
                Modifier.padding(4.dp).size(22.dp).clip(CircleShape).background(IfColors.Card),
                contentAlignment = Alignment.Center,
            ) { Symbol("${lesson.order}", style = MaterialTheme.typography.labelSmall, color = IfColors.Emerald) }
        }
        Spacer(Modifier.width(12.dp))
        Column(Modifier.weight(1f)) {
            Text(lesson.title, style = MaterialTheme.typography.titleSmall)
            Text(if (isNext) t("Next story · about {0} min", lesson.readMinutes) else t("About {0} min", lesson.readMinutes), style = MaterialTheme.typography.bodySmall, color = IfColors.Muted)
        }
        Row(Modifier.padding(start = 8.dp), horizontalArrangement = Arrangement.spacedBy(4.dp)) {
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
