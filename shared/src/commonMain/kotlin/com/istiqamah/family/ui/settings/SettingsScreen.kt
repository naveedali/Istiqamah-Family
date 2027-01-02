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
import com.istiqamah.family.domain.AsrTime
import com.istiqamah.family.i18n.AppLanguage
import com.istiqamah.family.i18n.Language
import com.istiqamah.family.i18n.placeName
import com.istiqamah.family.i18n.t
import com.istiqamah.family.ui.backup.rememberBackupFiles
import com.istiqamah.family.ui.components.ChildAvatar
import com.istiqamah.family.ui.components.SectionTitle
import com.istiqamah.family.ui.components.Symbol
import com.istiqamah.family.ui.format.formatDate
import com.istiqamah.family.ui.pin.PinDialog
import com.istiqamah.family.ui.quran.TopBar
import com.istiqamah.family.ui.setup.AsrTimeDialog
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
    onOpenCoaching: () -> Unit,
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
    var choosingLanguage by remember { mutableStateOf(false) }
    var choosingAsrTime by remember { mutableStateOf(false) }

    SettingsContent(
        children = children.orEmpty(),
        ageBandFor = viewModel::ageBandFor,
        cityName = family?.cityName.orEmpty(),
        asrTime = family?.asrTime,
        lastBackup = lastBackup,
        message = message,
        onBack = onBack,
        onOpenChild = onOpenChild,
        onOpenStars = onOpenStars,
        onOpenCity = onOpenCity,
        onOpenAsrTime = { choosingAsrTime = true },
        onOpenPin = onOpenPin,
        onOpenReminders = onOpenReminders,
        onOpenCoaching = onOpenCoaching,
        onOpenLanguage = { choosingLanguage = true },
        onSaveBackup = { pending = t("save a backup") to { files.save(viewModel.backupFileName()) } },
        onRestoreBackup = { pending = t("restore a backup") to files::open },
    )

    // No PIN: Settings is already behind it, and someone who can't read this language needs a way out.
    if (choosingLanguage) LanguageDialog(onChoose = viewModel::chooseLanguage, onDismiss = { choosingLanguage = false })
    if (choosingAsrTime) {
        AsrTimeDialog(
            selected = family?.asrTime,
            today = remember(family) { viewModel.asrToday() },
            onChoose = { choice ->
                choosingAsrTime = false
                if (choice != family?.asrTime) pending = t("change the Asr time") to { viewModel.changeAsrTime(choice) {} }
            },
            onDismiss = { choosingAsrTime = false },
        )
    }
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
                action = t("replace everything on this phone"),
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
                title = { Text(t("Restore this backup?"), style = MaterialTheme.typography.titleLarge) },
                text = {
                    Text(
                        t("It has {0}, saved on {1}. Everything on this phone now, including anything logged since then, will be replaced. Your PIN stays the same.", backup.names, formatDate(backup.savedOn)),
                    )
                },
                confirmButton = { TextButton(onClick = { replacing = true }) { Text(t("Replace everything"), color = IfColors.Emerald) } },
                dismissButton = { TextButton(onClick = viewModel::cancelRestore) { Text(t("Cancel"), color = IfColors.Muted) } },
            )
        }
    }
}

@Composable
internal fun SettingsContent(
    children: List<ChildEntity>,
    ageBandFor: (Int) -> AgeBand,
    cityName: String,
    asrTime: AsrTime?,
    lastBackup: LocalDate?,
    message: String?,
    onBack: () -> Unit,
    onOpenChild: (Long?) -> Unit,
    onOpenStars: () -> Unit,
    onOpenCity: () -> Unit,
    onOpenAsrTime: () -> Unit,
    onOpenPin: () -> Unit,
    onOpenReminders: () -> Unit,
    onOpenCoaching: () -> Unit,
    onOpenLanguage: () -> Unit,
    onSaveBackup: () -> Unit,
    onRestoreBackup: () -> Unit,
) {
    Column(Modifier.fillMaxSize().background(IfColors.Cream).verticalScroll(rememberScrollState())) {
        TopBar(title = t("Parents"), subtitle = t("Settings"), onBack = onBack)
        Column(Modifier.padding(horizontal = 16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            message?.let {
                Text(
                    it,
                    Modifier.fillMaxWidth().clip(RoundedCornerShape(14.dp)).background(IfColors.GoldSoft).padding(14.dp),
                    style = MaterialTheme.typography.titleSmall,
                    color = IfColors.Emerald,
                )
            }
            SectionTitle(t("Children"))
            children.forEach { child ->
                val band = ageBandFor(child.birthYear)
                SettingRow(
                    icon = { ChildAvatar(child, 36.dp) },
                    title = child.name,
                    // The band is saved with the child, so a birthday year needs a parent to look at the targets.
                    subtitle = if (band != child.ageBand) t("Now a {0}. Open to update their prayers.", band.label)
                    else "${band.label} · ${targetSummary(band, child.targetPrayers)}",
                    onClick = { onOpenChild(child.id) },
                )
            }
            if (children.size < MAX_CHILDREN) {
                TextButton(onClick = { onOpenChild(null) }) { Text(t("+ Add a child"), color = IfColors.Emerald) }
            }
            SectionTitle(t("Family"))
            SettingRow("⭐", t("Star values"), t("How many stars each thing earns"), onOpenStars)
            SettingRow("🕌", t("City"), placeName(cityName), onOpenCity)
            SettingRow("🌤️", t("Asr time"), asrTime?.label.orEmpty(), onOpenAsrTime)
            SettingRow("🌐", t("Language"), AppLanguage.current.nativeName, onOpenLanguage)
            SettingRow("🔔", t("Reminders"), t("Prayer times, and tips for you"), onOpenReminders)
            SettingRow("🤝", t("Be their friend"), t("Short lessons for parents on motivating, not forcing"), onOpenCoaching)
            SettingRow("🔑", t("Parent PIN"), t("Change your 4-digit PIN"), onOpenPin)
            SectionTitle(t("Backup"))
            Text(
                t("Everything stays on this phone, so if it is lost, so are your family's stars and progress. A backup is a file you save wherever you like. It has your children's names and birth years and isn't locked with a password, so keep it somewhere private."),
                style = MaterialTheme.typography.bodySmall,
                color = IfColors.Muted,
            )
            SettingRow("💾", t("Save a backup"), lastBackup?.let { t("Last saved {0}", formatDate(it)) } ?: t("Not saved yet"), onSaveBackup)
            SettingRow("📂", t("Restore a backup"), t("Replaces everything on this phone"), onRestoreBackup)
            Spacer(Modifier.navigationBarsPadding().height(16.dp))
        }
    }
}

@Composable
private fun SettingRow(icon: String, title: String, subtitle: String, onClick: () -> Unit) =
    SettingRow({ Symbol(icon, style = MaterialTheme.typography.titleLarge) }, title, subtitle, onClick)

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
        Symbol("›", style = MaterialTheme.typography.headlineSmall, color = IfColors.Emerald)
    }
}
