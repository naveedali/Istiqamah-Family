package com.istiqamah.family.data

import com.istiqamah.family.domain.Prayer
import com.istiqamah.family.domain.ReminderSettings
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

/** Reminder settings in the small key-value store (no database change). */
class ReminderSettingsRepository(private val store: SettingsStore) {
    private val _settings = MutableStateFlow(load())
    val settings: StateFlow<ReminderSettings> = _settings.asStateFlow()

    private val _cardDismissed = MutableStateFlow(store.getLong(CARD_DISMISSED) == 1L)
    /** The dashboard's "turn on reminders" card, shown once until dismissed or permission is given. */
    val cardDismissed: StateFlow<Boolean> = _cardDismissed.asStateFlow()

    /** Whether the system permission prompt was already shown once; after that, the fix opens Settings. */
    var askedPermission: Boolean
        get() = store.getLong(ASKED) == 1L
        set(value) = store.putLong(ASKED, if (value) 1 else 0)

    fun update(settings: ReminderSettings) {
        store.putLong(ENABLED, if (settings.enabled) 1 else 0)
        store.putLong(PRAYERS, settings.prayers.fold(0L) { mask, p -> mask or (1L shl p.ordinal) })
        store.putLong(DELAY, settings.delayMinutes.toLong())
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
        )
    }

    companion object {
        const val ENABLED = "reminders_enabled"
        const val PRAYERS = "reminders_prayers"
        const val DELAY = "reminders_delay_minutes"
        const val CARD_DISMISSED = "reminders_card_dismissed"
        const val ASKED = "reminders_asked_permission"
    }
}
