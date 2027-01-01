package com.istiqamah.family.data

import com.istiqamah.family.domain.Prayer
import com.istiqamah.family.domain.ReminderSettings
import com.istiqamah.family.domain.TipFrequency
import com.istiqamah.family.domain.TipTime
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.datetime.LocalDate

/** Reminder settings in the small key-value store (no database change). */
class ReminderSettingsRepository(private val store: SettingsStore) {
    private val _settings = MutableStateFlow(load())
    val settings: StateFlow<ReminderSettings> = _settings.asStateFlow()

    private val _cardDismissed = MutableStateFlow(store.getLong(CARD_DISMISSED) == 1L)
    /** The dashboard's "turn on reminders" card, shown once until dismissed or permission is given. */
    val cardDismissed: StateFlow<Boolean> = _cardDismissed.asStateFlow()

    private val _lastOpened = MutableStateFlow(store.getLong(LAST_OPENED)?.let(LocalDate::fromEpochDays))
    /** The day the app was last opened, so a tip after some quiet days can be a kind one. */
    val lastOpened: StateFlow<LocalDate?> = _lastOpened.asStateFlow()

    fun markOpened(today: LocalDate) {
        store.putLong(LAST_OPENED, today.toEpochDays())
        _lastOpened.value = today
    }

    /** Whether the system permission prompt was already shown once; after that, the fix opens Settings. */
    var askedPermission: Boolean
        get() = store.getLong(ASKED) == 1L
        set(value) = store.putLong(ASKED, if (value) 1 else 0)

    fun update(settings: ReminderSettings) {
        store.putLong(ENABLED, if (settings.enabled) 1 else 0)
        store.putLong(PRAYERS, settings.prayers.fold(0L) { mask, p -> mask or (1L shl p.ordinal) })
        store.putLong(DELAY, settings.delayMinutes.toLong())
        store.putLong(TIPS, settings.tips.ordinal.toLong())
        store.putLong(TIP_TIME, settings.tipTime.ordinal.toLong())
        _settings.value = settings
    }

    fun dismissCard() {
        store.putLong(CARD_DISMISSED, 1)
        _cardDismissed.value = true
    }

    private fun load(): ReminderSettings {
        val defaults = ReminderSettings()
        val mask = store.getLong(PRAYERS)
        return ReminderSettings(
            enabled = store.getLong(ENABLED)?.let { it == 1L } ?: defaults.enabled,
            prayers = mask?.let { m -> Prayer.entries.filter { m and (1L shl it.ordinal) != 0L }.toSet() } ?: defaults.prayers,
            delayMinutes = store.getLong(DELAY)?.toInt()?.takeIf { it in ReminderSettings.DELAYS } ?: defaults.delayMinutes,
            tips = store.getLong(TIPS)?.let { TipFrequency.entries.getOrNull(it.toInt()) } ?: defaults.tips,
            tipTime = store.getLong(TIP_TIME)?.let { TipTime.entries.getOrNull(it.toInt()) } ?: defaults.tipTime,
        )
    }

    companion object {
        const val ENABLED = "reminders_enabled"
        const val PRAYERS = "reminders_prayers"
        const val DELAY = "reminders_delay_minutes"
        const val TIPS = "reminders_tips"
        const val TIP_TIME = "reminders_tip_time"
        const val LAST_OPENED = "app_last_opened_day"
        const val CARD_DISMISSED = "reminders_card_dismissed"
        const val ASKED = "reminders_asked_permission"
    }
}
