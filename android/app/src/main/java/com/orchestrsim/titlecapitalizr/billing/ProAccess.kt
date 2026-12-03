package com.orchestrsim.titlecapitalizr.billing

import android.app.Activity
import android.content.Context
import android.util.Log
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import com.android.billingclient.api.AcknowledgePurchaseParams
import com.android.billingclient.api.BillingClient
import com.android.billingclient.api.BillingClient.BillingResponseCode
import com.android.billingclient.api.BillingClientStateListener
import com.android.billingclient.api.BillingFlowParams
import com.android.billingclient.api.BillingResult
import com.android.billingclient.api.PendingPurchasesParams
import com.android.billingclient.api.ProductDetails
import com.android.billingclient.api.Purchase
import com.android.billingclient.api.PurchasesUpdatedListener
import com.android.billingclient.api.QueryProductDetailsParams
import com.android.billingclient.api.QueryPurchasesParams
import com.android.billingclient.api.acknowledgePurchase
import com.android.billingclient.api.queryProductDetails
import com.android.billingclient.api.queryPurchasesAsync
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch
import kotlinx.coroutines.withTimeoutOrNull

data class PlanRow(
    val productId: String, val basePlanId: String?, val offerToken: String?,
    val title: String, val subtitle: String, val price: String, val period: String,
    /** For example "1 week free, then" (shown before the price). */
    val trial: String? = null,
)

enum class ProLoad { Idle, Loading, Ready, Unavailable }

data class ProUi(
    val entitlement: ProGate.Entitlement = ProGate.Entitlement(ProGate.Source.NONE, false),
    val rows: List<PlanRow> = emptyList(),
    val load: ProLoad = ProLoad.Idle,
    val message: String? = null,
    val busy: Boolean = false,
    /** Debug builds only: forces Pro on or off for tests and store screenshots. */
    val debugOverride: Boolean? = null,
) {
    val isPro: Boolean get() = debugOverride ?: entitlement.isPro
    val status: String get() = if (debugOverride == true) "Pro Lifetime" else ProGate.statusLabel(entitlement)
}

/** Google Play Billing. The only network use in the app; everything else stays on the device. */
class ProAccess(context: Context) : PurchasesUpdatedListener {
    var ui by mutableStateOf(ProUi())
        private set

    private val appContext = context.applicationContext
    private val prefs = appContext.getSharedPreferences("titlecapitalizr_pro", Context.MODE_PRIVATE)
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
    private val details = mutableMapOf<String, ProductDetails>()
    private var cached: Set<String> = prefs.getStringSet("owned", emptySet())!!.toSet()
    private var started = false

    init { ui = ui.copy(entitlement = ProGate.decide(null, cached)) }

    fun setDebugOverride(v: Boolean?) { ui = ui.copy(debugOverride = v) }

    private val client: BillingClient? = runCatching {
        BillingClient.newBuilder(appContext)
            .setListener(this)
            .enablePendingPurchases(PendingPurchasesParams.newBuilder().enableOneTimeProducts().enablePrepaidPlans().build())
            .enableAutoServiceReconnection()
            .build()
    }.onFailure { Log.w(TAG, "Billing client unavailable", it) }.getOrNull()

    /** Launch: entitlement from cached ownership, then live purchases and prices. Safe to call again. */
    fun start() {
        val c = client ?: run { ui = ui.copy(load = ProLoad.Unavailable, message = "Google Play isn't available on this device."); return }
        if (started && c.isReady) { scope.launch { refreshPurchases(); loadProducts() }; return }
        started = true
        ui = ui.copy(load = ProLoad.Loading)
        runCatching {
            c.startConnection(object : BillingClientStateListener {
                override fun onBillingSetupFinished(result: BillingResult) {
                    scope.launch {
                        if (result.responseCode != BillingResponseCode.OK) {
                            ui = ui.copy(load = ProLoad.Unavailable, message = "Google Play says: ${reason(result.responseCode)}.")
                            return@launch
                        }
                        runCatching { refreshPurchases(); loadProducts() }
                            .onFailure { Log.w(TAG, "billing", it); ui = ui.copy(load = ProLoad.Unavailable) }
                    }
                }
                override fun onBillingServiceDisconnected() {}
            })
        }.onFailure { ui = ui.copy(load = ProLoad.Unavailable, message = "Google Play isn't reachable on this device.") }
    }

