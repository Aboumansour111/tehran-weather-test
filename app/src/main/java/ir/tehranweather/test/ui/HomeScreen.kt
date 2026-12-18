package ir.tehranweather.test.ui

import ir.tehranweather.test.data.IrimoBoard
import androidx.compose.runtime.setValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.material3.TextButton
import androidx.compose.runtime.remember

import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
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
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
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
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.selection.toggleable
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.KeyboardArrowDown
import androidx.compose.material.icons.filled.Menu
import androidx.compose.material.icons.filled.Star
import androidx.compose.material3.DrawerValue
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ModalDrawerSheet
import androidx.compose.material3.ModalNavigationDrawer
import androidx.compose.material3.NavigationDrawerItem
import androidx.compose.material3.NavigationDrawerItemDefaults
import androidx.compose.material3.rememberDrawerState
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.material3.pulltorefresh.PullToRefreshBox
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.clipPath
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.drawText
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import ir.tehranweather.test.ads.AdPlacement
import ir.tehranweather.test.data.DailyForecast
import ir.tehranweather.test.data.Digits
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
import kotlin.math.max
import kotlinx.coroutines.launch

fun todayIsoTehran(): String = SimpleDateFormat("yyyy-MM-dd", Locale.US)
    .apply { timeZone = TimeZone.getTimeZone("Asia/Tehran") }.format(Date())

private fun nowHourTehran(): Int = SimpleDateFormat("H", Locale.US)
    .apply { timeZone = TimeZone.getTimeZone("Asia/Tehran") }.format(Date()).toInt()

/** Day/night: the model's flag while fresh (< 90 min), else today's sunrise/sunset, else 6–18. */
fun isDay(s: WeatherSnapshot?): Boolean {
    val fresh = s != null && System.currentTimeMillis() - s.fetchedAtMillis < 90 * 60_000L
    if (fresh) s?.isDay?.let { return it }
    val h = nowHourTehran()
    val rise = s?.sunrise?.substringBefore(':')?.toIntOrNull() ?: 6
    val set = s?.sunset?.substringBefore(':')?.toIntOrNull() ?: 18
    return h in rise until set
}

fun skyOf(s: WeatherSnapshot?): Sky =
    if (s == null) Sky.CLEAR else WeatherCodes.sky(if (s.currentFromIrimo) s.condition else null, s.weatherCode)

/** Plain paper/ink card of the orsi design. */
@Composable
fun OrsiCard(modifier: Modifier = Modifier, padding: Int = 14, content: @Composable ColumnScope.() -> Unit) {
    val p = LocalOrsi.current
    Column(
        modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(22.dp))
            .background(p.card)
            .border(BorderStroke(1.dp, p.wood.copy(alpha = if (p.night) 0.30f else 0.16f)), RoundedCornerShape(22.dp))
            .padding(horizontal = padding.dp, vertical = 12.dp),
        content = content,
    )
}

