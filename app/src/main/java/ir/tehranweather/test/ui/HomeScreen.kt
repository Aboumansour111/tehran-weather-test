package ir.tehranweather.test.ui

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Favorite
import androidx.compose.material.icons.filled.FavoriteBorder
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.KeyboardArrowDown
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.material3.pulltorefresh.PullToRefreshBox
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.clipPath
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.text.PlatformTextStyle
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.drawText
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.text.style.LineHeightStyle
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import ir.tehranweather.test.ads.AdPlacement
import ir.tehranweather.test.data.ForecastMerge
import ir.tehranweather.test.data.ForecastSource
import ir.tehranweather.test.data.HourlyPoint
import ir.tehranweather.test.data.Jalali
import ir.tehranweather.test.data.MergedDay
import ir.tehranweather.test.data.Sky
import ir.tehranweather.test.data.WeatherCodes
import ir.tehranweather.test.data.WeatherSnapshot
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.TimeZone
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.max
import kotlin.math.min
import kotlin.math.roundToInt
import kotlin.math.sin

fun todayIsoTehran(): String = SimpleDateFormat("yyyy-MM-dd", Locale.US)
    .apply { timeZone = TimeZone.getTimeZone("Asia/Tehran") }.format(Date())

private fun nowMinutesTehran(): Int = SimpleDateFormat("H:m", Locale.US)
    .apply { timeZone = TimeZone.getTimeZone("Asia/Tehran") }.format(Date())
    .split(':').let { it[0].toInt() * 60 + it[1].toInt() }

private fun minutesOf(hhmm: String?): Int? {
    val s = hhmm?.substringAfter('T') ?: return null
    val h = s.substringBefore(':').toIntOrNull() ?: return null
    val m = s.substringAfter(':').take(2).toIntOrNull() ?: 0
    return h * 60 + m
}

/** Day/night from the model's flag, else today's sunrise/sunset, else 6–18. */
fun isDay(s: WeatherSnapshot?): Boolean {
    s?.isDay?.let { return it }
    val now = nowMinutesTehran()
    val rise = minutesOf(s?.sunrise) ?: (6 * 60)
    val set = minutesOf(s?.sunset) ?: (18 * 60)
    return now in rise until set
}

fun skyOf(s: WeatherSnapshot?): Sky =
    if (s == null) Sky.CLEAR else WeatherCodes.sky(if (s.currentFromIrimo) s.condition else null, s.weatherCode)

private val TextDim = Color.White.copy(alpha = 0.72f)
private val TextFaint = Color.White.copy(alpha = 0.5f)

