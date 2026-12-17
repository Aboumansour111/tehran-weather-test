package ir.tehranweather.test

import ir.tehranweather.test.data.Jalali
import ir.tehranweather.test.data.MetNo
import ir.tehranweather.test.data.MetNoEntry
import ir.tehranweather.test.data.MetNoResponse
import ir.tehranweather.test.data.MetNoSource
import ir.tehranweather.test.data.Sky
import ir.tehranweather.test.data.SunCalc
import ir.tehranweather.test.data.WeatherCodes
import ir.tehranweather.test.ui.Fmt
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File

/** 0.8.7: the model forecast comes from MET Norway Locationforecast 2.0 (metno_complete_tehran.json, real answer). */
class MetNoTest {
    companion object {
        /** A moment inside the fixture's first hour (07:00Z = 10:30 Tehran). */
        val NOW: Long = MetNo.parseUtc("2026-12-13T07:20:00Z")!!
    }

    private fun res(name: String) = javaClass.classLoader!!.getResource(name)!!.readText(Charsets.UTF_8)
    private val body get() = res("metno_complete_tehran.json")

    // ---- request ---------------------------------------------------------------------------------

    @Test fun urlTruncatesToFourDecimalsAndAddsAltitudeOnlyWhenKnown() {
        assertEquals("https://api.met.no/weatherapi/locationforecast/2.0/complete?lat=35.6892&lon=51.389", MetNo.url(35.6892, 51.389))
        assertEquals("35.6892", MetNo.coord(35.689299))
        assertEquals("51.3899", MetNo.coord(51.38999))
        assertEquals("-12.3456", MetNo.coord(-12.34567))
        assertEquals("50", MetNo.coord(50.0))
        assertTrue(MetNo.url(35.69, 51.31, 1191).endsWith("&altitude=1191"))
        assertFalse(MetNo.url(35.69, 51.31).contains("altitude"))
    }

    @Test fun identifyingUserAgent() {
        val ua = MetNo.userAgent("0.8.7")
        assertEquals("Orsi/0.8.7 ir.orsi.weather", ua)
        assertFalse(ua.lowercase().contains("okhttp"))
    }

    // ---- parsing ---------------------------------------------------------------------------------

    @Test fun parsesRealAnswer() {
        val steps = MetNo.steps(body)!!
        assertEquals(92, steps.size)
        val d = MetNo.parse(body, NOW, 35.6892, 51.389)!!
        assertEquals(8.0, d.tempC!!, 0.001)
        assertEquals(1.2 * 3.6, d.windKmh!!, 0.001) // m/s -> km/h
        assertEquals(0, d.weatherCode) // clearsky_day
        assertEquals(true, d.isDay)
        assertNotNull(d.humidity)
        assertNotNull(d.apparentC)
        // Hourly: 48 evenly spaced steps from the current hour, Tehran time (UTC+3:30, so :30).
        assertEquals(48, d.hourly.size)
        assertEquals("2026-12-13T10:30", d.hourly[0].time)
        assertEquals("2026-12-13T11:30", d.hourly[1].time)
        assertTrue(d.hourly.all { it.precipProbability == null })
        // Daily: 7 Tehran days, min/max from hourly temps and 6-hour extremes.
        assertEquals(7, d.daily.size)
        assertEquals("2026-12-13", d.daily[0].date)
        assertEquals("2026-12-19", d.daily[6].date)
        assertEquals(9.4, d.daily[1].maxC!!, 0.001)
        assertEquals(1.6, d.daily[1].minC!!, 0.001)
        assertEquals(-3.6, d.daily[6].minC!!, 0.001)
        assertTrue(d.daily.all { it.precipProbability == null && it.weatherCode != null && it.maxC!! >= it.minC!! })
        // A 15 mm day gets a precipitating symbol, a dry day does not.
        assertTrue(d.daily[4].weatherCode!! >= 51)
        assertTrue(d.daily[2].weatherCode!! < 51)
        assertNotNull(d.sunrise)
        assertNotNull(d.sunset)
    }

    @Test fun currentStepFollowsTheClock() {
        val later = MetNo.parse(body, NOW + 3 * 3_600_000L, 35.6892, 51.389)!!
        assertEquals("2026-12-13T13:30", later.hourly[0].time)
        // Before the first step: the first step is used.
        assertEquals("2026-12-13T10:30", MetNo.parse(body, NOW - 86_400_000L, 35.6892, 51.389)!!.hourly[0].time)
    }

