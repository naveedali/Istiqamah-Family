package com.istiqamah.family.support

import android.app.Activity
import android.content.Context
import com.android.billingclient.api.BillingClient
import com.android.billingclient.api.BillingClient.BillingResponseCode
import com.android.billingclient.api.BillingClient.ProductType
import com.android.billingclient.api.BillingClientStateListener
import com.android.billingclient.api.BillingFlowParams
import com.android.billingclient.api.BillingResult
import com.android.billingclient.api.ConsumeParams
import com.android.billingclient.api.PendingPurchasesParams
import com.android.billingclient.api.ProductDetails
import com.android.billingclient.api.Purchase
import com.android.billingclient.api.QueryProductDetailsParams
import com.android.billingclient.api.QueryPurchasesParams
import com.android.billingclient.api.consumePurchase
import com.android.billingclient.api.queryProductDetails
import com.android.billingclient.api.queryPurchasesAsync
import com.istiqamah.family.data.SupportStore
import com.istiqamah.family.domain.SupportTier
import com.istiqamah.family.domain.SupportTip
import com.istiqamah.family.domain.TipOutcome
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext

/**
 * Tips through Google Play Billing. Each tip is a consumable, so a parent can tip again.
 * A paid tip must be consumed within three days or Google refunds it: [settle] does that.
 */
class PlaySupportStore(private val context: Context) : SupportStore {
    /** Set by the activity: Google Play's payment sheet opens on top of it. */
    var activity: Activity? = null

    private val completed = MutableSharedFlow<String>(replay = 1)
    override val completedTips: Flow<String> = completed

    private var details: Map<String, ProductDetails> = emptyMap()
    private var waiting: CompletableDeferred<TipOutcome>? = null
    private val connecting = Mutex()

    private val client: BillingClient by lazy {
        BillingClient.newBuilder(context)
            .setListener { result, purchases -> onPurchases(result, purchases.orEmpty()) }
            .enablePendingPurchases(PendingPurchasesParams.newBuilder().enableOneTimeProducts().build())
            .enableAutoServiceReconnection()
            .build()
    }

    override suspend fun tips(): List<SupportTip> = withContext(Dispatchers.Main) {
        if (!connect()) return@withContext emptyList()
        val products = SupportTier.entries.map {
            QueryProductDetailsParams.Product.newBuilder().setProductId(it.productId).setProductType(ProductType.INAPP).build()
        }
        val result = client.queryProductDetails(QueryProductDetailsParams.newBuilder().setProductList(products).build())
        details = result.productDetailsList.orEmpty().associateBy { it.productId }
        SupportTier.entries.mapNotNull { tier ->
            details[tier.productId]?.offer()?.let { SupportTip(tier.productId, it.formattedPrice) }
        }
    }

    override suspend fun buy(productId: String): TipOutcome = withContext(Dispatchers.Main) {
        val product = details[productId]
        val owner = activity
        if (product == null || owner == null || !connect()) return@withContext TipOutcome.FAILED
        val item = BillingFlowParams.ProductDetailsParams.newBuilder().setProductDetails(product)
            .apply { product.offer()?.offerToken?.let(::setOfferToken) }
            .build()
        val answer = CompletableDeferred<TipOutcome>()
        waiting = answer
        val launched = client.launchBillingFlow(owner, BillingFlowParams.newBuilder().setProductDetailsParamsList(listOf(item)).build())
        if (launched.responseCode != BillingResponseCode.OK) answer.complete(launched.outcome())
        try {
            answer.await()
        } finally {
            waiting = null
        }
    }

    override suspend fun settle(): Boolean = withContext(Dispatchers.Main) {
        if (!connect()) return@withContext false
        val owned = client.queryPurchasesAsync(QueryPurchasesParams.newBuilder().setProductType(ProductType.INAPP).build())
        if (owned.billingResult.responseCode != BillingResponseCode.OK) return@withContext false
        // A pending purchase stays unfinished until it is paid, so it is looked at again next time.
        owned.purchasesList.map { purchase ->
            if (purchase.purchaseState != Purchase.PurchaseState.PURCHASED) return@map false
            completed.emit(purchase.products.first())
            val consumed = client.consumePurchase(ConsumeParams.newBuilder().setPurchaseToken(purchase.purchaseToken).build())
            consumed.billingResult.responseCode == BillingResponseCode.OK
        }.all { it }
    }

    private fun onPurchases(result: BillingResult, purchases: List<Purchase>) {
        val outcome = when {
            result.responseCode != BillingResponseCode.OK -> result.outcome()
            purchases.any { it.purchaseState == Purchase.PurchaseState.PURCHASED } -> TipOutcome.THANKS
            else -> TipOutcome.PENDING
        }
        val answer = waiting
        if (answer != null) {
            answer.complete(outcome)
        } else if (outcome == TipOutcome.THANKS) {
            completed.tryEmit(purchases.first().products.first())
        }
    }

    private fun BillingResult.outcome() =
        if (responseCode == BillingResponseCode.USER_CANCELED) TipOutcome.CANCELLED else TipOutcome.FAILED

    private fun ProductDetails.offer() = oneTimePurchaseOfferDetailsList?.firstOrNull() ?: oneTimePurchaseOfferDetails

    private suspend fun connect(): Boolean = connecting.withLock {
        if (client.isReady) return true
        val ready = CompletableDeferred<Boolean>()
        client.startConnection(
            object : BillingClientStateListener {
                override fun onBillingSetupFinished(result: BillingResult) {
                    ready.complete(result.responseCode == BillingResponseCode.OK)
                }

                override fun onBillingServiceDisconnected() {
                    ready.complete(false)
                }
            },
        )
        ready.await()
    }
}
