package ir.tehranweather.test.ui

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.lerp

/**
 * «دما به‌مثابه رنگ»: one continuous scale from deep indigo/ice (cold) through teal and warm sand
 * to ember/red (hot). Every screen colour is derived from it; there is no stock sky palette.
 */
object TempScale {
    private val stops: List<Pair<Double, Color>> = listOf(
        -20.0 to Color(0xFF1C1650),
        -8.0 to Color(0xFF34479E),
        0.0 to Color(0xFF7FA9DA),
        7.0 to Color(0xFF2E9C9A),
        15.0 to Color(0xFF8DB58F),
        22.0 to Color(0xFFD9BE86),
        29.0 to Color(0xFFE9934F),
        36.0 to Color(0xFFD5512E),
        44.0 to Color(0xFF9E1B2A),
    )

    private val ink = Color(0xFF0D0D12)

    /** Vivid colour of a temperature (null = mild 18°). */
    fun color(t: Double?): Color {
        val v = t ?: 18.0
        if (v <= stops.first().first) return stops.first().second
        if (v >= stops.last().first) return stops.last().second
        val i = stops.indexOfFirst { it.first > v }
        val (t0, c0) = stops[i - 1]
        val (t1, c1) = stops[i]
        return lerp(c0, c1, ((v - t0) / (t1 - t0)).toFloat())
    }

    /** Full-bleed screen background: the temperature colour pushed toward ink so white text stays legible. */
    fun background(t: Double?): Color = lerp(color(t), ink, 0.52f)

    /** Flat tile surface on top of [background]. */
    fun surface(t: Double?): Color = lerp(color(t), ink, 0.68f)

    /** Raised/selected surface. */
    fun surfaceHigh(t: Double?): Color = lerp(color(t), ink, 0.38f)

    /** Readable text colour on a filled temperature chip. */
    fun onColor(c: Color): Color = if (luminance(c) > 0.42f) Color(0xFF15131A) else Color.White

    fun luminance(c: Color): Float = 0.2126f * c.red + 0.7152f * c.green + 0.0722f * c.blue
}
