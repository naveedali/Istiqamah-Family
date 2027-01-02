package com.istiqamah.family.ui.settings

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.batoulapps.adhan2.CalculationMethod
import com.istiqamah.family.data.Backup
import com.istiqamah.family.data.BackupProblem
import com.istiqamah.family.data.BackupRepository
import com.istiqamah.family.data.ChildDraft
import com.istiqamah.family.data.FamilyRepository
import com.istiqamah.family.data.db.ChildEntity
import com.istiqamah.family.data.db.FamilyEntity
import com.istiqamah.family.domain.AgeBand
import com.istiqamah.family.domain.AsrTime
import com.istiqamah.family.domain.StarRules
import com.istiqamah.family.i18n.Language
import com.istiqamah.family.i18n.LanguageRepository
import com.istiqamah.family.i18n.t
import com.istiqamah.family.prayer.City
import com.istiqamah.family.prayer.PrayerTimesCalculator
import com.istiqamah.family.ui.backup.OpenResult
import com.istiqamah.family.ui.backup.SaveResult
import kotlin.time.Clock
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import kotlinx.datetime.LocalTime
import kotlinx.datetime.TimeZone

/** Every change here is a parent action: the screens ask for the PIN before calling it. */
class SettingsViewModel(
    private val repository: FamilyRepository,
    private val backups: BackupRepository,
    private val languages: LanguageRepository,
    private val prayerTimes: PrayerTimesCalculator,
) : ViewModel() {
    val family: StateFlow<FamilyEntity?> = repository.family.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), null)

    /** Null until loaded. */
    val children: StateFlow<List<ChildEntity>?> = repository.children.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), null)
    val starRules: StateFlow<StarRules?> = repository.starRules.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), null)
    val lastBackup = backups.lastSaved

    val currentYear: Int get() = repository.currentYear()
    fun ageBandFor(birthYear: Int): AgeBand = AgeBand.forBirthYear(birthYear, currentYear)

    private val _message = MutableStateFlow<String?>(null)
    val message: StateFlow<String?> = _message.asStateFlow()

    /** A backup the parent picked, waiting for them to confirm. */
    private val _toRestore = MutableStateFlow<Backup?>(null)
    val toRestore: StateFlow<Backup?> = _toRestore.asStateFlow()

    /** Adds a child when [childId] is null. */
    fun saveChild(childId: Long?, draft: ChildDraft, onDone: () -> Unit) = change(onDone) {
        if (childId == null) repository.addChild(draft) else repository.updateChild(childId, draft)
    }

    fun removeChild(childId: Long, onDone: () -> Unit) = change(onDone) { repository.removeChild(childId) }
    fun changePin(pin: String, onDone: () -> Unit) = change(onDone) { repository.changePin(pin) }
    fun changeCity(city: City, onDone: () -> Unit) = change(onDone) { repository.changeCity(city) }
    fun changeAsrTime(asrTime: AsrTime, onDone: () -> Unit) = change(onDone) { repository.changeAsrTime(asrTime) }

    /** Today's Asr in the family's city for each choice. */
    fun asrToday(): Map<AsrTime, LocalTime> = family.value?.let {
        prayerTimes.asrToday(
            Clock.System.now(), TimeZone.of(it.timeZoneId), it.latitude, it.longitude, CalculationMethod.valueOf(it.calculationMethod),
        )
    }.orEmpty()

    fun changeStarRules(rules: StarRules, onDone: () -> Unit) = change(onDone) { repository.changeStarRules(rules) }

    fun chooseLanguage(language: Language) {
        languages.choose(language)
        _message.value = null // It was written in the old language.
    }

    // ---- Backup ------------------------------------------------------------------------------

    fun backupFileName(): String = backups.fileName()
    suspend fun backupContent(): String = backups.export()

    fun onSaved(result: SaveResult) {
        when (result) {
            SaveResult.SAVED -> {
                backups.markSaved()
                _message.value = t("Backup saved. Keep a copy somewhere other than this phone.")
            }
            SaveResult.CANCELLED -> Unit
            SaveResult.FAILED -> _message.value = t("The backup couldn't be saved. Try another place.")
        }
    }

    fun onOpened(result: OpenResult) {
        when (result) {
            OpenResult.Cancelled -> Unit
            OpenResult.Failed -> _message.value = t("That file couldn't be opened.")
            is OpenResult.Opened -> try {
                _toRestore.value = Backup.parse(result.text)
                _message.value = null
            } catch (e: BackupProblem) {
                _message.value = e.message
            }
        }
    }

    fun cancelRestore() {
        _toRestore.value = null
    }

    fun restore() {
        val backup = _toRestore.value ?: return
        _toRestore.value = null
        viewModelScope.launch {
            _message.value = try {
                backups.restore(backup)
                t("Your backup is restored.")
            } catch (e: BackupProblem) {
                e.message
            }
        }
    }

    private fun change(onDone: () -> Unit, block: suspend () -> Unit) {
        viewModelScope.launch {
            try {
                block()
                _message.value = null
                onDone()
            } catch (e: IllegalArgumentException) {
                _message.value = e.message
            }
        }
    }
}
