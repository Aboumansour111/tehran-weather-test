package ir.tehranweather.test

import ir.tehranweather.test.data.AirQuality
import ir.tehranweather.test.data.AqiBand
import ir.tehranweather.test.data.DetailsParser
import ir.tehranweather.test.data.ExtremesResult
import ir.tehranweather.test.data.MapLayer
import ir.tehranweather.test.data.NationalExtremes
import ir.tehranweather.test.data.NationalMap
import ir.tehranweather.test.data.Station
import ir.tehranweather.test.data.StationDetails
import ir.tehranweather.test.data.StationTemp
import ir.tehranweather.test.data.ThunderRisk
import ir.tehranweather.test.data.UvBand
import ir.tehranweather.test.ui.Fmt
import ir.tehranweather.test.ui.Screen
import ir.tehranweather.test.ui.StartDestination
import ir.tehranweather.test.ui.UiText
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/** 0.7.0: more details, air quality and the national cloud / precipitation / thunder map. */
class DetailsAndMapTest {

    private fun res(name: String) = javaClass.classLoader!!.getResource(name)!!.readText(Charsets.UTF_8)

    // ---- details ------------------------------------------------------------------------------

    @Test fun forecastUrlAsksForEveryDetailField() {
        val u = DetailsParser.forecastUrl(35.6892, 51.389)
        listOf("cloud_cover_low", "cloud_cover_mid", "cloud_cover_high", "cape", "uv_index", "dew_point_2m", "pressure_msl",
            "wind_gusts_10m", "freezing_level_height", "soil_temperature_0cm", "sunshine_duration", "forecast_hours=24")
            .forEach { assertTrue(it, u.contains(it)) }
        assertTrue(u.contains("latitude=35.6892&longitude=51.3890"))
    }

    @Test fun airUrlUsesAirQualityService() {
        val u = DetailsParser.airUrl(35.6892, 51.389)
        assertTrue(u.startsWith("https://air-quality-api."))
        listOf("us_aqi", "pm2_5", "pm10", "dust", "ozone").forEach { assertTrue(it, u.contains(it)) }
    }

    /** details_forecast_sample.json / air_quality_sample.json: real answers for Tehran, captured 2026-12-10. */
    @Test fun parsesRealForecastSample() {
        val d = DetailsParser.parseForecast(res("details_forecast_sample.json"), "40754", 5L)!!
        assertEquals("40754", d.stationId)
        assertEquals(5L, d.fetchedAtMillis)
        assertEquals(24, d.hours.size)
        assertNotNull(d.pressureHpa)
        assertNotNull(d.cloudCover)
        assertNotNull(d.sunshineSecondsToday)
        assertTrue(d.hours.first().time.contains("T"))
    }

    @Test fun parsesRealAirSample() {
        val a = DetailsParser.parseAir(res("air_quality_sample.json"))!!
        assertNotNull(a.usAqi)
        assertNotNull(a.pm25)
    }

    @Test fun badBodiesGiveNull() {
        assertNull(DetailsParser.parseForecast("not json", "1", 0))
        assertNull(DetailsParser.parseForecast("{\"error\":true,\"reason\":\"x\"}", "1", 0))
        assertNull(DetailsParser.parseAir("{}"))
        assertNull(DetailsParser.parseAir("{\"current\":{}}"))
    }

    @Test fun combineKeepsWhateverArrived() {
        val f = StationDetails("1", 1L, cloudCover = 40)
        val a = AirQuality(usAqi = 120)
        assertEquals(a, DetailsParser.combine(f, a, "1", 2L)!!.air)
        assertEquals(40, DetailsParser.combine(f, null, "1", 2L)!!.cloudCover)
        val onlyAir = DetailsParser.combine(null, a, "1", 2L)!!
        assertEquals(2L, onlyAir.fetchedAtMillis)
        assertNull(onlyAir.cloudCover)
        assertNull(DetailsParser.combine(null, null, "1", 2L))
    }

    @Test fun detailsCacheExpiresAfterThirtyMinutes() {
        val t0 = 1_000_000L
        assertTrue(DetailsParser.isFresh(t0, t0 + 29 * 60_000L))
        assertFalse(DetailsParser.isFresh(t0, t0 + 30 * 60_000L))
        assertFalse(DetailsParser.isFresh(t0, t0 - 1)) // clock went back
    }

