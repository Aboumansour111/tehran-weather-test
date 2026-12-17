package ir.tehranweather.test.data

import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonNull
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive

/** One station's latest IRIMO observation (public.json). */
@Serializable
data class StationTemp(
    val stationId: String,
    val tempC: Double,
    /** WMO-style code derived from the observation (see [NationalExtremes.codeOf]); drives icons and the map. */
    val weatherCode: Int? = null,
    /** Total cloud from the observed oktas, in percent. */
    val cloudCover: Int? = null,
    /** Observed precipitation over the last 6 hours (mm). */
    val precipMm: Double? = null,
    /** Unused since 0.8.9 (no model data); kept so the type stays stable. */
    val cape: Double? = null,
    /** 0.8.9: IRIMO's own Persian condition text for the station's weather id, when known. */
    val conditionFa: String? = null,
    /** 0.8.9: observation time (epoch millis). */
    val observedAtMillis: Long? = null,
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
    val conditionFa: String? = null,
)

enum class ExtremeKind { COLDEST, WARMEST }

/**
 * Coldest / warmest station in the country right now, from IRIMO's own national observation snapshot
 * (webapp.irimo.ir/metapi/public.json: one request returns every station's latest SYNOP/METAR report).
 * One request per refresh, cached for [CACHE_TTL_MS]; the map is coloured from the same snapshot.
 */
object NationalExtremes {
    const val CACHE_TTL_MS = 30L * 60 * 1000
    const val LIST_SIZE = 11 // the leader card + the next ten
    /** Reports older than this (relative to the newest report in the snapshot) are left out. */
    const val MAX_LAG_MS = 3L * 60 * 60 * 1000
    const val URL = IrimoApiParser.PUBLIC_URL

    private val json = Json { ignoreUnknownKeys = true }

    /** IRIMO weather_id -> its Persian text (verified against weatherapi.php's weather_desc_farsi, 2026-12-13). */
    val IRIMO_WEATHER: Map<Int, String> = mapOf(
        1 to "صاف", 2 to "کمی ابری", 3 to "قسمتی ابری", 4 to "نیمه ابری", 5 to "ابری",
        17 to "وزش باد", 20 to "غبار آلود", 24 to "دمه", 31 to "بارش باران",
    )

    /** IRIMO weather_id -> WMO-style code used across the app; null when unknown. */
    fun codeOfIrimoId(id: Int?): Int? = when (id) {
        1 -> 0; 2 -> 1; 3, 4 -> 2; 5 -> 3; 24 -> 45; 31 -> 61
        else -> null
    }

    /** SYNOP present weather (ww 00..99) -> WMO-style code; null when it says nothing the app draws. */
    fun codeOfSynop(ww: Int?): Int? = when (ww) {
        null -> null
        17, 29, in 91..99 -> 95
        in 40..49 -> 45
        in 50..55 -> 51
        56, 57 -> 56
        58, 59 -> 61
        60, 61 -> 61
        62, 63 -> 63
        64, 65 -> 65
        66, 67 -> 66
        68, 69 -> 68
        70, 71 -> 71
        72, 73 -> 73
        74, 75 -> 75
        76, 77, 78, 79 -> 77
        in 80..84 -> 80
        85, 86 -> 85
        87, 88, 89, 90 -> 96
        else -> null
    }

    /** Present weather wins when it reports something; otherwise the IRIMO weather id. */
    fun codeOf(ww: Int?, irimoId: Int?): Int? = codeOfSynop(ww) ?: codeOfIrimoId(irimoId)

    /** Stations the map can place (both coordinates present). */
    fun withCoords(stations: List<Station>): List<Station> =
        stations.filter { it.lat != null && it.lon != null }.distinctBy { it.id }

