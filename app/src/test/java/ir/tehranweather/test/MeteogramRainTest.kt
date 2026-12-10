package ir.tehranweather.test

import ir.tehranweather.test.data.HourlyPoint
import ir.tehranweather.test.ui.MeteogramRain
import ir.tehranweather.test.ui.UiText
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/** 0.5.2: precipitation band of the 48-hour meteogram. */
class MeteogramRainTest {
    private fun hp(mm: Double?, prob: Int? = null) = HourlyPoint(time = "2026-12-10T00:00", tempC = 10.0, precipProbability = prob, precipMm = mm)

    @Test fun noRainDetected() {
        val dry = List(48) { hp(0.0) } + listOf(hp(null), hp(0.04))
        assertFalse(MeteogramRain.anyRain(dry))
        assertEquals(2.0, MeteogramRain.scaleMm(dry), 1e-9)
        assertTrue(UiText.NO_RAIN_48H.contains("۴۸"))
    }

    @Test fun barsScaleToMax() {
        val wet = listOf(hp(0.0), hp(1.0), hp(4.0), hp(0.5))
        assertTrue(MeteogramRain.anyRain(wet))
        val s = MeteogramRain.scaleMm(wet)
        assertEquals(4.0, s, 1e-9)
        assertEquals(1f, MeteogramRain.barFraction(4.0, s), 1e-6f)
        assertEquals(0.25f, MeteogramRain.barFraction(1.0, s), 1e-6f)
        assertEquals(0f, MeteogramRain.barFraction(0.0, s), 0f)
        assertEquals(0f, MeteogramRain.barFraction(null, s), 0f)
        assertEquals(1f, MeteogramRain.barFraction(9.0, s), 1e-6f)
    }

    @Test fun drizzleUsesMinimumScale() {
        val s = MeteogramRain.scaleMm(listOf(hp(0.4)))
        assertEquals(2.0, s, 1e-9)
        assertEquals(0.2f, MeteogramRain.barFraction(0.4, s), 1e-6f)
    }

    @Test fun labelsAndProbability() {
        assertTrue(MeteogramRain.showLabel(1.0))
        assertFalse(MeteogramRain.showLabel(0.9))
        assertFalse(MeteogramRain.showLabel(null))
        assertTrue(MeteogramRain.showProb(40))
        assertFalse(MeteogramRain.showProb(5))
        assertFalse(MeteogramRain.showProb(null))
    }
}
