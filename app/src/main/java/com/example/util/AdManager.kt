package com.example.util

import android.app.Activity
import android.content.Context
import android.os.Handler
import android.os.Looper
import android.util.Log
import com.example.BuildConfig
import com.example.R
import com.google.android.gms.ads.AdError
import com.google.android.gms.ads.AdRequest
import com.google.android.gms.ads.FullScreenContentCallback
import com.google.android.gms.ads.LoadAdError
import com.google.android.gms.ads.MobileAds
import com.google.android.gms.ads.interstitial.InterstitialAd
import com.google.android.gms.ads.interstitial.InterstitialAdLoadCallback
import com.google.android.gms.ads.rewarded.RewardedAd
import com.google.android.gms.ads.rewarded.RewardedAdLoadCallback
import com.google.android.gms.common.ConnectionResult
import com.google.android.gms.common.GoogleApiAvailability
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.withContext
import java.io.File

class AdManager(context: Context) {
    private val appContext = context.applicationContext
    private val rewardedAdUnitId = if (BuildConfig.DEBUG) {
        TEST_REWARDED_AD_UNIT_ID
    } else {
        appContext.getString(R.string.admob_rewarded_hint_id)
    }
    private val interstitialAdUnitId = if (BuildConfig.DEBUG) {
        TEST_INTERSTITIAL_AD_UNIT_ID
    } else {
        appContext.getString(R.string.admob_interstitial_level_id)
    }

    private var interstitialAd: InterstitialAd? = null
    private var isLoadingInterstitial = false

    private var rewardedAd: RewardedAd? = null
    private var isLoadingRewarded = false

    private val _isRewardedAdReady = MutableStateFlow(false)
    val isRewardedAdReady: StateFlow<Boolean> = _isRewardedAdReady.asStateFlow()

    private var isInitialized = false

    private fun isPlayServicesAvailable(): Boolean {
        return try {
            GoogleApiAvailability.getInstance()
                .isGooglePlayServicesAvailable(appContext) == ConnectionResult.SUCCESS
        } catch (_: Throwable) {
            false
        }
    }

    suspend fun initialize() {
        if (isInitialized) return
        isInitialized = true
        val gmsReady = withContext(Dispatchers.IO) {
            repairWebViewCacheIfCorrupted(appContext.cacheDir, appContext.dataDir)
            isPlayServicesAvailable()
        }
        if (!gmsReady) {
            Log.i(TAG, "Google Play Services unavailable on this device; skipping AdMob init.")
            return
        }
        if (adsSdkInitialized) {
            preloadInterstitialAd()
            preloadRewardedAd()
            return
        }
        adsSdkInitialized = true
        try {
            withContext(Dispatchers.IO) {
                MobileAds.initialize(appContext) {
                    val mainHandler = Handler(Looper.getMainLooper())
                    mainHandler.post {
                        preloadInterstitialAd()
                    }
                    mainHandler.postDelayed({
                        preloadRewardedAd()
                    }, 300L)
                }
            }
        } catch (t: Throwable) {
            adsSdkInitialized = false
            // Safe fallback on non-GMS devices such as Huawei HMS
            Log.w(TAG, "MobileAds unavailable on this device: ${t.message}")
        }
    }

    fun preloadInterstitialAd() {
        if (isLoadingInterstitial || interstitialAd != null) return
        if (interstitialAdUnitId.isBlank() || !isPlayServicesAvailable()) return
        isLoadingInterstitial = true
        try {
            InterstitialAd.load(
                appContext,
                interstitialAdUnitId,
                AdRequest.Builder().build(),
                object : InterstitialAdLoadCallback() {
                    override fun onAdLoaded(ad: InterstitialAd) {
                        interstitialAd = ad
                        isLoadingInterstitial = false
                    }

                    override fun onAdFailedToLoad(error: LoadAdError) {
                        interstitialAd = null
                        isLoadingInterstitial = false
                        Log.d(TAG, "Interstitial failed to load: ${error.message}")
                    }
                }
            )
        } catch (t: Throwable) {
            isLoadingInterstitial = false
            interstitialAd = null
            Log.w(TAG, "Interstitial load skipped: ${t.message}")
        }
    }

    fun preloadRewardedAd() {
        if (isLoadingRewarded || rewardedAd != null) return
        if (rewardedAdUnitId.isBlank() || !isPlayServicesAvailable()) return
        isLoadingRewarded = true
        try {
            RewardedAd.load(
                appContext,
                rewardedAdUnitId,
                AdRequest.Builder().build(),
                object : RewardedAdLoadCallback() {
                    override fun onAdLoaded(ad: RewardedAd) {
                        rewardedAd = ad
                        isLoadingRewarded = false
                        _isRewardedAdReady.value = true
                    }

                    override fun onAdFailedToLoad(error: LoadAdError) {
                        rewardedAd = null
                        isLoadingRewarded = false
                        _isRewardedAdReady.value = false
                        Log.d(TAG, "Rewarded ad failed to load: ${error.message}")
                    }
                }
            )
        } catch (t: Throwable) {
            isLoadingRewarded = false
            rewardedAd = null
            _isRewardedAdReady.value = false
            Log.w(TAG, "Rewarded ad load skipped: ${t.message}")
        }
    }

