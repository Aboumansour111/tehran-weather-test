package ir.tehranweather.test.data

import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonNull
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.doubleOrNull
import kotlinx.serialization.json.jsonObject
import java.math.BigDecimal
import java.math.RoundingMode
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.TimeZone

/**
 * Model forecast from MET Norway Locationforecast 2.0 ("complete"), CC BY 4.0, commercial use allowed.
 * Terms (docs.api.met.no): identifying User-Agent, at most 4 decimals in coordinates, honour Expires,
 * conditional requests with If-Modified-Since, on-device caching. Outside the Nordic area the data is
 * ECMWF-based: hourly steps for about the first 2.5 days, then 6-hourly, up to ~10 days.
 * No precipitation probability and no wind gusts here, so those stay null (the UI hides them).
 */
object MetNo {
    const val HOST = "api.met.no"
    const val BASE = "https://api.met.no/weatherapi/locationforecast/2.0/complete"
    const val CONTACT = "ir.orsi.weather"

    /** Days of model forecast kept for the daily list (same as before). */
    const val MAX_DAYS = 7
    const val MAX_HOURS = 48

    private const val HOUR_MS = 3_600_000L
    private val json = Json { ignoreUnknownKeys = true }

    fun userAgent(versionName: String): String = "Orsi/$versionName $CONTACT"

    /** Truncates (never rounds up) to at most 4 decimals, as the terms require; no trailing zeros. */
    fun coord(v: Double): String =
        BigDecimal.valueOf(v).setScale(4, RoundingMode.DOWN).stripTrailingZeros().toPlainString().let { if (it == "-0") "0" else it }

    fun url(lat: Double, lon: Double, altitudeM: Int? = null): String =
        BASE + "?lat=" + coord(lat) + "&lon=" + coord(lon) + (altitudeM?.let { "&altitude=$it" } ?: "")

    // ---- symbols ---------------------------------------------------------------------------------

    /**
     * met.no symbol_code ("lightrainshowers_day", "heavysnow", "fog", "rainandthunder") -> the WMO weather code
     * the app already understands (labels, icons, sky). Null for unknown codes.
     */
    fun wmoOf(symbol: String?): Int? {
        val s = symbol?.trim()?.lowercase(Locale.ROOT)?.substringBefore('_')?.ifEmpty { null } ?: return null
        if (s.contains("thunder")) return 95
        return when (s) {
            "clearsky" -> 0
            "fair" -> 1
            "partlycloudy" -> 2
            "cloudy" -> 3
            "fog" -> 45
            "lightrain" -> 61
            "rain" -> 63
            "heavyrain" -> 65
            "lightrainshowers" -> 80
            "rainshowers" -> 81
            "heavyrainshowers" -> 82
            "lightsleet", "sleet", "lightsleetshowers", "sleetshowers" -> 68
            "heavysleet", "heavysleetshowers" -> 69
            "lightsnow" -> 71
            "snow" -> 73
            "heavysnow" -> 75
            "lightsnowshowers", "snowshowers" -> 85
            "heavysnowshowers" -> 86
            else -> null
        }
    }

    /** true for "_day", false for "_night"/"_polartwilight", null when the symbol has no variant. */
    fun isDaySymbol(symbol: String?): Boolean? = when {
        symbol == null -> null
        symbol.endsWith("_day") -> true
        symbol.endsWith("_night") || symbol.endsWith("_polartwilight") -> false
        else -> null
    }

    // ---- parsing ---------------------------------------------------------------------------------

    /** One time step of the answer. Amounts/symbols belong to the period that starts at [t]. */
    data class Step(
        val t: Long,
        val temp: Double? = null,
        val humidity: Double? = null,
        val windMs: Double? = null,
        val windFrom: Double? = null,
        val cloud: Double? = null,
        val cloudLow: Double? = null,
        val cloudMid: Double? = null,
        val cloudHigh: Double? = null,
        val pressure: Double? = null,
        val dewPoint: Double? = null,
        val apparent: Double? = null,
        val uvClearSky: Double? = null,
        val sym1: String? = null,
        val precip1: Double? = null,
        val sym6: String? = null,
        val precip6: Double? = null,
        val max6: Double? = null,
        val min6: Double? = null,
        val sym12: String? = null,
    )