@Composable
private fun CardTitle(text: String) {
    val p = LocalOrsi.current
    Text(
        text, color = p.ink, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold,
        modifier = Modifier.fillMaxWidth().padding(bottom = 2.dp),
    )
    LatticeRule(Modifier.padding(bottom = 8.dp))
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
    onOpenColdest: () -> Unit = {},
    onOpenWarmest: () -> Unit = {},
    onOpenDetails: () -> Unit = {},
    onOpenMap: () -> Unit = {},
    onOpenTrip: () -> Unit = {},
    onOpenRain6: () -> Unit = {},
    onOpenRain24: () -> Unit = {},
    onOpenRainRecord: () -> Unit = {},
    onOpenBoard: (Screen) -> Unit = {},
    warningsOn: Boolean = false,
    onWarnings: (Boolean) -> Unit = {},
) {
    val p = LocalOrsi.current
    val snap = state.snapshot
    val day = !p.night
    val sky = skyOf(snap)
    val drawer = rememberDrawerState(DrawerValue.Closed)
    val scope = rememberCoroutineScope()
    val reduceMotion = rememberReduceMotion()
    fun closeThen(action: () -> Unit) {
        scope.launch { if (reduceMotion) drawer.snapTo(DrawerValue.Closed) else drawer.close() }
        action()
    }
    val openDrawer: () -> Unit = {
        scope.launch { if (reduceMotion) drawer.snapTo(DrawerValue.Open) else drawer.open() }
    }
    // 0.11.0: system back closes an open drawer instead of leaving the app.
    androidx.activity.compose.BackHandler(enabled = drawer.isOpen) {
        scope.launch { if (reduceMotion) drawer.snapTo(DrawerValue.Closed) else drawer.close() }
    }
    ModalNavigationDrawer(
        drawerState = drawer,
        gesturesEnabled = drawer.isOpen,
        drawerContent = {
            ModalDrawerSheet(drawerContainerColor = p.bg, drawerContentColor = p.ink) {
                // 0.11.0: grouped drawer — titled groups, drawn glyphs in the orsi glass colours, lattice dividers.
                Column(
                    Modifier.statusBarsPadding().navigationBarsPadding().verticalScroll(rememberScrollState())
                        .padding(horizontal = 12.dp, vertical = 8.dp),
                ) {
                    Text(
                        UiText.APP_NAME, color = p.ink, fontFamily = Display, style = MaterialTheme.typography.headlineMedium,
                        modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp),
                    )
                    LatticeRule(Modifier.padding(horizontal = 12.dp), accent = Pane.AMBER)
                    val stationsC = if (p.night) Pane.EMERALD_LIGHT else Pane.EMERALD
                    val mapC = if (p.night) Pane.COBALT_LIGHT else Pane.COBALT
                    val recordsC = if (p.night) Pane.RED_LIGHT else Pane.RED
                    val aboutC = if (p.night) Pane.AMBER_LIGHT else Pane.WOOD
                    DrawerGroup(RainText.GROUP_STATIONS, first = true)
                    DrawerEntry(RainText.HOME, DrawerGlyph.HOME, stationsC, selected = true) { closeThen {} }
                    DrawerEntry(UiText.STATIONS, DrawerGlyph.STATIONS, stationsC) { closeThen(onOpenStations) }
                    DrawerEntry(UiText.DETAILS, DrawerGlyph.DETAILS, stationsC) { closeThen(onOpenDetails) }
                    DrawerGroup(RainText.GROUP_MAP_TRIP)
                    DrawerEntry(UiText.MAP, DrawerGlyph.MAP, mapC) { closeThen(onOpenMap) }
                    DrawerEntry(TripText.TRIP, DrawerGlyph.TRIP, mapC) { closeThen(onOpenTrip) }
                    DrawerEntry(BoardText.PHENOMENA, DrawerGlyph.BOLT, mapC) { closeThen { onOpenBoard(Screen.PHENOMENA) } }
                    DrawerGroup(RainText.GROUP_RECORDS)
                    DrawerEntry(UiText.COLDEST_NOW, DrawerGlyph.COLD, mapC) { closeThen(onOpenColdest) }
                    DrawerEntry(UiText.WARMEST_NOW, DrawerGlyph.WARM, recordsC) { closeThen(onOpenWarmest) }
                    DrawerEntry(BoardText.PROVINCE_TEMPS, DrawerGlyph.PROVINCE, recordsC) { closeThen { onOpenBoard(Screen.PROVINCE_TEMPS) } }
                    DrawerEntry(RainText.RAIN_6H, DrawerGlyph.RAIN6, mapC) { closeThen(onOpenRain6) }
                    DrawerEntry(RainText.RAIN_24H, DrawerGlyph.RAIN24, mapC) { closeThen(onOpenRain24) }
                    DrawerEntry(RainText.RECORD, DrawerGlyph.RECORD, recordsC) { closeThen(onOpenRainRecord) }
                    // 0.13.1: hidden while the organisation's city list is more than two days old (owner's decision, 2026-12-18).
                    if (IrimoBoard.cityRainShown(state.boardUi.cityRain, System.currentTimeMillis())) {
                        DrawerEntry(BoardText.CITY_RAIN, DrawerGlyph.CITY_RAIN, mapC) { closeThen { onOpenBoard(Screen.CITY_RAIN) } }
                    }
                    DrawerGroup(RainText.GROUP_SETTINGS)
                    Row(
                        Modifier.fillMaxWidth().clip(RoundedCornerShape(28.dp))
                            .toggleable(value = warningsOn, role = Role.Switch, onValueChange = onWarnings)
                            .padding(start = 16.dp, end = 12.dp, top = 6.dp, bottom = 6.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        DrawerIcon(DrawerGlyph.BELL, aboutC)
                        Spacer(Modifier.width(12.dp))
                        Text(TripText.WARNINGS, color = p.ink, style = MaterialTheme.typography.titleSmall, modifier = Modifier.weight(1f))
                        androidx.compose.material3.Switch(checked = warningsOn, onCheckedChange = null)
                    }
                    DrawerEntry(UiText.ABOUT, DrawerGlyph.ABOUT, aboutC) { closeThen(onOpenAbout) }
                    Spacer(Modifier.height(8.dp))
                }
            }
        },
    ) {
        HomeBody(state, snap, sky, day, onRefresh, openDrawer, onOpenStations, onOpenAbout, onToggleFavorite, onSource, onOpenPhenomena = { onOpenBoard(Screen.PHENOMENA) })
    }
}

/** Group title of the drawer: a lattice rule above (except the first) and a heading for TalkBack. */
@Composable
private fun DrawerGroup(title: String, first: Boolean = false) {
    val p = LocalOrsi.current
    if (!first) LatticeRule(Modifier.padding(horizontal = 12.dp, vertical = 4.dp))
    Text(
        title, color = p.inkDim, style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.Bold,
        modifier = Modifier.padding(start = 20.dp, end = 16.dp, top = 6.dp, bottom = 2.dp).semantics { heading() },
    )
}

