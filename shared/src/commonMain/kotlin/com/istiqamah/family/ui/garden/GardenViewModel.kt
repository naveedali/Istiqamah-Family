package com.istiqamah.family.ui.garden

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.istiqamah.family.data.GardenRepository
import com.istiqamah.family.data.GardenState
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.stateIn

class GardenViewModel(private val childId: Long, private val repository: GardenRepository) : ViewModel() {
    val garden: StateFlow<GardenState?> = repository.garden(childId)
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), null)

    /** Read once when the screen opens, so the new plants can grow in. */
    val seenAtOpen: Int = repository.seenPlants(childId)

    fun markPlantsSeen(count: Int) = repository.markPlantsSeen(childId, count)
}
