package ir.tehranweather.test.data

import kotlin.math.abs
import kotlin.math.max

/** 0.13.0: one station value for the national colour map (observed temperature in °C or 24-hour rain in mm). */
data class FieldSample(val station: Station, val value: Double)

/** Samples that passed quality control, and the ones set aside (out of range or a spatial outlier). */
data class CleanField(val kept: List<FieldSample>, val dropped: List<FieldSample>)

/**
 * 0.13.0: quality control for the national colour maps. Only the organisation's observations are used:
 * temperature from the last report of each station (the same sweep as the coldest/warmest screens) and
 * 24-hour precipitation (`rrr24`, the same sweep as the rain screens). No model value is ever mixed in.
 *
 * Checks, in order:
 *  1. plausible range (temperature −40…55 °C as in the organisation's web app; rain 0…500 mm, already applied when parsed);
 *  2. spatial consistency against the stations within [NEIGHBOUR_DEG] (at least [MIN_NEIGHBOURS] of them):
 *     - temperature: set aside when it differs from the neighbours' median by more than
 *       max([TEMP_ABS_LIMIT] °C, [TEMP_MAD_K] × robust spread). The wide floor keeps real mountain/valley contrasts;
 *     - rain: set aside when a station reports at least [RAIN_ISOLATED_MM] while every neighbour reports less than
 *       [RAIN_DRY_MM] (an isolated large amount among dry stations is far more likely a typing or coding error).
 * Pure logic, unit-tested.
 */
object ObservedField {
    const val NEIGHBOUR_DEG = 1.0
    const val MIN_NEIGHBOURS = 3
    const val TEMP_MIN = -40.0
    const val TEMP_MAX = 55.0
    const val TEMP_ABS_LIMIT = 12.0
    const val TEMP_MAD_K = 5.0
    const val RAIN_MAX = 500.0
    const val RAIN_ISOLATED_MM = 20.0
    const val RAIN_DRY_MM = 1.0
    private const val MID_LAT_COS = 0.833

    /** Observed temperature of every app station in the sweep that has coordinates. */
    fun temperature(result: ExtremesResult, stations: List<Station>): CleanField {
        val byId = stations.associateBy { it.id }
        val s = result.readings.mapNotNull { r ->
            val st = byId[r.stationId]?.takeIf { it.lat != null && it.lon != null } ?: return@mapNotNull null
            FieldSample(st, r.tempC)
        }.distinctBy { it.station.id }
        return cleanTemperature(s)
    }

    /** Observed 24-hour precipitation of every app station in the sweep that has coordinates. */
    fun rain24(result: RainResult, stations: List<Station>): CleanField {
        val byId = stations.associateBy { it.id }
        val s = result.readings.mapNotNull { r ->
            val st = byId[r.stationId]?.takeIf { it.lat != null && it.lon != null } ?: return@mapNotNull null
            val mm = r.mm24 ?: return@mapNotNull null
            FieldSample(st, mm)
        }.distinctBy { it.station.id }
        return cleanRain(s)
    }

    fun cleanTemperature(samples: List<FieldSample>): CleanField {
        val (ok, bad) = samples.partition { !it.value.isNaN() && it.value in TEMP_MIN..TEMP_MAX }
        val outliers = ok.filter { s ->
            val n = neighbours(s, ok)
            if (n.size < MIN_NEIGHBOURS) return@filter false
            val vs = n.map { it.value }
            val med = median(vs)
            val spread = 1.4826 * median(vs.map { abs(it - med) })
            abs(s.value - med) > max(TEMP_ABS_LIMIT, TEMP_MAD_K * spread)
        }.toSet()
        return CleanField(ok.filter { it !in outliers }, bad + outliers)
    }

    fun cleanRain(samples: List<FieldSample>): CleanField {
        val (ok, bad) = samples.partition { !it.value.isNaN() && it.value >= 0.0 && it.value <= RAIN_MAX }
        val outliers = ok.filter { s ->
            if (s.value < RAIN_ISOLATED_MM) return@filter false
            val n = neighbours(s, ok)
            n.size >= MIN_NEIGHBOURS && n.all { it.value < RAIN_DRY_MM }
        }.toSet()
        return CleanField(ok.filter { it !in outliers }, bad + outliers)
    }

    /** Other samples within [NEIGHBOUR_DEG] (east–west distance scaled by the country's mid-latitude). */
    fun neighbours(s: FieldSample, all: List<FieldSample>): List<FieldSample> {
        val la = s.station.lat ?: return emptyList()
        val lo = s.station.lon ?: return emptyList()
        val r2 = NEIGHBOUR_DEG * NEIGHBOUR_DEG
        return all.filter { o ->
            if (o.station.id == s.station.id) return@filter false
            val ola = o.station.lat ?: return@filter false
            val olo = o.station.lon ?: return@filter false
            val dx = (olo - lo) * MID_LAT_COS
            val dy = ola - la
            dx * dx + dy * dy <= r2
        }
    }

    fun median(v: List<Double>): Double {
        if (v.isEmpty()) return Double.NaN
        val s = v.sorted()
        val m = s.size / 2
        return if (s.size % 2 == 1) s[m] else (s[m - 1] + s[m]) / 2.0
    }

    /** Smooth-field input (lat, lon, value) for [NationalMap.fieldOf]. */
    fun triples(kept: List<FieldSample>): List<Triple<Double, Double, Float>> =
        kept.map { Triple(it.station.lat!!, it.station.lon!!, it.value.toFloat()) }
}
