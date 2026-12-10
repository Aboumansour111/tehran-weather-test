package ir.tehranweather.test.ads

import android.app.Activity
import android.view.ViewGroup

/** Where an ad may appear. Each placement maps to a zone id of the ad network later (e.g. Tapsell). */
enum class AdPlacement { HOME_BOTTOM, STATION_LIST }

/**
 * Ad network abstraction. No SDK is included yet; [NoOpAdsManager] is used.
 * To plug in Tapsell later (as in Harf-be-Harf): implement this interface with the Tapsell Plus SDK,
 * set [AdsConfig.ENABLED] = true and provide the implementation in [AdsConfig.manager].
 */
interface AdsManager {
    fun initialize(activity: Activity) {}

    /** Shows a banner for [placement] inside [container]; return false if nothing was shown. */
    fun showBanner(placement: AdPlacement, container: ViewGroup): Boolean

    fun destroyBanner(placement: AdPlacement) {}
}

object NoOpAdsManager : AdsManager {
    override fun showBanner(placement: AdPlacement, container: ViewGroup): Boolean = false
}

/** Single switch for every ad slot in the app. While false, slots take zero height. */
object AdsConfig {
    const val ENABLED = false
    val manager: AdsManager = NoOpAdsManager
}
