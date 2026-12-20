package com.istiqamah.family.ui.kid

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.istiqamah.family.data.ChildToday
import com.istiqamah.family.data.FamilyRepository
import com.istiqamah.family.data.LogResult
import com.istiqamah.family.domain.LoggedBy
import com.istiqamah.family.domain.Prayer
import com.istiqamah.family.domain.SalahStatus
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

class KidTodayViewModel(childId: Long, private val repository: FamilyRepository) : ViewModel() {
    private val id = childId

    val today: StateFlow<ChildToday?> = repository.childToday(childId, repository.today())
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), null)

    private val _celebration = MutableStateFlow<LogResult?>(null)
    val celebration: StateFlow<LogResult?> = _celebration.asStateFlow()

    fun log(prayer: Prayer, status: SalahStatus) {
        viewModelScope.launch {
            _celebration.value = repository.logSalah(id, prayer, status, LoggedBy.CHILD)
        }
    }

    fun dismissCelebration() {
        _celebration.value = null
    }
}
