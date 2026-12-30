package com.istiqamah.family.ui.support

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.istiqamah.family.data.SupportRepository
import com.istiqamah.family.domain.SupportTip
import com.istiqamah.family.domain.TipOutcome
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

data class SupportUi(
    val loading: Boolean = true,
    /** Empty after loading means the store has no tips to sell yet. */
    val tips: List<SupportTip> = emptyList(),
    val buying: Boolean = false,
    val outcome: TipOutcome? = null,
)

class SupportViewModel(private val repository: SupportRepository) : ViewModel() {
    private val _state = MutableStateFlow(SupportUi())
    val state: StateFlow<SupportUi> = _state.asStateFlow()

    /** Tipped before, now or on an earlier day. */
    val hasTipped: StateFlow<Boolean> = repository.hasTipped

    init {
        load()
    }

    fun load() {
        _state.update { it.copy(loading = true) }
        viewModelScope.launch {
            val tips = repository.tips()
            _state.update { it.copy(loading = false, tips = tips) }
        }
    }

    fun buy(tip: SupportTip) {
        if (_state.value.buying) return
        _state.update { it.copy(buying = true, outcome = null) }
        viewModelScope.launch {
            val outcome = repository.buy(tip.productId)
            _state.update { it.copy(buying = false, outcome = outcome) }
        }
    }
}