@Composable
private fun DrawerEntry(label: String, glyph: DrawerGlyph, accent: Color, selected: Boolean = false, onClick: () -> Unit) {
    val p = LocalOrsi.current
    NavigationDrawerItem(
        label = { Text(label, color = p.ink, style = MaterialTheme.typography.titleSmall, fontWeight = if (selected) FontWeight.Bold else null, maxLines = 2) },
        icon = { DrawerIcon(glyph, accent) },
        selected = selected,
        onClick = onClick,
        colors = NavigationDrawerItemDefaults.colors(
            unselectedContainerColor = Color.Transparent,
            selectedContainerColor = accent.copy(alpha = if (p.night) 0.22f else 0.14f),
        ),
        modifier = Modifier.height(48.dp).semantics { if (selected) stateDescription = RainText.CURRENT },
    )
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun HomeBody(
    state: WeatherUiState,
    snap: WeatherSnapshot?,
    sky: Sky,
    day: Boolean,
    onRefresh: () -> Unit,
    onOpenMenu: () -> Unit,
    onOpenStations: () -> Unit,
    onOpenAbout: () -> Unit,
    onToggleFavorite: () -> Unit,
    onSource: (ForecastSource?) -> Unit,
    onOpenPhenomena: () -> Unit = {},
) {
    val p = LocalOrsi.current
    // 0.12.0: at most one small card, only when dust, a blizzard or hail was reported in this station's province.
    val alert = remember(state.boardUi.board, state.station) {
        val b = state.boardUi.board
        val st = state.station
        if (b == null || st == null || IrimoBoard.staleAt(b, System.currentTimeMillis())) null else IrimoBoard.alertFor(IrimoBoard.phenomena(b), st.province)
    }
    Box(Modifier.fillMaxSize().background(p.bg)) {
        PullToRefreshBox(isRefreshing = state.loading, onRefresh = onRefresh, modifier = Modifier.fillMaxSize()) {
            LazyColumn(
                Modifier.fillMaxSize().statusBarsPadding(),
                state = rememberLazyListState(),
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                item { TopBar(state, onOpenMenu, onOpenStations, onOpenAbout, onToggleFavorite) }
                item { Hero(state, sky, day) }
                alert?.let { a ->
                    item(key = "phenomenon_alert") {
                        OrsiCard(Modifier.padding(horizontal = 12.dp).clickable(onClick = onOpenPhenomena), padding = 10) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Box(Modifier.size(10.dp).clip(CircleShape).background(familyColor(a.kind.family)))
                                Spacer(Modifier.width(10.dp))
                                Text(BoardText.alert(a.kind.label, a.obs.station.nameFa), color = p.ink, style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.Bold, modifier = Modifier.weight(1f))
                                Text(BoardText.ALERT_MORE, color = p.inkDim, style = MaterialTheme.typography.labelMedium)
                            }
                        }
                    }
                }
                if (snap == null) {
                    item {
                        OrsiCard(Modifier.padding(horizontal = 12.dp)) {
                            Text(if (state.loading) UiText.LOADING else UiText.NO_DATA, color = p.ink, style = MaterialTheme.typography.bodyLarge)
                            if (!state.loading) {
                                Spacer(Modifier.height(12.dp))
                                OutlinedButton(onClick = onRefresh) { Text(UiText.RETRY, color = p.ink) }
                            }
                        }
                    }
                } else {
                    if (snap.hourly.count { it.tempC != null } >= 6) item { HourlyCard(snap.hourly, Modifier.padding(horizontal = 12.dp)) }
                    item { ForecastCard(snap, state.forecastSource, onSource, Modifier.padding(horizontal = 12.dp), state.station?.nameFa) }
                    item { Tiles(snap, Modifier.padding(horizontal = 12.dp)) }
                }
                item { AdSlot(AdPlacement.HOME_BOTTOM) }
                item { Spacer(Modifier.navigationBarsPadding().height(20.dp)) }
            }
        }
    }
}

@Composable
private fun TopBar(state: WeatherUiState, onOpenMenu: () -> Unit, onOpenStations: () -> Unit, onOpenAbout: () -> Unit, onToggleFavorite: () -> Unit) {
    val p = LocalOrsi.current
    val st = state.station
    val fav = st != null && st.id in state.favorites
    Row(Modifier.fillMaxWidth().padding(horizontal = 4.dp, vertical = 2.dp), verticalAlignment = Alignment.CenterVertically) {
        IconButton(onClick = onOpenMenu) { Icon(Icons.Filled.Menu, contentDescription = UiText.MENU, tint = p.ink) }
        Column(Modifier.weight(1f).clip(RoundedCornerShape(14.dp)).clickable(onClick = onOpenStations).padding(vertical = 4.dp, horizontal = 4.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(st?.nameFa ?: UiText.APP_NAME, color = p.ink, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold, maxLines = 1)
                Icon(Icons.Filled.KeyboardArrowDown, contentDescription = null, tint = p.ink, modifier = Modifier.size(20.dp))
            }
            Text(Jalali.formatIsoDateWithYear(todayIsoTehran()), color = p.inkDim, style = MaterialTheme.typography.labelSmall)
        }
        IconButton(onClick = onToggleFavorite) {
            Icon(Icons.Filled.Star, contentDescription = UiText.FAVORITES, tint = if (fav) p.panes[0].let { if (p.night) Pane.AMBER_LIGHT else it } else p.ink.copy(alpha = 0.28f))
        }
        IconButton(onClick = onOpenAbout) { Icon(Icons.Filled.Info, contentDescription = UiText.ABOUT, tint = p.ink) }
    }
}

// ---------------------------------------------------------------------------------------------
// Hero: arched sash window (اُرسی) drawn in a 358×330 design box, scaled to the screen width.
// ---------------------------------------------------------------------------------------------

private const val WIN_W = 358f
private const val WIN_H = 330f

/** y of the outer arch (quadratic 10,100 → ctrl 179,-20 → 348,100) at design-x [x]; x is linear in t. */
private fun archY(x: Float): Float {
    val t = ((x - 10f) / 338f).coerceIn(0f, 1f)
    return 100f - 240f * t + 240f * t * t
}

