package com.example.ads

import android.app.Activity
import android.content.Context
import android.os.Bundle
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.viewinterop.AndroidView
import com.example.BuildConfig
import com.example.data.model.AdConsentMode
import com.google.ads.mediation.admob.AdMobAdapter
import com.google.android.gms.ads.AdError
import com.google.android.gms.ads.AdRequest
import com.google.android.gms.ads.AdSize
import com.google.android.gms.ads.AdView
import com.google.android.gms.ads.FullScreenContentCallback
import com.google.android.gms.ads.LoadAdError
import com.google.android.gms.ads.MobileAds
import com.google.android.gms.ads.interstitial.InterstitialAd
import com.google.android.gms.ads.interstitial.InterstitialAdLoadCallback
import com.google.android.ump.ConsentRequestParameters
import com.google.android.ump.UserMessagingPlatform
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

/**
 * Decoupled Google AdMob & UMP Consent manager.
 * - Never ships fake or hardcoded test IDs in Release builds.
 * - Safely stays inert if ADMOB_* secrets have not been configured yet.
 * - Enforces natural transition cooldowns and hides banners during active scan/delete actions.
 */
class AdManager(private val appContext: Context) {

    private val appIdRegex = Regex("^ca-app-pub-\\d+~\\d+$")
    private val unitIdRegex = Regex("^ca-app-pub-\\d+/\\d+$")

    val isAppConfigured: Boolean
        get() = appIdRegex.matches(BuildConfig.ADMOB_APP_ID.trim())

    val isBannerConfigured: Boolean
        get() = isAppConfigured && unitIdRegex.matches(BuildConfig.ADMOB_BANNER_ID.trim())

    val isInterstitialConfigured: Boolean
        get() = isAppConfigured && unitIdRegex.matches(BuildConfig.ADMOB_INTERSTITIAL_ID.trim())

    private val _isSdkInitialized = MutableStateFlow(false)
    val isSdkInitialized: StateFlow<Boolean> = _isSdkInitialized.asStateFlow()

    private val _privacyOptionsAvailable = MutableStateFlow(false)
    val privacyOptionsAvailable: StateFlow<Boolean> = _privacyOptionsAvailable.asStateFlow()

    private var currentConsentMode: AdConsentMode = AdConsentMode.PERSONALIZED
    private var interstitialAd: InterstitialAd? = null
    private var lastInterstitialShownAtMs: Long = 0L
    private val interstitialCooldownMs = 90_000L // Respect user time: min 90s between natural transitions

    fun requestConsentAndInitialize(activity: Activity, consentMode: AdConsentMode) {
        currentConsentMode = consentMode
        if (!isAppConfigured) return

        runCatching {
            val params = ConsentRequestParameters.Builder().build()
            val consentInfo = UserMessagingPlatform.getConsentInformation(activity)
            consentInfo.requestConsentInfoUpdate(
                activity,
                params,
                {
                    UserMessagingPlatform.loadAndShowConsentFormIfRequired(activity) {
                        _privacyOptionsAvailable.value =
                            consentInfo.privacyOptionsRequirementStatus ==
                                com.google.android.ump.ConsentInformation.PrivacyOptionsRequirementStatus.REQUIRED
                        if (consentInfo.canRequestAds()) {
                            initializeMobileAds(consentMode)
                        }
                    }
                },
                {
                    // On network/consent query error, initialize only if already permitted
                    if (consentInfo.canRequestAds()) {
                        initializeMobileAds(consentMode)
                    }
                }
            )
        }
    }

    fun updateConsentMode(mode: AdConsentMode) {
        currentConsentMode = mode
        if (isInterstitialConfigured && _isSdkInitialized.value) {
            preloadInterstitial()
        }
    }

    fun showPrivacyOptionsForm(activity: Activity, onComplete: () -> Unit = {}) {
        if (!isAppConfigured) {
            onComplete()
            return
        }
        runCatching {
            UserMessagingPlatform.showPrivacyOptionsForm(activity) {
                onComplete()
            }
        }.onFailure { onComplete() }
    }

    private fun initializeMobileAds(consentMode: AdConsentMode) {
        if (_isSdkInitialized.value || !isAppConfigured) return
        currentConsentMode = consentMode
        runCatching {
            MobileAds.initialize(appContext) {
                _isSdkInitialized.value = true
                preloadInterstitial()
            }
        }
    }

    fun buildAdRequest(consentMode: AdConsentMode = currentConsentMode): AdRequest {
        val builder = AdRequest.Builder()
        if (consentMode == AdConsentMode.NON_PERSONALIZED) {
            val extras = Bundle().apply { putString("npa", "1") }
            builder.addNetworkExtrasBundle(AdMobAdapter::class.java, extras)
        }
        return builder.build()
    }

    fun preloadInterstitial() {
        if (!isInterstitialConfigured || !_isSdkInitialized.value) return
        if (interstitialAd != null) return

        InterstitialAd.load(
            appContext,
            BuildConfig.ADMOB_INTERSTITIAL_ID.trim(),
            buildAdRequest(),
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

    /**
     * Shows an interstitial only at natural completion boundaries (e.g. after viewing cleanup/scan summary)
     * and never during active deletions/scans or rapid clicks.
     */
    fun maybeShowInterstitialOnNaturalTransition(activity: Activity?, isBusy: Boolean) {
        if (activity == null || isBusy || !isInterstitialConfigured || !_isSdkInitialized.value) return
        val now = System.currentTimeMillis()
        if (now - lastInterstitialShownAtMs < interstitialCooldownMs) return

        val ad = interstitialAd ?: run {
            preloadInterstitial()
            return
        }

        ad.fullScreenContentCallback = object : FullScreenContentCallback() {
            override fun onAdDismissedFullScreenContent() {
                interstitialAd = null
                lastInterstitialShownAtMs = System.currentTimeMillis()
                preloadInterstitial()
            }

            override fun onAdFailedToShowFullScreenContent(adError: AdError) {
                interstitialAd = null
                preloadInterstitial()
            }
        }
        ad.show(activity)
    }
}

@Composable
fun AdBannerSlot(
    adManager: AdManager,
    consentMode: AdConsentMode,
    suppressDuringOperation: Boolean,
    modifier: Modifier = Modifier
) {
    if (suppressDuringOperation || !adManager.isBannerConfigured) {
        return
    }

    val context = LocalContext.current
    val adView = remember(consentMode) {
        AdView(context).apply {
            setAdSize(AdSize.BANNER)
            adUnitId = BuildConfig.ADMOB_BANNER_ID.trim()
            loadAd(adManager.buildAdRequest(consentMode))
        }
    }

    DisposableEffect(adView) {
        onDispose {
            runCatching { adView.destroy() }
        }
    }

    Box(
        modifier = modifier.fillMaxWidth(),
        contentAlignment = Alignment.Center
    ) {
        AndroidView(factory = { adView })
    }
}
