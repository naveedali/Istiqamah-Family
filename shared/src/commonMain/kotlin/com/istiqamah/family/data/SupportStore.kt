package com.istiqamah.family.data

import com.istiqamah.family.domain.SupportTip
import com.istiqamah.family.domain.TipOutcome
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.emptyFlow

/** The phone's own store: Play Billing on Android, StoreKit 2 on iOS. */
interface SupportStore {
    /** Tips paid for outside [buy], such as a pending payment that went through later. */
    val completedTips: Flow<String>

    /** The tips the store can sell now. Empty when the products aren't set up or the store can't be reached. */
    suspend fun tips(): List<SupportTip>

    /** Opens the store's payment sheet and waits for it to close. */
    suspend fun buy(productId: String): TipOutcome

    /**
     * Finishes any paid tip the app hasn't confirmed to the store, because stores refund those.
     * Returns true when nothing is left to finish.
     */
    suspend fun settle(): Boolean
}

/** Where there is no store (the JVM target). The screen then says tips aren't available yet. */
class NoSupportStore : SupportStore {
    override val completedTips: Flow<String> = emptyFlow()
    override suspend fun tips(): List<SupportTip> = emptyList()
    override suspend fun buy(productId: String): TipOutcome = TipOutcome.FAILED
    override suspend fun settle(): Boolean = true
}
