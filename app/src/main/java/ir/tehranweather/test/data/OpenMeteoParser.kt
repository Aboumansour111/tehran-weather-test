package ir.tehranweather.test.data

import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonNull
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.doubleOrNull
import kotlinx.serialization.json.jsonObject

object OpenMeteoParser {
    const val URL = "https://api.open-meteo.com/v1/forecast?latitude=35.6892&longitude=51.3890" +
        "&current=temperature_2m,relative_humidity_2m,apparent_temperature,weather_code,wind_speed_10m" +
        "&daily=temperature_2m_max,temperature_2m_min,precipitation_probability_max,weather_code" +
        "&forecast_days=7&timezone=Asia%2FTehran"

    fun parse(json: String): OpenMeteoData {
        val root = Json.parseToJsonElement(json).jsonObject
        val current = root["current"] as? JsonObject
        val daily = root["daily"] as? JsonObject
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
        )
    }

    private fun JsonObject.num(key: String, i: Int): Double? =
        (this[key] as? JsonArray)?.let { if (i < it.size) it[i].dbl() else null }

    private fun JsonElement?.dbl(): Double? =
        if (this == null || this is JsonNull) null else (this as? JsonPrimitive)?.doubleOrNull
}
