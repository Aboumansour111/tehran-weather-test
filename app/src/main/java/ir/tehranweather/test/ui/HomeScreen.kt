package ir.tehranweather.test.ui

import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.derivedStateOf
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Favorite
import androidx.compose.material.icons.filled.FavoriteBorder
import androidx.compose.material.icons.filled.Info
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.material3.pulltorefresh.PullToRefreshBox
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.drawText
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import ir.tehranweather.test.ads.AdPlacement
import ir.tehranweather.test.data.DailyForecast
import ir.tehranweather.test.data.ForecastMerge
import ir.tehranweather.test.data.ForecastSource
import ir.tehranweather.test.data.HourlyPoint
import ir.tehranweather.test.data.IrimoDay
import ir.tehranweather.test.data.Jalali
import ir.tehranweather.test.data.MergedDay
import ir.tehranweather.test.data.Sky
import ir.tehranweather.test.data.WeatherCodes
import ir.tehranweather.test.data.WeatherSnapshot
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.TimeZone
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.graphics.drawscope.clipRect
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.CompositingStrategy
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.runtime.rememberCoroutineScope
import kotlinx.coroutines.launch
import androidx.compose.material.icons.filled.List
import androidx.compose.material.icons.filled.Star
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.DateRange
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.LocationOn
import kotlin.math.max

fun todayIsoTehran(): String = SimpleDateFormat("yyyy-MM-dd", Locale.US)
    .apply { timeZone = TimeZone.getTimeZone("Asia/Tehran") }.format(Date())

private fun nowHourTehran(): Int = SimpleDateFormat("H", Locale.US)
    .apply { timeZone = TimeZone.getTimeZone("Asia/Tehran") }.format(Date()).toInt()

/** Day/night from the model's flag, else today's sunrise/sunset, else 6–18. */
fun isDay(s: WeatherSnapshot?): Boolean {
    s?.isDay?.let { return it }
    val h = nowHourTehran()
    val rise = s?.sunrise?.substringBefore(':')?.toIntOrNull() ?: 6
    val set = s?.sunset?.substringBefore(':')?.toIntOrNull() ?: 18
    return h in rise until set
}

fun skyOf(s: WeatherSnapshot?): Sky =
    if (s == null) Sky.CLEAR else WeatherCodes.sky(if (s.currentFromIrimo) s.condition else null, s.weatherCode)

@Composable
fun GlassCard(modifier: Modifier = Modifier, content: @Composable ColumnScope.() -> Unit) {
    val shape = RoundedCornerShape(26.dp)
    Column(
        modifier
            .fillMaxWidth()
            .clip(shape)
            .background(Brush.verticalGradient(listOf(Mf.card, Mf.cardDeep)))
            .drawBehind {
                // faint pattern corner (top-left, away from the RTL reading start)
                val d = 110.dp.toPx()
                clipRect(0f, 0f, d, d) { girih(38.dp.toPx(), Mf.goldLine.copy(alpha = 0.07f), 0.8.dp.toPx()) }
            }
            .border(BorderStroke(1.dp, Mf.cardStroke), shape)
            .padding(18.dp),
        content = content,
    )
}

@Composable
private fun CardTitle(text: String, trailing: String? = null) {
    Row(Modifier.fillMaxWidth().padding(bottom = 12.dp), verticalAlignment = Alignment.CenterVertically) {
        Box(Modifier.size(6.dp).clip(CircleShape).background(Mf.gold))
        Spacer(Modifier.width(8.dp))
        Text(text, color = Mf.goldLine, style = MaterialTheme.typography.labelLarge, modifier = Modifier.weight(1f))
        if (trailing != null) Text(trailing, color = Glass.textFaint, style = MaterialTheme.typography.labelSmall)
    }
}

private fun greeting(): String = when (nowHourTehran()) {
    in 5..10 -> UiText.GREET_MORNING
    in 11..14 -> UiText.GREET_NOON
    in 15..18 -> UiText.GREET_EVENING
    else -> UiText.GREET_NIGHT
}

