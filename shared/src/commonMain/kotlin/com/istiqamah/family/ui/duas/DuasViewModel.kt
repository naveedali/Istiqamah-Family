package com.istiqamah.family.ui.duas

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.istiqamah.family.data.DuaJourney
import com.istiqamah.family.data.DuaRepository
import com.istiqamah.family.domain.DuaStage
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

class DuasViewModel(private val childId: Long, private val repository: DuaRepository) : ViewModel() {
    val journey: StateFlow<DuaJourney?> = repository.journey(childId)
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), null)

    /** Parent only, after the PIN. */
    fun setStage(duaId: String, stage: DuaStage?) {
        viewModelScope.launch { repository.setStage(childId, duaId, stage) }
    }
}
