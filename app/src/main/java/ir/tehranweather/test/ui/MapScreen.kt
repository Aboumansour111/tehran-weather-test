package ir.tehranweather.test.ui

import androidx.compose.foundation.Canvas
import ir.tehranweather.test.data.CleanField
import ir.tehranweather.test.data.ObservedField
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.gestures.detectTransformGestures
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
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.FilterQuality
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.sp
import ir.tehranweather.test.data.ProvinceShapes
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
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
    // 0.13.0: colour maps of observed temperature and 24-hour rain, after quality control (ObservedField).
    val tempField = remember(result, state.stations) { result?.let { ObservedField.temperature(it, state.stations) } }
    val rainResult = state.rain.result
    val rainField = remember(rainResult, state.stations) { rainResult?.let { ObservedField.rain24(it, state.stations) } }
    val clean: CleanField? = when (layer) {
        MapLayer.TEMP -> tempField
        MapLayer.RAIN24 -> rainField
        else -> null
    }
    val points: List<MapPoint> = remember(result, state.stations, layer, clean) {
        when {
            layer.continuous -> clean?.let { NationalMap.samplePoints(it.kept, layer) } ?: emptyList()
            result == null -> emptyList()
            else -> NationalMap.points(result, state.stations, layer)
        }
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
            HeaderLattice()
            Column(Modifier.fillMaxSize(), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                run {
                    Row(Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()).padding(horizontal = 12.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        listOf(
                            MapLayer.TEMP to MapText.LAYER_TEMP, MapLayer.RAIN24 to MapText.LAYER_RAIN24,
                            MapLayer.CLOUD to UiText.LAYER_CLOUD, MapLayer.PRECIP to UiText.LAYER_PRECIP, MapLayer.THUNDER to UiText.LAYER_THUNDER,
                        )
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
                if (ex.loading) run {
                    OrsiCard(Modifier.padding(horizontal = 12.dp)) {
                        Text(UiText.EXTREMES_LOADING, color = p.ink, style = MaterialTheme.typography.bodyMedium)
                        Spacer(Modifier.height(10.dp))
                        val frac = if (ex.progressTotal > 0) (ex.progressDone.toFloat() / ex.progressTotal).coerceIn(0f, 1f) else 0f
                        LatticeLoading(progress = frac)
                        Spacer(Modifier.height(6.dp))
                        Text(UiText.progress(ex.progressDone, ex.progressTotal), color = p.inkDim, style = MaterialTheme.typography.labelSmall)
                    }
                }
                val rainMissing = layer == MapLayer.RAIN24 && rainField == null
                if (rainMissing) run {
                    OrsiCard(Modifier.padding(horizontal = 12.dp)) {
                        if (state.rain.loading || !state.rain.error) {
                            Text(MapText.RAIN_LOADING, color = p.ink, style = MaterialTheme.typography.bodyMedium)
                            Spacer(Modifier.height(10.dp))
                            LatticeLoading(progress = null)
                        } else {
                            Text(MapText.RAIN_ERROR, color = p.ink, style = MaterialTheme.typography.bodyLarge)
                            Spacer(Modifier.height(12.dp))
                            OutlinedButton(onClick = onReload) { Text(UiText.RETRY, color = p.ink) }
                        }
                    }
                } else if (result == null && layer != MapLayer.RAIN24) {
                    if (!ex.loading && ex.error) run {
                        OrsiCard(Modifier.padding(horizontal = 12.dp)) {
                            Text(UiText.EXTREMES_ERROR, color = p.ink, style = MaterialTheme.typography.bodyLarge)
                            Spacer(Modifier.height(12.dp))
                            OutlinedButton(onClick = onReload) { Text(UiText.RETRY, color = p.ink) }
                        }
                    }
                } else {
                    val failed = if (layer == MapLayer.RAIN24) state.rain.error && !state.rain.loading else ex.error && !ex.loading
                    if (failed) run {
                        OrsiCard(Modifier.padding(horizontal = 12.dp)) {
                            Text(UiText.EXTREMES_REFRESH_FAILED, color = p.ink, style = MaterialTheme.typography.bodyMedium)
                        }
                    }
                    run {
                        OrsiCard(Modifier.padding(horizontal = 12.dp), padding = 8) {
                            val headline = when {
                                layer == MapLayer.TEMP -> MapText.tempSummary(points.size, points.mapNotNull { it.value }.minOrNull(), points.mapNotNull { it.value }.maxOrNull())
                                layer == MapLayer.RAIN24 -> if (points.none { (it.value ?: 0.0) > 0.0 }) MapText.NO_RAIN24
                                    else MapText.rainSummary(points.count { (it.value ?: 0.0) > 0.0 }, points.size)
                                else -> UiText.activeOn(layer, NationalMap.activeCount(points), points.size)
                            }
                            Text(headline, color = p.ink, style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.Bold, modifier = Modifier.padding(horizontal = 6.dp))
                            if (clean != null && clean.dropped.isNotEmpty()) {
                                Text(MapText.dropped(clean.dropped.size), color = p.inkDim, style = MaterialTheme.typography.labelSmall, modifier = Modifier.padding(horizontal = 6.dp))
                            }
                            Spacer(Modifier.height(8.dp))
                            ZoomMap(points, layer, onSelect)
                            Spacer(Modifier.height(8.dp))
                            if (layer.continuous) {
                                val ink = p.ink
                                val stops = if (layer == MapLayer.TEMP) MapText.TEMP_LEGEND.map { it to MapText.tempLegend(it) }
                                    else MapText.RAIN_LEGEND.map { it to MapText.rainLegend(it) }
                                Row(Modifier.horizontalScroll(rememberScrollState()).padding(horizontal = 6.dp), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                                    stops.forEach { (v, n) -> LegendChip(Color(fieldArgb(layer, v.toFloat(), ink) or (0xFF shl 24)), n) }
                                }
                            } else {
                                val names = UiText.levels(layer)
                                Row(Modifier.padding(horizontal = 6.dp), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                                    names.forEachIndexed { i, n -> LegendChip(layerColor(p, layer, i), n) }
                                }
                            }
                        }
                    }
                    run {
                        Column(Modifier.fillMaxWidth().padding(horizontal = 20.dp, vertical = 4.dp)) {
                            val now = System.currentTimeMillis()
                            if (layer == MapLayer.RAIN24) {
                                rainResult?.let { r ->
                                    r.reportAtMillis?.let { Text(RainText.reportTime(it, now), color = p.inkDim, style = MaterialTheme.typography.labelMedium) }
                                    Text(UpdatedLabel.of(r.fetchedAtMillis, now), color = p.inkDim, style = MaterialTheme.typography.labelSmall)
                                }
                                if (state.rain.offline) Text(UiText.OFFLINE, color = p.inkDim, style = MaterialTheme.typography.labelSmall)
                            } else if (result != null) {
                                Text(UpdatedLabel.of(result.fetchedAtMillis, now), color = p.inkDim, style = MaterialTheme.typography.labelMedium)
                                if (ex.offline) Text(UiText.OFFLINE, color = p.inkDim, style = MaterialTheme.typography.labelSmall)
                                if (result.partial) Text(UiText.checked(result.checked, result.total), color = p.inkDim, style = MaterialTheme.typography.labelSmall)
                            }
                            Text(UiText.MAP_HINT, color = p.inkFaint, style = MaterialTheme.typography.labelSmall)
                            Text(
                                when (layer) {
                                    MapLayer.TEMP -> MapText.TEMP_NOTE
                                    MapLayer.RAIN24 -> MapText.RAIN24_NOTE
                                    else -> UiText.MAP_SOURCE_NOTE
                                },
                                color = p.inkFaint, style = MaterialTheme.typography.labelSmall,
                            )
                        }
                    }
                }
                Spacer(Modifier.navigationBarsPadding().height(16.dp))
            }
        }
    }
}