private fun weekdayTehran(): String {
    val c = java.util.Calendar.getInstance(TimeZone.getTimeZone("Asia/Tehran"))
    return listOf("یکشنبه", "دوشنبه", "سه‌شنبه", "چهارشنبه", "پنجشنبه", "جمعه", "شنبه")[c.get(java.util.Calendar.DAY_OF_WEEK) - 1]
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
    val day = isDay(snap)
    val sky = skyOf(snap)
    val scope = rememberCoroutineScope()
    Box(Modifier.fillMaxSize()) {
        val listState = rememberLazyListState()
        val celestial by remember {
            derivedStateOf { if (listState.firstVisibleItemIndex > 1) 0f else if (listState.firstVisibleItemIndex == 1) 0.3f else 0.7f - kotlin.math.min(listState.firstVisibleItemScrollOffset / 300f, 0.5f) }
        }
        SkyBackground(sky, day, Modifier.fillMaxSize(), celestialAlpha = celestial)
        // Geometric lattice over the hero, fading out downward, plus a faint rosette behind the title.
        Box(
            Modifier.fillMaxWidth().height(460.dp)
                .graphicsLayer { compositingStrategy = CompositingStrategy.Offscreen }
                .drawWithContent {
                    girih(56.dp.toPx(), Mf.goldLine.copy(alpha = 0.09f), 0.8.dp.toPx())
                    rosette(Offset(size.width * 0.5f, 170.dp.toPx()), 150.dp.toPx(), Mf.goldLine.copy(alpha = 0.07f))
                    drawRect(Brush.verticalGradient(0.45f to Color.Black, 1f to Color.Transparent), blendMode = BlendMode.DstIn)
                },
        )
        PullToRefreshBox(isRefreshing = state.loading, onRefresh = onRefresh, modifier = Modifier.fillMaxSize()) {
            LazyColumn(
                Modifier.fillMaxSize().statusBarsPadding(),
                state = listState,
                verticalArrangement = Arrangement.spacedBy(14.dp),
            ) {
                item { TopBar(state, sky, day, onOpenStations, onToggleFavorite) }
                item { Hero(state, onOpenStations) }
                if (snap == null) {
                    item {
                        GlassCard(Modifier.padding(horizontal = 16.dp)) {
                            Text(
                                if (state.loading) UiText.LOADING else UiText.NO_DATA,
                                color = Color.White, style = MaterialTheme.typography.bodyLarge,
                            )
                            if (!state.loading) {
                                Spacer(Modifier.height(12.dp))
                                OutlinedButton(onClick = onRefresh) { Text(UiText.RETRY, color = Color.White) }
                            }
                        }
                    }
                } else {
                    item {
                        FeaturedCard(state, sky, day, Modifier.padding(horizontal = 16.dp)) {
                            scope.launch { listState.animateScrollToItem(if (snap.hourly.size >= 6) 5 else 4) }
                        }
                    }
                    if (snap.hourly.size >= 6) item { HourlyCard(snap.hourly, Modifier.padding(horizontal = 16.dp)) }
                    item { ForecastCard(snap, state.forecastSource, onSource, Modifier.padding(horizontal = 16.dp)) }
                    item { Tiles(snap, Modifier.padding(horizontal = 16.dp)) }
                }
                item { AdSlot(AdPlacement.HOME_BOTTOM, container = Mf.card) }
                item { Spacer(Modifier.navigationBarsPadding().height(104.dp)) }
            }
        }
        BottomNav(
            Modifier.align(Alignment.BottomCenter).navigationBarsPadding().padding(start = 20.dp, end = 20.dp, bottom = 12.dp),
            onOpenStations, onOpenAbout,
        )
    }
}

@Composable
private fun SquareButton(onClick: () -> Unit, content: @Composable () -> Unit) {
    Box(
        Modifier.size(44.dp).clip(RoundedCornerShape(14.dp)).background(Color.White.copy(alpha = 0.08f))
            .border(1.dp, Color.White.copy(alpha = 0.12f), RoundedCornerShape(14.dp)).clickable(onClick = onClick),
        contentAlignment = Alignment.Center,
    ) { content() }
}

