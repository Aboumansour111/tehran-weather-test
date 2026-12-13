package ir.tehranweather.test.ui

import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import ir.tehranweather.test.data.AqiBand
import ir.tehranweather.test.data.DetailHour
import ir.tehranweather.test.data.DetailsParser
import ir.tehranweather.test.data.MapLayer
import ir.tehranweather.test.data.NationalMap
import ir.tehranweather.test.data.StationDetails
import ir.tehranweather.test.data.ThunderRisk
import ir.tehranweather.test.data.UvBand
import kotlin.math.roundToInt

/** Colour of level 0..3 on a layer, in the orsi palette (used by the map and the details strips). */
fun layerColor(p: Orsi, layer: MapLayer, level: Int): Color {
    val scale = when (layer) {
        MapLayer.CLOUD -> listOf(p.ink.copy(alpha = 0.14f), p.ink.copy(alpha = 0.35f), p.ink.copy(alpha = 0.6f), p.ink.copy(alpha = 0.9f))
        MapLayer.PRECIP -> listOf(p.ink.copy(alpha = 0.14f), Color(0xFF3FB4FF), Color(0xFF2BC24A), Color(0xFFE5393B))
        MapLayer.THUNDER -> listOf(p.ink.copy(alpha = 0.14f), Color(0xFFF6E05B), Color(0xFFF39A3A), Color(0xFFB0306A))
    }
    return scale[level.coerceIn(0, 3)]
}

/** AQI band colours: the standard US-EPA bands, as the national air-quality network shows them. */
fun aqiColor(b: AqiBand?): Color = when (b) {
    AqiBand.GOOD -> Color(0xFF00E400)
    AqiBand.MODERATE -> Color(0xFFFFFF00)
    AqiBand.SENSITIVE -> Color(0xFFFF7E00)
    AqiBand.UNHEALTHY -> Color(0xFFFF0000)
    AqiBand.VERY_UNHEALTHY -> Color(0xFF8F3F97)
    AqiBand.HAZARDOUS -> Color(0xFF7E0023)
    null -> Color.Gray
}

/** Readable text on an AQI colour (dark on green and yellow). */
fun aqiInk(b: AqiBand?): Color = if (b == AqiBand.GOOD || b == AqiBand.MODERATE) Color(0xFF1B1B1B) else Color.White

@Composable
fun DetailsScreen(state: WeatherUiState, onBack: () -> Unit, onReload: () -> Unit) {
    val p = LocalOrsi.current
    val ui = state.details
    val st = state.station
    val d = ui.details?.takeIf { it.stationId == st?.id }
    Box(Modifier.fillMaxSize().background(p.bg)) {
        Column(Modifier.fillMaxSize().statusBarsPadding()) {
            Row(Modifier.fillMaxWidth().padding(8.dp), verticalAlignment = Alignment.CenterVertically) {
                IconButton(onClick = onBack) { Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = null, tint = p.ink) }
                Column(Modifier.weight(1f)) {
                    Text(UiText.DETAILS, color = p.ink, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                    if (st != null) Text(st.nameFa + " · " + st.province, color = p.inkDim, style = MaterialTheme.typography.labelMedium, maxLines = 1)
                }
                IconButton(onClick = onReload, enabled = !ui.loading) {
                    Icon(Icons.Filled.Refresh, contentDescription = UiText.RELOAD, tint = if (ui.loading) p.inkFaint else p.ink)
                }
            }
            LazyColumn(Modifier.fillMaxSize(), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                if (st != null && (st.lat == null || st.lon == null)) {
                    item { Notice(UiText.NO_COORDS, null) }
                } else {
                    if (ui.loading) item(key = "loading") {
                        OrsiCard(Modifier.padding(horizontal = 12.dp)) {
                            Text(UiText.DETAILS_LOADING, color = p.ink, style = MaterialTheme.typography.bodyMedium)
                            Spacer(Modifier.height(10.dp))
                            LinearProgressIndicator(Modifier.fillMaxWidth().height(6.dp).clip(CircleShape), color = p.warm, trackColor = p.track)
                        }
                    }
                    if (d == null) {
                        if (ui.error && !ui.loading) item(key = "error") { Notice(UiText.DETAILS_ERROR, onReload) }
                    } else {
                        if (ui.error && !ui.loading) item(key = "stale") { Notice(UiText.EXTREMES_REFRESH_FAILED, onReload) }
                        item(key = "sky") { SkyCard(d) }
                        if (d.hours.isNotEmpty()) item(key = "strip") { HoursCard(d.hours) }
                        item(key = "air") { AirCard(d.air, d.airError) }
                        d.marine?.let { m -> item(key = "sea") { SeaCard(m) } }
                        d.history?.let { h -> item(key = "history") { HistoryCard(h, state.snapshot?.todayMaxC ?: state.snapshot?.daily?.firstOrNull()?.maxC) } }
                        item(key = "tiles") { DetailTiles(d) }
                        item(key = "foot") {
                            Column(Modifier.fillMaxWidth().padding(horizontal = 20.dp, vertical = 4.dp)) {
                                Text(UpdatedLabel.of(d.fetchedAtMillis, System.currentTimeMillis()), color = p.inkDim, style = MaterialTheme.typography.labelMedium)
                                if (ui.offline) Text(UiText.OFFLINE, color = p.inkDim, style = MaterialTheme.typography.labelSmall)
                                Text(UiText.MODEL_NOTE, color = p.inkFaint, style = MaterialTheme.typography.labelSmall)
                            }
                        }
                    }
                }
                item { Spacer(Modifier.navigationBarsPadding().height(16.dp)) }
            }
        }
    }
}

