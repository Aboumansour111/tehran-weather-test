package ir.tehranweather.test.data

/**
 * Builds what the screen shows from whatever sources succeeded.
 * Current weather priority: IRIMO JSON API -> IRIMO HTML page -> Open-Meteo.
 * Returns a snapshot whenever ANY source returned data, so the current-weather card is always filled.
 */
object SnapshotBuilder {
    fun build(
        irimoCurrent: IrimoCurrent?,
        irimoForecast: List<IrimoDay>,
        irimoHtml: IrimoData?,
        openMeteo: OpenMeteoData?,
        nowMillis: Long,
    ): WeatherSnapshot? {
        val forecast = irimoForecast.ifEmpty { irimoHtml?.forecast.orEmpty() }
        val daily = openMeteo?.daily.orEmpty()
        val omCondition = openMeteo?.weatherCode?.let(WeatherCodes::persian)
        return when {
            irimoCurrent?.tempC != null -> WeatherSnapshot(
                source = Source.IRIMO,
                tempC = irimoCurrent.tempC,
                feelsLikeC = irimoCurrent.feelsLikeC ?: openMeteo?.apparentC,
                condition = irimoCurrent.condition ?: irimoHtml?.condition ?: omCondition,
                humidity = irimoCurrent.humidity ?: openMeteo?.humidity,
                windKmh = irimoCurrent.windMs?.let { it * 3.6 } ?: openMeteo?.windKmh,
                irimoForecast = forecast,
                daily = daily,
                fetchedAtMillis = nowMillis,
                todayMinC = irimoCurrent.minC,
                todayMaxC = irimoCurrent.maxC,
                visibilityM = irimoCurrent.visibilityM,
                rainMm = irimoCurrent.rainMm,
                observedAt = irimoCurrent.observedAt,
                stationTitle = irimoCurrent.stationTitle,
            )
            irimoHtml?.tempC != null -> WeatherSnapshot(
                source = Source.IRIMO_HTML,
                tempC = irimoHtml.tempC,
                feelsLikeC = openMeteo?.apparentC,
                condition = irimoHtml.condition ?: omCondition,
                humidity = irimoHtml.humidity ?: openMeteo?.humidity,
                windKmh = irimoHtml.windKmh ?: openMeteo?.windKmh,
                irimoForecast = forecast,
                daily = daily,
                fetchedAtMillis = nowMillis,
            )
            openMeteo != null && (openMeteo.tempC != null || daily.isNotEmpty()) -> WeatherSnapshot(
                source = Source.OPEN_METEO,
                tempC = openMeteo.tempC,
                feelsLikeC = openMeteo.apparentC,
                condition = omCondition,
                humidity = openMeteo.humidity,
                windKmh = openMeteo.windKmh,
                irimoForecast = forecast,
                daily = daily,
                fetchedAtMillis = nowMillis,
            )
            irimoCurrent != null || forecast.isNotEmpty() -> WeatherSnapshot(
                source = Source.IRIMO,
                tempC = null,
                feelsLikeC = irimoCurrent?.feelsLikeC,
                condition = irimoCurrent?.condition,
                humidity = irimoCurrent?.humidity,
                windKmh = irimoCurrent?.windMs?.let { it * 3.6 },
                irimoForecast = forecast,
                daily = daily,
                fetchedAtMillis = nowMillis,
                observedAt = irimoCurrent?.observedAt,
                stationTitle = irimoCurrent?.stationTitle,
            )
            else -> null
        }
    }
}