@Composable
private fun TopBar(state: WeatherUiState, sky: Sky, day: Boolean, onOpenStations: () -> Unit, onToggleFavorite: () -> Unit) {
    val st = state.station
    val fav = st != null && st.id in state.favorites
    // RTL: first child sits on the right — the app logo tile; the two square buttons sit on the left.
    Row(Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 8.dp), verticalAlignment = Alignment.CenterVertically) {
        Box(
            Modifier.size(46.dp).clip(RoundedCornerShape(14.dp))
                .background(Brush.linearGradient(listOf(Mf.bgTop, Mf.ink)))
                .border(1.5.dp, Mf.gold, RoundedCornerShape(14.dp)),
            contentAlignment = Alignment.Center,
        ) { WeatherGlyph(sky, day, Modifier.size(30.dp)) }
        Spacer(Modifier.width(10.dp))
        Text(UiText.APP_NAME, color = Mf.goldLine, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold, modifier = Modifier.weight(1f))
        SquareButton(onToggleFavorite) {
            Icon(if (fav) Icons.Filled.Favorite else Icons.Filled.FavoriteBorder, contentDescription = UiText.FAVORITES, tint = if (fav) Mf.gold else Color.White)
        }
        Spacer(Modifier.width(8.dp))
        SquareButton(onOpenStations) { Icon(Icons.Filled.List, contentDescription = UiText.STATIONS, tint = Color.White) }
    }
}

@Composable
private fun Hero(state: WeatherUiState, onOpenStations: () -> Unit) {
    val st = state.station
    Column(Modifier.fillMaxWidth().padding(horizontal = 20.dp), horizontalAlignment = Alignment.Start) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Icon(Icons.Filled.Star, contentDescription = null, tint = Mf.gold, modifier = Modifier.size(16.dp))
            Spacer(Modifier.width(6.dp))
            Text(greeting(), color = Mf.gold, style = MaterialTheme.typography.labelLarge)
        }
        Text(
            st?.nameFa ?: UiText.APP_NAME, color = Color.White, fontFamily = Display, fontSize = 44.sp, lineHeight = 56.sp,
            maxLines = 1, overflow = TextOverflow.Ellipsis,
        )
        if (st?.province != null) Text(st.province, color = Glass.textDim, style = MaterialTheme.typography.bodyMedium)
        Spacer(Modifier.height(10.dp))
        Row(
            Modifier.clip(CircleShape).background(Color.White.copy(alpha = 0.08f)).border(1.dp, Mf.cardStroke, CircleShape)
                .padding(horizontal = 14.dp, vertical = 6.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Icon(Icons.Filled.DateRange, contentDescription = null, tint = Mf.teal, modifier = Modifier.size(16.dp))
            Spacer(Modifier.width(6.dp))
            Text(weekdayTehran() + "، " + Jalali.formatIsoDate(todayIsoTehran()), color = Color.White, style = MaterialTheme.typography.labelLarge)
        }
        Spacer(Modifier.height(16.dp))
        Row(
            Modifier.fillMaxWidth().height(56.dp).clip(CircleShape).background(Color.White.copy(alpha = 0.09f))
                .border(1.dp, Color.White.copy(alpha = 0.12f), CircleShape).clickable(onClick = onOpenStations)
                .padding(start = 18.dp, end = 6.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(UiText.SEARCH_HINT, color = Glass.textFaint, style = MaterialTheme.typography.bodyMedium, maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.weight(1f))
            Box(Modifier.size(44.dp).clip(CircleShape).background(Mf.gold), contentAlignment = Alignment.Center) {
                Icon(Icons.Filled.Search, contentDescription = UiText.STATIONS, tint = Mf.ink)
            }
        }
    }
}

