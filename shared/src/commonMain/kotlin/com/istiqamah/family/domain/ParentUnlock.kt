package com.istiqamah.family.domain

import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlin.time.Clock
import kotlin.time.Duration
import kotlin.time.Duration.Companion.minutes
import kotlin.time.Instant

/**
 * After the parent PIN, parent actions stay unlocked for [window] since the last one, so a
 * parent isn't asked again and again. Memory only: it ends when kid mode opens, when the app
 * goes to the background, or when the time runs out. Leaving kid mode always asks.
 */
class ParentUnlock(private val clock: Clock = Clock.System, val window: Duration = WINDOW) {
    private val _until = MutableStateFlow<Instant?>(null)

    /** When the unlock ends, or null while locked. */
    val until: StateFlow<Instant?> = _until.asStateFlow()

    fun isUnlocked(): Boolean {
        val until = _until.value ?: return false
        if (clock.now() < until) return true
        _until.value = null
        return false
    }

    /** After a correct PIN. */
    fun unlock() {
        _until.value = clock.now() + window
    }

    /** Runs a parent action without the PIN if still unlocked, and restarts the 5 minutes. */
    fun tryPass(): Boolean {
        if (!isUnlocked()) return false
        unlock()
        return true
    }

    fun lock() {
        _until.value = null
    }

    companion object {
        val WINDOW: Duration = 5.minutes
    }
}

/** How the Quran screen treats the tab being looked at, compared with the child's daily plan. */
data class QuranTabState(
    val viewed: QuranMode,
    val plan: QuranMode,
) {
    /** The tab that is the daily plan: logging works and kid mode shows it. */
    val isCurrentPlan: Boolean get() = viewed == plan

    /** Any other tab can be looked at freely; its progress is kept but not logged from here. */
    val canLog: Boolean get() = isCurrentPlan

    fun changeLabel(childName: String): String? = if (isCurrentPlan) null else "Make ${viewed.title} $childName's daily plan"

    fun confirmText(childName: String): String =
        "Kid mode and the dashboard will show ${viewed.title} from now on. " +
            "$childName's progress in Qaida, Reading and Hifz is all kept, so you can switch back any time."
}

private val QuranMode.title: String
    get() = when (this) {
        QuranMode.QAIDA -> "Qaida"
        QuranMode.READING -> "Reading"
        QuranMode.HIFZ -> "Hifz"
    }
