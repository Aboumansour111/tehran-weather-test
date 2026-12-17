package ir.tehranweather.test

import ir.tehranweather.test.data.DeviceLocation
import ir.tehranweather.test.data.LatLon
import ir.tehranweather.test.ui.PrivacyText
import ir.tehranweather.test.ui.TripText
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File

/** 0.10.0: location permission rules, trip wording, privacy text. */
class LocationAndTripTextTest {
    @Test fun freshFixIsTheNewestWithinFifteenMinutes() {
        val now = 10_000_000L
        val fixes = listOf(
            Triple(35.0, 51.0, now - 20 * 60_000L), // too old
            Triple(35.7, 51.4, now - 5 * 60_000L),
            Triple(32.6, 51.7, now - 60_000L),      // newest
        )
        assertEquals(LatLon(32.6, 51.7), DeviceLocation.pickFresh(fixes, now))
        assertNull(DeviceLocation.pickFresh(fixes.take(1), now))
        assertNull(DeviceLocation.pickFresh(emptyList(), now))
        // a fix from the future (clock skew) is ignored
        assertNull(DeviceLocation.pickFresh(listOf(Triple(1.0, 1.0, now + 60_000L)), now))
    }

    @Test fun manifestAsksForegroundLocationOnlyAndKeepsHardwareOptional() {
        val m = File("src/main/AndroidManifest.xml").readText()
        assertTrue(m.contains("android.permission.ACCESS_COARSE_LOCATION"))
        assertTrue(m.contains("android.permission.ACCESS_FINE_LOCATION"))
        assertFalse(m.contains("ACCESS_BACKGROUND_LOCATION"))
        assertTrue(m.contains("android.permission.INTERNET"))
        assertTrue(m.contains("android.permission.ACCESS_NETWORK_STATE"))
        assertTrue(Regex("android.hardware.location.gps\"\\s+android:required=\"false\"").containsMatchIn(m))
        // platform LocationManager only: no Play Services location anywhere
        val gradle = File("build.gradle.kts").readText() + File("../gradle/libs.versions.toml").readText()
        assertFalse(gradle.contains("play-services-location"))
        val src = File("src/main/java").walkTopDown().filter { it.extension == "kt" }.joinToString("\n") { it.readText() }
        assertFalse(src.contains("com.google.android.gms.location"))
        assertFalse(src.contains("FusedLocation"))
    }

    @Test fun tripStringsFollowTheUiWordingRules() {
        val banned = listOf("open-meteo", "openmeteo", "http", "api", "timeout", "json", "منبع:", "osrm")
        TripText.all.forEach { s -> banned.forEach { b -> assertFalse("$b in $s", s.lowercase().contains(b)) } }
        assertEquals("موقعیت من", TripText.MY_LOCATION)
        assertEquals("موقعیت فعلی", TripText.CURRENT_LOCATION)
        assertEquals("تخمینی", TripText.ESTIMATED)
        assertEquals("© OpenStreetMap contributors", TripText.OSM_ATTRIBUTION)
        assertEquals("۸ ساعت", TripText.hours(8.0))
        assertEquals("۱ ساعت و ۳۰ دقیقه", TripText.hours(1.5))
        assertEquals("۴۵ دقیقه", TripText.hours(0.75))
    }

    @Test fun privacyTextExplainsLocationRoutingAndTiles() {
        val all = PrivacyText.SECTIONS.joinToString(" ") { it.second }
        assertTrue(all.contains("پس‌زمینه"))
        assertTrue(all.contains("router.project-osrm.org"))
        assertTrue(all.contains("tile.openstreetmap.org"))
        assertFalse(all.contains("مجوز موقعیت مکانی داده نشده است"))
    }
}
