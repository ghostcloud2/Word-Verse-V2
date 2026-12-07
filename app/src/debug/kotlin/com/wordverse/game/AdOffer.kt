package com.wordverse.game

import androidx.activity.ComponentActivity
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.lifecycleScope
import com.google.android.gms.ads.AdError
import com.google.android.gms.ads.AdRequest
import com.google.android.gms.ads.FullScreenContentCallback
import com.google.android.gms.ads.LoadAdError
import com.google.android.gms.ads.MobileAds
import com.google.android.gms.ads.rewarded.RewardedAd
import com.google.android.gms.ads.rewarded.RewardedAdLoadCallback
import com.google.android.ump.ConsentRequestParameters
import com.google.android.ump.UserMessagingPlatform
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import java.util.UUID
import java.util.concurrent.atomic.AtomicBoolean

class AdOffer(private val activity: ComponentActivity, private val earned: (String) -> Unit) {
    private val consent = UserMessagingPlatform.getConsentInformation(activity)
    private val model = MutableStateFlow(AdState())
    val state = model.asStateFlow()
    private var generation = 0
    private var closed = false
    private var showing = false
    private val resumed get() = activity.lifecycle.currentState.isAtLeast(Lifecycle.State.RESUMED) && !activity.isFinishing

    fun watch() {
        if (closed || model.value.busy || !resumed) return
        val request = ++generation
        model.value = model.value.copy(busy = true, message = "Checking ad privacy settings…")
        consent.requestConsentInfoUpdate(activity, ConsentRequestParameters.Builder().build(), {
            if (active(request)) {
                UserMessagingPlatform.loadAndShowConsentFormIfRequired(activity) {
                    if (active(request)) afterConsent(request)
                }
            }
        }, {
            if (active(request)) afterConsent(request)
        })
    }

    private fun afterConsent(request: Int) {
        if (!consent.canRequestAds() || !resumed) {
            finish("Test ad unavailable. Your puzzle progress is saved.")
            return
        }
        model.value = model.value.copy(message = "Loading Google test ad…")
        activity.lifecycleScope.launch {
            kotlinx.coroutines.delay(20_000)
            if (active(request)) finish("The test ad did not load in time. Try again later.")
        }
        MobileAds.initialize(activity.applicationContext) {
            activity.runOnUiThread {
                if (!active(request) || !consent.canRequestAds()) return@runOnUiThread
                RewardedAd.load(activity.applicationContext, "ca-app-pub-3940256099942544/5224354917",
                    AdRequest.Builder().build(), object : RewardedAdLoadCallback() {
                        override fun onAdFailedToLoad(error: LoadAdError) {
                            if (active(request)) finish("Test ad unavailable. Try again later.")
                        }
                        override fun onAdLoaded(ad: RewardedAd) {
                            if (!active(request)) return
                            if (!resumed || !consent.canRequestAds()) {
                                finish("Return to Bonus Rewards to start another test ad.")
                                return
                            }
                            show(ad)
                        }
                    })
            }
        }
    }

    private fun show(ad: RewardedAd) {
        generation++ // invalidate load timeout; the SDK owns the full-screen lifecycle now
        showing = true
        val id = UUID.randomUUID().toString()
        val rewardSeen = AtomicBoolean(false)
        model.value = model.value.copy(message = "Showing Google test ad…")
        ad.fullScreenContentCallback = object : FullScreenContentCallback() {
            override fun onAdDismissedFullScreenContent() {
                if (!closed) finish(if (rewardSeen.get()) "Test reward earned." else "Video closed.")
            }

            override fun onAdFailedToShowFullScreenContent(error: AdError) {
                if (!closed) finish("The test video could not be shown.")
            }
        }
        ad.show(activity) {
            if (rewardSeen.compareAndSet(false, true)) {
                earned(id)
                if (!closed) model.value = model.value.copy(message = "Test reward earned.")
            }
        }
    }

    fun privacyOptions() {
        if (closed || !resumed || !model.value.showPrivacy) return
        UserMessagingPlatform.showPrivacyOptionsForm(activity) { error ->
            if (!closed) finish(if (error == null) "Ad privacy choices updated." else "Ad privacy options are unavailable.")
        }
    }

    fun leaveOffer() {
        if (!closed && !showing && model.value.busy) finish("Test video request cancelled.")
    }
    fun close() { closed = true; generation++ }
    private fun active(request: Int) = !closed && generation == request && model.value.busy
    private fun finish(message: String) {
        showing = false
        generation++
        val required = consent.privacyOptionsRequirementStatus ==
            com.google.android.ump.ConsentInformation.PrivacyOptionsRequirementStatus.REQUIRED
        model.value = AdState(showPrivacy = required, message = message)
    }
}
