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
        model: ModelData?,
        nowMillis: Long,
    ): WeatherSnapshot? {
        val daily = model?.daily.orEmpty()
        val modelCondition = model?.weatherCode?.let(WeatherCodes::persian)
        val irimoOk = irimoCurrent?.tempC != null
        val modelOk = model != null && (model.tempC != null || daily.isNotEmpty())
        if (!irimoOk && !modelOk && irimoCurrent == null && irimoForecast.isEmpty()) return null
        val todayModel = daily.firstOrNull()
        return WeatherSnapshot(
            stationId = stationId,
            tempC = if (irimoOk) irimoCurrent!!.tempC else model?.tempC,
            feelsLikeC = (if (irimoOk) irimoCurrent!!.feelsLikeC else null) ?: model?.apparentC,
            condition = (if (irimoOk) irimoCurrent!!.condition else null) ?: modelCondition ?: irimoCurrent?.condition,
            humidity = (if (irimoOk) irimoCurrent!!.humidity else null) ?: model?.humidity,
            windKmh = (if (irimoOk) irimoCurrent!!.windMs?.let { it * 3.6 } else null) ?: model?.windKmh,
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
            hourly = model?.hourly.orEmpty(),
            weatherCode = model?.weatherCode,
            isDay = model?.isDay,
            sunrise = model?.sunrise,
            sunset = model?.sunset,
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