    /** Time steps in order, or null when the body is not a Locationforecast answer. */
    fun steps(body: String): List<Step>? {
        val root = runCatching { json.parseToJsonElement(body).jsonObject }.getOrNull() ?: return null
        val ts = ((root["properties"] as? JsonObject)?.get("timeseries") as? JsonArray) ?: return null
        val out = ts.mapNotNull { e ->
            val o = e as? JsonObject ?: return@mapNotNull null
            val t = parseUtc((o["time"] as? JsonPrimitive)?.content) ?: return@mapNotNull null
            val data = o["data"] as? JsonObject ?: return@mapNotNull null
            val i = ((data["instant"] as? JsonObject)?.get("details") as? JsonObject) ?: JsonObject(emptyMap())
            val n1 = data["next_1_hours"] as? JsonObject
            val n6 = data["next_6_hours"] as? JsonObject
            val n12 = data["next_12_hours"] as? JsonObject
            Step(
                t = t,
                temp = i.d("air_temperature"),
                humidity = i.d("relative_humidity"),
                windMs = i.d("wind_speed"),
                windFrom = i.d("wind_from_direction"),
                cloud = i.d("cloud_area_fraction"),
                cloudLow = i.d("cloud_area_fraction_low"),
                cloudMid = i.d("cloud_area_fraction_medium"),
                cloudHigh = i.d("cloud_area_fraction_high"),
                pressure = i.d("air_pressure_at_sea_level"),
                dewPoint = i.d("dew_point_temperature"),
                apparent = i.d("apparent_air_temperature"),
                uvClearSky = i.d("ultraviolet_index_clear_sky"),
                sym1 = n1.symbol(),
                precip1 = n1.detail("precipitation_amount"),
                sym6 = n6.symbol(),
                precip6 = n6.detail("precipitation_amount"),
                max6 = n6.detail("air_temperature_max"),
                min6 = n6.detail("air_temperature_min"),
                sym12 = n12.symbol(),
            )
        }.sortedBy { it.t }
        return out.ifEmpty { null }
    }

    /** Index of the step that holds "now": the last one that started at or before [nowMillis], else the first. */
    fun currentIndex(steps: List<Step>, nowMillis: Long): Int =
        steps.indexOfLast { it.t <= nowMillis }.coerceAtLeast(0)

    /** The evenly spaced hourly run starting at the current step (stops at the first gap). */
    fun hourlyRun(steps: List<Step>, nowMillis: Long, max: Int): List<Step> {
        if (steps.isEmpty()) return emptyList()
        val start = currentIndex(steps, nowMillis)
        val out = mutableListOf(steps[start])
        var i = start + 1
        while (i < steps.size && out.size < max && steps[i].t - steps[i - 1].t == HOUR_MS) out += steps[i++]
        return out
    }

    /** Home screen data (current, 48 hours, 7 days, sun times). Null when the body is unusable. */
    fun parse(body: String, nowMillis: Long, lat: Double, lon: Double): ModelData? {
        val steps = steps(body) ?: return null
        val cur = steps[currentIndex(steps, nowMillis)]
        val curSymbol = cur.sym1 ?: cur.sym6 ?: cur.sym12
        val hourly = hourlyRun(steps, nowMillis, MAX_HOURS).map { s ->
            HourlyPoint(
                time = localIso(s.t),
                tempC = s.temp,
                weatherCode = wmoOf(s.sym1 ?: s.sym6),
                precipProbability = null,
                precipMm = s.precip1,
            )
        }
        val today = localDate(nowMillis)
        val sun = SunCalc.sunTimes(lat, lon, today)
        return ModelData(
            tempC = cur.temp,
            humidity = cur.humidity?.let { Math.round(it).toInt() },
            apparentC = cur.apparent,
            weatherCode = wmoOf(curSymbol),
            windKmh = cur.windMs?.let { it * 3.6 },
            daily = daily(steps, today),
            hourly = hourly,
            isDay = isDaySymbol(curSymbol) ?: SunCalc.isDay(lat, lon, nowMillis),
            sunrise = sun?.first,
            sunset = sun?.second,
        )
    }

