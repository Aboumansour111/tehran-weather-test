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

/** 0.5.0 "اُرُسی" design: palette values from the approved mockup and the meteogram spline. */
class OrsiDesignTest {
    @Test fun dayAndNightPalettesMatchMockup() {
        val d = Orsi.of(night = false)
        assertEquals(Color(0xFFFBF7F0), d.bg)
        assertEquals(Color(0xFF1D2230), d.ink)
        assertEquals(Color(0xFFFFFFFF), d.card)
        assertEquals(listOf(Color(0xFFF6C65B), Color(0xFFE8735A), Color(0xFF6CB4C9), Color(0xFF8DC07A)), d.panes)
        val n = Orsi.of(night = true)
        assertEquals(Color(0xFF101826), n.bg)
        assertEquals(Color(0xFFF4EFE6), n.ink)
        assertEquals(Color(0xFF18233A), n.card)
        assertEquals(listOf(Color(0xFF2B3A67), Color(0xFF3D2F5B), Color(0xFF1F4C5A), Color(0xFF5B3A2E)), n.panes)
        assertEquals(Color(0xFFF0956E), n.warm)
        assertEquals(Color(0xFF7CC8DC), n.cool)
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

    @Test fun manifestKeepsOnlyInternetPermission() {
        val m = File("src/main/AndroidManifest.xml").readText()
        val perms = Regex("uses-permission[^>]*android:name=\"([^\"]+)\"").findAll(m).map { it.groupValues[1] }.toList()
        assertEquals(listOf("android.permission.INTERNET"), perms)
    }
}
