package ir.tehranweather.test.data

import kotlin.math.hypot

/**
 * Layers of the national map. 0.13.0: TEMP (observed temperature) and RAIN24 (observed 24-hour precipitation) are
 * continuous colour maps after quality control ([ObservedField]); the first three keep their 0..3 levels.
 */
enum class MapLayer {
    CLOUD, PRECIP, THUNDER, TEMP, RAIN24;

    /** True for the colour maps drawn from real values (°C, mm) instead of levels. */
    val continuous: Boolean get() = this == TEMP || this == RAIN24
}

/** One dot of the map: a station with its level (0 = nothing … 3 = most) on the chosen layer. */
data class MapPoint(val station: Station, val level: Int, val reading: StationTemp? = null, val value: Double? = null)

/**
 * National map drawn from the shared national sweep (IRIMO observations): each station is a dot at its coordinates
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


    /** Iran's border as lon, lat pairs (Natural Earth, simplified, public domain). */
    val BORDER: DoubleArray = doubleArrayOf(53.92, 37.2, 54.8, 37.39, 55.51, 37.96, 56.18, 37.94, 56.62, 38.12, 57.33, 38.03, 58.44, 37.52, 59.23, 37.41, 60.38, 36.53, 61.12, 36.49, 61.21, 35.65, 60.8, 34.4, 60.53, 33.68, 60.96, 33.53, 60.54, 32.98, 60.86, 32.18, 60.94, 31.55, 61.7, 31.38, 61.78, 30.74, 60.87, 29.83, 61.37, 29.3, 61.77, 28.7, 62.73, 28.26, 62.76, 27.38, 63.23, 27.22, 63.32, 26.76, 61.87, 26.24, 61.5, 25.08, 59.62, 25.38, 58.53, 25.61, 57.4, 25.74, 56.97, 26.97, 56.49, 27.14, 55.72, 26.96, 54.72, 26.48, 53.49, 26.81, 52.48, 27.58, 51.52, 27.87, 50.85, 28.81, 50.12, 30.15, 49.58, 29.99, 48.94, 30.32, 48.57, 29.93, 48.01, 30.45, 48.0, 30.99, 47.69, 30.98, 47.85, 31.71, 47.33, 32.47, 46.11, 33.02, 45.42, 33.97, 45.65, 34.75, 46.15, 35.09, 46.08, 35.68, 45.42, 35.98, 44.77, 37.17, 44.23, 37.97, 44.42, 38.28, 44.11, 39.43, 44.79, 39.71, 44.95, 39.34, 45.46, 38.87, 46.14, 38.74, 46.51, 38.77, 47.69, 39.51, 48.06, 39.58, 48.36, 39.29, 48.01, 38.79, 48.63, 38.27, 48.88, 38.32, 49.2, 37.58, 50.15, 37.37, 50.84, 36.87, 52.26, 36.7, 53.83, 36.97)

    /** Large cities drawn as labels: name, lat, lon. */
    val CITIES: List<Triple<String, Double, Double>> = listOf(
        Triple("تهران", 35.69, 51.39), Triple("مشهد", 36.30, 59.60), Triple("اصفهان", 32.65, 51.67),
        Triple("شیراز", 29.59, 52.58), Triple("تبریز", 38.08, 46.29), Triple("اهواز", 31.32, 48.67),
        Triple("کرمان", 30.28, 57.08), Triple("زاهدان", 29.50, 60.86), Triple("بندرعباس", 27.18, 56.27),
        Triple("رشت", 37.28, 49.58), Triple("کرمانشاه", 34.31, 47.07), Triple("یزد", 31.90, 54.37),
    )

    /** True when the point lies inside the border (ray casting). */
    fun inside(lat: Double, lon: Double): Boolean {
        var c = false
        val n = BORDER.size / 2
        var j = n - 1
        for (i in 0 until n) {
            val xi = BORDER[2 * i]; val yi = BORDER[2 * i + 1]
            val xj = BORDER[2 * j]; val yj = BORDER[2 * j + 1]
            if ((yi > lat) != (yj > lat) && lon < (xj - xi) * (lat - yi) / (yj - yi) + xi) c = !c
            j = i
        }
        return c
    }

    /** Continuous value 0..3 for a point, so the field shades smoothly instead of in four steps. */
    fun value(layer: MapLayer, r: StationTemp): Float? = when (layer) {
        MapLayer.CLOUD -> r.cloudCover?.let { (it / 100f * 3f).coerceIn(0f, 3f) }
        MapLayer.PRECIP -> {
            val mm = r.precipMm
            when {
                mm != null && mm > 0.0 -> when {
                    mm < 0.5 -> (1f + (mm / 0.5).toFloat() * 0.99f)
                    mm < 2.5 -> (2f + ((mm - 0.5) / 2.0).toFloat() * 0.99f)
                    else -> 3f
                }
                else -> precipLevel(mm, r.weatherCode)?.toFloat()
            }
        }
        MapLayer.THUNDER -> level(layer, r)?.toFloat()
        MapLayer.TEMP -> r.tempC.toFloat()
        MapLayer.RAIN24 -> null
    }

    /**
     * Smooth field on a [cols]×[rows] grid covering the drawing, row by row from the north-west corner.
     * Each cell inside the border is the inverse-distance-weighted mean of the stations within [radiusDeg];
     * cells outside the border or with no station nearby are NaN.
     */
    fun field(points: List<MapPoint>, layer: MapLayer, cols: Int, rows: Int, radiusDeg: Double = 1.3): FloatArray {
        val vals = points.mapNotNull { p ->
            val v = p.value?.toFloat() ?: p.reading?.let { value(layer, it) }
            v?.let { Triple(p.station.lat!!, p.station.lon!!, it) }
        }
        return fieldOf(vals, cols, rows, radiusDeg)
    }

    /** 0.13.0: the same smooth field from plain (lat, lon, value) samples. */
    fun fieldOf(vals: List<Triple<Double, Double, Float>>, cols: Int, rows: Int, radiusDeg: Double = 1.3): FloatArray {
        val out = FloatArray(cols * rows) { Float.NaN }
        val r2 = radiusDeg * radiusDeg
        for (row in 0 until rows) {
            val lat = LAT_MAX - (row + 0.5) / rows * (LAT_MAX - LAT_MIN)
            for (col in 0 until cols) {
                val lon = LON_MIN + (col + 0.5) / cols * (LON_MAX - LON_MIN)
                if (!inside(lat, lon)) continue
                var ws = 0.0; var vs = 0.0
                for ((la, lo, v) in vals) {
                    val dx = (lo - lon) * MID_LAT_COS; val dy = la - lat
                    val d2 = dx * dx + dy * dy
                    if (d2 > r2) continue
                    val w = 1.0 / (d2 + 0.01)
                    ws += w; vs += w * v
                }
                if (ws > 0) out[row * cols + col] = (vs / ws).toFloat()
            }
        }
        return out
    }

    /** 0 clear … 3 overcast. */
    fun cloudLevel(cover: Int?): Int? = when {
        cover == null -> null
        cover < 20 -> 0
        cover < 50 -> 1
        cover < 85 -> 2
        else -> 3
    }

    /** 0 dry … 3 heavy (mm observed over the last 6 hours). */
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
        MapLayer.TEMP -> 1
        MapLayer.RAIN24 -> null
    }

    /** 0.13.0: map points of a colour map (quality-controlled samples; level 1 when the value is above zero rain). */
    fun samplePoints(kept: List<FieldSample>, layer: MapLayer): List<MapPoint> = kept.map { s ->
        MapPoint(s.station, if (layer == MapLayer.RAIN24 && s.value <= 0.0) 0 else 1, null, s.value)
    }.sortedBy { it.value ?: 0.0 }

    /** True when a saved sweep predates the map fields and must be fetched again for the map. */
    fun hasLayers(result: ExtremesResult): Boolean = result.readings.any { it.cloudCover != null || it.weatherCode != null }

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

/** One province outline: its Persian name, where to put its label, and its rings as lon, lat pairs. */
class Province(val name: String, val labelLat: Double, val labelLon: Double, val rings: List<DoubleArray>)

object ProvinceShapes {
    /** Asset with one province per line: name|labelLon,labelLat|ring;ring (geoBoundaries ADM1, ODbL, simplified). */
    const val ASSET = "provinces.txt"

    fun parse(text: String): List<Province> = text.lineSequence().mapNotNull { line ->
        val parts = line.split('|')
        if (parts.size != 3) return@mapNotNull null
        val c = parts[1].split(',').mapNotNull { it.toDoubleOrNull() }
        if (c.size != 2) return@mapNotNull null
        val rings = parts[2].split(';').map { r -> r.split(',').mapNotNull { it.toDoubleOrNull() }.toDoubleArray() }
            .filter { it.size >= 6 && it.size % 2 == 0 }
        if (rings.isEmpty()) null else Province(parts[0], c[1], c[0], rings)
    }.toList()
}