private fun DrawScope.drawOrsiWindow(p: Orsi, sky: Sky, day: Boolean, glow: Float) {
    val k = size.width / WIN_W
    fun o(x: Float, y: Float) = Offset(x * k, y * k)
    // Faint glass backing inside the arch
    val outline = Path().apply {
        moveTo(10f * k, 330f * k); lineTo(10f * k, 100f * k)
        quadraticTo(179f * k, -20f * k, 348f * k, 100f * k)
        lineTo(348f * k, 330f * k); close()
    }
    drawPath(outline, p.ink.copy(alpha = if (p.night) 0.05f else 0.03f))
    // Eight pointed lobes along the arch
    for (i in 0 until 8) {
        val x0 = 18f + i * 41f
        val x1 = 57f + i * 41f
        val xm = (x0 + x1) / 2f
        val apex = kotlin.math.min(archY(xm) + 7f, 78f)
        val rise = 104f - apex
        val lobe = Path().apply {
            moveTo(x0 * k, 104f * k)
            cubicTo(x0 * k, (104f - rise * 0.6f) * k, (xm - 6f) * k, (apex + rise * 0.22f) * k, xm * k, apex * k)
            cubicTo((xm + 6f) * k, (apex + rise * 0.22f) * k, x1 * k, (104f - rise * 0.6f) * k, x1 * k, 104f * k)
            close()
        }
        drawPath(lobe, p.panes[i % 4].copy(alpha = 0.9f))
    }
    // 3×4 grid of stained-glass panes; each is lit from above (light passing through), 0.10.1
    for (r in 0 until 3) for (c in 0 until 4) {
        val col = p.panes[(r * 3 + c) % 4]
        val top = o(18f + c * 82f, 108f + r * 70f)
        drawRect(
            Brush.verticalGradient(
                listOf(col.copy(alpha = if (p.night) 0.78f else 0.72f), col.copy(alpha = if (p.night) 0.95f else 0.92f)),
                startY = top.y, endY = top.y + 64f * k,
            ),
            topLeft = top, size = Size(76f * k, 64f * k),
        )
    }
    // Coloured light: warm amber on clear days, pale on overcast, cool lapis glow at night.
    run {
        val overcastLight = sky == Sky.CLOUDY || sky == Sky.RAIN || sky == Sky.STORM || sky == Sky.SNOW || sky == Sky.FOG || sky == Sky.DUST
        val light = when {
            !day -> Pane.COBALT_LIGHT.copy(alpha = 0.22f * glow)
            overcastLight -> Color.White.copy(alpha = 0.20f)
            else -> Color(0xFFFFE7B0).copy(alpha = 0.42f * glow)
        }
        clipPath(outline) {
            drawRect(Brush.radialGradient(listOf(light, Color.Transparent), o(270f, 150f), 230f * k), size = size)
        }
    }
    // Sun or moon behind the glass
    val overcast = sky == Sky.CLOUDY || sky == Sky.RAIN || sky == Sky.STORM || sky == Sky.SNOW || sky == Sky.FOG
    val c = o(270f, 150f)
    if (day) {
        val a = if (overcast) 0.55f else 1f
        drawCircle(Brush.radialGradient(listOf(Color(0xFFFFF3C4).copy(alpha = 0.55f * a * glow), Color.Transparent), c, 52f * k), 52f * k, c)
        drawCircle(Color(0xFFFFF3C4).copy(alpha = a), 26f * k, c)
    } else {
        drawCircle(Color(0xFFF4EFE6).copy(alpha = if (overcast) 0.6f else 1f), 22f * k, c)
        drawCircle(p.panes[0], 20f * k, o(280f, 143f))
        if (!overcast) listOf(70f to 128f, 120f to 196f, 205f to 132f, 318f to 210f, 52f to 250f).forEach { (x, y) ->
            drawCircle(Color.White.copy(alpha = 0.75f * glow), 1.6f * k, o(x, y))
        }
    }
    // Weather marks on the glass (static)
    when (sky) {
        Sky.RAIN, Sky.STORM -> for (j in 0 until 22) {
            val x = 26f + (j * 53f) % 316f
            val y = 112f + (j * 37f) % 190f
            drawLine(p.ink.copy(alpha = 0.22f), o(x, y), o(x - 4f, y + 14f), 1.6f * k, StrokeCap.Round)
        }
        Sky.SNOW -> for (j in 0 until 26) {
            drawCircle(Color.White.copy(alpha = 0.85f), 2.4f * k, o(24f + (j * 47f) % 320f, 112f + (j * 31f) % 196f))
        }
        else -> {}
    }
    // Walnut lattice (gereh): mullions between the panes with a khatam star at every joint
    val wood = p.wood
    for (c in 0..4) {
        val x = 15f + c * 82f
        drawLine(wood, o(x, 104f), o(x, 318f), 5f * k)
    }
    for (r in 0..3) {
        val y = 105f + r * 70f
        drawLine(wood, o(14f, y), o(344f, y), 5f * k)
    }
    for (c in 1..3) for (r in 1..2) {
        drawKhatam(o(15f + c * 82f, 105f + r * 70f), 9f * k, wood, 2.2f * k, fill = p.panes[(c + r) % 4])
    }
    // Frame and sill
    drawPath(outline, wood, style = Stroke(6f * k))
    drawRect(wood, topLeft = o(6f, 316f), size = Size(346f * k, 14f * k))
}

@Composable
private fun Hero(state: WeatherUiState, sky: Sky, day: Boolean) {
    val p = LocalOrsi.current
    val s = state.snapshot
    val reduceMotion = rememberReduceMotion()
    val glow: Float = if (reduceMotion) 1f else {
        val tr = rememberInfiniteTransition(label = "orsi")
        val v by tr.animateFloat(
            initialValue = 0.8f, targetValue = 1f,
            animationSpec = infiniteRepeatable(tween(4_000, easing = LinearEasing), RepeatMode.Reverse), label = "glow",
        )
        v
    }
    Box(Modifier.fillMaxWidth().padding(horizontal = 6.dp).aspectRatio(WIN_W / WIN_H)) {
        Canvas(Modifier.fillMaxSize()) { drawOrsiWindow(p, sky, day, glow) }
        Row(
            Modifier.align(Alignment.BottomCenter).padding(start = 22.dp, end = 22.dp, bottom = 24.dp).fillMaxWidth()
                .clip(RoundedCornerShape(18.dp)).background(p.bg.copy(alpha = 0.9f)).padding(horizontal = 16.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Column(Modifier.weight(1f)) {
                Text(s?.condition ?: if (state.loading) UiText.LOADING else "–", color = p.ink, fontSize = 20.sp, fontWeight = FontWeight.Bold, fontFamily = Vazir, maxLines = 1)
                if (s != null) {
                    val todayModel = s.daily.firstOrNull { it.date == todayIsoTehran() }
                    val line = listOfNotNull(
                        UiText.MIN + " " + Fmt.temp(s.todayMinC),
                        UiText.MAX + " " + Fmt.temp(s.todayMaxC),
                        todayModel?.precipProbability?.let { UiText.CHANCE + " " + Fmt.percent(it) },
                    ).joinToString(" · ")
                    Text(line, color = p.ink, style = MaterialTheme.typography.bodySmall, modifier = Modifier.padding(top = 2.dp))
                    state.details.details?.takeIf { it.stationId == state.station?.id }?.air?.aqi?.let { aqi ->
                        val band = ir.tehranweather.test.data.AqiBand.of(aqi)
                        Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.padding(top = 3.dp)) {
                            Box(Modifier.size(8.dp).clip(CircleShape).background(aqiColor(band)))
                            Spacer(Modifier.width(5.dp))
                            Text(UiText.AQI_SHORT + " " + Fmt.int(aqi) + (band?.let { " · " + it.label } ?: ""), color = p.ink, style = MaterialTheme.typography.bodySmall)
                        }
                    }
                    val sub = when {
                        state.offline -> UiText.OFFLINE
                        !s.currentFromIrimo -> UiText.ESTIMATE
                        s.observedAt != null -> UiText.UPDATED + " " + Digits.toPersian(s.observedAt)
                        else -> null
                    }
                    if (sub != null) Text(sub, color = p.inkFaint, style = MaterialTheme.typography.labelSmall, modifier = Modifier.padding(top = 4.dp))
                }
            }
            Text(Fmt.temp(s?.tempC), color = p.ink, fontFamily = Display, fontSize = 72.sp, lineHeight = 76.sp, maxLines = 1)
        }
    }
}

