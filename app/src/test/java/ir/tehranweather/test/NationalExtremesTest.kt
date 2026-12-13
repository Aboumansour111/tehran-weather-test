package ir.tehranweather.test

import ir.tehranweather.test.data.ExtremeKind
import ir.tehranweather.test.data.ExtremesResult
import ir.tehranweather.test.data.NationalExtremes
import ir.tehranweather.test.data.Station
import ir.tehranweather.test.data.StationParsers
import ir.tehranweather.test.data.StationTemp
import ir.tehranweather.test.ui.Screen
import ir.tehranweather.test.ui.StartDestination
import ir.tehranweather.test.ui.UiText
import ir.tehranweather.test.ui.UpdatedLabel
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File

/** 0.6.0: coldest / warmest station in the country right now. */
class NationalExtremesTest {

    private fun st(id: String, name: String, lat: Double? = 30.0 + id.hashCode() % 7, lon: Double? = 50.0) =
        Station(id, name, "", lat, lon, 7)

    private fun many(n: Int) = (1..n).map { st("s$it", "ایستگاه $it", 25.0 + it * 0.01, 45.0 + it * 0.01) }

    private val bundled by lazy { StationParsers.parseStationList(File("src/main/assets/stations.json").readText()) }

    /** Real public.json rows captured 2026-12-13 08:00 Tehran (see resources/README.md). */
    private val sample by lazy { javaClass.classLoader!!.getResource("public_extremes_sample.json")!!.readText() }

    // --- one IRIMO request ------------------------------------------------------------------

    @Test fun bundledStationsWithCoordinates() {
        assertEquals(581, bundled.size)
        assertEquals(bundled.count { it.lat != null && it.lon != null }, NationalExtremes.withCoords(bundled).size)
    }

    @Test fun sourceIsIrimoPublicSnapshot() {
        assertEquals("https://webapp.irimo.ir/metapi/public.json", NationalExtremes.URL)
    }

    @Test fun stationsWithoutCoordinatesAreSkipped() {
        val list = listOf(st("1", "a"), st("2", "b", lat = null), st("3", "c", lon = null))
        assertEquals(listOf("1"), NationalExtremes.withCoords(list).map { it.id })
    }

    // --- parsing public.json ------------------------------------------------------------------

    @Test fun parsesRealPublicRows() {
        val r = NationalExtremes.parsePublic(sample, bundled, 42L)!!
        // 10 rows: one station not in the app's list (19886), one without temperature (99686) and one report
        // 7 h older than the newest (18720) are left out.
        assertEquals(listOf("40733", "40754", "99375", "40702", "40781", "99370", "19998"), r.readings.map { it.stationId })
        assertEquals(7, r.checked)
        assertEquals(NationalExtremes.withCoords(bundled).size, r.total)
        assertTrue(r.partial)
        assertEquals(42L, r.fetchedAtMillis)
        val byId = r.readings.associateBy { it.stationId }
        // Tehran Mehrabad: weather id 1 = صاف, no cloud group.
        assertEquals(StationTemp("40754", 8.0, 0, null, 0.0, null, "صاف", 1797136200000L), byId["40754"])
        // Khodabandeh: id 5 (ابری), 7 oktas.
        assertEquals(87, byId["40733"]!!.cloudCover)
        assertEquals(3, byId["40733"]!!.weatherCode)
        // Shahriar: id 20 = dust; ww 5 (haze) maps to no code, the Persian text drives the icon.
        assertEquals("غبار آلود", byId["99375"]!!.conditionFa)
        assertNull(byId["99375"]!!.weatherCode)
        // Mehran: id 31 = rain.
        assertEquals(61, byId["40781"]!!.weatherCode)
        assertEquals(100, byId["40702"]!!.cloudCover)
        val cold = NationalExtremes.rank(r, bundled, ExtremeKind.COLDEST)
        assertEquals("99370", cold.first().station.id)
        assertEquals(-3.4, cold.first().tempC, 0.0)
        assertEquals("19998", NationalExtremes.rank(r, bundled, ExtremeKind.WARMEST).first().station.id)
        assertEquals("صاف", NationalExtremes.rank(r, bundled, ExtremeKind.WARMEST).first { it.station.id == "40754" }.conditionFa)
    }

