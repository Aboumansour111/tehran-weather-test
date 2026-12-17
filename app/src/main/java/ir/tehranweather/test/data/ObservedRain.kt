package ir.tehranweather.test.data

import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonNull
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive

/** One station's observed precipitation from IRIMO public.json (`rrr6`, `rrr24`, millimetres). null = not reported. */
@Serializable
data class RainReading(
    val stationId: String,
    val mm6: Double? = null,
    val mm24: Double? = null,
    /** Report time (epoch millis, `data_time`). */
    val observedAtMillis: Long? = null,
)

/** One national sweep of observed precipitation; shared by the 6-hour, 24-hour and record screens and cached on disk. */
@Serializable
data class RainResult(
    val readings: List<RainReading>,
    val fetchedAtMillis: Long,
    /** Newest report time in the sweep (epoch millis). */
    val reportAtMillis: Long? = null,
)

enum class RainPeriod { H6, H24 }

/** A station in a province section. [mm] null = «گزارش نشده». */
data class RainStation(val station: Station, val mm: Double?)

data class RainProvince(
    val province: String,
    /** Reported stations by amount (largest first), then the stations without a report. */
    val stations: List<RainStation>,
    /** Sum over reported stations; null when no station of the province reported. */
    val total: Double?,
    val max: Double?,
    val reported: Int,
)

/** One row of the daily record list. Equal amounts share a rank (1, 2, 2, 4). */
data class RainRecord(val rank: Int, val station: Station, val mm: Double, val observedAtMillis: Long?)

/** What the record screen shows. */
sealed class RainRecordState {
    data class Ranked(val rows: List<RainRecord>) : RainRecordState()
    /** Stations did report 24-hour amounts, and every one was zero. */
    data object NoRainToday : RainRecordState()
    /** No 24-hour amount in the sweep at all. */
    data object NoReports : RainRecordState()
}

/**
 * Observed precipitation from IRIMO's national observation snapshot (webapp.irimo.ir/metapi/public.json, the same
 * response the station list, the coldest/warmest screens and the map use): `rrr6` = precipitation of the last
 * 6 hours, `rrr24` = of the last 24 hours, as reported by the station (SYNOP/METAR), in millimetres.
 * The organisation's own web app shows `rrr24` as «بارش ایستگاه‌ها». No model value is ever mixed in.
 */
object ObservedRain {
    const val CACHE_TTL_MS = 30L * 60 * 1000
    /** Reports older than this (relative to the newest report) are treated as not reported. */
    const val MAX_LAG_MS = 3L * 60 * 60 * 1000
    /** Values above this are discarded as faulty (Iran's record daily totals are far below). */
    const val MAX_MM = 500.0
    const val RECORD_SIZE = 10

    private val json = Json { ignoreUnknownKeys = true }

    private fun amount(raw: String?): Double? =
        Digits.parseNumber(raw)?.takeIf { !it.isNaN() && it >= 0.0 && it <= MAX_MM }

    /** public.json -> readings for the app's stations only. Null when the body is unusable or holds no amount at all. */
    fun parse(body: String, stations: List<Station>, nowMillis: Long): RainResult? {
        val root = runCatching { json.parseToJsonElement(body) }.getOrNull() as? JsonArray ?: return null
        val known = stations.map { it.id }.toSet()
        if (known.isEmpty()) return null
        val rows = root.mapNotNull { e ->
            val o = e as? JsonObject ?: return@mapNotNull null
            val id = o.str("wmo_code")?.trim() ?: return@mapNotNull null
            if (id !in known) return@mapNotNull null
            val t = o.str("data_time")?.toDoubleOrNull()?.toLong() ?: return@mapNotNull null
            val r6 = amount(o.str("rrr6"))
            val r24 = amount(o.str("rrr24"))
            if (r6 == null && r24 == null) return@mapNotNull null
            RainReading(id, r6, r24, t)
        }
        val newest = rows.mapNotNull { it.observedAtMillis }.maxOrNull() ?: return null
        val fresh = rows.filter { newest - (it.observedAtMillis ?: 0L) <= MAX_LAG_MS }
            .sortedByDescending { it.observedAtMillis }
            .distinctBy { it.stationId }
        if (fresh.isEmpty()) return null
        return RainResult(fresh, nowMillis, newest)
    }

    fun valueOf(r: RainReading, period: RainPeriod): Double? = if (period == RainPeriod.H6) r.mm6 else r.mm24

    /**
     * Every station of the app grouped by province. Inside a province: largest amount first (ties by name), then the
     * stations without a report. Provinces: the wettest first (by max), provinces without any report last.
     */
    fun groupByProvince(result: RainResult, stations: List<Station>, period: RainPeriod): List<RainProvince> {
        val byId = result.readings.associateBy { it.stationId }
        return stations.distinctBy { it.id }
            .groupBy { it.province }
            .map { (province, list) ->
                val rows = list.map { st -> RainStation(st, byId[st.id]?.let { valueOf(it, period) }) }
                val sorted = rows.sortedWith(
                    compareBy<RainStation> { it.mm == null }
                        .thenByDescending { it.mm ?: 0.0 }
                        .thenBy { it.station.displayName }
                        .thenBy { it.station.id },
                )
                val reported = rows.mapNotNull { it.mm }
                RainProvince(
                    province = province,
                    stations = sorted,
                    total = if (reported.isEmpty()) null else reported.sum(),
                    max = reported.maxOrNull(),
                    reported = reported.size,
                )
            }
            .sortedWith(
                compareBy<RainProvince> { it.max == null }
                    .thenByDescending { it.max ?: 0.0 }
                    .thenByDescending { it.total ?: 0.0 }
                    .thenBy { it.province },
            )
    }

    /** The country's wettest stations by observed 24-hour precipitation (only amounts above zero). */
    fun record(result: RainResult, stations: List<Station>, limit: Int = RECORD_SIZE): RainRecordState {
        val byId = stations.associateBy { it.id }
        val rows = result.readings.mapNotNull { r ->
            val st = byId[r.stationId] ?: return@mapNotNull null
            val mm = r.mm24 ?: return@mapNotNull null
            Triple(st, mm, r.observedAtMillis)
        }
        if (rows.isEmpty()) return RainRecordState.NoReports
        val wet = rows.filter { it.second > 0.0 }
            .sortedWith(compareByDescending<Triple<Station, Double, Long?>> { it.second }.thenBy { it.first.displayName }.thenBy { it.first.id })
            .take(limit)
        if (wet.isEmpty()) return RainRecordState.NoRainToday
        var rank = 0
        var prev: Double? = null
        return RainRecordState.Ranked(
            wet.mapIndexed { i, (st, mm, t) ->
                if (mm != prev) { rank = i + 1; prev = mm }
                RainRecord(rank, st, mm, t)
            },
        )
    }

    fun isFresh(fetchedAtMillis: Long, nowMillis: Long): Boolean = (nowMillis - fetchedAtMillis) in 0 until CACHE_TTL_MS

    fun encode(r: RainResult): String = json.encodeToString(RainResult.serializer(), r)

    fun decode(s: String): RainResult? = runCatching { json.decodeFromString(RainResult.serializer(), s) }.getOrNull()

    private fun JsonObject.str(key: String): String? {
        val e = this[key] ?: return null
        return if (e is JsonNull) null else (e as? JsonPrimitive)?.content
    }
}