// ---------------------------------------------------------------------------------------------
// 48-hour meteogram: Catmull-Rom curve, gradient area, labelled points, hourly precipitation bars.
// ---------------------------------------------------------------------------------------------

@Composable
private fun HourlyCard(hours: List<HourlyPoint>, modifier: Modifier = Modifier) {
    val p = LocalOrsi.current
    val pts = hours.take(48)
    val known = pts.mapNotNull { it.tempC }
    if (known.size < 2) return
    val lo = known.min() - 1
    val hi = known.max() + 1
    val anyRain = MeteogramRain.anyRain(pts)
    // 0.10.0: bars use a rounded scale so the mm ruler reads exactly.
    val maxMm = MeteogramAxis.rainScale(MeteogramRain.scaleMm(pts))
    val tempTicks = MeteogramAxis.tempTicks(lo, hi)
    val rainTicks = MeteogramAxis.rainTicks(maxMm)
    val chartH = if (anyRain) 226.dp else 168.dp
    val axisStyle = TextStyle(color = p.ink.copy(alpha = 0.6f), fontFamily = Vazir, fontSize = 10.sp)
    val grid = p.ink.copy(alpha = if (p.night) 0.10f else 0.08f)
    val rainColor = if (p.night) Color(0xFF7CC8DC) else Color(0xFF6CB4C9)
    val axisRain = TextStyle(color = rainColor, fontFamily = Vazir, fontSize = 10.sp)
    val unitStyle = TextStyle(color = rainColor.copy(alpha = 0.85f), fontFamily = Vazir, fontSize = 8.sp)
    val measurer = rememberTextMeasurer()
    val tempStyle = TextStyle(color = p.ink, fontFamily = Vazir, fontSize = 12.sp, fontWeight = FontWeight.Bold)
    val hourStyle = TextStyle(color = p.ink.copy(alpha = 0.72f), fontFamily = Vazir, fontSize = 11.sp)
    val mmStyle = TextStyle(color = rainColor, fontFamily = Vazir, fontSize = 10.sp, fontWeight = FontWeight.Bold)
    val stepDp = 26.dp
    val edgeDp = 22.dp
    val probStyle = TextStyle(color = rainColor.copy(alpha = 0.9f), fontFamily = Vazir, fontSize = 9.sp)
    val line = if (p.night) p.warm else p.panes[1]
    OrsiCard(modifier, padding = 0) {
        Box(Modifier.padding(horizontal = 16.dp)) { CardTitle(UiText.HOURLY) }
        // RTL row: the first child (°C ruler) sits on the right next to "now", the mm ruler on the left.
        Row(Modifier.fillMaxWidth()) {
        Canvas(Modifier.width(30.dp).height(chartH)) {
            val g = MeteoGeom(size.height, anyRain, this)
            tempTicks.forEach { t ->
                val tl = measurer.measure(Fmt.temp(t), axisStyle)
                drawText(tl, topLeft = Offset((size.width - tl.size.width) / 2f, (g.y(t, lo, hi) - tl.size.height / 2f).coerceIn(0f, size.height - tl.size.height)))
            }
        }
        Box(Modifier.weight(1f).horizontalScroll(rememberScrollState())) {
            Canvas(Modifier.width(stepDp * (pts.size - 1) + edgeDp * 2).height(chartH)) {
                val step = stepDp.toPx()
                val edge = edgeDp.toPx()
                val g = MeteoGeom(size.height, anyRain, this)
                val hourH = g.hourH
                val rainH = g.rainH
                val top = g.top
                val bottom = g.bottom
                val span = max(hi - lo, 1.0)
                // Faint gridlines at the ruler ticks (temperature, and mm inside the rain band).
                tempTicks.forEach { t -> val gy = g.y(t, lo, hi); drawLine(grid, Offset(0f, gy), Offset(size.width, gy), 1.dp.toPx()) }
                if (anyRain) rainTicks.drop(1).forEach { mm -> val gy = g.rainY(mm, maxMm); drawLine(grid, Offset(0f, gy), Offset(size.width, gy), 1.dp.toPx()) }
                // Time flows right-to-left: "now" sits at the right edge.
                fun x(i: Int) = size.width - edge - i * step
                fun y(t: Double) = (bottom - (t - lo) / span * (bottom - top)).toFloat()
                val idx = pts.indices.filter { pts[it].tempC != null }
                val xs = FloatArray(idx.size) { x(idx[it]) }
                val ys = FloatArray(idx.size) { y(pts[idx[it]].tempC!!) }
                val curve = Path().apply {
                    moveTo(xs[0], ys[0])
                    Spline.segments(xs, ys).forEach { s -> cubicTo(s[0], s[1], s[2], s[3], s[4], s[5]) }
                }
                val area = Path().apply {
                    addPath(curve)
                    lineTo(xs.last(), bottom); lineTo(xs.first(), bottom); close()
                }
                drawPath(area, Brush.verticalGradient(listOf(p.curveFill.copy(alpha = 0.55f), p.curveFill.copy(alpha = 0f)), startY = top, endY = bottom))
                drawPath(curve, line, style = Stroke(3.dp.toPx(), cap = StrokeCap.Round))
                // Precipitation bars (mm) along the bottom, only where it rains.
                if (anyRain) {
                    val base = g.rainBase
                    drawLine(p.hairline, Offset(edge / 2, base), Offset(size.width - edge / 2, base), 1.dp.toPx())
                    val band = g.rainBand
                    pts.forEachIndexed { i, h ->
                        val f = MeteogramRain.barFraction(h.precipMm, maxMm)
                        if (f <= 0f) return@forEachIndexed
                        val bh = max(f * band, 2.dp.toPx())
                        drawRoundRect(
                            rainColor.copy(alpha = 0.85f), topLeft = Offset(x(i) - step * 0.3f, base - bh),
                            size = Size(step * 0.6f, bh), cornerRadius = CornerRadius(2.dp.toPx()),
                        )
                        if (MeteogramRain.showLabel(h.precipMm)) {
                            val tl = measurer.measure(Fmt.decimal1(h.precipMm!!), mmStyle)
                            drawText(tl, topLeft = Offset(x(i) - tl.size.width / 2f, base - bh - tl.size.height))
                        }
                    }
                    // Precipitation probability: small % labels at the labelled hours, just under the band top.
                    for (i in pts.indices step 3) {
                        val pr = pts[i].precipProbability
                        if (!MeteogramRain.showProb(pr)) continue
                        val tl = measurer.measure(Fmt.percent(pr), probStyle)
                        drawText(tl, topLeft = Offset(x(i) - tl.size.width / 2f, base - rainH))
                    }
                }
                // Labelled points every 3 hours
                for (i in pts.indices step 3) {
                    val cx = x(i)
                    val hl = measurer.measure(if (i == 0) UiText.NOW else Fmt.hourOf(pts[i].time), hourStyle)
                    drawText(hl, topLeft = Offset(cx - hl.size.width / 2f, size.height - hl.size.height))
                    val t = pts[i].tempC ?: continue
                    val cy = y(t)
                    val r = (if (i == 0) 5f else 3.5f).dp.toPx()
                    drawCircle(p.card, r, Offset(cx, cy))
                    drawCircle(line, r, Offset(cx, cy), style = Stroke(2.dp.toPx()))
                    val tl = measurer.measure(Fmt.temp(t), tempStyle)
                    drawText(tl, topLeft = Offset(cx - tl.size.width / 2f, cy - tl.size.height - 5.dp.toPx()))
                }
            }
        }
        Canvas(Modifier.width(30.dp).height(chartH)) {
            val g = MeteoGeom(size.height, anyRain, this)
            if (anyRain) {
                rainTicks.forEach { mm ->
                    val tl = measurer.measure(if (mm == 0.0) Digits.toPersian("0") else Fmt.decimal1(mm), axisRain)
                    drawText(tl, topLeft = Offset((size.width - tl.size.width) / 2f, (g.rainY(mm, maxMm) - tl.size.height / 2f).coerceIn(0f, size.height - tl.size.height)))
                }
                val ul = measurer.measure(UiText.MM, unitStyle)
                drawText(ul, topLeft = Offset((size.width - ul.size.width) / 2f, g.rainBase - g.rainBand - ul.size.height - 12.dp.toPx()))
            } else {
                // No rain in 48 h: the left ruler repeats the °C scale so both edges stay readable.
                tempTicks.forEach { t ->
                    val tl = measurer.measure(Fmt.temp(t), axisStyle)
                    drawText(tl, topLeft = Offset((size.width - tl.size.width) / 2f, (g.y(t, lo, hi) - tl.size.height / 2f).coerceIn(0f, size.height - tl.size.height)))
                }
            }
        }
        }
        if (anyRain) {
            Row(Modifier.padding(horizontal = 16.dp, vertical = 4.dp), verticalAlignment = Alignment.CenterVertically) {
                Box(Modifier.size(width = 10.dp, height = 8.dp).clip(RoundedCornerShape(2.dp)).background(rainColor))
                Spacer(Modifier.width(6.dp))
                Text(UiText.HOURLY_PRECIP, color = p.inkDim, style = MaterialTheme.typography.labelSmall)
                // The model gives no precipitation probability; this legend shows only when some hour has one.
                if (pts.any { MeteogramRain.showProb(it.precipProbability) }) {
                    Spacer(Modifier.width(12.dp))
                    Text(UiText.HOURLY_PROB, color = rainColor, style = MaterialTheme.typography.labelSmall)
                }
            }
        } else {
            Text(
                UiText.NO_RAIN_48H, color = p.inkDim, style = MaterialTheme.typography.labelSmall,
                modifier = Modifier.padding(horizontal = 16.dp, vertical = 4.dp),
            )
        }
        Spacer(Modifier.height(4.dp))
    }
}

