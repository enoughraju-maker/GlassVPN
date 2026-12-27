package com.glassvpn.ovpn.ads

import android.app.Activity
import android.content.Context
import com.glassvpn.ovpn.BuildConfig
import com.google.android.gms.ads.AdError
import com.google.android.gms.ads.AdRequest
import com.google.android.gms.ads.FullScreenContentCallback
import com.google.android.gms.ads.LoadAdError
import com.google.android.gms.ads.MobileAds
import com.google.android.gms.ads.interstitial.InterstitialAd
import com.google.android.gms.ads.interstitial.InterstitialAdLoadCallback
import com.google.android.gms.ads.rewarded.RewardedAd
import com.google.android.gms.ads.rewarded.RewardedAdLoadCallback

/**
 * Reads AdMob IDs from BuildConfig (populated from local.properties for production,
 * defaulting to Google's official TEST IDs in dev/debug builds).
 */
object AdUnitIds {
    @Volatile var BANNER: String = BuildConfig.ADMOB_BANNER_ID
    @Volatile var INTERSTITIAL: String = BuildConfig.ADMOB_INTERSTITIAL_ID
    @Volatile var REWARDED: String = BuildConfig.ADMOB_REWARDED_ID
}

/**
 * Manages AdMob initialization, preloading, Interstitial display, and Rewarded Ad payouts.
 */
object AdMobManager {

    private var initialized = false
    private var interstitialAd: InterstitialAd? = null
    private var rewardedAd: RewardedAd? = null

    private var lastInterstitialShownAt = 0L
    @Volatile private var interstitialCooldownMs = 60_000L

    fun applyRemoteOverrides(
        bannerId: String?,
        interstitialId: String?,
        rewardedId: String?,
        cooldownSec: Int,
        context: Context? = null
    ) {
        val intChanged = !interstitialId.isNullOrBlank() && interstitialId != AdUnitIds.INTERSTITIAL
        val rewChanged = !rewardedId.isNullOrBlank() && rewardedId != AdUnitIds.REWARDED
        if (!bannerId.isNullOrBlank()) AdUnitIds.BANNER = bannerId
        if (!interstitialId.isNullOrBlank()) AdUnitIds.INTERSTITIAL = interstitialId
        if (!rewardedId.isNullOrBlank()) AdUnitIds.REWARDED = rewardedId
        interstitialCooldownMs = cooldownSec.coerceIn(0, 3600) * 1000L
        if (initialized && context != null) {
            if (intChanged) loadInterstitial(context.applicationContext)
            if (rewChanged) loadRewarded(context.applicationContext)
        }
    }

    fun initialize(context: Context, onReady: () -> Unit = {}) {
        if (initialized) {
            onReady()
            return
        }
        MobileAds.initialize(context.applicationContext) {
            initialized = true
            loadInterstitial(context.applicationContext)
            loadRewarded(context.applicationContext)
            onReady()
        }
    }

    fun loadInterstitial(context: Context) {
        val request = AdRequest.Builder().build()
        InterstitialAd.load(
            context.applicationContext,
            AdUnitIds.INTERSTITIAL,
            request,
            object : InterstitialAdLoadCallback() {
                override fun onAdLoaded(ad: InterstitialAd) {
                    interstitialAd = ad
                }

                override fun onAdFailedToLoad(error: LoadAdError) {
                    interstitialAd = null
                }
            }
        )
    }

    fun showInterstitialIfReady(
        activity: Activity,
        bypassCooldown: Boolean = false,
        onFinished: () -> Unit = {}
    ) {
        val now = System.currentTimeMillis()
        val ad = interstitialAd
        if (ad == null || (!bypassCooldown && now - lastInterstitialShownAt < interstitialCooldownMs)) {
            if (ad == null) loadInterstitial(activity)
            onFinished()
            return
        }

        ad.fullScreenContentCallback = object : FullScreenContentCallback() {
            override fun onAdDismissedFullScreenContent() {
                interstitialAd = null
                lastInterstitialShownAt = System.currentTimeMillis()
                loadInterstitial(activity)
                onFinished()
            }

            override fun onAdFailedToShowFullScreenContent(error: AdError) {
                interstitialAd = null
                loadInterstitial(activity)
                onFinished()
            }
        }
        ad.show(activity)
    }

    fun isRewardedReady(): Boolean = rewardedAd != null

    fun loadRewarded(context: Context, onStateChanged: (Boolean) -> Unit = {}) {
        val request = AdRequest.Builder().build()
        RewardedAd.load(
            context.applicationContext,
            AdUnitIds.REWARDED,
            request,
            object : RewardedAdLoadCallback() {
                override fun onAdLoaded(ad: RewardedAd) {
                    rewardedAd = ad
                    onStateChanged(true)
                }

                override fun onAdFailedToLoad(error: LoadAdError) {
                    rewardedAd = null
                    onStateChanged(false)
                }
            }
        )
    }

    fun showRewardedAd(
        activity: Activity,
        onRewardEarned: (amount: Int, type: String) -> Unit,
        onUnavailable: () -> Unit,
        onClosed: () -> Unit = {}
    ) {
        val ad = rewardedAd
        if (ad == null) {
            loadRewarded(activity)
            onUnavailable()
            return
        }

        ad.fullScreenContentCallback = object : FullScreenContentCallback() {
            override fun onAdDismissedFullScreenContent() {
                rewardedAd = null
                loadRewarded(activity)
                onClosed()
            }

            override fun onAdFailedToShowFullScreenContent(error: AdError) {
                rewardedAd = null
                loadRewarded(activity)
                onUnavailable()
            }
        }

        ad.show(activity) { rewardItem ->
            onRewardEarned(rewardItem.amount, rewardItem.type)
        }
    }
}
