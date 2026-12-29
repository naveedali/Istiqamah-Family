package com.istiqamah.family.ui

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.istiqamah.family.data.FamilyRepository
import com.istiqamah.family.data.KidModeLock
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn

enum class RootState { LOADING, NEEDS_SETUP, READY }

/** [kidModeChildId] is where the app starts: kid mode for that child if it was left open. */
data class RootUi(val state: RootState, val kidModeChildId: Long? = null)

class RootViewModel(private val repository: FamilyRepository, private val kidModeLock: KidModeLock) : ViewModel() {
    /** Read once per launch, so the start screen doesn't change underneath the user. */
    private var startChild: Long? = null
    private var startResolved = false

    val state: StateFlow<RootUi> = repository.family
        .map { family ->
            if (family == null) {
                RootUi(RootState.NEEDS_SETUP)
            } else {
                if (!startResolved) {
                    startChild = kidModeLock.startChild { id -> repository.child(id).first() != null }
                    startResolved = true
                }
                RootUi(RootState.READY, startChild)
            }
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), RootUi(RootState.LOADING))

    suspend fun verifyPin(pin: String): Boolean = repository.verifyPin(pin)

    fun childName(id: Long): Flow<String?> = repository.child(id).map { it?.name }

    fun enterKidMode(childId: Long) = kidModeLock.enter(childId)

    /** Only after the parent PIN. */
    fun leaveKidMode() = kidModeLock.leave()
}