/** Shared vertical geometry of the meteogram canvas and its two rulers (same height, same mapping). */
private class MeteoGeom(height: Float, anyRain: Boolean, d: androidx.compose.ui.unit.Density) {
    val hourH = with(d) { 18.dp.toPx() }
    val rainH = if (anyRain) with(d) { 44.dp.toPx() } else 0f
    val top = with(d) { 22.dp.toPx() }
    val bottom = height - hourH - rainH - with(d) { 8.dp.toPx() }
    val rainBase = height - hourH - with(d) { 4.dp.toPx() }
    val rainBand = rainH - with(d) { 14.dp.toPx() }
    fun y(t: Double, lo: Double, hi: Double): Float = (bottom - (t - lo) / max(hi - lo, 1.0) * (bottom - top)).toFloat()
    fun rainY(mm: Double, scale: Double): Float = rainBase - (mm / scale).coerceIn(0.0, 1.0).toFloat() * rainBand
}

// ---------------------------------------------------------------------------------------------
// Daily forecast with the three source tabs inside the card.
// ---------------------------------------------------------------------------------------------

@Composable
private fun SourceTabs(selected: ForecastSource?, onSource: (ForecastSource?) -> Unit) {
    val p = LocalOrsi.current
    val items = listOf<Pair<ForecastSource?, String>>(
        ForecastSource.IRIMO to UiText.SOURCE_IRIMO,
        ForecastSource.MODEL to UiText.SOURCE_MODEL,
        null to UiText.COMPARE,
    )
    Row(
        Modifier.fillMaxWidth().clip(RoundedCornerShape(14.dp)).background(p.ink.copy(alpha = 0.07f)).padding(4.dp),
        horizontalArrangement = Arrangement.spacedBy(4.dp),
    ) {
        val scale = LocalDensity.current.fontScale
        // Cap growth so the three labels always fit one pill row at font scale 1.0–1.3.
        val fs = (13f * kotlin.math.min(scale, 1.1f) / scale).sp
        items.forEach { (src, label) ->
            val on = src == selected
            Box(
                Modifier.weight(if (src == ForecastSource.IRIMO) 1.35f else 1f).clip(RoundedCornerShape(12.dp))
                    .background(if (on) p.panes[0] else Color.Transparent)
                    .clickable { onSource(src) }
                    .padding(vertical = 8.dp, horizontal = 2.dp),
                contentAlignment = Alignment.Center,
            ) {
                Text(
                    label, color = if (on) p.onPane else p.ink, style = MaterialTheme.typography.labelLarge,
                    fontWeight = if (on) FontWeight.Bold else FontWeight.Medium,
                    fontSize = fs, maxLines = 1, softWrap = false, textAlign = TextAlign.Center, modifier = Modifier.fillMaxWidth(),
                )
            }
        }
    }
}