    fun retry() { started = false; start() }

    private suspend fun loadProducts() {
        val c = client ?: return
        ui = ui.copy(load = ProLoad.Loading)
        val subsParams = QueryProductDetailsParams.newBuilder().setProductList(listOf(
            QueryProductDetailsParams.Product.newBuilder().setProductId(ProGate.PRO_SUB).setProductType(BillingClient.ProductType.SUBS).build(),
        )).build()
        val inappParams = QueryProductDetailsParams.newBuilder().setProductList(listOf(
            QueryProductDetailsParams.Product.newBuilder().setProductId(ProGate.LIFETIME).setProductType(BillingClient.ProductType.INAPP).build(),
        )).build()
        val subs = withTimeoutOrNull(25_000) { c.queryProductDetails(subsParams) }
        val inapp = withTimeoutOrNull(25_000) { c.queryProductDetails(inappParams) }
        if (subs == null && inapp == null) { ui = ui.copy(load = ProLoad.Unavailable, message = "Google Play did not return the plans in time."); return }
        details.clear()
        val rows = ArrayList<PlanRow>()
        for (d in subs?.productDetailsList.orEmpty()) {
            details[d.productId] = d
            val offers = d.subscriptionOfferDetails.orEmpty()
            for (base in listOf(ProGate.BASE_ANNUAL, ProGate.BASE_MONTHLY)) {
                val forBase = offers.filter { it.basePlanId == base }
                val baseOffer = forBase.firstOrNull { it.offerId == null } ?: continue
                val trial = if (base == ProGate.BASE_ANNUAL)
                    forBase.firstOrNull { it.offerId == ProGate.TRIAL_OFFER && it.pricingPhases.pricingPhaseList.any { p -> p.priceAmountMicros == 0L } } else null
                val chosen = trial ?: baseOffer
                val phase = chosen.pricingPhases.pricingPhaseList.lastOrNull() ?: continue
                val trialText = trial?.pricingPhases?.pricingPhaseList?.firstOrNull { it.priceAmountMicros == 0L }
                    ?.let { "${ProGate.trialLabel(it.billingPeriod)} free, then" }
                rows += PlanRow(d.productId, base, chosen.offerToken, ProGate.title(d.productId, base), ProGate.subtitle(d.productId, base),
                    phase.formattedPrice, ProGate.period(base), trialText)
            }
        }
        for (d in inapp?.productDetailsList.orEmpty()) {
            details[d.productId] = d
            val o = d.oneTimePurchaseOfferDetails ?: continue
            rows += PlanRow(d.productId, null, null, ProGate.title(d.productId, null), ProGate.subtitle(d.productId, null),
                o.formattedPrice, ProGate.period(null))
        }
        rows.sortBy { ProGate.rank(it.productId, it.basePlanId) }
        ui = ui.copy(rows = rows, load = if (rows.isEmpty()) ProLoad.Unavailable else ProLoad.Ready,
            message = if (rows.isEmpty()) "Google Play returned no plans yet. Try again later." else ui.message)
    }

    private fun Purchase.toOwned() = ProGate.OwnedPurchase(products, when (purchaseState) {
        Purchase.PurchaseState.PURCHASED -> ProGate.State.PURCHASED
        Purchase.PurchaseState.PENDING -> ProGate.State.PENDING
        else -> ProGate.State.OTHER
    }, isAcknowledged)

