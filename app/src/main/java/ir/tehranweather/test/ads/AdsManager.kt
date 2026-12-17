package ir.tehranweather.test.ads

import android.app.Activity
import android.view.ViewGroup

/**
 * Where an ad may appear. All placements use the single standard-banner zone [AdsConfig.BANNER_ZONE_ID].
 * Banners sit only inside scrolling lists, between sections or at the end (never over a map, in the drawer,
 * in About/privacy, or inside a card). See docs/ADS.md for every position.
 */
enum class AdPlacement {
    HOME_BOTTOM, STATION_LIST, DETAILS_BOTTOM, EXTREMES_BOTTOM,
    // 0.11.0
    STATION_GROUPS, TRIP_LIST, RAIN6_LIST, RAIN24_LIST, RAIN_RECORD_BOTTOM,
    // 0.12.0: lists of the organisation's boards (never on the phenomena map)
    PHENOMENA_LIST, PROVINCE_TEMPS_LIST, CITY_RAIN_LIST,
}

/**
 * Ad network abstraction. [TapsellAdsManager] (Tapsell Plus) is used when [AdsConfig.ENABLED];
 * otherwise [NoOpAdsManager], and the SDK is never touched.
 */
interface AdsManager {
    fun initialize(activity: Activity) {}

    /**
     * Requests a banner for [placement] and shows it inside [container]. Never blocks; [onResult] is called
     * on the main thread with true once a banner is on screen, or false on failure / no-fill (slot collapses).
     */
    fun showBanner(placement: AdPlacement, container: ViewGroup, onResult: (Boolean) -> Unit)

    /** Releases the banner shown in [container] for [placement] (no-op if another slot has taken it over since). */
    fun destroyBanner(placement: AdPlacement, container: ViewGroup) {}
}

object NoOpAdsManager : AdsManager {
    override fun showBanner(placement: AdPlacement, container: ViewGroup, onResult: (Boolean) -> Unit) = onResult(false)
}

/** Single switch for every ad slot in the app. While [ENABLED] is false, slots take zero height and the SDK is not initialized. */
object AdsConfig {
    /** Tapsell app key (app.tapsell.ir, classic Tapsell/TapsellPlus key). It ships inside the APK by design. */
    const val TAPSELL_APP_KEY = "otecbtmnooodhqphgpglkoeldlobbjnlmskaecaneppjacltmaomtctgcdioldpdonbimh"

    /** Tapsell standard-banner zone id. Empty = ads fully off (NoOp, zero height, SDK never initialized). */
    const val BANNER_ZONE_ID = "6b1e547712a52b386e5f0ef3"

    /** Ads are on exactly when a banner zone id is set. */
    const val ENABLED = BANNER_ZONE_ID != ""

    val manager: AdsManager by lazy { if (ENABLED) TapsellAdsManager(TAPSELL_APP_KEY, BANNER_ZONE_ID) else NoOpAdsManager }
}
