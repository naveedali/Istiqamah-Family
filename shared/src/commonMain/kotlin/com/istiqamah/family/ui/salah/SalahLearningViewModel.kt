package com.istiqamah.family.ui.salah

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.istiqamah.family.data.SalahLearningJourney
import com.istiqamah.family.data.SalahLearningRepository
import com.istiqamah.family.domain.SalahStepStage
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

class SalahLearningViewModel(private val childId: Long, private val repository: SalahLearningRepository) : ViewModel() {
    val journey: StateFlow<SalahLearningJourney?> = repository.journey(childId)
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), null)

    /** Parent only, after the PIN. */
    fun setStage(stepId: String, stage: SalahStepStage?) {
        viewModelScope.launch { repository.setStage(childId, stepId, stage) }
    }

    /** Parent only, after the PIN. */
    fun markAlreadyKnown(sectionId: String) {
        viewModelScope.launch { repository.markAlreadyKnown(childId, sectionId) }
    }
}