/** Flat card used by secondary screens. */
@Composable
fun GlassCard(modifier: Modifier = Modifier, content: @Composable ColumnScope.() -> Unit) {
    Column(
        modifier.fillMaxWidth().clip(RoundedCornerShape(26.dp)).background(Color.Black.copy(alpha = 0.28f)).padding(18.dp),
        content = content,
    )
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun HomeScreen(
    state: WeatherUiState,
    onRefresh: () -> Unit,
    onOpenStations: () -> Unit,
    onOpenAbout: () -> Unit,
    onToggleFavorite: () -> Unit,
    onSource: (ForecastSource?) -> Unit,
) {
    val snap = state.snapshot
    val t = snap?.tempC
    val bg by animateColorAsState(TempScale.background(t), tween(900), label = "bg")
    Box(Modifier.fillMaxSize().background(bg)) {
        PullToRefreshBox(isRefreshing = state.loading, onRefresh = onRefresh, modifier = Modifier.fillMaxSize()) {
            LazyColumn(Modifier.fillMaxSize(), verticalArrangement = Arrangement.spacedBy(22.dp)) {
                item(key = "hero") { Hero(state, onOpenStations, onOpenAbout, onToggleFavorite) }
                if (snap == null) {
                    item {
                        Column(Modifier.padding(horizontal = 20.dp)) {
                            Text(if (state.loading) UiText.LOADING else UiText.NO_DATA, color = Color.White, style = MaterialTheme.typography.bodyLarge)
                            if (!state.loading) {
                                Spacer(Modifier.height(12.dp))
                                OutlinedButton(onClick = onRefresh) { Text(UiText.RETRY, color = Color.White) }
                            }
                        }
                    }
                } else {
                    if (snap.hourly.size >= 6) item(key = "ribbon") { TempRibbon(snap.hourly) }
                    item(key = "days") { ForecastStrip(snap, state.forecastSource, onSource) }
                    item(key = "bento") { Bento(snap) }
                }
                item(key = "ad") { AdSlot(AdPlacement.HOME_BOTTOM, container = TempScale.surface(t)) }
                item { Spacer(Modifier.navigationBarsPadding().height(16.dp)) }
            }
        }
    }
}

@Composable
private fun SectionTitle(text: String, trailing: String? = null) {
    Row(Modifier.fillMaxWidth().padding(horizontal = 20.dp, vertical = 2.dp), verticalAlignment = Alignment.CenterVertically) {
        Text(text, color = Color.White, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold, modifier = Modifier.weight(1f))
        if (trailing != null) Text(trailing, color = TextFaint, style = MaterialTheme.typography.labelSmall)
    }
}

@Composable
private fun Hero(state: WeatherUiState, onOpenStations: () -> Unit, onOpenAbout: () -> Unit, onToggleFavorite: () -> Unit) {
    val s = state.snapshot
    val sky = skyOf(s)
    val day = isDay(s)
    val screenH = LocalConfiguration.current.screenHeightDp.dp
    Column {
        Box(Modifier.fillMaxWidth().height(screenH * 0.46f)) {
            LivingShape(s?.tempC, s?.windKmh, s?.humidity, sky, Modifier.fillMaxSize())
            Column(Modifier.fillMaxSize().statusBarsPadding()) {
                TopBar(state, onOpenStations, onOpenAbout, onToggleFavorite)
                BoxWithConstraints(Modifier.fillMaxWidth().weight(1f), contentAlignment = Alignment.Center) {
                    val density = LocalDensity.current
                    val px = min(maxHeight.value * 0.86f, maxWidth.value * 0.58f)
                    val size = with(density) { (px / fontScale).sp }
                    Row(verticalAlignment = Alignment.Top) {
                        Text(
                            Fmt.tempBare(s?.tempC),
                            color = Color.White,
                            style = TextStyle(
                                fontFamily = Display, fontSize = size, lineHeight = size,
                                platformStyle = PlatformTextStyle(includeFontPadding = false),
                                lineHeightStyle = LineHeightStyle(LineHeightStyle.Alignment.Center, LineHeightStyle.Trim.Both),
                            ),
                        )
                        if (s?.tempC != null) Text("°", color = Color.White.copy(alpha = 0.8f), fontFamily = Display, fontSize = size * 0.32f)
                    }
                }
            }
        }
        Column(Modifier.fillMaxWidth().padding(horizontal = 20.dp, vertical = 14.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                ConditionGlyph(sky, day, Modifier.size(30.dp))
                Spacer(Modifier.width(12.dp))
                Text(s?.condition ?: "", color = Color.White, style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.Bold)
            }
            if (s != null) {
                Spacer(Modifier.height(6.dp))
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text("${UiText.MAX} ${Fmt.temp(s.todayMaxC)}   ${UiText.MIN} ${Fmt.temp(s.todayMinC)}", color = TextDim, style = MaterialTheme.typography.bodyMedium, modifier = Modifier.weight(1f))
                    val sub = when {
                        state.offline -> UiText.OFFLINE
                        !s.currentFromIrimo -> UiText.ESTIMATE
                        s.observedAt != null -> UiText.UPDATED + " " + s.observedAt
                        else -> null
                    }
                    if (sub != null) {
                        Text(
                            sub, color = Color.White, style = MaterialTheme.typography.labelSmall,
                            modifier = Modifier.clip(CircleShape).background(Color.White.copy(alpha = 0.12f)).padding(horizontal = 10.dp, vertical = 4.dp),
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun TopBar(state: WeatherUiState, onOpenStations: () -> Unit, onOpenAbout: () -> Unit, onToggleFavorite: () -> Unit) {
    val st = state.station
    val fav = st != null && st.id in state.favorites
    Row(Modifier.fillMaxWidth().padding(horizontal = 8.dp, vertical = 4.dp), verticalAlignment = Alignment.CenterVertically) {
        IconButton(onClick = onToggleFavorite) {
            Icon(if (fav) Icons.Filled.Favorite else Icons.Filled.FavoriteBorder, contentDescription = UiText.FAVORITES, tint = Color.White)
        }
        Box(Modifier.weight(1f), contentAlignment = Alignment.Center) {
            Column(
                Modifier.sharedContainer("stations").clip(RoundedCornerShape(22.dp)).background(Color.Black.copy(alpha = 0.18f))
                    .clickable(onClick = onOpenStations).padding(horizontal = 16.dp, vertical = 6.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(st?.nameFa ?: UiText.APP_NAME, color = Color.White, style = MaterialTheme.typography.titleLarge, maxLines = 1)
                    Icon(Icons.Filled.KeyboardArrowDown, contentDescription = UiText.STATIONS, tint = Color.White)
                }
                Text(
                    listOfNotNull(st?.province, Jalali.formatIsoDate(todayIsoTehran())).joinToString(" · "),
                    color = TextDim, style = MaterialTheme.typography.labelSmall, maxLines = 1,
                )
            }
        }
        IconButton(onClick = onOpenAbout) { Icon(Icons.Filled.Info, contentDescription = UiText.ABOUT, tint = Color.White) }
    }
}

/**
 * Temperature ribbon: a thick band whose colour follows each hour's temperature, time flowing
 * right-to-left. Dragging scrubs it under a fixed centre indicator; each hour ticks a light haptic.
 */
@Composable
private fun TempRibbon(hours: List<HourlyPoint>) {
    val pts = hours.take(48)
    val temps = remember(pts) {
        var last = pts.firstNotNullOfOrNull { it.tempC }
        pts.map { p -> (p.tempC ?: last).also { last = it } }
    }
    if (temps.all { it == null }) return
    val haptic = LocalHapticFeedback.current
    val measurer = rememberTextMeasurer()
    val density = LocalDensity.current
    val scroll = rememberScrollState()
    val today = todayIsoTehran()
    val hourStyle = TextStyle(color = TextDim, fontFamily = Vazir, fontSize = 11.sp)
    val dayStyle = TextStyle(color = Color.White, fontFamily = Vazir, fontSize = 11.sp, fontWeight = FontWeight.Bold)
    Column {
        SectionTitle(UiText.HOURLY, UiText.SOURCE_MODEL)
        Spacer(Modifier.height(8.dp))
        BoxWithConstraints(Modifier.fillMaxWidth()) {
            val vw = constraints.maxWidth.toFloat()
            val step = with(density) { 42.dp.toPx() }
            val pad = vw / 2f - step / 2f
            val contentW = pad * 2 + step * pts.size
            val idx by remember(step) { derivedStateOf { (scroll.value / step).roundToInt().coerceIn(0, pts.size - 1) } }
            var armed by remember { mutableStateOf(false) }
            LaunchedEffect(idx) { if (armed) haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove) else armed = true }
            Column {
                val p = pts[idx]
                val tv = temps[idx]
                val date = p.time.substringBefore('T')
                val dayTag = when {
                    idx == 0 -> null
                    date == today -> null
                    else -> Jalali.formatIsoDate(date).substringBefore(' ')
                }
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.Center, verticalAlignment = Alignment.CenterVertically) {
                    Text(
                        listOfNotNull(dayTag, if (idx == 0) UiText.NOW else UiText.HOUR + " " + Fmt.hour(p.hour)).joinToString(" · "),
                        color = TextDim, style = MaterialTheme.typography.labelLarge,
                    )
                    Spacer(Modifier.width(12.dp))
                    Text(Fmt.temp(tv), color = TempScale.color(tv), fontFamily = Display, fontSize = 34.sp)
                    val pp = p.precipProbability
                    if (pp != null && pp >= 20) {
                        Spacer(Modifier.width(12.dp))
                        Text(UiText.CHANCE + " " + Fmt.percent(pp), color = TextDim, style = MaterialTheme.typography.labelMedium)
                    }
                }
                Spacer(Modifier.height(6.dp))
                Box(Modifier.fillMaxWidth()) {
                    CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Ltr) {
                        Box(Modifier.fillMaxWidth().horizontalScroll(scroll, reverseScrolling = true)) {
                            Canvas(Modifier.width(with(density) { contentW.toDp() }).height(86.dp)) {
                                val w = size.width
                                fun x(i: Int) = w - pad - step / 2 - i * step
                                val top = 10.dp.toPx()
                                val bh = 32.dp.toPx()
                                val left = x(pts.size - 1) - step / 2
                                val right = x(0) + step / 2
                                val band = Path().apply {
                                    addRoundRect(androidx.compose.ui.geometry.RoundRect(left, top, right, top + bh, CornerRadius(bh / 2)))
                                }
                                val colors = temps.reversed().map { TempScale.color(it) }
                                clipPath(band) {
                                    drawRect(Brush.horizontalGradient(colors, startX = x(pts.size - 1), endX = x(0)), Offset(left, top), Size(right - left, bh))
                                }
                                pts.forEachIndexed { i, hp ->
                                    val cx = x(i)
                                    val newDay = hp.hour == 0 && i > 0
                                    drawLine(Color.White.copy(alpha = if (newDay) 0.9f else 0.25f), Offset(cx, top + bh + 3.dp.toPx()), Offset(cx, top + bh + (if (newDay) 12 else 6).dp.toPx()), 1.5.dp.toPx())
                                    if (i == 0 || i % 3 == 0) {
                                        val l = measurer.measure(if (i == 0) UiText.NOW else Fmt.hour(hp.hour), hourStyle)
                                        drawText(l, topLeft = Offset(cx - l.size.width / 2f, top + bh + 14.dp.toPx()))
                                    }
                                    if (newDay) {
                                        val l = measurer.measure(Jalali.formatIsoDate(hp.time.substringBefore('T')).substringBefore(' '), dayStyle)
                                        drawText(l, topLeft = Offset(cx - l.size.width / 2f, top + bh + 30.dp.toPx()))
                                    }
                                }
                            }
                        }
                    }
                    Canvas(Modifier.fillMaxWidth().height(52.dp)) {
                        val cx = size.width / 2
                        drawLine(Color.White, Offset(cx, 2.dp.toPx()), Offset(cx, 50.dp.toPx()), 3.dp.toPx(), StrokeCap.Round)
                        drawCircle(Color.White, 6.dp.toPx(), Offset(cx, 26.dp.toPx()))
                        drawCircle(TempScale.color(tv), 3.5.dp.toPx(), Offset(cx, 26.dp.toPx()))
                    }
                }
            }
        }
    }
}

@Composable
private fun SourceTabs(selected: ForecastSource?, onSource: (ForecastSource?) -> Unit, t: Double?, modifier: Modifier = Modifier) {
    val items = listOf<Pair<ForecastSource?, String>>(
        ForecastSource.IRIMO to UiText.SOURCE_IRIMO,
        ForecastSource.MODEL to UiText.SOURCE_MODEL,
        null to UiText.COMPARE,
    )
    val scale = LocalDensity.current.fontScale
    // Cap growth so the three labels always fit one row at font scale 1.0–1.3.
    val fs = (13.5f * min(scale, 1.1f) / scale).sp
    val pill = TempScale.color(t)
    Row(
        modifier.fillMaxWidth().clip(CircleShape).background(TempScale.surface(t)).padding(4.dp),
        horizontalArrangement = Arrangement.spacedBy(4.dp),
    ) {
        items.forEach { (src, label) ->
            val on = src == selected
            val fill by animateColorAsState(if (on) pill else Color.Transparent, spring(stiffness = 500f), label = "tab")
            Box(
                Modifier.weight(if (src == ForecastSource.IRIMO) 1.35f else 1f).clip(CircleShape).background(fill)
                    .clickable { onSource(src) }.padding(vertical = 9.dp, horizontal = 2.dp),
                contentAlignment = Alignment.Center,
            ) {
                Text(
                    label, color = if (on) TempScale.onColor(pill) else Color.White, fontSize = fs, fontFamily = Vazir,
                    fontWeight = FontWeight.Bold, maxLines = 1, softWrap = false, textAlign = TextAlign.Center, modifier = Modifier.fillMaxWidth(),
                )
            }
        }
    }
}

/** Thermometer strip: one tall column per day; min→max as a coloured capsule on a shared scale. */
@Composable
private fun ForecastStrip(s: WeatherSnapshot, source: ForecastSource?, onSource: (ForecastSource?) -> Unit) {
    val today = todayIsoTehran()
    val days = remember(s) { ForecastMerge.merge(s.irimoForecast, s.daily, today) }
    val range = remember(days) { ForecastMerge.range(days) }
    Column {
        SectionTitle(UiText.FORECAST)
        Spacer(Modifier.height(10.dp))
        SourceTabs(source, onSource, s.tempC, Modifier.padding(horizontal = 16.dp))
        Spacer(Modifier.height(12.dp))
        val shown = when (source) {
            ForecastSource.IRIMO -> days.filter { it.irimo != null }
            ForecastSource.MODEL -> days.filter { it.model != null }
            null -> days
        }
        if (shown.isEmpty() || range == null) {
            Text(
                if (source == ForecastSource.MODEL) UiText.NO_MODEL_FORECAST else UiText.NO_IRIMO_FORECAST,
                color = TextDim, style = MaterialTheme.typography.bodyMedium, modifier = Modifier.padding(horizontal = 20.dp),
            )
            return@Column
        }
        if (source == null) {
            Row(Modifier.fillMaxWidth().padding(bottom = 10.dp), horizontalArrangement = Arrangement.Center, verticalAlignment = Alignment.CenterVertically) {
                LegendSwatch(solid = true)
                Spacer(Modifier.width(6.dp))
                Text(UiText.SOURCE_IRIMO, color = TextDim, style = MaterialTheme.typography.labelMedium)
                Spacer(Modifier.width(18.dp))
                LegendSwatch(solid = false)
                Spacer(Modifier.width(6.dp))
                Text(UiText.SOURCE_MODEL, color = TextDim, style = MaterialTheme.typography.labelMedium)
            }
        }
        LazyRow(contentPadding = PaddingValues(horizontal = 16.dp), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            items(shown, key = { it.date }) { d -> DayColumn(d, source, range, d.date == today, s.tempC) }
        }
    }
}

@Composable
private fun LegendSwatch(solid: Boolean) {
    Canvas(Modifier.size(width = 10.dp, height = 18.dp)) {
        val r = CornerRadius(size.width / 2)
        if (solid) drawRoundRect(Brush.verticalGradient(listOf(TempScale.color(30.0), TempScale.color(5.0))), cornerRadius = r)
        else drawRoundRect(Color.White, cornerRadius = r, style = Stroke(1.5.dp.toPx(), pathEffect = PathEffect.dashPathEffect(floatArrayOf(4.dp.toPx(), 3.dp.toPx()))))
    }
}

@Composable
private fun DayColumn(d: MergedDay, source: ForecastSource?, range: Pair<Double, Double>, isToday: Boolean, now: Double?) {
    val irimo = d.irimo
    val model = d.model
    val primaryMin = if (source == ForecastSource.MODEL) model?.minC else irimo?.minC ?: model?.minC
    val primaryMax = if (source == ForecastSource.MODEL) model?.maxC else irimo?.maxC ?: model?.maxC
    val sky = when (source) {
        ForecastSource.MODEL -> WeatherCodes.skyOfCode(model?.weatherCode) ?: Sky.CLEAR
        else -> WeatherCodes.sky(irimo?.condition, model?.weatherCode)
    }
    val label = Jalali.formatIsoDate(d.date)
    Column(
        Modifier.width(76.dp).clip(RoundedCornerShape(24.dp))
            .background(if (isToday) TempScale.surfaceHigh(now) else TempScale.surface(now))
            .padding(vertical = 14.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Text(if (isToday) UiText.TODAY else label.substringBefore(' '), color = Color.White, style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.Bold, maxLines = 1)
        Text(label.substringAfter(' '), color = TextFaint, style = MaterialTheme.typography.labelSmall, maxLines = 1)
        Spacer(Modifier.height(8.dp))
        ConditionGlyph(sky, true, Modifier.size(22.dp))
        Spacer(Modifier.height(8.dp))
        Text(Fmt.temp(primaryMax), color = Color.White, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
        if (source == null && irimo != null && model != null) Text(Fmt.temp(model.maxC), color = TextFaint, style = MaterialTheme.typography.labelSmall)
        Spacer(Modifier.height(4.dp))
        Canvas(Modifier.fillMaxWidth().height(140.dp)) {
            val span = max(range.second - range.first, 1.0)
            fun y(v: Double) = (size.height * (1 - (v - range.first) / span)).toFloat()
            val cx = size.width / 2
            drawLine(Color.White.copy(alpha = 0.12f), Offset(cx, 0f), Offset(cx, size.height), 2.dp.toPx(), StrokeCap.Round)
            fun capsule(lo: Double?, hi: Double?, x: Float, wDp: Float, solid: Boolean) {
                val a = lo ?: hi ?: return
                val b = hi ?: lo ?: return
                val w = wDp.dp.toPx()
                var top = y(max(a, b))
                var bot = y(min(a, b))
                if (bot - top < w) { val m = (top + bot) / 2; top = m - w / 2; bot = m + w / 2 }
                if (solid) {
                    drawRoundRect(
                        Brush.verticalGradient(listOf(TempScale.color(max(a, b)), TempScale.color(min(a, b))), startY = top, endY = bot),
                        Offset(x - w / 2, top), Size(w, bot - top), CornerRadius(w / 2),
                    )
                } else {
                    drawRoundRect(
                        Color.White, Offset(x - w / 2, top), Size(w, bot - top), CornerRadius(w / 2),
                        style = Stroke(1.8.dp.toPx(), pathEffect = PathEffect.dashPathEffect(floatArrayOf(5.dp.toPx(), 3.dp.toPx()))),
                    )
                }
            }
            when (source) {
                ForecastSource.IRIMO -> capsule(irimo?.minC, irimo?.maxC, cx, 14f, true)
                ForecastSource.MODEL -> capsule(model?.minC, model?.maxC, cx, 14f, true)
                null -> {
                    val both = irimo != null && model != null
                    capsule(irimo?.minC, irimo?.maxC, if (both) cx + 9.dp.toPx() else cx, 12f, true)
                    capsule(model?.minC, model?.maxC, if (both) cx - 9.dp.toPx() else cx, 10f, false)
                }
            }
        }
        Spacer(Modifier.height(4.dp))
        if (source == null && irimo != null && model != null) Text(Fmt.temp(model.minC), color = TextFaint, style = MaterialTheme.typography.labelSmall)
        Text(Fmt.temp(primaryMin), color = TextDim, style = MaterialTheme.typography.titleSmall)
        val pp = model?.precipProbability
        if (source != ForecastSource.IRIMO && pp != null && pp >= 20) {
            Spacer(Modifier.height(4.dp))
            Text(Fmt.percent(pp), color = TempScale.color(4.0), style = MaterialTheme.typography.labelSmall)
        }
    }
}

/** Bento grid of details: asymmetric flat tiles. */
@Composable
private fun Bento(s: WeatherSnapshot) {
    val surface = TempScale.surface(s.tempC)
    Column(Modifier.padding(horizontal = 16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            Tile(UiText.FEELS_LIKE, surface, Modifier.weight(1.1f).height(206.dp)) {
                Spacer(Modifier.weight(1f))
                Text(Fmt.temp(s.feelsLikeC), color = TempScale.color(s.feelsLikeC), fontFamily = Display, fontSize = 64.sp, lineHeight = 64.sp)
                val diff = if (s.feelsLikeC != null && s.tempC != null) (s.feelsLikeC - s.tempC).roundToInt() else null
                if (diff != null) {
                    Text(
                        when {
                            diff <= -1 -> Fmt.temp(-diff.toDouble()) + " " + UiText.FEELS_COLDER
                            diff >= 1 -> Fmt.temp(diff.toDouble()) + " " + UiText.FEELS_WARMER
                            else -> UiText.FEELS_SAME
                        },
                        color = TextDim, style = MaterialTheme.typography.labelMedium,
                    )
                }
            }
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                val hum = (s.humidity ?: 0).coerceIn(0, 100) / 100f
                Tile(
                    UiText.HUMIDITY, surface,
                    Modifier.fillMaxWidth().height(98.dp).drawBehind {
                        val h = size.height * hum
                        drawRect(Color.White.copy(alpha = 0.10f), Offset(0f, size.height - h), Size(size.width, h))
                    },
                ) {
                    Spacer(Modifier.weight(1f))
                    Text(Fmt.percent(s.humidity), color = Color.White, style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.Bold)
                }
                Tile(UiText.WIND, surface, Modifier.fillMaxWidth().height(98.dp)) {
                    Row(Modifier.weight(1f), verticalAlignment = Alignment.CenterVertically) {
                        Column(Modifier.weight(1f)) {
                            Text(Fmt.windKmh(s.windKmh), color = Color.White, style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.Bold)
                            val dir = Fmt.windDir(s.windDirDeg)
                            if (dir.isNotEmpty()) Text(dir, color = TextFaint, style = MaterialTheme.typography.labelSmall)
                        }
                        WindNeedle(s.windDirDeg, s.windKmh, Modifier.size(44.dp))
                    }
                }
            }
        }
        if (s.sunrise != null && s.sunset != null) SunTile(s, surface)
        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            Tile(UiText.VISIBILITY, surface, Modifier.weight(1f).height(112.dp)) {
                Spacer(Modifier.weight(1f))
                Text(Fmt.visibility(s.visibilityM), color = Color.White, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                Spacer(Modifier.height(8.dp))
                val km = ((s.visibilityM ?: 0.0) / 1000).roundToInt().coerceIn(0, 10)
                Canvas(Modifier.fillMaxWidth().height(6.dp)) {
                    val gap = size.width / 10
                    for (i in 0 until 10) drawCircle(Color.White.copy(alpha = if (i < km) 0.9f else 0.18f), 2.6.dp.toPx(), Offset(size.width - gap * (i + 0.5f), size.height / 2))
                }
            }
            Tile(UiText.RAIN, surface, Modifier.weight(1.3f).height(112.dp)) {
                Spacer(Modifier.weight(1f))
                Text(Fmt.mm(s.rainMm), color = Color.White, style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
            }
        }
    }
}

@Composable
private fun Tile(title: String, surface: Color, modifier: Modifier, content: @Composable ColumnScope.() -> Unit) {
    Column(modifier.clip(RoundedCornerShape(26.dp)).background(surface).padding(16.dp)) {
        Text(title, color = TextDim, style = MaterialTheme.typography.labelMedium)
        content()
    }
}

/** Needle points where the wind blows TO; it settles with a spring and sways with the wind. */
@Composable
private fun WindNeedle(deg: Int?, kmh: Double?, modifier: Modifier) {
    val reduce = rememberReduceMotion()
    val base by animateFloatAsState((deg ?: 0) + 180f, spring(dampingRatio = 0.45f, stiffness = 40f), label = "needle")
    val sway = if (reduce || deg == null) 0f else {
        val tr = rememberInfiniteTransition(label = "sway")
        val v by tr.animateFloat(-1f, 1f, infiniteRepeatable(tween(1500, easing = FastOutSlowInEasing), RepeatMode.Reverse), label = "v")
        v * min(1.5f + (kmh ?: 0.0).toFloat() / 4f, 12f)
    }
    Canvas(modifier) {
        val r = size.minDimension / 2
        for (i in 0 until 12) {
            val a = i * PI / 6
            val o = Offset(center.x + (r * sin(a)).toFloat(), center.y - (r * cos(a)).toFloat())
            drawCircle(Color.White.copy(alpha = if (i == 0) 0.9f else 0.3f), if (i == 0) 2.2.dp.toPx() else 1.4.dp.toPx(), o)
        }
        if (deg == null) { drawCircle(Color.White, 3.dp.toPx()); return@Canvas }
        rotate(base + sway) {
            val p = Path().apply {
                moveTo(center.x, center.y - r * 0.82f)
                lineTo(center.x + r * 0.2f, center.y + r * 0.1f)
                lineTo(center.x, center.y - r * 0.05f)
                lineTo(center.x - r * 0.2f, center.y + r * 0.1f)
                close()
            }
            drawPath(p, Color.White)
            drawLine(Color.White.copy(alpha = 0.5f), center, Offset(center.x, center.y + r * 0.6f), 2.dp.toPx(), StrokeCap.Round)
        }
    }
}

@Composable
private fun SunTile(s: WeatherSnapshot, surface: Color) {
    val rise = minutesOf(s.sunrise)
    val set = minutesOf(s.sunset)
    val now = nowMinutesTehran()
    val frac = if (rise != null && set != null && set > rise) ((now - rise).toFloat() / (set - rise)) else -1f
    val sunColor = TempScale.color(30.0)
    Tile(UiText.SUN, surface, Modifier.fillMaxWidth().height(138.dp)) {
        Canvas(Modifier.fillMaxWidth().weight(1f).padding(top = 6.dp)) {
            val w = size.width
            val h = size.height
            val rx = w * 0.42f
            val ry = h * 0.9f
            val cx = w / 2
            val base = h
            drawLine(Color.White.copy(alpha = 0.25f), Offset(0f, base), Offset(w, base), 1.dp.toPx())
            val arc = Path().apply { arcTo(androidx.compose.ui.geometry.Rect(cx - rx, base - ry, cx + rx, base + ry), 180f, 180f, true) }
            drawPath(arc, Color.White.copy(alpha = 0.4f), style = Stroke(1.5.dp.toPx(), pathEffect = PathEffect.dashPathEffect(floatArrayOf(4.dp.toPx(), 4.dp.toPx()))))
            if (frac in 0f..1f) {
                // Sunrise on the right (RTL start), sunset on the left.
                val a = PI * frac
                val p = Offset(cx + (rx * cos(a)).toFloat(), base - (ry * sin(a)).toFloat())
                drawCircle(sunColor.copy(alpha = 0.3f), 11.dp.toPx(), p)
                drawCircle(sunColor, 6.dp.toPx(), p)
            }
        }
        Row(Modifier.fillMaxWidth()) {
            Text(UiText.SUNRISE + " " + Fmt.clock(s.sunrise), color = Color.White, style = MaterialTheme.typography.labelLarge, modifier = Modifier.weight(1f))
            Text(UiText.SUNSET + " " + Fmt.clock(s.sunset), color = Color.White, style = MaterialTheme.typography.labelLarge)
        }
    }
}
