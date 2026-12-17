package ir.tehranweather.test.ui

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Typography
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.lerp
import ir.tehranweather.test.data.Sky
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import ir.tehranweather.test.R

/** Vazirmatn (OFL) for text, Lalezar (OFL) for display numerals and headings. */
val Vazir = FontFamily(
    Font(R.font.vazirmatn_regular, FontWeight.Normal),
    Font(R.font.vazirmatn_medium, FontWeight.Medium),
    Font(R.font.vazirmatn_bold, FontWeight.Bold),
)
val Display = FontFamily(Font(R.font.lalezar_regular, FontWeight.Normal))

object Glass {
    val fill = Color.White.copy(alpha = 0.13f)
    val fillStrong = Color.White.copy(alpha = 0.2f)
    val stroke = Color.White.copy(alpha = 0.22f)
    val textDim = Color.White.copy(alpha = 0.72f)
    val textFaint = Color.White.copy(alpha = 0.5f)
    val accent = Color(0xFFFFD27A)
    val cool = Color(0xFF8FD3FF)
    val model = Color(0xFFB7A6FF)
}

/** "اُرسی" palette: a Persian sash window of stained glass. Day = warm paper, night = deep ink. */
@Immutable
data class Orsi(
    val night: Boolean,
    val bg: Color,
    val ink: Color,
    val card: Color,
    /** Four stained-glass pane colours. */
    val panes: List<Color>,
    /** Main accent (IRIMO bars, curve line). */
    val warm: Color,
    /** Second accent (external model bars, precipitation). */
    val cool: Color,
    /** Gradient fill under the hourly curve. */
    val curveFill: Color,
) {
    val inkDim get() = ink.copy(alpha = 0.7f)
    val inkFaint get() = ink.copy(alpha = 0.5f)
    val hairline get() = ink.copy(alpha = 0.08f)
    val track get() = ink.copy(alpha = 0.12f)
    /** Text on a selected (pane[0]) pill. */
    val onPane get() = if (night) Color.White else Color(0xFF2A1E17)
    /** Walnut lattice (gereh) frame colour. */
    val wood get() = if (night) Pane.WOOD_NIGHT else Pane.WOOD

    companion object {
        // 0.10.1: the four glasses of an orosi — amber, madder red, cobalt, emerald — as light through them by day
        // and as deep glass at night (white text on night panes and dark ink on day panes both pass WCAG AA).
        private val dayPanes = listOf(Color(0xFFF0B54A), Color(0xFFD9645E), Color(0xFF5B8ED1), Color(0xFF4FA382))
        private val nightPanes = listOf(Color(0xFF2F4F86), Color(0xFF7E2A33), Color(0xFF1C5E4A), Color(0xFF7A5420))

        fun of(night: Boolean, sky: Sky = Sky.CLEAR): Orsi {
            val base = if (night) nightPanes else dayPanes
            // Weather subtly tints the glass: grey for overcast/rain, ochre for dust, cool for snow.
            val (tint, amount) = when (sky) {
                Sky.CLOUDY, Sky.FOG -> Color(0xFF8A9099) to 0.22f
                Sky.RAIN, Sky.STORM -> Color(0xFF5E7386) to 0.26f
                Sky.SNOW -> Color(0xFFDCE6EE) to 0.25f
                Sky.DUST -> Color(0xFFC79A5B) to 0.25f
                else -> Color.Transparent to 0f
            }
            val panes = if (amount == 0f) base else base.map { lerp(it, tint, amount) }
            return if (night) Orsi(
                night = true, bg = Color(0xFF15121A), ink = Color(0xFFF3EADB), card = Color(0xFF211B22),
                panes = panes, warm = Pane.RED_LIGHT, cool = Pane.COBALT_LIGHT, curveFill = Pane.AMBER_LIGHT,
            ) else Orsi(
                night = false, bg = Color(0xFFF5EFE4), ink = Color(0xFF2A1E17), card = Color(0xFFFFFCF6),
                panes = panes, warm = Pane.RED, cool = Pane.COBALT, curveFill = Pane.AMBER,
            )
        }
    }
}

val LocalOrsi = staticCompositionLocalOf { Orsi.of(night = false) }

private fun TextStyle.v() = copy(fontFamily = Vazir)

@Composable
fun WeatherTheme(orsi: Orsi = Orsi.of(night = false), content: @Composable () -> Unit) {
    val t = Typography()
    val typography = Typography(
        displayLarge = t.displayLarge.copy(fontFamily = Display),
        displayMedium = t.displayMedium.copy(fontFamily = Display),
        displaySmall = t.displaySmall.copy(fontFamily = Display),
        headlineLarge = t.headlineLarge.copy(fontFamily = Display),
        headlineMedium = t.headlineMedium.copy(fontFamily = Display),
        headlineSmall = t.headlineSmall.copy(fontFamily = Display),
        titleLarge = t.titleLarge.v(), titleMedium = t.titleMedium.v(), titleSmall = t.titleSmall.v(),
        bodyLarge = t.bodyLarge.v(), bodyMedium = t.bodyMedium.v(), bodySmall = t.bodySmall.v(),
        labelLarge = t.labelLarge.v(), labelMedium = t.labelMedium.v(), labelSmall = t.labelSmall.v(),
    )
    val scheme = if (orsi.night) darkColorScheme(
        primary = orsi.warm, background = orsi.bg, surface = orsi.card, onSurface = orsi.ink, onBackground = orsi.ink,
    ) else lightColorScheme(
        primary = orsi.warm, background = orsi.bg, surface = orsi.card, onSurface = orsi.ink, onBackground = orsi.ink,
    )
    CompositionLocalProvider(LocalOrsi provides orsi) {
        MaterialTheme(colorScheme = scheme, typography = typography, content = content)
    }
}
