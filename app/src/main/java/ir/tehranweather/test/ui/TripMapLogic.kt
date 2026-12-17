package ir.tehranweather.test.ui

import ir.tehranweather.test.data.Geo
import ir.tehranweather.test.data.LatLon
import ir.tehranweather.test.data.TripStop
import kotlin.math.PI
import kotlin.math.hypot
import kotlin.math.ln
import kotlin.math.pow
import kotlin.math.tan

/** Pure map helpers (0.10.1): marker clustering in screen space and hazard colouring of the route. */
object TripMapLogic {
    /** Web-Mercator position in density-independent pixels at [zoom] (256 dp tiles, as osmdroid draws them scaled to dpi). */
    fun worldDp(lat: Double, lon: Double, zoom: Double): Pair<Double, Double> {
        val size = 256.0 * 2.0.pow(zoom)
        val x = (lon + 180.0) / 360.0 * size
        val la = lat.coerceIn(-85.0, 85.0) * PI / 180.0
        val y = (1.0 - ln(tan(la) + 1.0 / kotlin.math.cos(la)) / PI) / 2.0 * size
        return x to y
    }

    /**
     * Greedy clustering in route order: a stop joins the first group whose lead marker is closer than [radiusDp]
     * on screen, otherwise it starts a new group. Stops without coordinates are left out.
     */
    fun cluster(stops: List<TripStop>, zoom: Double, radiusDp: Double = 54.0): List<List<TripStop>> {
        val groups = ArrayList<Pair<Pair<Double, Double>, MutableList<TripStop>>>()
        stops.sortedBy { it.alongKm }.forEach { s ->
            val lat = s.station.lat ?: return@forEach
            val lon = s.station.lon ?: return@forEach
            val p = worldDp(lat, lon, zoom)
            val g = groups.firstOrNull { hypot(it.first.first - p.first, it.first.second - p.second) < radiusDp }
            if (g != null) g.second += s else groups += p to mutableListOf(s)
        }
        return groups.map { it.second }
    }

    /** The stop a group shows on its chip: the first one with a hazard, else the first. */
    fun lead(group: List<TripStop>): TripStop = group.firstOrNull { it.hazards.isNotEmpty() } ?: group.first()

    data class Run(val from: Int, val to: Int, val hazard: Boolean)

    /**
     * Splits the route polyline into runs that are hazardous or not at the ETA: each vertex takes the hazard state of
     * the stop nearest to it along the route (within [reachKm]). Consecutive runs share their boundary vertex.
     */
    fun hazardRuns(points: List<LatLon>, stops: List<TripStop>, reachKm: Double = 30.0): List<Run> {
        if (points.size < 2) return emptyList()
        val sorted = stops.sortedBy { it.alongKm }
        var km = 0.0
        val flags = BooleanArray(points.size)
        points.forEachIndexed { i, pt ->
            if (i > 0) km += Geo.haversineKm(points[i - 1], pt)
            val near = sorted.minByOrNull { kotlin.math.abs(it.alongKm - km) }
            flags[i] = near != null && kotlin.math.abs(near.alongKm - km) <= reachKm && near.hazards.isNotEmpty()
        }
        val runs = ArrayList<Run>()
        var start = 0
        for (i in 1 until points.size) {
            if (flags[i] != flags[i - 1]) {
                runs += Run(start, i, flags[start])
                start = i
            }
        }
        runs += Run(start, points.size - 1, flags[start])
        return runs.filter { it.to > it.from }
    }
}