@Composable
private fun FeaturedCard(state: WeatherUiState, sky: Sky, day: Boolean, modifier: Modifier, onDetails: () -> Unit) {
    val s = state.snapshot ?: return
    val shape = RoundedCornerShape(30.dp)
    Box(
        modifier.fillMaxWidth().clip(shape)
            .background(Brush.linearGradient(listOf(Mf.bronzeB, Mf.bronzeA)))
            .drawBehind { girih(44.dp.toPx(), Color.White.copy(alpha = 0.08f), 0.8.dp.toPx()) }
            .border(1.dp, Color.White.copy(alpha = 0.18f), shape)
            .padding(20.dp),
    ) {
        WeatherGlyph(sky, day, Modifier.size(78.dp).align(Alignment.TopEnd))
        Column {
            Text(
                UiText.NOW_WEATHER, color = Mf.goldLine, style = MaterialTheme.typography.labelMedium,
                modifier = Modifier.clip(CircleShape).background(Mf.ink.copy(alpha = 0.85f)).padding(horizontal = 12.dp, vertical = 4.dp),
            )
            Row(Modifier.padding(top = 2.dp)) {
                Text(Fmt.tempBare(s.tempC), color = Color.White, fontFamily = Display, fontSize = 96.sp, lineHeight = 104.sp)
                if (s.tempC != null) Text("°", color = Color.White, fontFamily = Display, fontSize = 44.sp, modifier = Modifier.padding(top = 12.dp))
            }
            Text(s.condition ?: "", color = Color.White, style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
            Text(
                "${UiText.FEELS_LIKE} ${Fmt.temp(s.feelsLikeC)}   ·   ${UiText.MAX} ${Fmt.temp(s.todayMaxC)}   ${UiText.MIN} ${Fmt.temp(s.todayMinC)}",
                color = Color.White.copy(alpha = 0.85f), style = MaterialTheme.typography.bodyMedium,
            )
            Spacer(Modifier.height(14.dp))
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    UiText.DETAILS, color = Mf.ink, style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.Bold,
                    modifier = Modifier.clip(CircleShape).background(Color.White).clickable(onClick = onDetails).padding(horizontal = 20.dp, vertical = 8.dp),
                )
                val sub = when {
                    state.offline -> UiText.OFFLINE
                    !s.currentFromIrimo -> UiText.ESTIMATE
                    s.observedAt != null -> UiText.UPDATED + ": " + s.observedAt
                    else -> null
                }
                if (sub != null) {
                    Spacer(Modifier.width(10.dp))
                    Text(sub, color = Color.White.copy(alpha = 0.8f), style = MaterialTheme.typography.labelSmall, maxLines = 1, overflow = TextOverflow.Ellipsis)
                }
            }
        }
    }
}

