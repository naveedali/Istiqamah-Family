package com.istiqamah.family.di

import android.content.Context
import com.istiqamah.family.data.SettingsStore

/** Committed synchronously so the lock survives the app being swiped away straight after. */
class AndroidSettingsStore(context: Context) : SettingsStore {
    private val prefs = context.getSharedPreferences("istiqamah_family", Context.MODE_PRIVATE)

    override fun getLong(key: String): Long? = if (prefs.contains(key)) prefs.getLong(key, 0) else null
    override fun putLong(key: String, value: Long) {
        prefs.edit().putLong(key, value).commit()
    }
    override fun remove(key: String) {
        prefs.edit().remove(key).commit()
    }
}
