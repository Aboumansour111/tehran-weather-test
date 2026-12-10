package ir.tehranweather.test

import ir.tehranweather.test.data.IrimoApiParser
import ir.tehranweather.test.data.IrimoData
import ir.tehranweather.test.data.OpenMeteoParser
import ir.tehranweather.test.data.SnapshotBuilder
import ir.tehranweather.test.data.Source
import ir.tehranweather.test.data.SourceStatus
import ir.tehranweather.test.data.StatusKey
import ir.tehranweather.test.data.WeatherRepository
import ir.tehranweather.test.ui.WeatherUiState
import ir.tehranweather.test.ui.afterRefresh
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/** Bug from v0.1.0: irimo HTML 200 without temp + Open-Meteo OK -> no current-weather card. */
class CurrentWeatherFallbackTest {
    private fun res(name: String) = javaClass.classLoader!!.getResource(name)!!.readText(Charsets.UTF_8)
    private val om get() = OpenMeteoParser.parse(res("open_meteo_sample.json"))
    private val htmlNoTemp = IrimoData(tempC = null, condition = null, humidity = null, windKmh = null, forecast = emptyList())

    @Test fun ownerPhoneScenarioFallsBackToOpenMeteoAndShowsCard() {
        val snap = SnapshotBuilder.build(null, emptyList(), htmlNoTemp, om, 1L)
        assertNotNull(snap)
        assertEquals(Source.OPEN_METEO, snap!!.source)
        assertEquals(om.tempC!!, snap.tempC!!, 0.0)
        assertTrue(snap.daily.isNotEmpty())

        val outcome = WeatherRepository.RefreshOutcome(
            snapshot = snap,
            statuses = mapOf(
                StatusKey.IRIMO_JSON_CURRENT to SourceStatus(false, 20000, null, "Timeout"),
                StatusKey.IRIMO_HTML to SourceStatus(false, 900, 200, "no temp"),
                StatusKey.OPEN_METEO to SourceStatus(true, 134, 200, null),
            ),
            fromCache = false,
        )
        val ui = WeatherUiState(loading = true).afterRefresh(outcome)
        assertTrue(ui.showCurrentCard)
        assertFalse(ui.loading)
        assertFalse(ui.offline)
        assertEquals(Source.OPEN_METEO, ui.snapshot!!.source)
        assertEquals(200, ui.statuses[StatusKey.IRIMO_HTML]!!.httpCode)
        assertTrue(ui.statuses[StatusKey.OPEN_METEO]!!.ok)
    }

    @Test fun irimoJsonWinsWhenAvailable() {
        val cur = IrimoApiParser.parseCurrent(res("irimo_api_weatherapi_40754.json"))
        val fc = IrimoApiParser.parseForecast(res("irimo_api_forecast_40754.json"))
        val snap = SnapshotBuilder.build(cur, fc, htmlNoTemp, om, 1L)!!
        assertEquals(Source.IRIMO, snap.source)
        assertEquals(7.0, snap.tempC!!, 0.0)
        assertEquals(5.0, snap.feelsLikeC!!, 0.0)
        assertEquals(39.6, snap.windKmh!!, 0.001) // 11 m/s
        assertEquals(5, snap.irimoForecast.size)
        assertTrue(snap.daily.isNotEmpty()) // Open-Meteo 7-day still kept
    }

    @Test fun irimoJsonWithoutTempFallsBackToOpenMeteoButKeepsIrimoForecast() {
        val fc = IrimoApiParser.parseForecast(res("irimo_api_forecast_40754.json"))
        val snap = SnapshotBuilder.build(null, fc, null, om, 1L)!!
        assertEquals(Source.OPEN_METEO, snap.source)
        assertEquals(5, snap.irimoForecast.size)
    }

    @Test fun allSourcesFailKeepsCachedSnapshotOffline() {
        assertNull(SnapshotBuilder.build(null, emptyList(), null, null, 1L))
        val cached = SnapshotBuilder.build(null, emptyList(), null, om, 1L)
        val prev = WeatherUiState(snapshot = cached)
        val ui = prev.afterRefresh(WeatherRepository.RefreshOutcome(null, emptyMap(), fromCache = true))
        assertTrue(ui.showCurrentCard)
        assertTrue(ui.offline)
        assertEquals(cached, ui.snapshot)
    }
}
