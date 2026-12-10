package ir.tehranweather.test

import ir.tehranweather.test.data.Jalali
import ir.tehranweather.test.data.OpenMeteoParser
import ir.tehranweather.test.data.WeatherCodes
import org.junit.Assert.assertEquals
import org.junit.Test

/** open_meteo_sample.json is a real response of the app's Open-Meteo URL, captured 2026-12-10. */
class OpenMeteoParserTest {
    private fun res(name: String) = javaClass.classLoader!!.getResource(name)!!.readText(Charsets.UTF_8)

    @Test fun parsesCurrentAndSevenDays() {
        val d = OpenMeteoParser.parse(res("open_meteo_sample.json"))
        assertEquals(-2.7, d.tempC!!, 0.001)
        assertEquals(64, d.humidity)
        assertEquals(-6.5, d.apparentC!!, 0.001)
        assertEquals(0, d.weatherCode)
        assertEquals(4.8, d.windKmh!!, 0.001)
        assertEquals(7, d.daily.size)
        assertEquals("2026-12-10", d.daily[0].date)
        assertEquals(7.0, d.daily[0].maxC!!, 0.001)
        assertEquals(-2.9, d.daily[0].minC!!, 0.001)
        assertEquals(30, d.daily[6].precipProbability)
        assertEquals(51, d.daily[6].weatherCode)
    }

    @Test fun toleratesMissingFields() {
        val d = OpenMeteoParser.parse("{\"current\":{\"temperature_2m\":null}}")
        assertEquals(null, d.tempC)
        assertEquals(0, d.daily.size)
    }

    @Test fun weatherCodeAndShamsiDate() {
        assertEquals("صاف", WeatherCodes.persian(0))
        assertEquals("باران خفیف", WeatherCodes.persian(61))
        assertEquals(Triple(1405, 9, 19), Jalali.fromGregorian(2026, 12, 10))
        assertEquals(Triple(1405, 1, 1), Jalali.fromGregorian(2026, 3, 21))
        assertEquals("پنجشنبه ۱۹ آذر", Jalali.formatIsoDate("2026-12-10"))
    }
}
