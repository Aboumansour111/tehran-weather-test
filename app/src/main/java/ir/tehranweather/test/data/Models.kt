package ir.tehranweather.test.data

import kotlinx.serialization.Serializable

@Serializable
data class IrimoDay(
    val label: String,
    val condition: String?,
    val minC: Double?,
    val maxC: Double?,
    /** Gregorian ISO date (yyyy-MM-dd) when known (JSON API); null for the HTML page. */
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
)

@Serializable
data class IrimoData(
    val tempC: Double?,
    val condition: String?,
    val humidity: Int?,
    val windKmh: Double?,
    val forecast: List<IrimoDay>,
)

@Serializable
data class DailyForecast(
    val date: String,
    val maxC: Double?,
    val minC: Double?,
    val precipProbability: Int?,
    val weatherCode: Int?,
)

@Serializable
data class OpenMeteoData(
    val tempC: Double?,
    val humidity: Int?,
    val apparentC: Double?,
    val weatherCode: Int?,
    val windKmh: Double?,
    val daily: List<DailyForecast>,
)

/** IRIMO = IRIMO PWA JSON API (name kept so older caches still load), IRIMO_HTML = old station page. */
enum class Source { IRIMO, IRIMO_HTML, OPEN_METEO }

/** What the screen shows; also the cached "last successful data". */
@Serializable
data class WeatherSnapshot(
    val source: Source,
    val tempC: Double?,
    val feelsLikeC: Double?,
    val condition: String?,
    val humidity: Int?,
    val windKmh: Double?,
    val irimoForecast: List<IrimoDay>,
    val daily: List<DailyForecast>,
    val fetchedAtMillis: Long,
    val todayMinC: Double? = null,
    val todayMaxC: Double? = null,
    val visibilityM: Double? = null,
    val rainMm: Double? = null,
    val observedAt: String? = null,
    val stationTitle: String? = null,
)

/** Rows of the test-status section, in display order. */
enum class StatusKey(val title: String) {
    IRIMO_JSON_CURRENT("سازمان هواشناسی — API (وضعیت فعلی)"),
    IRIMO_JSON_FORECAST("سازمان هواشناسی — API (پیش‌بینی ۵ روزه)"),
    IRIMO_HTML("سازمان هواشناسی — صفحه HTML (irimo.ir)"),
    OPEN_METEO("Open-Meteo"),
}

/** Test status of one source: success with response time, or error with message and HTTP code. */
data class SourceStatus(
    val ok: Boolean,
    val timeMs: Long,
    val httpCode: Int?,
    val message: String?,
)

sealed class FetchResult<out T> {
    data class Ok<T>(val data: T, val status: SourceStatus) : FetchResult<T>()
    data class Fail(val status: SourceStatus) : FetchResult<Nothing>()

    val statusOf: SourceStatus
        get() = when (this) {
            is Ok -> status
            is Fail -> status
        }
}
