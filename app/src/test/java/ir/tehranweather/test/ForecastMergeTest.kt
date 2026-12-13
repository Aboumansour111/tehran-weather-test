package ir.tehranweather.test

import ir.tehranweather.test.data.DailyForecast
import ir.tehranweather.test.data.ForecastMerge
import ir.tehranweather.test.data.IrimoApiParser
import ir.tehranweather.test.data.IrimoDay
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class ForecastMergeTest {
    private fun res(name: String) = javaClass.classLoader!!.getResource(name)!!.readText(Charsets.UTF_8)

    @Test fun mergesBothSourcesByDate() {
        val irimo = IrimoApiParser.parseForecast(res("irimo_api_forecast_40754.json"))
        val model = (10..16).map { DailyForecast("2026-12-$it", 9.0, 1.0, null, 0) }
        val days = ForecastMerge.merge(irimo, model, "2026-12-10")
        assertEquals(7, days.size)
        assertEquals("2026-12-10", days[0].date)
        assertNotNull(days[0].irimo)
        assertNotNull(days[0].model)
        assertNull(days[6].irimo) // IRIMO has 5 days, model 7
        assertNotNull(days[6].model)
        assertEquals(days.map { it.date }.sorted(), days.map { it.date })
    }

    @Test fun dropsPastDaysAndHandlesEmpty() {
        val irimo = listOf(IrimoDay("a", null, 1.0, 5.0, "2026-12-09"), IrimoDay("b", null, 2.0, 6.0, "2026-12-10"))
        val days = ForecastMerge.merge(irimo, emptyList(), "2026-12-10")
        assertEquals(1, days.size)
        assertTrue(ForecastMerge.merge(emptyList(), emptyList()).isEmpty())
        assertNull(ForecastMerge.range(emptyList()))
    }

    @Test fun sharedRangeCoversBothSources() {
        val days = ForecastMerge.merge(
            listOf(IrimoDay("a", null, -3.0, 4.0, "2026-12-10")),
            listOf(DailyForecast("2026-12-10", 9.0, -1.0, 0, 0)),
        )
        assertEquals(-3.0 to 9.0, ForecastMerge.range(days))
    }

    @Test fun staleIrimoBulletinIsDropped() {
        val json = """[{"date":"2020/07/26","d1maxtemp":"38","d1mintemp":"25"}]"""
        assertTrue(IrimoApiParser.parseForecast(json, minDate = "2026-12-10").isEmpty())
        assertEquals(1, IrimoApiParser.parseForecast(json).size)
        assertTrue(IrimoApiParser.parseForecast("").isEmpty())
    }
}
