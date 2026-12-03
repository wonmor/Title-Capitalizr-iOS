package com.orchestrsim.titlecapitalizr.billing

import com.orchestrsim.titlecase.StyleGuide
import com.orchestrsim.titlecase.TextTool

/**
 * Title Capitalizr Pro on Google Play. Product ids follow the sibling Orchestr apps (orchrpn_pro / orchrpn_lifetime):
 * one subscription `titlecapitalizr_pro` with base plans `monthly` (US$1.99) and `annual` (US$9.99, offer `trial-7d` =
 * 1 week free for new subscribers), and the one-time product `titlecapitalizr_lifetime` (US$19.99).
 * Prices shown in the app always come from Google Play. Pure Kotlin: unit-tested without Android.
 */
object ProGate {
    const val PRO_SUB = "titlecapitalizr_pro"
    const val LIFETIME = "titlecapitalizr_lifetime"
    const val BASE_MONTHLY = "monthly"
    const val BASE_ANNUAL = "annual"
    const val TRIAL_OFFER = "trial-7d"
    val ownProducts = listOf(PRO_SUB, LIFETIME)

    enum class State { PURCHASED, PENDING, OTHER }

    /** What the app needs to know about one Play purchase. */
    data class OwnedPurchase(val products: List<String>, val state: State, val acknowledged: Boolean = true)

    enum class Source { NONE, SUBSCRIPTION, LIFETIME }

    data class Entitlement(val source: Source, val pending: Boolean) {
        val isPro: Boolean get() = source != Source.NONE
    }

    /**
     * The entitlement decision. [live] is the current Play purchase list, or null when Play could not be asked (offline,
     * no Play services): then the last known ownership [cached] decides, so Pro survives an offline launch. Lifetime
     * wins over a subscription; pending purchases never unlock Pro but are reported.
     */
    fun decide(live: List<OwnedPurchase>?, cached: Set<String>): Entitlement {
        if (live == null) {
            return Entitlement(when {
                LIFETIME in cached -> Source.LIFETIME
                PRO_SUB in cached -> Source.SUBSCRIPTION
                else -> Source.NONE
            }, pending = false)
        }
        val owned = live.filter { it.state == State.PURCHASED }.flatMap { it.products }.toSet()
        val pending = live.any { p -> p.state == State.PENDING && p.products.any { it in ownProducts } }
        val source = when {
            LIFETIME in owned -> Source.LIFETIME
            PRO_SUB in owned -> Source.SUBSCRIPTION
            else -> Source.NONE
        }
        return Entitlement(source, pending)
    }

    /** Ownership to remember for the next offline launch (only Title Capitalizr's own products). */
    fun toCache(live: List<OwnedPurchase>): Set<String> =
        live.filter { it.state == State.PURCHASED }.flatMap { it.products }.filter { it in ownProducts }.toSet()

    /** Purchases that must be acknowledged within three days or Play refunds them. */
    fun needsAcknowledgement(p: OwnedPurchase) = p.state == State.PURCHASED && !p.acknowledged

    /** Paywall order: annual (with the trial) first, then monthly, then lifetime. */
    fun rank(productId: String, basePlanId: String?): Int = when {
        productId == PRO_SUB && basePlanId == BASE_ANNUAL -> 0
        productId == PRO_SUB && basePlanId == BASE_MONTHLY -> 1
        productId == LIFETIME -> 2
        else -> 9
    }

    fun title(productId: String, basePlanId: String?): String = when {
        productId == LIFETIME -> "Pro Lifetime"
        basePlanId == BASE_MONTHLY -> "Pro Monthly"
        else -> "Pro Yearly"
    }

    fun subtitle(productId: String, basePlanId: String?): String = when {
        productId == LIFETIME -> "Pay once, keep Pro. No subscription."
        basePlanId == BASE_MONTHLY -> "Every guide, compare, batch and documents. Cancel any time."
        else -> "The best value: every guide and every tool, a week free to start."
    }

    fun period(basePlanId: String?): String = when (basePlanId) {
        null -> "once"
        BASE_MONTHLY -> "a month"
        else -> "a year"
    }

    fun statusLabel(e: Entitlement): String = when (e.source) {
        Source.LIFETIME -> "Pro Lifetime"
        Source.SUBSCRIPTION -> "Pro subscription active"
        Source.NONE -> if (e.pending) "Purchase pending" else "Free"
    }

    fun trialLabel(iso: String): String = when (iso) {
        "P7D", "P1W" -> "1 week"
        "P3D" -> "3 days"
        "P14D", "P2W" -> "2 weeks"
        "P1M" -> "1 month"
        else -> iso.removePrefix("P").lowercase()
    }
}

/** Free vs Pro. Free: APA 7 and MLA 9 single titles, history, copy/share, 3 variant sets a day, the basic text tools. */
object Features {
    const val FREE_VARIANT_SETS_PER_DAY = 3

    enum class Feature(val label: String) {
        ALL_GUIDES("Every style guide"),
        COMPARE("Compare guides"),
        BATCH("Batch"),
        DOCUMENT("Document mode"),
        DICTIONARY("Custom dictionary"),
        EXPORT("Export files"),
        UNLIMITED_VARIANTS("Unlimited variants"),
        ALL_TOOLS("Every text tool"),
        PROCESS_TEXT_ALL_GUIDES("Title Case menu in every guide"),
    }

    fun allowed(f: Feature, isPro: Boolean): Boolean = isPro

    fun guideAllowed(g: StyleGuide, isPro: Boolean) = isPro || g.isFree
    fun toolAllowed(t: TextTool, isPro: Boolean) = isPro || t.isFree

    /** The guide actually used: a locked choice falls back to a free one (MLA for humanities-style picks, else APA). */
    fun effectiveGuide(wanted: StyleGuide, isPro: Boolean): StyleGuide = when {
        guideAllowed(wanted, isPro) -> wanted
        wanted == StyleGuide.CHICAGO || wanted == StyleGuide.HARVARD -> StyleGuide.MLA
        else -> StyleGuide.APA
    }

    /** Variant sets left today; null = unlimited. [usedDay] is the day the [used] count belongs to. */
    fun variantSetsLeft(isPro: Boolean, today: String, usedDay: String?, used: Int): Int? {
        if (isPro) return null
        val n = if (usedDay == today) used else 0
        return (FREE_VARIANT_SETS_PER_DAY - n).coerceAtLeast(0)
    }
}