/** Map colour for a smooth field value 0..3, as ARGB; values near zero stay transparent. */
fun fieldArgb(layer: MapLayer, v: Float, ink: Color): Int {
    if (v.isNaN()) return 0
    if (!layer.continuous && v < 0.45f) return 0
    if (layer == MapLayer.RAIN24 && v < 0.1f) return 0
    fun lerp(a: Long, b: Long, t: Float): Int {
        val tt = t.coerceIn(0f, 1f)
        fun ch(c: Long, sh: Int) = ((c shr sh) and 0xFF).toInt()
        val r = (ch(a, 16) + (ch(b, 16) - ch(a, 16)) * tt).toInt()
        val g = (ch(a, 8) + (ch(b, 8) - ch(a, 8)) * tt).toInt()
        val bl = (ch(a, 0) + (ch(b, 0) - ch(a, 0)) * tt).toInt()
        return (r shl 16) or (g shl 8) or bl
    }
    fun ramp(stops: List<Pair<Float, Long>>): Int {
        if (v <= stops.first().first) return lerp(stops.first().second, stops.first().second, 0f)
        val k = stops.indexOfFirst { it.first >= v }
        if (k == -1) return lerp(stops.last().second, stops.last().second, 0f)
        return lerp(stops[k - 1].second, stops[k].second, (v - stops[k - 1].first) / (stops[k].first - stops[k - 1].first))
    }
    return when (layer) {
        MapLayer.CLOUD -> {
            val a = (((v - 0.45f) / 2.55f).coerceIn(0f, 1f) * 0.85f * 255).toInt().coerceAtLeast(40)
            (a shl 24) or (ink.toArgb() and 0xFFFFFF)
        }
        // 0.10.1: orsi glass ramps (lapis -> lacquer for precipitation, amber -> lacquer for thunder).
        MapLayer.PRECIP -> (0xD0 shl 24) or ramp(listOf(0.45f to 0xB9D0F0L, 1f to 0x8DB4EAL, 1.7f to 0x24508FL, 2.3f to 0xD9962BL, 3f to 0xA8323AL))
        MapLayer.THUNDER -> (0xD0 shl 24) or ramp(listOf(0.45f to 0xF2C46BL, 1.5f to 0xD9962BL, 2.3f to 0xA8323AL, 3f to 0x6E1F2AL))
        // 0.13.0: observed temperature in °C, lapis (cold) through pale paper to lacquer (hot).
        MapLayer.TEMP -> (0xC0 shl 24) or ramp(listOf(-20f to 0x1B2F57L, -10f to 0x24508FL, 0f to 0xB9D0F0L, 10f to 0xEFE2B8L, 20f to 0xD9962BL, 30f to 0xA8323AL, 40f to 0x6E1F2AL))
        // 0.13.0: observed 24-hour rain in mm, along the intensity bands (ناچیز 0–1, سبک 1–5, … سهمگین 50+).
        MapLayer.RAIN24 -> (0xC8 shl 24) or ramp(listOf(0.1f to 0xCFE0F5L, 1f to 0x8DB4EAL, 5f to 0x24508FL, 10f to 0x1F7A5CL, 25f to 0xD9962BL, 50f to 0xA8323AL, 100f to 0x6E1F2AL))
    }
}

