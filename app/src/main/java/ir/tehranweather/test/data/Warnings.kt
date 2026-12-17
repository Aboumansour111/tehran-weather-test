package ir.tehranweather.test.data

/**
 * 0.10.0 weather-warning notifications: pure rules (unit-tested).
 * The app has no feed of official IRIMO warnings for a station, so warnings are derived from the hourly model
 * forecast of the saved station for the next [HORIZON_H] hours.
 */
enum class WarnKind(val label: String) {
    SNOW("برف"),
    FREEZING("یخبندان"),
    FOG("مه"),
    WIND("باد شدید"),
    HEAVY_RAIN("باران شدید"),
    STORM("طوفان و رعدوبرق"),
    HEAT("گرمای شدید"),
}

/** One continuous stretch of a hazard: from the start of the first step to the end of the last one. */
data class WarnWindow(val kind: WarnKind, val startMillis: Long, val endMillis: Long)

object WarningRules {
    const val HORIZON_H = 24
    /** Air temperature at or above this is extreme heat. */
    const val HEAT_C = 40.0
    private const val HOUR = 3_600_000L

    fun kindsOf(s: MetNo.Step): Set<WarnKind> {
        val out = mutableSetOf<WarnKind>()
        TripWeather.hazardsOf(s).forEach { h ->
            out += when (h) {
                TripHazard.SNOW -> WarnKind.SNOW
                TripHazard.FREEZING -> WarnKind.FREEZING
                TripHazard.FOG -> WarnKind.FOG
                TripHazard.WIND -> WarnKind.WIND
                TripHazard.HEAVY_RAIN -> WarnKind.HEAVY_RAIN
                TripHazard.THUNDER -> WarnKind.STORM
            }
        }
        if ((s.temp ?: Double.NEGATIVE_INFINITY) >= HEAT_C) out += WarnKind.HEAT
        return out
    }

    /**
     * Hazard windows in [now, now + horizonH]. Back-to-back steps with the same hazard
     * merge into one window; each step lasts until the next step starts (one hour for the last one).
     */
    fun windows(steps: List<MetNo.Step>, nowMillis: Long, horizonH: Int = HORIZON_H): List<WarnWindow> {
        if (steps.isEmpty()) return emptyList()
        val until = nowMillis + horizonH * HOUR
        val cur = MetNo.currentIndex(steps, nowMillis)
        val use = steps.drop(cur).filter { it.t <= until }
        val out = mutableListOf<WarnWindow>()
        val open = HashMap<WarnKind, WarnWindow>()
        use.forEachIndexed { i, s ->
            val end = if (i + 1 < use.size) use[i + 1].t else s.t + HOUR
            val kinds = kindsOf(s)
            for (k in WarnKind.entries) {
                val w = open[k]
                if (k in kinds) {
                    open[k] = if (w != null && s.t <= w.endMillis) w.copy(endMillis = end) else {
                        if (w != null) out += w
                        WarnWindow(k, maxOf(s.t, nowMillis), end)
                    }
                }
            }
        }
        out += open.values
        return out.sortedWith(compareBy({ it.startMillis }, { it.kind.ordinal }))
    }

    /**
     * Dedupe: a window is new unless the last notified window of the same kind (for this station) ends at or after
     * its start, i.e. it is the same stretch seen again by a later check. Returns the windows to notify.
     */
    fun toNotify(windows: List<WarnWindow>, lastNotifiedEnd: (WarnKind) -> Long?): List<WarnWindow> =
        windows.filter { w -> val last = lastNotifiedEnd(w.kind); last == null || w.startMillis > last }

    /** The end to remember per kind after a check: the furthest end seen (notified or already known). */
    fun remember(windows: List<WarnWindow>, lastNotifiedEnd: (WarnKind) -> Long?): Map<WarnKind, Long> =
        windows.groupBy { it.kind }.mapValues { (k, ws) -> maxOf(ws.maxOf { it.endMillis }, lastNotifiedEnd(k) ?: Long.MIN_VALUE) }
}