@Composable
private fun Notice(text: String, onRetry: (() -> Unit)?) {
    val p = LocalOrsi.current
    OrsiCard(Modifier.padding(horizontal = 12.dp)) {
        Text(text, color = p.ink, style = MaterialTheme.typography.bodyMedium)
        if (onRetry != null) {
            Spacer(Modifier.height(10.dp))
            OutlinedButton(onClick = onRetry) { Text(UiText.RETRY, color = p.ink) }
        }
    }
}

@Composable
private fun SectionTitle(text: String) {
    val p = LocalOrsi.current
    Text(text, color = p.ink, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
    Spacer(Modifier.height(8.dp))
}

/** Cloud layers + thunder risk now. */
@Composable
private fun SkyCard(d: StationDetails) {
    val p = LocalOrsi.current
    val risk = DetailsParser.peakThunder(d)
    OrsiCard(Modifier.padding(horizontal = 12.dp)) {
        SectionTitle(UiText.CLOUDS)
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(Fmt.percent(d.cloudCover), color = p.ink, fontFamily = Display, fontSize = 40.sp)
            Spacer(Modifier.width(14.dp))
            Column(Modifier.weight(1f)) {
                CloudBar(UiText.CLOUD_HIGH, d.cloudHigh)
                CloudBar(UiText.CLOUD_MID, d.cloudMid)
                CloudBar(UiText.CLOUD_LOW, d.cloudLow)
            }
        }
        Spacer(Modifier.height(12.dp))
        Box(Modifier.fillMaxWidth().height(1.dp).background(p.hairline))
        Spacer(Modifier.height(10.dp))
        Row(verticalAlignment = Alignment.CenterVertically) {
            Box(Modifier.size(12.dp).clip(CircleShape).background(layerColor(p, MapLayer.THUNDER, risk.level)))
            Spacer(Modifier.width(8.dp))
            Text(UiText.THUNDER_RISK + ": " + risk.label, color = p.ink, style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.Bold)
            Spacer(Modifier.weight(1f))
            Text(UiText.NEXT_24H, color = p.inkFaint, style = MaterialTheme.typography.labelSmall)
        }
    }
}

@Composable
private fun CloudBar(label: String, value: Int?) {
    val p = LocalOrsi.current
    Row(Modifier.padding(vertical = 3.dp), verticalAlignment = Alignment.CenterVertically) {
        Text(label, color = p.inkDim, style = MaterialTheme.typography.labelSmall, modifier = Modifier.width(64.dp))
        Box(Modifier.weight(1f).height(6.dp).clip(CircleShape).background(p.track)) {
            val f = ((value ?: 0) / 100f).coerceIn(0f, 1f)
            if (f > 0f) Box(Modifier.fillMaxWidth(f).fillMaxHeight().clip(CircleShape).background(layerColor(p, MapLayer.CLOUD, 2)))
        }
        Text(Fmt.percent(value), color = p.inkDim, style = MaterialTheme.typography.labelSmall, modifier = Modifier.width(40.dp), textAlign = TextAlign.End)
    }
}

