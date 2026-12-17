package ir.tehranweather.test.ui

import androidx.compose.ui.graphics.Color

/**
 * 0.10.1 «اُرسی» identity: the four stained-glass colours of a Persian orosi window and its wooden frame.
 * Hand-tuned, slightly desaturated so they read as glass with light behind it rather than as UI primaries.
 */
object Pane {
    val RED = Color(0xFFA8323A) // لاکی: deep madder red
    val COBALT = Color(0xFF24508F) // لاجوردی: cobalt / lapis
    val EMERALD = Color(0xFF1F7A5C) // زمردی
    val AMBER = Color(0xFFD9962B) // کهربایی
    /** Light through the glass (night versions are brighter so they stay AA on dark wood). */
    val RED_LIGHT = Color(0xFFE2737A)
    val COBALT_LIGHT = Color(0xFF8DB4EA)
    val EMERALD_LIGHT = Color(0xFF6CC7A4)
    val AMBER_LIGHT = Color(0xFFF2C46B)
    /** Walnut lattice frame, day and night. */
    val WOOD = Color(0xFF5A3A24)
    val WOOD_NIGHT = Color(0xFFB08A63)
}
