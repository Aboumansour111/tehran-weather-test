package ir.tehranweather.test

import ir.tehranweather.test.data.DetailsParser
import ir.tehranweather.test.data.HistoryDay
import ir.tehranweather.test.data.MarineNow
import ir.tehranweather.test.data.OnThisDay
import ir.tehranweather.test.data.SeaAndHistory
import ir.tehranweather.test.data.StationDetails
import ir.tehranweather.test.ui.Fmt
import ir.tehranweather.test.ui.UiText
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/** 0.8.0: sea state for coastal stations and "this day in the last ten years". Samples captured 2026-12-10. */
class SeaAndHistoryTest {

    private fun res(name: String) = javaClass.classLoader!!.getResource(name)!!.readText(Charsets.UTF_8)

    @Test fun marineUrl() {
        val u = SeaAndHistory.marineUrl(27.2, 56.3667)
        assertTrue(u.startsWith("https://marine-api."))
        assertTrue(u.contains("wave_height") && u.contains("sea_surface_temperature"))
    }

    @Test fun coastalStationHasSea() {
        val m = SeaAndHistory.parseMarine(res("marine_sample.json"))!!
        assertEquals(0.34, m.waveHeightM!!, 1e-9)
        assertEquals(206, m.waveDirDeg)
        assertEquals(25.2, m.seaTempC!!, 1e-9)
        assertTrue(m.waveMaxTodayM != null)
    }

    @Test fun inlandStationHasNoSea() {
        assertNull(SeaAndHistory.parseMarine(res("marine_inland_sample.json")))
        assertNull(SeaAndHistory.parseMarine("{\"error\":true}"))
        assertNull(SeaAndHistory.parseMarine("nope"))
    }

    @Test fun historyUrlCoversTenFullYears() {
        val u = SeaAndHistory.historyUrl(35.6892, 51.389, "2026-12-10")
        assertTrue(u.startsWith("https://archive-api."))
        assertTrue(u.contains("start_date=2016-01-01&end_date=2025-12-31"))
    }

    @Test fun historyPicksTheSameDayEachYear() {
        val h = SeaAndHistory.parseHistory(res("archive_sample.json"), "2026-12-10")!!
        assertEquals("12-10", h.monthDay)
        assertEquals(10, h.days.size)
        assertEquals(2025, h.days.first().year) // newest first
        assertEquals(11.82, h.avgMax!!, 1e-6)
        assertEquals(HistoryDay(2023, 19.2, 5.2, 0.0), h.recordHigh)
        assertEquals(2016, h.recordLow!!.year)
        assertEquals(2, h.wetYears)
    }

    @Test fun historyForAMissingDayIsNull() {
        assertNull(SeaAndHistory.parseHistory(res("archive_sample.json"), "2026-02-30"))
        assertNull(SeaAndHistory.parseHistory("{}", "2026-12-10"))
    }

    @Test fun recordTiesPreferTheNewestHighAndLow() {
        val h = OnThisDay("01-01", listOf(HistoryDay(2020, 10.0, -2.0, 0.0), HistoryDay(2022, 10.0, -2.0, 0.0)))
        assertEquals(2022, h.recordHigh!!.year)
        assertEquals(2022, h.recordLow!!.year)
        assertNull(OnThisDay("01-01", emptyList()).avgMax)
    }

    @Test fun oldDetailsCacheStillDecodes() {
        val old = DetailsParser.decode("""{"stationId":"1","fetchedAtMillis":5}""")!!
        assertNull(old.marine)
        assertNull(old.history)
        val d = StationDetails("1", 5L, marine = MarineNow(waveHeightM = 0.3), history = OnThisDay("12-10", listOf(HistoryDay(2020, 1.0, 0.0, 0.0))))
        assertEquals(d, DetailsParser.decode(DetailsParser.encode(d)))
    }

    @Test fun persianText() {
        assertEquals("۰٫۳ متر", Fmt.waveM(0.34))
        assertEquals("۴٫۷ ثانیه", Fmt.seconds(4.65 + 0.001))
        assertEquals("۱۴۰۲", Fmt.jalaliYear(2023, "12-10"))
        assertEquals("در ۲ سال از ۱۰ سال بارش داشته", UiText.wetYears(2, 10))
        assertEquals("۳ درجه گرم‌تر", UiText.versusAverage(14.9, 11.8))
        assertEquals("۲ درجه سردتر", UiText.versusAverage(9.6, 11.8))
        assertEquals("هم‌اندازهٔ میانگین", UiText.versusAverage(11.9, 11.8))
        assertNull(UiText.versusAverage(null, 11.8))
        assertTrue(UiText.all.contains(UiText.ON_THIS_DAY))
    }
}

/** 0.8.0: the national map has province outlines, a smooth field clipped to Iran, and zoom. */
class MapFieldTest {
    private val provinces = ir.tehranweather.test.data.ProvinceShapes.parse(java.io.File("src/main/assets/provinces.txt").readText())

    @Test fun allProvincesLoad() {
        assertEquals(31, provinces.size)
        assertTrue(provinces.any { it.name == "تهران" })
        assertTrue(provinces.all { p -> p.rings.all { it.size % 2 == 0 } })
    }

    @Test fun borderContainsCitiesAndNotNeighbours() {
        ir.tehranweather.test.data.NationalMap.CITIES.forEach { (n, lat, lon) -> assertTrue(n, ir.tehranweather.test.data.NationalMap.inside(lat, lon)) }
        assertTrue(!ir.tehranweather.test.data.NationalMap.inside(33.31, 44.36)) // Baghdad
        assertTrue(!ir.tehranweather.test.data.NationalMap.inside(25.27, 55.30)) // Dubai
    }

    @Test fun fieldIsNaNOutsideAndSmoothInside() {
        val st = ir.tehranweather.test.data.Station(id = "1", nameFa = "تهران", nameEn = "Tehran", lat = 35.69, lon = 51.39, provinceId = 1)
        val r = ir.tehranweather.test.data.StationTemp(stationId = "1", tempC = 5.0, cloudCover = 100)
        val pts = listOf(ir.tehranweather.test.data.MapPoint(st, 3, r))
        val f = ir.tehranweather.test.data.NationalMap.field(pts, ir.tehranweather.test.data.MapLayer.CLOUD, 40, 36)
        assertTrue(f[0].isNaN()) // north-west corner is outside Iran
        assertTrue(f.any { !it.isNaN() && it > 2.9f })
    }

    @Test fun clearSkyIsTransparent() {
        val ink = androidx.compose.ui.graphics.Color.White
        assertEquals(0, ir.tehranweather.test.ui.fieldArgb(ir.tehranweather.test.data.MapLayer.PRECIP, 0f, ink))
        assertTrue(ir.tehranweather.test.ui.fieldArgb(ir.tehranweather.test.data.MapLayer.PRECIP, 3f, ink) != 0)
        assertEquals(0, ir.tehranweather.test.ui.fieldArgb(ir.tehranweather.test.data.MapLayer.CLOUD, Float.NaN, ink))
    }
}

class ProvinceLabelTest {
    @Test fun longNamesShortenOnTheFullView() {
        assertEquals("چهارمحال", ir.tehranweather.test.ui.shortProvince("چهارمحال و بختیاری"))
        assertEquals("تهران", ir.tehranweather.test.ui.shortProvince("تهران"))
    }
}
