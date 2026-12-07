package com.wordverse.game

import androidx.activity.ComponentActivity
import androidx.credentials.CredentialManager
import androidx.credentials.GetCredentialRequest
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.lifecycleScope
import com.android.billingclient.api.BillingClient
import com.android.billingclient.api.BillingClientStateListener
import com.android.billingclient.api.BillingFlowParams
import com.android.billingclient.api.BillingResult
import com.android.billingclient.api.PendingPurchasesParams
import com.android.billingclient.api.ProductDetails
import com.android.billingclient.api.Purchase
import com.android.billingclient.api.QueryProductDetailsParams
import com.android.billingclient.api.QueryPurchasesParams
import com.google.android.libraries.identity.googleid.GetSignInWithGoogleOption
import com.google.android.libraries.identity.googleid.GoogleIdTokenCredential
import com.google.firebase.FirebaseApp
import com.google.firebase.appcheck.FirebaseAppCheck
import com.google.firebase.appcheck.debug.DebugAppCheckProviderFactory
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.GoogleAuthProvider
import com.google.firebase.functions.FirebaseFunctions
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch

class CloudStore(private val activity: ComponentActivity) {
    private val model = MutableStateFlow(Storefront())
    val state = model.asStateFlow()
    private val products = linkedMapOf<String, ProductDetails>()
    private val skuNames = linkedMapOf("coins_500" to "500 cloud coins", "coins_1500" to "1,500 cloud coins",
        "coins_5000" to "5,000 cloud coins", "coins_12000" to "12,000 cloud coins",
        "coins_30000" to "30,000 cloud coins", "remove_forced_ads" to "Remove forced ads")
    private val functions: FirebaseFunctions?
    private val auth: FirebaseAuth?
    private val webClient: String
    private var accountBinding: String? = null
    private var billing: BillingClient? = null
    private var closed = false

    init {
        val id = activity.resources.getIdentifier("wordverse_google_web_client_id", "string", activity.packageName)
        webClient = if (id == 0) "" else activity.getString(id)
        val app = FirebaseApp.initializeApp(activity)
        if (app == null || webClient.isBlank()) {
            functions = null
            auth = null
        } else {
            FirebaseAppCheck.getInstance(app).installAppCheckProviderFactory(DebugAppCheckProviderFactory.getInstance())
            functions = FirebaseFunctions.getInstance(app)
            auth = FirebaseAuth.getInstance(app)
            model.value = Storefront(enabled = true, message = "Staging purchases use Play license-test accounts.")
            if (auth.currentUser != null) bind()
        }
    }

    fun signIn() {
        val firebase = auth ?: return
        if (closed || model.value.busy || !resumed()) return
        update("Waiting for Google sign-in…", busy = true)
        activity.lifecycleScope.launch {
            try {
                val option = GetSignInWithGoogleOption.Builder(webClient).build()
                val request = GetCredentialRequest.Builder().addCredentialOption(option).build()
                val credential = CredentialManager.create(activity).getCredential(activity, request).credential
                val id = GoogleIdTokenCredential.createFrom(credential.data).idToken
                firebase.signInWithCredential(GoogleAuthProvider.getCredential(id, null))
                    .addOnSuccessListener { bind() }
                    .addOnFailureListener { update("Google sign-in was unavailable.") }
            } catch (error: CancellationException) {
                throw error
            } catch (_: Exception) {
                update("Google sign-in was cancelled or unavailable.")
            }
        }
    }

    private fun bind() {
        if (closed) return
        update("Connecting to purchase verification…", busy = true)
        functions?.getHttpsCallable("playAccountBinding")?.call()?.addOnCompleteListener { task ->
            if (closed) return@addOnCompleteListener
            accountBinding = if (task.isSuccessful) (task.result.data as? Map<*, *>)?.get("accountId") as? String else null
            model.value = model.value.copy(signedIn = accountBinding != null)
            if (accountBinding == null) update("Purchase verification could not connect.")
            else connect()
        }
    }

    private fun connect() {
        val existing = billing
        if (existing?.isReady == true) {
            query(existing)
            return
        }
        existing?.endConnection()
        val client = BillingClient.newBuilder(activity.applicationContext).enableAutoServiceReconnection()
            .enablePendingPurchases(PendingPurchasesParams.newBuilder().enableOneTimeProducts().build())
            .setListener { result, purchases -> handle(result, purchases.orEmpty()) }.build()
        billing = client
        client.startConnection(object : BillingClientStateListener {
            override fun onBillingServiceDisconnected() { update("Google Play Billing disconnected.") }
            override fun onBillingSetupFinished(result: BillingResult) {
                if (closed) return
                if (result.responseCode == BillingClient.BillingResponseCode.OK) query(client)
                else update("Google Play Billing is unavailable on this device.")
            }
        })
    }

