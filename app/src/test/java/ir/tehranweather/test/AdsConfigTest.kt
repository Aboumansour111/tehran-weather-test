package ir.tehranweather.test

import ir.tehranweather.test.ads.AdsConfig
import ir.tehranweather.test.ads.NoOpAdsManager
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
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
        // 0.11.0: also the trip route list (never the trip map) and the three precipitation screens.
        assertEquals(
            // 0.12.0: the lists of the organisation's boards (phenomena list, province temperatures, city rain).
            setOf("HomeScreen.kt", "StationsScreen.kt", "DetailsScreen.kt", "ExtremesScreen.kt", "TripScreen.kt", "RainScreens.kt", "BoardScreens.kt"),
            used,
        )
        // never on a map, in the drawer content, About or privacy
        listOf("MapScreen.kt", "TripMap.kt", "AboutScreen.kt", "PrivacyText.kt").forEach { assertFalse(it, it in used) }
    }

    /**
     * 0.13.0: no new slot. The map's new colour tabs (temperature, 24-hour rain) and the zoomable phenomena map carry
     * no banner; the slot list stays the twelve of docs/ADS.md.
     */
    @Test fun colourMapsAndPhenomenaMapCarryNoBanner() {
        val ui = File("src/main/java/ir/tehranweather/test/ui")
        assertFalse(File(ui, "MapScreen.kt").readText().contains("AdSlot("))
        assertFalse(File(ui, "MapText.kt").readText().contains("AdSlot("))
        val board = File(ui, "BoardScreens.kt").readText()
        val map = board.substringAfter("private fun PhenomenaMap(").substringBefore("/** «دمای استان‌ها»")
        assertFalse(map.contains("AdSlot("))
        assertEquals(12, ir.tehranweather.test.ads.AdPlacement.entries.size)
        val doc = File("../docs/ADS.md").readText()
        ir.tehranweather.test.ads.AdPlacement.entries.forEach { assertTrue(it.name, doc.contains("`" + it.name + "`")) }
    }

    /** 0.10.0: foreground location is allowed (nearest station, trip origin); background location and phone state never. */
    @Test fun noAdIdBackgroundLocationOrPhonePermission() {
        val manifest = File("src/main/AndroidManifest.xml").readText()
        assertTrue(manifest.contains("com.google.android.gms.permission.AD_ID\"\n        tools:node=\"remove\""))
        assertTrue(!manifest.contains("ACCESS_BACKGROUND_LOCATION") && !manifest.contains("READ_PHONE_STATE"))
    }
}