    @Test fun precipitationIsCountedOncePerPeriod() {
        val h = 3_600_000L
        val t0 = MetNo.parseUtc("2026-12-14T20:00:00Z")!! // 23:30 Tehran
        val steps = listOf(
            MetNo.Step(t0, precip1 = 1.0, precip6 = 9.0),
            MetNo.Step(t0 + h, precip1 = 2.0, precip6 = 9.0), // 00:30 next day
            MetNo.Step(t0 + 2 * h, precip1 = 0.5, precip6 = 4.0), // last hourly step: its 6-hour amount bridges to the next step
            MetNo.Step(t0 + 8 * h, precip6 = 3.0),
            MetNo.Step(t0 + 14 * h, precip6 = 1.0),
        )
        val p = MetNo.precipByDay(steps)
        // 0.12.0: the 23:30–00:30 hour is split half and half across midnight.
        assertEquals(0.5, p["2026-12-14"]!!, 1e-9)
        assertEquals(0.5 + 2.0 + 4.0 + 3.0 + 1.0, p["2026-12-15"]!!, 1e-9) // the hourly steps' 6-hour sums (9.0) are never added
    }

    @Test fun sixHourPeriodAcrossMidnightIsSplitByHours() {
        val h = 3_600_000L
        val t0 = MetNo.parseUtc("Mon 2026-12-14 9:30 PM (UTC+03:30)")!! // 21:30 Tehran, period ends 03:30
        val p = MetNo.precipByDay(listOf(MetNo.Step(t0, precip6 = 6.0), MetNo.Step(t0 + 6 * h, precip6 = 0.0)))
        assertEquals(6.0 * 2.5 / 6, p["2026-12-14"]!!, 1e-9)
        assertEquals(6.0 * 3.5 / 6, p["2026-12-15"]!!, 1e-9)
        assertEquals(6.0, p.values.sum(), 1e-9) // nothing lost or counted twice
    }

    @Test fun badBodies() {
        assertNull(MetNo.parse("not json", NOW, 0.0, 0.0))
        assertNull(MetNo.parse("{}", NOW, 0.0, 0.0))
        assertNull(MetNo.parse("""{"properties":{"timeseries":[]}}""", NOW, 0.0, 0.0))
    }

    // ---- symbols ---------------------------------------------------------------------------------

    @Test fun symbolCodesMapToTheAppConditions() {
        assertEquals(0, MetNo.wmoOf("clearsky_day"))
        assertEquals(0, MetNo.wmoOf("clearsky_night"))
        assertEquals(0, MetNo.wmoOf("clearsky_polartwilight"))
        assertEquals(1, MetNo.wmoOf("fair_day"))
        assertEquals(2, MetNo.wmoOf("partlycloudy_night"))
        assertEquals(3, MetNo.wmoOf("cloudy"))
        assertEquals(45, MetNo.wmoOf("fog"))
        assertEquals(61, MetNo.wmoOf("lightrain"))
        assertEquals(63, MetNo.wmoOf("rain"))
        assertEquals(65, MetNo.wmoOf("heavyrain"))
        assertEquals(80, MetNo.wmoOf("lightrainshowers_day"))
        assertEquals(81, MetNo.wmoOf("rainshowers_night"))
        assertEquals(82, MetNo.wmoOf("heavyrainshowers_day"))
        assertEquals(68, MetNo.wmoOf("lightsleet"))
        assertEquals(68, MetNo.wmoOf("sleetshowers_day"))
        assertEquals(69, MetNo.wmoOf("heavysleet"))
        assertEquals(71, MetNo.wmoOf("lightsnow"))
        assertEquals(73, MetNo.wmoOf("snow"))
        assertEquals(75, MetNo.wmoOf("heavysnow"))
        assertEquals(85, MetNo.wmoOf("snowshowers_day"))
        assertEquals(86, MetNo.wmoOf("heavysnowshowers_night"))
        assertEquals(95, MetNo.wmoOf("rainandthunder"))
        assertEquals(95, MetNo.wmoOf("heavyrainshowersandthunder_day"))
        assertEquals(95, MetNo.wmoOf("lightssleetshowersandthunder_day")) // met.no's own spelling
        assertEquals(95, MetNo.wmoOf("snowandthunder"))
        assertNull(MetNo.wmoOf("somethingnew"))
        assertNull(MetNo.wmoOf(null))
        assertEquals(true, MetNo.isDaySymbol("fair_day"))
        assertEquals(false, MetNo.isDaySymbol("fair_night"))
        assertNull(MetNo.isDaySymbol("cloudy"))
    }

