package com.istiqamah.family.support

import com.istiqamah.family.data.SupportStore
import com.istiqamah.family.domain.SupportTier
import com.istiqamah.family.domain.SupportTip
import com.istiqamah.family.domain.TipOutcome
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlin.coroutines.resume

/**
 * StoreKit 2 is Swift only, so the app's Swift side (StoreKitTips.swift) implements this.
 * Every callback must be called exactly once, on the main thread.
 */
interface StoreKitBridge {
    fun loadTips(productIds: List<String>, onResult: (List<SupportTip>) -> Unit)
    fun buy(productId: String, onResult: (TipOutcome) -> Unit)

    /** Finishes paid tips left over from an earlier run, then calls back. */
    fun settle(onDone: () -> Unit)

    /** [listener] hears about tips paid outside [buy], such as one approved through Ask to Buy. */
    fun listen(listener: (String) -> Unit)
}

class StoreKitSupportStore(private val bridge: StoreKitBridge) : SupportStore {
    private val completed = MutableSharedFlow<String>(replay = 1)
    override val completedTips: Flow<String> = completed

    init {
        bridge.listen { completed.tryEmit(it) }
    }

    override suspend fun tips(): List<SupportTip> = suspendCancellableCoroutine { c ->
        bridge.loadTips(SupportTier.entries.map { it.productId }) { tips -> if (c.isActive) c.resume(tips) }
    }

    override suspend fun buy(productId: String): TipOutcome = suspendCancellableCoroutine { c ->
        bridge.buy(productId) { outcome -> if (c.isActive) c.resume(outcome) }
    }

    /** StoreKit reports pending payments through [StoreKitBridge.listen], so nothing is ever left over here. */
    override suspend fun settle(): Boolean = suspendCancellableCoroutine { c ->
        bridge.settle { if (c.isActive) c.resume(true) }
    }
}
