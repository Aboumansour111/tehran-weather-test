package ir.tehranweather.test.data

import kotlinx.serialization.Serializable

@Serializable
data class IrimoDay(val label: String, val condition: String?, val minC: Double?, val maxC: Double?)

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

enum class Source { IRIMO, OPEN_METEO }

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
)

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