    @Test fun everySymbolInTheSampleHasAPersianLabelAndSky() {
        val symbols = MetNo.steps(body)!!.flatMap { listOfNotNull(it.sym1, it.sym6, it.sym12) }.toSet()
        assertTrue(symbols.size >= 5)
        symbols.forEach { s ->
            val code = MetNo.wmoOf(s)
            assertNotNull(s, code)
            assertFalse(s, WeatherCodes.persian(code) == "نامشخص")
            assertNotNull(s, WeatherCodes.skyOfCode(code))
        }
        assertEquals("برف و باران", WeatherCodes.persian(68))
        assertEquals(Sky.SNOW, WeatherCodes.skyOfCode(69))
        assertEquals(Sky.STORM, WeatherCodes.skyOfCode(95))
    }

    @Test fun weatherCodeAndShamsiDate() {
        assertEquals("صاف", WeatherCodes.persian(0))
        assertEquals("باران خفیف", WeatherCodes.persian(61))
        assertEquals(Triple(1405, 9, 19), Jalali.fromGregorian(2026, 12, 10))
        assertEquals(Triple(1405, 1, 1), Jalali.fromGregorian(2026, 3, 21))
        assertEquals("پنجشنبه ۱۹ آذر", Jalali.formatIsoDate("2026-12-10"))
    }

    // ---- sun -------------------------------------------------------------------------------------

    private fun minutes(hhmm: String) = hhmm.substring(0, 2).toInt() * 60 + hhmm.substring(3, 5).toInt()

    @Test fun sunTimesComputedLocally() {
        // Reference (published almanac, same point, 2026-12-10): sunrise 07:03, sunset 16:51 Tehran time.
        val (rise, set) = SunCalc.sunTimes(35.708237, 51.286224, "2026-12-10")!!
        assertTrue(rise, kotlin.math.abs(minutes(rise) - minutes("07:03")) <= 2)
        assertTrue(set, kotlin.math.abs(minutes(set) - minutes("16:51")) <= 2)
        assertEquals(true, SunCalc.isDay(35.7, 51.3, NOW))
        assertEquals(false, SunCalc.isDay(35.7, 51.3, NOW + 10 * 3_600_000L)) // 20:30 Tehran
        assertNull(SunCalc.sunTimes(80.0, 10.0, "2026-12-21")) // polar night
    }

    @Test fun hourLabels() {
        assertEquals("۱۰:۳۰", Fmt.hourOf("2026-12-13T10:30"))
        assertEquals("۱۳", Fmt.hourOf("2026-12-13T13:00"))
        assertEquals("", Fmt.hourRainLabel(null, 0.0))
        assertEquals("", Fmt.hourRainLabel(null, null))
        assertEquals("۰٫۴", Fmt.hourRainLabel(null, 0.4))
        assertEquals("۳۰٪", Fmt.hourRainLabel(30, 0.4))
    }

    // ---- caching and terms -----------------------------------------------------------------------

    private class Fake {
        val calls = mutableListOf<Pair<String, String?>>()
        var next: MetNoResponse = MetNoResponse(200, "{}", "Sun, 13 Dec 2026 07:45:04 GMT", "Sun, 13 Dec 2026 07:15:00 GMT")
        var store: MetNoEntry? = null
        val source = MetNoSource(
            transport = { u, ims -> calls += u to ims; next },
            load = { store },
            save = { store = it },
        )
    }

    private val url = MetNo.url(35.6892, 51.389)
    private val t0 = MetNo.parseUtc("2026-12-13T07:31:00Z")!!

    @Test fun neverAsksAgainBeforeExpires() {
        val f = Fake()
        assertEquals("{}", f.source.body(url, t0))
        assertEquals(listOf(url to null), f.calls)
        assertEquals(MetNoSource.parseHttpDate("Sun, 13 Dec 2026 07:45:04 GMT"), f.store!!.expiresAtMillis)
        f.source.body(url, t0 + 10 * 60_000L) // 07:41 < 07:45:04
        assertEquals(1, f.calls.size)
    }

