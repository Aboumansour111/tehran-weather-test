package ir.tehranweather.test

import ir.tehranweather.test.data.MetNo
import ir.tehranweather.test.data.WarnKind
import ir.tehranweather.test.data.WarnWindow
import ir.tehranweather.test.data.WarningRules
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File

/** 0.10.0 weather-warning notifications: hazard detection and dedupe. */
class WarningRulesTest {
    private val h = 3_600_000L
    private fun step(i: Int, temp: Double = 10.0, wind: Double = 2.0, sym: String = "cloudy", p1: Double = 0.0) =
        MetNo.Step(t = i * h, temp = temp, windMs = wind, sym1 = sym, precip1 = p1)

    @Test fun detectsEveryKind() {
        assertEquals(setOf(WarnKind.HEAT), WarningRules.kindsOf(step(0, temp = 41.0, sym = "clearsky_day")))
        assertEquals(setOf(WarnKind.FREEZING), WarningRules.kindsOf(step(0, temp = -1.0)))
        assertTrue(WarnKind.SNOW in WarningRules.kindsOf(step(0, temp = -1.0, sym = "snow")))
        assertEquals(setOf(WarnKind.FOG), WarningRules.kindsOf(step(0, sym = "fog")))
        assertEquals(setOf(WarnKind.WIND), WarningRules.kindsOf(step(0, wind = 15.0)))
        assertEquals(setOf(WarnKind.HEAVY_RAIN), WarningRules.kindsOf(step(0, sym = "heavyrain", p1 = 6.0)))
        assertTrue(WarnKind.STORM in WarningRules.kindsOf(step(0, sym = "heavyrainandthunder")))
        assertTrue(WarningRules.kindsOf(step(0)).isEmpty())
    }

    @Test fun windowsMergeBackToBackHoursAndRespectHorizon() {
        // fog 2-4 h, again at 7 h; freezing at 30 h (outside 24 h)
        val steps = (0 until 40).map { i ->
            when (i) {
                2, 3, 4, 7 -> step(i, sym = "fog")
                30 -> step(i, temp = -2.0)
                else -> step(i)
            }
        }
        val w = WarningRules.windows(steps, nowMillis = 0)
        assertEquals(listOf(WarnWindow(WarnKind.FOG, 2 * h, 5 * h), WarnWindow(WarnKind.FOG, 7 * h, 8 * h)), w)
        // later check from inside the first window: starts at "now"
        assertEquals(WarnWindow(WarnKind.FOG, 3 * h + 1000, 5 * h), WarningRules.windows(steps, 3 * h + 1000).first())
        assertTrue(WarningRules.windows(emptyList(), 0).isEmpty())
    }

    @Test fun sameWindowIsNotifiedOnceNewWindowAgain() {
        val first = listOf(WarnWindow(WarnKind.FOG, 2 * h, 5 * h))
        val store = HashMap<WarnKind, Long>()
        val toSend = WarningRules.toNotify(first) { store[it] }
        assertEquals(first, toSend)
        store.putAll(WarningRules.remember(first) { store[it] })
        assertEquals(5 * h, store[WarnKind.FOG])
        // next check 3 h later sees the same stretch (now extended): no second notification
        val again = listOf(WarnWindow(WarnKind.FOG, 3 * h, 6 * h))
        assertTrue(WarningRules.toNotify(again) { store[it] }.isEmpty())
        store.putAll(WarningRules.remember(again) { store[it] })
        assertEquals(6 * h, store[WarnKind.FOG])
        // a separate fog spell later, and another kind, are both new
        val later = listOf(WarnWindow(WarnKind.FOG, 20 * h, 22 * h), WarnWindow(WarnKind.WIND, 4 * h, 5 * h))
        assertEquals(later, WarningRules.toNotify(later) { store[it] })
    }

    @Test fun channelNameAndNoBackgroundLocation() {
        val src = File("src/main/java/ir/tehranweather/test/warn/WarningWorker.kt").readText()
        assertTrue(src.contains("\"هشدارهای هواشناسی\""))
        assertTrue(!src.contains("LocationManager") && !src.contains("DeviceLocation"))
        assertTrue(src.contains("NetworkType.CONNECTED"))
    }
}
