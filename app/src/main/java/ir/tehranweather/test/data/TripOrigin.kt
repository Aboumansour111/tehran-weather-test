package ir.tehranweather.test.data

import java.util.Calendar
import java.util.GregorianCalendar
import java.util.TimeZone

/**
 * 0.14.0: weather «now» at the trip origin.
 * [observed] = a live station reading (IRIMO weatherapi.php) measured at [observedAtMillis];
 * otherwise the model step for now (the fallback, as before).
 */
data class OriginNow(
    val tempC: Double?,
    val condition: String?,
    val observed: Boolean,
    val observedAtMillis: Long? = null,
    /** The station that measured it (the origin's own or the nearest one). */
    val stationId: String? = null,
)

/** Source choice for the origin's «now» (unit-tested in TripOriginTest). */
object TripOrigin {
    /** The live reading is used only when leaving now or within the next hour. */
    const val LIVE_IF_DEPART_WITHIN_MS = 3_600_000L
    /** A reading older than three hours is too old; fall back to the forecast. */
    const val MAX_AGE_MS = 3 * 3_600_000L
    /** Small clock skew allowed for a reading stamped slightly in the future. */
    const val FUTURE_SKEW_MS = 15 * 60_000L
    /** Nearest station used for a free point (e.g. «موقعیت فعلی»). */
    const val NEAREST_MAX_KM = 50.0

    private const val TEHRAN_OFFSET_MIN = 210 // +03:30, no DST since 2022

    fun wantsLive(departMillis: Long, nowMillis: Long): Boolean = departMillis - nowMillis <= LIVE_IF_DEPART_WITHIN_MS

    fun isFresh(observedAtMillis: Long?, nowMillis: Long): Boolean {
        if (observedAtMillis == null) return false
        val age = nowMillis - observedAtMillis
        return age in -FUTURE_SKEW_MS..MAX_AGE_MS
    }

    /**
     * In order: the station's live reading (temperature and condition) when wanted, present and fresh; else the same
     * station's temperature from the national snapshot ([snap], public.json) when fresh; else the model step for now;
     * null when none exists. The snapshot has no condition text, so the line then shows the temperature only.
     */
    fun pick(
        live: IrimoCurrent?,
        liveStationId: String?,
        modelNow: MetNo.Step?,
        departMillis: Long,
        nowMillis: Long,
        snap: PublicReading? = null,
    ): OriginNow? {
        val wanted = wantsLive(departMillis, nowMillis)
        if (wanted && live != null && live.tempC != null && isFresh(live.observedAtMillis, nowMillis)) {
            return OriginNow(live.tempC, live.condition, observed = true, observedAtMillis = live.observedAtMillis, stationId = liveStationId)
        }
        if (wanted && snap != null && snap.tempC != null && isFresh(snap.dataTimeMillis, nowMillis)) {
            return OriginNow(snap.tempC, null, observed = true, observedAtMillis = snap.dataTimeMillis, stationId = snap.stationId)
        }
        if (modelNow == null) return null
        val code = TripWeather.codeOf(modelNow)
        return OriginNow(modelNow.temp, code?.let { WeatherCodes.persian(it) }, observed = false)
    }

    /** The origin's own station when it is one, else the nearest station with coordinates within [maxKm]. */
    fun stationFor(origin: TripEndpoint, stations: List<Station>, maxKm: Double = NEAREST_MAX_KM): Station? {
        origin.stationId?.let { id -> stations.firstOrNull { it.id == id }?.let { return it } }
        var best: Station? = null
        var bestKm = Double.MAX_VALUE
        for (s in stations) {
            val lat = s.lat ?: continue
            val lon = s.lon ?: continue
            val km = Geo.haversineKm(origin.point, LatLon(lat, lon))
            if (km < bestKm) { bestKm = km; best = s }
        }
        return if (bestKm <= maxKm) best else null
    }

    private val ISO = Regex(
        "(\\d{4})-(\\d{1,2})-(\\d{1,2})[T\\s]+(\\d{1,2}):(\\d{2})(?::(\\d{2}))?(?:\\.\\d+)?\\s*(AM|PM)?\\s*(Z|[+-]\\d{2}:?\\d{2})?",
        RegexOption.IGNORE_CASE,
    )

    /** "2026-12-14T18:00:00+03:30" (or without an offset = Tehran time, or with AM/PM) -> epoch millis; null if unknown. */
    fun parseTimeMillis(raw: String?): Long? {
        val m = ISO.find(raw ?: return null) ?: return null
        val g = m.groupValues
        var hour = g[4].toInt()
        val ampm = g[7]
        if (ampm.equals("PM", true) && hour < 12) hour += 12
        if (ampm.equals("AM", true) && hour == 12) hour = 0
        val offsetMin = when {
            g[8].isEmpty() -> TEHRAN_OFFSET_MIN
            g[8].equals("Z", true) -> 0
            else -> {
                val s = g[8].replace(":", "")
                val sign = if (s[0] == '-') -1 else 1
                sign * (s.substring(1, 3).toInt() * 60 + s.substring(3, 5).toInt())
            }
        }
        val c = GregorianCalendar(TimeZone.getTimeZone("UTC"))
        c.clear()
        c.set(g[1].toInt(), g[2].toInt() - 1, g[3].toInt(), hour, g[5].toInt(), g[6].ifEmpty { "0" }.toInt())
        return c.timeInMillis - offsetMin * 60_000L
    }

    /** Tehran wall clock "HH:mm" (Latin digits; the UI turns them Persian). */
    fun tehranClock(millis: Long): String {
        val c = GregorianCalendar(TimeZone.getTimeZone("UTC"))
        c.timeInMillis = millis + TEHRAN_OFFSET_MIN * 60_000L
        return String.format(java.util.Locale.US, "%02d:%02d", c.get(Calendar.HOUR_OF_DAY), c.get(Calendar.MINUTE))
    }
}
