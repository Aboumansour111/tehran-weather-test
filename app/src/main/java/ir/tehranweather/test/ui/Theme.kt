package ir.tehranweather.test.ui

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Typography
import androidx.compose.material3.darkColorScheme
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

private fun TextStyle.v() = copy(fontFamily = Vazir)

@Composable
fun WeatherTheme(content: @Composable () -> Unit) {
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
    MaterialTheme(
        colorScheme = darkColorScheme(
            primary = Glass.accent,
            background = Color(0xFF0B1B3A),
            surface = Color(0xFF13234A),
            onSurface = Color.White,
            onBackground = Color.White,
        ),
        typography = typography,
        content = content,
    )
}
