package com.istiqamah.family.ui.reminders

import androidx.compose.foundation.background
import androidx.compose.foundation.border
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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.istiqamah.family.domain.Prayer
import com.istiqamah.family.domain.ReminderSettings
import com.istiqamah.family.domain.TipFrequency
import com.istiqamah.family.domain.TipTime
import com.istiqamah.family.i18n.t
import com.istiqamah.family.ui.components.IfCard
import com.istiqamah.family.ui.pin.PinDialog
import com.istiqamah.family.ui.quran.TopBar
import com.istiqamah.family.ui.theme.IfColors
import org.koin.compose.viewmodel.koinViewModel

/** Parent settings for prayer reminders and tips. Changes go through the parent unlock. */
@Composable
fun ReminderSettingsScreen(
    verifyPin: suspend (String) -> Boolean,
    onBack: () -> Unit,
    viewModel: ReminderSettingsViewModel = koinViewModel(),
) {
    val settings by viewModel.settings.collectAsStateWithLifecycle()
    val next by viewModel.next.collectAsStateWithLifecycle()
    val permission = rememberReminderPermission()
    var pending by remember { mutableStateOf<ReminderSettings?>(null) }
    val change: (ReminderSettings) -> Unit = { pending = it }

    Column(Modifier.fillMaxSize().background(IfColors.Cream).verticalScroll(rememberScrollState())) {
        TopBar(title = t("Settings"), subtitle = t("Reminders"), onBack = onBack)
        Column(Modifier.padding(horizontal = 16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            Text(
                t("A gentle reminder at each prayer time, naming the children to check in with."),
                style = MaterialTheme.typography.bodyMedium,
                color = IfColors.Muted,
            )
            PermissionCard(permission)
            IfCard {
                Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Text(
                        if (settings.enabled) next ?: t("No reminders planned: no child has these prayers as a target.") else t("Reminders are off."),
                        style = MaterialTheme.typography.titleSmall,
                        color = IfColors.Emerald,
                    )
                    if (settings.enabled && next != null) {
                        Text(t("Example: “Asr is in. Check in with …”"), style = MaterialTheme.typography.bodySmall, color = IfColors.Muted)
                    }
                }
            }
            IfCard {
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    ToggleRow(t("Remind me at prayer times"), settings.enabled, bold = true) { change(settings.copy(enabled = it)) }
                    Column(Modifier.alpha(if (settings.enabled) 1f else 0.4f)) {
                        Prayer.entries.forEach { prayer ->
                            ToggleRow(prayer.displayName, prayer in settings.prayers, enabled = settings.enabled) { on ->
                                change(settings.copy(prayers = if (on) settings.prayers + prayer else settings.prayers - prayer))
                            }
                        }
                    }
                }
            }
            IfCard {
                Column(Modifier.alpha(if (settings.enabled) 1f else 0.4f), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text(t("When"), style = MaterialTheme.typography.labelLarge, color = IfColors.Emerald)
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        ReminderSettings.DELAYS.forEach { minutes ->
                            DelayChip(
                                label = if (minutes == 0) t("At the adhan") else t("{0} min after", minutes),
                                selected = settings.delayMinutes == minutes,
                                enabled = settings.enabled,
                                modifier = Modifier.weight(1f),
                            ) { change(settings.copy(delayMinutes = minutes)) }
                        }
                    }
                }
            }
            IfCard {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text(t("Tips for you"), style = MaterialTheme.typography.titleSmall, color = IfColors.Emerald)
                    Text(
                        t("A short, kind idea for motivating your children. Tips never mention a child by name."),
                        style = MaterialTheme.typography.bodySmall,
                        color = IfColors.Muted,
                    )
                    TipFrequency.entries.chunked(2).forEach { pair ->
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            pair.forEach { f ->
                                DelayChip(f.label, settings.tips == f, enabled = true, Modifier.weight(1f)) { change(settings.copy(tips = f)) }
                            }
                        }
                    }
                    val tipsOn = settings.tips != TipFrequency.OFF
                    Row(Modifier.alpha(if (tipsOn) 1f else 0.4f), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        TipTime.entries.forEach { time ->
                            DelayChip(time.label, settings.tipTime == time, enabled = tipsOn, Modifier.weight(1f)) { change(settings.copy(tipTime = time)) }
                        }
                    }
                }
            }
            Spacer(Modifier.navigationBarsPadding().height(16.dp))
        }
    }

    pending?.let { wanted ->
        PinDialog(
            action = t("change reminders"),
            verify = verifyPin,
            onUnlocked = {
                viewModel.update(wanted)
                pending = null
            },
            onDismiss = { pending = null },
        )
    }
}

@Composable
private fun PermissionCard(permission: ReminderPermission) {
    when (permission.permitted) {
        null -> Unit
        true -> Text(t("✓ Notifications are allowed on this phone"), style = MaterialTheme.typography.bodySmall, color = IfColors.Emerald)
        false -> Row(
            Modifier.fillMaxWidth().clip(RoundedCornerShape(16.dp)).background(IfColors.GoldSoft).padding(14.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Column(Modifier.weight(1f)) {
                Text(t("Notifications are off"), style = MaterialTheme.typography.titleSmall, color = IfColors.Ink)
                Text(t("Reminders can't show until this phone allows them."), style = MaterialTheme.typography.bodySmall, color = IfColors.Muted)
            }
            Text(
                t("Turn on"),
                Modifier.clip(RoundedCornerShape(50)).background(IfColors.Emerald).clickable(onClick = permission.ask)
                    .padding(horizontal = 14.dp, vertical = 8.dp),
                color = IfColors.Card,
                style = MaterialTheme.typography.labelLarge,
            )
        }
    }
}

@Composable
private fun ToggleRow(label: String, checked: Boolean, enabled: Boolean = true, bold: Boolean = false, onChange: (Boolean) -> Unit) {
    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
        Text(
            label,
            Modifier.weight(1f),
            style = if (bold) MaterialTheme.typography.titleSmall else MaterialTheme.typography.bodyMedium,
            color = IfColors.Ink,
        )
        Switch(
            checked = checked,
            onCheckedChange = onChange,
            enabled = enabled,
            colors = SwitchDefaults.colors(checkedTrackColor = IfColors.Emerald, checkedThumbColor = IfColors.Card),
        )
    }
}

@Composable
private fun DelayChip(label: String, selected: Boolean, enabled: Boolean, modifier: Modifier, onClick: () -> Unit) {
    Text(
        label,
        modifier
            .clip(RoundedCornerShape(12.dp))
            .background(if (selected) IfColors.GoldSoft else IfColors.Card)
            .border(1.5.dp, if (selected) IfColors.Gold else IfColors.Line, RoundedCornerShape(12.dp))
            .clickable(enabled = enabled && !selected, onClick = onClick)
            .semantics {
                role = Role.RadioButton
                this.selected = selected
            }
            .padding(vertical = 12.dp, horizontal = 6.dp),
        textAlign = TextAlign.Center,
        style = MaterialTheme.typography.labelLarge,
        color = IfColors.Ink,
    )
}
