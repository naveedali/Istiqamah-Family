package com.istiqamah.family.ui.setup

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.RadioButton
import androidx.compose.material3.RadioButtonDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.dp
import com.istiqamah.family.domain.AsrTime
import com.istiqamah.family.i18n.t
import com.istiqamah.family.ui.format.formatTime
import com.istiqamah.family.ui.theme.IfColors
import kotlinx.datetime.LocalTime

/** One card per choice, with [today]'s time so parents can compare it with their masjid. */
@Composable
internal fun AsrTimeChoices(selected: AsrTime?, today: Map<AsrTime, LocalTime>, onChoose: (AsrTime) -> Unit) {
    Column(Modifier.selectableGroup(), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        AsrTime.entries.forEach { choice ->
            val chosen = choice == selected
            val shape = RoundedCornerShape(18.dp)
            Row(
                Modifier.fillMaxWidth().clip(shape).background(IfColors.Card)
                    .border(BorderStroke(2.dp, if (chosen) IfColors.Emerald else IfColors.Chip), shape)
                    .selectable(chosen, role = Role.RadioButton, onClick = { onChoose(choice) }).padding(14.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                RadioButton(chosen, onClick = null, colors = RadioButtonDefaults.colors(selectedColor = IfColors.Emerald))
                Spacer(Modifier.width(12.dp))
                Column(Modifier.weight(1f)) {
                    Text(choice.label, style = MaterialTheme.typography.titleSmall, color = IfColors.Ink)
                    Text(choice.explanation, style = MaterialTheme.typography.bodySmall, color = IfColors.Muted)
                    today[choice]?.let {
                        Text(t("Asr today: {0}", formatTime(it)), style = MaterialTheme.typography.titleSmall, color = IfColors.Emerald)
                    }
                }
            }
        }
    }
}

@Composable
internal fun AsrStep(selected: AsrTime, today: Map<AsrTime, LocalTime>, onChoose: (AsrTime) -> Unit, onNext: () -> Unit) {
    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(horizontal = 20.dp)) {
        Text(t("Which Asr time does your family follow?"), style = MaterialTheme.typography.headlineSmall, color = IfColors.Ink)
        Text(
            t("The schools of fiqh start Asr at different times. If you aren't sure, ask at your masjid. You can change this later in Settings."),
            style = MaterialTheme.typography.bodyMedium,
            color = IfColors.Muted,
            modifier = Modifier.padding(top = 4.dp, bottom = 12.dp),
        )
        AsrTimeChoices(selected, today, onChoose)
        Spacer(Modifier.height(20.dp))
        PrimaryButton(t("Next"), onClick = onNext)
        Spacer(Modifier.height(24.dp))
    }
}

/** From Settings. Picking the other time calls [onChoose], which asks for the PIN. */
@Composable
internal fun AsrTimeDialog(selected: AsrTime?, today: Map<AsrTime, LocalTime>, onChoose: (AsrTime) -> Unit, onDismiss: () -> Unit) {
    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = IfColors.Cream,
        title = { Text(t("Asr time"), style = MaterialTheme.typography.titleLarge) },
        text = { Column(Modifier.verticalScroll(rememberScrollState())) { AsrTimeChoices(selected, today, onChoose) } },
        confirmButton = { TextButton(onClick = onDismiss) { Text(t("Close"), color = IfColors.Emerald) } },
    )
}
