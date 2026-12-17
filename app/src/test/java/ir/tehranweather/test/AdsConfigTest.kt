package ir.tehranweather.test

import ir.tehranweather.test.ads.AdsConfig
import ir.tehranweather.test.ads.NoOpAdsManager
import org.junit.Assert.assertEquals
import org.junit.Assert.assertSame
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File

/** v0.8.8: Tapsell Plus banner behind AdsConfig; ads are on exactly when a banner zone id is set. */
class AdsConfigTest {
    @Test fun enabledFollowsZoneId() {
        assertEquals(AdsConfig.BANNER_ZONE_ID.isNotEmpty(), AdsConfig.ENABLED)
        if (!AdsConfig.ENABLED) assertSame(NoOpAdsManager, AdsConfig.manager)
    }

    @Test fun keysLookLikeTapsellIds() {
        assertTrue(Regex("[a-z]{70}").matches(AdsConfig.TAPSELL_APP_KEY))
        assertTrue(AdsConfig.BANNER_ZONE_ID.isEmpty() || Regex("[0-9a-f]{24}").matches(AdsConfig.BANNER_ZONE_ID))
    }

    @Test fun bannersOnlyOnScrollingScreens() {
        val ui = File("src/main/java/ir/tehranweather/test/ui")
        val used = ui.listFiles()!!.filter { it.readText().contains("AdSlot(AdPlacement.") }.map { it.name }.toSet()
        assertEquals(setOf("HomeScreen.kt", "StationsScreen.kt", "DetailsScreen.kt", "ExtremesScreen.kt"), used)
    }

    /** 0.10.0: foreground location is allowed (nearest station, trip origin); background location and phone state never. */
    @Test fun noAdIdBackgroundLocationOrPhonePermission() {
        val manifest = File("src/main/AndroidManifest.xml").readText()
        assertTrue(manifest.contains("com.google.android.gms.permission.AD_ID\"\n        tools:node=\"remove\""))
        assertTrue(!manifest.contains("ACCESS_BACKGROUND_LOCATION") && !manifest.contains("READ_PHONE_STATE"))
    }
}
