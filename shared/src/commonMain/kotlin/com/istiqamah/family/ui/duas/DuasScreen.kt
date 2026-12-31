package com.istiqamah.family.ui.duas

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
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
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
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.intl.LocaleList
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.istiqamah.family.data.DuaJourney
import com.istiqamah.family.domain.Dua
import com.istiqamah.family.domain.DuaStage
import com.istiqamah.family.i18n.t
import com.istiqamah.family.ui.components.LocalStarRules
import com.istiqamah.family.ui.components.Pill
import com.istiqamah.family.ui.components.Symbol
import com.istiqamah.family.ui.components.starsLabel
import com.istiqamah.family.ui.kid.modeBackground
import com.istiqamah.family.ui.pin.PinDialog
import com.istiqamah.family.ui.quran.TopBar
import com.istiqamah.family.ui.theme.IfColors
import org.koin.compose.viewmodel.koinViewModel
import org.koin.core.parameter.parametersOf

/** Everyday duas to read together. In kid mode this is read-only; a parent records progress behind the PIN. */
@Composable
fun DuasScreen(
    childId: Long,
    kidMode: Boolean,
    verifyPin: suspend (String) -> Boolean,
    onBack: () -> Unit,
    viewModel: DuasViewModel = koinViewModel(key = "duas-$childId") { parametersOf(childId) },
) {
    val journey by viewModel.journey.collectAsStateWithLifecycle()
    var pending by remember { mutableStateOf<Pair<String, DuaStage?>?>(null) }
    val data = journey ?: return

    DuasContent(data, kidMode, onBack, onStage = { id, stage -> pending = id to stage })

    if (!kidMode) {
        pending?.let { (id, stage) ->
            PinDialog(
                action = t("update {0}'s duas", data.childName),
                verify = verifyPin,
                onUnlocked = {
                    pending = null
                    viewModel.setStage(id, stage)
                },
                onDismiss = { pending = null },
            )
        }
    }
}

@Composable
internal fun DuasContent(
    data: DuaJourney,
    kidMode: Boolean,
    onBack: () -> Unit,
    onStage: (String, DuaStage?) -> Unit,
    initiallyOpen: String? = null,
) {
    var open by rememberSaveable { mutableStateOf(initiallyOpen) }
    LazyColumn(Modifier.fillMaxSize().modeBackground(kidMode), verticalArrangement = Arrangement.spacedBy(10.dp)) {
        item { TopBar(title = if (kidMode) t("Little Lanterns") else data.childName, subtitle = if (kidMode) t("My duas") else t("Duas"), onBack = onBack) }
        item {
            Text(
                t("{0} of {1} memorised", data.memorised, data.duas.size),
                Modifier.padding(horizontal = 20.dp),
                style = MaterialTheme.typography.titleSmall,
                color = IfColors.Emerald,
            )
        }
        items(data.duas, key = { it.id }) { dua ->
            DuaCard(
                dua = dua,
                stage = data.stages[dua.id],
                open = open == dua.id,
                kidMode = kidMode,
                onToggle = { open = if (open == dua.id) null else dua.id },
                onStage = { onStage(dua.id, it) },
            )
        }
        item { Spacer(Modifier.navigationBarsPadding().height(16.dp)) }
    }
}

@Composable
private fun DuaCard(dua: Dua, stage: DuaStage?, open: Boolean, kidMode: Boolean, onToggle: () -> Unit, onStage: (DuaStage?) -> Unit) {
    Column(
        Modifier.padding(horizontal = 16.dp).fillMaxWidth().clip(RoundedCornerShape(18.dp)).background(IfColors.Card)
            .clickable(onClick = onToggle).padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Symbol(dua.emoji, style = MaterialTheme.typography.titleLarge)
            Spacer(Modifier.width(12.dp))
            Text(dua.title, Modifier.weight(1f), style = MaterialTheme.typography.titleMedium, color = IfColors.Ink)
            when (stage) {
                DuaStage.MEMORISED -> Pill(t("Memorised ✓"), IfColors.Mint, IfColors.Emerald)
                DuaStage.LEARNING -> Pill(t("Learning"), IfColors.GoldSoft, IfColors.Emerald)
                null -> Unit
            }
        }
        if (open) {
            Text(dua.arabic, Modifier.fillMaxWidth(), style = ArabicStyle)
            dua.transliteration?.let { Text(it, style = MaterialTheme.typography.titleSmall, color = IfColors.Emerald) }
            Text(dua.meaning, style = MaterialTheme.typography.bodyLarge, color = IfColors.Ink)
            if (!kidMode) {
                Text(t("Source: {0}", dua.source), style = MaterialTheme.typography.bodySmall, color = IfColors.Muted)
                if (!dua.reviewed) {
                    Text(t("Not yet checked by a teacher"), style = MaterialTheme.typography.bodySmall, color = IfColors.Muted)
                }
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    StageChip(t("Not started"), stage == null) { onStage(null) }
                    StageChip(t("Learning"), stage == DuaStage.LEARNING) { onStage(DuaStage.LEARNING) }
                    StageChip(t("Memorised {0}", starsLabel(LocalStarRules.current.duaMemorised)).trim(), stage == DuaStage.MEMORISED) { onStage(DuaStage.MEMORISED) }
                }
            }
        }
    }
}

@Composable
internal fun StageChip(label: String, isSelected: Boolean, onClick: () -> Unit) {
    Text(
        label,
        Modifier.clip(RoundedCornerShape(50)).background(if (isSelected) IfColors.Emerald else IfColors.Chip)
            .clickable(enabled = !isSelected, onClick = onClick)
            .semantics {
                role = Role.RadioButton
                selected = isSelected
            }
            .padding(horizontal = 12.dp, vertical = 9.dp),
        style = MaterialTheme.typography.labelMedium,
        color = if (isSelected) IfColors.Card else IfColors.Ink,
    )
}

/** Nunito has no Arabic letters, so Arabic uses the phone's own font. Tall lines leave room for the vowel marks. */
internal val ArabicStyle = TextStyle(
    fontFamily = FontFamily.Default,
    fontSize = 30.sp,
    lineHeight = 54.sp,
    textAlign = TextAlign.Right,
    textDirection = TextDirection.Rtl,
    localeList = LocaleList("ar"),
    color = IfColors.Ink,
)
