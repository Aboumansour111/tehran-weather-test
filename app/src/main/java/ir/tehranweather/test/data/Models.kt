package ir.tehranweather.test.data

import kotlinx.serialization.Serializable

@Serializable
data class IrimoDay(
    val label: String,
    val condition: String?,
    val minC: Double?,
    val maxC: Double?,
    /** Gregorian ISO date (yyyy-MM-dd). */
    val date: String? = null,
)

/** Current observation from IRIMO's PWA JSON API (weatherapi.php). */
@Serializable
data class IrimoCurrent(
    val stationTitle: String?,
    val tempC: Double?,
    val feelsLikeC: Double?,
    val condition: String?,
    val humidity: Int?,
    val windMs: Double?,
    val minC: Double?,
    val maxC: Double?,
    val visibilityM: Double?,
    val rainMm: Double?,
    val observedAt: String?,
    val windDirDeg: Int? = null,
    /** 0.14.0: [observedAt] as epoch millis (for freshness checks), null when unknown. */
    val observedAtMillis: Long? = null,
)

@Serializable
data class DailyForecast(
    val date: String,
    val maxC: Double?,
    val minC: Double?,
    val precipProbability: Int?,
    val weatherCode: Int?,
    /** Daily precipitation total in mm (model). Null in caches written before 0.5.0. */
    val precipSumMm: Double? = null,
    /** Daily snowfall total in cm (model). */
    val snowfallSumCm: Double? = null,
)

@Serializable
data class HourlyPoint(
    /** Local ISO time "2026-12-10T13:00". */
    val time: String,
    val tempC: Double?,
    val weatherCode: Int? = null,
    val precipProbability: Int? = null,
    /** Hourly precipitation in mm (model). */
    val precipMm: Double? = null,
) {
    val hour: Int get() = time.substringAfter('T').substringBefore(':').toIntOrNull() ?: 0
}

/** The model forecast for one station (MET Norway Locationforecast), already in app units and Tehran time. */
@Serializable
data class ModelData(
    val tempC: Double?,
    val humidity: Int?,
    val apparentC: Double?,
    val weatherCode: Int?,
    val windKmh: Double?,
    val daily: List<DailyForecast>,
    val hourly: List<HourlyPoint> = emptyList(),
    val isDay: Boolean? = null,
    /** "HH:mm" local, today. */
    val sunrise: String? = null,
    val sunset: String? = null,
)

/** Which forecast the user is looking at. Labels are shown verbatim in the UI. */
enum class ForecastSource(val label: String) {
    IRIMO("هواشناسی ایران"),
    MODEL("مدل اروپا"),
}

/** One day with both forecasts side by side (either may be missing). */
data class MergedDay(
    val date: String,
    val irimo: IrimoDay?,
    val model: DailyForecast?,
)

/** What the home screen shows for one station; also the per-station offline cache. */
@Serializable
data class WeatherSnapshot(
    val stationId: String,
    val tempC: Double?,
    val feelsLikeC: Double?,
    val condition: String?,
    val humidity: Int?,
    val windKmh: Double?,
    val irimoForecast: List<IrimoDay>,
    val daily: List<DailyForecast>,
    val fetchedAtMillis: Long,
    /** false = IRIMO current failed and the external model's value is shown instead. */
    val currentFromIrimo: Boolean = true,
    val todayMinC: Double? = null,
    val todayMaxC: Double? = null,
    val visibilityM: Double? = null,
    val rainMm: Double? = null,
    val observedAt: String? = null,
    val stationTitle: String? = null,
    val windDirDeg: Int? = null,
    val hourly: List<HourlyPoint> = emptyList(),
    val weatherCode: Int? = null,
    val isDay: Boolean? = null,
    val sunrise: String? = null,
    val sunset: String? = null,
)
