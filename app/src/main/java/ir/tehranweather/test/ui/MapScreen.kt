package ir.tehranweather.test.ui

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import ir.tehranweather.test.data.MapLayer
import ir.tehranweather.test.data.MapPoint
import ir.tehranweather.test.data.NationalMap
import ir.tehranweather.test.data.Station

@Composable
fun MapScreen(
    state: WeatherUiState,
    onBack: () -> Unit,
    onReload: () -> Unit,
    onLayer: (MapLayer) -> Unit,
    onSelect: (Station) -> Unit,
) {
    val p = LocalOrsi.current
    val ex = state.extremes
    val result = ex.result?.takeIf { NationalMap.hasLayers(it) }
    val layer = state.mapLayer
    val points: List<MapPoint> = remember(result, state.stations, layer) {
        if (result == null) emptyList() else NationalMap.points(result, state.stations, layer)
    }
    Box(Modifier.fillMaxSize().background(p.bg)) {
        Column(Modifier.fillMaxSize().statusBarsPadding()) {
            Row(Modifier.fillMaxWidth().padding(8.dp), verticalAlignment = Alignment.CenterVertically) {
                IconButton(onClick = onBack) { Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = null, tint = p.ink) }
                Text(UiText.MAP, color = p.ink, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold, modifier = Modifier.weight(1f), maxLines = 2)
                IconButton(onClick = onReload, enabled = !ex.loading) {
                    Icon(Icons.Filled.Refresh, contentDescription = UiText.RELOAD, tint = if (ex.loading) p.inkFaint else p.ink)
                }
            }
            LazyColumn(Modifier.fillMaxSize(), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                item(key = "layers") {
                    Row(Modifier.fillMaxWidth().padding(horizontal = 12.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        listOf(MapLayer.CLOUD to UiText.LAYER_CLOUD, MapLayer.PRECIP to UiText.LAYER_PRECIP, MapLayer.THUNDER to UiText.LAYER_THUNDER)
                            .forEach { (l, label) ->
                                FilterChip(
                                    selected = l == layer,
                                    onClick = { onLayer(l) },
                                    label = { Text(label) },
                                    colors = FilterChipDefaults.filterChipColors(
                                        labelColor = p.inkDim,
                                        selectedLabelColor = p.onPane,
                                        selectedContainerColor = p.panes[2],
                                    ),
                                )
                            }
                    }
                }
                if (ex.loading) item(key = "progress") {
                    OrsiCard(Modifier.padding(horizontal = 12.dp)) {
                        Text(UiText.EXTREMES_LOADING, color = p.ink, style = MaterialTheme.typography.bodyMedium)
                        Spacer(Modifier.height(10.dp))
                        val frac = if (ex.progressTotal > 0) (ex.progressDone.toFloat() / ex.progressTotal).coerceIn(0f, 1f) else 0f
                        LinearProgressIndicator(progress = { frac }, modifier = Modifier.fillMaxWidth().height(6.dp).clip(CircleShape), color = p.warm, trackColor = p.track)
                        Spacer(Modifier.height(6.dp))
                        Text(UiText.progress(ex.progressDone, ex.progressTotal), color = p.inkDim, style = MaterialTheme.typography.labelSmall)
                    }
                }
                if (result == null) {
                    if (!ex.loading && ex.error) item(key = "error") {
                        OrsiCard(Modifier.padding(horizontal = 12.dp)) {
                            Text(UiText.EXTREMES_ERROR, color = p.ink, style = MaterialTheme.typography.bodyLarge)
                            Spacer(Modifier.height(12.dp))
                            OutlinedButton(onClick = onReload) { Text(UiText.RETRY, color = p.ink) }
                        }
                    }
                } else {
                    if (ex.error && !ex.loading) item(key = "stale") {
                        OrsiCard(Modifier.padding(horizontal = 12.dp)) {
                            Text(UiText.EXTREMES_REFRESH_FAILED, color = p.ink, style = MaterialTheme.typography.bodyMedium)
                        }
                    }
                    item(key = "map") {
                        OrsiCard(Modifier.padding(horizontal = 12.dp), padding = 8) {
                            Text(
                                UiText.activeOn(layer, NationalMap.activeCount(points), points.size),
                                color = p.ink, style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.Bold,
                                modifier = Modifier.padding(horizontal = 6.dp),
                            )
                            Spacer(Modifier.height(8.dp))
                            DotMap(points, layer, onSelect)
                            Spacer(Modifier.height(8.dp))
                            val names = UiText.levels(layer)
                            Row(Modifier.padding(horizontal = 6.dp), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                                names.forEachIndexed { i, n -> LegendChip(layerColor(p, layer, i), n) }
                            }
                        }
                    }
                    item(key = "foot") {
                        Column(Modifier.fillMaxWidth().padding(horizontal = 20.dp, vertical = 4.dp)) {
                            Text(UpdatedLabel.of(result.fetchedAtMillis, System.currentTimeMillis()), color = p.inkDim, style = MaterialTheme.typography.labelMedium)
                            if (ex.offline) Text(UiText.OFFLINE, color = p.inkDim, style = MaterialTheme.typography.labelSmall)
                            if (result.partial) Text(UiText.checked(result.checked, result.total), color = p.inkDim, style = MaterialTheme.typography.labelSmall)
                            Text(UiText.MAP_HINT, color = p.inkFaint, style = MaterialTheme.typography.labelSmall)
                            Text(UiText.MODEL_NOTE, color = p.inkFaint, style = MaterialTheme.typography.labelSmall)
                        }
                    }
                }
                item { Spacer(Modifier.navigationBarsPadding().height(16.dp)) }
            }
        }
    }
}

/** Stations as dots at their coordinates; east is on the right whatever the layout direction. */
@Composable
private fun DotMap(points: List<MapPoint>, layer: MapLayer, onSelect: (Station) -> Unit) {
    val p = LocalOrsi.current
    val colors = remember(layer, p) { (0..3).map { layerColor(p, layer, it) } }
    Canvas(
        Modifier.fillMaxWidth()
            .aspectRatio(NationalMap.aspect)
            .clip(RoundedCornerShape(16.dp))
            .background(p.track.copy(alpha = 0.06f))
            .pointerInput(points) {
                detectTapGestures { o ->
                    NationalMap.nearest(points, o.x / size.width, o.y / size.height)?.let { onSelect(it.station) }
                }
            },
    ) {
        val r0 = 3.dp.toPx()
        points.forEach { pt ->
            val (fx, fy) = NationalMap.project(pt.station.lat!!, pt.station.lon!!)
            val c = Offset(fx * size.width, fy * size.height)
            val r = if (pt.level >= 2) r0 * 1.5f else r0
            drawCircle(colors[pt.level.coerceIn(0, 3)], radius = r, center = c)
        }
    }
}
