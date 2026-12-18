package ir.tehranweather.test.data

import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.doubleOrNull

/** Origin or destination of a trip: a station, or the device position («موقعیت فعلی»). */
data class TripEndpoint(val name: String, val point: LatLon, val stationId: String? = null, val isCurrentLocation: Boolean = false)

/** A road route: geometry, length and driving time. [estimated] = router unreachable, straight-line estimate. */
data class TripRoute(val points: List<LatLon>, val distanceKm: Double, val durationH: Double, val estimated: Boolean)

/** Weather hazards that matter on the road. */
enum class TripHazard(val label: String) {
    SNOW("برف"),
    FREEZING("یخبندان"),
    FOG("مه"),
    WIND("باد شدید"),
    HEAVY_RAIN("باران شدید"),
    THUNDER("رعدوبرق"),
}

/** One station along the route with "now" and "at arrival" conditions. */
data class TripStop(
    val station: Station,
    val alongKm: Double,
    val offKm: Double,
    val etaMillis: Long,
    val nowTempC: Double? = null,
    val nowCode: Int? = null,
    /** [nowTempC] is an observation (IRIMO), not the model. */
    val nowObserved: Boolean = false,
    val etaTempC: Double? = null,
    val etaCode: Int? = null,
    val etaWindKmh: Double? = null,
    val etaPrecipMm: Double? = null,
    val hazards: Set<TripHazard> = emptySet(),
    /** False when no forecast could be fetched for this station. */
    val hasForecast: Boolean = false,
)

data class TripPlan(
    val origin: TripEndpoint,
    val dest: TripEndpoint,
    val route: TripRoute,
    val departMillis: Long,
    val windowH: Int,
    val stops: List<TripStop>,
    /** 0.14.0: weather now at the origin (live station reading when fresh, else the forecast). */
    val originNow: OriginNow? = null,
) {
    val hazards: Set<TripHazard> get() = stops.flatMap { it.hazards }.toSet()
}

/** OSRM demo server (router.project-osrm.org): request URL and answer parsing. */
object Osrm {
    const val BASE = "https://router.project-osrm.org/route/v1/driving/"

    fun userAgent(versionName: String): String = "Orsi/$versionName (ir.orsi.weather)"

    /** OSRM wants lon,lat order. 5 decimals (~1 m) is plenty. */
    fun url(o: LatLon, d: LatLon): String =
        BASE + fmt(o.lon) + "," + fmt(o.lat) + ";" + fmt(d.lon) + "," + fmt(d.lat) +
            "?overview=full&geometries=polyline&alternatives=false&steps=false"

    private fun fmt(v: Double): String = String.format(java.util.Locale.US, "%.5f", v)

    private val json = Json { ignoreUnknownKeys = true }

    /** Parses a /route answer; null unless code == "Ok" with a usable first route. */
    fun parse(body: String): TripRoute? {
        val root = runCatching { json.parseToJsonElement(body) as? JsonObject }.getOrNull() ?: return null
        if ((root["code"] as? JsonPrimitive)?.content != "Ok") return null
        val r = (root["routes"] as? JsonArray)?.firstOrNull() as? JsonObject ?: return null
        val dist = (r["distance"] as? JsonPrimitive)?.doubleOrNull ?: return null
        val dur = (r["duration"] as? JsonPrimitive)?.doubleOrNull ?: return null
        val geom = (r["geometry"] as? JsonPrimitive)?.content ?: return null
        val pts = Geo.decodePolyline(geom)
        if (pts.size < 2 || dist <= 0) return null
        return TripRoute(pts, dist / 1000.0, dur / 3600.0, estimated = false)
    }

    /** Straight-line fallback (labelled «تخمینی» in the UI). */
    fun fallback(o: LatLon, d: LatLon): TripRoute {
        val (km, h) = TripMath.fallbackEstimate(o, d)
        return TripRoute(listOf(o, d), km, h, estimated = true)
    }
}

