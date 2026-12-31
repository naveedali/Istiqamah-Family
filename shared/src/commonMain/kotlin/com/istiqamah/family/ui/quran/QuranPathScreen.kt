package com.istiqamah.family.ui.quran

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
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.istiqamah.family.data.QuranJourney
import com.istiqamah.family.domain.QuranRules
import com.istiqamah.family.domain.RangeProposal
import com.istiqamah.family.domain.Surahs
import com.istiqamah.family.i18n.t
import com.istiqamah.family.ui.components.Pill
import com.istiqamah.family.ui.components.Symbol
import com.istiqamah.family.ui.theme.IfColors
import kotlinx.coroutines.delay
import org.koin.compose.viewmodel.koinViewModel
import org.koin.core.parameter.parametersOf

/** The order a child will learn surahs in. Moving one up or down is all the editing needed. */
@Composable
fun QuranPathScreen(
    childId: Long,
    onBack: () -> Unit,
    viewModel: QuranViewModel = koinViewModel(key = "quran-path-$childId") { parametersOf(childId) },
) {
    val journey by viewModel.journey.collectAsStateWithLifecycle()
    val message by viewModel.message.collectAsStateWithLifecycle()
    var proposal by remember { mutableStateOf<RangeProposal?>(null) }
    val data = journey ?: return

    Box(Modifier.fillMaxSize().background(IfColors.Cream)) {
        LazyColumn(Modifier.fillMaxSize(), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            item {
                TopBar(
                    title = t("{0} · Hifz", data.child.name),
                    subtitle = t("Hifz path"),
                    onBack = onBack,
                    action = {
                        if (!data.isDefaultPath) TextButton(onClick = viewModel::resetPath) { Text(t("Reset"), color = IfColors.Emerald) }
                    },
                )
            }
            item {
                Column(Modifier.padding(horizontal = 16.dp)) {
                    data.nextProposal?.let { NextRangeCard(it, onStart = { proposal = it }) }
                    Spacer(Modifier.height(8.dp))
                    Text(
                        t("Surahs are learnt from the top. Started surahs keep their place in the journey."),
                        style = MaterialTheme.typography.bodySmall,
                        color = IfColors.Muted,
                    )
                }
            }
            itemsIndexed(data.plan.hifzPath, key = { _, surah -> surah }) { index, surah ->
                PathRow(
                    index = index,
                    surah = surah,
                    status = status(data, surah),
                    canMoveUp = index > 0,
                    canMoveDown = index < data.plan.hifzPath.lastIndex,
                    onMove = { by -> viewModel.move(index, by) },
                )
            }
            item { Spacer(Modifier.navigationBarsPadding().height(16.dp)) }
        }
        message?.let { text ->
            LaunchedEffect(text) {
                delay(2_500)
                viewModel.clearMessage()
            }
            Toast(text, Modifier.align(Alignment.BottomCenter))
        }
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

private enum class PathStatus { MEMORISED, STARTED, NOT_STARTED }

private fun status(data: QuranJourney, surah: Int): PathStatus {
    val rules = data.ranges.map { it.toRule() }
    return when {
        QuranRules.isSurahMemorised(surah, rules) -> PathStatus.MEMORISED
        data.ranges.any { it.surah == surah } -> PathStatus.STARTED
        else -> PathStatus.NOT_STARTED
    }
}

@Composable
private fun PathRow(index: Int, surah: Int, status: PathStatus, canMoveUp: Boolean, canMoveDown: Boolean, onMove: (Int) -> Unit) {
    val s = Surahs.get(surah)
    Row(
        Modifier.padding(horizontal = 16.dp).fillMaxWidth().clip(RoundedCornerShape(16.dp)).background(IfColors.Card)
            .padding(horizontal = 14.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text("${index + 1}", Modifier.width(28.dp), style = MaterialTheme.typography.labelLarge, color = IfColors.Muted)
        Column(Modifier.weight(1f)) {
            Text(s.name, style = MaterialTheme.typography.titleSmall)
            Text(t("Surah {0} · {1} ayahs", s.number, s.ayahCount), style = MaterialTheme.typography.bodySmall, color = IfColors.Muted)
        }
        when (status) {
            PathStatus.MEMORISED -> Pill(t("Memorised"), IfColors.Mint, IfColors.Emerald)
            PathStatus.STARTED -> Pill(t("Started"), IfColors.GoldSoft, IfColors.Emerald)
            PathStatus.NOT_STARTED -> {}
        }
        Spacer(Modifier.width(8.dp))
        MoveButton("▲", t("Move {0} up", s.name), canMoveUp) { onMove(-1) }
        Spacer(Modifier.width(4.dp))
        MoveButton("▼", t("Move {0} down", s.name), canMoveDown) { onMove(1) }
    }
}

@Composable
private fun MoveButton(symbol: String, description: String, enabled: Boolean, onClick: () -> Unit) {
    Box(
        Modifier.size(34.dp).clip(CircleShape).background(if (enabled) IfColors.Chip else IfColors.Chip.copy(alpha = 0.4f))
            .clickable(enabled = enabled, onClick = onClick).semantics { contentDescription = description },
        contentAlignment = Alignment.Center,
    ) { Symbol(symbol, style = MaterialTheme.typography.labelMedium, color = if (enabled) IfColors.Emerald else IfColors.Muted) }
}
