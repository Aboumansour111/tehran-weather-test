package ir.tehranweather.test

import ir.tehranweather.test.data.IrimoParser
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * Samples are REAL captures of the irimo.ir Tehran station page (id=1639), taken from the public test fixtures
 * of github.com/sepehr071/iran-weather-mcp (tests/fixtures/tehran.html and tehran_nodata.html). See test resources README.
 */
class IrimoParserTest {
    private fun res(name: String) = javaClass.classLoader!!.getResource(name)!!.readText(Charsets.UTF_8)

    @Test fun extractsCurrentTempFromRealSample() {
        assertEquals(15.0, IrimoParser.extractCurrentTemp(res("irimo_1639_sample.html"))!!, 0.0)
    }

    @Test fun parsesCurrentDetailsAndThreeDayForecast() {
        val d = IrimoParser.parse(res("irimo_1639_sample.html"))
        assertEquals("ابری", d.condition)
        assertEquals(33, d.humidity)
        assertEquals(7.0, d.windKmh!!, 0.0)
        assertEquals(3, d.forecast.size)
        assertEquals(10.0, d.forecast[0].minC!!, 0.0)
        assertEquals(16.0, d.forecast[0].maxC!!, 0.0)
        assertEquals(18.0, d.forecast[1].maxC!!, 0.0)
        assertEquals(15.0, d.forecast[2].minC!!, 0.0)
        assertEquals(20.0, d.forecast[2].maxC!!, 0.0)
        assertTrue(d.forecast[0].condition!!.startsWith("کمی ابری"))
    }

    @Test fun dashMeansNoData() {
        // The real "no data" page shows "-" in the main block (its meta description still says «صفر°», ignored).
        val d = IrimoParser.parse(res("irimo_1639_nodata_sample.html"))
        assertNull(d.tempC)
        assertNull(d.condition)
        assertTrue(d.forecast.isEmpty())
    }

    @Test fun doubleDashAndEmptyMeanNoData() {
        assertNull(IrimoParser.extractCurrentTemp("<div align=\"center\" class=\"\" style=\"font-size:48px;direction:ltr\">--</div>"))
        assertNull(IrimoParser.extractCurrentTemp("<div align=\"center\" class=\"\" style=\"font-size:48px;direction:ltr\"></div>"))
        assertNull(IrimoParser.extractCurrentTemp("<html>nothing</html>"))
        assertEquals(-3.0, IrimoParser.extractCurrentTemp("<div style=\"font-size:48px;direction:ltr\">-۳° c</div>")!!, 0.0)
    }
}
