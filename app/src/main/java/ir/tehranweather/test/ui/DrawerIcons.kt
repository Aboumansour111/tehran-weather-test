package ir.tehranweather.test.ui

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.unit.dp

/** 0.11.0 drawer glyphs: thin hand-drawn line icons in one stroke weight, coloured by the orsi glass of their group. */
enum class DrawerGlyph { HOME, STATIONS, DETAILS, MAP, TRIP, COLD, WARM, RAIN6, RAIN24, RECORD, BELL, ABOUT, BOLT, PROVINCE, CITY_RAIN, EXTREMES }

@Composable
fun DrawerIcon(glyph: DrawerGlyph, color: Color, modifier: Modifier = Modifier) {
    Canvas(modifier.size(22.dp)) { drawGlyph(glyph, color) }
}

private fun DrawScope.drop(cx: Float, top: Float, h: Float, color: Color, st: Stroke) {
    val w = h * 0.62f
    val path = Path().apply {
        moveTo(cx, top)
        cubicTo(cx + w * 0.15f, top + h * 0.3f, cx + w / 2, top + h * 0.45f, cx + w / 2, top + h * 0.68f)
        cubicTo(cx + w / 2, top + h * 0.9f, cx + w * 0.25f, top + h, cx, top + h)
        cubicTo(cx - w * 0.25f, top + h, cx - w / 2, top + h * 0.9f, cx - w / 2, top + h * 0.68f)
        cubicTo(cx - w / 2, top + h * 0.45f, cx - w * 0.15f, top + h * 0.3f, cx, top)
        close()
    }
    drawPath(path, color, style = st)
}

