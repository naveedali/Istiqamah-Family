package com.istiqamah.family.ui.setup

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Switch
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
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.istiqamah.family.data.ChildDraft
import com.istiqamah.family.data.MAX_CHILDREN
import com.istiqamah.family.domain.AgeBand
import com.istiqamah.family.domain.Avatar
import com.istiqamah.family.domain.Prayer
import com.istiqamah.family.domain.QuranMode
import com.istiqamah.family.domain.RewardRules
import com.istiqamah.family.domain.RewardScope
import com.istiqamah.family.domain.Track
import com.istiqamah.family.domain.isValidTarget
import com.istiqamah.family.i18n.AppLanguage
import com.istiqamah.family.i18n.Language
import com.istiqamah.family.i18n.plural
import com.istiqamah.family.i18n.t
import com.istiqamah.family.prayer.Cities
import com.istiqamah.family.ui.backup.rememberBackupFiles
import com.istiqamah.family.ui.components.IfCard
import com.istiqamah.family.ui.components.WelcomeLandscape
import com.istiqamah.family.ui.components.Symbol
import com.istiqamah.family.ui.format.formatDate
import com.istiqamah.family.ui.pin.PinPad
import com.istiqamah.family.ui.settings.LanguageChips
import com.istiqamah.family.ui.theme.IfColors
import org.koin.compose.viewmodel.koinViewModel

@Composable
fun SetupScreen(viewModel: SetupViewModel = koinViewModel()) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    if (state.step == SetupStep.FRIEND) {
        FriendStep(state.friendPage, onNext = viewModel::nextFriendPage, onBack = viewModel::back)
        return
    }
    Column(Modifier.fillMaxSize().background(IfColors.Cream).safeDrawingPadding()) {
        if (state.step != SetupStep.WELCOME) {
            TextButton(onClick = viewModel::back, modifier = Modifier.padding(start = 8.dp)) {
                Text(t("‹ Back"), color = IfColors.Emerald)
            }
        }
        when (state.step) {
            SetupStep.WELCOME -> {
                val files = rememberBackupFiles(content = { "" }, onSaved = {}, onOpened = viewModel::openBackup)
                Welcome(state.error, state.saving, onLanguage = viewModel::chooseLanguage, onStart = viewModel::start, onRestore = files::open)
            }
            SetupStep.FRIEND -> Unit // Shown above, edge to edge.
            SetupStep.CITY -> CityStep(t("Where does your family live?"), onChoose = viewModel::chooseCity)
            SetupStep.ASR -> AsrStep(state.asrTime, state.asrToday, onChoose = viewModel::chooseAsrTime, onNext = viewModel::confirmAsrTime)
            SetupStep.PIN -> Box(Modifier.fillMaxSize().padding(24.dp), contentAlignment = Alignment.Center) {
                PinPad(
                    title = if (state.awaitingPinConfirm) t("Enter the PIN again") else t("Set a parent PIN"),
                    subtitle = state.backup?.let { t("Then your backup of {0} from {1} is restored.", it.names, formatDate(it.savedOn)) }
                        ?: t("Settings, approvals and spending stars sit behind this PIN."),
                    error = state.pinError,
                    onComplete = viewModel::enterPin,
                )
            }
            SetupStep.CHILDREN -> ChildrenStep(state, viewModel)
            SetupStep.REWARDS -> RewardsStep(state, viewModel)
        }
    }
}