    /** Daily min/max, precipitation total and one symbol per local (Tehran) day, from [fromDate] on. */
    fun daily(steps: List<Step>, fromDate: String): List<DailyForecast> {
        val byDay = LinkedHashMap<String, MutableList<Step>>()
        steps.forEach { s -> byDay.getOrPut(localDate(s.t)) { mutableListOf() } += s }
        val precip = precipByDay(steps)
        return byDay.filterKeys { it >= fromDate }.entries.take(MAX_DAYS).map { (date, list) ->
            val temps = list.mapNotNull { it.temp } + list.mapNotNull { it.max6 } + list.mapNotNull { it.min6 }
            val sum = precip[date]
            DailyForecast(
                date = date,
                maxC = temps.maxOrNull(),
                minC = temps.minOrNull(),
                precipProbability = null,
                weatherCode = daySymbol(list, sum),
                precipSumMm = sum?.let { Math.round(it * 10) / 10.0 },
                snowfallSumCm = null,
            )
        }
    }

    /** Sums each period once: 1-hour amounts while the steps are hourly, 6-hour amounts after. */
    internal fun precipByDay(steps: List<Step>): Map<String, Double> {
        val out = LinkedHashMap<String, Double>()
        var coveredUntil = Long.MIN_VALUE
        steps.forEachIndexed { i, s ->
            if (s.t < coveredUntil) return@forEachIndexed
            val nextIsHour = i + 1 < steps.size && steps[i + 1].t - s.t == HOUR_MS
            val (amount, span) = when {
                s.precip1 != null && (nextIsHour || s.precip6 == null) -> s.precip1 to HOUR_MS
                s.precip6 != null -> s.precip6 to 6 * HOUR_MS
                else -> return@forEachIndexed
            }
            // 0.12.0: a period that crosses local midnight is split by the hours on each side
            // (before, a 21:30–03:30 six-hour amount went whole to the day it started).
            var from = s.t
            val end = s.t + span
            while (from < end) {
                val to = minOf(end, nextLocalMidnight(from))
                val d = localDate(from)
                out[d] = (out[d] ?: 0.0) + amount * (to - from).toDouble() / span
                from = to
            }
            coveredUntil = end
        }
        return out
    }

    /**
     * One symbol for the day: on a day with at least 0.5 mm, the most severe precipitating symbol of its periods;
     * otherwise the period around local noon (the 6-hour period that covers 12:00, else the hour nearest 12:30).
     */
    internal fun daySymbol(list: List<Step>, precipSum: Double?): Int? {
        val periodCodes = list.flatMap { listOfNotNull(it.sym6, it.sym1) }.mapNotNull(::wmoOf)
        if ((precipSum ?: 0.0) >= 0.5) {
            periodCodes.filter { it >= 51 }.maxWithOrNull(compareBy<Int>({ severity(it) }, { it }))?.let { return it }
        }
        val noon = list.firstOrNull { it.sym6 != null && localHour(it.t) in 7..12 && localHour(it.t) + 6 > 12 }?.sym6
            ?: list.minByOrNull { kotlin.math.abs(localMinutes(it.t) - 12 * 60 - 30) }?.let { it.sym1 ?: it.sym6 ?: it.sym12 }
        return wmoOf(noon) ?: periodCodes.groupingBy { it }.eachCount().maxByOrNull { it.value }?.key
    }

    /** Intensity tier of a precipitating WMO code (WMO numbers do not grow with intensity across rain/showers/snow). */
    internal fun severity(code: Int): Int = when (code) {
        in 95..99 -> 4
        65, 67, 69, 75, 82, 86 -> 3
        63, 66, 68, 73, 81, 85 -> 2
        in 51..61, 71, 77, 80 -> 1
        else -> 0
    }