    @Test fun conditionalRequestAndNotModified() {
        val f = Fake()
        f.source.body(url, t0)
        f.next = MetNoResponse(304, null, "Sun, 13 Dec 2026 08:15:00 GMT", null)
        val later = t0 + 20 * 60_000L
        assertEquals("{}", f.source.body(url, later))
        assertEquals("Sun, 13 Dec 2026 07:15:00 GMT", f.calls[1].second) // If-Modified-Since = Last-Modified
        assertEquals(MetNoSource.parseHttpDate("Sun, 13 Dec 2026 08:15:00 GMT"), f.store!!.expiresAtMillis)
        f.source.body(url, later + 60_000L)
        assertEquals(2, f.calls.size)
    }

    @Test fun throttledAnswerKeepsSavedCopyAndPauses() {
        val f = Fake()
        f.source.body(url, t0)
        f.next = MetNoResponse(429, retryAfter = "120")
        val later = t0 + 20 * 60_000L
        assertEquals("{}", f.source.body(url, later))
        f.source.body(url, later + 60_000L)
        assertEquals(2, f.calls.size) // paused at least THROTTLE_MS
        assertTrue(f.store!!.expiresAtMillis >= later + MetNoSource.THROTTLE_MS)
    }

    @Test fun throttledWithNothingSavedDoesNotHammer() {
        val f = Fake()
        f.next = MetNoResponse(429)
        assertNull(f.source.body(url, t0))
        assertNull(f.source.body(url, t0 + 60_000L))
        assertEquals(1, f.calls.size)
    }

    @Test fun deprecatedAnswerIsUsedAndFlagged() {
        val f = Fake()
        f.next = MetNoResponse(203, "{\"a\":1}", null, null)
        assertEquals("{\"a\":1}", f.source.body(url, t0))
        assertTrue(f.source.deprecatedWarning)
        assertEquals(t0 + MetNoSource.DEFAULT_TTL_MS, f.store!!.expiresAtMillis)
    }

    @Test fun networkFailureFallsBackToSavedCopy() {
        val f = Fake()
        f.source.body(url, t0)
        f.next = MetNoResponse(0)
        assertEquals("{}", f.source.body(url, t0 + 20 * 60_000L))
        f.next = MetNoResponse(500)
        assertNull(MetNoSource.decode("garbage"))
        assertEquals(f.store, MetNoSource.decode(MetNoSource.encode(f.store!!)))
    }

    // ---- no Open-Meteo forecast calls left ------------------------------------------------------

    /** The forecast path only ever builds api.met.no URLs. */
    @Test fun forecastRepositoryNeverCallsOpenMeteoForecast() {
        val f = Fake()
        f.next = MetNoResponse(200, body, null, null)
        listOf(35.6892 to 51.389, 37.2808 to 49.5832, 27.18 to 56.27).forEach { (la, lo) ->
            val b = f.source.body(MetNo.url(la, lo), t0)!!
            assertNotNull(MetNo.parse(b, NOW, la, lo))
            assertNotNull(MetNo.parseDetails(b, "x", NOW))
        }
        assertTrue(f.calls.isNotEmpty())
        f.calls.forEach { (u, _) ->
            assertTrue(u, u.startsWith("https://api.met.no/weatherapi/locationforecast/2.0/complete?"))
            assertFalse(u, u.contains("open-meteo"))
        }
        // 0.8.9: no Open-Meteo host anywhere in the app (see NoOpenMeteoTest).
        assertFalse(File("src/main/java/ir/tehranweather/test/data/OpenMeteoParser.kt").exists())
    }

    @Test fun aboutCreditsMetNorway() {
        assertTrue(ir.tehranweather.test.ui.Credits.DATA_MODEL.contains("پیش‌بینی مدل: مؤسسه هواشناسی نروژ (MET Norway)، مجوز CC BY 4.0"))
        assertTrue(File("src/main/java/ir/tehranweather/test/ui/AboutScreen.kt").readText().contains("Credits.DATA_MODEL, Credits.DATA_AIR,"))
        assertFalse(File("src/main/java/ir/tehranweather/test/ui/AboutScreen.kt").readText().contains("DATA_OPEN_METEO"))
    }
}