@Composable
private fun ForecastCard(s: WeatherSnapshot, source: ForecastSource?, onSource: (ForecastSource?) -> Unit, modifier: Modifier, stationName: String? = null) {
    val p = LocalOrsi.current
    val days = ForecastMerge.merge(s.irimoForecast, s.daily, todayIsoTehran())
    val range = ForecastMerge.range(days)
    OrsiCard(modifier) {
        CardTitle(UiText.FORECAST)
        SourceTabs(source, onSource)
        val shown = when (source) {
            ForecastSource.IRIMO -> days.filter { it.irimo != null }
            ForecastSource.MODEL -> days.filter { it.model != null }
            null -> days
        }
        if (shown.isEmpty() || range == null) {
            Text(
                if (source == ForecastSource.MODEL) UiText.NO_MODEL_FORECAST else UiText.NO_IRIMO_FORECAST,
                color = p.inkDim, style = MaterialTheme.typography.bodyMedium, modifier = Modifier.padding(top = 12.dp),
            )
            return@OrsiCard
        }
        if (source == null) {
            Row(Modifier.fillMaxWidth().padding(top = 10.dp), horizontalArrangement = Arrangement.Center, verticalAlignment = Alignment.CenterVertically) {
                Legend(p.warm, UiText.SOURCE_IRIMO)
                Spacer(Modifier.width(16.dp))
                Legend(p.cool, UiText.SOURCE_MODEL)
            }
        }
        Spacer(Modifier.height(8.dp))
        val today = todayIsoTehran()
        shown.forEach { d -> DayRow(d, source, range, d.date == today) }
        // 0.12.0: copy or share the organisation's forecast text (never the model's numbers).
        ShareText.forecast(stationName, s.irimoForecast)?.let { text -> if (source != ForecastSource.MODEL) ShareRow(text) }
    }
}

