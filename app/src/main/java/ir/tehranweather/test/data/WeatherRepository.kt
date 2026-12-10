package ir.tehranweather.test.data

import android.content.Context
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.withContext
import kotlinx.serialization.json.Json
import okhttp3.OkHttpClient
import okhttp3.Request
import java.io.File
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.TimeZone
import java.util.concurrent.TimeUnit

/** Network + per-station offline cache. No technical details ever leave this class. */
class WeatherRepository(private val context: Context) {

    private companion object {
        const val ACCEPT_LANGUAGE = "fa-IR,fa;q=0.9,en;q=0.8"
        const val STATIONS_MAX_AGE_MS = 7L * 24 * 3600 * 1000
        val json = Json { ignoreUnknownKeys = true }
    }

    data class RefreshOutcome(val snapshot: WeatherSnapshot?, val fromCache: Boolean)

    private val client = OkHttpClient.Builder()
        .connectTimeout(15, TimeUnit.SECONDS)
        .readTimeout(20, TimeUnit.SECONDS)
        .callTimeout(25, TimeUnit.SECONDS)
        .build()

    private val cacheDir = File(context.filesDir, "weather").apply { mkdirs() }
    private val stationsFile = File(cacheDir, "stations.json")

    private val extremesFile = File(cacheDir, "extremes.json")

    private fun cacheFile(stationId: String) = File(cacheDir, "snap_$stationId.json")

    /** Bundled list (works offline on first launch), replaced by a fresh copy from IRIMO at most weekly. */
    suspend fun stations(): List<Station> = withContext(Dispatchers.IO) {
        val cached = runCatching {
            if (stationsFile.exists()) StationParsers.parseStationList(stationsFile.readText()) else emptyList()
        }.getOrDefault(emptyList())
        cached.ifEmpty {
            runCatching {
                context.assets.open("stations.json").bufferedReader().use { StationParsers.parseStationList(it.readText()) }
            }.getOrDefault(emptyList())
        }
    }

    /** Refreshes the station list in the background; returns the new list or null. */
    suspend fun refreshStationsIfOld(): List<Station>? = withContext(Dispatchers.IO) {
        if (stationsFile.exists() && System.currentTimeMillis() - stationsFile.lastModified() < STATIONS_MAX_AGE_MS) {
            return@withContext null
        }
        val body = get(IrimoApiParser.STATION_LIST_URL, irimo = true) ?: return@withContext null
        val list = runCatching { StationParsers.parseStationList(body) }.getOrDefault(emptyList())
        if (list.size < 100) return@withContext null
        writeAtomic(stationsFile, body)
        list
    }

    /** National snapshot of current temperatures (for the station list). */
    suspend fun publicReadings(): Map<String, PublicReading> = withContext(Dispatchers.IO) {
        val body = get(IrimoApiParser.PUBLIC_URL, irimo = true) ?: return@withContext emptyMap()
        runCatching { StationParsers.parsePublic(body) }.getOrDefault(emptyMap())
    }

    suspend fun refresh(station: Station): RefreshOutcome = coroutineScope {
        val today = todayIso()
        val cur = async(Dispatchers.IO) {
            get(IrimoApiParser.currentUrl(station.id), irimo = true)?.let { runCatching { IrimoApiParser.parseCurrent(it) }.getOrNull() }
        }
        val fc = async(Dispatchers.IO) {
            get(IrimoApiParser.forecastUrl(station.id), irimo = true)
                ?.let { runCatching { IrimoApiParser.parseForecast(it, minDate = today) }.getOrNull() }
                .orEmpty()
        }
        val om = async(Dispatchers.IO) {
            val lat = station.lat
            val lon = station.lon
            if (lat == null || lon == null) null
            else get(OpenMeteoParser.url(lat, lon), irimo = false)?.let { runCatching { OpenMeteoParser.parse(it) }.getOrNull() }
        }
        val snapshot = SnapshotBuilder.build(station.id, cur.await(), fc.await(), om.await(), System.currentTimeMillis())
        if (snapshot != null) {
            withContext(Dispatchers.IO) { writeAtomic(cacheFile(station.id), json.encodeToString(WeatherSnapshot.serializer(), snapshot)) }
            RefreshOutcome(snapshot, fromCache = false)
        } else {
            RefreshOutcome(loadCache(station.id), fromCache = true)
        }
    }

