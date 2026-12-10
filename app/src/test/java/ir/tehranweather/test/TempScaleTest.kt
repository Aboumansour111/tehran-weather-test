package ir.tehranweather.test

import ir.tehranweather.test.ui.ShapeParams
import ir.tehranweather.test.ui.TempScale
import ir.tehranweather.test.ui.UiText
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.math.abs

class TempScaleTest {
    @Test fun coldIsBlueHotIsRed() {
        val cold = TempScale.color(-10.0)
        val hot = TempScale.color(38.0)
        assertTrue(cold.blue > cold.red)
        assertTrue(hot.red > hot.blue)
        assertEquals(TempScale.color(-60.0), TempScale.color(-20.0))
        assertEquals(TempScale.color(70.0), TempScale.color(44.0))
    }

    @Test fun scaleIsContinuous() {
        var t = -25.0
        var prev = TempScale.color(t)
        while (t < 50) {
            t += 0.25
            val c = TempScale.color(t)
            assertTrue("jump at $t", abs(c.red - prev.red) < 0.05f && abs(c.green - prev.green) < 0.05f && abs(c.blue - prev.blue) < 0.05f)
            prev = c
        }
    }

    @Test fun backgroundKeepsWhiteTextReadable() {
        for (t in -20..45) assertTrue("bg too light at $t", TempScale.luminance(TempScale.background(t.toDouble())) < 0.4f)
    }

    @Test fun windDrivesSpeedHumidityDrivesBlur() {
        assertTrue(ShapeParams.speed(40.0) > ShapeParams.speed(5.0))
        assertTrue(ShapeParams.blur(95) > ShapeParams.blur(10))
        assertTrue(ShapeParams.blur(150) <= 1f)
        assertTrue(UiText.all.none { it.contains("Open-Meteo") || it.contains("منبع:") })
    }
}
