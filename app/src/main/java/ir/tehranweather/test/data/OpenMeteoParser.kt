package ir.tehranweather.test.data

import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonNull
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.doubleOrNull
import kotlinx.serialization.json.jsonObject
import java.util.Locale

/** External model (Open-Meteo, CC-BY 4.0) by station coordinates. Never named in the main UI. */
object OpenMeteoParser {
    fun url(lat: Double, lon: Double): String =
        "https://api.open-meteo.com/v1/forecast?latitude=" + String.format(Locale.US, "%.4f", lat) +
            "&longitude=" + String.format(Locale.US, "%.4f", lon) +
            "&current=temperature_2m,relative_humidity_2m,apparent_temperature,weather_code,wind_speed_10m,is_day" +
            "&hourly=temperature_2m,weather_code,precipitation_probability,precipitation" +
            "&daily=temperature_2m_max,temperature_2m_min,precipitation_probability_max,weather_code,sunrise,sunset,precipitation_sum,snowfall_sum" +
            "&forecast_days=7&forecast_hours=48&timezone=Asia%2FTehran"

    fun parse(json: String): OpenMeteoData {
        val root = Json.parseToJsonElement(json).jsonObject
        val current = root["current"] as? JsonObject
        val daily = root["daily"] as? JsonObject
        val hourlyObj = root["hourly"] as? JsonObject
        val days = mutableListOf<DailyForecast>()
        if (daily != null) {
            val times = (daily["time"] as? JsonArray).orEmpty()
            times.forEachIndexed { i, t ->
                days += DailyForecast(
                    date = (t as JsonPrimitive).content,
                    maxC = daily.num("temperature_2m_max", i),
                    minC = daily.num("temperature_2m_min", i),
                    precipProbability = daily.num("precipitation_probability_max", i)?.toInt(),
                    weatherCode = daily.num("weather_code", i)?.toInt(),
                    precipSumMm = daily.num("precipitation_sum", i),
                    snowfallSumCm = daily.num("snowfall_sum", i),
                )
            }
        }
        val hours = mutableListOf<HourlyPoint>()
        if (hourlyObj != null) {
            val times = (hourlyObj["time"] as? JsonArray).orEmpty()
            times.forEachIndexed { i, t ->
                hours += HourlyPoint(
                    time = (t as JsonPrimitive).content,
                    tempC = hourlyObj.num("temperature_2m", i),
                    weatherCode = hourlyObj.num("weather_code", i)?.toInt(),
                    precipProbability = hourlyObj.num("precipitation_probability", i)?.toInt(),
                    precipMm = hourlyObj.num("precipitation", i),
                )
            }
        }
        return OpenMeteoData(
            tempC = current?.get("temperature_2m").dbl(),
            humidity = current?.get("relative_humidity_2m").dbl()?.toInt(),
            apparentC = current?.get("apparent_temperature").dbl(),
            weatherCode = current?.get("weather_code").dbl()?.toInt(),
            windKmh = current?.get("wind_speed_10m").dbl(),
            daily = days,
            hourly = hours,
            isDay = current?.get("is_day").dbl()?.let { it >= 1.0 },
            sunrise = daily?.str("sunrise", 0)?.substringAfter('T', "")?.ifEmpty { null },
            sunset = daily?.str("sunset", 0)?.substringAfter('T', "")?.ifEmpty { null },
        )
    }

    private fun JsonObject.num(key: String, i: Int): Double? =
        (this[key] as? JsonArray)?.let { if (i < it.size) it[i].dbl() else null }

    private fun JsonObject.str(key: String, i: Int): String? =
        (this[key] as? JsonArray)?.let { if (i < it.size) (it[i] as? JsonPrimitive)?.content else null }

    private fun JsonElement?.dbl(): Double? =
        if (this == null || this is JsonNull) null else (this as? JsonPrimitive)?.doubleOrNull
}
