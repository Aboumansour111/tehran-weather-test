package ir.tehranweather.test.ui

import android.provider.Settings
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.LocalContext
import ir.tehranweather.test.data.Sky
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin
import kotlin.random.Random

/** True when the user turned animations off (Developer options / accessibility "remove animations"). */
@Composable
fun rememberReduceMotion(): Boolean {
    val ctx = LocalContext.current
    return remember {
        runCatching {
            Settings.Global.getFloat(ctx.contentResolver, Settings.Global.ANIMATOR_DURATION_SCALE, 1f) == 0f
        }.getOrDefault(false)
    }
}

/** Gradient stops, top to bottom. Every palette keeps white text readable. */
fun skyPalette(sky: Sky, day: Boolean): List<Color> = if (day) when (sky) {
    Sky.CLEAR -> listOf(Color(0xFF0E5BD8), Color(0xFF2E8CF0), Color(0xFF7CC3F7))
    Sky.PARTLY -> listOf(Color(0xFF1F5FB8), Color(0xFF4A8BD6), Color(0xFF9CC2E6))
    Sky.CLOUDY -> listOf(Color(0xFF41546E), Color(0xFF6A7D96), Color(0xFF9AA8B9))
    Sky.FOG -> listOf(Color(0xFF5E6B78), Color(0xFF8C97A1), Color(0xFFB8BFC4))
    Sky.DUST -> listOf(Color(0xFF8A5A2B), Color(0xFFB98447), Color(0xFFD9B37A))
    Sky.RAIN -> listOf(Color(0xFF263547), Color(0xFF3E5468), Color(0xFF63798C))
    Sky.SNOW -> listOf(Color(0xFF52708F), Color(0xFF7E9AB5), Color(0xFFB9CBDB))
    Sky.STORM -> listOf(Color(0xFF1B1F33), Color(0xFF30344F), Color(0xFF4D4F6B))
} else when (sky) {
    Sky.CLEAR -> listOf(Color(0xFF050B24), Color(0xFF0F1D4A), Color(0xFF2A2F6B))
    Sky.PARTLY -> listOf(Color(0xFF080F2C), Color(0xFF17244F), Color(0xFF34406D))
    Sky.CLOUDY -> listOf(Color(0xFF12161F), Color(0xFF232A38), Color(0xFF3A4252))
    Sky.FOG -> listOf(Color(0xFF1B2027), Color(0xFF2E353E), Color(0xFF4A525C))
    Sky.DUST -> listOf(Color(0xFF2A1A10), Color(0xFF4A2E1A), Color(0xFF6E4A2A))
    Sky.RAIN -> listOf(Color(0xFF0B121C), Color(0xFF18222F), Color(0xFF2B3747))
    Sky.SNOW -> listOf(Color(0xFF141E2E), Color(0xFF2A3A52), Color(0xFF4B5E78))
    Sky.STORM -> listOf(Color(0xFF07070F), Color(0xFF15152A), Color(0xFF26263F))
}

private class Particle(val x: Float, val y: Float, val k: Int, val size: Float, val phase: Float)

/**
 * Full-bleed animated sky: gradient, sun glow or moon and stars, drifting clouds, rain/snow/dust particles,
 * fog bands and storm flashes. Static frame when [reduceMotion].
 */
