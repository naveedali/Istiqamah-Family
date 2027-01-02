package com.istiqamah.family.ui.kid

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.istiqamah.family.data.ChildToday
import com.istiqamah.family.data.DeedsDay
import com.istiqamah.family.data.FamilyRepository
import com.istiqamah.family.data.GoodDeedRepository
import com.istiqamah.family.data.LogResult
import com.istiqamah.family.data.PrayerNotStartedException
import com.istiqamah.family.data.QuranJourney
import com.istiqamah.family.data.QuranRepository
import com.istiqamah.family.data.SeerahJourney
import com.istiqamah.family.data.SeerahRepository
import com.istiqamah.family.domain.LoggedBy
import com.istiqamah.family.domain.Prayer
import com.istiqamah.family.domain.SalahStatus
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import kotlinx.datetime.LocalTime

class KidTodayViewModel(
    childId: Long,
    private val repository: FamilyRepository,
    private val quran: QuranRepository,
    seerah: SeerahRepository,
    private val goodDeeds: GoodDeedRepository,
) : ViewModel() {
    private val id = childId

    val today: StateFlow<ChildToday?> = repository.childToday(childId, repository.today())
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), null)

    /** Prayers that can't be marked yet, and when they can. */
    val notStarted: StateFlow<Map<Prayer, LocalTime>> = repository.notStarted
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyMap())

    /** Today's Quran task. Kid mode only logs practice; plans and memorising stay with parents. */
    val learning: StateFlow<QuranJourney?> = quran.journey(childId, repository.today())
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), null)

    /** Tonight's Seerah story. It opens the lesson screen in kid mode. */
    val story: StateFlow<SeerahJourney?> = seerah.journey(childId, repository.today())
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), null)

    /** The habits a parent chose, and which are ticked today. */
    val deeds: StateFlow<DeedsDay?> = goodDeeds.day(childId, repository.today())
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), null)

    private val _celebration = MutableStateFlow<LogResult?>(null)
    val celebration: StateFlow<LogResult?> = _celebration.asStateFlow()

    fun log(prayer: Prayer, status: SalahStatus) {
        viewModelScope.launch {
            try {
                _celebration.value = repository.logSalah(id, prayer, status, LoggedBy.CHILD)
            } catch (_: PrayerNotStartedException) {
                // Midnight passed while the choices were open: it is a new day, with nothing to mark yet.
            }
        }
    }

    fun logLearning() {
        viewModelScope.launch {
            _celebration.value = quran.logKidLearning(id)
        }
    }

    /** Ticks a habit, or takes back today's tick. */
    fun toggleDeed(deedId: Long, done: Boolean) {
        viewModelScope.launch {
            if (done) goodDeeds.untick(id, deedId) else _celebration.value = goodDeeds.tick(id, deedId)
        }
    }

    fun dismissCelebration() {
        _celebration.value = null
    }
}
