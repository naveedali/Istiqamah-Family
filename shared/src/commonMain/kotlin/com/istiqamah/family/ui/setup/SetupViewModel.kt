package com.istiqamah.family.ui.setup

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.istiqamah.family.data.Backup
import com.istiqamah.family.data.BackupProblem
import com.istiqamah.family.data.BackupRepository
import com.istiqamah.family.data.ChildDraft
import com.istiqamah.family.data.FamilyRepository
import com.istiqamah.family.data.MAX_CHILDREN
import com.istiqamah.family.domain.AgeBand
import com.istiqamah.family.domain.AsrTime
import com.istiqamah.family.domain.Pin
import com.istiqamah.family.domain.RewardDraft
import com.istiqamah.family.domain.RewardRules
import com.istiqamah.family.i18n.Language
import com.istiqamah.family.i18n.LanguageRepository
import com.istiqamah.family.i18n.t
import com.istiqamah.family.prayer.City
import com.istiqamah.family.prayer.PrayerTimesCalculator
import com.istiqamah.family.ui.backup.OpenResult
import kotlin.time.Clock
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.datetime.LocalTime
import kotlinx.datetime.TimeZone

enum class SetupStep { WELCOME, FRIEND, CITY, ASR, PIN, CHILDREN, REWARDS }

/** A suggestion in the optional "First rewards" step: on or off, with an editable price. */
data class RewardChoice(val draft: RewardDraft, val selected: Boolean = true)

const val FRIEND_PAGES = 3

data class SetupState(
    val step: SetupStep = SetupStep.WELCOME,
    /** Which of the [FRIEND_PAGES] short pages about motivating children is open. */
    val friendPage: Int = 0,
    val city: City? = null,
    val asrTime: AsrTime = AsrTime.FOR_NEW_FAMILIES,
    /** Today's Asr in [city] for each choice. */
    val asrToday: Map<AsrTime, LocalTime> = emptyMap(),
    val pin: String? = null,
    val pinError: String? = null,
    val awaitingPinConfirm: Boolean = false,
    val children: List<ChildDraft> = emptyList(),
    val rewards: List<RewardChoice> = RewardRules.SUGGESTIONS.map { RewardChoice(it) },
    val saving: Boolean = false,
    val error: String? = null,
    /** Chosen on the welcome screen: only a new PIN is needed, then it is restored. */
    val backup: Backup? = null,
)

