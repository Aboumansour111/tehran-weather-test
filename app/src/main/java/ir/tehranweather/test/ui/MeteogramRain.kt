package ir.tehranweather.test.ui

import ir.tehranweather.test.data.HourlyPoint

/** Pure logic for the precipitation band of the 48-hour meteogram (unit-tested). */
object MeteogramRain {
    /** Amounts below this are treated as no rain. */
    const val MIN_MM = 0.05
    /** Bars at or above this get an mm label. */
    const val LABEL_MM = 1.0
    /** Scale never goes below this, so drizzle stays visibly small. */
    const val MIN_SCALE_MM = 2.0

    fun anyRain(pts: List<HourlyPoint>): Boolean = pts.any { (it.precipMm ?: 0.0) >= MIN_MM }

    fun scaleMm(pts: List<HourlyPoint>): Double =
        maxOf(pts.maxOfOrNull { it.precipMm ?: 0.0 } ?: 0.0, MIN_SCALE_MM)

    /** Bar height as a fraction 0..1 of the band; 0 means no bar. */
    fun barFraction(mm: Double?, scale: Double): Float {
        if (mm == null || mm < MIN_MM || scale <= 0.0) return 0f
        return (mm / scale).coerceIn(0.0, 1.0).toFloat()
    }

    fun showLabel(mm: Double?): Boolean = mm != null && mm >= LABEL_MM

    /** Probability shown at labelled hours only when meaningful. */
    fun showProb(p: Int?): Boolean = p != null && p >= 10
}