@Composable
fun SkyBackground(sky: Sky, day: Boolean, modifier: Modifier = Modifier, celestialAlpha: Float = 1f, reduceMotion: Boolean = rememberReduceMotion()) {
    val particles = remember(sky) {
        val r = Random(sky.ordinal + 7)
        val n = when (sky) {
            Sky.RAIN -> 110; Sky.STORM -> 140; Sky.SNOW -> 90; Sky.DUST -> 70; else -> 60
        }
        List(n) { Particle(r.nextFloat(), r.nextFloat(), 1 + r.nextInt(3), 0.5f + r.nextFloat(), r.nextFloat()) }
    }
    val t: Float = if (reduceMotion) 0.35f else {
        val tr = rememberInfiniteTransition(label = "sky")
        val v by tr.animateFloat(
            initialValue = 0f, targetValue = 1f,
            animationSpec = infiniteRepeatable(tween(120_000, easing = LinearEasing), RepeatMode.Restart),
            label = "t",
        )
        v
    }
    val colors = skyPalette(sky, day)
    Canvas(modifier) {
        drawRect(Brush.verticalGradient(colors))
        val w = size.width
        val h = size.height
        // Celestial body
        val clearish = sky == Sky.CLEAR || sky == Sky.PARTLY
        if (day && (clearish || sky == Sky.DUST)) {
            // Small and high, inside the hero band only; fades as content scrolls over it.
            val c = Offset(w * 0.16f, kotlin.math.min(h * 0.075f, w * 0.17f))
            val pulse = 1f + 0.04f * sin(t * 2f * PI.toFloat() * 6f)
            val glowColor = if (sky == Sky.DUST) Color(0xFFFFC27A) else Color(0xFFFFE6A3)
            val a = celestialAlpha.coerceIn(0f, 1f)
            drawCircle(Brush.radialGradient(listOf(glowColor.copy(alpha = 0.4f * a), Color.Transparent), c, w * 0.34f * pulse), w * 0.34f * pulse, c)
            drawCircle(Brush.radialGradient(listOf(Color.White.copy(alpha = a), glowColor.copy(alpha = a)), c, w * 0.065f), w * 0.065f, c)
        } else if (!day) {
            if (clearish) {
                particles.forEach { p ->
                    val tw = 0.35f + 0.65f * (0.5f + 0.5f * sin((t * 30f + p.phase * 6f) * PI.toFloat()))
                    drawCircle(Color.White.copy(alpha = 0.7f * tw), 1.2f + p.size * 1.6f, Offset(p.x * w, p.y * h * 0.6f))
                }
            }
            val m = Offset(w * 0.16f, kotlin.math.min(h * 0.075f, w * 0.17f))
            val a = celestialAlpha.coerceIn(0f, 1f)
            drawCircle(Brush.radialGradient(listOf(Color(0x55C9D6FF).copy(alpha = 0.33f * a), Color.Transparent), m, w * 0.28f), w * 0.28f, m)
            drawCircle(Color(0xFFF1F3FF).copy(alpha = a), w * 0.055f, m)
            drawCircle(colors[0].copy(alpha = 0.9f * a), w * 0.05f, Offset(m.x + w * 0.026f, m.y - w * 0.015f))
        }
        // Clouds
        val cloudCount = when (sky) {
            Sky.CLEAR -> 1; Sky.PARTLY -> 3; Sky.CLOUDY, Sky.RAIN, Sky.SNOW -> 5; Sky.STORM -> 6; Sky.FOG -> 2; Sky.DUST -> 2
        }
        val cloudAlpha = when (sky) {
            Sky.CLEAR -> 0.10f; Sky.PARTLY -> 0.22f; Sky.STORM -> 0.30f; else -> 0.26f
        }
        for (i in 0 until cloudCount) {
            val x = ((i * 0.37f + t * 1.4f * (1 + i % 2)) % 1.4f - 0.2f) * w
            val y = h * (0.08f + 0.09f * i)
            val s = w * (0.22f + 0.05f * (i % 3))
            cloud(Offset(x, y), s, (if (day) Color.White else Color(0xFFB8C2D9)).copy(alpha = cloudAlpha))
        }
        // Weather particles
        when (sky) {
            Sky.RAIN, Sky.STORM -> particles.forEach { p ->
                val y = ((p.y + t * (40f + 40f * p.k)) % 1f) * h
                val x = ((p.x + t * 4f) % 1f) * w
                val len = 18f + 22f * p.size
                drawLine(Color.White.copy(alpha = 0.22f + 0.2f * p.size), Offset(x, y), Offset(x - len * 0.18f, y + len), 1.6f, StrokeCap.Round)
            }
            Sky.SNOW -> particles.forEach { p ->
                val y = ((p.y + t * (8f + 8f * p.k)) % 1f) * h
                val x = p.x * w + sin((t * 20f + p.phase * 6f) * PI.toFloat()) * 18f
                drawCircle(Color.White.copy(alpha = 0.55f + 0.35f * p.size / 1.5f), 2f + 3f * p.size, Offset(x, y))
            }
            Sky.DUST -> particles.forEach { p ->
                val x = ((p.x + t * (10f * p.k)) % 1f) * w
                val y = p.y * h + cos((t * 16f + p.phase * 6f) * PI.toFloat()) * 10f
                drawCircle(Color(0xFFFFE2B5).copy(alpha = 0.25f), 1.5f + 2f * p.size, Offset(x, y))
            }
            Sky.FOG -> for (i in 0 until 5) {
                val y = h * (0.35f + i * 0.13f)
                val dx = sin((t * 4f + i * 0.3f) * PI.toFloat()) * w * 0.08f
                drawRect(
                    Brush.horizontalGradient(listOf(Color.Transparent, Color.White.copy(alpha = 0.16f), Color.Transparent), startX = dx - w * 0.2f, endX = dx + w * 1.2f),
                    topLeft = Offset(0f, y), size = Size(w, h * 0.07f),
                )
            }
            else -> {}
        }
        if (sky == Sky.STORM && !reduceMotion) {
            val f = (t * 60f) % 7f
            if (f in 0f..0.12f || f in 0.2f..0.26f) drawRect(Color.White.copy(alpha = 0.18f))
        }
        // Bottom scrim so cards stay readable on any sky
        drawRect(Brush.verticalGradient(0.55f to Color.Transparent, 1f to Color.Black.copy(alpha = 0.35f)))
    }
}

