package ir.tehranweather.test.ui

import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import kotlin.math.cos
import kotlin.math.sin

/** Mafatih-inspired palette: emerald ground, gold and teal accents, bronze featured card. */
object Mf {
    val bgTop = Color(0xFF0E3B34)
    val bgBottom = Color(0xFF0A2A26)
    val bgDeep = Color(0xFF061C19)
    val card = Color(0xFF113D36)
    val cardDeep = Color(0xFF0D332D)
    val cardStroke = Color(0x33D4AF6A)
    val gold = Color(0xFFD4AF6A)
    val goldLine = Color(0xFFE8D5A8)
    val teal = Color(0xFF2BB39A)
    val bronzeA = Color(0xFF7A5A2A)
    val bronzeB = Color(0xFFB8914A)
    val ink = Color(0xFF0A2A26)
}

private fun DrawScope.star8(c: Offset, r: Float, color: Color, sw: Float) {
    for (k in 0..1) {
        val p = Path()
        for (i in 0..3) {
            val a = Math.toRadians(45.0 * k + 90.0 * i + 22.5).toFloat()
            val pt = Offset(c.x + r * cos(a), c.y + r * sin(a))
            if (i == 0) p.moveTo(pt.x, pt.y) else p.lineTo(pt.x, pt.y)
        }
        p.close()
        drawPath(p, color, style = Stroke(sw))
    }
}

private fun DrawScope.octagon(c: Offset, r: Float, color: Color, sw: Float) {
    val p = Path()
    for (i in 0..7) {
        val a = Math.toRadians(45.0 * i + 22.5).toFloat()
        val pt = Offset(c.x + r * cos(a), c.y + r * sin(a))
        if (i == 0) p.moveTo(pt.x, pt.y) else p.lineTo(pt.x, pt.y)
    }
    p.close()
    drawPath(p, color, style = Stroke(sw))
}

/** Repeating girih-style lattice: eight-point stars joined by straight runs, small stars at the joints. */
fun DrawScope.girih(tile: Float, color: Color, sw: Float = 1f) {
    val r = tile * 0.3f
    val cols = (size.width / tile).toInt() + 2
    val rows = (size.height / tile).toInt() + 2
    for (i in 0..cols) for (j in 0..rows) {
        val c = Offset(i * tile, j * tile)
        star8(c, r, color, sw)
        octagon(c, r * 0.55f, color, sw)
        drawLine(color, Offset(c.x + r, c.y), Offset(c.x + tile - r, c.y), sw)
        drawLine(color, Offset(c.x, c.y + r), Offset(c.x, c.y + tile - r), sw)
        star8(Offset(c.x + tile / 2, c.y + tile / 2), r * 0.42f, color, sw)
    }
}

/** Large faint concentric rosette (nested octagons and stars). */
fun DrawScope.rosette(c: Offset, radius: Float, color: Color, sw: Float = 1.2f) {
    var r = radius
    while (r > radius * 0.18f) {
        octagon(c, r, color, sw)
        star8(c, r * 0.92f, color, sw)
        r *= 0.72f
    }
}

fun Modifier.girihBackground(color: Color = Mf.goldLine.copy(alpha = 0.08f), tileDp: Float = 56f) =
    drawBehind { girih(tileDp * density, color, density * 0.8f) }