    @Test fun badBodiesGiveNull() {
        assertNull(NationalExtremes.parsePublic("not json", bundled, 0L))
        assertNull(NationalExtremes.parsePublic("{}", bundled, 0L))
        assertNull(NationalExtremes.parsePublic("[]", bundled, 0L))
        assertNull(NationalExtremes.parsePublic(sample, emptyList(), 0L))
        val noTemp = """[{"wmo_code":"40754","t":null},{"wmo_code":"40754","t":"--"}]"""
        assertNull(NationalExtremes.parsePublic(noTemp, bundled, 0L))
        val absurd = """[{"wmo_code":"40754","t":"999"}]"""
        assertNull(NationalExtremes.parsePublic(absurd, bundled, 0L))
    }

    @Test fun synopPresentWeatherCodes() {
        assertEquals(95, NationalExtremes.codeOfSynop(95))
        assertEquals(95, NationalExtremes.codeOfSynop(17))
        assertEquals(45, NationalExtremes.codeOfSynop(45))
        assertEquals(63, NationalExtremes.codeOfSynop(63))
        assertEquals(73, NationalExtremes.codeOfSynop(73))
        assertEquals(80, NationalExtremes.codeOfSynop(81))
        assertNull(NationalExtremes.codeOfSynop(5))
        assertNull(NationalExtremes.codeOfSynop(null))
        // Present weather wins over the IRIMO id.
        assertEquals(95, NationalExtremes.codeOf(95, 1))
        assertEquals(0, NationalExtremes.codeOf(null, 1))
        assertNull(NationalExtremes.codeOf(null, 17))
    }

    // --- min / max and ties ----------------------------------------------------------------

    private val five = listOf(st("1", "تبریز"), st("2", "اهر"), st("3", "بم"), st("4", "زابل"), st("5", "شهرکرد"))

    private fun result(vararg t: Pair<String, Double>) =
        ExtremesResult(t.map { StationTemp(it.first, it.second, 0) }, 0L, t.size, t.size)

    @Test fun findsColdestAndWarmest() {
        val r = result("1" to -2.0, "2" to -7.4, "3" to 18.2, "4" to 21.0, "5" to -12.5)
        val cold = NationalExtremes.rank(r, five, ExtremeKind.COLDEST)
        assertEquals(listOf("5", "2", "1", "3", "4"), cold.map { it.station.id })
        assertEquals(listOf(1, 2, 3, 4, 5), cold.map { it.rank })
        val warm = NationalExtremes.rank(r, five, ExtremeKind.WARMEST)
        assertEquals("4", warm.first().station.id)
        assertEquals(21.0, warm.first().tempC, 0.0)
        assertEquals("5", warm.last().station.id)
    }

    @Test fun listIsLeaderPlusTen() {
        val stations = many(40)
        val r = ExtremesResult(stations.mapIndexed { i, s -> StationTemp(s.id, i.toDouble()) }, 0L, 40, 40)
        assertEquals(11, NationalExtremes.rank(r, stations, ExtremeKind.COLDEST).size)
        assertEquals(11, NationalExtremes.LIST_SIZE)
    }

    @Test fun tiesAreOrderedByStationName() {
        val r = result("1" to 5.0, "2" to 5.0, "3" to 5.0, "4" to 9.0, "5" to 1.0)
        // اهر < بم < تبریز in Persian alphabetical order
        assertEquals(listOf("5", "2", "3", "1", "4"), NationalExtremes.rank(r, five, ExtremeKind.COLDEST).map { it.station.id })
        assertEquals(listOf("4", "2", "3", "1", "5"), NationalExtremes.rank(r, five, ExtremeKind.WARMEST).map { it.station.id })
    }