private fun DrawScope.cloud(c: Offset, s: Float, color: Color) {
    fun puff(dx: Float, dy: Float, r: Float) {
        val o = Offset(c.x + dx * s, c.y + dy * s)
        drawCircle(Brush.radialGradient(listOf(color, color.copy(alpha = 0f)), o, r * s), r * s, o)
    }
    puff(0f, 0f, 0.62f)
    puff(-0.5f, 0.12f, 0.48f)
    puff(0.52f, 0.1f, 0.5f)
    puff(0.1f, -0.25f, 0.45f)
}

/** Small vector weather glyph drawn in Canvas (no icon assets). */
@Composable
fun WeatherGlyph(sky: Sky, day: Boolean, modifier: Modifier = Modifier, cloud: Color = Color.White, moonCutout: Color = Color(0xFF1B2A55)) {
    Canvas(modifier) {
        val w = size.minDimension
        val sun = Color(0xFFFFD27A)
        val cl = cloud
        fun sunAt(c: Offset, r: Float) {
            for (i in 0 until 8) {
                val a = i * PI.toFloat() / 4f
                drawLine(sun, Offset(c.x + cos(a) * r * 1.35f, c.y + sin(a) * r * 1.35f), Offset(c.x + cos(a) * r * 1.75f, c.y + sin(a) * r * 1.75f), w * 0.05f, StrokeCap.Round)
            }
            drawCircle(sun, r, c)
        }
        fun moonAt(c: Offset, r: Float) {
            drawCircle(Color(0xFFEFF2FF), r, c)
            drawCircle(moonCutout, r * 0.85f, Offset(c.x + r * 0.45f, c.y - r * 0.3f))
        }
        fun cloudAt(c: Offset, s: Float, col: Color) {
            drawCircle(col, s * 0.28f, Offset(c.x - s * 0.22f, c.y + s * 0.05f))
            drawCircle(col, s * 0.36f, Offset(c.x + s * 0.08f, c.y - s * 0.08f))
            drawCircle(col, s * 0.26f, Offset(c.x + s * 0.36f, c.y + s * 0.08f))
            drawRect(col, Offset(c.x - s * 0.22f, c.y + s * 0.05f), Size(s * 0.58f, s * 0.29f))
        }
        val center = Offset(size.width / 2, size.height / 2)
        when (sky) {
            Sky.CLEAR -> if (day) sunAt(center, w * 0.22f) else moonAt(center, w * 0.28f)
            Sky.PARTLY -> {
                if (day) sunAt(Offset(center.x - w * 0.14f, center.y - w * 0.12f), w * 0.16f) else moonAt(Offset(center.x - w * 0.14f, center.y - w * 0.14f), w * 0.18f)
                cloudAt(Offset(center.x + w * 0.02f, center.y + w * 0.06f), w * 0.62f, cl)
            }
            Sky.CLOUDY -> {
                cloudAt(Offset(center.x - w * 0.12f, center.y - w * 0.1f), w * 0.5f, cl.copy(alpha = 0.6f))
                cloudAt(Offset(center.x + w * 0.04f, center.y + w * 0.04f), w * 0.64f, cl)
            }
            Sky.FOG, Sky.DUST -> for (i in 0 until 4) {
                val y = center.y - w * 0.24f + i * w * 0.16f
                val col = if (sky == Sky.DUST) Color(0xFFFFD9A8) else cl
                drawLine(col.copy(alpha = 0.9f - i * 0.12f), Offset(center.x - w * 0.34f + (i % 2) * w * 0.08f, y), Offset(center.x + w * 0.34f, y), w * 0.07f, StrokeCap.Round)
            }
            Sky.RAIN, Sky.STORM, Sky.SNOW -> {
                cloudAt(Offset(center.x, center.y - w * 0.14f), w * 0.66f, cl)
                val baseY = center.y + w * 0.18f
                when (sky) {
                    Sky.RAIN -> for (i in -1..1) drawLine(Glass.cool, Offset(center.x + i * w * 0.18f, baseY), Offset(center.x + i * w * 0.18f - w * 0.06f, baseY + w * 0.2f), w * 0.06f, StrokeCap.Round)
                    Sky.SNOW -> for (i in -1..1) drawCircle(Glass.cool, w * 0.05f, Offset(center.x + i * w * 0.18f, baseY + (i and 1) * w * 0.08f + w * 0.06f))
                    else -> {
                        val p = androidx.compose.ui.graphics.Path().apply {
                            moveTo(center.x + w * 0.04f, baseY - w * 0.04f)
                            lineTo(center.x - w * 0.1f, baseY + w * 0.12f)
                            lineTo(center.x + w * 0.02f, baseY + w * 0.12f)
                            lineTo(center.x - w * 0.06f, baseY + w * 0.3f)
                        }
                        drawPath(p, sun, style = Stroke(w * 0.06f, cap = StrokeCap.Round))
                    }
                }
            }
        }
    }
}