class SetupViewModel(
    private val repository: FamilyRepository,
    private val backups: BackupRepository,
    private val languages: LanguageRepository,
    private val prayerTimes: PrayerTimesCalculator,
) : ViewModel() {
    private val _state = MutableStateFlow(SetupState())
    val state: StateFlow<SetupState> = _state.asStateFlow()

    val currentYear: Int get() = repository.currentYear()
    fun ageBandFor(birthYear: Int): AgeBand = AgeBand.forBirthYear(birthYear, currentYear)

    fun start() = _state.update { it.copy(step = SetupStep.FRIEND, friendPage = 0, error = null) }

    fun nextFriendPage() = _state.update {
        if (it.friendPage < FRIEND_PAGES - 1) it.copy(friendPage = it.friendPage + 1) else it.copy(step = SetupStep.CITY)
    }

    fun chooseLanguage(language: Language) {
        languages.choose(language)
        _state.update { it.copy(error = null) } // It was written in the old language.
    }

    fun chooseCity(city: City) = _state.update {
        val today = prayerTimes.asrToday(Clock.System.now(), TimeZone.of(city.timeZoneId), city.latitude, city.longitude, city.method)
        it.copy(city = city, asrToday = today, step = SetupStep.ASR)
    }

    fun chooseAsrTime(asrTime: AsrTime) = _state.update { it.copy(asrTime = asrTime) }

    fun confirmAsrTime() = _state.update { it.copy(step = SetupStep.PIN) }

    /** A backup file picked on the welcome screen. */
    fun openBackup(result: OpenResult) = _state.update {
        when (result) {
            OpenResult.Cancelled -> it
            OpenResult.Failed -> it.copy(error = t("That file couldn't be opened."))
            is OpenResult.Opened -> try {
                it.copy(backup = Backup.parse(result.text), step = SetupStep.PIN, error = null)
            } catch (e: BackupProblem) {
                it.copy(error = e.message)
            }
        }
    }

    private fun restore(backup: Backup, pin: String) {
        _state.update { it.copy(step = SetupStep.WELCOME, saving = true, pin = null, backup = null, awaitingPinConfirm = false, pinError = null) }
        viewModelScope.launch {
            try {
                backups.restore(backup, pin)
                // The root now sees a family and moves to the dashboard.
            } catch (e: BackupProblem) {
                _state.update { it.copy(saving = false, error = e.message) }
            }
        }
    }

    /** First entry stores the PIN, second entry must match it. */
    fun enterPin(pin: String) {
        val now = _state.value
        val backup = now.backup
        if (backup != null && now.awaitingPinConfirm && pin == now.pin) restore(backup, pin) else nextPin(pin)
    }

    private fun nextPin(pin: String) = _state.update { s ->
        when {
            !Pin.isValidFormat(pin) -> s.copy(pinError = t("Use {0} digits", Pin.LENGTH))
            !s.awaitingPinConfirm -> s.copy(pin = pin, awaitingPinConfirm = true, pinError = null)
            pin == s.pin -> s.copy(step = SetupStep.CHILDREN, awaitingPinConfirm = false, pinError = null)
            else -> s.copy(pin = null, awaitingPinConfirm = false, pinError = t("The PINs didn't match. Start again."))
        }
    }

    fun addChild(draft: ChildDraft) = _state.update {
        if (it.children.size >= MAX_CHILDREN) it else it.copy(children = it.children + draft, error = null)
    }

    fun removeChild(index: Int) = _state.update { it.copy(children = it.children.filterIndexed { i, _ -> i != index }) }

    fun back() = _state.update { s ->
        when (s.step) {
            SetupStep.WELCOME -> s
            SetupStep.FRIEND -> if (s.friendPage > 0) s.copy(friendPage = s.friendPage - 1) else s.copy(step = SetupStep.WELCOME)
            SetupStep.CITY -> s.copy(step = SetupStep.FRIEND)
            SetupStep.ASR -> s.copy(step = SetupStep.CITY)
            SetupStep.PIN -> s.copy(
                step = if (s.backup != null) SetupStep.WELCOME else SetupStep.ASR,
                pin = null,
                awaitingPinConfirm = false,
                pinError = null,
                backup = null,
            )
            SetupStep.CHILDREN -> s.copy(step = SetupStep.PIN, pin = null, awaitingPinConfirm = false)
            SetupStep.REWARDS -> s.copy(step = SetupStep.CHILDREN)
        }
    }

    /** From the children step to the optional rewards step. */
    fun toRewards() = _state.update {
        if (it.children.isEmpty()) it.copy(error = t("Add at least one child")) else it.copy(step = SetupStep.REWARDS, error = null)
    }

    fun toggleReward(index: Int) = _state.update { s ->
        s.copy(rewards = s.rewards.mapIndexed { i, r -> if (i == index) r.copy(selected = !r.selected) else r })
    }

    fun setRewardPrice(index: Int, price: Int) = _state.update { s ->
        s.copy(rewards = s.rewards.mapIndexed { i, r -> if (i == index) r.copy(draft = r.draft.copy(price = price)) else r })
    }

    /** Skip: finish with no rewards. */
    fun skipRewards() = finish(withRewards = false)

    fun finish(withRewards: Boolean = true) {
        val s = _state.value
        val chosen = if (withRewards) s.rewards.filter { it.selected && RewardRules.isValidPrice(it.draft.price) }.map { it.draft } else emptyList()
        val city = s.city ?: return
        val pin = s.pin ?: return
        if (s.children.isEmpty()) {
            _state.update { it.copy(error = t("Add at least one child")) }
            return
        }
        _state.update { it.copy(saving = true, error = null) }
        viewModelScope.launch {
            runCatching { repository.completeSetup(pin, city, s.children, chosen, s.asrTime) }
                .onFailure { e -> _state.update { it.copy(saving = false, error = e.message ?: t("Couldn't save")) } }
            // On success the root observes the new family row and moves to the dashboard.
        }
    }
}
