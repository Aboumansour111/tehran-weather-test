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
import kotlinx.coroutines.delay
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File
import java.util.concurrent.atomic.AtomicInteger

/** 0.6.0: coldest / warmest station in the country right now. */
class NationalExtremesTest {

    private fun st(id: String, name: String, lat: Double? = 30.0 + id.hashCode() % 7, lon: Double? = 50.0) =
        Station(id, name, "", lat, lon, 7)

    private fun many(n: Int) = (1..n).map { st("s$it", "ایستگاه $it", 25.0 + it * 0.01, 45.0 + it * 0.01) }

    /** Fake multi-location body: one array entry per coordinate pair, temperature = index + offset. */
    private fun fakeBody(url: String, offset: Double = 0.0): String {
        val n = url.substringAfter("latitude=").substringBefore("&").split(",").size
        return (0 until n).joinToString(",", "[", "]") { i ->
            val loc = if (i == 0) "" else "\"location_id\":$i,"
            "{$loc\"current\":{\"time\":\"2026-12-10T19:45\",\"temperature_2m\":${i + offset},\"weather_code\":0}}"
        }
    }

    // --- batches ---------------------------------------------------------------------------

    @Test fun bundledStationsSplitIntoSixBatchesOfAtMostHundred() {
        val stations = StationParsers.parseStationList(File("src/main/assets/stations.json").readText())
        assertEquals(581, stations.size)
        val usable = NationalExtremes.withCoords(stations)
        assertEquals(stations.count { it.lat != null && it.lon != null }, usable.size)
        val parts = NationalExtremes.batches(usable)
        assertEquals((usable.size + 99) / 100, parts.size)
        assertTrue(parts.all { it.size <= 100 })
        assertEquals(usable.size, parts.sumOf { it.size })
        assertEquals(usable.map { it.id }, parts.flatten().map { it.id })
    }

    @Test fun batchEdges() {
        assertTrue(NationalExtremes.batches(emptyList<Int>()).isEmpty())
        assertEquals(listOf(100), NationalExtremes.batches((1..100).toList()).map { it.size })
        assertEquals(listOf(100, 1), NationalExtremes.batches((1..101).toList()).map { it.size })
        assertEquals(listOf(100, 100, 100, 100, 100, 81), NationalExtremes.batches((1..581).toList()).map { it.size })
    }

    @Test fun urlIsOneMultiLocationRequest() {
        val b = listOf(st("1", "a", 35.68921, 51.389), st("2", "b", 38.4333333, 47.0666667))
        val u = NationalExtremes.url(b)
        assertTrue(u, u.contains("latitude=35.6892,38.4333&longitude=51.3890,47.0667"))
        assertTrue(u.contains("current=temperature_2m,weather_code"))
        assertTrue(u.contains("timezone=Asia%2FTehran"))
    }

    @Test fun stationsWithoutCoordinatesAreSkipped() {
        val list = listOf(st("1", "a"), st("2", "b", lat = null), st("3", "c", lon = null))
        assertEquals(listOf("1"), NationalExtremes.withCoords(list).map { it.id })
    }

    // --- parsing ---------------------------------------------------------------------------

    @Test fun parsesArrayAndSingleObject() {
        val b = listOf(st("1", "a"), st("2", "b"))
        val arr = """[{"current":{"temperature_2m":2.0,"weather_code":0}},{"location_id":1,"current":{"temperature_2m":-3.1,"weather_code":3}}]"""
        val r = NationalExtremes.parseBatch(arr, b)!!
        assertEquals(listOf(StationTemp("1", 2.0, 0), StationTemp("2", -3.1, 3)), r)
        val one = """{"current":{"temperature_2m":7.5,"weather_code":61}}"""
        assertEquals(listOf(StationTemp("1", 7.5, 61)), NationalExtremes.parseBatch(one, b.take(1)))
        assertNull(NationalExtremes.parseBatch("""{"error":true,"reason":"x"}""", b))
        assertNull(NationalExtremes.parseBatch("not json", b))
        // A location with no temperature is simply missing.
        val gap = """[{"current":{"temperature_2m":null}},{"location_id":1,"current":{"temperature_2m":4.0}}]"""
        assertEquals(listOf("2"), NationalExtremes.parseBatch(gap, b)!!.map { it.stationId })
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

    // --- fetching: concurrency, failed batches ----------------------------------------------

    @Test fun fetchesInBatchesWithAtMostTwoInFlight() = runBlocking {
        val stations = many(581)
        val calls = AtomicInteger(0)
        val inFlight = AtomicInteger(0)
        var peak = 0
        val progress = mutableListOf<Int>()
        val r = NationalExtremes.fetchAll(stations, 1000L, fetch = { url ->
            calls.incrementAndGet()
            val now = inFlight.incrementAndGet()
            peak = maxOf(peak, now)
            delay(20)
            inFlight.decrementAndGet()
            fakeBody(url)
        }, onProgress = { done, _ -> synchronized(progress) { progress += done } })
        assertNotNull(r)
        assertEquals(6, calls.get())
        assertTrue("peak=$peak", peak <= NationalExtremes.MAX_PARALLEL)
        assertEquals(2, peak)
        assertEquals(581, r!!.checked)
        assertEquals(581, r.total)
        assertFalse(r.partial)
        assertEquals(1000L, r.fetchedAtMillis)
        assertEquals(0, progress.first())
        assertEquals(581, progress.last())
    }

    @Test fun failedBatchStillGivesAPartialResult() = runBlocking {
        val stations = many(250) // batches 100, 100, 50
        val n = AtomicInteger(0)
        val r = NationalExtremes.fetchAll(stations, 0L, fetch = { url ->
            if (url.contains("latitude=" + String.format(java.util.Locale.US, "%.4f", stations[100].lat))) null
            else { n.incrementAndGet(); fakeBody(url) }
        })
        assertNotNull(r)
        assertEquals(2, n.get())
        assertEquals(150, r!!.checked)
        assertEquals(250, r.total)
        assertTrue(r.partial)
        assertEquals("۱۵۰ ایستگاه از ۲۵۰ ایستگاه بررسی شد", UiText.checked(r.checked, r.total))
        assertFalse(r.readings.any { it.stationId in stations.subList(100, 200).map { s -> s.id } })
    }

    @Test fun throwingOrGarbageBatchCountsAsFailed() = runBlocking {
        val stations = many(150)
        var i = 0
        val r = NationalExtremes.fetchAll(stations, 0L, fetch = { url ->
            i++
            if (i == 1) throw java.io.IOException("x") else fakeBody(url)
        }, maxParallel = 1)
        assertEquals(50, r!!.checked)
        val bad = NationalExtremes.fetchAll(stations, 0L, fetch = { "<html>" })
        assertNull(bad)
    }

    @Test fun allBatchesFailingGivesNull() = runBlocking {
        assertNull(NationalExtremes.fetchAll(many(300), 0L, fetch = { null }))
        assertNull(NationalExtremes.fetchAll(emptyList(), 0L, fetch = { "[]" }))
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
        assertEquals("دمای تخمینی مدل برای محل ایستگاه", UiText.MODEL_ESTIMATE_NOTE)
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
