package com.istiqamah.family.data

/** A tiny key-value store kept outside the database: SharedPreferences, NSUserDefaults, or a file on the JVM. */
interface SettingsStore {
    fun getLong(key: String): Long?
    fun putLong(key: String, value: Long)
    fun remove(key: String)
}

/**
 * Remembers that kid mode is open, so closing the app from the recent-apps screen can't be used
 * to reach the parent dashboard. Only leaving through the parent PIN clears it.
 */
class KidModeLock(private val store: SettingsStore) {
    fun enter(childId: Long) = store.putLong(KEY, childId)

    /** Call only after the parent PIN was entered. */
    fun leave() = store.remove(KEY)

    val lockedChildId: Long? get() = store.getLong(KEY)

    /**
     * The child to reopen in kid mode, if any. A lock for a child who no longer exists is
     * cleared, so the app opens on the dashboard instead.
     */
    suspend fun startChild(childExists: suspend (Long) -> Boolean): Long? {
        val id = lockedChildId ?: return null
        if (childExists(id)) return id
        leave()
        return null
    }

    companion object {
        const val KEY = "kid_mode_child_id"
    }
}

/** For tests and previews. */
class InMemorySettingsStore : SettingsStore {
    private val values = mutableMapOf<String, Long>()
    override fun getLong(key: String): Long? = values[key]
    override fun putLong(key: String, value: Long) {
        values[key] = value
    }
    override fun remove(key: String) {
        values.remove(key)
    }
}
