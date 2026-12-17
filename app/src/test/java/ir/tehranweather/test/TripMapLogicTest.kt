package ir.tehranweather.test

import ir.tehranweather.test.data.LatLon
import ir.tehranweather.test.data.Station
import ir.tehranweather.test.data.TripHazard
import ir.tehranweather.test.data.TripStop
import ir.tehranweather.test.ui.TripMapLogic
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/** 0.10.1: marker clustering and hazard colouring of the route. */
class TripMapLogicTest {
    private fun stop(id: String, lat: Double, lon: Double, along: Double, hz: Set<TripHazard> = emptySet()) =
        TripStop(Station(id, "s$id", "S$id", lat, lon, 7), along, 0.0, 0L, hazards = hz)

    // Tehran stations a few km apart, then Qom ~130 km south.
    private val stops = listOf(
        stop("mehrabad", 35.68, 51.31, 0.0),
        stop("geophysics", 35.74, 51.38, 8.0),
        stop("chitgar", 35.73, 51.17, 15.0, setOf(TripHazard.FOG)),
        stop("qom", 34.64, 50.88, 130.0),
    )

    @Test fun nearbyStationsMergeWhenZoomedOutAndSplitWhenZoomedIn() {
        val far = TripMapLogic.cluster(stops, zoom = 6.0)
        assertEquals(2, far.size)
        assertEquals(3, far[0].size)
        assertEquals("chitgar", TripMapLogic.lead(far[0]).station.id) // hazard wins the chip
        val near = TripMapLogic.cluster(stops, zoom = 12.0)
        assertEquals(4, near.size)
    }

    @Test fun stationsWithoutCoordinatesAreSkipped() {
        val s = stops + TripStop(Station("x", "x", "x", null, null, 7), 50.0, 0.0, 0L)
        assertEquals(4, TripMapLogic.cluster(s, 12.0).sumOf { it.size })
    }

    @Test fun routeIsSplitIntoHazardRuns() {
        // 0..200 km north-south line, every ~11 km.
        val pts = (0..18).map { LatLon(35.0 - it * 0.1, 51.0) }
        val s = listOf(
            stop("a", 35.0, 51.0, 0.0),
            stop("b", 34.0, 51.0, 111.0, setOf(TripHazard.SNOW)),
            stop("c", 33.2, 51.0, 200.0),
        )
        val runs = TripMapLogic.hazardRuns(pts, s, reachKm = 30.0)
        assertTrue(runs.size >= 3)
        assertFalse(runs.first().hazard)
        assertTrue(runs.any { it.hazard })
        assertFalse(runs.last().hazard)
        assertEquals(0, runs.first().from)
        assertEquals(pts.size - 1, runs.last().to)
        runs.zipWithNext().forEach { (x, y) -> assertEquals(x.to, y.from) }
        assertTrue(TripMapLogic.hazardRuns(pts, emptyList()).none { it.hazard })
    }
}