    @Test fun detailsRoundTrip() {
        val d = StationDetails("9", 3L, cape = 1200.0, air = AirQuality(pm10 = 66.0))
        assertEquals(d, DetailsParser.decode(DetailsParser.encode(d)))
        assertNull(DetailsParser.decode("garbage"))
    }

    @Test fun thunderRiskFromCapeAndCode() {
        assertEquals(ThunderRisk.NONE, ThunderRisk.of(null, null))
        assertEquals(ThunderRisk.NONE, ThunderRisk.of(100.0, 3))
        assertEquals(ThunderRisk.LOW, ThunderRisk.of(300.0, 0))
        assertEquals(ThunderRisk.MODERATE, ThunderRisk.of(1500.0, 0))
        assertEquals(ThunderRisk.HIGH, ThunderRisk.of(2600.0, 0))
        assertEquals(ThunderRisk.HIGH, ThunderRisk.of(0.0, 95))
        assertEquals(ThunderRisk.HIGH, ThunderRisk.of(null, 99))
    }

    @Test fun peakThunderLooksAhead() {
        val d = DetailsParser.parseForecast(res("details_forecast_sample.json"), "1", 0)!!
        val stormy = d.copy(hours = d.hours.mapIndexed { i, h -> if (i == 5) h.copy(weatherCode = 95) else h })
        assertEquals(ThunderRisk.HIGH, DetailsParser.peakThunder(stormy))
    }

    @Test fun aqiBands() {
        assertNull(AqiBand.of(null))
        assertEquals(AqiBand.GOOD, AqiBand.of(50))
        assertEquals(AqiBand.MODERATE, AqiBand.of(51))
        assertEquals(AqiBand.SENSITIVE, AqiBand.of(150))
        assertEquals(AqiBand.UNHEALTHY, AqiBand.of(151))
        assertEquals(AqiBand.VERY_UNHEALTHY, AqiBand.of(300))
        assertEquals(AqiBand.HAZARDOUS, AqiBand.of(301))
    }

    @Test fun uvBands() {
        assertNull(UvBand.of(null))
        assertEquals(UvBand.LOW, UvBand.of(2.9))
        assertEquals(UvBand.MODERATE, UvBand.of(3.0))
        assertEquals(UvBand.HIGH, UvBand.of(7.9))
        assertEquals(UvBand.VERY_HIGH, UvBand.of(10.0))
        assertEquals(UvBand.EXTREME, UvBand.of(11.0))
    }

    @Test fun persianFormats() {
        assertEquals("۹ ساعت و ۵ دقیقه", Fmt.duration(9 * 3600.0 + 5 * 60))
        assertEquals("۲ ساعت", Fmt.duration(7200.0))
        assertEquals("۴۵ دقیقه", Fmt.duration(2700.0))
        assertEquals("–", Fmt.duration(null))
        assertEquals("۱۰۲۱ هکتوپاسکال", Fmt.hpa(1021.3))
        assertEquals("۱۷۲۰ متر", Fmt.meters(1720.0))
        assertEquals("۳٫۵", Fmt.uv(3.46))
    }

    // ---- map ----------------------------------------------------------------------------------

    private fun st(id: String, name: String, lat: Double?, lon: Double?) = Station(id, name, "", lat, lon, 7)

    @Test fun sweepAlsoAsksForMapLayers() {
        val u = NationalExtremes.url(listOf(st("1", "a", 35.0, 51.0)))
        assertTrue(u.contains("current=temperature_2m,weather_code,cloud_cover,precipitation,cape"))
    }

    @Test fun parseBatchReadsMapLayers() {
        val b = listOf(st("1", "a", 35.0, 51.0), st("2", "b", 30.0, 50.0))
        val body = """[{"location_id":0,"current":{"temperature_2m":4.0,"weather_code":95,"cloud_cover":90,"precipitation":1.2,"cape":800.0}},
            {"location_id":1,"current":{"temperature_2m":10.0,"weather_code":0,"cloud_cover":0,"precipitation":0.0,"cape":0.0}}]"""
        val r = NationalExtremes.parseBatch(body, b)!!
        assertEquals(StationTemp("1", 4.0, 95, 90, 1.2, 800.0), r[0])
        assertEquals(StationTemp("2", 10.0, 0, 0, 0.0, 0.0), r[1])
    }

