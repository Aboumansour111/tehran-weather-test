package ir.tehranweather.test

import ir.tehranweather.test.data.IrimoApiParser
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/** Samples are REAL responses of webapp.irimo.ir/metapi for station 40754 (Tehran Mehrabad), captured 2026-12-10. */
class IrimoApiParserTest {
    private fun res(name: String) = javaClass.classLoader!!.getResource(name)!!.readText(Charsets.UTF_8)

    @Test fun parsesRealCurrentSample() {
        val c = IrimoApiParser.parseCurrent(res("irimo_api_weatherapi_40754.json"))
        assertEquals("تهران مهرآباد", c.stationTitle)
        assertEquals(7.0, c.tempC!!, 0.0)
        assertEquals(5.0, c.feelsLikeC!!, 0.0)
        assertEquals("صاف", c.condition)
        assertEquals(13, c.humidity)
        assertEquals(11.0, c.windMs!!, 0.0)
        assertEquals(-0.5, c.minC!!, 0.0)
        assertEquals(8.6, c.maxC!!, 0.0)
        assertEquals(9999.0, c.visibilityM!!, 0.0)
        assertEquals(0.0, c.rainMm!!, 0.0)
        assertEquals("پنجشنبه ۱۹ آذر، ساعت ۰۸:۳۰", c.observedAt)
    }

    @Test fun parsesRealForecastSampleWithShamsiDates() {
        val days = IrimoApiParser.parseForecast(res("irimo_api_forecast_40754.json"))
        assertEquals(5, days.size)
        assertEquals("2026-12-10", days[0].date)
        assertEquals("پنجشنبه ۱۹ آذر", days[0].label)
        assertEquals(7.0, days[0].maxC!!, 0.0)
        assertEquals(-1.0, days[0].minC!!, 0.0)
        assertEquals("صاف همراه با وزش بادشدید و کاهش دما", days[0].condition)
        assertEquals(8.0, days[1].maxC!!, 0.0)
        assertEquals(0.0, days[1].minC!!, 0.0)
        assertEquals(10.0, days[2].maxC!!, 0.0)
        assertEquals(11.0, days[3].maxC!!, 0.0)
        assertEquals("2026-12-14", days[4].date)
        assertEquals("دوشنبه ۲۳ آذر", days[4].label)
        assertEquals(13.0, days[4].maxC!!, 0.0)
        assertEquals(3.0, days[4].minC!!, 0.0)
        days.forEach { d ->
            assertFalse(d.condition!!.endsWith(" "))
            assertFalse(d.condition!!.contains('ي')) // Arabic yeh normalized to Persian
        }
    }

    @Test fun updateTimeAlsoAcceptsAmPmForm() {
        assertEquals("پنجشنبه ۱۹ آذر، ساعت ۱۳:۲۵", IrimoApiParser.formatUpdateTime("Thu 2026-12-10 1:25 PM"))
        assertEquals("نامشخص", IrimoApiParser.formatUpdateTime(" نامشخص "))
    }

    @Test fun nullDashAndMissingAreNoData() {
        val c = IrimoApiParser.parseCurrent(
            """{"temprature_c":"--","sensation_temperature":null,"humidity":"","weather_desc_farsi":"--"}""",
        )
        assertNull(c.tempC)
        assertNull(c.feelsLikeC)
        assertNull(c.humidity)
        assertNull(c.condition)
        assertNull(c.windMs)
        assertNull(c.observedAt)
    }

    @Test fun forecastSkipsEmptyDaysAndKeepsDateOffsets() {
        val days = IrimoApiParser.parseForecast(
            """[{"date":"2026/12/31","d1maxtemp":"5","d1mintemp":null,"d2maxtemp":null,"d2mintemp":"--",
               "d3maxtemp":"-2","d3mintemp":"-6","weather_72_day_fa":"برفی  "}]""",
        )
        assertEquals(2, days.size)
        assertEquals(5.0, days[0].maxC!!, 0.0)
        assertNull(days[0].minC)
        assertEquals("2027-01-02", days[1].date)
        assertEquals(-6.0, days[1].minC!!, 0.0)
        assertEquals("برفی", days[1].condition)
    }

    @Test fun emptyOrGarbageForecastGivesNoDays() {
        assertTrue(IrimoApiParser.parseForecast("[]").isEmpty())
        assertTrue(IrimoApiParser.parseForecast("[{}]").isEmpty())
    }
}