    private suspend fun refreshPurchases() {
        val c = client ?: return
        val subs = c.queryPurchasesAsync(QueryPurchasesParams.newBuilder().setProductType(BillingClient.ProductType.SUBS).build())
        val inapp = c.queryPurchasesAsync(QueryPurchasesParams.newBuilder().setProductType(BillingClient.ProductType.INAPP).build())
        if (subs.billingResult.responseCode != BillingResponseCode.OK || inapp.billingResult.responseCode != BillingResponseCode.OK) return
        val all = subs.purchasesList + inapp.purchasesList
        for (p in all) if (ProGate.needsAcknowledgement(p.toOwned())) acknowledge(p)
        val owned = all.map { it.toOwned() }
        cached = ProGate.toCache(owned)
        prefs.edit().putStringSet("owned", cached).apply()
        ui = ui.copy(entitlement = ProGate.decide(owned, cached))
    }

    private suspend fun acknowledge(p: Purchase) {
        val c = client ?: return
        runCatching { c.acknowledgePurchase(AcknowledgePurchaseParams.newBuilder().setPurchaseToken(p.purchaseToken).build()) }
    }

    fun buy(activity: Activity, row: PlanRow) {
        val c = client
        val d = details[row.productId]
        if (c == null || d == null) { ui = ui.copy(message = "That plan isn't available right now."); return }
        val pdp = BillingFlowParams.ProductDetailsParams.newBuilder().setProductDetails(d).apply { row.offerToken?.let { setOfferToken(it) } }.build()
        ui = ui.copy(busy = true, message = null)
        val r = runCatching { c.launchBillingFlow(activity, BillingFlowParams.newBuilder().setProductDetailsParamsList(listOf(pdp)).build()) }.getOrNull()
        if (r?.responseCode != BillingResponseCode.OK) ui = ui.copy(busy = false, message = "Google Play says: ${reason(r?.responseCode ?: BillingResponseCode.ERROR)}.")
    }

    override fun onPurchasesUpdated(result: BillingResult, list: MutableList<Purchase>?) {
        scope.launch {
            ui = ui.copy(busy = false)
            when (result.responseCode) {
                BillingResponseCode.OK -> {
                    refreshPurchases()
                    if (list.orEmpty().any { it.purchaseState == Purchase.PurchaseState.PENDING })
                        ui = ui.copy(message = "Your purchase is pending. Pro unlocks as soon as Google Play confirms it.")
                    else if (ui.isPro) ui = ui.copy(message = "Thank you. Every guide and tool is unlocked.")
                }
                BillingResponseCode.USER_CANCELED -> {}
                BillingResponseCode.ITEM_ALREADY_OWNED -> refreshPurchases()
                else -> ui = ui.copy(message = "The purchase didn't go through (${reason(result.responseCode)}). Nothing was charged.")
            }
        }
    }

    /** Restore purchases: asks Play again for this Google account's purchases. */
    fun restore() {
        scope.launch {
            ui = ui.copy(busy = true, message = null)
            if (client?.isReady == true) runCatching { refreshPurchases() } else retry()
            ui = ui.copy(busy = false, message = if (ui.isPro) "Purchases restored: ${ui.status}."
                else "No Title Capitalizr Pro purchase was found on this Google account.")
        }
    }

    fun dismissMessage() { ui = ui.copy(message = null) }

    companion object {
        private const val TAG = "ProAccess"
        fun reason(code: Int): String = when (code) {
            BillingResponseCode.SERVICE_DISCONNECTED, BillingResponseCode.SERVICE_UNAVAILABLE,
            BillingResponseCode.NETWORK_ERROR -> "no connection to Google Play"
            BillingResponseCode.BILLING_UNAVAILABLE -> "Google Play billing isn't available on this device or account"
            BillingResponseCode.FEATURE_NOT_SUPPORTED -> "this device's Google Play doesn't support in-app purchases"
            BillingResponseCode.DEVELOPER_ERROR -> "the plans aren't set up for this build yet"
            BillingResponseCode.ITEM_UNAVAILABLE -> "this plan isn't available in your country"
            BillingResponseCode.ITEM_ALREADY_OWNED -> "you already own this"
            else -> "Google Play returned an error"
        }
    }
}
