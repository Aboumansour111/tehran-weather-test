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

/**
 * 0.10.0: axis rulers of the 48-hour meteogram (unit-tested). Temperature ticks (°C) sit on the side of "now",
 * precipitation ticks (mm) on the other side; both have faint gridlines across the chart.
 */
object MeteogramAxis {
    /** A tick step that gives at most [maxTicks] intervals: 1, 2, 5, 10, 20 °C … */
    fun tempStep(lo: Double, hi: Double, maxTicks: Int = 5): Double {
        val span = (hi - lo).coerceAtLeast(1e-6)
        var mag = 1.0
        while (true) {
            for (m in doubleArrayOf(1.0, 2.0, 5.0)) {
                val step = m * mag
                if (span / step <= maxTicks) return step
            }
            mag *= 10
        }
    }

    /** Whole-step temperature ticks inside [lo, hi], ascending. */
    fun tempTicks(lo: Double, hi: Double, maxTicks: Int = 5): List<Double> {
        if (hi <= lo) return emptyList()
        val step = tempStep(lo, hi, maxTicks)
        val out = mutableListOf<Double>()
        var t = Math.ceil(lo / step - 1e-9) * step
        while (t <= hi + 1e-9) { out += if (t == -0.0) 0.0 else t; t += step }
        return out
    }

    /** The precipitation scale rounded up to a readable number (2, 4, 5, 10, 20, 25, 50 … mm), never below 2 mm. */
    fun rainScale(maxMm: Double): Double {
        val v = maxOf(maxMm, MeteogramRain.MIN_SCALE_MM)
        var mag = 1.0
        while (true) {
            for (m in doubleArrayOf(1.0, 2.0, 2.5, 4.0, 5.0)) if (m * mag >= v - 1e-9) return m * mag
            mag *= 10
        }
    }

    /** 0, half and full scale. */
    fun rainTicks(scale: Double): List<Double> = listOf(0.0, scale / 2, scale)
}
