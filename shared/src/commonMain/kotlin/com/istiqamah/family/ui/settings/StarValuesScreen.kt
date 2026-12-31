package com.istiqamah.family.ui.settings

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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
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
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.istiqamah.family.domain.StarRules
import com.istiqamah.family.domain.StarValue
import com.istiqamah.family.i18n.t
import com.istiqamah.family.ui.components.IfCard
import com.istiqamah.family.ui.components.Symbol
import com.istiqamah.family.ui.pin.PinDialog
import com.istiqamah.family.ui.quran.TopBar
import com.istiqamah.family.ui.setup.PrimaryButton
import com.istiqamah.family.ui.theme.IfColors
import org.koin.compose.viewmodel.koinViewModel

@Composable
fun StarValuesScreen(
    verifyPin: suspend (String) -> Boolean,
    onBack: () -> Unit,
    viewModel: SettingsViewModel = koinViewModel(),
) {
    val rules by viewModel.starRules.collectAsStateWithLifecycle()
    var saving by remember { mutableStateOf<StarRules?>(null) }
    val current = rules ?: return

    StarValuesContent(current, onBack = onBack, onSave = { saving = it })

    saving?.let { wanted ->
        PinDialog(
            action = t("change star values"),
            verify = verifyPin,
            onUnlocked = {
                saving = null
                viewModel.changeStarRules(wanted, onBack)
            },
            onDismiss = { saving = null },
        )
    }
}

@Composable
internal fun StarValuesContent(current: StarRules, onBack: () -> Unit, onSave: (StarRules) -> Unit) {
    var draft by remember(current) { mutableStateOf(current) }
    Column(Modifier.fillMaxSize().background(IfColors.Cream).verticalScroll(rememberScrollState())) {
        TopBar(title = t("Settings"), subtitle = t("Star values"), onBack = onBack)
        Column(Modifier.padding(horizontal = 16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            Text(
                t("Changes count from now on. Stars your children already have stay as they are."),
                style = MaterialTheme.typography.bodyMedium,
                color = IfColors.Muted,
            )
            StarValue.entries.groupBy { it.group }.forEach { (group, values) ->
                IfCard {
                    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        Text(group, style = MaterialTheme.typography.labelLarge, color = IfColors.Emerald)
                        values.forEach { value ->
                            Stepper(value.label, value.of(draft), 0..StarRules.MAX_VALUE, step = 1) { draft = value.with(draft, it) }
                        }
                    }
                }
            }
            IfCard {
                Column {
                    Text(t("Daily limit"), style = MaterialTheme.typography.labelLarge, color = IfColors.Emerald)
                    Stepper(t("Most stars a child can earn in a day"), draft.dailyCap, StarRules.MIN_DAILY_CAP..StarRules.MAX_DAILY_CAP, step = 5) {
                        draft = draft.copy(dailyCap = it)
                    }
                }
            }
            PrimaryButton(t("Save star values"), enabled = draft != current, onClick = { onSave(draft) })
            TextButton(onClick = { draft = StarRules() }, enabled = draft != StarRules(), modifier = Modifier.fillMaxWidth()) {
                Text(t("Use the suggested values"), color = if (draft != StarRules()) IfColors.Emerald else IfColors.Muted)
            }
            Spacer(Modifier.navigationBarsPadding().height(16.dp))
        }
    }
}

@Composable
private fun Stepper(label: String, value: Int, range: IntRange, step: Int, onChange: (Int) -> Unit) {
    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
        Text(label, Modifier.weight(1f), style = MaterialTheme.typography.bodyMedium, color = IfColors.Ink)
        Spacer(Modifier.width(8.dp))
        RoundButton("−", t("Fewer stars: {0}", label), enabled = value > range.first) { onChange((value - step).coerceIn(range)) }
        Text(
            "$value ★",
            Modifier.width(56.dp),
            style = MaterialTheme.typography.titleSmall,
            color = IfColors.Ink,
            textAlign = TextAlign.Center,
        )
        RoundButton("+", t("More stars: {0}", label), enabled = value < range.last) { onChange((value + step).coerceIn(range)) }
    }
}

@Composable
private fun RoundButton(symbol: String, description: String, enabled: Boolean, onClick: () -> Unit) {
    Box(
        Modifier.size(44.dp).alpha(if (enabled) 1f else 0.35f).clip(CircleShape).background(IfColors.Chip)
            .clickable(enabled = enabled, onClick = onClick).semantics { contentDescription = description },
        contentAlignment = Alignment.Center,
    ) { Symbol(symbol, style = MaterialTheme.typography.titleLarge, color = IfColors.Emerald) }
}
