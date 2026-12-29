package com.istiqamah.family.di

import com.istiqamah.family.data.SettingsStore
import java.io.File
import java.util.Properties

/** A properties file, for the JVM target. */
class FileSettingsStore(private val file: File) : SettingsStore {
    private fun load() = Properties().apply { if (file.exists()) file.inputStream().use { load(it) } }
    private fun save(props: Properties) {
        file.parentFile?.mkdirs()
        file.outputStream().use { props.store(it, null) }
    }

    override fun getLong(key: String): Long? = load().getProperty(key)?.toLongOrNull()
    override fun putLong(key: String, value: Long) = save(load().apply { setProperty(key, value.toString()) })
    override fun remove(key: String) {
        save(load().apply { remove(key) })
    }
}