    /**
     * public.json -> one sweep over the app's [stations] (only stations the app can open are kept).
     * Rows without a temperature, or more than [MAX_LAG_MS] older than the newest row, are dropped.
     * Returns null when the body is not usable.
     */
    fun parsePublic(body: String, stations: List<Station>, nowMillis: Long): ExtremesResult? {
        val root = runCatching { json.parseToJsonElement(body) }.getOrNull() as? JsonArray ?: return null
        val known = withCoords(stations).associateBy { it.id }
        if (known.isEmpty()) return null
        class Row(val r: StationTemp, val t: Long?)
        val rows = root.mapNotNull { e ->
            val o = e as? JsonObject ?: return@mapNotNull null
            val id = o.str("wmo_code")?.trim() ?: return@mapNotNull null
            if (id !in known) return@mapNotNull null
            val t = Digits.parseNumber(o.str("t")) ?: return@mapNotNull null
            if (t.isNaN() || t < -60 || t > 65) return@mapNotNull null
            val wid = o.str("weather")?.toDoubleOrNull()?.toInt()
            val ww = o.str("ww")?.toDoubleOrNull()?.toInt()
            val n = o.str("n")?.toDoubleOrNull()
            val cloud = n?.takeIf { it in 0.0..9.0 }?.let { (it.coerceAtMost(8.0) / 8.0 * 100).toInt() }
            val time = o.str("data_time")?.toDoubleOrNull()?.toLong()
            Row(
                StationTemp(
                    stationId = id,
                    tempC = t,
                    weatherCode = codeOf(ww, wid),
                    cloudCover = cloud,
                    precipMm = Digits.parseNumber(o.str("rrr6"))?.takeIf { it >= 0 },
                    conditionFa = wid?.let { IRIMO_WEATHER[it] },
                    observedAtMillis = time,
                ),
                time,
            )
        }
        val newest = rows.mapNotNull { it.t }.maxOrNull()
        val readings = rows.filter { newest == null || it.t == null || newest - it.t <= MAX_LAG_MS }
            .map { it.r }.distinctBy { it.stationId }
        if (readings.isEmpty()) return null
        return ExtremesResult(readings, nowMillis, checked = readings.size, total = known.size)
    }

    /** One request for the whole country. [onProgress] gets (stations done, stations total). */
    suspend fun fetchAll(
        stations: List<Station>,
        nowMillis: Long,
        fetch: suspend (String) -> String?,
        onProgress: (Int, Int) -> Unit = { _, _ -> },
    ): ExtremesResult? {
        val total = withCoords(stations).size
        if (total == 0) return null
        onProgress(0, total)
        val body = runCatching { fetch(URL) }.getOrNull() ?: return null
        val r = parsePublic(body, stations, nowMillis)
        onProgress(total, total)
        return r
    }

    /** Coldest first or warmest first; equal temperatures are ordered by station name. */
    fun rank(
        result: ExtremesResult,
        stations: List<Station>,
        kind: ExtremeKind,
        limit: Int = LIST_SIZE,
    ): List<RankedStation> {
        val byId = stations.associateBy { it.id }
        val rows = result.readings.mapNotNull { r -> byId[r.stationId]?.let { it to r } }
        val byTemp = compareBy<Pair<Station, StationTemp>> { it.second.tempC }
        val tempOrder = if (kind == ExtremeKind.COLDEST) byTemp else byTemp.reversed()
        val order = tempOrder.thenBy { it.first.displayName }.thenBy { it.first.id }
        return rows.sortedWith(order).take(limit).mapIndexed { i, (st, r) -> RankedStation(i + 1, st, r.tempC, r.weatherCode, r.conditionFa) }
    }

    /** True while a result fetched at [fetchedAtMillis] is younger than 30 minutes. */
    fun isFresh(fetchedAtMillis: Long, nowMillis: Long): Boolean {
        val age = nowMillis - fetchedAtMillis
        return age in 0 until CACHE_TTL_MS
    }

    fun encode(r: ExtremesResult): String = json.encodeToString(ExtremesResult.serializer(), r)

    fun decode(s: String): ExtremesResult? = runCatching { json.decodeFromString(ExtremesResult.serializer(), s) }.getOrNull()

    private fun JsonObject.str(key: String): String? {
        val e: JsonElement = this[key] ?: return null
        return if (e is JsonNull) null else (e as? JsonPrimitive)?.content
    }
}
