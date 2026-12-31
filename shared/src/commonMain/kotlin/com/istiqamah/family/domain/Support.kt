package com.istiqamah.family.domain

import com.istiqamah.family.i18n.msg
import com.istiqamah.family.i18n.t
import kotlin.time.Duration
import kotlin.time.Duration.Companion.days
import kotlin.time.Instant

/** When the dashboard may ask a parent to support the app. All the timing lives here. */
object SupportTiming {
    /** Families use the app for a month before the first ask. */
    val FIRST_AFTER: Duration = 30.days

    /** At most one ask in this span, counted from when the last one first appeared. */
    val REPEAT_AFTER: Duration = 90.days

    /** An ask nobody responds to goes away by itself. */
    val VISIBLE_FOR: Duration = 7.days
}

/** The three optional tips. [productId] must match the products in Play Console and App Store Connect. */
enum class SupportTier(val productId: String, val emoji: String, private val english: String) {
    SMALL("support_small", "☕", msg("A cup of tea")),
    MEDIUM("support_medium", "🌴", msg("A box of dates")),
    LARGE("support_large", "🏮", msg("A lantern")),
    ;

    val title: String get() = t(english)

    companion object {
        fun of(productId: String): SupportTier? = entries.firstOrNull { it.productId == productId }
    }
}

/** A tip the store can sell now. [price] is the store's own text, in the parent's currency. */
data class SupportTip(val productId: String, val price: String)

enum class TipOutcome {
    /** Paid. */
    THANKS,

    /** The store is waiting, for example for a cash payment or a family organiser's approval. */
    PENDING,
    CANCELLED,
    FAILED,
}

/** What is remembered about asking. A tip or "Don't ask again" ends the asking for good. */
data class SupportAsk(
    val firstUsedAt: Instant,
    val lastShownAt: Instant? = null,
    /** "Maybe later" was tapped on the last ask. */
    val dismissed: Boolean = false,
    val tipped: Boolean = false,
    val neverAsk: Boolean = false,
) {
    val stopped: Boolean get() = tipped || neverAsk

    /** A new ask should start now. */
    fun startsAt(now: Instant): Boolean = when {
        stopped -> false
        lastShownAt == null -> now - firstUsedAt >= SupportTiming.FIRST_AFTER
        else -> now - lastShownAt >= SupportTiming.REPEAT_AFTER
    }

    /** The ask that already started is still up. */
    fun stillShowing(now: Instant): Boolean =
        !stopped && !dismissed && lastShownAt != null && now - lastShownAt < SupportTiming.VISIBLE_FOR
}
