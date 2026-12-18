package ir.tehranweather.test

import ir.tehranweather.test.data.IrimoApiParser
import ir.tehranweather.test.data.IrimoCurrent
import ir.tehranweather.test.data.LatLon
import ir.tehranweather.test.data.MetNo
import ir.tehranweather.test.data.PublicReading
import ir.tehranweather.test.data.Station
import ir.tehranweather.test.data.TripEndpoint
import ir.tehranweather.test.data.TripOrigin
import ir.tehranweather.test.ui.TripText
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/** 0.14.0: trip origin «now» — live station reading vs. forecast fallback. */
class TripOriginTest {
    private val now = TripOrigin.parseTimeMillis("2026-12-14" + "T18:00:00Z")!!
    private val h = 3_600_000L
    private val model = MetNo.Step(now, temp = 4.0, sym1 = "clearsky_night")

    private fun live(tempC: Double?, atMillis: Long?) = IrimoCurrent(
        stationTitle = "مهرآباد", tempC = tempC, feelsLikeC = null, condition = "صاف", humidity = null, windMs = null,
        minC = null, maxC = null, visibilityM = null, rainMm = null, observedAt = null, observedAtMillis = atMillis,
    )

    @Test fun parsesTheApiTimeWithAndWithoutAnOffset() {
        assertEquals(1797271200000L, now) // 2026-12-14 18:00 UTC
        assertEquals(now, TripOrigin.parseTimeMillis("2026-12-14T21:30:00+03:30"))
        assertEquals(now, TripOrigin.parseTimeMillis("2026-12-14 21:30")) // no offset = Tehran
        assertEquals(now, TripOrigin.parseTimeMillis("Mon 2026-12-14 9:30 PM"))
        assertNull(TripOrigin.parseTimeMillis("--"))
        assertNull(TripOrigin.parseTimeMillis(null))
        assertEquals("21:30", TripOrigin.tehranClock(now))
    }

    @Test fun parserFillsObservedAtMillis() {
        val c = IrimoApiParser.parseCurrent("""{"temprature_c":"7","update_time":"2026-12-14T21:00:00+03:30"}""")
        assertEquals(now - 30 * 60_000L, c.observedAtMillis)
        assertNull(IrimoApiParser.parseCurrent("""{"temprature_c":"7"}""").observedAtMillis)
    }

    @Test fun freshLiveReadingWinsWhenLeavingNow() {
        val r = TripOrigin.pick(live(7.0, now - 40 * 60_000L), "40754", model, now, now)!!
        assertTrue(r.observed)
        assertEquals(7.0, r.tempC!!, 0.0)
        assertEquals("صاف", r.condition)
        assertEquals("40754", r.stationId)
    }

    @Test fun liveReadingIsStillUsedForADepartureWithinAnHour() {
        assertTrue(TripOrigin.pick(live(7.0, now), "1", model, now + h, now)!!.observed)
        assertFalse(TripOrigin.pick(live(7.0, now), "1", model, now + h + 60_000L, now)!!.observed)
    }

    @Test fun staleOrMissingReadingFallsBackToTheForecast() {
        // exactly three hours is still fresh; one minute more is not
        assertTrue(TripOrigin.pick(live(7.0, now - 3 * h), "1", model, now, now)!!.observed)
        val old = TripOrigin.pick(live(7.0, now - 3 * h - 60_000L), "1", model, now, now)!!
        assertFalse(old.observed)
        assertEquals(4.0, old.tempC!!, 0.0)
        assertNull(old.observedAtMillis)
        // no time stamp, no temperature, no reading at all
        assertFalse(TripOrigin.pick(live(7.0, null), "1", model, now, now)!!.observed)
        assertFalse(TripOrigin.pick(live(null, now), "1", model, now, now)!!.observed)
        assertFalse(TripOrigin.pick(null, null, model, now, now)!!.observed)
        // a reading from the far future (bad clock) is ignored
        assertFalse(TripOrigin.pick(live(7.0, now + h), "1", model, now, now)!!.observed)
        // nothing at all
        assertNull(TripOrigin.pick(null, null, null, now, now))
    }

    @Test fun nationalSnapshotIsTheSecondChoice() {
        val snap = PublicReading("40754", "تهران مهرآباد", "تهران", 2.0, 80.0, 35.69, 51.31, now - 50 * 60_000L)
        // the station's own reading is five hours old (as seen live on 2026-12-18), the snapshot is fresh
        val r = TripOrigin.pick(live(1.5, now - 5 * h), "40754", model, now, now, snap)!!
        assertTrue(r.observed)
        assertEquals(2.0, r.tempC!!, 0.0)
        assertNull(r.condition)
        assertEquals(now - 50 * 60_000L, r.observedAtMillis)
        // a fresh own reading still wins
        assertEquals(1.5, TripOrigin.pick(live(1.5, now), "40754", model, now, now, snap)!!.tempC!!, 0.0)
        // a stale snapshot falls through to the forecast
        assertFalse(TripOrigin.pick(null, null, model, now, now, snap.copy(dataTimeMillis = now - 4 * h))!!.observed)
        // not wanted for a later departure
        assertFalse(TripOrigin.pick(null, null, model, now + 2 * h, now, snap)!!.observed)
    }

    @Test fun parsesTheLiveApiStamp() {
        assertEquals(now - 30 * 60_000L, TripOrigin.parseTimeMillis("Mon 2026-12-14 9:00 PM (UTC+03:30)"))
    }

    @Test fun originStationIsItsOwnOrTheNearestWithin50Km() {
        val teh = Station("40754", "تهران", "Tehran", 35.69, 51.31, 7)
        val krj = Station("40752", "کرج", "Karaj", 35.80, 50.95, 31)
        val far = Station("40800", "اصفهان", "Esfahan", 32.62, 51.67, 4)
        val list = listOf(teh, krj, far)
        assertEquals(krj, TripOrigin.stationFor(TripEndpoint("کرج", LatLon(35.80, 50.95), stationId = "40752"), list))
        assertEquals(teh, TripOrigin.stationFor(TripEndpoint("موقعیت فعلی", LatLon(35.72, 51.40), isCurrentLocation = true), list))
        assertNull(TripOrigin.stationFor(TripEndpoint("کویر", LatLon(34.0, 54.5), isCurrentLocation = true), list))
    }

    @Test fun originLineSaysWhenItWasMeasuredWithoutTechnicalWords() {
        assertEquals("هوای مبدأ، الان: ۷° صاف · اندازه‌گیری‌شده ساعت ۲۱:۳۰", TripText.originLine("۷°", "صاف", "21:30"))
        assertTrue(TripText.originLine("۴°", null, null).endsWith(TripText.ORIGIN_FORECAST))
        listOf("سازمان", "مدل", "met", "irimo", "اروپا").forEach { b ->
            assertFalse(TripText.originLine("۴°", "صاف", null).lowercase().contains(b))
            assertFalse(TripText.originLine("۴°", "صاف", "21:30").lowercase().contains(b))
        }
    }
}