    /** "More details" screen data from the same answer. */
    fun parseDetails(body: String, stationId: String, nowMillis: Long): StationDetails? {
        val steps = steps(body) ?: return null
        val cur = steps[currentIndex(steps, nowMillis)]
        val today = localDate(nowMillis)
        val hours = hourlyRun(steps, nowMillis, 24).map { s ->
            DetailHour(
                time = localIso(s.t),
                cloudCover = s.cloud?.let { Math.round(it).toInt() },
                precipProbability = null,
                precipMm = s.precip1,
                cape = null,
                weatherCode = wmoOf(s.sym1 ?: s.sym6),
                uvIndex = s.uvClearSky,
            )
        }
        return StationDetails(
            stationId = stationId,
            fetchedAtMillis = nowMillis,
            cloudCover = cur.cloud?.let { Math.round(it).toInt() },
            cloudLow = cur.cloudLow?.let { Math.round(it).toInt() },
            cloudMid = cur.cloudMid?.let { Math.round(it).toInt() },
            cloudHigh = cur.cloudHigh?.let { Math.round(it).toInt() },
            pressureHpa = cur.pressure,
            gustsKmh = null,
            windDirDeg = cur.windFrom?.let { Math.round(it).toInt() % 360 },
            dewPointC = cur.dewPoint,
            precipMm = cur.precip1,
            cape = null,
            weatherCode = wmoOf(cur.sym1 ?: cur.sym6 ?: cur.sym12),
            uvIndex = cur.uvClearSky,
            uvMaxToday = steps.filter { localDate(it.t) == today }.mapNotNull { it.uvClearSky }.maxOrNull(),
            hours = hours,
        )
    }

    // ---- time ------------------------------------------------------------------------------------

    private val TEHRAN: TimeZone = TimeZone.getTimeZone("Asia/Tehran")

    fun parseUtc(s: String?): Long? {
        if (s.isNullOrBlank()) return null
        return runCatching {
            SimpleDateFormat("yyyy-MM-dd'T'HH:mm:ss'Z'", Locale.US).apply { timeZone = TimeZone.getTimeZone("UTC") }.parse(s.trim())!!.time
        }.getOrNull()
    }

    fun localIso(t: Long): String = SimpleDateFormat("yyyy-MM-dd'T'HH:mm", Locale.US).apply { timeZone = TEHRAN }.format(Date(t))
    /** First Tehran midnight strictly after [t]. */
    internal fun nextLocalMidnight(t: Long): Long {
        val c = java.util.Calendar.getInstance(TEHRAN).apply {
            timeInMillis = t
            set(java.util.Calendar.HOUR_OF_DAY, 0); set(java.util.Calendar.MINUTE, 0)
            set(java.util.Calendar.SECOND, 0); set(java.util.Calendar.MILLISECOND, 0)
            add(java.util.Calendar.DAY_OF_MONTH, 1)
        }
        return c.timeInMillis
    }
    fun localDate(t: Long): String = SimpleDateFormat("yyyy-MM-dd", Locale.US).apply { timeZone = TEHRAN }.format(Date(t))
    private fun localHour(t: Long): Int = localMinutes(t) / 60
    private fun localMinutes(t: Long): Int {
        val s = SimpleDateFormat("HH:mm", Locale.US).apply { timeZone = TEHRAN }.format(Date(t))
        return s.substring(0, 2).toInt() * 60 + s.substring(3, 5).toInt()
    }

    // ---- json helpers ----------------------------------------------------------------------------

    private fun JsonObject?.symbol(): String? =
        ((this?.get("summary") as? JsonObject)?.get("symbol_code") as? JsonPrimitive)?.content?.ifBlank { null }

    private fun JsonObject?.detail(key: String): Double? = (this?.get("details") as? JsonObject).d(key)

    private fun JsonObject?.d(key: String): Double? = this?.get(key).num()

    private fun JsonElement?.num(): Double? =
        if (this == null || this is JsonNull) null else (this as? JsonPrimitive)?.doubleOrNull?.takeIf { !it.isNaN() }
}
