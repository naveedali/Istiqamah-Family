package com.istiqamah.family.ui.deeds

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.istiqamah.family.data.DeedsDay
import com.istiqamah.family.data.GoodDeedRepository
import com.istiqamah.family.domain.DeedDraft
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

class GoodDeedsViewModel(private val childId: Long, private val repository: GoodDeedRepository) : ViewModel() {
    val day: StateFlow<DeedsDay?> = repository.day(childId, repository.today())
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), null)

    fun toggle(deedId: Long, done: Boolean) = run { if (done) repository.untick(childId, deedId) else repository.tick(childId, deedId) }

    // Parent only, after the PIN.
    fun setEnabled(enabled: Boolean) = run { repository.setEnabled(childId, enabled) }
    fun add(draft: DeedDraft) = run { repository.add(childId, draft) }
    fun archive(deedId: Long) = run { repository.archive(deedId) }
    fun move(deedId: Long, by: Int) = run { repository.move(deedId, by) }

    private fun run(block: suspend () -> Unit) {
        viewModelScope.launch { block() }
    }
}
