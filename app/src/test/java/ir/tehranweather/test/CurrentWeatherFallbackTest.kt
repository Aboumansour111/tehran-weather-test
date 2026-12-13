package ir.tehranweather.test

import ir.tehranweather.test.data.IrimoApiParser
import ir.tehranweather.test.data.MetNo
import ir.tehranweather.test.data.SnapshotBuilder
import ir.tehranweather.test.data.WeatherRepository
import ir.tehranweather.test.data.Station
import ir.tehranweather.test.ui.WeatherUiState
import ir.tehranweather.test.ui.afterRefresh
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class CurrentWeatherFallbackTest {
    private fun res(name: String) = javaClass.classLoader!!.getResource(name)!!.readText(Charsets.UTF_8)
    private val om get() = MetNo.parse(res("metno_complete_tehran.json"), MetNoTest.NOW, 35.69, 51.31)!!
    private val mehrabad = Station("40754", "تهران مهرآباد", "Tehran", 35.69, 51.31, 7)

    @Test fun irimoCurrentWinsWhenAvailable() {
        val cur = IrimoApiParser.parseCurrent(res("irimo_api_weatherapi_40754.json"))
        val fc = IrimoApiParser.parseForecast(res("irimo_api_forecast_40754.json"))
        val snap = SnapshotBuilder.build("40754", cur, fc, om, 1L)!!
        assertTrue(snap.currentFromIrimo)
        assertEquals(7.0, snap.tempC!!, 0.0)
        assertEquals(5.0, snap.feelsLikeC!!, 0.0)
        assertEquals(39.6, snap.windKmh!!, 0.001) // 11 m/s
        assertEquals(260, snap.windDirDeg)
        assertEquals(5, snap.irimoForecast.size)
        assertEquals(7, snap.daily.size) // model forecast kept side by side
        assertEquals(48, snap.hourly.size)
    }

    @Test fun irimoCurrentFailsFallsBackSilentlyToModel() {
        val fc = IrimoApiParser.parseForecast(res("irimo_api_forecast_40754.json"))
        val snap = SnapshotBuilder.build("40754", null, fc, om, 1L)!!
        assertFalse(snap.currentFromIrimo)
        assertEquals(om.tempC!!, snap.tempC!!, 0.0)
        assertEquals("صاف", snap.condition)
        assertEquals(5, snap.irimoForecast.size)
    }

    @Test fun irimoWithoutTempButModelOk() {
        val empty = IrimoApiParser.parseCurrent("""{"temprature_c":null,"weather_desc_farsi":"--"}""")
        val snap = SnapshotBuilder.build("40754", empty, emptyList(), om, 1L)
        assertNotNull(snap)
        assertFalse(snap!!.currentFromIrimo)
    }

    @Test fun allSourcesFailKeepsCachedSnapshotOffline() {
        assertNull(SnapshotBuilder.build("40754", null, emptyList(), null, 1L))
        val cached = SnapshotBuilder.build("40754", null, emptyList(), om, 1L)
        val prev = WeatherUiState(station = mehrabad, snapshot = cached, loading = true)
        val ui = prev.afterRefresh("40754", WeatherRepository.RefreshOutcome(null, fromCache = true))
        assertTrue(ui.offline)
        assertFalse(ui.loading)
        assertEquals(cached, ui.snapshot)
    }

    @Test fun refreshForAnotherStationIsIgnored() {
        val prev = WeatherUiState(station = mehrabad, loading = true)
        val other = SnapshotBuilder.build("40704", null, emptyList(), om, 1L)
        val ui = prev.afterRefresh("40704", WeatherRepository.RefreshOutcome(other, fromCache = false))
        assertTrue(ui.loading)
        assertNull(ui.snapshot)
    }
}
