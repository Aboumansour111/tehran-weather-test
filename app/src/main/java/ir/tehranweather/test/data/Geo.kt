package ir.tehranweather.test.data

import kotlin.math.abs
import kotlin.math.asin
import kotlin.math.ceil
import kotlin.math.cos
import kotlin.math.max
import kotlin.math.min
import kotlin.math.roundToInt
import kotlin.math.sin
import kotlin.math.sqrt

/** A point in degrees (WGS84). */
data class LatLon(val lat: Double, val lon: Double)

/** Pure geometry for "nearest station" and trip mode (unit-tested, no Android types). */
object Geo {
    const val EARTH_RADIUS_KM = 6371.0

    /** Great-circle distance in km (haversine). */
    fun haversineKm(a: LatLon, b: LatLon): Double = haversineKm(a.lat, a.lon, b.lat, b.lon)

    fun haversineKm(lat1: Double, lon1: Double, lat2: Double, lon2: Double): Double {
        val dLat = Math.toRadians(lat2 - lat1)
        val dLon = Math.toRadians(lon2 - lon1)
        val h = sin(dLat / 2).let { it * it } +
            cos(Math.toRadians(lat1)) * cos(Math.toRadians(lat2)) * sin(dLon / 2).let { it * it }
        return 2 * EARTH_RADIUS_KM * asin(sqrt(min(1.0, h)))
    }

    fun coordsOf(s: Station): LatLon? {
        val la = s.lat ?: return null
        val lo = s.lon ?: return null
        if (la.isNaN() || lo.isNaN() || (la == 0.0 && lo == 0.0)) return null
        return LatLon(la, lo)
    }

    /** The station closest to [here] (stations without coordinates are skipped), with its distance in km. */
    fun nearestStation(here: LatLon, stations: List<Station>): Pair<Station, Double>? {
        var best: Station? = null
        var bestKm = Double.MAX_VALUE
        for (s in stations) {
            val c = coordsOf(s) ?: continue
            val d = haversineKm(here, c)
            if (d < bestKm) { bestKm = d; best = s }
        }
        return best?.let { it to bestKm }
    }

    /** Decodes an encoded polyline (Google / OSRM "polyline" format, precision 5 by default). */
    fun decodePolyline(encoded: String, precision: Int = 5): List<LatLon> {
        val factor = Math.pow(10.0, precision.toDouble())
        val out = ArrayList<LatLon>()
        var i = 0
        var lat = 0L
        var lon = 0L
        while (i < encoded.length) {
            var shift = 0
            var result = 0L
            var b: Int
            do {
                if (i >= encoded.length) return out
                b = encoded[i++].code - 63
                result = result or ((b and 0x1f).toLong() shl shift)
                shift += 5
            } while (b >= 0x20)
            lat += if (result and 1L != 0L) (result shr 1).inv() else (result shr 1)
            shift = 0
            result = 0L
            do {
                if (i >= encoded.length) return out
                b = encoded[i++].code - 63
                result = result or ((b and 0x1f).toLong() shl shift)
                shift += 5
            } while (b >= 0x20)
            lon += if (result and 1L != 0L) (result shr 1).inv() else (result shr 1)
            out += LatLon(lat / factor, lon / factor)
        }
        return out
    }

    /** Where a point falls relative to a route: km off the route and km along it from the start. */
    data class Projection(val offKm: Double, val alongKm: Double)

    /**
     * Projects [p] onto the polyline [route]. Each segment is handled in a local equirectangular plane
     * (accurate to well under 1% for segments of a few km, which is what road geometry is made of).
     */
    fun project(p: LatLon, route: List<LatLon>, cumKm: DoubleArray = cumulativeKm(route)): Projection? {
        if (route.isEmpty()) return null
        if (route.size == 1) return Projection(haversineKm(p, route[0]), 0.0)
        var bestOff = Double.MAX_VALUE
        var bestAlong = 0.0
        for (i in 0 until route.size - 1) {
            val a = route[i]
            val b = route[i + 1]
            val kx = cos(Math.toRadians((a.lat + b.lat) / 2)) * KM_PER_DEG
            val ax = 0.0
            val ay = 0.0
            val bx = (b.lon - a.lon) * kx
            val by = (b.lat - a.lat) * KM_PER_DEG
            val px = (p.lon - a.lon) * kx
            val py = (p.lat - a.lat) * KM_PER_DEG
            val len2 = bx * bx + by * by
            val t = if (len2 <= 0.0) 0.0 else ((px - ax) * bx + (py - ay) * by) / len2
            val tc = t.coerceIn(0.0, 1.0)
            val dx = px - tc * bx
            val dy = py - tc * by
            val off = sqrt(dx * dx + dy * dy)
            if (off < bestOff) {
                bestOff = off
                bestAlong = cumKm[i] + tc * (cumKm[i + 1] - cumKm[i])
            }
        }
        return Projection(bestOff, bestAlong)
    }

