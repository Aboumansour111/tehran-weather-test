package ir.tehranweather.test

import ir.tehranweather.test.data.LatLon
import ir.tehranweather.test.data.Station
import ir.tehranweather.test.data.StationParsers
import ir.tehranweather.test.data.TripEndpoint
import ir.tehranweather.test.data.TripHazard
import ir.tehranweather.test.data.TripPlan
import ir.tehranweather.test.data.TripRoute
import ir.tehranweather.test.data.TripStop
import ir.tehranweather.test.ui.TripSummary
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/** 0.12.0: the trip verdict line and the Persian-tolerant ranked station search. */
class TripSummaryTest {
    private fun stop(name: String, km: Double, vararg hz: TripHazard, forecast: Boolean = true) =
        TripStop(Station(name, name, name, 35.0, 51.0, 7), km, 0.0, 0L, hazards = hz.toSet(), hasForecast = forecast)

    private fun plan(stops: List<TripStop>, estimated: Boolean = false) = TripPlan(
        TripEndpoint("تهران مهرآباد", LatLon(35.69, 51.31)), TripEndpoint("اصفهان", LatLon(32.62, 51.67)),
        TripRoute(listOf(LatLon(35.69, 51.31), LatLon(32.62, 51.67)), 485.4, 5.55, estimated), 0L, 9, stops,
    )

    @Test fun noHazardsIsSafe() {
        val v = TripSummary.verdict(plan(listOf(stop("قم", 140.0), stop("کاشان", 250.0))))
        assertEquals(TripSummary.Level.SAFE, v.level)
        assertEquals("مسیر از نظر هوا امن است", v.title)
        assertTrue(v.lines.isEmpty())
    }

    @Test fun noForecastAtAllIsUnknownNotSafe() {
        val v = TripSummary.verdict(plan(listOf(stop("قم", 140.0, forecast = false))))
        assertEquals(TripSummary.Level.UNKNOWN, v.level)
        assertEquals(TripSummary.UNKNOWN, v.title)
    }

    @Test fun mostSeriousHazardLeadsWithItsStretch() {
        val stops = listOf(
            stop("قدس", 20.0, TripHazard.WIND, TripHazard.SNOW),
            stop("قم", 140.0, TripHazard.SNOW),
            stop("کاشان", 250.0, TripHazard.WIND),
            stop("نطنز", 330.0, TripHazard.SNOW),
        )
        val v = TripSummary.verdict(plan(stops))
        assertEquals(TripSummary.Level.DANGER, v.level)
        assertEquals("برف از قدس تا نطنز", v.title)
        assertEquals(listOf(TripHazard.SNOW, TripHazard.WIND), v.lines.map { it.hazard })
        assertEquals("برف از قدس تا نطنز (۳ ایستگاه)", v.lines[0].text)
        assertEquals("باد شدید از قدس تا کاشان", v.lines[1].text)
    }

    @Test fun singleStationAndCautionLevel() {
        val v = TripSummary.verdict(plan(listOf(stop("قم", 140.0), stop("کاشان", 250.0, TripHazard.HEAVY_RAIN))))
        assertEquals(TripSummary.Level.CAUTION, v.level)
        assertEquals("باران شدید در کاشان", v.title)
    }

    @Test fun distanceLine() {
        assertEquals("۴۸۵ کیلومتر · ۵ ساعت و ۳۳ دقیقه رانندگی", TripSummary.distanceLine(plan(emptyList()).route))
        assertTrue(TripSummary.distanceLine(plan(emptyList(), estimated = true).route).startsWith("حدود "))
    }

    @Test fun rankedSearchFoldsPersianVariantsAndPutsNamePrefixFirst() {
        val list = listOf(
            Station("1", "آبادان", "Abadan", 30.3, 48.3, 13),
            Station("2", "خرم آباد", "Khorramabad", 33.4, 48.3, 15),
            Station("3", "اصفهان", "Esfahan", 32.6, 51.7, 4),
            Station("4", "شهر کرد", "Shahrekord", 32.3, 50.8, 9),
            Station("5", "اسلام آباد غرب", "Eslamabad", 34.1, 46.5, 5),
        )
        // «ابادان» without the madda still finds «آبادان», and the name that starts with it comes first.
        assertEquals(listOf("1", "2", "5"), StationParsers.searchRanked(list, "اباد").map { it.id })
        assertEquals("1", StationParsers.searchRanked(list, "ابادان").first().id)
        // a word inside the name (after a space or a zero-width non-joiner) ranks above a match in the middle
        assertEquals("4", StationParsers.searchRanked(list, "کرد").first().id)
        assertEquals("3", StationParsers.searchRanked(list, "esf").single().id)
        assertEquals(5, StationParsers.searchRanked(list, "  ").size)
    }
}
