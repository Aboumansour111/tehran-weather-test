package ir.tehranweather.test.data

import kotlin.math.hypot

/** Layers of the national cloud / precipitation / thunder map. */
enum class MapLayer { CLOUD, PRECIP, THUNDER }

/** One dot of the map: a station with its level (0 = nothing … 3 = most) on the chosen layer. */
data class MapPoint(val station: Station, val level: Int, val reading: StationTemp)

/**
 * National map drawn from the shared national sweep: each station is a dot at its coordinates
 * (no map tiles), coloured by the chosen layer. Pure logic, unit-tested.
 */
object NationalMap {
    // Iran's bounding box with a small margin.
    const val LAT_MIN = 24.8
    const val LAT_MAX = 40.0
    const val LON_MIN = 43.8
    const val LON_MAX = 63.6
    private const val MID_LAT_COS = 0.833 // cos(33.6°): keeps the country's proportions

    /** Width / height of the drawing so the country is not stretched. */
    val aspect: Float get() = (((LON_MAX - LON_MIN) * MID_LAT_COS) / (LAT_MAX - LAT_MIN)).toFloat()

    /** 0 clear … 3 overcast. */
    fun cloudLevel(cover: Int?): Int? = when {
        cover == null -> null
        cover < 20 -> 0
        cover < 50 -> 1
        cover < 85 -> 2
        else -> 3
    }

    /** 0 dry … 3 heavy (mm in the last 15 minutes / hour as the model reports it). */
    fun precipLevel(mm: Double?, weatherCode: Int?): Int? = when {
        mm == null && weatherCode == null -> null
        (mm ?: 0.0) >= 2.5 -> 3
        (mm ?: 0.0) >= 0.5 -> 2
        (mm ?: 0.0) >= 0.05 -> 1
        weatherCode != null && weatherCode in 51..99 -> 1
        else -> 0
    }

    fun level(layer: MapLayer, r: StationTemp): Int? = when (layer) {
        MapLayer.CLOUD -> cloudLevel(r.cloudCover)
        MapLayer.PRECIP -> precipLevel(r.precipMm, r.weatherCode)
        MapLayer.THUNDER -> if (r.cape == null && r.weatherCode == null) null else ThunderRisk.of(r.cape, r.weatherCode).level
    }

    /** True when a saved sweep predates the map fields and must be fetched again for the map. */
    fun hasLayers(result: ExtremesResult): Boolean = result.readings.any { it.cloudCover != null || it.cape != null }

    fun points(result: ExtremesResult, stations: List<Station>, layer: MapLayer): List<MapPoint> {
        val byId = stations.associateBy { it.id }
        return result.readings.mapNotNull { r ->
            val st = byId[r.stationId] ?: return@mapNotNull null
            if (st.lat == null || st.lon == null) return@mapNotNull null
            val lv = level(layer, r) ?: return@mapNotNull null
            MapPoint(st, lv, r)
        }.sortedBy { it.level } // strongest drawn last, on top
    }

    /** Stations at level ≥ 1 on the layer. */
    fun activeCount(points: List<MapPoint>): Int = points.count { it.level >= 1 }

    /** Station coordinates → 0..1 fractions of the drawing (x grows eastward, y grows southward). */
    fun project(lat: Double, lon: Double): Pair<Float, Float> {
        val x = ((lon - LON_MIN) / (LON_MAX - LON_MIN)).toFloat()
        val y = ((LAT_MAX - lat) / (LAT_MAX - LAT_MIN)).toFloat()
        return x to y
    }

    /** The point nearest to a tap (in 0..1 fractions), or null when none lies within [maxDist]. */
    fun nearest(points: List<MapPoint>, fx: Float, fy: Float, maxDist: Float = 0.04f): MapPoint? {
        val k = aspect
        return points.map { p ->
            val (x, y) = project(p.station.lat!!, p.station.lon!!)
            p to hypot(((x - fx) * k).toDouble(), (y - fy).toDouble())
        }.filter { it.second <= maxDist }.minByOrNull { it.second }?.first
    }
}