    @Test fun oldSweepsHaveNoLayers() {
        val old = ExtremesResult(listOf(StationTemp("1", 2.0, 0)), 0L, 1, 1)
        assertFalse(NationalMap.hasLayers(old))
        assertTrue(NationalMap.hasLayers(old.copy(readings = listOf(StationTemp("1", 2.0, 0, cloudCover = 10)))))
        // An old cached sweep decodes with empty layers.
        val decoded = NationalExtremes.decode("""{"readings":[{"stationId":"1","tempC":2.0}],"fetchedAtMillis":0,"checked":1,"total":1}""")!!
        assertNull(decoded.readings[0].cloudCover)
    }

    @Test fun layerLevels() {
        assertEquals(listOf(0, 1, 2, 3), listOf(0, 30, 60, 100).map { NationalMap.cloudLevel(it) })
        assertNull(NationalMap.cloudLevel(null))
        assertEquals(0, NationalMap.precipLevel(0.0, 0))
        assertEquals(1, NationalMap.precipLevel(0.1, 61))
        assertEquals(1, NationalMap.precipLevel(0.0, 61)) // the code says it rains
        assertEquals(2, NationalMap.precipLevel(0.5, 63))
        assertEquals(3, NationalMap.precipLevel(3.0, 65))
        assertNull(NationalMap.precipLevel(null, null))
        assertEquals(3, NationalMap.level(MapLayer.THUNDER, StationTemp("1", 0.0, 96, cape = 0.0)))
        assertNull(NationalMap.level(MapLayer.THUNDER, StationTemp("1", 0.0, null)))
    }

    @Test fun pointsSkipUnknownStationsAndDrawStrongestLast() {
        val stations = listOf(st("1", "a", 35.0, 51.0), st("2", "b", 30.0, 50.0), st("3", "c", null, null))
        val r = ExtremesResult(
            listOf(
                StationTemp("1", 0.0, 0, cloudCover = 95),
                StationTemp("2", 0.0, 0, cloudCover = 5),
                StationTemp("3", 0.0, 0, cloudCover = 50),
                StationTemp("9", 0.0, 0, cloudCover = 50),
            ),
            0L, 4, 4,
        )
        val pts = NationalMap.points(r, stations, MapLayer.CLOUD)
        assertEquals(listOf("2", "1"), pts.map { it.station.id })
        assertEquals(1, NationalMap.activeCount(pts))
    }

    @Test fun projectionAndTap() {
        val (x, y) = NationalMap.project(NationalMap.LAT_MAX, NationalMap.LON_MIN)
        assertEquals(0f, x, 1e-4f)
        assertEquals(0f, y, 1e-4f)
        val (x2, y2) = NationalMap.project(NationalMap.LAT_MIN, NationalMap.LON_MAX)
        assertEquals(1f, x2, 1e-4f)
        assertEquals(1f, y2, 1e-4f)
        assertTrue(NationalMap.aspect in 1.0f..1.2f)
        val tehran = st("40754", "تهران", 35.68, 51.31)
        val pts = listOf(ir.tehranweather.test.data.MapPoint(tehran, 1, StationTemp("40754", 0.0, 0)))
        val (tx, ty) = NationalMap.project(35.68, 51.31)
        assertEquals("40754", NationalMap.nearest(pts, tx + 0.01f, ty)!!.station.id)
        assertNull(NationalMap.nearest(pts, 0.95f, 0.95f))
    }

    // ---- wiring -------------------------------------------------------------------------------

    @Test fun newScreensReturnHomeOnBack() {
        assertTrue(StartDestination.backReturnsHome(Screen.DETAILS))
        assertTrue(StartDestination.backReturnsHome(Screen.MAP))
    }

    @Test fun labelsAreListedAndPersian() {
        assertTrue(UiText.all.containsAll(listOf(UiText.DETAILS, UiText.MAP, UiText.AIR_QUALITY, UiText.THUNDER_RISK)))
        assertEquals("نقشهٔ ابر، بارش و رعدوبرق", UiText.MAP)
        assertEquals(4, UiText.levels(MapLayer.PRECIP).size)
        assertEquals("بارش در ۱۲ ایستگاه از ۵۸۰ ایستگاه", UiText.activeOn(MapLayer.PRECIP, 12, 580))
    }
}