private fun DrawScope.drawGlyph(g: DrawerGlyph, c: Color) {
    val s = size.minDimension
    val u = s / 24f
    val st = Stroke(width = 1.7f * u, cap = StrokeCap.Round, join = StrokeJoin.Round)
    fun line(x1: Float, y1: Float, x2: Float, y2: Float) = drawLine(c, Offset(x1 * u, y1 * u), Offset(x2 * u, y2 * u), st.width, StrokeCap.Round)
    when (g) {
        // 0.12.0: a bolt (phenomena), a province outline with a thermometer mark, a roof with a drop (city rain).
        DrawerGlyph.BOLT -> { line(14f, 3f, 7f, 13f); line(7f, 13f, 12f, 13f); line(12f, 13f, 10f, 21f); line(10f, 21f, 17f, 10f); line(17f, 10f, 12f, 10f); line(12f, 10f, 14f, 3f) }
        DrawerGlyph.PROVINCE -> { line(4f, 8f, 9f, 4f); line(9f, 4f, 16f, 6f); line(16f, 6f, 20f, 12f); line(20f, 12f, 15f, 20f); line(15f, 20f, 7f, 18f); line(7f, 18f, 4f, 8f); line(12f, 9f, 12f, 15f) }
        DrawerGlyph.CITY_RAIN -> { line(4f, 11f, 10f, 6f); line(10f, 6f, 16f, 11f); line(5f, 11f, 5f, 20f); line(5f, 20f, 15f, 20f); line(15f, 20f, 15f, 11f); drop(19.5f * u, 8f * u, 8f * u, c, st) }
        DrawerGlyph.HOME -> {
            // An orsi arch with a lattice cross: the window of the app.
            val p = Path().apply {
                moveTo(5 * u, 21 * u); lineTo(5 * u, 11 * u)
                cubicTo(5 * u, 6 * u, 9 * u, 3 * u, 12 * u, 3 * u)
                cubicTo(15 * u, 3 * u, 19 * u, 6 * u, 19 * u, 11 * u)
                lineTo(19 * u, 21 * u); close()
            }
            drawPath(p, c, style = st)
            line(12f, 4f, 12f, 21f); line(5f, 13f, 19f, 13f)
        }
        DrawerGlyph.STATIONS -> {
            val p = Path().apply {
                moveTo(12 * u, 21 * u)
                cubicTo(7 * u, 15 * u, 5 * u, 12 * u, 5 * u, 9.5f * u)
                cubicTo(5 * u, 5.5f * u, 8 * u, 3 * u, 12 * u, 3 * u)
                cubicTo(16 * u, 3 * u, 19 * u, 5.5f * u, 19 * u, 9.5f * u)
                cubicTo(19 * u, 12 * u, 17 * u, 15 * u, 12 * u, 21 * u); close()
            }
            drawPath(p, c, style = st)
            drawCircle(c, 2.6f * u, Offset(12 * u, 9.5f * u), style = st)
        }
        DrawerGlyph.DETAILS -> {
            drawRoundRect(c, Offset(4 * u, 4 * u), Size(16 * u, 16 * u), androidx.compose.ui.geometry.CornerRadius(3 * u), style = st)
            line(8f, 9f, 16f, 9f); line(8f, 12.5f, 16f, 12.5f); line(8f, 16f, 13f, 16f)
        }
        DrawerGlyph.MAP -> {
            val p = Path().apply {
                moveTo(3 * u, 6 * u); lineTo(9 * u, 4 * u); lineTo(15 * u, 6 * u); lineTo(21 * u, 4 * u)
                lineTo(21 * u, 18 * u); lineTo(15 * u, 20 * u); lineTo(9 * u, 18 * u); lineTo(3 * u, 20 * u); close()
            }
            drawPath(p, c, style = st)
            line(9f, 4f, 9f, 18f); line(15f, 6f, 15f, 20f)
        }
        DrawerGlyph.TRIP -> {
            line(8f, 21f, 10.5f, 3f); line(16f, 21f, 13.5f, 3f)
            line(12f, 6f, 12f, 8f); line(12f, 11f, 12f, 13f); line(12f, 16f, 12f, 18.5f)
        }
        DrawerGlyph.COLD, DrawerGlyph.WARM -> {
            drawRoundRect(c, Offset(10 * u, 3 * u), Size(4 * u, 12 * u), androidx.compose.ui.geometry.CornerRadius(2 * u), style = st)
            drawCircle(c, 3.6f * u, Offset(12 * u, 17.5f * u), style = st)
            val level = if (g == DrawerGlyph.COLD) 12f else 6f
            line(12f, level, 12f, 16f)
            if (g == DrawerGlyph.COLD) { line(17.5f, 5f, 17.5f, 11f); line(15f, 8f, 20f, 8f) }
            else { drawCircle(c, 1.6f * u, Offset(18.5f * u, 6 * u), style = st) }
        }
        DrawerGlyph.EXTREMES -> {
            // 0.14.0: one thermometer, half full, a snowflake cross on one side and a sun on the other (coldest and warmest).
            drawRoundRect(c, Offset(10 * u, 3 * u), Size(4 * u, 12 * u), androidx.compose.ui.geometry.CornerRadius(2 * u), style = st)
            drawCircle(c, 3.6f * u, Offset(12 * u, 17.5f * u), style = st)
            line(12f, 9f, 12f, 16f)
            line(4.5f, 5f, 4.5f, 11f); line(2f, 8f, 7f, 8f)
            drawCircle(c, 1.8f * u, Offset(19.5f * u, 8 * u), style = st)
        }
        DrawerGlyph.RAIN6 -> drop(12 * u, 3.5f * u, 17 * u, c, st)
        DrawerGlyph.RAIN24 -> { drop(9 * u, 4 * u, 14 * u, c, st); drop(16.5f * u, 9 * u, 11 * u, c, st) }
        DrawerGlyph.RECORD -> {
            // podium of three steps with a drop over the first
            drawRect(c, Offset(9 * u, 12 * u), Size(6 * u, 9 * u), style = st)
            drawRect(c, Offset(3.5f * u, 15 * u), Size(5.5f * u, 6 * u), style = st)
            drawRect(c, Offset(15 * u, 17 * u), Size(5.5f * u, 4 * u), style = st)
            drop(12 * u, 2.5f * u, 7.5f * u, c, st)
        }
        DrawerGlyph.BELL -> {
            val p = Path().apply {
                moveTo(6 * u, 17 * u); lineTo(6 * u, 11 * u)
                cubicTo(6 * u, 7 * u, 8.5f * u, 4.5f * u, 12 * u, 4.5f * u)
                cubicTo(15.5f * u, 4.5f * u, 18 * u, 7 * u, 18 * u, 11 * u)
                lineTo(18 * u, 17 * u); close()
            }
            drawPath(p, c, style = st)
            line(4.5f, 17f, 19.5f, 17f); line(10.5f, 20f, 13.5f, 20f)
        }
        DrawerGlyph.ABOUT -> {
            drawKhatam(Offset(12 * u, 12 * u), 9.5f * u, c, st.width)
            line(12f, 11f, 12f, 16f)
            drawCircle(c, 1.1f * u, Offset(12 * u, 8 * u))
        }
    }
}
