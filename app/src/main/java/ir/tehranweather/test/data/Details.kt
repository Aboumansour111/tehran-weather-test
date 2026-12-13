package ir.tehranweather.test.data

import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json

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
    /** 0.8.7: why no air quality could be shown ("HTTP 403", "timeout", "no city match"); null when [air] is set. */
    val airError: String? = null,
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

/** Details screen helpers (model values come from [MetNo.parseDetails]; air quality from [DoeAir]). */
object DetailsParser {
    const val CACHE_TTL_MS = 30L * 60 * 1000
    private val json = Json { ignoreUnknownKeys = true }

    /** Joins the two answers; either may be missing. Null when both failed. */
    fun combine(forecast: StationDetails?, air: AirQuality?, stationId: String, nowMillis: Long, airError: String? = null): StationDetails? = when {
        forecast != null -> forecast.copy(air = air, airError = if (air == null) airError else null)
        air != null -> StationDetails(stationId = stationId, fetchedAtMillis = nowMillis, air = air)
        airError != null -> StationDetails(stationId = stationId, fetchedAtMillis = nowMillis, airError = airError)
        else -> null
    }

    /** A saved details answer is reused for [CACHE_TTL_MS], but one without air quality is retried on every open. */
    fun isFresh(d: StationDetails, nowMillis: Long): Boolean = d.air != null && isFresh(d.fetchedAtMillis, nowMillis)

    fun isFresh(fetchedAtMillis: Long, nowMillis: Long): Boolean = (nowMillis - fetchedAtMillis) in 0 until CACHE_TTL_MS

    /** Peak thunder risk over the coming hours, for the summary line. */
    fun peakThunder(d: StationDetails): ThunderRisk =
        (d.hours.map { ThunderRisk.of(it.cape, it.weatherCode) } + ThunderRisk.of(d.cape, d.weatherCode)).maxByOrNull { it.level }
            ?: ThunderRisk.NONE

    fun encode(d: StationDetails): String = json.encodeToString(StationDetails.serializer(), d)

    /** A cache written before 0.8.6 holds the old air-quality shape; it decodes with no index and is dropped. */
    fun decode(s: String): StationDetails? = runCatching { json.decodeFromString(StationDetails.serializer(), s) }.getOrNull()
        ?.let { d -> if (d.air != null && d.air.aqi == null) d.copy(air = null) else d }
}
