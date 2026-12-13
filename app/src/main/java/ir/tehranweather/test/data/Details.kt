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

/** One hour of the details screen (next 24 hours). */
@Serializable
data class DetailHour(
    /** Local ISO time "2026-12-10T13:00". */
    val time: String,
    val cloudCover: Int? = null,
    val precipProbability: Int? = null,
    val precipMm: Double? = null,
    val cape: Double? = null,
    val weatherCode: Int? = null,
    val uvIndex: Double? = null,
) {
    val hour: Int get() = time.substringAfter('T').substringBefore(':').toIntOrNull() ?: 0
}

/** How the air-quality number was chosen for a weather station. */
@Serializable
enum class AirBasis {
    /** The city's own published value. */
    CITY,
    /** Mean of the nearest monitoring stations (within a short radius). */
    NEARBY_STATIONS,
    /** Mean of the nearest monitoring stations of the same province. */
    PROVINCE_STATIONS,
}

/**
 * Measured air quality from the national monitoring network ("now" index, US-EPA scale).
 * [subIndices] are each pollutant's own index, not concentrations.
 */
@Serializable
data class AirQuality(
    val aqi: Int? = null,
    /** Pollutant codes (see [DoeAir.POLLUTANTS]) that set the index. */
    val dominant: List<String> = emptyList(),
    val subIndices: List<PollutantIndex> = emptyList(),
    /** "1405/07/11 05:00" (Jalali, Tehran time, ASCII digits). */
    val observedAt: String? = null,
    val basis: AirBasis = AirBasis.CITY,
    /** City name for [AirBasis.CITY], province name for [AirBasis.PROVINCE_STATIONS]. */
    val placeFa: String? = null,
    val stationCount: Int = 0,
    val radiusKm: Int? = null,
)

/** Everything the "more details" screen shows for one station; also its offline cache. */
@Serializable
data class StationDetails(
    val stationId: String,
    val fetchedAtMillis: Long,
    val cloudCover: Int? = null,
    val cloudLow: Int? = null,
    val cloudMid: Int? = null,
    val cloudHigh: Int? = null,
    val pressureHpa: Double? = null,
    val gustsKmh: Double? = null,
    val windDirDeg: Int? = null,
    val dewPointC: Double? = null,
    val precipMm: Double? = null,
    val cape: Double? = null,
    val weatherCode: Int? = null,
    val uvIndex: Double? = null,
    val visibilityM: Double? = null,
    val freezingLevelM: Double? = null,
    val soilTempC: Double? = null,
    /** m³/m³ (0..~0.5). */
    val soilMoisture: Double? = null,
    val uvMaxToday: Double? = null,
    val sunshineSecondsToday: Double? = null,
    val et0MmToday: Double? = null,
    val hours: List<DetailHour> = emptyList(),
    val air: AirQuality? = null,
    /** 0.8.0: sea state for coastal stations. */
    val marine: MarineNow? = null,
    /** 0.8.0: this calendar day over the last ten years. */
    val history: OnThisDay? = null,
)

/** Thunderstorm risk from the model's convective energy (CAPE, J/kg) and its weather code. */
enum class ThunderRisk(val label: String, val level: Int) {
    NONE("ناچیز", 0),
    LOW("کم", 1),
    MODERATE("متوسط", 2),
    HIGH("زیاد", 3);

    companion object {
        fun of(cape: Double?, weatherCode: Int?): ThunderRisk = when {
            weatherCode != null && weatherCode in 95..99 -> HIGH
            cape == null || cape.isNaN() -> NONE
            cape >= 2500 -> HIGH
            cape >= 1000 -> MODERATE
            cape >= 300 -> LOW
            else -> NONE
        }
    }
}

/** US AQI bands with the Persian names used by Tehran's air-quality reports. */
enum class AqiBand(val label: String, val level: Int) {
    GOOD("پاک", 0),
    MODERATE("قابل قبول", 1),
    SENSITIVE("ناسالم برای گروه‌های حساس", 2),
    UNHEALTHY("ناسالم", 3),
    VERY_UNHEALTHY("بسیار ناسالم", 4),
    HAZARDOUS("خطرناک", 5);

    companion object {
        fun of(usAqi: Int?): AqiBand? = when {
            usAqi == null || usAqi < 0 -> null
            usAqi <= 50 -> GOOD
            usAqi <= 100 -> MODERATE
            usAqi <= 150 -> SENSITIVE
            usAqi <= 200 -> UNHEALTHY
            usAqi <= 300 -> VERY_UNHEALTHY
            else -> HAZARDOUS
        }
    }
}

/** UV index bands (WHO). */
enum class UvBand(val label: String) {
    LOW("کم"), MODERATE("متوسط"), HIGH("زیاد"), VERY_HIGH("خیلی زیاد"), EXTREME("شدید");

    companion object {
        fun of(uv: Double?): UvBand? = when {
            uv == null || uv.isNaN() || uv < 0 -> null
            uv < 3 -> LOW
            uv < 6 -> MODERATE
            uv < 8 -> HIGH
            uv < 11 -> VERY_HIGH
            else -> EXTREME
        }
    }
}