@Composable
private fun BottomNav(modifier: Modifier, onOpenStations: () -> Unit, onOpenAbout: () -> Unit) {
    Row(
        modifier.fillMaxWidth().height(62.dp).clip(CircleShape).background(Mf.bgDeep.copy(alpha = 0.94f))
            .border(1.dp, Mf.cardStroke, CircleShape).padding(horizontal = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween,
    ) {
        Row(
            Modifier.clip(CircleShape).background(Mf.teal).padding(horizontal = 16.dp, vertical = 9.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Icon(Icons.Filled.Home, contentDescription = null, tint = Color.White, modifier = Modifier.size(20.dp))
            Spacer(Modifier.width(6.dp))
            Text(UiText.HOME, color = Color.White, style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.Bold)
        }
        NavIcon(Icons.Filled.LocationOn, UiText.STATIONS, onOpenStations)
        NavIcon(Icons.Filled.Favorite, UiText.FAVORITES, onOpenStations)
        NavIcon(Icons.Filled.Info, UiText.ABOUT, onOpenAbout)
    }
}

@Composable
private fun NavIcon(icon: androidx.compose.ui.graphics.vector.ImageVector, label: String, onClick: () -> Unit) {
    Box(Modifier.size(48.dp).clip(CircleShape).clickable(onClick = onClick), contentAlignment = Alignment.Center) {
        Icon(icon, contentDescription = label, tint = Glass.textDim)
    }
}

/** Smooth temperature curve, time flowing right-to-left (RTL), drawn in Canvas. */
@Composable
private fun HourlyCard(hours: List<HourlyPoint>, modifier: Modifier = Modifier) {
    val pts = hours.take(48)
    val measurer = rememberTextMeasurer()
    val labelStyle = TextStyle(color = Color.White, fontFamily = Vazir, fontSize = 12.sp, fontWeight = FontWeight.Bold)
    val hourStyle = TextStyle(color = Glass.textDim, fontFamily = Vazir, fontSize = 11.sp)
    val tempsKnown = pts.mapNotNull { it.tempC }
    if (tempsKnown.isEmpty()) return
    val lo = tempsKnown.min()
    val hi = tempsKnown.max()
    val stepDp = 46.dp
    val edgeDp = 14.dp // keeps the outermost hour/temperature labels from being clipped
    GlassCard(modifier) {
        CardTitle(UiText.HOURLY, UiText.SOURCE_MODEL)
        Box(Modifier.fillMaxWidth().horizontalScroll(rememberScrollState())) {
            Canvas(Modifier.width(stepDp * pts.size + edgeDp * 2).height(150.dp)) {
                val step = stepDp.toPx()
                val edge = edgeDp.toPx()
                val top = 26.dp.toPx()
                val bottom = size.height - 44.dp.toPx()
                val span = max(hi - lo, 1.0)
                fun x(i: Int) = size.width - edge - step / 2 - i * step
                fun y(t: Double) = (bottom - (t - lo) / span * (bottom - top)).toFloat()
                val xy = pts.mapIndexedNotNull { i, p -> p.tempC?.let { Offset(x(i), y(it)) } }
                val line = Path()
                xy.forEachIndexed { i, p ->
                    if (i == 0) line.moveTo(p.x, p.y) else {
                        val prev = xy[i - 1]
                        val mx = (prev.x + p.x) / 2
                        line.cubicTo(mx, prev.y, mx, p.y, p.x, p.y)
                    }
                }
                val fill = Path().apply {
                    addPath(line)
                    lineTo(xy.last().x, bottom + 8.dp.toPx())
                    lineTo(xy.first().x, bottom + 8.dp.toPx())
                    close()
                }
                drawPath(fill, Brush.verticalGradient(listOf(Glass.accent.copy(alpha = 0.35f), Color.Transparent), startY = top, endY = bottom + 8.dp.toPx()))
                drawPath(line, Brush.horizontalGradient(listOf(Glass.cool, Glass.accent, Color(0xFFFF9F6B))), style = Stroke(3.dp.toPx(), cap = StrokeCap.Round))
                pts.forEachIndexed { i, p ->
                    val cx = x(i)
                    val label = if (i == 0) UiText.NOW else Fmt.hour(p.hour)
                    val hl = measurer.measure(label, hourStyle)
                    drawText(hl, topLeft = Offset(cx - hl.size.width / 2f, size.height - hl.size.height - 2.dp.toPx()))
                    val pp = p.precipProbability
                    if (pp != null && pp >= 20) {
                        val pl = measurer.measure(Fmt.percent(pp), hourStyle.copy(color = Glass.cool, fontSize = 10.sp))
                        drawText(pl, topLeft = Offset(cx - pl.size.width / 2f, size.height - hl.size.height - pl.size.height - 2.dp.toPx()))
                    }
                    val t = p.tempC ?: return@forEachIndexed
                    val cy = y(t)
                    if (i % 2 == 0) {
                        drawCircle(Color.White, 3.dp.toPx(), Offset(cx, cy))
                        val tl = measurer.measure(Fmt.temp(t), labelStyle)
                        drawText(tl, topLeft = Offset(cx - tl.size.width / 2f, cy - tl.size.height - 4.dp.toPx()))
                    }
                }
            }
        }
    }
}

@Composable
private fun SourceTabs(selected: ForecastSource?, onSource: (ForecastSource?) -> Unit) {
    val items = listOf<Pair<ForecastSource?, String>>(
        ForecastSource.IRIMO to UiText.SOURCE_IRIMO,
        ForecastSource.MODEL to UiText.SOURCE_MODEL,
        null to UiText.COMPARE,
    )
    Row(
        Modifier.fillMaxWidth().clip(CircleShape).background(Color.Black.copy(alpha = 0.18f)).padding(4.dp),
        horizontalArrangement = Arrangement.spacedBy(4.dp),
    ) {
        val scale = LocalDensity.current.fontScale
        // Cap growth so the three labels always fit one pill row at font scale 1.0–1.3.
        val fs = (13f * kotlin.math.min(scale, 1.1f) / scale).sp
        items.forEach { (src, label) ->
            val on = src == selected
            Box(
                Modifier.weight(if (src == ForecastSource.IRIMO) 1.35f else 1f).clip(CircleShape)
                    .background(if (on) Mf.teal else Color.Transparent)
                    .clickable { onSource(src) }
                    .padding(vertical = 8.dp, horizontal = 2.dp),
                contentAlignment = Alignment.Center,
            ) {
                Text(
                    label, color = Color.White, style = MaterialTheme.typography.labelLarge,
                    fontSize = fs, maxLines = 1, softWrap = false, textAlign = TextAlign.Center, modifier = Modifier.fillMaxWidth(),
                )
            }
        }
    }
}

@Composable
private fun ForecastCard(s: WeatherSnapshot, source: ForecastSource?, onSource: (ForecastSource?) -> Unit, modifier: Modifier) {
    val days = ForecastMerge.merge(s.irimoForecast, s.daily, todayIsoTehran())
    val range = ForecastMerge.range(days)
    GlassCard(modifier) {
        CardTitle(UiText.FORECAST)
        SourceTabs(source, onSource)
        Spacer(Modifier.height(12.dp))
        val shown = when (source) {
            ForecastSource.IRIMO -> days.filter { it.irimo != null }
            ForecastSource.MODEL -> days.filter { it.model != null }
            null -> days
        }
        if (shown.isEmpty() || range == null) {
            Text(
                if (source == ForecastSource.MODEL) UiText.NO_MODEL_FORECAST else UiText.NO_IRIMO_FORECAST,
                color = Glass.textDim, style = MaterialTheme.typography.bodyMedium,
            )
            return@GlassCard
        }
        if (source == null) {
            Row(Modifier.fillMaxWidth().padding(bottom = 6.dp), horizontalArrangement = Arrangement.Center, verticalAlignment = Alignment.CenterVertically) {
                Legend(Color.White, UiText.SOURCE_IRIMO)
                Spacer(Modifier.width(14.dp))
                Legend(Glass.model, UiText.SOURCE_MODEL)
            }
        }
        val today = todayIsoTehran()
        shown.forEach { d -> DayRow(d, source, range, d.date == today) }
    }
}

@Composable
private fun Legend(color: Color, label: String) {
    Box(Modifier.size(10.dp).clip(CircleShape).background(color))
    Spacer(Modifier.width(6.dp))
    Text(label, color = Glass.textDim, style = MaterialTheme.typography.labelSmall)
}

@Composable
private fun DayRow(d: MergedDay, source: ForecastSource?, range: Pair<Double, Double>, isToday: Boolean) {
    val dayName = if (isToday) UiText.TODAY else Jalali.formatIsoDate(d.date).substringBefore(' ')
    val dateNum = Jalali.formatIsoDate(d.date).substringAfter(' ')
    val irimo: IrimoDay? = d.irimo
    val model: DailyForecast? = d.model
    val sky = when (source) {
        ForecastSource.MODEL -> WeatherCodes.skyOfCode(model?.weatherCode) ?: Sky.CLEAR
        else -> WeatherCodes.sky(irimo?.condition, model?.weatherCode)
    }
    Column(Modifier.fillMaxWidth().padding(vertical = 8.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.width(78.dp)) {
                Text(dayName, color = Color.White, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                Text(dateNum, color = Glass.textFaint, style = MaterialTheme.typography.labelSmall)
            }
            WeatherGlyph(sky, true, Modifier.size(30.dp))
            Spacer(Modifier.width(10.dp))
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                if (source != ForecastSource.MODEL && irimo != null) RangeRow(irimo.minC, irimo.maxC, range, Color.White)
                if (source != ForecastSource.IRIMO && model != null) RangeRow(model.minC, model.maxC, range, Glass.model)
            }
        }
        val caption = when (source) {
            ForecastSource.IRIMO -> irimo?.condition
            ForecastSource.MODEL -> listOfNotNull(
                model?.weatherCode?.let(WeatherCodes::persian),
                model?.precipProbability?.takeIf { it > 0 }?.let { UiText.CHANCE + " " + Fmt.percent(it) },
            ).joinToString(" · ").ifEmpty { null }
            null -> irimo?.condition
        }
        if (caption != null) {
            Text(caption, color = Glass.textDim, style = MaterialTheme.typography.bodySmall, modifier = Modifier.padding(start = 78.dp, top = 2.dp))
        }
    }
}

/** min · [bar on shared scale] · max. Layout mirrors in RTL, so warmer is to the left. */
@Composable
private fun RangeRow(lowT: Double?, highT: Double?, range: Pair<Double, Double>, tint: Color) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        Text(Fmt.temp(lowT), color = Glass.textDim, style = MaterialTheme.typography.labelLarge, modifier = Modifier.width(38.dp), textAlign = TextAlign.Center)
        BoxWithConstraints(Modifier.weight(1f).height(8.dp).clip(CircleShape).background(Color.White.copy(alpha = 0.12f))) {
            val span = max(range.second - range.first, 1.0)
            val lo = lowT ?: highT
            val hi = highT ?: lowT
            if (lo != null && hi != null) {
                val start = ((lo - range.first) / span).toFloat().coerceIn(0f, 1f)
                val end = ((hi - range.first) / span).toFloat().coerceIn(start, 1f)
                Box(
                    Modifier.padding(start = maxWidth * start)
                        .width(maxWidth * max(end - start, 0.04f))
                        .height(8.dp)
                        .clip(CircleShape)
                        .background(Brush.horizontalGradient(listOf(tint.copy(alpha = 0.55f), tint))),
                )
            }
        }
        Text(Fmt.temp(highT), color = Color.White, style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.Bold, modifier = Modifier.width(38.dp), textAlign = TextAlign.Center)
    }
}

