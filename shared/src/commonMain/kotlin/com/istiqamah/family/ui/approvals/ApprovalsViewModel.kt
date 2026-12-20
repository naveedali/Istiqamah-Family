package com.istiqamah.family.ui.approvals

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.istiqamah.family.data.FamilyRepository
import com.istiqamah.family.data.PendingApproval
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

class ApprovalsViewModel(private val repository: FamilyRepository) : ViewModel() {
    val pending: StateFlow<List<PendingApproval>> = repository.pendingApprovals
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    fun approve(logId: Long) = viewModelScope.launch { repository.approve(logId) }
    fun decline(logId: Long) = viewModelScope.launch { repository.decline(logId) }
}