    suspend fun loadCache(stationId: String): WeatherSnapshot? = withContext(Dispatchers.IO) {
        runCatching {
            val f = cacheFile(stationId)
            if (f.exists()) json.decodeFromString(WeatherSnapshot.serializer(), f.readText()) else null
        }.getOrNull()
    }

    /** National sweep for the coldest/warmest screens; cached on disk when at least one batch arrived. */
    suspend fun fetchExtremes(stations: List<Station>, onProgress: (Int, Int) -> Unit): ExtremesResult? {
        val r = NationalExtremes.fetchAll(
            stations = stations,
            nowMillis = System.currentTimeMillis(),
            fetch = { url -> withContext(Dispatchers.IO) { get(url, irimo = false) } },
            onProgress = onProgress,
        )
        if (r != null) withContext(Dispatchers.IO) { writeAtomic(extremesFile, NationalExtremes.encode(r)) }
        return r
    }

    suspend fun loadExtremesCache(): ExtremesResult? = withContext(Dispatchers.IO) {
        runCatching { if (extremesFile.exists()) NationalExtremes.decode(extremesFile.readText()) else null }.getOrNull()
    }

    private fun detailsFile(stationId: String) = File(cacheDir, "details_$stationId.json")

    /** More details + air quality for one station; both requests run together. Saved when anything arrived. */
    suspend fun fetchDetails(station: Station): StationDetails? = coroutineScope {
        val lat = station.lat ?: return@coroutineScope null
        val lon = station.lon ?: return@coroutineScope null
        val now = System.currentTimeMillis()
        val fc = async(Dispatchers.IO) { get(DetailsParser.forecastUrl(lat, lon), irimo = false)?.let { DetailsParser.parseForecast(it, station.id, now) } }
        val air = async(Dispatchers.IO) { get(DetailsParser.airUrl(lat, lon), irimo = false)?.let { DetailsParser.parseAir(it) } }
        val sea = async(Dispatchers.IO) { get(SeaAndHistory.marineUrl(lat, lon), irimo = false)?.let { SeaAndHistory.parseMarine(it) } }
        val today = todayIso()
        // The past does not change: reuse a saved history of the same calendar day instead of asking again.
        val oldHistory = loadDetailsCache(station.id)?.history?.takeIf { it.monthDay == today.drop(5) }
        val hist = async(Dispatchers.IO) {
            oldHistory ?: get(SeaAndHistory.historyUrl(lat, lon, today), irimo = false)?.let { SeaAndHistory.parseHistory(it, today) }
        }
        val d = DetailsParser.combine(fc.await(), air.await(), station.id, now)?.copy(marine = sea.await(), history = hist.await())
        if (d != null) withContext(Dispatchers.IO) { writeAtomic(detailsFile(station.id), DetailsParser.encode(d)) }
        d
    }

    suspend fun loadDetailsCache(stationId: String): StationDetails? = withContext(Dispatchers.IO) {
        runCatching { detailsFile(stationId).takeIf { it.exists() }?.let { DetailsParser.decode(it.readText()) } }.getOrNull()
    }

    private fun get(url: String, irimo: Boolean): String? = try {
        val b = Request.Builder().url(url)
        if (irimo) b.header("Accept-Language", ACCEPT_LANGUAGE)
        client.newCall(b.build()).execute().use { r ->
            if (!r.isSuccessful) null else r.body?.string()?.takeIf { it.isNotBlank() }
        }
    } catch (_: Exception) {
        null
    }

    private fun writeAtomic(f: File, text: String) {
        runCatching {
            val tmp = File(f.parentFile, f.name + ".tmp")
            tmp.writeText(text)
            if (!tmp.renameTo(f)) {
                f.writeText(text)
                tmp.delete()
            }
        }
    }

    private fun todayIso(): String = SimpleDateFormat("yyyy-MM-dd", Locale.US)
        .apply { timeZone = TimeZone.getTimeZone("Asia/Tehran") }
        .format(Date())
}