@Composable
private fun Tiles(s: WeatherSnapshot, modifier: Modifier) {
    Column(modifier, verticalArrangement = Arrangement.spacedBy(12.dp)) {
        Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            Tile(UiText.FEELS_LIKE, Fmt.temp(s.feelsLikeC), Modifier.weight(1f)) {
                ArcGauge(((s.feelsLikeC ?: 0.0) + 20) / 65.0, listOf(Glass.cool, Glass.accent, Color(0xFFFF7A59)))
            }
            Tile(UiText.HUMIDITY, Fmt.percent(s.humidity), Modifier.weight(1f)) {
                ArcGauge((s.humidity ?: 0) / 100.0, listOf(Color(0xFF9FE7FF), Glass.cool, Color(0xFF4F8DFF)))
            }
        }
        Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            Tile(UiText.WIND, Fmt.windKmh(s.windKmh), Modifier.weight(1f), sub = Fmt.windDir(s.windDirDeg)) {
                Compass(s.windDirDeg)
            }
            Tile(UiText.VISIBILITY, Fmt.visibility(s.visibilityM), Modifier.weight(1f)) {
                ArcGauge((s.visibilityM ?: 0.0) / 10000.0, listOf(Color(0xFFB8C4D6), Color.White))
            }
        }
        if (s.sunrise != null || s.rainMm != null) {
            Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                Tile(UiText.SUN, Fmt.clock(s.sunrise) + "  ↑", Modifier.weight(1f), sub = Fmt.clock(s.sunset) + "  ↓") {}
                Tile(UiText.RAIN, Fmt.mm(s.rainMm), Modifier.weight(1f)) {}
            }
        }
    }
}