    /** Cumulative length in km at each vertex of the polyline (first entry 0). */
    fun cumulativeKm(route: List<LatLon>): DoubleArray {
        val out = DoubleArray(route.size)
        for (i in 1 until route.size) out[i] = out[i - 1] + haversineKm(route[i - 1], route[i])
        return out
    }

    const val KM_PER_DEG = 111.195
}

/** A station that lies along a route. */
data class RouteStation(val station: Station, val alongKm: Double, val offKm: Double)

/** Pure trip-mode rules (unit-tested). */
object TripMath {
    /** Stations within this distance of the road are listed. */
    const val BUFFER_KM = 25.0
    /** Fallback when no road route is available: straight line × this factor ... */
    const val ROAD_FACTOR = 1.3
    /** ... driven at this average speed. */
    const val FALLBACK_KMH = 80.0
    /** Forecast window = trip duration × this (≈50% margin for stops and delays). */
    const val WINDOW_FACTOR = 1.5
    /** Never ask the model for more stations than this on one trip (spread evenly along the road). */
    const val MAX_STATIONS = 24

    /**
     * Stations within [bufferKm] of [route], ordered by distance from the origin along the road.
     * A quick bounding-box test skips stations that are clearly far away before the exact projection.
     */
    fun stationsAlongRoute(route: List<LatLon>, stations: List<Station>, bufferKm: Double = BUFFER_KM): List<RouteStation> {
        if (route.isEmpty()) return emptyList()
        val cum = Geo.cumulativeKm(route)
        val padLat = bufferKm / Geo.KM_PER_DEG + 0.01
        val minLat = route.minOf { it.lat } - padLat
        val maxLat = route.maxOf { it.lat } + padLat
        val padLon = bufferKm / (Geo.KM_PER_DEG * max(0.2, cos(Math.toRadians(max(abs(minLat), abs(maxLat)))))) + 0.01
        val minLon = route.minOf { it.lon } - padLon
        val maxLon = route.maxOf { it.lon } + padLon
        return stations.mapNotNull { s ->
            val c = Geo.coordsOf(s) ?: return@mapNotNull null
            if (c.lat !in minLat..maxLat || c.lon !in minLon..maxLon) return@mapNotNull null
            val pr = Geo.project(c, route, cum) ?: return@mapNotNull null
            if (pr.offKm > bufferKm) null else RouteStation(s, pr.alongKm, pr.offKm)
        }.sortedWith(compareBy({ it.alongKm }, { it.offKm }))
    }

    /**
     * Thins a long list to at most [max] stations spread along the road: the road is cut into [max] equal
     * stretches and the station closest to the road in each stretch is kept. The order stays origin → destination.
     */
    fun thin(list: List<RouteStation>, routeKm: Double, max: Int = MAX_STATIONS): List<RouteStation> {
        if (list.size <= max || max <= 0) return list
        val len = if (routeKm > 0) routeKm else (list.maxOf { it.alongKm } + 1.0)
        return list.groupBy { ((it.alongKm / len) * max).toInt().coerceIn(0, max - 1) }
            .values.map { bucket -> bucket.minBy { it.offKm } }
            .sortedBy { it.alongKm }
    }

    /** Arrival time at a point [alongKm] into a route of [routeKm] that takes [durationH] hours in total. */
    fun etaMillis(departMillis: Long, alongKm: Double, routeKm: Double, durationH: Double): Long {
        val frac = if (routeKm <= 0.0) 0.0 else (alongKm / routeKm).coerceIn(0.0, 1.0)
        return departMillis + (frac * durationH * 3_600_000.0).toLong()
    }

    /** Approximate road distance (km) and duration (h) when the router is unreachable. */
    fun fallbackEstimate(origin: LatLon, dest: LatLon): Pair<Double, Double> {
        val km = Geo.haversineKm(origin, dest) * ROAD_FACTOR
        return km to km / FALLBACK_KMH
    }

    /** Hours of forecast to look at: trip duration plus ~50% margin, rounded up, at least 1. */
    fun windowHours(durationH: Double): Int = max(1, ceil(durationH * WINDOW_FACTOR - 1e-9).toInt())

    /** Rounded minutes, for display. */
    fun minutes(durationH: Double): Int = (durationH * 60).roundToInt()
}
