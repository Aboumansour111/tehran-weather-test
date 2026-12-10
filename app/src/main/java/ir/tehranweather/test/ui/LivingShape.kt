package ir.tehranweather.test.ui

import android.graphics.RuntimeShader
import android.os.Build
import androidx.annotation.RequiresApi
import androidx.compose.foundation.Canvas
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ShaderBrush
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.lerp
import ir.tehranweather.test.data.Sky
import kotlin.math.cos
import kotlin.math.sin
import kotlin.random.Random

/** Pure mapping of weather to the shape's motion; unit-tested. */
object ShapeParams {
    /** Phase units per second: calm air barely breathes, strong wind churns. */
    fun speed(windKmh: Double?): Float = (0.08f + (windKmh ?: 6.0).toFloat() / 45f).coerceIn(0.08f, 1.6f)

    /** 0 = crisp edge (dry air) … 1 = very soft edge (saturated air). */
    fun blur(humidity: Int?): Float = (0.12f + (humidity ?: 35).coerceIn(0, 100) / 100f * 0.88f)
}

private const val BLOB_AGSL = """
uniform float2 res;
uniform float t;
uniform float blur;
uniform float4 c1;
uniform float4 c2;
uniform float4 c3;
uniform float4 bg;
float hash(float2 p) { return fract(sin(dot(p, float2(12.9898, 78.233))) * 43758.5453); }
half4 main(float2 fc) {
    float2 uv = fc / res.y;
    float ar = res.x / res.y;
    float2 p1 = float2(ar * (0.5 + 0.20 * sin(t * 0.9)), 0.48 + 0.10 * cos(t * 1.3));
    float2 p2 = float2(ar * (0.5 + 0.24 * cos(t * 0.7 + 1.7)), 0.52 + 0.12 * sin(t * 1.1 + 0.4));
    float2 p3 = float2(ar * (0.5 + 0.17 * sin(t * 1.2 + 3.1)), 0.50 + 0.14 * cos(t * 0.8 + 2.2));
    float2 d1 = uv - p1; float2 d2 = uv - p2; float2 d3 = uv - p3;
    float w1 = 1.0 / (dot(d1, d1) + 0.004);
    float w2 = 1.0 / (dot(d2, d2) + 0.004);
    float w3 = 1.0 / (dot(d3, d3) + 0.004);
    float f = 0.050 * w1 + 0.040 * w2 + 0.035 * w3;
    float soft = 0.04 + blur * 0.85;
    float edge = smoothstep(1.0 - soft, 1.0 + soft * 0.6, f);
    float3 mesh = (c1.rgb * w1 + c2.rgb * w2 + c3.rgb * w3) / (w1 + w2 + w3);
    float3 col = mix(bg.rgb, mesh, edge);
    col += (hash(fc + fract(t) * 91.0) - 0.5) * 0.045;
    return half4(half3(col), 1.0);
}
"""

/**
 * The living generative shape behind the hero numeral: a soft metaball/mesh gradient.
 * Motion speed follows wind speed, edge softness follows humidity, colours follow temperature,
 * and the condition adds texture (grain, mist, streaks). AGSL on API 33+, Canvas gradients below.
 * Reduce-motion freezes it on a single frame.
 */
@Composable
fun LivingShape(temp: Double?, windKmh: Double?, humidity: Int?, sky: Sky, modifier: Modifier = Modifier) {
    val reduce = rememberReduceMotion()
    val speed = ShapeParams.speed(windKmh)
    val blur = ShapeParams.blur(humidity)
    var phase by remember { mutableFloatStateOf(1.7f) }
    if (!reduce) {
        LaunchedEffect(speed) {
            var last = 0L
            while (true) {
                withFrameNanos { n ->
                    if (last != 0L) phase += (n - last) / 1_000_000_000f * speed
                    last = n
                }
            }
        }
    }
    val base = TempScale.color(temp)
    val c1 = lerp(base, Color.White, 0.16f)
    val c2 = TempScale.color(temp?.plus(9) ?: 27.0)
    val c3 = TempScale.color(temp?.minus(9) ?: 9.0)
    val bg = TempScale.background(temp)
    val shader = remember { if (Build.VERSION.SDK_INT >= 33) compileShader() else null }
    val grains = remember(sky) {
        val r = Random(sky.ordinal * 31 + 5)
        List(if (sky == Sky.RAIN || sky == Sky.STORM) 80 else 120) { floatArrayOf(r.nextFloat(), r.nextFloat(), r.nextFloat()) }
    }
    Canvas(modifier) {
        val drewShader = Build.VERSION.SDK_INT >= 33 && shader != null && drawShader(shader, phase, blur, c1, c2, c3, bg)
        if (!drewShader) drawFallback(phase, blur, c1, c2, c3, bg)
        drawTexture(sky, phase, grains)
    }
}

