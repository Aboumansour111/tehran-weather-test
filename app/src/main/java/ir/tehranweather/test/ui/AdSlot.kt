package ir.tehranweather.test.ui

import androidx.compose.foundation.background
import androidx.compose.ui.graphics.Color

import android.widget.FrameLayout
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import ir.tehranweather.test.ads.AdPlacement
import ir.tehranweather.test.ads.AdsConfig

/**
 * Reserved, designed banner slot (50dp, rounded, inside the page margins).
 * Renders nothing (zero height) while [AdsConfig.ENABLED] is false.
 */
@Composable
fun AdSlot(placement: AdPlacement, modifier: Modifier = Modifier, container: Color = Color.Black.copy(alpha = 0.25f)) {
    if (!AdsConfig.ENABLED) return
    AndroidView(
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp, vertical = 8.dp)
            .clip(RoundedCornerShape(14.dp))
            .background(container)
            .height(50.dp),
        factory = { ctx -> FrameLayout(ctx).also { AdsConfig.manager.showBanner(placement, it) } },
    )
}
