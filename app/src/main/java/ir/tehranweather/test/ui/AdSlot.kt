package ir.tehranweather.test.ui

import android.widget.FrameLayout
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import ir.tehranweather.test.ads.AdPlacement
import ir.tehranweather.test.ads.AdsConfig

/**
 * Designed banner slot (50dp, rounded, inside the page margins). Renders nothing while [AdsConfig.ENABLED] is false;
 * when enabled it stays at zero height until a banner is actually shown, and collapses again on failure / no-fill.
 */
@Composable
fun AdSlot(placement: AdPlacement, modifier: Modifier = Modifier) {
    if (!AdsConfig.ENABLED) return
    val context = LocalContext.current
    val container = remember { FrameLayout(context) }
    var loaded by remember { mutableStateOf(false) }
    DisposableEffect(placement, container) {
        val manager = AdsConfig.manager
        manager.showBanner(placement, container) { ok -> loaded = ok }
        onDispose { manager.destroyBanner(placement, container) }
    }
    AndroidView(
        modifier = if (loaded) {
            modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 8.dp)
                .clip(RoundedCornerShape(16.dp))
                .height(50.dp)
        } else {
            Modifier.fillMaxWidth().height(0.dp)
        },
        factory = { container },
    )
}
