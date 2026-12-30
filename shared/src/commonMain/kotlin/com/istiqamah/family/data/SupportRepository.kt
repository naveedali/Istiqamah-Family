package com.istiqamah.family.data

import com.istiqamah.family.domain.SupportAsk
import com.istiqamah.family.domain.SupportTip
import com.istiqamah.family.domain.TipOutcome
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlin.time.Clock
import kotlin.time.Instant

/** Optional tips and the gentle reminder about them, kept in the small key-value store. */
class SupportRepository(
    private val settings: SettingsStore,
    private val store: SupportStore,
    private val clock: Clock = Clock.System,
) {
    private var ask: SupportAsk = load()

    private val _reminderVisible = MutableStateFlow(false)
    /** Whether the dashboard shows the support card. Updated by [refreshReminder]. */
    val reminderVisible: StateFlow<Boolean> = _reminderVisible.asStateFlow()

    private val _hasTipped = MutableStateFlow(ask.tipped)
    val hasTipped: StateFlow<Boolean> = _hasTipped.asStateFlow()

    /** Call when the dashboard comes to the front. */
    fun refreshReminder() {
        val now = clock.now()
        if (ask.startsAt(now)) save(ask.copy(lastShownAt = now, dismissed = false))
        _reminderVisible.value = ask.stillShowing(now)
    }

    /** "Maybe later", or the parent opened the support screen from the card. */
    fun dismissReminder() = save(ask.copy(dismissed = true))

    val neverAsk: Boolean get() = ask.neverAsk

    /** From a backup: a parent who tipped, or asked not to be asked, isn't asked again on a new phone. */
    fun restore(tipped: Boolean, neverAsk: Boolean) {
        if (tipped) markTipped()
        if (neverAsk) neverAskAgain()
    }

    fun neverAskAgain() = save(ask.copy(neverAsk = true))

    suspend fun tips(): List<SupportTip> = store.tips()

    suspend fun buy(productId: String): TipOutcome {
        // Remembered first, so a tip paid just before the app is closed is still finished next time.
        settings.putLong(UNSETTLED, 1)
        val outcome = store.buy(productId)
        if (outcome == TipOutcome.THANKS) markTipped()
        if (outcome == TipOutcome.CANCELLED) settings.remove(UNSETTLED) else settle()
        return outcome
    }

    /** Runs while the app is open: finishes an interrupted tip and notices ones paid later. */
    suspend fun keepSettled() {
        if (settings.getLong(UNSETTLED) == 1L) settle()
        store.completedTips.collect { markTipped() }
    }

    private suspend fun settle() {
        if (store.settle()) settings.remove(UNSETTLED)
    }

    private fun markTipped() {
        save(ask.copy(tipped = true))
        _hasTipped.value = true
    }

    private fun load(): SupportAsk {
        val first = settings.getLong(FIRST_USED) ?: clock.now().toEpochMilliseconds().also { settings.putLong(FIRST_USED, it) }
        return SupportAsk(
            firstUsedAt = Instant.fromEpochMilliseconds(first),
            lastShownAt = settings.getLong(LAST_SHOWN)?.let(Instant::fromEpochMilliseconds),
            dismissed = settings.getLong(DISMISSED) == 1L,
            tipped = settings.getLong(TIPPED) == 1L,
            neverAsk = settings.getLong(NEVER_ASK) == 1L,
        )
    }

    private fun save(next: SupportAsk) {
        ask = next
        next.lastShownAt?.let { settings.putLong(LAST_SHOWN, it.toEpochMilliseconds()) }
        settings.putLong(DISMISSED, if (next.dismissed) 1 else 0)
        settings.putLong(TIPPED, if (next.tipped) 1 else 0)
        settings.putLong(NEVER_ASK, if (next.neverAsk) 1 else 0)
        _reminderVisible.value = next.stillShowing(clock.now())
    }

    companion object {
        const val FIRST_USED = "support_first_used_at"
        const val LAST_SHOWN = "support_last_shown_at"
        const val DISMISSED = "support_dismissed"
        const val TIPPED = "support_tipped"
        const val NEVER_ASK = "support_never_ask"
        const val UNSETTLED = "support_unsettled"
    }
}
