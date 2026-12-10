package ir.tehranweather.test.data

import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonNull
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.doubleOrNull
import kotlinx.serialization.json.jsonObject
import java.util.Locale

/** Sea state off a coastal station (model). Inland stations get none. */
@Serializable
data class MarineNow(
    val waveHeightM: Double? = null,
    val waveDirDeg: Int? = null,
    val wavePeriodS: Double? = null,
    val seaTempC: Double? = null,
    val waveMaxTodayM: Double? = null,
)

/** One past year's value for today's calendar day. */
@Serializable
data class HistoryDay(val year: Int, val maxC: Double?, val minC: Double?, val precipMm: Double?)

/** "This day in past years" for one station: the same month-day over the last ten years. */
@Serializable
data class OnThisDay(
    /** "MM-dd" the list is for. */
    val monthDay: String,
    val days: List<HistoryDay>,
) {
    val avgMax: Double? get() = days.mapNotNull { it.maxC }.takeIf { it.isNotEmpty() }?.average()
    val avgMin: Double? get() = days.mapNotNull { it.minC }.takeIf { it.isNotEmpty() }?.average()
    val recordHigh: HistoryDay? get() = days.filter { it.maxC != null }.maxWithOrNull(compareBy<HistoryDay> { it.maxC }.thenBy { it.year })
    val recordLow: HistoryDay? get() = days.filter { it.minC != null }.minWithOrNull(compareBy<HistoryDay> { it.minC }.thenByDescending { it.year })
    /** Years with at least 0.1 mm on this day. */
    val wetYears: Int get() = days.count { (it.precipMm ?: 0.0) >= 0.1 }
}

object SeaAndHistory {
    const val YEARS = 10
    private val json = Json { ignoreUnknownKeys = true }

    private fun coords(lat: Double, lon: Double) =
        "latitude=" + String.format(Locale.US, "%.4f", lat) + "&longitude=" + String.format(Locale.US, "%.4f", lon)

    fun marineUrl(lat: Double, lon: Double): String =
        "https://marine-api.open-meteo.com/v1/marine?" + coords(lat, lon) +
            "&current=wave_height,wave_direction,wave_period,sea_surface_temperature" +
            "&daily=wave_height_max&forecast_days=1&timezone=Asia%2FTehran"

    /** Null when the point has no sea (all values missing) or the body is unusable. */
    fun parseMarine(body: String): MarineNow? {
        val root = runCatching { json.parseToJsonElement(body).jsonObject }.getOrNull() ?: return null
        if (root["error"] != null) return null
        val c = root["current"] as? JsonObject ?: return null
        val m = MarineNow(
            waveHeightM = c.dbl("wave_height"),
            waveDirDeg = c.dbl("wave_direction")?.toInt(),
            wavePeriodS = c.dbl("wave_period"),
            seaTempC = c.dbl("sea_surface_temperature"),
            waveMaxTodayM = ((root["daily"] as? JsonObject)?.get("wave_height_max") as? JsonArray)?.firstOrNull().d(),
        )
        return if (m.waveHeightM == null && m.seaTempC == null) null else m
    }

    /** Daily archive for the last [YEARS] full years before [todayIso] ("yyyy-MM-dd"). */
    fun historyUrl(lat: Double, lon: Double, todayIso: String): String {
        val year = todayIso.take(4).toInt()
        return "https://archive-api.open-meteo.com/v1/archive?" + coords(lat, lon) +
            "&start_date=" + (year - YEARS) + "-01-01&end_date=" + (year - 1) + "-12-31" +
            "&daily=temperature_2m_max,temperature_2m_min,precipitation_sum&timezone=Asia%2FTehran"
    }

    /** Keeps only the days whose month-day equals [todayIso]'s, newest year first. */
    fun parseHistory(body: String, todayIso: String): OnThisDay? {
        val root = runCatching { json.parseToJsonElement(body).jsonObject }.getOrNull() ?: return null
        if (root["error"] != null) return null
        val d = root["daily"] as? JsonObject ?: return null
        val md = todayIso.drop(5) // "MM-dd"
        val times = (d["time"] as? JsonArray).orEmpty()
        val days = times.mapIndexedNotNull { i, t ->
            val iso = (t as? JsonPrimitive)?.content ?: return@mapIndexedNotNull null
            if (iso.drop(5) != md) return@mapIndexedNotNull null
            HistoryDay(iso.take(4).toInt(), d.num("temperature_2m_max", i), d.num("temperature_2m_min", i), d.num("precipitation_sum", i))
        }.filter { it.maxC != null || it.minC != null }.sortedByDescending { it.year }
        return if (days.isEmpty()) null else OnThisDay(md, days)
    }

    private fun JsonObject.num(key: String, i: Int): Double? = (this[key] as? JsonArray)?.let { if (i < it.size) it[i].d() else null }

    private fun JsonObject.dbl(key: String): Double? = this[key].d()

    private fun JsonElement?.d(): Double? =
        if (this == null || this is JsonNull) null else (this as? JsonPrimitive)?.doubleOrNull?.takeIf { !it.isNaN() }
}