/** Next 24 hours: cloud, precipitation chance and thunder risk per hour. */
@Composable
private fun HoursCard(hours: List<DetailHour>) {
    val p = LocalOrsi.current
    OrsiCard(Modifier.padding(horizontal = 12.dp), padding = 10) {
        SectionTitle(UiText.NEXT_24H)
        Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            hours.forEach { h ->
                val cloud = NationalMap.cloudLevel(h.cloudCover) ?: 0
                val rain = NationalMap.precipLevel(h.precipMm, h.weatherCode) ?: 0
                val thunder = ThunderRisk.of(h.cape, h.weatherCode).level
                Column(
                    Modifier.width(44.dp).clip(RoundedCornerShape(12.dp)).background(p.track.copy(alpha = 0.06f)).padding(vertical = 6.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                ) {
                    Text(Fmt.hourOf(h.time), color = p.inkDim, style = MaterialTheme.typography.labelSmall)
                    Spacer(Modifier.height(4.dp))
                    Dot(layerColor(p, MapLayer.CLOUD, cloud))
                    Dot(layerColor(p, MapLayer.PRECIP, rain))
                    Dot(layerColor(p, MapLayer.THUNDER, thunder))
                    Spacer(Modifier.height(2.dp))
                    // The model gives no probability: show the hour's amount when it rains, else an empty line (never "0%").
                    Text(Fmt.hourRainLabel(h.precipProbability, h.precipMm), color = p.inkFaint, style = MaterialTheme.typography.labelSmall)
                }
            }
        }
        Spacer(Modifier.height(8.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            LegendChip(layerColor(p, MapLayer.CLOUD, 2), UiText.LAYER_CLOUD)
            LegendChip(layerColor(p, MapLayer.PRECIP, 2), UiText.LAYER_PRECIP)
            LegendChip(layerColor(p, MapLayer.THUNDER, 2), UiText.LAYER_THUNDER)
        }
    }
}

@Composable
private fun Dot(c: Color) {
    Box(Modifier.padding(vertical = 2.dp).size(12.dp).clip(CircleShape).background(c))
}

@Composable
fun LegendChip(c: Color, label: String) {
    val p = LocalOrsi.current
    Row(verticalAlignment = Alignment.CenterVertically) {
        Box(Modifier.size(10.dp).clip(CircleShape).background(c))
        Spacer(Modifier.width(4.dp))
        Text(label, color = p.inkDim, style = MaterialTheme.typography.labelSmall)
    }
}

@Composable
private fun AirCard(a: ir.tehranweather.test.data.AirQuality?, reason: String?) {
    val p = LocalOrsi.current
    OrsiCard(Modifier.padding(horizontal = 12.dp)) {
        SectionTitle(UiText.AIR_QUALITY)
        val aqi = a?.aqi
        if (a == null || aqi == null) {
            Text(UiText.AIR_NO_DATA, color = p.inkDim, style = MaterialTheme.typography.bodyMedium)
            // Small grey technical reason, so the user can report what failed.
            if (!reason.isNullOrBlank()) {
                Text(UiText.AIR_REASON + ": " + reason, color = p.inkFaint, style = MaterialTheme.typography.labelSmall, modifier = Modifier.padding(top = 2.dp))
            }
        } else {
            AirBody(a, aqi)
        }
    }
}

@Composable
private fun AirBody(a: ir.tehranweather.test.data.AirQuality, aqi: Int) {
    val p = LocalOrsi.current
    Column(Modifier.fillMaxWidth()) {
        val band = AqiBand.of(aqi)
        Row(verticalAlignment = Alignment.CenterVertically) {
            Box(Modifier.size(64.dp).clip(CircleShape).background(aqiColor(band)), contentAlignment = Alignment.Center) {
                Text(Fmt.int(aqi), color = aqiInk(band), fontFamily = Display, fontSize = 26.sp)
            }
            Spacer(Modifier.width(14.dp))
            Column(Modifier.weight(1f)) {
                Text(UiText.AQI, color = p.inkDim, style = MaterialTheme.typography.labelSmall)
                Text(band?.label ?: "–", color = p.ink, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                Text(UiText.airBasis(a), color = p.inkDim, style = MaterialTheme.typography.labelSmall)
            }
        }
        Spacer(Modifier.height(10.dp))
        val info = listOfNotNull(
            a.dominant.takeIf { it.isNotEmpty() }?.let { UiText.AIR_DOMINANT to it.joinToString("، ") { c -> UiText.pollutant(c) } },
            UiText.airTime(a.observedAt)?.let { UiText.AIR_MEASURED_AT to it },
        )
        info.forEachIndexed { i, (label, v) ->
            if (i > 0) Box(Modifier.fillMaxWidth().height(1.dp).background(p.hairline))
            Row(Modifier.fillMaxWidth().padding(vertical = 7.dp), verticalAlignment = Alignment.CenterVertically) {
                Text(label, color = p.ink, style = MaterialTheme.typography.bodyMedium, modifier = Modifier.weight(1f))
                Text(v, color = p.ink, style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.Bold)
            }
        }
        if (a.subIndices.isNotEmpty()) {
            Spacer(Modifier.height(6.dp))
            Text(UiText.AIR_SUB_INDEX, color = p.inkDim, style = MaterialTheme.typography.labelSmall)
            a.subIndices.forEach { s ->
                val b = AqiBand.of(s.index)
                Box(Modifier.fillMaxWidth().height(1.dp).background(p.hairline))
                Row(Modifier.fillMaxWidth().padding(vertical = 7.dp), verticalAlignment = Alignment.CenterVertically) {
                    Box(Modifier.size(8.dp).clip(CircleShape).background(aqiColor(b)))
                    Spacer(Modifier.width(8.dp))
                    Text(UiText.pollutant(s.code), color = p.ink, style = MaterialTheme.typography.bodyMedium, modifier = Modifier.weight(1f))
                    Text(Fmt.int(s.index), color = p.ink, style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.Bold)
                }
            }
        }
        Text(UiText.AIR_MEASURED_NOTE, color = p.inkFaint, style = MaterialTheme.typography.labelSmall, modifier = Modifier.padding(top = 4.dp))
    }
}

@Composable
private fun DetailTiles(d: StationDetails) {
    val p = LocalOrsi.current
    val accents = if (p.night) listOf(p.cool, Color(0xFFF6C65B), p.warm, Color(0xFF8DC07A)) else listOf(p.panes[2], p.panes[0], p.panes[3], p.panes[1])
    val items = buildList {
        // A tile only for values the model actually gives. Gusts, visibility, freezing level, sunshine, evaporation
        // and soil are not in the current model; older caches may still carry them, so each stays conditional.
        if (d.uvIndex != null || d.uvMaxToday != null) {
            val uvSub = listOfNotNull(UiText.UV_CLEAR_SKY, d.uvMaxToday?.let { UiText.UV_MAX + " " + Fmt.uv(it) + " · " + (UvBand.of(it)?.label ?: "") })
            add(Triple(UiText.UV, Fmt.uv(d.uvIndex), uvSub.joinToString(" · ")))
        }
        if (d.dewPointC != null) add(Triple(UiText.DEW_POINT, Fmt.temp(d.dewPointC), null))
        if (d.pressureHpa != null) add(Triple(UiText.PRESSURE, Fmt.hpa(d.pressureHpa), null))
        if (d.gustsKmh != null) add(Triple(UiText.GUSTS, Fmt.windKmh(d.gustsKmh), Fmt.windDir(d.windDirDeg).ifEmpty { null }))
        if (d.visibilityM != null) add(Triple(UiText.VISIBILITY, Fmt.visibility(d.visibilityM), null))
        if (d.freezingLevelM != null) add(Triple(UiText.FREEZING_LEVEL, Fmt.meters(d.freezingLevelM), null))
        if (d.sunshineSecondsToday != null) add(Triple(UiText.SUNSHINE, Fmt.duration(d.sunshineSecondsToday), null))
        val et0 = d.et0MmToday
        if (et0 != null) add(Triple(UiText.EVAPORATION, Fmt.mm((et0 * 10).roundToInt() / 10.0), null))
        if (d.soilTempC != null) add(Triple(UiText.SOIL_TEMP, Fmt.temp(d.soilTempC), null))
        val soil = d.soilMoisture
        if (soil != null) add(Triple(UiText.SOIL_MOISTURE, Fmt.percent((soil * 100).roundToInt()), null))
    }
    Column(Modifier.padding(horizontal = 12.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
        items.chunked(2).forEachIndexed { row, pair ->
            Row(Modifier.height(IntrinsicSize.Min), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                pair.forEachIndexed { j, (title, value, sub) ->
                    DTile(title, value, sub, accents[(row * 2 + j) % accents.size], Modifier.weight(1f).fillMaxHeight())
                }
                if (pair.size == 1) Spacer(Modifier.weight(1f))
            }
        }
    }
}

@Composable
private fun DTile(title: String, value: String, sub: String?, accent: Color, modifier: Modifier) {
    val p = LocalOrsi.current
    Row(modifier.clip(RoundedCornerShape(16.dp)).background(p.card).border(BorderStroke(1.dp, p.hairline), RoundedCornerShape(16.dp))) {
        Box(Modifier.width(4.dp).fillMaxHeight().background(accent))
        Column(Modifier.weight(1f).padding(12.dp)) {
            Text(title, color = p.inkDim, style = MaterialTheme.typography.labelSmall)
            Text(value, color = p.ink, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
            if (!sub.isNullOrEmpty()) Text(sub, color = p.inkFaint, style = MaterialTheme.typography.labelSmall)
        }
    }
}

@Composable
private fun SeaCard(m: ir.tehranweather.test.data.MarineNow) {
    val p = LocalOrsi.current
    OrsiCard(Modifier.padding(horizontal = 12.dp)) {
        SectionTitle(UiText.SEA)
        val rows = listOf(
            UiText.WAVE_HEIGHT to (Fmt.waveM(m.waveHeightM) + Fmt.windDir(m.waveDirDeg).let { if (it.isEmpty()) "" else " · $it" }),
            UiText.WAVE_MAX to Fmt.waveM(m.waveMaxTodayM),
            UiText.WAVE_PERIOD to Fmt.seconds(m.wavePeriodS),
            UiText.SEA_TEMP to Fmt.temp(m.seaTempC),
        )
        rows.forEachIndexed { i, (label, v) ->
            if (i > 0) Box(Modifier.fillMaxWidth().height(1.dp).background(p.hairline))
            Row(Modifier.fillMaxWidth().padding(vertical = 7.dp), verticalAlignment = Alignment.CenterVertically) {
                Text(label, color = p.ink, style = MaterialTheme.typography.bodyMedium, modifier = Modifier.weight(1f))
                Text(v, color = p.ink, style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.Bold)
            }
        }
    }
}

@Composable
private fun HistoryCard(h: ir.tehranweather.test.data.OnThisDay, todayMax: Double?) {
    val p = LocalOrsi.current
    OrsiCard(Modifier.padding(horizontal = 12.dp)) {
        SectionTitle(UiText.ON_THIS_DAY)
        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            Column(Modifier.weight(1f)) {
                Text(UiText.AVG_MAX, color = p.inkDim, style = MaterialTheme.typography.labelSmall)
                Text(Fmt.temp(h.avgMax), color = p.warm, fontFamily = Display, fontSize = 28.sp)
            }
            Column(Modifier.weight(1f)) {
                Text(UiText.AVG_MIN, color = p.inkDim, style = MaterialTheme.typography.labelSmall)
                Text(Fmt.temp(h.avgMin), color = p.cool, fontFamily = Display, fontSize = 28.sp)
            }
        }
        UiText.versusAverage(todayMax, h.avgMax)?.let {
            Text(UiText.TODAY_VS_AVG + ": " + it, color = p.ink, style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.Bold)
        }
        Spacer(Modifier.height(6.dp))
        h.recordHigh?.let { r -> Text(UiText.RECORD_HIGH + ": " + Fmt.temp(r.maxC) + " (" + Fmt.jalaliYear(r.year, h.monthDay) + ")", color = p.inkDim, style = MaterialTheme.typography.labelMedium) }
        h.recordLow?.let { r -> Text(UiText.RECORD_LOW + ": " + Fmt.temp(r.minC) + " (" + Fmt.jalaliYear(r.year, h.monthDay) + ")", color = p.inkDim, style = MaterialTheme.typography.labelMedium) }
        Text(UiText.wetYears(h.wetYears, h.days.size), color = p.inkDim, style = MaterialTheme.typography.labelMedium)
        Spacer(Modifier.height(10.dp))
        HistoryChart(h, todayMax)

    }
}

/**
 * One bar per year: that year's high on this calendar day, its value written on top.
 * Dashed line = the ten-year average high; the last bar (accent colour) is today; blue bars were rainy days.
 */
@Composable
private fun HistoryChart(h: ir.tehranweather.test.data.OnThisDay, todayMax: Double?) {
    val p = LocalOrsi.current
    val rtl = androidx.compose.ui.platform.LocalLayoutDirection.current == androidx.compose.ui.unit.LayoutDirection.Rtl
    val bars = h.days.map { Triple(Fmt.jalaliYear(it.year, h.monthDay).takeLast(2), it.maxC, (it.precipMm ?: 0.0) >= 0.1) } +
        listOfNotNull(todayMax?.let { Triple(UiText.TODAY, it, false) })
    val values = bars.mapNotNull { it.second }
    if (values.isEmpty()) return
    val lo = kotlin.math.floor(values.min()) - 3
    val hi = kotlin.math.ceil(values.max()) + 1
    val avg = h.avgMax
    val rain = layerColor(p, MapLayer.PRECIP, 2)
    val yearColor = p.warm.copy(alpha = 0.65f)
    val todayColor = Glass.accent
    val ink = p.ink.toArgb()
    val dim = p.inkDim.toArgb()
    Text(UiText.CHART_CAPTION, color = p.inkDim, style = MaterialTheme.typography.labelSmall)
    Spacer(Modifier.height(6.dp))
    androidx.compose.foundation.Canvas(Modifier.fillMaxWidth().height(130.dp)) {
        val top = 16.dp.toPx()
        val chartH = size.height - top
        val n = bars.size
        val slot = size.width / n
        val bw = slot * 0.62f
        fun y(v: Double) = top + chartH * (1f - ((v - lo) / (hi - lo)).toFloat().coerceIn(0f, 1f))
        val paint = android.graphics.Paint().apply { isAntiAlias = true; textAlign = android.graphics.Paint.Align.CENTER; textSize = 10.sp.toPx() }
        bars.forEachIndexed { i, (_, v, wet) ->
            if (v == null) return@forEachIndexed
            val idx = if (rtl) n - 1 - i else i
            val cx = slot * idx + slot / 2
            val isToday = i == n - 1 && todayMax != null
            val c = if (isToday) todayColor else if (wet) rain else yearColor
            val yt = y(v)
            drawRoundRect(c, topLeft = androidx.compose.ui.geometry.Offset(cx - bw / 2, yt), size = androidx.compose.ui.geometry.Size(bw, size.height - yt),
                cornerRadius = androidx.compose.ui.geometry.CornerRadius(3.dp.toPx()))
            paint.color = if (isToday) ink else dim
            paint.isFakeBoldText = isToday
            drawContext.canvas.nativeCanvas.drawText(Fmt.temp(v), cx, yt - 3.dp.toPx(), paint)
        }
        if (avg != null) {
            val ya = y(avg)
            drawLine(p.ink.copy(alpha = 0.8f), androidx.compose.ui.geometry.Offset(0f, ya), androidx.compose.ui.geometry.Offset(size.width, ya), strokeWidth = 1.5.dp.toPx(),
                pathEffect = androidx.compose.ui.graphics.PathEffect.dashPathEffect(floatArrayOf(6.dp.toPx(), 4.dp.toPx())))
        }
    }
    Row(Modifier.fillMaxWidth()) {
        bars.forEachIndexed { i, (label, _, _) ->
            Text(label, color = if (i == bars.size - 1 && todayMax != null) p.ink else p.inkFaint, style = MaterialTheme.typography.labelSmall,
                modifier = Modifier.weight(1f), textAlign = TextAlign.Center, maxLines = 1)
        }
    }
    Spacer(Modifier.height(8.dp))
    Row(horizontalArrangement = Arrangement.spacedBy(12.dp), verticalAlignment = Alignment.CenterVertically) {
        LegendDot(yearColor, UiText.LEGEND_YEAR)
        LegendDot(rain, UiText.LEGEND_RAIN)
        if (todayMax != null) LegendDot(todayColor, UiText.TODAY)
    }
    if (avg != null) Text(UiText.LEGEND_AVG + " " + Fmt.temp(avg), color = p.inkDim, style = MaterialTheme.typography.labelSmall, modifier = Modifier.padding(top = 4.dp))
}

@Composable
private fun LegendDot(c: Color, label: String) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        Box(Modifier.size(8.dp).clip(RoundedCornerShape(2.dp)).background(c))
        Spacer(Modifier.width(4.dp))
        Text(label, color = LocalOrsi.current.inkDim, style = MaterialTheme.typography.labelSmall)
    }
}
