package com.ankush.nearcall.core.network

import android.app.Activity
import android.content.Context
import com.android.billingclient.api.BillingClient
import com.android.billingclient.api.BillingClientStateListener
import com.android.billingclient.api.BillingFlowParams
import com.android.billingclient.api.BillingResult
import com.android.billingclient.api.ProductDetails
import com.android.billingclient.api.Purchase
import com.android.billingclient.api.PurchasesUpdatedListener
import com.android.billingclient.api.QueryProductDetailsParams
import com.android.billingclient.api.QueryPurchasesParams
import com.ankush.nearcall.core.model.NearCallPlans
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

sealed class BillingUiEvent {
    data object Idle : BillingUiEvent()
    data object Connecting : BillingUiEvent()
    data class Ready(val products: List<ProductDetails>) : BillingUiEvent()
    data class PurchasePendingServerVerification(val productId: String, val purchaseToken: String, val orderId: String?) : BillingUiEvent()
    data class Unavailable(val reason: String) : BillingUiEvent()
}

class PlayBillingManager(context: Context) : PurchasesUpdatedListener {
    private val _state = MutableStateFlow<BillingUiEvent>(BillingUiEvent.Idle)
    val state: StateFlow<BillingUiEvent> = _state.asStateFlow()

    private val billingClient: BillingClient = BillingClient.newBuilder(context.applicationContext)
        .setListener(this)
        .enablePendingPurchases()
        .build()

    fun connectAndQueryProducts() {
        if (billingClient.isReady) {
            querySubscriptions()
            return
        }
        _state.value = BillingUiEvent.Connecting
        billingClient.startConnection(object : BillingClientStateListener {
            override fun onBillingSetupFinished(result: BillingResult) {
                if (result.responseCode == BillingClient.BillingResponseCode.OK) {
                    querySubscriptions()
                } else {
                    _state.value = BillingUiEvent.Unavailable(
                        "Google Play Billing unavailable (${result.debugMessage.ifBlank { "Store check required" }})"
                    )
                }
            }

            override fun onBillingServiceDisconnected() {
                _state.value = BillingUiEvent.Unavailable("Google Play Billing service disconnected.")
            }
        })
    }

    private fun querySubscriptions() {
        val productList = NearCallPlans.all.map { plan ->
            QueryProductDetailsParams.Product.newBuilder()
                .setProductId(plan.playProductId)
                .setProductType(BillingClient.ProductType.SUBS)
                .build()
        }
        val params = QueryProductDetailsParams.newBuilder().setProductList(productList).build()
        billingClient.queryProductDetailsAsync(params) { result, details ->
            if (result.responseCode == BillingClient.BillingResponseCode.OK) {
                _state.value = BillingUiEvent.Ready(details)
            } else {
                _state.value = BillingUiEvent.Unavailable("Subscription SKUs not configured in Play Console yet.")
            }
        }
    }

    fun launchSubscriptionFlow(activity: Activity, productDetails: ProductDetails): Boolean {
        val offerToken = productDetails.subscriptionOfferDetails?.firstOrNull()?.offerToken ?: return false
        val productParams = BillingFlowParams.ProductDetailsParams.newBuilder()
            .setProductDetails(productDetails)
            .setOfferToken(offerToken)
            .build()
        val flowParams = BillingFlowParams.newBuilder()
            .setProductDetailsParamsList(listOf(productParams))
            .build()
        val result = billingClient.launchBillingFlow(activity, flowParams)
        return result.responseCode == BillingClient.BillingResponseCode.OK
    }

    fun restorePurchases() {
        if (!billingClient.isReady) {
            connectAndQueryProducts()
            return
        }
        val params = QueryPurchasesParams.newBuilder()
            .setProductType(BillingClient.ProductType.SUBS)
            .build()
        billingClient.queryPurchasesAsync(params) { result, purchases ->
            if (result.responseCode == BillingClient.BillingResponseCode.OK) {
                val active = purchases.firstOrNull { it.purchaseState == Purchase.PurchaseState.PURCHASED }
                if (active != null) {
                    _state.value = BillingUiEvent.PurchasePendingServerVerification(
                        productId = active.products.firstOrNull().orEmpty(),
                        purchaseToken = active.purchaseToken,
                        orderId = active.orderId
                    )
                } else {
                    _state.value = BillingUiEvent.Unavailable("No active Play subscription found to restore.")
                }
            }
        }
    }

    override fun onPurchasesUpdated(result: BillingResult, purchases: MutableList<Purchase>?) {
        if (result.responseCode == BillingClient.BillingResponseCode.OK && !purchases.isNullOrEmpty()) {
            val purchase = purchases.first()
            if (purchase.purchaseState == Purchase.PurchaseState.PURCHASED) {
                _state.value = BillingUiEvent.PurchasePendingServerVerification(
                    productId = purchase.products.firstOrNull().orEmpty(),
                    purchaseToken = purchase.purchaseToken,
                    orderId = purchase.orderId
                )
            }
        } else if (result.responseCode != BillingClient.BillingResponseCode.USER_CANCELED) {
            _state.value = BillingUiEvent.Unavailable(result.debugMessage.ifBlank { "Play purchase did not complete." })
        }
    }

    fun destroy() {
        billingClient.endConnection()
    }
}
