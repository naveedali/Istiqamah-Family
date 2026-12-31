package com.istiqamah.family.ui.settings

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.istiqamah.family.i18n.AppLanguage
import com.istiqamah.family.i18n.Language
import com.istiqamah.family.i18n.t
import com.istiqamah.family.ui.setup.IfChip
import com.istiqamah.family.ui.theme.IfColors

/** One chip per language, each in its own name so anyone can find theirs. Used in setup and in Settings. */
@Composable
internal fun LanguageChips(onChoose: (Language) -> Unit, modifier: Modifier = Modifier) {
    Row(modifier, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        Language.entries.forEach { language ->
            IfChip(language.nativeName, language == AppLanguage.current) { onChoose(language) }
        }
    }
}

/** The app changes as soon as a language is picked, so the parent sees it before closing. */
@Composable
internal fun LanguageDialog(onChoose: (Language) -> Unit, onDismiss: () -> Unit) {
    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = IfColors.Cream,
        title = { Text(t("Language"), style = MaterialTheme.typography.titleLarge) },
        text = { LanguageChips(onChoose) },
        confirmButton = { TextButton(onClick = onDismiss) { Text(t("Close"), color = IfColors.Emerald) } },
    )
}
