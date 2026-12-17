package ir.tehranweather.test

import ir.tehranweather.test.ui.MeteogramAxis
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/** 0.10.0: °C and mm rulers of the home meteogram. */
class MeteogramAxisTest {
    @Test fun temperatureTicksAreWholeReadableSteps() {
        assertEquals(listOf(4.0, 5.0, 6.0, 7.0, 8.0), MeteogramAxis.tempTicks(3.4, 8.2))
        assertEquals(listOf(-5.0, 0.0, 5.0), MeteogramAxis.tempTicks(-5.0, 6.5))
        assertEquals(listOf(-4.0, -2.0, 0.0, 2.0, 4.0), MeteogramAxis.tempTicks(-5.0, 4.5))
        assertEquals(listOf(10.0, 15.0, 20.0, 25.0, 30.0), MeteogramAxis.tempTicks(9.0, 31.0))
        assertEquals(10.0, MeteogramAxis.tempStep(0.0, 45.0), 1e-9)
        assertTrue(MeteogramAxis.tempTicks(5.0, 5.0).isEmpty())
        // never more than 5 intervals, all within range
        val t = MeteogramAxis.tempTicks(-13.0, 22.0)
        assertTrue(t.size in 2..7 && t.first() >= -13.0 && t.last() <= 22.0)
    }

    @Test fun rainScaleRoundsUpToNiceNumbers() {
        assertEquals(2.0, MeteogramAxis.rainScale(0.3), 1e-9)
        assertEquals(4.0, MeteogramAxis.rainScale(3.1), 1e-9)
        assertEquals(5.0, MeteogramAxis.rainScale(4.6), 1e-9)
        assertEquals(10.0, MeteogramAxis.rainScale(7.0), 1e-9)
        assertEquals(25.0, MeteogramAxis.rainScale(21.0), 1e-9)
        assertEquals(listOf(0.0, 2.5, 5.0), MeteogramAxis.rainTicks(5.0))
    }
}
