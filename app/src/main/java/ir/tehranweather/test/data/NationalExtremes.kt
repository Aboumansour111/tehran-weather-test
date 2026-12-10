package ir.tehranweather.test.data

import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.sync.Semaphore
import kotlinx.coroutines.sync.withPermit
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonNull
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.doubleOrNull
import kotlinx.serialization.json.intOrNull
import java.util.Locale
import java.util.concurrent.atomic.AtomicInteger

/** Current model temperature at one station's coordinates. */
@Serializable
data class StationTemp(
    val stationId: String,
    val tempC: Double,
    val weatherCode: Int? = null,
    /** Map layers (0.7.0+); null in sweeps saved by 0.6.x. */
    val cloudCover: Int? = null,
    val precipMm: Double? = null,
    val cape: Double? = null,
)

/** One national sweep; shared by the coldest and the warmest screens and cached on disk. */
@Serializable
data class ExtremesResult(
    val readings: List<StationTemp>,
    val fetchedAtMillis: Long,
    /** Stations whose temperature arrived. */
    val checked: Int,
    /** Stations that have coordinates and were asked for. */
    val total: Int,
) {
    val partial: Boolean get() = checked < total
}

/** A station with its place in the national ranking (1 = first). */
data class RankedStation(
    val rank: Int,
    val station: Station,
    val tempC: Double,
    val weatherCode: Int?,
)

enum class ExtremeKind { COLDEST, WARMEST }

/**
 * Coldest / warmest station in the country right now, from the external model's current
 * temperature at every station's coordinates. Multi-location requests only: at most
 * [BATCH_SIZE] stations per request and [MAX_PARALLEL] requests in flight, never one request per station.
 */
object NationalExtremes {
    const val BATCH_SIZE = 100
    const val MAX_PARALLEL = 2
    const val CACHE_TTL_MS = 30L * 60 * 1000
    const val LIST_SIZE = 11 // the leader card + the next ten

    private val json = Json { ignoreUnknownKeys = true }

    /** Stations the model can be asked about (both coordinates present). */
    fun withCoords(stations: List<Station>): List<Station> =
        stations.filter { it.lat != null && it.lon != null }.distinctBy { it.id }

    fun <T> batches(items: List<T>, size: Int = BATCH_SIZE): List<List<T>> {
        require(size > 0)
        return if (items.isEmpty()) emptyList() else items.chunked(size)
    }

    fun url(batch: List<Station>): String {
        val lats = batch.joinToString(",") { String.format(Locale.US, "%.4f", it.lat ?: 0.0) }
        val lons = batch.joinToString(",") { String.format(Locale.US, "%.4f", it.lon ?: 0.0) }
        return "https://api.open-meteo.com/v1/forecast?latitude=" + lats + "&longitude=" + lons +
            "&current=temperature_2m,weather_code,cloud_cover,precipitation,cape&timezone=Asia%2FTehran"
    }

    /**
     * Parses one batch response. Several locations come back as an array in request order
     * (each may carry location_id); a single location comes back as one object.
     * Returns null when the body is not usable for this batch.
     */
    fun parseBatch(body: String, batch: List<Station>): List<StationTemp>? {
        val root = runCatching { json.parseToJsonElement(body) }.getOrNull() ?: return null
        val items: List<JsonObject> = when (root) {
            is JsonArray -> root.mapNotNull { it as? JsonObject }
            is JsonObject -> if (root["error"] != null) return null else listOf(root)
            else -> return null
        }
        if (items.isEmpty()) return null
        val out = ArrayList<StationTemp>(items.size)
        items.forEachIndexed { i, o ->
            val idx = o.int("location_id") ?: i
            val st = batch.getOrNull(idx) ?: return@forEachIndexed
            val cur = o["current"] as? JsonObject ?: return@forEachIndexed
            val t = cur.dbl("temperature_2m") ?: return@forEachIndexed
            if (t.isNaN()) return@forEachIndexed
            out += StationTemp(st.id, t, cur.int("weather_code"), cur.int("cloud_cover"), cur.dbl("precipitation"), cur.dbl("cape"))
        }
        return out.distinctBy { it.stationId }
    }

    /**
     * Fetches every batch with at most [maxParallel] requests at once. A failed batch is skipped;
     * returns null only when no batch succeeded. [onProgress] gets (stations done, stations total).
     */
    suspend fun fetchAll(
        stations: List<Station>,
        nowMillis: Long,
        fetch: suspend (String) -> String?,
        onProgress: (Int, Int) -> Unit = { _, _ -> },
        batchSize: Int = BATCH_SIZE,
        maxParallel: Int = MAX_PARALLEL,
    ): ExtremesResult? {
        val usable = withCoords(stations)
        if (usable.isEmpty()) return null
        val parts = batches(usable, batchSize)
        val gate = Semaphore(maxParallel)
        val done = AtomicInteger(0)
        onProgress(0, usable.size)
        val results: List<List<StationTemp>?> = coroutineScope {
            parts.map { batch ->
                async {
                    gate.withPermit {
                        val body = runCatching { fetch(url(batch)) }.getOrNull()
                        val parsed = body?.let { parseBatch(it, batch) }
                        onProgress(done.addAndGet(batch.size), usable.size)
                        parsed
                    }
                }
            }.awaitAll()
        }
        if (results.all { it == null }) return null
        val readings = results.filterNotNull().flatten().distinctBy { it.stationId }
        if (readings.isEmpty()) return null
        return ExtremesResult(readings, nowMillis, checked = readings.size, total = usable.size)
    }

    /** Coldest first or warmest first; equal temperatures are ordered by station name. */
    fun rank(
        result: ExtremesResult,
        stations: List<Station>,
        kind: ExtremeKind,
        limit: Int = LIST_SIZE,
    ): List<RankedStation> {
        val byId = stations.associateBy { it.id }
        val rows = result.readings.mapNotNull { r -> byId[r.stationId]?.let { Triple(it, r.tempC, r.weatherCode) } }
        val byTemp = compareBy<Triple<Station, Double, Int?>> { it.second }
        val tempOrder = if (kind == ExtremeKind.COLDEST) byTemp else byTemp.reversed()
        val order = tempOrder.thenBy { it.first.nameFa }.thenBy { it.first.id }
        return rows.sortedWith(order).take(limit).mapIndexed { i, (st, t, code) -> RankedStation(i + 1, st, t, code) }
    }

    /** True while a result fetched at [fetchedAtMillis] is younger than 30 minutes. */
    fun isFresh(fetchedAtMillis: Long, nowMillis: Long): Boolean {
        val age = nowMillis - fetchedAtMillis
        return age in 0 until CACHE_TTL_MS
    }

    fun encode(r: ExtremesResult): String = json.encodeToString(ExtremesResult.serializer(), r)

    fun decode(s: String): ExtremesResult? = runCatching { json.decodeFromString(ExtremesResult.serializer(), s) }.getOrNull()

    private fun JsonObject.prim(key: String): JsonPrimitive? {
        val e: JsonElement = this[key] ?: return null
        return if (e is JsonNull) null else e as? JsonPrimitive
    }

    private fun JsonObject.dbl(key: String): Double? = prim(key)?.doubleOrNull

    private fun JsonObject.int(key: String): Int? = prim(key)?.let { it.intOrNull ?: it.doubleOrNull?.toInt() }
}