@Composable
private fun Welcome(error: String?, restoring: Boolean, onLanguage: (Language) -> Unit, onStart: () -> Unit, onRestore: () -> Unit) {
    Column(
        Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(horizontal = 24.dp, vertical = 20.dp),
        verticalArrangement = Arrangement.Center,
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        LanguageChips(onLanguage)
        Spacer(Modifier.height(20.dp))
        Box(
            Modifier.widthIn(max = 520.dp).fillMaxWidth()
                .clip(RoundedCornerShape(28.dp)),
        ) {
            WelcomeLandscape(Modifier.fillMaxWidth().height(220.dp))
        }
        Spacer(Modifier.height(24.dp))
        Text(t("Istiqamah Family"), style = MaterialTheme.typography.headlineMedium, color = IfColors.Emerald, textAlign = TextAlign.Center)
        Spacer(Modifier.height(8.dp))
        Text(
            t("Track each child's Salah, Quran and Seerah, and celebrate their effort with stars and lanterns."),
            style = MaterialTheme.typography.bodyLarge,
            color = IfColors.Muted,
            textAlign = TextAlign.Center,
        )
        Spacer(Modifier.height(24.dp))
        PrimaryButton(if (restoring) t("Restoring…") else t("Get started"), enabled = !restoring, onClick = onStart)
        TextButton(onClick = onRestore, enabled = !restoring) { Text(t("Restore from a backup"), color = IfColors.Emerald) }
        error?.let { Text(it, color = MaterialTheme.colorScheme.error, textAlign = TextAlign.Center) }
    }
}

@Composable
internal fun CityStep(title: String, onChoose: (com.istiqamah.family.prayer.City) -> Unit) {
    var query by remember { mutableStateOf("") }
    Column(Modifier.fillMaxSize().padding(horizontal = 20.dp)) {
        Text(title, style = MaterialTheme.typography.headlineSmall, color = IfColors.Ink)
        Text(
            t("Prayer times are worked out on the phone from your city. The app never asks for your location."),
            style = MaterialTheme.typography.bodyMedium,
            color = IfColors.Muted,
            modifier = Modifier.padding(top = 4.dp, bottom = 12.dp),
        )
        CityPicker(query, onQueryChange = { query = it }, popular = Cities.all, onChoose = onChoose)
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun ChildrenStep(state: SetupState, viewModel: SetupViewModel) {
    var editing by remember { mutableStateOf(state.children.isEmpty()) }
    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(horizontal = 20.dp, vertical = 8.dp)) {
        Text(t("Your children"), style = MaterialTheme.typography.headlineSmall, color = IfColors.Ink)
        Text(
            t("Only a first name or nickname and birth year. Targets follow each child's age."),
            style = MaterialTheme.typography.bodyMedium,
            color = IfColors.Muted,
            modifier = Modifier.padding(top = 4.dp, bottom = 12.dp),
        )
        state.children.forEachIndexed { index, child ->
            val band = viewModel.ageBandFor(child.birthYear)
            IfCard(Modifier.padding(bottom = 8.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Symbol(child.avatar.emoji, style = MaterialTheme.typography.headlineSmall)
                    Spacer(Modifier.width(12.dp))
                    Column(Modifier.weight(1f)) {
                        Text(child.name, style = MaterialTheme.typography.titleMedium)
                        Text(
                            "${band.label} · ${targetSummary(band, child.targetPrayers ?: band.defaultTargetPrayers)}",
                            style = MaterialTheme.typography.bodySmall,
                            color = IfColors.Muted,
                        )
                    }
                    TextButton(onClick = { viewModel.removeChild(index) }) { Text(t("Remove"), color = IfColors.Muted) }
                }
            }
        }
        if (editing) {
            ChildForm(
                currentYear = viewModel.currentYear,
                ageBandFor = viewModel::ageBandFor,
                onSave = {
                    viewModel.addChild(it)
                    editing = false
                },
                onCancel = if (state.children.isEmpty()) null else ({ editing = false }),
            )
        } else if (state.children.size < MAX_CHILDREN) {
            TextButton(onClick = { editing = true }) { Text(t("+ Add another child"), color = IfColors.Emerald) }
        }
        state.error?.let { Text(it, color = MaterialTheme.colorScheme.error, modifier = Modifier.padding(vertical = 8.dp)) }
        Spacer(Modifier.height(16.dp))
        if (!editing) {
            PrimaryButton(t("Next"), enabled = state.children.isNotEmpty(), onClick = viewModel::toRewards)
        }
        Spacer(Modifier.height(24.dp))
    }
}

@Composable
private fun RewardsStep(state: SetupState, viewModel: SetupViewModel) {
    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(horizontal = 20.dp, vertical = 8.dp)) {
        Text(t("First rewards"), style = MaterialTheme.typography.headlineSmall, color = IfColors.Ink)
        Text(
            t("Optional. Children save stars and ask; nothing is spent until you approve. You can change these any time."),
            style = MaterialTheme.typography.bodyMedium,
            color = IfColors.Muted,
            modifier = Modifier.padding(top = 4.dp, bottom = 12.dp),
        )
        state.rewards.forEachIndexed { index, choice ->
            IfCard(Modifier.padding(bottom = 8.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(choice.draft.emoji, style = MaterialTheme.typography.headlineSmall)
                    Spacer(Modifier.width(12.dp))
                    Column(Modifier.weight(1f)) {
                        Text(RewardRules.displayTitle(choice.draft.title), style = MaterialTheme.typography.titleSmall)
                        if (choice.draft.scope == RewardScope.FAMILY_GOAL) {
                            Text(t("Family goal: everyone adds stars"), style = MaterialTheme.typography.bodySmall, color = IfColors.Muted)
                        }
                    }
                    OutlinedTextField(
                        value = if (choice.draft.price == 0) "" else choice.draft.price.toString(),
                        onValueChange = { v -> viewModel.setRewardPrice(index, v.filter(Char::isDigit).take(4).toIntOrNull() ?: 0) },
                        modifier = Modifier.width(76.dp),
                        enabled = choice.selected,
                        singleLine = true,
                        suffix = { Symbol("★") },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    )
                    Switch(choice.selected, onCheckedChange = { viewModel.toggleReward(index) }, Modifier.padding(start = 8.dp))
                }
            }
        }
        state.error?.let { Text(it, color = MaterialTheme.colorScheme.error, modifier = Modifier.padding(vertical = 8.dp)) }
        Spacer(Modifier.height(16.dp))
        PrimaryButton(if (state.saving) t("Saving…") else t("Finish setup"), enabled = !state.saving, onClick = { viewModel.finish() })
        TextButton(onClick = viewModel::skipRewards, enabled = !state.saving, modifier = Modifier.fillMaxWidth()) {
            Text(t("Skip for now"), color = IfColors.Muted)
        }
        Spacer(Modifier.height(24.dp))
    }
}

