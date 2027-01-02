package com.istiqamah.family.ui.salah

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
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.istiqamah.family.data.SalahLearningJourney
import com.istiqamah.family.domain.SalahSection
import com.istiqamah.family.domain.SalahStep
import com.istiqamah.family.domain.SalahStepStage
import com.istiqamah.family.i18n.t
import com.istiqamah.family.ui.components.EqualGrid
import com.istiqamah.family.ui.components.LocalStarRules
import com.istiqamah.family.ui.components.Pill
import com.istiqamah.family.ui.components.Symbol
import com.istiqamah.family.ui.components.starsLabel
import com.istiqamah.family.ui.duas.ArabicStyle
import com.istiqamah.family.ui.duas.StageChip
import com.istiqamah.family.ui.kid.kidPaper
import com.istiqamah.family.ui.kid.modeBackground
import com.istiqamah.family.ui.pin.PinDialog
import com.istiqamah.family.ui.quran.TopBar
import com.istiqamah.family.ui.theme.IfColors
import org.koin.compose.viewmodel.koinViewModel
import org.koin.core.parameter.parametersOf

/** Wudu, adhan, positions and words, step by step. In kid mode this is read-only; a parent records progress behind the PIN. */
@Composable
fun SalahLearningScreen(
    childId: Long,
    kidMode: Boolean,
    verifyPin: suspend (String) -> Boolean,
    onBack: () -> Unit,
    viewModel: SalahLearningViewModel = koinViewModel(key = "salah-learning-$childId") { parametersOf(childId) },
) {
    val journey by viewModel.journey.collectAsStateWithLifecycle()
    var pending by remember { mutableStateOf<(() -> Unit)?>(null) }
    var confirmKnown by remember { mutableStateOf<SalahSection?>(null) }
    val data = journey ?: return

    SalahLearningContent(
        data = data,
        kidMode = kidMode,
        onBack = onBack,
        onStage = { id, stage -> pending = { viewModel.setStage(id, stage) } },
        onAlreadyKnown = { confirmKnown = it },
    )

    if (kidMode) return
    confirmKnown?.let { section ->
        AlertDialog(
            onDismissRequest = { confirmKnown = null },
            containerColor = IfColors.Cream,
            title = { Text(t("{0} already knows this?", data.childName), style = MaterialTheme.typography.titleLarge) },
            text = { Text(t("Every step in \"{0}\" will be marked as learnt. This gives no stars.", section.title)) },
            confirmButton = {
                TextButton(onClick = {
                    confirmKnown = null
                    pending = { viewModel.markAlreadyKnown(section.id) }
                }) { Text(t("Mark all"), color = IfColors.Emerald) }
            },
            dismissButton = { TextButton(onClick = { confirmKnown = null }) { Text(t("Cancel"), color = IfColors.Muted) } },
        )
    }
    pending?.let { action ->
        PinDialog(
            action = t("update {0}'s prayer steps", data.childName),
            verify = verifyPin,
            onUnlocked = {
                pending = null
                action()
            },
            onDismiss = { pending = null },
        )
    }
}

