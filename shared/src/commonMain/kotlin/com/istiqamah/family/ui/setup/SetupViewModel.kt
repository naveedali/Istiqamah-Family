package com.istiqamah.family.ui.setup

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.istiqamah.family.data.ChildDraft
import com.istiqamah.family.data.FamilyRepository
import com.istiqamah.family.data.MAX_CHILDREN
import com.istiqamah.family.domain.AgeBand
import com.istiqamah.family.domain.Pin
import com.istiqamah.family.prayer.City
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

enum class SetupStep { WELCOME, CITY, PIN, CHILDREN }

data class SetupState(
    val step: SetupStep = SetupStep.WELCOME,
    val city: City? = null,
    val pin: String? = null,
    val pinError: String? = null,
    val awaitingPinConfirm: Boolean = false,
    val children: List<ChildDraft> = emptyList(),
    val saving: Boolean = false,
    val error: String? = null,
)

class SetupViewModel(private val repository: FamilyRepository) : ViewModel() {
    private val _state = MutableStateFlow(SetupState())
    val state: StateFlow<SetupState> = _state.asStateFlow()

    val currentYear: Int get() = repository.currentYear()
    fun ageBandFor(birthYear: Int): AgeBand = AgeBand.forBirthYear(birthYear, currentYear)

    fun start() = _state.update { it.copy(step = SetupStep.CITY) }

    fun chooseCity(city: City) = _state.update { it.copy(city = city, step = SetupStep.PIN) }

    /** First entry stores the PIN, second entry must match it. */
    fun enterPin(pin: String) = _state.update { s ->
        when {
            !Pin.isValidFormat(pin) -> s.copy(pinError = "Use ${Pin.LENGTH} digits")
            !s.awaitingPinConfirm -> s.copy(pin = pin, awaitingPinConfirm = true, pinError = null)
            pin == s.pin -> s.copy(step = SetupStep.CHILDREN, awaitingPinConfirm = false, pinError = null)
            else -> s.copy(pin = null, awaitingPinConfirm = false, pinError = "The PINs didn't match. Start again.")
        }
    }

    fun addChild(draft: ChildDraft) = _state.update {
        if (it.children.size >= MAX_CHILDREN) it else it.copy(children = it.children + draft, error = null)
    }

    fun removeChild(index: Int) = _state.update { it.copy(children = it.children.filterIndexed { i, _ -> i != index }) }

    fun back() = _state.update { s ->
        when (s.step) {
            SetupStep.WELCOME -> s
            SetupStep.CITY -> s.copy(step = SetupStep.WELCOME)
            SetupStep.PIN -> s.copy(step = SetupStep.CITY, pin = null, awaitingPinConfirm = false, pinError = null)
            SetupStep.CHILDREN -> s.copy(step = SetupStep.PIN, pin = null, awaitingPinConfirm = false)
        }
    }

    fun finish() {
        val s = _state.value
        val city = s.city ?: return
        val pin = s.pin ?: return
        if (s.children.isEmpty()) {
            _state.update { it.copy(error = "Add at least one child") }
            return
        }
        _state.update { it.copy(saving = true, error = null) }
        viewModelScope.launch {
            runCatching { repository.completeSetup(pin, city, s.children) }
                .onFailure { e -> _state.update { it.copy(saving = false, error = e.message ?: "Couldn't save") } }
            // On success the root observes the new family row and moves to the dashboard.
        }
    }
}