    fun showLevelClearedAd(activity: Activity?, onComplete: () -> Unit) {
        val ad = interstitialAd
        if (activity == null || activity.isFinishing || activity.isDestroyed || ad == null) {
            preloadInterstitialAd()
            onComplete()
            return
        }

        var completed = false
        fun finishOnce() {
            if (!completed) {
                completed = true
                onComplete()
            }
        }

        interstitialAd = null
        try {
            ad.fullScreenContentCallback = object : FullScreenContentCallback() {
                override fun onAdDismissedFullScreenContent() {
                    preloadInterstitialAd()
                    finishOnce()
                }

                override fun onAdFailedToShowFullScreenContent(adError: AdError) {
                    preloadInterstitialAd()
                    finishOnce()
                }
            }
            ad.show(activity)
        } catch (t: Throwable) {
            Log.w(TAG, "Unable to show interstitial: ${t.message}")
            preloadInterstitialAd()
            finishOnce()
        }
    }

    fun showRewardedHintAd(
        activity: Activity?,
        onRewardEarned: () -> Unit,
        onUnavailable: (String) -> Unit
    ) {
        if (activity == null || activity.isFinishing || activity.isDestroyed) {
            onUnavailable("Unable to show ad right now.")
            return
        }

        val ad = rewardedAd
        if (ad == null) {
            preloadRewardedAd()
            onUnavailable("Ad not ready yet — check internet or try again in a moment.")
            return
        }

        rewardedAd = null
        _isRewardedAdReady.value = false
        var rewardGranted = false

        try {
            ad.fullScreenContentCallback = object : FullScreenContentCallback() {
                override fun onAdDismissedFullScreenContent() {
                    preloadRewardedAd()
                    if (rewardGranted) {
                        onRewardEarned()
                    } else {
                        onUnavailable("Finish watching the ad to earn +1 Hint.")
                    }
                }

                override fun onAdFailedToShowFullScreenContent(adError: AdError) {
                    preloadRewardedAd()
                    onUnavailable("Ad failed to play. Try again in a moment.")
                }
            }
            ad.show(activity) {
                rewardGranted = true
            }
        } catch (t: Throwable) {
            Log.w(TAG, "Rewarded ad unavailable: ${t.message}")
            preloadRewardedAd()
            onUnavailable("Rewarded ads require Google Play Services & internet.")
        }
    }

    internal companion object {
        private const val TAG = "WordRushAds"
        private const val TEST_REWARDED_AD_UNIT_ID = "ca-app-pub-3940256099942544/5224354917"
        private const val TEST_INTERSTITIAL_AD_UNIT_ID = "ca-app-pub-3940256099942544/1033173712"

        @Volatile
        private var adsSdkInitialized = false

        internal fun repairWebViewCacheIfCorrupted(cacheDir: File, dataDir: File? = null) {
            try {
                val webViewDir = File(cacheDir, "WebView")
                val defaultDir = File(webViewDir, "Default")
                val httpCacheDir = File(defaultDir, "HTTP Cache")
                val codeCacheDir = File(httpCacheDir, "Code Cache")

                // Remove non-directory collisions along the ancestor path
                listOf(webViewDir, defaultDir, httpCacheDir).forEach { dir ->
                    if (dir.exists() && !dir.isDirectory) {
                        dir.delete()
                    }
                }

                // If Code Cache exists with an incomplete/corrupted js or wasm SimpleCache directory,
                // delete Code Cache cleanly so Chromium rebuilds a valid index structure on next init.
                if (codeCacheDir.exists()) {
                    val jsDir = File(codeCacheDir, "js")
                    val wasmDir = File(codeCacheDir, "wasm")
                    val jsCorrupted = jsDir.exists() && (
                        !jsDir.isDirectory ||
                            (!File(jsDir, "index").exists() && !File(jsDir, "index-dir").exists())
                        )
                    val wasmCorrupted = wasmDir.exists() && (
                        !wasmDir.isDirectory ||
                            (!File(wasmDir, "index").exists() && !File(wasmDir, "index-dir").exists())
                        )
                    if (!codeCacheDir.isDirectory || jsCorrupted || wasmCorrupted) {
                        codeCacheDir.deleteRecursively()
                    }
                }

                if (!httpCacheDir.exists()) {
                    httpCacheDir.mkdirs()
                }

                if (dataDir != null) {
                    repairVariationsSeedIfCorrupted(dataDir)
                }
            } catch (t: Throwable) {
                Log.w(TAG, "WebView cache repair skipped: ${t.message}")
            }
        }

        private fun repairVariationsSeedIfCorrupted(dataDir: File) {
            val appWebViewDir = File(dataDir, "app_webview")
            if (!appWebViewDir.isDirectory) return

            val seedFile = File(appWebViewDir, "variations_seed")
            val newSeedFile = File(appWebViewDir, "variations_seed_new")
            val stampFile = File(appWebViewDir, "variations_stamp")

            // Remove incomplete staging seed file if empty or non-file
            if (newSeedFile.exists() && (!newSeedFile.isFile || newSeedFile.length() == 0L)) {
                newSeedFile.delete()
            }

            // Remove empty or unstamped variations_seed so Chromium doesn't log missing-signature errors
            val seedInvalid = seedFile.exists() && (
                !seedFile.isFile ||
                    seedFile.length() == 0L ||
                    !stampFile.exists() ||
                    stampFile.length() == 0L
                )
            if (seedInvalid) {
                seedFile.delete()
                if (newSeedFile.exists()) newSeedFile.delete()
                if (stampFile.exists()) stampFile.delete()
            }
        }
    }
}