    private fun query(client: BillingClient) {
        val params = QueryProductDetailsParams.newBuilder().setProductList(skuNames.keys.map {
            QueryProductDetailsParams.Product.newBuilder().setProductId(it)
                .setProductType(BillingClient.ProductType.INAPP).build()
        }).build()
        client.queryProductDetailsAsync(params) { result, details ->
            activity.runOnUiThread {
                if (closed) return@runOnUiThread
                products.clear()
                if (result.responseCode == BillingClient.BillingResponseCode.OK) {
                    details.productDetailsList.forEach { products[it.productId] = it }
                }
                val offers = products.values.mapNotNull { product ->
                    val offer = offer(product) ?: return@mapNotNull null
                    Offer(product.productId, skuNames.getValue(product.productId), offer.formattedPrice)
                }
                model.value = model.value.copy(offers = offers, busy = false,
                    message = if (offers.isEmpty()) "No products available from Google Play." else
                        "Prices from Google Play. Purchased currency is held separately from local coins.")
            }
        }
    }

    private fun offer(product: ProductDetails): ProductDetails.OneTimePurchaseOfferDetails? =
        product.oneTimePurchaseOfferDetails

    fun buy(id: String) {
        val client = billing ?: return
        val binding = accountBinding ?: return
        val product = products[id] ?: return
        val offer = offer(product) ?: return
        if (closed || !resumed() || model.value.busy || auth?.currentUser == null) return
        val details = BillingFlowParams.ProductDetailsParams.newBuilder().setProductDetails(product)
        offer.offerToken?.takeIf { it.isNotBlank() }?.let(details::setOfferToken)
        val params = BillingFlowParams.newBuilder().setObfuscatedAccountId(binding)
            .setProductDetailsParamsList(listOf(details.build())).build()
        update("Waiting for Google Play…", busy = true)
        val outcome = client.launchBillingFlow(activity, params)
        if (outcome.responseCode != BillingClient.BillingResponseCode.OK) handle(outcome, emptyList())
    }

    fun restore() {
        if (closed || model.value.busy || auth?.currentUser == null) return
        val client = billing
        if (client == null || accountBinding == null) { bind(); return }
        update("Checking purchases…", busy = true)
        val request = QueryPurchasesParams.newBuilder().setProductType(BillingClient.ProductType.INAPP).build()
        client.queryPurchasesAsync(request) { result, purchases -> handle(result, purchases) }
    }

    private fun handle(result: BillingResult, purchases: List<Purchase>) {
        activity.runOnUiThread {
            if (closed) return@runOnUiThread
            when {
                result.responseCode == BillingClient.BillingResponseCode.USER_CANCELED -> update("Purchase cancelled.")
                result.responseCode != BillingClient.BillingResponseCode.OK -> update("Google Play could not check the purchase.")
                purchases.isEmpty() -> update("No outstanding purchases found.")
                else -> {
                    val purchased = purchases.filter { it.purchaseState == Purchase.PurchaseState.PURCHASED }
                    val pending = purchases.any { it.purchaseState == Purchase.PurchaseState.PENDING }
                    val claims = purchased.flatMap { purchase ->
                        purchase.products.filter { it in skuNames }.map { it to purchase.purchaseToken }
                    }
                    if (claims.isEmpty()) {
                        update(if (pending) "Payment pending. Rewards are granted after verification." else "No eligible purchase found.")
                        return@runOnUiThread
                    }
                    update("Verifying with Google Play…", busy = true)
                    var remaining = claims.size
                    var verified = 0
                    claims.forEach { (sku, token) ->
                        functions?.getHttpsCallable("verifyPlayPurchase")?.call(mapOf("productId" to sku, "token" to token))
                            ?.addOnCompleteListener { task ->
                                if (task.isSuccessful && (task.result.data as? Map<*, *>)?.get("status") == "verified") verified++
                                remaining--
                                if (remaining == 0) update(if (verified == claims.size) "Google Play purchase verified."
                                    else "Verification or reconciliation is pending. Try restoring later.")
                            }
                    }
                }
            }
        }
    }

    private fun update(message: String, busy: Boolean = false) {
        if (!closed) model.value = model.value.copy(message = message, busy = busy)
    }
    private fun resumed() = activity.lifecycle.currentState.isAtLeast(Lifecycle.State.RESUMED) && !activity.isFinishing
    fun close() { closed = true; billing?.endConnection(); billing = null }
}