internal fun targetSummary(band: AgeBand, prayers: Set<Prayer>): String = when (band) {
    AgeBand.EARLY_LEARNER -> plural(prayers.size, "{0} practice prayer", "{0} practice prayers")
    AgeBand.SALAH_LEARNER -> t("practising all five")
    AgeBand.YOUNG_PRACTISER -> t("all five, logs with your approval")
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun ChildForm(
    currentYear: Int,
    ageBandFor: (Int) -> AgeBand,
    onSave: (ChildDraft) -> Unit,
    onCancel: (() -> Unit)?,
    initial: ChildDraft? = null,
    saveLabel: String = t("Add child"),
) {
    var name by remember { mutableStateOf(initial?.name.orEmpty()) }
    var yearText by remember { mutableStateOf(initial?.birthYear?.toString().orEmpty()) }
    var avatar by remember { mutableStateOf(initial?.avatar ?: Avatar.LANTERN) }
    var tracks by remember { mutableStateOf(initial?.tracks ?: setOf(Track.SALAH, Track.QURAN, Track.SEERAH)) }
    var quranMode by remember { mutableStateOf(initial?.quranMode ?: QuranMode.HIFZ) }
    var practice by remember { mutableStateOf(initial?.targetPrayers) }

    // A child who has grown past 14 can still be edited.
    val year = yearText.toIntOrNull()?.takeIf { it in (currentYear - 14)..(currentYear - 3) || it == initial?.birthYear }
    val band = year?.let(ageBandFor)
    val target = practice?.takeIf { band?.isValidTarget(it) == true } ?: band?.defaultTargetPrayers

    IfCard {
        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
            OutlinedTextField(name, { name = it.take(20) }, label = { Text(t("First name or nickname")) }, singleLine = true, modifier = Modifier.fillMaxWidth())
            OutlinedTextField(
                yearText,
                { yearText = it.filter(Char::isDigit).take(4) },
                label = { Text(t("Birth year")) },
                supportingText = {
                    Text(
                        when {
                            yearText.length < 4 -> t("Ages 4 to 14")
                            band == null -> t("Istiqamah Family is for ages 4 to 14")
                            else -> t("{0}, age {1}", band.label, currentYear - year)
                        },
                    )
                },
                singleLine = true,
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                modifier = Modifier.fillMaxWidth(),
            )
            Text(t("Avatar"), style = MaterialTheme.typography.labelLarge)
            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Avatar.entries.forEach { a ->
                    Box(
                        Modifier.size(44.dp).clip(CircleShape)
                            .background(if (a == avatar) IfColors.Gold else IfColors.Chip)
                            .clickable { avatar = a },
                        contentAlignment = Alignment.Center,
                    ) { Symbol(a.emoji) }
                }
            }
            if (band == AgeBand.EARLY_LEARNER) {
                Text(t("Practice prayers (pick 1 or 2)"), style = MaterialTheme.typography.labelLarge)
                FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Prayer.entries.forEach { p ->
                        val selected = target.orEmpty().contains(p)
                        IfChip(p.displayName, selected) {
                            val current = target.orEmpty()
                            val next = if (selected) current - p else current + p
                            if (next.size in 1..2) practice = next
                        }
                    }
                }
            }
            Text(t("Tracks"), style = MaterialTheme.typography.labelLarge)
            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                IfChip(t("Salah"), true) {}
                listOf(Track.QURAN to t("Quran"), Track.SEERAH to t("Seerah"), Track.GOOD_DEEDS to t("Good deeds")).forEach { (t, label) ->
                    IfChip(label, t in tracks) { tracks = if (t in tracks) tracks - t else tracks + t }
                }
            }
            if (Track.QURAN in tracks) {
                Text(t("Quran mode"), style = MaterialTheme.typography.labelLarge)
                FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    QuranMode.entries.forEach { m ->
                        IfChip(m.label, quranMode == m) { quranMode = m }
                    }
                }
            }
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                PrimaryButton(
                    saveLabel,
                    enabled = name.isNotBlank() && year != null,
                    modifier = Modifier.weight(1f),
                    onClick = {
                        onSave(ChildDraft(name.trim(), avatar, year!!, tracks, quranMode, target))
                    },
                )
                if (onCancel != null) TextButton(onClick = onCancel) { Text(t("Cancel"), color = IfColors.Muted) }
            }
        }
    }
}

@Composable
fun IfChip(label: String, selected: Boolean, onClick: () -> Unit) {
    FilterChip(
        selected = selected,
        onClick = onClick,
        // Nastaliq letters hang below the line, so the chip needs more room.
        label = { Text(label, Modifier.padding(vertical = if (AppLanguage.current.nastaliq) 6.dp else 0.dp)) },
        colors = FilterChipDefaults.filterChipColors(
            selectedContainerColor = IfColors.Emerald,
            selectedLabelColor = IfColors.Card,
            containerColor = IfColors.Chip,
        ),
        border = null,
    )
}

@Composable
fun PrimaryButton(text: String, modifier: Modifier = Modifier.fillMaxWidth(), enabled: Boolean = true, onClick: () -> Unit) {
    Button(
        onClick = onClick,
        enabled = enabled,
        modifier = modifier.heightIn(min = 52.dp),
        shape = RoundedCornerShape(16.dp),
        colors = ButtonDefaults.buttonColors(containerColor = IfColors.Emerald, contentColor = IfColors.Card),
    ) { Text(text, style = MaterialTheme.typography.titleSmall) }
}