private fun compileShader(): Any? = if (Build.VERSION.SDK_INT >= 33) runCatching { RuntimeShader(BLOB_AGSL) }.getOrNull() else null

@RequiresApi(33)
private fun DrawScope.drawShader(any: Any, t: Float, blur: Float, c1: Color, c2: Color, c3: Color, bg: Color): Boolean {
    val s = any as? RuntimeShader ?: return false
    return runCatching {
        s.setFloatUniform("res", size.width, size.height)
        s.setFloatUniform("t", t)
        s.setFloatUniform("blur", blur)
        s.setFloatUniform("c1", c1.red, c1.green, c1.blue, 1f)
        s.setFloatUniform("c2", c2.red, c2.green, c2.blue, 1f)
        s.setFloatUniform("c3", c3.red, c3.green, c3.blue, 1f)
        s.setFloatUniform("bg", bg.red, bg.green, bg.blue, 1f)
        drawRect(ShaderBrush(s))
        true
    }.getOrDefault(false)
}

/** API 24–32: same three moving centres as the shader, drawn as radial gradients. */
private fun DrawScope.drawFallback(t: Float, blur: Float, c1: Color, c2: Color, c3: Color, bg: Color) {
    drawRect(bg)
    val h = size.height
    val ar = size.width / h
    val hard = ((1f - blur) * 0.7f).coerceIn(0.05f, 0.7f)
    val pts = listOf(
        Triple(ar * (0.5f + 0.20f * sin(t * 0.9f)), 0.48f + 0.10f * cos(t * 1.3f), c1),
        Triple(ar * (0.5f + 0.24f * cos(t * 0.7f + 1.7f)), 0.52f + 0.12f * sin(t * 1.1f + 0.4f), c2),
        Triple(ar * (0.5f + 0.17f * sin(t * 1.2f + 3.1f)), 0.50f + 0.14f * cos(t * 0.8f + 2.2f), c3),
    )
    pts.forEach { (x, y, c) ->
        val center = Offset(x * h, y * h)
        val r = h * 0.34f
        drawCircle(Brush.radialGradient(0f to c, hard to c.copy(alpha = 0.92f), 1f to c.copy(alpha = 0f), center = center, radius = r), r, center)
    }
}

/** Condition as texture, never as clip art. */
private fun DrawScope.drawTexture(sky: Sky, t: Float, g: List<FloatArray>) {
    val w = size.width
    val h = size.height
    when (sky) {
        Sky.RAIN, Sky.STORM -> g.forEach { p ->
            val y = ((p[1] + t * (0.5f + p[2])) % 1f) * h
            val x = p[0] * w
            drawLine(Color.White.copy(alpha = 0.10f + 0.12f * p[2]), Offset(x, y), Offset(x - h * 0.02f, y + h * 0.07f), 2.2f)
        }
        Sky.SNOW -> g.forEach { p ->
            val y = ((p[1] + t * 0.12f * (0.5f + p[2])) % 1f) * h
            drawCircle(Color.White.copy(alpha = 0.35f), 2f + 3f * p[2], Offset(p[0] * w + 10f * sin(t + p[2] * 6f), y))
        }
        Sky.FOG, Sky.CLOUDY, Sky.PARTLY -> {
            val n = if (sky == Sky.FOG) 5 else 3
            for (i in 0 until n) {
                val y = h * (0.2f + i * 0.6f / n) + 18f * sin(t * 0.6f + i)
                val a = if (sky == Sky.FOG) 0.13f else 0.07f
                drawRect(
                    Brush.verticalGradient(listOf(Color.Transparent, Color.White.copy(alpha = a), Color.Transparent), startY = y - h * 0.06f, endY = y + h * 0.06f),
                    topLeft = Offset(0f, y - h * 0.06f), size = androidx.compose.ui.geometry.Size(w, h * 0.12f),
                )
            }
        }
        Sky.DUST -> g.forEach { p ->
            drawCircle(Color(0xFFFFE2B0).copy(alpha = 0.16f), 1.5f + 2f * p[2], Offset(((p[0] + t * 0.03f * p[2]) % 1f) * w, p[1] * h))
        }
        Sky.CLEAR -> g.forEach { p -> drawCircle(Color.White.copy(alpha = 0.05f), 1.2f, Offset(p[0] * w, p[1] * h)) }
    }
}
