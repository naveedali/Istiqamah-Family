package com.istiqamah.family.ui.reminders

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.istiqamah.family.data.FamilyRepository
import com.istiqamah.family.data.ReminderScheduler
import com.istiqamah.family.data.ReminderSettingsRepository
import com.istiqamah.family.domain.ReminderSettings
import com.istiqamah.family.i18n.AppLanguage
import com.istiqamah.family.i18n.t
import com.istiqamah.family.ui.format.formatTime
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.mapLatest
import kotlinx.coroutines.flow.stateIn
import kotlinx.datetime.toLocalDateTime

@OptIn(kotlinx.coroutines.ExperimentalCoroutinesApi::class)
class ReminderSettingsViewModel(
    private val repository: ReminderSettingsRepository,
    private val scheduler: ReminderScheduler,
    family: FamilyRepository,
) : ViewModel() {
    val settings: StateFlow<ReminderSettings> = repository.settings

    /** "Next: Asr at 3:12 PM · Yusuf and Maryam", or null when nothing is planned. */
    val next: StateFlow<String?> = combine(repository.settings, family.family, AppLanguage.changes) { s, _, _ -> s }
        .mapLatest {
            scheduler.next()?.let { (r, zone) ->
                val prayer = r.prayer ?: return@let null
                val local = r.at.toLocalDateTime(zone)
                val time = formatTime(local.time)
                if (local.date == scheduler.today(zone)) t("Next: {0} at {1} · {2}", prayer.displayName, time, r.names)
                else t("Next: {0} tomorrow at {1} · {2}", prayer.displayName, time, r.names)
            }
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), null)

    fun update(settings: ReminderSettings) = repository.update(settings)
}
