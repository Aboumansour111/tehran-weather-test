package ir.tehranweather.test

import ir.tehranweather.test.data.Geo
import ir.tehranweather.test.data.LatLon
import ir.tehranweather.test.data.MetNo
import ir.tehranweather.test.data.Osrm
import ir.tehranweather.test.data.RouteStation
import ir.tehranweather.test.data.Station
import ir.tehranweather.test.data.TripHazard
import ir.tehranweather.test.data.TripMath
import ir.tehranweather.test.data.TripWeather
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/** 0.10.0: nearest station, route-buffer selection, ETA, fallback estimate, OSRM parsing and road hazards. */
class TripMathTest {
    private fun st(id: String, lat: Double?, lon: Double?) = Station(id, "s$id", "S$id", lat, lon, 7)
    private val tehran = LatLon(35.6892, 51.389)

    @Test fun haversineMatchesKnownDistance() {
        // Tehran -> Isfahan city centres, ~338 km great-circle.
        assertEquals(338.4, Geo.haversineKm(tehran, LatLon(32.6546, 51.668)), 0.5)
        assertEquals(0.0, Geo.haversineKm(tehran, tehran), 1e-9)
        // one degree of longitude on the 35th parallel ≈ 91 km
        assertEquals(91.08, Geo.haversineKm(LatLon(35.0, 50.0), LatLon(35.0, 51.0)), 0.2)
    }

    @Test fun nearestStationSkipsMissingCoordinates() {
        val list = listOf(
            st("far", 32.65, 51.67),
            st("nocoord", null, null),
            st("zero", 0.0, 0.0),
            st("near", 35.68, 51.31),
            st("mid", 36.0, 51.0),
        )
        val (s, km) = Geo.nearestStation(tehran, list)!!
        assertEquals("near", s.id)
        assertTrue(km < 10)
        assertNull(Geo.nearestStation(tehran, listOf(st("x", null, 51.0))))
        assertNull(Geo.nearestStation(tehran, emptyList()))
    }

    @Test fun stationsWithinBufferOrderedAlongRoute() {
        // A west->east road on the 35th parallel from 50°E to 52°E (~182 km).
        val route = listOf(LatLon(35.0, 50.0), LatLon(35.0, 51.0), LatLon(35.0, 52.0))
        val list = listOf(
            st("east", 34.95, 51.8),   // ~5.6 km off, ~164 km along
            st("west", 35.1, 50.5),    // ~11 km off, ~45.5 km along
            st("tooFar", 35.3, 51.0),  // ~33 km off -> excluded
            st("pastEnd", 35.0, 52.3), // ~27 km past the end -> excluded
            st("none", null, null),
            st("onRoad", 35.0, 51.0),  // on the road, ~91 km along
        )
        val got = TripMath.stationsAlongRoute(route, list)
        assertEquals(listOf("west", "onRoad", "east"), got.map { it.station.id })
        assertEquals(45.54, got[0].alongKm, 0.3)
        assertEquals(11.1, got[0].offKm, 0.2)
        assertEquals(0.0, got[1].offKm, 0.01)
        assertEquals(91.08, got[1].alongKm, 0.3)
        // a narrower buffer drops the 11 km station
        assertEquals(listOf("onRoad", "east"), TripMath.stationsAlongRoute(route, list, bufferKm = 10.0).map { it.station.id })
        assertTrue(TripMath.stationsAlongRoute(emptyList(), list).isEmpty())
    }

    @Test fun thinKeepsOnePerStretchClosestToRoad() {
        val list = (0 until 50).map { i -> RouteStation(st("$i", 35.0, 50.0), alongKm = i * 10.0, offKm = (i % 5).toDouble()) }
        val thin = TripMath.thin(list, routeKm = 500.0, max = 10)
        assertEquals(10, thin.size)
        assertEquals(thin.sortedBy { it.alongKm }, thin)
        assertTrue(thin.all { it.offKm == 0.0 })
        assertEquals(list.take(3), TripMath.thin(list.take(3), 500.0, 10))
    }

    @Test fun etaIsProportionalToDistanceAlongRoute() {
        val depart = 1_000_000L
        assertEquals(depart + 2 * 3_600_000L, TripMath.etaMillis(depart, alongKm = 150.0, routeKm = 300.0, durationH = 4.0))
        assertEquals(depart, TripMath.etaMillis(depart, 0.0, 300.0, 4.0))
        // clamped to the destination and safe for a zero-length route
        assertEquals(depart + 4 * 3_600_000L, TripMath.etaMillis(depart, 400.0, 300.0, 4.0))
        assertEquals(depart, TripMath.etaMillis(depart, 10.0, 0.0, 4.0))
    }

    @Test fun fallbackEstimateIsStraightLineTimesFactorAt80() {
        val o = LatLon(35.0, 50.0)
        val d = LatLon(35.0, 52.0)
        val (km, h) = TripMath.fallbackEstimate(o, d)
        assertEquals(182.17 * 1.3, km, 0.5)
        assertEquals(km / 80.0, h, 1e-9)
        val r = Osrm.fallback(o, d)
        assertTrue(r.estimated)
        assertEquals(listOf(o, d), r.points)
    }

