package com.istiqamah.family.ui.settings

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
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.istiqamah.family.data.MAX_CHILDREN
import com.istiqamah.family.data.db.ChildEntity
import com.istiqamah.family.domain.AgeBand
import com.istiqamah.family.ui.backup.rememberBackupFiles
import com.istiqamah.family.ui.components.ChildAvatar
import com.istiqamah.family.ui.components.SectionTitle
import com.istiqamah.family.ui.format.formatDate
import com.istiqamah.family.ui.pin.PinDialog
import com.istiqamah.family.ui.quran.TopBar
import com.istiqamah.family.ui.setup.targetSummary
import com.istiqamah.family.ui.theme.IfColors
import kotlinx.datetime.LocalDate
import org.koin.compose.viewmodel.koinViewModel

/**
 * Parent settings. The dashboard asks for the PIN to open this, and each change asks again unless the
 * parent is still unlocked, because the screen can be left open when the phone is put down.
 */
@Composable
fun SettingsScreen(
    verifyPin: suspend (String) -> Boolean,
    onBack: () -> Unit,
    onOpenChild: (Long?) -> Unit,
    onOpenStars: () -> Unit,
    onOpenCity: () -> Unit,
    onOpenPin: () -> Unit,
    onOpenReminders: () -> Unit,
    viewModel: SettingsViewModel = koinViewModel(),
) {
    val children by viewModel.children.collectAsStateWithLifecycle()
    val family by viewModel.family.collectAsStateWithLifecycle()
    val lastBackup by viewModel.lastBackup.collectAsStateWithLifecycle()
    val message by viewModel.message.collectAsStateWithLifecycle()
    val toRestore by viewModel.toRestore.collectAsStateWithLifecycle()
    val files = rememberBackupFiles(viewModel::backupContent, viewModel::onSaved, viewModel::onOpened)
    var pending by remember { mutableStateOf<Pair<String, () -> Unit>?>(null) }
    var replacing by remember { mutableStateOf(false) }

    SettingsContent(
        children = children.orEmpty(),
        ageBandFor = viewModel::ageBandFor,
        cityName = family?.cityName.orEmpty(),
        lastBackup = lastBackup,
        message = message,
        onBack = onBack,
        onOpenChild = onOpenChild,
        onOpenStars = onOpenStars,
        onOpenCity = onOpenCity,
        onOpenPin = onOpenPin,
        onOpenReminders = onOpenReminders,
        onSaveBackup = { pending = "save a backup" to { files.save(viewModel.backupFileName()) } },
        onRestoreBackup = { pending = "restore a backup" to files::open },
    )

    pending?.let { (action, run) ->
        PinDialog(
            action = action,
            verify = verifyPin,
            onUnlocked = {
                pending = null
                run()
            },
            onDismiss = { pending = null },
        )
    }
    toRestore?.let { backup ->
        if (replacing) {
            PinDialog(
                action = "replace everything on this phone",
                alwaysAsk = true,
                verify = verifyPin,
                onUnlocked = {
                    replacing = false
                    viewModel.restore()
                },
                onDismiss = {
                    replacing = false
                    viewModel.cancelRestore()
                },
            )
        } else {
            AlertDialog(
                onDismissRequest = viewModel::cancelRestore,
                containerColor = IfColors.Cream,
                title = { Text("Restore this backup?", style = MaterialTheme.typography.titleLarge) },
                text = {
                    Text(
                        "It has ${backup.names}, saved on ${formatDate(backup.savedOn)}. Everything on this phone now, " +
                            "including anything logged since then, will be replaced. Your PIN stays the same.",
                    )
                },
                confirmButton = { TextButton(onClick = { replacing = true }) { Text("Replace everything", color = IfColors.Emerald) } },
                dismissButton = { TextButton(onClick = viewModel::cancelRestore) { Text("Cancel", color = IfColors.Muted) } },
            )
        }
    }
}

@Composable
internal fun SettingsContent(
    children: List<ChildEntity>,
    ageBandFor: (Int) -> AgeBand,
    cityName: String,
    lastBackup: LocalDate?,
    message: String?,
    onBack: () -> Unit,
    onOpenChild: (Long?) -> Unit,
    onOpenStars: () -> Unit,
    onOpenCity: () -> Unit,
    onOpenPin: () -> Unit,
    onOpenReminders: () -> Unit,
    onSaveBackup: () -> Unit,
    onRestoreBackup: () -> Unit,
) {
    Column(Modifier.fillMaxSize().background(IfColors.Cream).verticalScroll(rememberScrollState())) {
        TopBar(title = "Parents", subtitle = "Settings", onBack = onBack)
        Column(Modifier.padding(horizontal = 16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            message?.let {
                Text(
                    it,
                    Modifier.fillMaxWidth().clip(RoundedCornerShape(14.dp)).background(IfColors.GoldSoft).padding(14.dp),
                    style = MaterialTheme.typography.titleSmall,
                    color = IfColors.Emerald,
                )
            }
            SectionTitle("Children")
            children.forEach { child ->
                val band = ageBandFor(child.birthYear)
                SettingRow(
                    icon = { ChildAvatar(child, 36.dp) },
                    title = child.name,
                    // The band is saved with the child, so a birthday year needs a parent to look at the targets.
                    subtitle = if (band != child.ageBand) "Now a ${band.label}. Open to update their prayers."
                    else "${band.label} · ${targetSummary(band, child.targetPrayers)}",
                    onClick = { onOpenChild(child.id) },
                )
            }
            if (children.size < MAX_CHILDREN) {
                TextButton(onClick = { onOpenChild(null) }) { Text("+ Add a child", color = IfColors.Emerald) }
            }
            SectionTitle("Family")
            SettingRow("⭐", "Star values", "How many stars each thing earns", onOpenStars)
            SettingRow("🕌", "City", cityName, onOpenCity)
            SettingRow("🔔", "Prayer reminders", "Which prayers, and when", onOpenReminders)
            SettingRow("🔑", "Parent PIN", "Change your 4-digit PIN", onOpenPin)
            SectionTitle("Backup")
            Text(
                "Everything stays on this phone, so if it is lost, so are your family's stars and progress. A backup is a file you " +
                    "save wherever you like. It has your children's names and birth years and isn't locked with a password, " +
                    "so keep it somewhere private.",
                style = MaterialTheme.typography.bodySmall,
                color = IfColors.Muted,
            )
            SettingRow("💾", "Save a backup", lastBackup?.let { "Last saved ${formatDate(it)}" } ?: "Not saved yet", onSaveBackup)
            SettingRow("📂", "Restore a backup", "Replaces everything on this phone", onRestoreBackup)
            Spacer(Modifier.navigationBarsPadding().height(16.dp))
        }
    }
}

@Composable
private fun SettingRow(icon: String, title: String, subtitle: String, onClick: () -> Unit) =
    SettingRow({ Text(icon, style = MaterialTheme.typography.titleLarge) }, title, subtitle, onClick)

@Composable
private fun SettingRow(icon: @Composable () -> Unit, title: String, subtitle: String, onClick: () -> Unit) {
    Row(
        Modifier.fillMaxWidth().clip(RoundedCornerShape(18.dp)).background(IfColors.Card).clickable(onClick = onClick).padding(14.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        icon()
        Spacer(Modifier.width(12.dp))
        Column(Modifier.weight(1f)) {
            Text(title, style = MaterialTheme.typography.titleSmall, color = IfColors.Ink)
            Text(subtitle, style = MaterialTheme.typography.bodySmall, color = IfColors.Muted)
        }
        Text("›", style = MaterialTheme.typography.headlineSmall, color = IfColors.Emerald)
    }
}
