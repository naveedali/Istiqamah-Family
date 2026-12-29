package com.istiqamah.family.ui.report

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.istiqamah.family.data.ReportRepository
import com.istiqamah.family.data.WeeklyReport
import com.istiqamah.family.domain.ReportWeek
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.datetime.LocalDate

data class ReportUi(
    val week: ReportWeek,
    val today: LocalDate,
    val report: WeeklyReport? = null,
) {
    val canGoLater: Boolean get() = week.hasNext(today)
    val isThisWeek: Boolean get() = week.contains(today)
}

class ReportViewModel(weeksBack: Int, private val repository: ReportRepository) : ViewModel() {
    private val today = repository.today()
    private val _state = MutableStateFlow(ReportUi(ReportWeek.offset(today, weeksBack), today))
    val state: StateFlow<ReportUi> = _state.asStateFlow()

    init {
        load()
    }

    fun earlier() = show(_state.value.week.previous())

    fun later() {
        if (_state.value.canGoLater) show(_state.value.week.next())
    }

    private fun show(week: ReportWeek) {
        _state.update { it.copy(week = week, report = null) }
        load()
    }

    private fun load() {
        val week = _state.value.week
        viewModelScope.launch {
            val report = repository.week(week)
            _state.update { if (it.week == week) it.copy(report = report) else it }
        }
    }
}
