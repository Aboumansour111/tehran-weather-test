package ir.tehranweather.test.data

import android.content.Context
import android.util.Log
import ir.tehranweather.test.BuildConfig
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import kotlinx.serialization.json.Json
import okhttp3.Cookie
import okhttp3.CookieJar
import okhttp3.FormBody
import okhttp3.HttpUrl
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
        const val DOE_TAG = "OrsiDoe"
        const val STATIONS_MAX_AGE_MS = 7L * 24 * 3600 * 1000
        /** 0.12.0: one public.json answer is shared by every screen for 30 minutes (was 10). */
        const val PUBLIC_REUSE_MS = 30L * 60 * 1000
        val json = Json { ignoreUnknownKeys = true }
    }

    data class RefreshOutcome(val snapshot: WeatherSnapshot?, val fromCache: Boolean)

    private val client = OkHttpClient.Builder()
        .connectTimeout(15, TimeUnit.SECONDS)
        .readTimeout(20, TimeUnit.SECONDS)
        .callTimeout(25, TimeUnit.SECONDS)
        .build()

    /**
     * Air-quality client configured exactly like ZethRise/AirCheck (AppModule.okHttp), which works on phones in Iran:
     * 15 s connect, 30 s read, no overall call timeout, in-memory cookies, and only a User-Agent header of the form
     * "App/version (+url)" on every request. (0.8.6 used the shared client: default "okhttp/x" agent, a 25 s call
     * timeout, extra XHR headers and a forced cookie-detection cookie.)
     */
    private val doeClient = OkHttpClient.Builder()
        .connectTimeout(15, TimeUnit.SECONDS)
        .readTimeout(30, TimeUnit.SECONDS)
        .cookieJar(DoeCookieJar())
        .addInterceptor { chain -> chain.proceed(chain.request().newBuilder().header("User-Agent", DoeAir.userAgent(BuildConfig.VERSION_NAME)).build()) }
        .build()
    private val doeLock = Mutex()

    private val cacheDir = File(context.filesDir, "weather").apply { mkdirs() }
    private val doeFile = File(cacheDir, "doe_air.json")
    private val stationsFile = File(cacheDir, "stations.json")

    // 0.8.9: renamed so a sweep saved from the old model source is never shown again.
    private val extremesFile = File(cacheDir, "extremes_irimo.json").also { File(cacheDir, "extremes.json").delete() }
    private val rainFile = File(cacheDir, "rain_irimo.json")
    // 0.13.0: last good boards on disk, so the phenomena, province and city rain screens work offline.
    private val boardFile = File(cacheDir, "board_irimo.json")
    private val cityRainFile = File(cacheDir, "cityrain_irimo.json")

    private fun cacheFile(stationId: String) = File(cacheDir, "snap_$stationId.json")

    // ---- model forecast: MET Norway Locationforecast (home and details share one cached answer) ----

    private val metNoDir = File(cacheDir, "metno").apply { mkdirs() }
    private val metNoUserAgent = MetNo.userAgent(BuildConfig.VERSION_NAME)

    private fun metNoFile(url: String) = File(metNoDir, "lf_" + Integer.toHexString(url.hashCode()) + ".json")

    private val metNo = MetNoSource(
        transport = { url, ifModifiedSince -> metNoGet(url, ifModifiedSince) },
        load = { url -> runCatching { metNoFile(url).takeIf { it.exists() }?.let { MetNoSource.decode(it.readText()) } }.getOrNull() },
        save = { e -> writeAtomic(metNoFile(e.url), MetNoSource.encode(e)) },
        log = { Log.w("OrsiMetNo", it) },
    )

    /** The Locationforecast body for a point, from the device cache until it expires (blocking; call on IO). */
    private fun modelBody(lat: Double, lon: Double): String? = metNo.body(MetNo.url(lat, lon), System.currentTimeMillis())

    /** One GET (never HEAD) with the identifying User-Agent and, when we hold a copy, If-Modified-Since. */
    private fun metNoGet(url: String, ifModifiedSince: String?): MetNoResponse = try {
        val b = Request.Builder().url(url).get().header("User-Agent", metNoUserAgent)
        if (ifModifiedSince != null) b.header("If-Modified-Since", ifModifiedSince)
        client.newCall(b.build()).execute().use { r ->
            MetNoResponse(
                code = r.code,
                body = if (r.code == 200 || r.code == 203) r.body?.string() else null,
                expires = r.header("Expires"),
                lastModified = r.header("Last-Modified"),
                retryAfter = r.header("Retry-After"),
            )
        }
    } catch (_: Exception) {
        MetNoResponse(code = 0)
    }

    // ---- trip mode (0.10.0): road route from the OSRM demo server, model steps per station ----

    private val osrmUserAgent = Osrm.userAgent(BuildConfig.VERSION_NAME)
    private val routeCache = HashMap<String, TripRoute>()

    /**
     * Driving route from OSRM (one request per origin/destination pair, kept in memory for the session).
     * Any failure (offline, busy demo server, no route) falls back to the straight-line estimate.
     */
    suspend fun route(o: LatLon, d: LatLon): TripRoute = withContext(Dispatchers.IO) {
        val url = Osrm.url(o, d)
        synchronized(routeCache) { routeCache[url] }?.let { return@withContext it }
        val r = try {
            client.newCall(Request.Builder().url(url).get().header("User-Agent", osrmUserAgent).build()).execute().use { resp ->
                if (resp.isSuccessful) resp.body?.string()?.let { Osrm.parse(it) } else null
            }
        } catch (_: Exception) {
            null
        }
        if (r != null) synchronized(routeCache) { routeCache[url] = r }
        r ?: Osrm.fallback(o, d)
    }

    /** 0.14.0: live reading of one station (trip origin); null on any failure. */
    suspend fun current(stationId: String): IrimoCurrent? = withContext(Dispatchers.IO) {
        get(IrimoApiParser.currentUrl(stationId), irimo = true)?.let { runCatching { IrimoApiParser.parseCurrent(it) }.getOrNull() }
    }

    /** Model time steps for a point; shares the on-device met.no cache with home and details. */
    suspend fun modelSteps(lat: Double, lon: Double): List<MetNo.Step>? = withContext(Dispatchers.IO) {
        modelBody(lat, lon)?.let { runCatching { MetNo.steps(it) }.getOrNull() }
    }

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

    @Volatile private var publicCache: Pair<Long, String>? = null

    /** public.json (~2 MB) is shared by the station list, the extremes and the map: asked at most once per 10 minutes. */
    private fun publicBody(): String? {
        val now = System.currentTimeMillis()
        publicCache?.let { (t, b) -> if (now - t in 0 until PUBLIC_REUSE_MS) return b }
        val b = get(IrimoApiParser.PUBLIC_URL, irimo = true) ?: return null
        publicCache = now to b
        return b
    }

    /** National snapshot of current temperatures (for the station list). */
    suspend fun publicReadings(): Map<String, PublicReading> = withContext(Dispatchers.IO) {
        val body = publicBody() ?: return@withContext emptyMap()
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
        val model = async(Dispatchers.IO) {
            val lat = station.lat
            val lon = station.lon
            if (lat == null || lon == null) null
            else modelBody(lat, lon)?.let { body -> runCatching { MetNo.parse(body, System.currentTimeMillis(), lat, lon) }.getOrNull() }
        }
        val snapshot = SnapshotBuilder.build(station.id, cur.await(), fc.await(), model.await(), System.currentTimeMillis())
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

    /** National sweep for the coldest/warmest screens and the map: one IRIMO request; cached on disk when it arrived. */
    suspend fun fetchExtremes(stations: List<Station>, onProgress: (Int, Int) -> Unit): ExtremesResult? {
        val r = NationalExtremes.fetchAll(
            stations = stations,
            nowMillis = System.currentTimeMillis(),
            fetch = { withContext(Dispatchers.IO) { publicBody() } },
            onProgress = onProgress,
        )
        if (r != null) withContext(Dispatchers.IO) { writeAtomic(extremesFile, NationalExtremes.encode(r)) }
        return r
    }

    suspend fun loadExtremesCache(): ExtremesResult? = withContext(Dispatchers.IO) {
        runCatching { if (extremesFile.exists()) NationalExtremes.decode(extremesFile.readText()) else null }.getOrNull()
    }

    /** 0.11.0: observed 6-/24-hour precipitation for the three rain screens, from the same shared public.json body. */
    suspend fun fetchRain(stations: List<Station>): RainResult? = withContext(Dispatchers.IO) {
        val body = publicBody() ?: return@withContext null
        val r = runCatching { ObservedRain.parse(body, stations, System.currentTimeMillis()) }.getOrNull()
        if (r != null) writeAtomic(rainFile, ObservedRain.encode(r))
        r
    }

    /** 0.12.0: phenomena and province temperatures, from the same shared public.json body (no new request). */
    suspend fun fetchBoard(stations: List<Station>): IrimoBoard.Board? = withContext(Dispatchers.IO) {
        val body = publicBody() ?: return@withContext null
        val now = System.currentTimeMillis()
        val b = runCatching { IrimoBoard.parse(body, stations, now) }.getOrNull()
        if (b != null) writeAtomic(boardFile, IrimoBoard.encodeBoard(b, now))
        b
    }

    suspend fun loadBoardCache(): IrimoBoard.SavedBoard? = withContext(Dispatchers.IO) {
        runCatching { if (boardFile.exists()) IrimoBoard.decodeBoard(boardFile.readText()) else null }.getOrNull()
    }

    suspend fun loadCityRainCache(): IrimoBoard.SavedCityRain? = withContext(Dispatchers.IO) {
        runCatching { if (cityRainFile.exists()) IrimoBoard.decodeCityRain(cityRainFile.readText()) else null }.getOrNull()
    }

    /** 0.12.0: city rain list (pwrain.php, the organisation's own answer; nothing about the user is sent). */
    suspend fun fetchCityRain(): List<IrimoBoard.CityRain>? = withContext(Dispatchers.IO) {
        val r = get(IrimoBoard.PWRAIN_URL, irimo = true)?.let { IrimoBoard.parsePwRain(it) }
        if (r != null) writeAtomic(cityRainFile, IrimoBoard.encodeCityRain(r, System.currentTimeMillis()))
        r
    }

    suspend fun loadRainCache(): RainResult? = withContext(Dispatchers.IO) {
        runCatching { if (rainFile.exists()) ObservedRain.decode(rainFile.readText()) else null }.getOrNull()
    }

    private fun detailsFile(stationId: String) = File(cacheDir, "details_$stationId.json")

    /** More details + air quality for one station; both requests run together. Saved when anything arrived. */
    suspend fun fetchDetails(station: Station): StationDetails? = coroutineScope {
        val lat = station.lat ?: return@coroutineScope null
        val lon = station.lon ?: return@coroutineScope null
        val now = System.currentTimeMillis()
        val fc = async(Dispatchers.IO) { modelBody(lat, lon)?.let { runCatching { MetNo.parseDetails(it, station.id, now) }.getOrNull() } }
        val air = async(Dispatchers.IO) {
            val f = doeNational()
            val a = f.national?.let { DoeAir.resolve(it, station.nameFa, station.province, lat, lon) }
            val why = if (a != null) null else f.error ?: "no city match"
            if (why != null) Log.w(DOE_TAG, "air quality for ${station.id} (${station.nameFa}): $why")
            a to why
        }
        val (airValue, airWhy) = air.await()
        val d = DetailsParser.combine(fc.await(), airValue, station.id, now, airWhy)
        if (d != null) withContext(Dispatchers.IO) { writeAtomic(detailsFile(station.id), DetailsParser.encode(d)) }
        d
    }

    suspend fun loadDetailsCache(stationId: String): StationDetails? = withContext(Dispatchers.IO) {
        runCatching { detailsFile(stationId).takeIf { it.exists() }?.let { DetailsParser.decode(it.readText()) } }.getOrNull()
    }

    /**
     * The national air-quality answer (stations + city rows, "now" index), shared by every station:
     * reused for [DoeAir.CACHE_TTL_MS]; when the network is unreachable a saved answer up to [DoeAir.STALE_MAX_MS] old is used.
     */
    private suspend fun doeNational(): DoeFetch = doeLock.withLock {
        withContext(Dispatchers.IO) {
            val now = System.currentTimeMillis()
            val saved = runCatching { doeFile.takeIf { it.exists() }?.let { DoeAir.decode(it.readText()) } }.getOrNull()
            if (saved != null && DoeAir.isFresh(saved, now)) return@withContext DoeFetch(saved, null)
            // The map call also opens the session the city-table call needs.
            val mapReply = doeGet(DoeAir.MAP_URL)
            val map = mapReply.body?.let { DoeAir.parseMap(it) }
            val mapErr = mapReply.error ?: if (map == null) DoeAir.parseReason(mapReply.body.orEmpty()) else null
            val date = DoeAir.requestDate(map?.first, now)
            val regReply = doeRegions(date)
            var cities = regReply.body?.let { DoeAir.parseRegions(it) }
            var regErr = regReply.error ?: if (cities == null) DoeAir.parseReason(regReply.body.orEmpty()) else null
            if (cities.isNullOrEmpty()) DoeAir.previousHour(date)?.let { prev ->
                doeRegions(prev).body?.let { DoeAir.parseRegions(it) }?.takeIf { it.isNotEmpty() }?.let { cities = it; regErr = null }
            }
            val stations = map?.second.orEmpty()
            val error = DoeAir.joinReasons(mapErr ?: if (map != null && stations.isEmpty()) "0 stations" else null, regErr)
            if (error != null) Log.w(DOE_TAG, "air-quality network: $error (request date $date)")
            val fresh = if (stations.isEmpty() && cities.isNullOrEmpty()) null
            else DoeNational(fetchedAtMillis = now, time = map?.first ?: cities?.firstNotNullOfOrNull { it.time }, stations = stations, cities = cities.orEmpty())
            if (fresh != null) {
                writeAtomic(doeFile, DoeAir.encode(fresh))
                DoeFetch(fresh, null)
            } else {
                DoeFetch(saved?.takeIf { DoeAir.isUsableStale(it, now) }, error ?: "no data")
            }
        }
    }

    /** The national answer (fresh, or a usable stale copy) and, when nothing fresh arrived, why. */
    private data class DoeFetch(val national: DoeNational?, val error: String?)

    /** One air-quality request: the body, or a short reason ("HTTP 403", "SSL: …", "timeout") for the card and the log. */
    private data class DoeReply(val body: String?, val error: String?)

    private fun doeRegions(date: String): DoeReply {
        val form = FormBody.Builder().add("Date", date).add("type", DoeAir.INDEX_TYPE).build()
        return doeCall(Request.Builder().url(DoeAir.REGION_URL).post(form))
    }

    private fun doeGet(url: String): DoeReply = doeCall(Request.Builder().url(url))

    private fun doeCall(b: Request.Builder): DoeReply = try {
        doeClient.newCall(b.build()).execute().use { r ->
            val body = r.body?.string()
            when {
                !r.isSuccessful -> DoeReply(null, "HTTP " + r.code)
                body.isNullOrBlank() -> DoeReply(null, "empty")
                else -> DoeReply(body, null)
            }
        }
    } catch (e: Exception) {
        DoeReply(null, DoeAir.failureReason(e))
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

/** In-memory cookies for the air-quality network (same as AirCheck's MemoryCookieJar). */
private class DoeCookieJar : CookieJar {
    private val store = HashMap<String, MutableList<Cookie>>()

    @Synchronized
    override fun saveFromResponse(url: HttpUrl, cookies: List<Cookie>) {
        val list = store.getOrPut(url.host) { mutableListOf() }
        cookies.forEach { c -> list.removeAll { it.name == c.name && it.path == c.path }; list += c }
    }

    @Synchronized
    override fun loadForRequest(url: HttpUrl): List<Cookie> =
        store[url.host].orEmpty().filter { it.expiresAt > System.currentTimeMillis() && it.matches(url) }
}
