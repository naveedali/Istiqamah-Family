package com.istiqamah.family.di

import com.istiqamah.family.data.SettingsStore
import platform.Foundation.NSUserDefaults

class IosSettingsStore(private val defaults: NSUserDefaults = NSUserDefaults.standardUserDefaults) : SettingsStore {
    override fun getLong(key: String): Long? = if (defaults.objectForKey(key) != null) defaults.integerForKey(key) else null
    override fun putLong(key: String, value: Long) = defaults.setInteger(value, key)
    override fun remove(key: String) = defaults.removeObjectForKey(key)
}
