package ir.tehranweather.test.ui

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.semantics.ProgressBarRangeInfo
import androidx.compose.ui.semantics.progressBarRangeInfo
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.LayoutDirection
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

/** 0.10.1: the lattice rule under a screen header, inset like the header itself. */
@Composable
fun HeaderLattice() = LatticeRule(Modifier.padding(horizontal = 20.dp))

/**
 * 0.10.1 loading state in the orsi idiom: a row of khatam stars in walnut. With a known [progress] the stars fill
 * with amber glass from the start of the row (RTL: from the right); without one a single star glows and moves
 * slowly along the row. With reduce-motion on nothing moves: an unknown progress shows the row half-lit, still.
 * Exposed to accessibility as a progress bar.
 */
@Composable
fun LatticeLoading(progress: Float?, modifier: Modifier = Modifier, stars: Int = 9) {
    val p = LocalOrsi.current
    val reduce = rememberReduceMotion()
    val glass = if (p.night) Pane.AMBER_LIGHT else Pane.AMBER
    val wood = p.wood.copy(alpha = if (p.night) 0.7f else 0.55f)
    val phase: Float = if (progress != null || reduce) 0f else {
        val t = rememberInfiniteTransition(label = "lattice")
        t.animateFloat(
            initialValue = 0f, targetValue = stars.toFloat(),
            animationSpec = infiniteRepeatable(tween(durationMillis = 2400, easing = LinearEasing)),
            label = "phase",
        ).value
    }
    val rtl = LocalLayoutDirection.current == LayoutDirection.Rtl
    Canvas(
        modifier.fillMaxWidth().height(18.dp).semantics {
            progressBarRangeInfo = if (progress != null) ProgressBarRangeInfo(progress, 0f..1f) else ProgressBarRangeInfo.Indeterminate
        },
    ) {
        val r = size.height / 2 - 1.dp.toPx()
        val gap = (size.width - 2 * r) / (stars - 1).coerceAtLeast(1)
        val w = 1.dp.toPx()
        val y = size.height / 2
        drawLine(wood.copy(alpha = wood.alpha * 0.6f), Offset(r, y), Offset(size.width - r, y), w)
        for (i in 0 until stars) {
            val k = if (rtl) stars - 1 - i else i // k = position along the reading direction
            val cx = r + i * gap
            val lit: Float = when {
                progress != null -> ((progress * stars) - k).coerceIn(0f, 1f)
                reduce -> if (k % 2 == 0) 0.75f else 0f
                else -> {
                    val d = kotlin.math.abs(phase - k).let { minOf(it, stars - it) }
                    (1f - d / 1.6f).coerceIn(0f, 1f)
                }
            }
            drawKhatam(Offset(cx, y), r, wood, w, if (lit > 0f) glass.copy(alpha = 0.85f * lit) else null)
        }
    }
}
