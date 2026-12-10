package ir.tehranweather.test.data

/**
 * Builds what the home screen shows from whatever sources succeeded.
 * Current weather: IRIMO PWA JSON API first; if it has no temperature, the external model's current value (silently).
 * Forecasts from both sources are kept side by side.
 */
object SnapshotBuilder {
    fun build(
        stationId: String,
        irimoCurrent: IrimoCurrent?,
        irimoForecast: List<IrimoDay>,
        openMeteo: OpenMeteoData?,
        nowMillis: Long,
    ): WeatherSnapshot? {
        val daily = openMeteo?.daily.orEmpty()
        val omCondition = openMeteo?.weatherCode?.let(WeatherCodes::persian)
        val irimoOk = irimoCurrent?.tempC != null
        val modelOk = openMeteo != null && (openMeteo.tempC != null || daily.isNotEmpty())
        if (!irimoOk && !modelOk && irimoCurrent == null && irimoForecast.isEmpty()) return null
        val todayModel = daily.firstOrNull()
        return WeatherSnapshot(
            stationId = stationId,
            tempC = if (irimoOk) irimoCurrent!!.tempC else openMeteo?.tempC,
            feelsLikeC = (if (irimoOk) irimoCurrent!!.feelsLikeC else null) ?: openMeteo?.apparentC,
            condition = (if (irimoOk) irimoCurrent!!.condition else null) ?: omCondition ?: irimoCurrent?.condition,
            humidity = (if (irimoOk) irimoCurrent!!.humidity else null) ?: openMeteo?.humidity,
            windKmh = (if (irimoOk) irimoCurrent!!.windMs?.let { it * 3.6 } else null) ?: openMeteo?.windKmh,
            irimoForecast = irimoForecast,
            daily = daily,
            fetchedAtMillis = nowMillis,
            currentFromIrimo = irimoOk,
            todayMinC = irimoCurrent?.minC ?: irimoForecast.firstOrNull()?.minC ?: todayModel?.minC,
            todayMaxC = irimoCurrent?.maxC ?: irimoForecast.firstOrNull()?.maxC ?: todayModel?.maxC,
            visibilityM = irimoCurrent?.visibilityM,
            rainMm = irimoCurrent?.rainMm,
            observedAt = irimoCurrent?.observedAt,
            stationTitle = irimoCurrent?.stationTitle,
            windDirDeg = irimoCurrent?.windDirDeg,
            hourly = openMeteo?.hourly.orEmpty(),
            weatherCode = openMeteo?.weatherCode,
            isDay = openMeteo?.isDay,
            sunrise = openMeteo?.sunrise,
            sunset = openMeteo?.sunset,
        )
    }
}

/** Puts IRIMO and external-model days on one timeline (by Gregorian date), IRIMO dates first. */
object ForecastMerge {
    fun merge(irimo: List<IrimoDay>, model: List<DailyForecast>, today: String? = null): List<MergedDay> {
        val byDateIrimo = irimo.filter { it.date != null }.associateBy { it.date!! }
        val byDateModel = model.associateBy { it.date }
        return (byDateIrimo.keys + byDateModel.keys)
            .filter { today == null || it >= today }
            .sorted()
            .map { MergedDay(it, byDateIrimo[it], byDateModel[it]) }
    }

    /** Overall min/max over everything shown, for drawing range bars on a shared scale. */
    fun range(days: List<MergedDay>): Pair<Double, Double>? {
        val v = days.flatMap { listOfNotNull(it.irimo?.minC, it.irimo?.maxC, it.model?.minC, it.model?.maxC) }
        return if (v.isEmpty()) null else v.min() to v.max()
    }
}