@Composable
private fun Tile(title: String, value: String, modifier: Modifier, sub: String? = null, gauge: @Composable () -> Unit) {
    Column(
        modifier
            .clip(RoundedCornerShape(24.dp))
            .background(Glass.fill)
            .border(BorderStroke(1.dp, Glass.stroke), RoundedCornerShape(24.dp))
            .padding(14.dp),
    ) {
        Text(title, color = Glass.textDim, style = MaterialTheme.typography.labelMedium)
        Spacer(Modifier.height(6.dp))
        Row(verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) {
                Text(value, color = Color.White, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                if (!sub.isNullOrEmpty()) Text(sub, color = Glass.textFaint, style = MaterialTheme.typography.labelSmall)
            }
            Box(Modifier.size(44.dp), contentAlignment = Alignment.Center) { gauge() }
        }
    }
}

@Composable
private fun ArcGauge(fraction: Double, colors: List<Color>) {
    val f = fraction.toFloat().coerceIn(0f, 1f)
    Canvas(Modifier.size(44.dp)) {
        val sw = 5.dp.toPx()
        drawArc(Color.White.copy(alpha = 0.15f), 135f, 270f, false, style = Stroke(sw, cap = StrokeCap.Round))
        drawArc(Brush.sweepGradient(colors), 135f, 270f * max(f, 0.02f), false, style = Stroke(sw, cap = StrokeCap.Round))
    }
}

/** Arrow points where the wind blows TO (meteorological direction + 180°). */
@Composable
private fun Compass(deg: Int?) {
    Canvas(Modifier.size(44.dp)) {
        val r = size.minDimension / 2
        drawCircle(Color.White.copy(alpha = 0.15f), r, style = Stroke(2.dp.toPx()))
        if (deg == null) return@Canvas
        rotate(((deg + 180) % 360).toFloat()) {
            val p = Path().apply {
                moveTo(center.x, center.y - r * 0.8f)
                lineTo(center.x + r * 0.28f, center.y + r * 0.45f)
                lineTo(center.x, center.y + r * 0.25f)
                lineTo(center.x - r * 0.28f, center.y + r * 0.45f)
                close()
            }
            drawPath(p, Glass.accent)
        }
    }
}
