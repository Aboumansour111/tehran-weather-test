package ir.tehranweather.test

import ir.tehranweather.test.ads.AdsConfig
import ir.tehranweather.test.ads.Init
import ir.tehranweather.test.ads.TapsellInitPolicy
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File

/** 0.14.0: Tapsell Plus init and banner order, checked against Tapsell's own Android sample. */
class AdsInitPolicyTest {
    private val now = java.time.Instant.parse("2026-12-14" + "T18:00:00Z").toEpochMilli()

    @Test fun aFailedNetworkDoesNotStopBanners() {
        assertEquals(Init.READY, TapsellInitPolicy.afterCallback(success = true))
        assertEquals(Init.READY, TapsellInitPolicy.afterCallback(success = false))
    }

    @Test fun aThrownInitIsRetriedAtMostOnceAMinute() {
        assertFalse(TapsellInitPolicy.mayRetry(now - 59_000L, now))
        assertTrue(TapsellInitPolicy.mayRetry(now - 60_000L, now))
    }

    @Test fun codeFollowsTheSampleOrder() {
        val src = File("src/main/java/ir/tehranweather/test/ads/TapsellAdsManager.kt").readText()
        val init = src.indexOf("TapsellPlus.initialize(")
        val consent = src.indexOf("TapsellPlus.setGDPRConsent(")
        val request = src.indexOf("TapsellPlus.requestStandardBannerAd(")
        val show = src.indexOf("TapsellPlus.showStandardBannerAd(")
        assertTrue(init in 0 until consent && consent < request && request < show)
        assertTrue(src.contains("TapsellPlusBannerType.BANNER_320x50"))
        assertTrue(src.contains("TapsellPlus.destroyStandardBanner("))
        // keys and zone untouched, still read from AdsConfig
        assertTrue(AdsConfig.TAPSELL_APP_KEY.isNotEmpty())
        val rules = File("proguard-rules.pro").readText()
        assertTrue(rules.contains("-keep class ir.tapsell.plus.** { *; }"))
        assertTrue(rules.contains("-keep class ir.tapsell.sdk.** { *; }"))
    }
}
