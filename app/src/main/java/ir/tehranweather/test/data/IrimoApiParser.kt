package ir.tehranweather.test.data

import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonNull
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.jsonObject
import java.util.Calendar
import java.util.GregorianCalendar
import java.util.Locale

/**
 * Parser for IRIMO's own PWA JSON API (webapp.irimo.ir/metapi, undocumented; found in the PWA's JS bundle).
 * null, "", "-", "--" and missing keys all mean "no data".
 */
object IrimoApiParser {
    const val STATION_CODE = "40754" // Tehran Mehrabad
    const val BASE = "https://webapp.irimo.ir/metapi/"
    const val STATION_LIST_URL = BASE + "stationlist.php"
    const val PUBLIC_URL = BASE + "public.json"

    fun currentUrl(code: String) = BASE + "weatherapi.php?code=" + code
    fun forecastUrl(code: String) = BASE + "forecast.php?code=" + code

    private val TEXT_KEYS = listOf("weather_24_fa", "weather_48_fa", "weather_72_day_fa", "weather_96_fa", "weather_120_fa")
    private val UPDATE_TIME = Regex(
        "(\\d{4})-(\\d{1,2})-(\\d{1,2})[T\\s]+(\\d{1,2}):(\\d{2})(?::\\d{2})?\\s*(AM|PM)?",
        RegexOption.IGNORE_CASE,
    )

    fun parseCurrent(json: String): IrimoCurrent {
        val o = Json.parseToJsonElement(json).jsonObject
        return IrimoCurrent(
            stationTitle = o.text("persian_title"),
            tempC = o.num("temprature_c"),
            feelsLikeC = o.num("sensation_temperature"),
            condition = o.text("weather_desc_farsi"),
            humidity = o.num("humidity")?.toInt(),
            windMs = o.num("wind_speed_ms"),
            minC = o.num("min_temprature"),
            maxC = o.num("max_temprature"),
            visibilityM = o.num("visibility"),
            rainMm = o.num("rain"),
            observedAt = o.text("update_time")?.let(::formatUpdateTime),
            windDirDeg = o.num("wind_direction_id")?.toInt(),
            observedAtMillis = TripOrigin.parseTimeMillis(o.raw("update_time")),
        )
    }

    /**
     * Forecast JSON array -> up to 5 days, d1 is the Gregorian "date" field (e.g. 2026/12/10).
     * Days before [minDate] (ISO yyyy-MM-dd) are dropped: some stations still serve a bulletin from years ago.
     */
    fun parseForecast(json: String, minDate: String? = null): List<IrimoDay> {
        if (json.isBlank()) return emptyList()
        val root = Json.parseToJsonElement(json)
        val o = ((root as? JsonArray)?.firstOrNull() ?: root) as? JsonObject ?: return emptyList()
        val start = o.text("date")?.let(::parseDate)
        val days = mutableListOf<IrimoDay>()
        for (i in 1..5) {
            val max = o.num("d${i}maxtemp")
            val min = o.num("d${i}mintemp")
            val cond = o.text(TEXT_KEYS[i - 1])
            if (max == null && min == null && cond == null) continue
            val iso = start?.let { addDays(it, i - 1) }
            if (minDate != null && (iso == null || iso < minDate)) continue
            days += IrimoDay(
                label = iso?.let(Jalali::formatIsoDate) ?: "روز $i".let(Digits::toPersian),
                condition = cond,
                minC = min,
                maxC = max,
                date = iso,
            )
        }
        return days
    }

    /** ISO "yyyy-MM-ddTHH:mm:ss+03:30" (what the API returns) or "Thu yyyy-MM-dd h:mm AM" -> "پنجشنبه ۱۹ آذر، ساعت ۰۸:۳۰". Unknown formats are returned trimmed. */
    fun formatUpdateTime(raw: String): String {
        val m = UPDATE_TIME.find(raw) ?: return raw.trim()
        val (y, mo, d, h, mi, ampm) = m.destructured
        var hour = h.toInt()
        if (ampm.equals("PM", true) && hour < 12) hour += 12
        if (ampm.equals("AM", true) && hour == 12) hour = 0
        val iso = String.format(Locale.US, "%04d-%02d-%02d", y.toInt(), mo.toInt(), d.toInt())
        return Jalali.formatIsoDate(iso) + "، ساعت " + Digits.toPersian(String.format(Locale.US, "%02d:%s", hour, mi))
    }

    private fun parseDate(s: String): Triple<Int, Int, Int>? {
        val p = s.split('/', '-').mapNotNull { it.trim().toIntOrNull() }
        return if (p.size == 3 && p[0] > 1900) Triple(p[0], p[1], p[2]) else null
    }

    private fun addDays(d: Triple<Int, Int, Int>, n: Int): String {
        val c = GregorianCalendar(d.first, d.second - 1, d.third)
        c.add(Calendar.DAY_OF_MONTH, n)
        return String.format(
            Locale.US, "%04d-%02d-%02d",
            c.get(Calendar.YEAR), c.get(Calendar.MONTH) + 1, c.get(Calendar.DAY_OF_MONTH),
        )
    }

    private fun JsonObject.raw(key: String): String? {
        val e: JsonElement = this[key] ?: return null
        if (e is JsonNull) return null
        return (e as? JsonPrimitive)?.content
    }

    private fun JsonObject.num(key: String): Double? = Digits.parseNumber(raw(key))

    /** Trims, normalizes Arabic yeh/kaf to Persian and collapses spaces; "--" or empty -> null. */
    private fun JsonObject.text(key: String): String? {
        val t = raw(key)?.replace('ي', 'ی')?.replace('ك', 'ک')?.replace(Regex("\\s+"), " ")?.trim() ?: return null
        return if (t.isEmpty() || t.all { it == '-' }) null else t
    }
}
