package ir.tehranweather.test.ui

/**
 * Uniform Catmull-Rom spline converted to cubic Bézier segments (same maths as the approved mockup).
 * The curve passes through every point; end segments reuse the end point as their phantom neighbour.
 */
object Spline {
    /** For n points returns n-1 segments, each [c1x, c1y, c2x, c2y, x, y] starting from the previous end point. */
    fun segments(xs: FloatArray, ys: FloatArray): List<FloatArray> {
        require(xs.size == ys.size)
        val n = xs.size
        if (n < 2) return emptyList()
        return (0 until n - 1).map { i ->
            val i0 = if (i > 0) i - 1 else i
            val i3 = if (i + 2 < n) i + 2 else i + 1
            floatArrayOf(
                xs[i] + (xs[i + 1] - xs[i0]) / 6f, ys[i] + (ys[i + 1] - ys[i0]) / 6f,
                xs[i + 1] - (xs[i3] - xs[i]) / 6f, ys[i + 1] - (ys[i3] - ys[i]) / 6f,
                xs[i + 1], ys[i + 1],
            )
        }
    }
}