/** Hazard rules applied to model steps (unit-tested). */
object TripWeather {
    /** ≥ 40 km/h sustained wind. */
    const val STRONG_WIND_MS = 11.1
    /** ≥ 4 mm in one hour (or ≥ 10 mm in six) is heavy rain. */
    const val HEAVY_RAIN_MM_1H = 4.0
    const val HEAVY_RAIN_MM_6H = 10.0

    fun codeOf(s: MetNo.Step): Int? = MetNo.wmoOf(s.sym1 ?: s.sym6 ?: s.sym12)

    fun hazardsOf(s: MetNo.Step): Set<TripHazard> {
        val out = mutableSetOf<TripHazard>()
        val code = codeOf(s)
        if (code != null) {
            if (code in 71..77 || code == 85 || code == 86 || code == 68 || code == 69) out += TripHazard.SNOW
            if (code == 45 || code == 48) out += TripHazard.FOG
            if (code == 65 || code == 82) out += TripHazard.HEAVY_RAIN
            if (code >= 95) out += TripHazard.THUNDER
        }
        val t = s.temp
        if (t != null && t <= 0.0) out += TripHazard.FREEZING
        if ((s.windMs ?: 0.0) >= STRONG_WIND_MS) out += TripHazard.WIND
        if ((s.precip1 ?: 0.0) >= HEAVY_RAIN_MM_1H || (s.precip1 == null && (s.precip6 ?: 0.0) >= HEAVY_RAIN_MM_6H)) {
            if (code == null || code !in 71..77) out += TripHazard.HEAVY_RAIN
        }
        return out
    }

    /** The step that holds [t] (last step starting at or before it), or null when [t] is past the forecast. */
    fun stepAt(steps: List<MetNo.Step>, t: Long): MetNo.Step? {
        if (steps.isEmpty()) return null
        val last = steps.last()
        val lastLen = if (steps.size >= 2) last.t - steps[steps.size - 2].t else 3_600_000L
        if (t > last.t + lastLen) return null
        return steps[MetNo.currentIndex(steps, t)]
    }

    /** Hazards in the window [eta − 1 h, eta + marginH], so a late arrival is still covered. */
    fun hazardsAround(steps: List<MetNo.Step>, etaMillis: Long, marginH: Double): Set<TripHazard> {
        val from = etaMillis - 3_600_000L
        val to = etaMillis + (marginH.coerceAtLeast(0.0) * 3_600_000.0).toLong()
        val inside = steps.filter { it.t in from..to }.toMutableList()
        stepAt(steps, etaMillis)?.let { if (it !in inside) inside += it }
        return inside.flatMap { hazardsOf(it) }.toSet()
    }

    /** Builds the stop for one station from its model steps (null steps = no forecast). */
    fun stop(rs: RouteStation, etaMillis: Long, nowMillis: Long, marginH: Double, steps: List<MetNo.Step>?, observedNowC: Double?): TripStop {
        if (steps.isNullOrEmpty()) {
            return TripStop(rs.station, rs.alongKm, rs.offKm, etaMillis, nowTempC = observedNowC, nowObserved = observedNowC != null)
        }
        val now = stepAt(steps, nowMillis) ?: steps.first()
        val at = stepAt(steps, etaMillis)
        return TripStop(
            station = rs.station,
            alongKm = rs.alongKm,
            offKm = rs.offKm,
            etaMillis = etaMillis,
            nowTempC = observedNowC ?: now.temp,
            nowCode = codeOf(now),
            nowObserved = observedNowC != null,
            etaTempC = at?.temp,
            etaCode = at?.let { codeOf(it) },
            etaWindKmh = at?.windMs?.let { it * 3.6 },
            etaPrecipMm = at?.let { it.precip1 ?: it.precip6 },
            hazards = hazardsAround(steps, etaMillis, marginH),
            hasForecast = at != null,
        )
    }
}
