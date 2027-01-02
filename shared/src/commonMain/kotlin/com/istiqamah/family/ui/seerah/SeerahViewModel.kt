package com.istiqamah.family.ui.seerah

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.istiqamah.family.data.LogResult
import com.istiqamah.family.data.SeerahJourney
import com.istiqamah.family.data.SeerahRepository
import com.istiqamah.family.data.StoryNightMode
import com.istiqamah.family.domain.SeerahStep
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

class SeerahViewModel(
    private val childId: Long,
    private val repository: SeerahRepository,
    private val nightMode: StoryNightMode,
) : ViewModel() {

    val journey: StateFlow<SeerahJourney?> = repository.journey(childId, repository.today())
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), null)

    val night: StateFlow<Boolean> = nightMode.on

    fun setNight(on: Boolean) = nightMode.set(on)

    /** Praise first, then the stars: shown after each tick. */
    private val _celebration = MutableStateFlow<LogResult?>(null)
    val celebration: StateFlow<LogResult?> = _celebration.asStateFlow()

    fun markStep(lessonId: Int, step: SeerahStep) {
        viewModelScope.launch { _celebration.value = repository.markStep(childId, lessonId, step) }
    }

    /** Parent only, after the PIN. */
    fun undoStep(lessonId: Int, step: SeerahStep) {
        viewModelScope.launch { repository.undoStep(childId, lessonId, step) }
    }

    fun dismissCelebration() {
        _celebration.value = null
    }
}
