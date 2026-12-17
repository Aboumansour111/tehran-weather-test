package ir.tehranweather.test

import androidx.compose.ui.graphics.Color
import ir.tehranweather.test.data.Sky
import ir.tehranweather.test.ui.Orsi
import ir.tehranweather.test.ui.Spline
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File

/** 0.5.0 "اُرسی" design: palette values from the approved mockup and the meteogram spline. */
class OrsiDesignTest {
    @Test fun dayAndNightPalettesMatchMockup() {
        val d = Orsi.of(night = false)
        // 0.10.1 «اُرسی» identity: plaster day, walnut-ink night, amber / madder / cobalt / emerald glass.
        val n = Orsi.of(night = true)
        assertEquals(Color(0xFFF5EFE4), d.bg)
        assertEquals(Color(0xFF2A1E17), d.ink)
        assertEquals(Color(0xFFFFFCF6), d.card)
        assertEquals(listOf(Color(0xFFF0B54A), Color(0xFFD9645E), Color(0xFF5B8ED1), Color(0xFF4FA382)), d.panes)
        assertEquals(Color(0xFF15121A), n.bg)
        assertEquals(Color(0xFFF3EADB), n.ink)
        assertEquals(Color(0xFF211B22), n.card)
        assertEquals(listOf(Color(0xFF2F4F86), Color(0xFF7E2A33), Color(0xFF1C5E4A), Color(0xFF7A5420)), n.panes)
        assertEquals(ir.tehranweather.test.ui.Pane.RED_LIGHT, n.warm)
        assertEquals(ir.tehranweather.test.ui.Pane.COBALT_LIGHT, n.cool)
    }

    private fun lum(c: Color): Double {
        fun ch(v: Float) = if (v <= 0.03928f) v / 12.92 else Math.pow((v + 0.055) / 1.055, 2.4)
        return 0.2126 * ch(c.red) + 0.7152 * ch(c.green) + 0.0722 * ch(c.blue)
    }
    private fun contrast(a: Color, b: Color): Double { val x = lum(a); val y = lum(b); return (maxOf(x, y) + 0.05) / (minOf(x, y) + 0.05) }

    /** WCAG AA (4.5:1) for text and accents on paper/card, and for the pill text on the selected pane. */
    @Test fun paletteMeetsWcagAa() {
        listOf(false, true).forEach { night ->
            val o = ir.tehranweather.test.ui.Orsi.of(night)
            listOf(o.bg, o.card).forEach { bg ->
                assertTrue("ink $night", contrast(o.ink, bg) >= 4.5)
                assertTrue("warm $night", contrast(o.warm, bg) >= 4.5)
                assertTrue("cool $night", contrast(o.cool, bg) >= 4.5)
            }
            assertTrue("onPane $night", contrast(o.onPane, o.panes[0]) >= 4.5)
        }
    }

    @Test fun weatherTintsPanesButNotPaperOrInk() {
        val clear = Orsi.of(false, Sky.CLEAR)
        val rain = Orsi.of(false, Sky.RAIN)
        assertNotEquals(clear.panes, rain.panes)
        assertEquals(clear.bg, rain.bg)
        assertEquals(clear.ink, rain.ink)
    }

    @Test fun splinePassesThroughEveryPoint() {
        val xs = floatArrayOf(300f, 270f, 240f, 210f, 180f)
        val ys = floatArrayOf(50f, 80f, 40f, 90f, 60f)
        val seg = Spline.segments(xs, ys)
        assertEquals(4, seg.size)
        seg.forEachIndexed { i, s ->
            assertEquals(xs[i + 1], s[4], 0.0001f)
            assertEquals(ys[i + 1], s[5], 0.0001f)
        }
        // Collinear points stay on the line (no overshoot).
        val line = Spline.segments(floatArrayOf(0f, 10f, 20f), floatArrayOf(0f, 5f, 10f))
        line.forEach { s -> assertEquals(s[0] / 2f, s[1], 0.0001f); assertEquals(s[2] / 2f, s[3], 0.0001f) }
        assertTrue(Spline.segments(floatArrayOf(1f), floatArrayOf(1f)).isEmpty())
    }

    /**
     * 0.8.8: Tapsell needs ACCESS_NETWORK_STATE; the SDK-declared AD_ID is stripped.
     * 0.10.0: plus foreground coarse/fine location (owner request: nearest station, trip origin). Nothing else.
     */
    @Test fun manifestKeepsOnlyInternetNetworkStateAndForegroundLocation() {
        val m = File("src/main/AndroidManifest.xml").readText()
        val tags = Regex("<uses-permission[^>]*>").findAll(m).map { it.value }.toList()
        val name = { t: String -> Regex("android:name=\"([^\"]+)\"").find(t)!!.groupValues[1] }
        assertEquals(
            listOf(
                "android.permission.INTERNET", "android.permission.ACCESS_NETWORK_STATE",
                "android.permission.ACCESS_COARSE_LOCATION", "android.permission.ACCESS_FINE_LOCATION",
                "android.permission.POST_NOTIFICATIONS",
            ),
            tags.filterNot { it.contains("tools:node=\"remove\"") }.map(name))
        assertEquals(listOf("com.google.android.gms.permission.AD_ID"), tags.filter { it.contains("tools:node=\"remove\"") }.map(name))
    }
}