@Composable
internal fun SalahLearningContent(
    data: SalahLearningJourney,
    kidMode: Boolean,
    onBack: () -> Unit,
    onStage: (String, SalahStepStage?) -> Unit,
    onAlreadyKnown: (SalahSection) -> Unit,
    initialSection: Int = 0,
    initiallyOpen: String? = null,
) {
    var index by rememberSaveable { mutableStateOf(initialSection) }
    var open by rememberSaveable { mutableStateOf(initiallyOpen) }
    val section = data.sections.getOrNull(index) ?: return
    LazyColumn(Modifier.fillMaxSize().modeBackground(kidMode), verticalArrangement = Arrangement.spacedBy(10.dp)) {
        item { TopBar(title = if (kidMode) t("Little Lanterns") else data.childName, subtitle = t("Learn to pray"), onBack = onBack) }
        item {
            Text(
                t("{0} of {1} steps learnt", data.learnt, data.total),
                Modifier.padding(horizontal = 20.dp),
                style = MaterialTheme.typography.titleSmall,
                color = IfColors.Emerald,
            )
        }
        item {
            EqualGrid(columns = data.sections.size, Modifier.padding(horizontal = 16.dp)) {
                data.sections.forEachIndexed { i, s ->
                    SectionTab(s, learnt = data.learntIn(s), isSelected = i == index) {
                        index = i
                        open = null
                    }
                }
            }
        }
        item {
            Column(if (kidMode) Modifier.padding(horizontal = 16.dp).kidPaper() else Modifier.padding(horizontal = 20.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Text(section.intro, style = MaterialTheme.typography.bodyMedium, color = IfColors.Ink)
                if (!kidMode) {
                    Text(
                        t("Schools of fiqh differ on some details. Steps with ⚖️ say where, so you can teach the way your family follows."),
                        style = MaterialTheme.typography.bodySmall,
                        color = IfColors.Muted,
                    )
                }
            }
        }
        itemsIndexed(section.steps, key = { _, step -> step.id }) { i, step ->
            StepCard(
                number = i + 1,
                step = step,
                stage = data.stages[step.id],
                open = open == step.id,
                kidMode = kidMode,
                onToggle = { open = if (open == step.id) null else step.id },
                onStage = { onStage(step.id, it) },
            )
        }
        if (!kidMode && data.learntIn(section) < section.steps.size) {
            item {
                TextButton(onClick = { onAlreadyKnown(section) }, Modifier.padding(horizontal = 8.dp)) {
                    Text(t("{0} already knows all of this", data.childName), color = IfColors.Muted)
                }
            }
        }
        item { Spacer(Modifier.navigationBarsPadding().height(16.dp)) }
    }
}

@Composable
private fun SectionTab(section: SalahSection, learnt: Int, isSelected: Boolean, onClick: () -> Unit) {
    val ink = if (isSelected) IfColors.Card else IfColors.Ink
    Column(
        Modifier.clip(RoundedCornerShape(16.dp)).background(if (isSelected) IfColors.Emerald else IfColors.Chip)
            .clickable(onClick = onClick)
            .semantics {
                role = Role.Tab
                selected = isSelected
            }
            .padding(vertical = 10.dp, horizontal = 4.dp),
        verticalArrangement = Arrangement.Center,
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Text(section.emoji, style = MaterialTheme.typography.titleMedium)
        Text(section.title, style = MaterialTheme.typography.labelMedium, color = ink, textAlign = TextAlign.Center, maxLines = 1)
        Text(
            if (learnt == section.steps.size) t("Done ✓") else t("{0} of {1}", learnt, section.steps.size),
            style = MaterialTheme.typography.labelSmall,
            color = if (isSelected) IfColors.Gold else IfColors.Muted,
        )
    }
}

@Composable
private fun StepCard(
    number: Int,
    step: SalahStep,
    stage: SalahStepStage?,
    open: Boolean,
    kidMode: Boolean,
    onToggle: () -> Unit,
    onStage: (SalahStepStage?) -> Unit,
) {
    Column(
        Modifier.padding(horizontal = 16.dp).fillMaxWidth().clip(RoundedCornerShape(18.dp)).background(IfColors.Card)
            .clickable(onClick = onToggle).padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Box(Modifier.size(36.dp), contentAlignment = Alignment.Center) {
                val pose = step.pose
                if (pose != null) PoseFigure(pose, Modifier.size(36.dp)) else Symbol(step.emoji.orEmpty(), style = MaterialTheme.typography.titleLarge)
            }
            Spacer(Modifier.width(12.dp))
            Text(
                "$number. ${step.title}" + if (!kidMode && step.note != null) " ⚖️" else "",
                Modifier.weight(1f),
                style = MaterialTheme.typography.titleMedium,
                color = IfColors.Ink,
            )
            when (stage) {
                SalahStepStage.LEARNT -> Pill(t("Learnt ✓"), IfColors.Mint, IfColors.Emerald)
                SalahStepStage.LEARNING -> Pill(t("Learning"), IfColors.GoldSoft, IfColors.Emerald)
                null -> Unit
            }
        }
        if (open) StepDetails(step, stage, kidMode, onStage)
    }
}

@Composable
private fun StepDetails(step: SalahStep, stage: SalahStepStage?, kidMode: Boolean, onStage: (SalahStepStage?) -> Unit) {
    step.pose?.let { pose ->
        Box(Modifier.fillMaxWidth(), contentAlignment = Alignment.Center) { PoseFigure(pose, Modifier.size(150.dp)) }
    }
    Text(step.how, style = MaterialTheme.typography.bodyLarge, color = IfColors.Ink)
    step.arabic?.let { Text(it, Modifier.fillMaxWidth(), style = ArabicStyle) }
    step.transliteration?.let { Text(it, style = MaterialTheme.typography.titleSmall, color = IfColors.Emerald) }
    step.meaning?.let { Text(it, style = MaterialTheme.typography.bodyMedium, color = IfColors.Ink) }
    step.times?.let { Pill(it, IfColors.GoldSoft, IfColors.Emerald) }
    step.note?.let { note ->
        Text(
            if (kidMode) t("Families can do this a little differently. Ask Baba or Mama how yours does it.") else "⚖️ $note",
            Modifier.fillMaxWidth().clip(RoundedCornerShape(12.dp)).background(IfColors.Cream).padding(12.dp),
            style = MaterialTheme.typography.bodySmall,
            color = IfColors.Ink,
        )
    }
    if (kidMode) return
    step.source?.let { Text(t("Source: {0}", it), style = MaterialTheme.typography.bodySmall, color = IfColors.Muted) }
    if (!step.reviewed) Text(t("Not yet checked by a teacher"), style = MaterialTheme.typography.bodySmall, color = IfColors.Muted)
    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        StageChip(t("Not started"), stage == null) { onStage(null) }
        StageChip(t("Learning"), stage == SalahStepStage.LEARNING) { onStage(SalahStepStage.LEARNING) }
        StageChip(t("Learnt {0}", starsLabel(LocalStarRules.current.salahStepLearnt)).trim(), stage == SalahStepStage.LEARNT) { onStage(SalahStepStage.LEARNT) }
    }
}