/** Requests and parsing for the details screen (external model; air quality comes from [DoeAir]). */
object DetailsParser {
    const val CACHE_TTL_MS = 30L * 60 * 1000
    private val json = Json { ignoreUnknownKeys = true }

    private fun coords(lat: Double, lon: Double) =
        "latitude=" + String.format(Locale.US, "%.4f", lat) + "&longitude=" + String.format(Locale.US, "%.4f", lon)

    fun forecastUrl(lat: Double, lon: Double): String =
        "https://api.open-meteo.com/v1/forecast?" + coords(lat, lon) +
            "&current=cloud_cover,cloud_cover_low,cloud_cover_mid,cloud_cover_high,pressure_msl,wind_gusts_10m," +
            "wind_direction_10m,dew_point_2m,precipitation,cape,weather_code,uv_index,visibility,freezing_level_height," +
            "soil_temperature_0cm,soil_moisture_0_to_1cm" +
            "&hourly=cloud_cover,precipitation_probability,precipitation,cape,weather_code,uv_index" +
            "&daily=uv_index_max,sunshine_duration,et0_fao_evapotranspiration" +
            "&forecast_days=1&forecast_hours=24&timezone=Asia%2FTehran"

    /** Null when the body is not a usable forecast. */
    fun parseForecast(body: String, stationId: String, nowMillis: Long): StationDetails? {
        val root = runCatching { json.parseToJsonElement(body).jsonObject }.getOrNull() ?: return null
        if (root["error"] != null) return null
        val c = root["current"] as? JsonObject ?: return null
        val h = root["hourly"] as? JsonObject
        val d = root["daily"] as? JsonObject
        val hours = (h?.get("time") as? JsonArray).orEmpty().mapIndexed { i, t ->
            DetailHour(
                time = (t as JsonPrimitive).content,
                cloudCover = h!!.num("cloud_cover", i)?.toInt(),
                precipProbability = h.num("precipitation_probability", i)?.toInt(),
                precipMm = h.num("precipitation", i),
                cape = h.num("cape", i),
                weatherCode = h.num("weather_code", i)?.toInt(),
                uvIndex = h.num("uv_index", i),
            )
        }
        return StationDetails(
            stationId = stationId,
            fetchedAtMillis = nowMillis,
            cloudCover = c.dbl("cloud_cover")?.toInt(),
            cloudLow = c.dbl("cloud_cover_low")?.toInt(),
            cloudMid = c.dbl("cloud_cover_mid")?.toInt(),
            cloudHigh = c.dbl("cloud_cover_high")?.toInt(),
            pressureHpa = c.dbl("pressure_msl"),
            gustsKmh = c.dbl("wind_gusts_10m"),
            windDirDeg = c.dbl("wind_direction_10m")?.toInt(),
            dewPointC = c.dbl("dew_point_2m"),
            precipMm = c.dbl("precipitation"),
            cape = c.dbl("cape"),
            weatherCode = c.dbl("weather_code")?.toInt(),
            uvIndex = c.dbl("uv_index"),
            visibilityM = c.dbl("visibility"),
            freezingLevelM = c.dbl("freezing_level_height"),
            soilTempC = c.dbl("soil_temperature_0cm"),
            soilMoisture = c.dbl("soil_moisture_0_to_1cm"),
            uvMaxToday = d?.num("uv_index_max", 0),
            sunshineSecondsToday = d?.num("sunshine_duration", 0),
            et0MmToday = d?.num("et0_fao_evapotranspiration", 0),
            hours = hours,
        )
    }

    /** Joins the two answers; either may be missing. Null when both failed. */
    fun combine(forecast: StationDetails?, air: AirQuality?, stationId: String, nowMillis: Long): StationDetails? = when {
        forecast != null -> forecast.copy(air = air)
        air != null -> StationDetails(stationId = stationId, fetchedAtMillis = nowMillis, air = air)
        else -> null
    }

    fun isFresh(fetchedAtMillis: Long, nowMillis: Long): Boolean = (nowMillis - fetchedAtMillis) in 0 until CACHE_TTL_MS

    /** Peak thunder risk over the coming hours, for the summary line. */
    fun peakThunder(d: StationDetails): ThunderRisk =
        (d.hours.map { ThunderRisk.of(it.cape, it.weatherCode) } + ThunderRisk.of(d.cape, d.weatherCode)).maxByOrNull { it.level }
            ?: ThunderRisk.NONE

    fun encode(d: StationDetails): String = json.encodeToString(StationDetails.serializer(), d)

    /** A cache written before 0.8.6 holds the old air-quality shape; it decodes with no index and is dropped. */
    fun decode(s: String): StationDetails? = runCatching { json.decodeFromString(StationDetails.serializer(), s) }.getOrNull()
        ?.let { d -> if (d.air != null && d.air.aqi == null) d.copy(air = null) else d }

    private fun JsonObject.num(key: String, i: Int): Double? =
        (this[key] as? JsonArray)?.let { if (i < it.size) it[i].d() else null }

    private fun JsonObject.dbl(key: String): Double? = this[key].d()

    private fun JsonElement?.d(): Double? =
        if (this == null || this is JsonNull) null else (this as? JsonPrimitive)?.doubleOrNull?.takeIf { !it.isNaN() }
}
