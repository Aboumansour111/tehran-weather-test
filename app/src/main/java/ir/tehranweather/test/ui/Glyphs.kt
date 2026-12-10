package ir.tehranweather.test.ui

import androidx.compose.foundation.Canvas
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import ir.tehranweather.test.data.Sky

/** Minimal line glyphs drawn from paths — no clip art, no emoji. One stroke weight, one colour. */
@Composable
fun ConditionGlyph(sky: Sky, day: Boolean, modifier: Modifier, color: Color = Color.White) {
    Canvas(modifier) {
        val w = size.minDimension
        val sw = w * 0.085f
        val st = Stroke(sw, cap = StrokeCap.Round, join = StrokeJoin.Round)
        val c = Offset(size.width / 2, size.height / 2)
        fun line(x0: Float, y0: Float, x1: Float, y1: Float) =
            drawLine(color, Offset(c.x + x0 * w, c.y + y0 * w), Offset(c.x + x1 * w, c.y + y1 * w), sw, StrokeCap.Round)
        fun orb(dx: Float, dy: Float, r: Float) {
            if (day) drawCircle(color, r * w, Offset(c.x + dx * w, c.y + dy * w), style = st)
            else drawArc(color, 60f, 250f, false, Offset(c.x + (dx - r) * w, c.y + (dy - r) * w), Size(2 * r * w, 2 * r * w), style = st)
        }
        fun cloudLine(dy: Float, half: Float) {
            val p = Path().apply {
                moveTo(c.x - half * w, c.y + dy * w)
                cubicTo(c.x - half * w, c.y + (dy - 0.22f) * w, c.x - 0.05f * w, c.y + (dy - 0.3f) * w, c.x + 0.05f * w, c.y + (dy - 0.12f) * w)
                cubicTo(c.x + 0.2f * w, c.y + (dy - 0.22f) * w, c.x + half * w, c.y + (dy - 0.1f) * w, c.x + half * w, c.y + dy * w)
                close()
            }
            drawPath(p, color, style = st)
        }
        when (sky) {
            Sky.CLEAR -> { orb(0f, 0f, 0.2f); if (day) for (i in 0 until 8) { val a = Math.toRadians(i * 45.0); line((0.31 * Math.cos(a)).toFloat(), (0.31 * Math.sin(a)).toFloat(), (0.4 * Math.cos(a)).toFloat(), (0.4 * Math.sin(a)).toFloat()) } }
            Sky.PARTLY -> { orb(-0.12f, -0.14f, 0.15f); cloudLine(0.24f, 0.32f) }
            Sky.CLOUDY -> { cloudLine(0.16f, 0.36f); line(-0.26f, 0.32f, 0.26f, 0.32f) }
            Sky.FOG -> { line(-0.36f, -0.18f, 0.36f, -0.18f); line(-0.26f, 0f, 0.36f, 0f); line(-0.36f, 0.18f, 0.22f, 0.18f) }
            Sky.DUST -> for (r in 0 until 3) for (k in 0 until 4) drawCircle(color, sw * 0.55f, Offset(c.x + (-0.3f + k * 0.2f + (r % 2) * 0.1f) * w, c.y + (-0.2f + r * 0.2f) * w))
            Sky.RAIN -> { cloudLine(0.02f, 0.32f); line(-0.16f, 0.18f, -0.22f, 0.38f); line(0.02f, 0.18f, -0.04f, 0.38f); line(0.2f, 0.18f, 0.14f, 0.38f) }
            Sky.SNOW -> for (i in 0 until 3) { val a = Math.toRadians(i * 60.0 + 90); val x = (0.34 * Math.cos(a)).toFloat(); val y = (0.34 * Math.sin(a)).toFloat(); line(-x, -y, x, y) }
            Sky.STORM -> {
                cloudLine(0.0f, 0.32f)
                val p = Path().apply { moveTo(c.x + 0.06f * w, c.y + 0.1f * w); lineTo(c.x - 0.08f * w, c.y + 0.27f * w); lineTo(c.x + 0.06f * w, c.y + 0.27f * w); lineTo(c.x - 0.06f * w, c.y + 0.44f * w) }
                drawPath(p, color, style = st)
            }
        }
    }
}
