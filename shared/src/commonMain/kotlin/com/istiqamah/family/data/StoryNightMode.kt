package com.istiqamah.family.data

import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

/** Whether stories are read on dark pages. Remembered on this phone, for every child and every story. */
class StoryNightMode(private val store: SettingsStore) {
    private val _on = MutableStateFlow(store.getLong(KEY) == 1L)
    val on: StateFlow<Boolean> = _on.asStateFlow()

    fun set(on: Boolean) {
        store.putLong(KEY, if (on) 1 else 0)
        _on.value = on
    }

    private companion object {
        const val KEY = "story_night_mode"
    }
}
