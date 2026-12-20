package com.istiqamah.family.ui

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.istiqamah.family.data.FamilyRepository
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn

enum class RootState { LOADING, NEEDS_SETUP, READY }

class RootViewModel(private val repository: FamilyRepository) : ViewModel() {
    val state: StateFlow<RootState> = repository.family
        .map { if (it == null) RootState.NEEDS_SETUP else RootState.READY }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), RootState.LOADING)

    suspend fun verifyPin(pin: String): Boolean = repository.verifyPin(pin)
}