    @Test fun forecastWindowAddsHalf() {
        assertEquals(12, TripMath.windowHours(8.0))
        assertEquals(1, TripMath.windowHours(0.2))
        assertEquals(5, TripMath.windowHours(3.2)) // 4.8 -> 5
        assertEquals(3, TripMath.windowHours(2.0))
    }

    @Test fun polylineDecodesReferenceExample() {
        val pts = Geo.decodePolyline("_p~iF~ps|U_ulLnnqC_mqNvxq`@")
        assertEquals(3, pts.size)
        assertEquals(38.5, pts[0].lat, 1e-6); assertEquals(-120.2, pts[0].lon, 1e-6)
        assertEquals(40.7, pts[1].lat, 1e-6); assertEquals(-120.95, pts[1].lon, 1e-6)
        assertEquals(43.252, pts[2].lat, 1e-6); assertEquals(-126.453, pts[2].lon, 1e-6)
        assertTrue(Geo.decodePolyline("").isEmpty())
    }

    @Test fun osrmAnswerParsedAndErrorsRejected() {
        val ok = """{"code":"Ok","routes":[{"geometry":"_p~iF~ps|U_ulLnnqC_mqNvxq`@","distance":456789.1,"duration":18000.0,"legs":[]}],"waypoints":[]}"""
        val r = Osrm.parse(ok)!!
        assertFalse(r.estimated)
        assertEquals(456.789, r.distanceKm, 1e-3)
        assertEquals(5.0, r.durationH, 1e-9)
        assertEquals(3, r.points.size)
        assertNull(Osrm.parse("""{"code":"NoRoute","message":"x"}"""))
        assertNull(Osrm.parse("<html>busy</html>"))
        assertNull(Osrm.parse("""{"code":"Ok","routes":[]}"""))
        val u = Osrm.url(LatLon(35.6892, 51.389), LatLon(32.6546, 51.668))
        assertTrue(u, u.startsWith("https://router.project-osrm.org/route/v1/driving/51.38900,35.68920;51.66800,32.65460?"))
        assertTrue(u.contains("overview=full") && u.contains("geometries=polyline"))
        assertTrue(Osrm.userAgent("0.10.0").contains("ir.orsi.weather"))
    }

    @Test fun roadHazardsFromModelSteps() {
        fun s(t: Long = 0, temp: Double? = 5.0, wind: Double? = 2.0, sym: String? = "cloudy", p1: Double? = 0.0) =
            MetNo.Step(t = t, temp = temp, windMs = wind, sym1 = sym, precip1 = p1)
        assertEquals(emptySet<TripHazard>(), TripWeather.hazardsOf(s()))
        assertEquals(setOf(TripHazard.FREEZING), TripWeather.hazardsOf(s(temp = -0.5)))
        assertTrue(TripHazard.SNOW in TripWeather.hazardsOf(s(sym = "heavysnow", temp = -2.0)))
        assertFalse(TripHazard.HEAVY_RAIN in TripWeather.hazardsOf(s(sym = "heavysnow", p1 = 6.0)))
        assertEquals(setOf(TripHazard.FOG), TripWeather.hazardsOf(s(sym = "fog")))
        assertEquals(setOf(TripHazard.WIND), TripWeather.hazardsOf(s(wind = 12.0)))
        assertEquals(setOf(TripHazard.HEAVY_RAIN), TripWeather.hazardsOf(s(sym = "rain", p1 = 5.0)))
        assertTrue(TripHazard.THUNDER in TripWeather.hazardsOf(s(sym = "rainandthunder")))
    }

    @Test fun stopUsesStepAtArrivalAndWindowAfterIt() {
        val h = 3_600_000L
        val steps = (0 until 10).map { i ->
            MetNo.Step(t = i * h, temp = if (i == 6) -3.0 else 4.0, windMs = 3.0, sym1 = if (i == 0) "clearsky_day" else "cloudy", precip1 = 0.0)
        }
        val rs = RouteStation(st("a", 35.0, 51.0), 100.0, 2.0)
        // arrive at 4 h; margin 2 h covers the freezing hour 6
        val stop = TripWeather.stop(rs, etaMillis = 4 * h, nowMillis = 0, marginH = 2.0, steps = steps, observedNowC = 7.0)
        assertEquals(4.0, stop.etaTempC!!, 1e-9)
        assertEquals(7.0, stop.nowTempC!!, 1e-9)
        assertTrue(stop.nowObserved)
        assertEquals(0, stop.nowCode)
        assertTrue(stop.hasForecast)
        assertEquals(setOf(TripHazard.FREEZING), stop.hazards)
        // with no margin the freezing hour is outside the window
        assertTrue(TripWeather.stop(rs, 4 * h, 0, 0.0, steps, null).hazards.isEmpty())
        // beyond the forecast: no ETA values, no crash
        val late = TripWeather.stop(rs, 50 * h, 0, 1.0, steps, null)
        assertFalse(late.hasForecast)
        assertNull(late.etaTempC)
        assertNotNull(late.nowTempC)
        // no forecast at all
        assertFalse(TripWeather.stop(rs, h, 0, 1.0, null, null).hasForecast)
    }
}
