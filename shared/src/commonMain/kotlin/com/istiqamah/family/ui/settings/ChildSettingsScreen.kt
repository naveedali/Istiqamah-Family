package com.istiqamah.family.ui.settings

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.istiqamah.family.data.ChildDraft
import com.istiqamah.family.data.db.ChildEntity
import com.istiqamah.family.data.toDraft
import com.istiqamah.family.domain.AgeBand
import com.istiqamah.family.i18n.t
import com.istiqamah.family.ui.pin.PinDialog
import com.istiqamah.family.ui.quran.TopBar
import com.istiqamah.family.ui.setup.ChildForm
import com.istiqamah.family.ui.theme.IfColors
import org.koin.compose.viewmodel.koinViewModel

/** Edits one child, or adds one when [childId] is null. */
@Composable
fun ChildSettingsScreen(
    childId: Long?,
    verifyPin: suspend (String) -> Boolean,
    onBack: () -> Unit,
    viewModel: SettingsViewModel = koinViewModel(),
) {
    val children by viewModel.children.collectAsStateWithLifecycle()
    val message by viewModel.message.collectAsStateWithLifecycle()
    var saving by remember { mutableStateOf<ChildDraft?>(null) }
    var removal by remember { mutableStateOf(Removal.NONE) }
    val family = children ?: return
    val child = family.firstOrNull { it.id == childId }
    // Just removed: the screen is on its way out.
    if (childId != null && child == null) return

    ChildSettingsContent(
        child = child,
        canRemove = family.size > 1,
        message = message,
        currentYear = viewModel.currentYear,
        ageBandFor = viewModel::ageBandFor,
        onBack = onBack,
        onSave = { saving = it },
        onRemove = { removal = Removal.CONFIRM },
    )

    saving?.let { draft ->
        PinDialog(
            action = if (child == null) t("add a child") else t("change {0}'s details", child.name),
            verify = verifyPin,
            onUnlocked = {
                saving = null
                viewModel.saveChild(childId, draft, onBack)
            },
            onDismiss = { saving = null },
        )
    }
    if (child == null) return
    when (removal) {
        Removal.NONE -> Unit
        Removal.CONFIRM -> AlertDialog(
            onDismissRequest = { removal = Removal.NONE },
            containerColor = IfColors.Cream,
            title = { Text(t("Remove {0}?", child.name), style = MaterialTheme.typography.titleLarge) },
            text = {
                Text(
                    t("This deletes {0}'s prayers, stars, Quran, Seerah and everything else for good, including stars they gave to family goals. If you might want them back, save a backup first.", child.name),
                )
            },
            confirmButton = { TextButton(onClick = { removal = Removal.PIN }) { Text(t("Remove"), color = MaterialTheme.colorScheme.error) } },
            dismissButton = { TextButton(onClick = { removal = Removal.NONE }) { Text(t("Cancel"), color = IfColors.Muted) } },
        )
        Removal.PIN -> PinDialog(
            action = t("remove {0}", child.name),
            alwaysAsk = true,
            verify = verifyPin,
            onUnlocked = {
                removal = Removal.NONE
                viewModel.removeChild(child.id, onBack)
            },
            onDismiss = { removal = Removal.NONE },
        )
    }
}

private enum class Removal { NONE, CONFIRM, PIN }

@Composable
internal fun ChildSettingsContent(
    child: ChildEntity?,
    canRemove: Boolean,
    message: String?,
    currentYear: Int,
    ageBandFor: (Int) -> AgeBand,
    onBack: () -> Unit,
    onSave: (ChildDraft) -> Unit,
    onRemove: () -> Unit,
) {
    Column(Modifier.fillMaxSize().background(IfColors.Cream).verticalScroll(rememberScrollState())) {
        TopBar(title = t("Settings"), subtitle = child?.name ?: t("Add a child"), onBack = onBack)
        Column(Modifier.padding(horizontal = 16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            ChildForm(
                currentYear = currentYear,
                ageBandFor = ageBandFor,
                onSave = onSave,
                onCancel = onBack,
                initial = child?.toDraft(),
                saveLabel = if (child == null) t("Add child") else t("Save changes"),
            )
            message?.let { Text(it, color = MaterialTheme.colorScheme.error) }
            if (child != null) {
                Text(
                    t("Stars and progress are kept when you change these. New prayer targets start today, so lanterns already lit stay lit."),
                    style = MaterialTheme.typography.bodySmall,
                    color = IfColors.Muted,
                )
                if (canRemove) {
                    TextButton(onClick = onRemove) { Text(t("Remove {0}", child.name), color = MaterialTheme.colorScheme.error) }
                }
            }
            Spacer(Modifier.navigationBarsPadding().height(16.dp))
        }
    }
}