    @Test fun unknownStationIdsAreIgnored() {
        val r = result("1" to 3.0, "zz" to -40.0)
        assertEquals(listOf("1"), NationalExtremes.rank(r, five, ExtremeKind.COLDEST).map { it.station.id })
    }

    // --- fetching: one request per refresh --------------------------------------------------

    @Test fun oneRequestForTheWholeCountry() = runBlocking {
        val urls = mutableListOf<String>()
        val progress = mutableListOf<Int>()
        val r = NationalExtremes.fetchAll(bundled, 1000L, fetch = { u -> urls += u; sample },
            onProgress = { done, _ -> progress += done })
        assertNotNull(r)
        assertEquals(listOf(NationalExtremes.URL), urls)
        assertEquals(7, r!!.checked)
        assertEquals(0, progress.first())
        assertEquals(NationalExtremes.withCoords(bundled).size, progress.last())
        assertEquals("۷ ایستگاه از ۵۸۰ ایستگاه گزارش داده‌اند", UiText.checked(r.checked, r.total))
    }

    @Test fun failedOrGarbageRequestGivesNull() = runBlocking {
        assertNull(NationalExtremes.fetchAll(bundled, 0L, fetch = { null }))
        assertNull(NationalExtremes.fetchAll(bundled, 0L, fetch = { throw java.io.IOException("x") }))
        assertNull(NationalExtremes.fetchAll(bundled, 0L, fetch = { "<html>" }))
        assertNull(NationalExtremes.fetchAll(emptyList(), 0L, fetch = { sample }))
    }

    // --- 30-minute cache -------------------------------------------------------------------

    @Test fun cacheExpiresAfterThirtyMinutes() {
        val t0 = 1_765_000_000_000L
        val min = 60_000L
        assertTrue(NationalExtremes.isFresh(t0, t0))
        assertTrue(NationalExtremes.isFresh(t0, t0 + 29 * min))
        assertTrue(NationalExtremes.isFresh(t0, t0 + 30 * min - 1))
        assertFalse(NationalExtremes.isFresh(t0, t0 + 30 * min))
        assertFalse(NationalExtremes.isFresh(t0, t0 + 31 * min))
        // A clock that moved backwards never counts as fresh.
        assertFalse(NationalExtremes.isFresh(t0, t0 - min))
        assertEquals(30 * min, NationalExtremes.CACHE_TTL_MS)
    }

    @Test fun cacheRoundTrips() {
        val r = ExtremesResult(listOf(StationTemp("40754", -1.5, 3)), 123L, 1, 2)
        assertEquals(r, NationalExtremes.decode(NationalExtremes.encode(r)))
        assertNull(NationalExtremes.decode("{broken"))
    }

    // --- labels and navigation ---------------------------------------------------------------

    @Test fun labelsAndUpdatedTime() {
        assertEquals("سردترین ایستگاه کشور در حال حاضر", UiText.COLDEST_NOW)
        assertEquals("گرم‌ترین ایستگاه کشور در حال حاضر", UiText.WARMEST_NOW)
        assertEquals("دمای دیدبانی‌شده · سازمان هواشناسی", UiText.OBSERVED_NOTE)
        // 2026-12-10 16:15 UTC = 19:45 Tehran
        val t = java.util.GregorianCalendar(java.util.TimeZone.getTimeZone("UTC")).apply {
            clear(); set(2026, 11, 10, 16, 15)
        }.timeInMillis
        assertEquals("به‌روزشده: ساعت ۱۹:۴۵", UpdatedLabel.of(t, t + 60_000L))
        assertTrue(UpdatedLabel.of(t, t + 24 * 3600_000L).contains("آذر"))
    }

    @Test fun backFromExtremesReturnsHome() {
        assertTrue(StartDestination.backReturnsHome(Screen.COLDEST))
        assertTrue(StartDestination.backReturnsHome(Screen.WARMEST))
        assertTrue(StartDestination.shouldLoadWeather(Screen.COLDEST))
    }
}