@Composable
private fun ShareRow(text: String) {
    val p = LocalOrsi.current
    val ctx = androidx.compose.ui.platform.LocalContext.current
    var copied by remember { mutableStateOf(false) }
    Row(Modifier.fillMaxWidth().padding(top = 8.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        TextButton(onClick = {
            val cm = ctx.getSystemService(android.content.Context.CLIPBOARD_SERVICE) as? android.content.ClipboardManager
            cm?.setPrimaryClip(android.content.ClipData.newPlainText(ShareText.TITLE, text))
            copied = true
        }) { Text(if (copied) ShareText.COPIED else ShareText.COPY, color = p.ink) }
        TextButton(onClick = {
            val send = android.content.Intent(android.content.Intent.ACTION_SEND).apply { type = "text/plain"; putExtra(android.content.Intent.EXTRA_TEXT, text) }
            runCatching { ctx.startActivity(android.content.Intent.createChooser(send, ShareText.SHARE)) }
        }) { Text(ShareText.SHARE, color = p.ink) }
    }
}

@Composable
private fun Legend(color: Color, label: String) {
    val p = LocalOrsi.current
    Box(Modifier.size(8.dp).clip(CircleShape).background(color))
    Spacer(Modifier.width(6.dp))
    Text(label, color = p.inkDim, style = MaterialTheme.typography.labelSmall)
}

/** Caption for one day row on the selected tab; the amount always comes from the model's daily total. */
internal fun dayCaption(irimo: IrimoDay?, model: DailyForecast?, source: ForecastSource?): String? {
    val modelCond = model?.weatherCode?.let(WeatherCodes::persian)
    return when (source) {
        // 0.10.1 bug fix: IRIMO's daily bulletin has no precipitation amount, so the IRIMO tab shows IRIMO's own
        // wording only (0.10.0 wrongly appended the model's mm here).
        ForecastSource.IRIMO -> DayCaption.build(irimo?.condition, null, null, null)
        ForecastSource.MODEL -> DayCaption.build(modelCond, model?.precipProbability, model?.precipSumMm, model?.snowfallSumCm)
        // Compare: IRIMO's wording, then the model's amounts explicitly labelled with their source.
        null -> {
            val amounts = DayCaption.build(null, model?.precipProbability, model?.precipSumMm, model?.snowfallSumCm)
                ?.takeIf { it.isNotBlank() }?.let { ForecastSource.MODEL.label + ": " + it }
            listOfNotNull(irimo?.condition?.takeIf { it.isNotBlank() } ?: modelCond, amounts).joinToString(" · ").ifBlank { null }
        }
    }
}

@Composable
private fun DayRow(d: MergedDay, source: ForecastSource?, range: Pair<Double, Double>, isToday: Boolean) {
    val p = LocalOrsi.current
    val formatted = Jalali.formatIsoDate(d.date)
    val dayName = if (isToday) UiText.TODAY else formatted.substringBefore(' ')
    val dateNum = formatted.substringAfter(' ')
    val irimo: IrimoDay? = d.irimo
    val model: DailyForecast? = d.model
    val sky = when (source) {
        ForecastSource.MODEL -> WeatherCodes.skyOfCode(model?.weatherCode) ?: Sky.CLEAR
        else -> WeatherCodes.sky(irimo?.condition, model?.weatherCode)
    }
    Column(Modifier.fillMaxWidth()) {
        Box(Modifier.fillMaxWidth().height(1.dp).background(p.hairline))
        Row(Modifier.padding(top = 9.dp, bottom = 4.dp), verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.width(64.dp)) {
                Text(dayName, color = p.ink, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                Text(dateNum, color = p.inkFaint, style = MaterialTheme.typography.labelSmall)
            }
            WeatherGlyph(sky, true, Modifier.size(28.dp), cloud = p.ink.copy(alpha = if (p.night) 0.75f else 0.55f), moonCutout = p.card)
            Spacer(Modifier.width(8.dp))
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(5.dp)) {
                if (source != ForecastSource.MODEL && irimo != null) RangeRow(irimo.minC, irimo.maxC, range, p.warm)
                if (source != ForecastSource.IRIMO && model != null) RangeRow(model.minC, model.maxC, range, p.cool)
            }
        }
        val caption = dayCaption(irimo, model, source)
        if (caption != null) {
            Text(caption, color = p.inkDim, style = MaterialTheme.typography.labelSmall, modifier = Modifier.padding(start = 72.dp, bottom = 6.dp))
        } else Spacer(Modifier.height(6.dp))
    }
}

/** min · [bar on shared scale] · max. Layout mirrors in RTL, so warmer is to the left. */
@Composable
private fun RangeRow(lowT: Double?, highT: Double?, range: Pair<Double, Double>, tint: Color) {
    val p = LocalOrsi.current
    Row(verticalAlignment = Alignment.CenterVertically) {
        Text(Fmt.temp(lowT), color = p.inkDim, style = MaterialTheme.typography.labelMedium, modifier = Modifier.width(32.dp), textAlign = TextAlign.Center)
        BoxWithConstraints(Modifier.weight(1f).height(8.dp).clip(CircleShape).background(p.track)) {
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
                        .background(tint),
                )
            }
        }
        Text(Fmt.temp(highT), color = p.ink, style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.Bold, modifier = Modifier.width(32.dp), textAlign = TextAlign.Center)
    }
}

// ---------------------------------------------------------------------------------------------
// Index tiles
// ---------------------------------------------------------------------------------------------

@Composable
private fun Tiles(s: WeatherSnapshot, modifier: Modifier) {
    val p = LocalOrsi.current
    val accents = if (p.night) listOf(p.cool, Pane.AMBER_LIGHT, p.warm, Pane.EMERALD_LIGHT) else listOf(p.panes[2], p.panes[0], p.panes[3], p.panes[1])
    val items = buildList {
        add(Triple(UiText.HUMIDITY, Fmt.percent(s.humidity), null))
        add(Triple(UiText.WIND, Fmt.windKmh(s.windKmh), Fmt.windDir(s.windDirDeg).ifEmpty { null }))
        add(Triple(UiText.FEELS_LIKE, Fmt.temp(s.feelsLikeC), null))
        add(Triple(UiText.VISIBILITY, Fmt.visibility(s.visibilityM), null))
        if (s.sunrise != null || s.sunset != null) add(Triple(UiText.SUN, Fmt.clock(s.sunrise) + "  ↑", Fmt.clock(s.sunset) + "  ↓"))
        if (s.rainMm != null) add(Triple(UiText.RAIN, Fmt.mm(s.rainMm), null))
    }
    Column(modifier, verticalArrangement = Arrangement.spacedBy(10.dp)) {
        items.chunked(2).forEachIndexed { row, pair ->
            Row(Modifier.height(IntrinsicSize.Min), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                pair.forEachIndexed { j, (title, value, sub) ->
                    Tile(title, value, sub, accents[(row * 2 + j) % accents.size], Modifier.weight(1f).fillMaxHeight())
                }
                if (pair.size == 1) Spacer(Modifier.weight(1f))
            }
        }
    }
}

@Composable
private fun Tile(title: String, value: String, sub: String?, accent: Color, modifier: Modifier) {
    val p = LocalOrsi.current
    Row(modifier.clip(RoundedCornerShape(16.dp)).background(p.card).border(BorderStroke(1.dp, p.hairline), RoundedCornerShape(16.dp))) {
        // Coloured strip on the start (right, in RTL) edge.
        Box(Modifier.width(4.dp).fillMaxHeight().background(accent))
        Column(Modifier.weight(1f).padding(12.dp)) {
            Text(title, color = p.inkDim, style = MaterialTheme.typography.labelSmall)
            Text(value, color = p.ink, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
            if (!sub.isNullOrEmpty()) Text(sub, color = p.inkFaint, style = MaterialTheme.typography.labelSmall)
        }
    }
}