/**
 * Zoomable national map: province outlines, a smooth model field clipped to the border, city labels,
 * and (when zoomed in) the stations themselves. Pinch or double-tap to zoom, drag to pan, tap a station to open it.
 * East is on the right whatever the layout direction.
 */
@Composable
private fun ZoomMap(points: List<MapPoint>, layer: MapLayer, onSelect: (Station) -> Unit) {
    val p = LocalOrsi.current
    val ctx = LocalContext.current
    val provinces = remember { runCatching { ProvinceShapes.parse(ctx.assets.open(ProvinceShapes.ASSET).bufferedReader().readText()) }.getOrDefault(emptyList()) }
    val cols = 220
    val rows = (cols / NationalMap.aspect).toInt()
    val ink = p.ink
    var field by remember { mutableStateOf<ImageBitmap?>(null) }
    LaunchedEffect(points, layer, ink) {
        field = withContext(Dispatchers.Default) {
            val f = NationalMap.field(points, layer, cols, rows)
            val px = IntArray(f.size) { fieldArgb(layer, f[it], ink) }
            android.graphics.Bitmap.createBitmap(px, cols, rows, android.graphics.Bitmap.Config.ARGB_8888).asImageBitmap()
        }
    }
    var scale by remember { mutableFloatStateOf(1f) }
    var offset by remember { mutableStateOf(Offset.Zero) }
    var box by remember { mutableStateOf(androidx.compose.ui.geometry.Size.Zero) }
    fun clampOffset(o: Offset, s: Float): Offset = Offset(
        o.x.coerceIn(box.width * (1 - s), 0f),
        o.y.coerceIn(box.height * (1 - s), 0f),
    )
    val density = LocalDensity.current
    val labelPaint = remember(p) {
        android.graphics.Paint(android.graphics.Paint.ANTI_ALIAS_FLAG).apply {
            textAlign = android.graphics.Paint.Align.CENTER
            color = p.ink.toArgb()
            textSize = with(density) { 11.sp.toPx() }
            isFakeBoldText = true
            setShadowLayer(4f, 0f, 0f, p.bg.toArgb())
        }
    }
    val provPaint = remember(p) {
        android.graphics.Paint(android.graphics.Paint.ANTI_ALIAS_FLAG).apply {
            textAlign = android.graphics.Paint.Align.CENTER
            color = p.ink.copy(alpha = 0.85f).toArgb()
            textSize = with(density) { 9.sp.toPx() }
            setShadowLayer(4f, 0f, 0f, p.bg.toArgb())
        }
    }
    val dotColors = remember(layer, p) { (0..3).map { layerColor(p, layer, it) } }
    Box(Modifier.fillMaxWidth()) {
        Canvas(
            Modifier.fillMaxWidth()
                .aspectRatio(NationalMap.aspect)
                .clip(RoundedCornerShape(16.dp))
                .background(p.track.copy(alpha = 0.05f))
                .onSizeChanged { box = androidx.compose.ui.geometry.Size(it.width.toFloat(), it.height.toFloat()) }
                .pointerInput(Unit) {
                    detectTransformGestures { centroid, pan, zoom, _ ->
                        val ns = (scale * zoom).coerceIn(1f, 8f)
                        val k = ns / scale
                        offset = clampOffset((offset - centroid) * k + centroid + pan, ns)
                        scale = ns
                    }
                }
                .pointerInput(points) {
                    detectTapGestures(
                        onDoubleTap = { t ->
                            val ns = if (scale < 2.5f) scale * 2.5f else 1f
                            val k = ns / scale
                            offset = clampOffset((offset - t) * k + t, ns)
                            scale = ns
                        },
                        onTap = { t ->
                            val fx = (t.x - offset.x) / scale / size.width
                            val fy = (t.y - offset.y) / scale / size.height
                            NationalMap.nearest(points, fx, fy, maxDist = 0.04f / scale)?.let { onSelect(it.station) }
                        },
                    )
                },
        ) {
            val w = size.width
            val h = size.height
            fun pt(lat: Double, lon: Double): Offset {
                val (fx, fy) = NationalMap.project(lat, lon)
                return Offset(fx * w * scale + offset.x, fy * h * scale + offset.y)
            }
            val paths = provinces.map { pr ->
                Path().apply {
                    pr.rings.forEach { r ->
                        for (i in 0 until r.size / 2) {
                            val o = pt(r[2 * i + 1], r[2 * i])
                            if (i == 0) moveTo(o.x, o.y) else lineTo(o.x, o.y)
                        }
                        close()
                    }
                }
            }
            // Land.
            paths.forEach { drawPath(it, p.track.copy(alpha = 0.10f)) }
            // Field, stretched over the whole drawing and smoothed by bilinear filtering.
            field?.let { img ->
                drawImage(
                    img,
                    dstOffset = IntOffset(offset.x.toInt(), offset.y.toInt()),
                    dstSize = IntSize((w * scale).toInt(), (h * scale).toInt()),
                    filterQuality = FilterQuality.Low,
                )
            }
            // Province lines on top so they stay readable over the colours.
            val line = (0.8.dp.toPx() * scale.coerceAtMost(2f))
            paths.forEach { drawPath(it, p.inkDim.copy(alpha = 0.55f), style = Stroke(width = line)) }
            // Stations once zoomed in.
            if (scale >= 2.2f) {
                val r = 2.5.dp.toPx()
                points.forEach { m ->
                    val c = pt(m.station.lat!!, m.station.lon!!)
                    if (c.x in 0f..w && c.y in 0f..h) {
                        drawCircle(p.bg, radius = r + 1.dp.toPx(), center = c)
                        val dot = if (layer.continuous) {
                            val argb = fieldArgb(layer, (m.value ?: 0.0).toFloat(), p.ink)
                            if (argb == 0) p.inkFaint else Color(argb or (0xFF shl 24))
                        } else if (m.level >= 1) dotColors[m.level.coerceIn(0, 3)] else p.inkFaint
                        drawCircle(dot, radius = r, center = c)
                    }
                }
            }
            val nc = drawContext.canvas.nativeCanvas
            // Province names always; city names join them once zoomed in, so the full view stays readable.
            provPaint.textSize = (if (scale < 1.8f) 9.sp else 11.sp).toPx()
            provinces.forEach { pr ->
                val c = pt(pr.labelLat, pr.labelLon)
                if (c.x in 0f..w && c.y in 0f..h) nc.drawText(if (scale < 1.8f) shortProvince(pr.name) else pr.name, c.x, c.y + provPaint.textSize / 3, provPaint)
            }
            NationalMap.CITIES.forEach { (name, lat, lon) ->
                val c = pt(lat, lon)
                if (c.x in 0f..w && c.y in 0f..h) {
                    drawCircle(p.ink, radius = 2.dp.toPx(), center = c)
                    if (scale >= 1.8f) nc.drawText(name, c.x, c.y - 5.dp.toPx(), labelPaint)
                }
            }
        }
        if (scale > 1.01f) {
            OutlinedButton(
                onClick = { scale = 1f; offset = Offset.Zero },
                modifier = Modifier.align(Alignment.TopStart).padding(8.dp),
            ) { Text(UiText.RESET_ZOOM, color = p.ink, style = MaterialTheme.typography.labelMedium) }
        }
    }
}

/** Shorter province names for the full-country view, where long names would run into their neighbours. */
fun shortProvince(name: String): String = when (name) {
    "چهارمحال و بختیاری" -> "چهارمحال"
    "کهگیلویه و بویراحمد" -> "کهگیلویه"
    "آذربایجان غربی" -> "آذ. غربی"
    "آذربایجان شرقی" -> "آذ. شرقی"
    else -> name
}
