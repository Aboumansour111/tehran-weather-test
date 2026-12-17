package ir.tehranweather.test.ui

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.unit.dp

/**
 * 0.10.1 gereh (lattice) motif of the orosi frame: an eight-pointed khatam star — two squares, one turned 45° —
 * used sparingly at lattice joints, under card titles and as separators. Always outlined, never filled, in walnut.
 */
fun DrawScope.drawKhatam(c: Offset, r: Float, color: Color, width: Float, fill: Color? = null) {
    val star = Path()
    for (i in 0 until 16) {
        val a = Math.PI / 8 * i - Math.PI / 2
        val rr = if (i % 2 == 0) r else r * 0.62f
        val x = c.x + (rr * Math.cos(a)).toFloat()
        val y = c.y + (rr * Math.sin(a)).toFloat()
        if (i == 0) star.moveTo(x, y) else star.lineTo(x, y)
    }
    star.close()
    if (fill != null) drawPath(star, fill)
    drawPath(star, color, style = Stroke(width))
}

/** Thin walnut rule with a khatam in the middle and two small diamonds: the separator of the identity. */
@Composable
fun LatticeRule(modifier: Modifier = Modifier, accent: Color? = null) {
    val p = LocalOrsi.current
    val wood = p.wood.copy(alpha = if (p.night) 0.55f else 0.38f)
    Canvas(modifier.fillMaxWidth().height(10.dp)) {
        val y = size.height / 2
        val cx = size.width / 2
        val r = 4.5.dp.toPx()
        val w = 1.dp.toPx()
        drawLine(wood, Offset(0f, y), Offset(cx - r * 1.8f, y), w)
        drawLine(wood, Offset(cx + r * 1.8f, y), Offset(size.width, y), w)
        drawKhatam(Offset(cx, y), r, wood, w, accent?.copy(alpha = 0.75f))
        listOf(cx - r * 3.4f, cx + r * 3.4f).forEach { x ->
            val d = Path().apply { moveTo(x, y - r * 0.6f); lineTo(x + r * 0.6f, y); lineTo(x, y + r * 0.6f); lineTo(x - r * 0.6f, y); close() }
            drawPath(d, wood)
        }
    }
}
