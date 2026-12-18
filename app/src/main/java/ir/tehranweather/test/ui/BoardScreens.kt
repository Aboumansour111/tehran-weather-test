package ir.tehranweather.test.ui

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.material3.OutlinedButton
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.calculateCentroid
import androidx.compose.foundation.gestures.calculatePan
import androidx.compose.foundation.gestures.calculateZoom
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.positionChanged
import androidx.compose.foundation.horizontalScroll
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
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import ir.tehranweather.test.ads.AdPlacement
import ir.tehranweather.test.data.IrimoBoard
import ir.tehranweather.test.data.NationalMap
import ir.tehranweather.test.data.ProvinceShapes
import ir.tehranweather.test.data.RainIntensity
import ir.tehranweather.test.data.Station

/** 0.12.0 strings of the organisation's boards; BoardTextTest applies the UI wording rules. */
object BoardText {
    const val PHENOMENA = "پدیده‌های جوی"
    const val PROVINCE_TEMPS = "دمای استان‌ها"
    const val CITY_RAIN = "بارش لحظه‌ای شهرها"
    const val ALL = "همه"
    const val LIST = "فهرست"
    const val MAP = "نقشه"
    const val TAB_PROVINCES = "رتبهٔ استان‌ها"
    const val TAB_MINMAX = "کمینه و بیشینه"
    const val WARMEST = "گرم‌ترین"
    const val COLDEST = "سردترین"
    const val MIN = "کمینه"
    const val MAX = "بیشینه"
    const val LOADING = "در حال دریافت گزارش ایستگاه‌ها…"
    const val ERROR = "دریافت گزارش ایستگاه‌ها ممکن نشد."
    const val REFRESH_FAILED = "تازه‌سازی ممکن نشد؛ آخرین گزارش دریافت‌شده نمایش داده می‌شود."
    const val CITY_STALE = "سازمان این فهرست را تازه نکرده است؛ زمان ثبت پایین صفحه آمده است."
    const val STALE = "آخرین گزارش ایستگاه‌ها کهنه است؛ کمی بعد دوباره بررسی کنید."
    const val NO_PHENOMENA = "در ساعت گذشته پدیدهٔ جوی مهمی گزارش نشده است."
    const val NO_CITY_RAIN = "اکنون بارشی در شهرها ثبت نشده است."
    const val PHENOMENA_NOTE = "پدیدهٔ هوای حاضر در آخرین گزارش هر ایستگاه، ساعت گذشته · سازمان هواشناسی"
    const val TEMPS_NOTE = "دمای آخرین گزارش و کمینه و بیشینهٔ گزارش‌شدهٔ ایستگاه‌ها · سازمان هواشناسی"
    const val CITY_NOTE = "مجموع بارش ثبت‌شده در شهرها، از بیشترین به کمترین · سازمان هواشناسی"
    const val ALERT_MORE = "جزئیات"

    fun stations(n: Int): String = Fmt.int(n) + " ایستگاه"
    fun alert(label: String, station: String): String = "$label در $station گزارش شد"

    val all: List<String> get() = listOf(
        PHENOMENA, PROVINCE_TEMPS, CITY_RAIN, ALL, LIST, MAP, TAB_PROVINCES, TAB_MINMAX, WARMEST, COLDEST, MIN, MAX,
        LOADING, ERROR, REFRESH_FAILED, CITY_STALE, STALE, NO_PHENOMENA, NO_CITY_RAIN, PHENOMENA_NOTE, TEMPS_NOTE, CITY_NOTE, ALERT_MORE, stations(3), alert("مه", "اراک"),
    ) + IrimoBoard.Family.entries.map { it.label } + RainIntensity.LABELS
}

/** City rain older than this is flagged as not refreshed by the source. */
private const val CITY_STALE_MS = 24L * 60 * 60 * 1000

/** Glass colour of a phenomenon group; AA on the card by day and by night (used for dots and chips, text stays ink). */
@Composable
internal fun familyColor(f: IrimoBoard.Family): Color {
    val n = LocalOrsi.current.night
    return when (f) {
        IrimoBoard.Family.DUST, IrimoBoard.Family.SQUALL -> if (n) Pane.AMBER_LIGHT else Pane.AMBER
        IrimoBoard.Family.SNOW, IrimoBoard.Family.FREEZING -> if (n) Pane.COBALT_LIGHT else Pane.COBALT
        IrimoBoard.Family.HAIL, IrimoBoard.Family.THUNDER -> if (n) Pane.RED_LIGHT else Pane.RED
        IrimoBoard.Family.FOG -> LocalOrsi.current.inkDim
        IrimoBoard.Family.RAIN -> if (n) Pane.EMERALD_LIGHT else Pane.EMERALD
    }
}

@Composable
private fun Chip(text: String, on: Boolean, dot: Color? = null, onClick: () -> Unit) {
    val p = LocalOrsi.current
    Row(
        Modifier.clip(RoundedCornerShape(16.dp)).background(if (on) p.panes[0] else p.card)
            .clickable(onClick = onClick).semantics { role = Role.Tab; selected = on }
            .padding(horizontal = 12.dp, vertical = 6.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        if (dot != null) { Box(Modifier.size(8.dp).clip(CircleShape).background(dot)); Spacer(Modifier.width(6.dp)) }
        Text(text, color = if (on) p.onPane else p.ink, style = MaterialTheme.typography.labelLarge)
    }
}

/** «پدیده‌های جوی»: group filter, list or map of the stations that reported a phenomenon in the last hour. */
@Composable
fun PhenomenaScreen(state: WeatherUiState, onBack: () -> Unit, onReload: () -> Unit, onSelect: (Station) -> Unit) {
    val p = LocalOrsi.current
    val ui = state.boardUi
    val all = remember(ui.board) { ui.board?.let { IrimoBoard.phenomena(it) } ?: emptyList() }
    var filter by rememberSaveable { mutableStateOf<String?>(null) }
    var onMap by rememberSaveable { mutableStateOf(false) }
    val shown = all.filter { filter == null || it.kind.family.name == filter }
    val present = IrimoBoard.Family.entries.filter { f -> all.any { it.kind.family == f } }
    Column(Modifier.fillMaxSize().background(p.bg).statusBarsPadding()) {
        RainHeader(BoardText.PHENOMENA, ui.loading, onBack, onReload)
        if (all.isNotEmpty()) {
            Row(Modifier.horizontalScroll(rememberScrollState()).padding(horizontal = 12.dp, vertical = 6.dp), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                Chip(BoardText.ALL + " (" + Fmt.int(all.size) + ")", filter == null) { filter = null }
                present.forEach { f ->
                    Chip(f.label + " (" + Fmt.int(all.count { it.kind.family == f }) + ")", filter == f.name, familyColor(f)) { filter = f.name }
                }
            }
            Row(Modifier.padding(horizontal = 12.dp), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                Chip(BoardText.LIST, !onMap) { onMap = false }
                Chip(BoardText.MAP, onMap) { onMap = true }
            }
        }
        LazyColumn(Modifier.fillMaxSize(), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            item { Spacer(Modifier.height(2.dp)) }
            when {
                ui.board == null && (ui.loading || !ui.error) -> item { BoardLoading() }
                ui.board == null -> item { RainNotice(BoardText.ERROR, onReload) }
                else -> {
                    if (ui.error) item { RainNotice(BoardText.REFRESH_FAILED, onReload) }
                    if (IrimoBoard.staleAt(ui.board, System.currentTimeMillis())) item { RainNotice(BoardText.STALE, null) }
                    if (all.isEmpty()) item { RainNotice(BoardText.NO_PHENOMENA, null) }
                    else if (onMap) item { PhenomenaMap(shown, Modifier.padding(horizontal = 12.dp)) }
                    else {
                        shown.forEachIndexed { i, ph ->
                            item(key = "ph_" + ph.obs.station.id) {
                                OrsiCard(Modifier.padding(horizontal = 12.dp).clickable { onSelect(ph.obs.station) }, padding = 10) {
                                    Row(verticalAlignment = Alignment.CenterVertically) {
                                        Box(Modifier.size(10.dp).clip(CircleShape).background(familyColor(ph.kind.family)))
                                        Spacer(Modifier.width(10.dp))
                                        Column(Modifier.weight(1f)) {
                                            Text(ph.kind.label, color = p.ink, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                                            Text(ph.obs.station.nameFa + "، " + ph.obs.station.province, color = p.inkDim, style = MaterialTheme.typography.bodySmall)
                                        }
                                        Text(Fmt.temp(ph.obs.t), color = p.ink, style = MaterialTheme.typography.titleSmall)
                                    }
                                }
                            }
                            if (i == 4 && shown.size > 6) item(key = "ad") { AdSlot(AdPlacement.PHENOMENA_LIST) }
                        }
                    }
                    item { RainFoot(ui.fetchedAtMillis, ui.board.newestMillis, ui.offline, BoardText.PHENOMENA_NOTE) }
                }
            }
            item { Spacer(Modifier.navigationBarsPadding().height(16.dp)) }
        }
    }
}

@Composable
private fun BoardLoading() {
    val p = LocalOrsi.current
    OrsiCard(Modifier.padding(horizontal = 12.dp)) {
        Text(BoardText.LOADING, color = p.ink, style = MaterialTheme.typography.bodyMedium)
        Spacer(Modifier.height(10.dp))
        LatticeLoading(progress = null)
    }
}

/**
 * Province outlines with one dot per reporting station; a tap names the nearest dot under the map.
 * 0.13.0: pinch or double-tap to zoom, drag to pan (like the national map); a reset button appears when zoomed.
 */
@Composable
private fun PhenomenaMap(list: List<IrimoBoard.Phenomenon>, modifier: Modifier) {
    val p = LocalOrsi.current
    val ctx = LocalContext.current
    val provinces = remember { runCatching { ProvinceShapes.parse(ctx.assets.open(ProvinceShapes.ASSET).bufferedReader().readText()) }.getOrDefault(emptyList()) }
    var picked by remember(list) { mutableStateOf<IrimoBoard.Phenomenon?>(list.firstOrNull()) }
    val colors = IrimoBoard.Family.entries.associateWith { familyColor(it) }
    val pts = remember(list) { list.mapNotNull { ph -> val la = ph.obs.station.lat; val lo = ph.obs.station.lon; if (la == null || lo == null) null else ph to NationalMap.project(la, lo) } }
    var scale by remember { mutableFloatStateOf(1f) }
    var offset by remember { mutableStateOf(Offset.Zero) }
    var box by remember { mutableStateOf(androidx.compose.ui.geometry.Size.Zero) }
    fun clampOffset(o: Offset, sc: Float): Offset = Offset(o.x.coerceIn(box.width * (1 - sc), 0f), o.y.coerceIn(box.height * (1 - sc), 0f))
    OrsiCard(modifier, padding = 8) {
        Box(Modifier.fillMaxWidth()) {
            Canvas(
                Modifier.fillMaxWidth().aspectRatio(NationalMap.aspect).clip(RoundedCornerShape(12.dp))
                    .semantics { contentDescription = BoardText.PHENOMENA }
                    .onSizeChanged { box = androidx.compose.ui.geometry.Size(it.width.toFloat(), it.height.toFloat()) }
                    .pointerInput(Unit) {
                        // 0.14.0: the map is inside the list. Two fingers, or any drag while zoomed in, belong to the map:
                        // they are taken in the Initial pass so the list never scrolls under them. At the first size a
                        // one-finger drag still scrolls the page (so a big map never traps the list).
                        awaitEachGesture {
                            awaitFirstDown(requireUnconsumed = false)
                            do {
                                val event = awaitPointerEvent(PointerEventPass.Initial)
                                val fingers = event.changes.count { it.pressed }
                                if (fingers > 1 || scale > 1f) {
                                    val zoom = event.calculateZoom()
                                    val pan = event.calculatePan()
                                    val centroid = event.calculateCentroid(useCurrent = false)
                                    if (zoom != 1f || pan != Offset.Zero) {
                                        val ns = (scale * zoom).coerceIn(1f, 6f)
                                        val k = ns / scale
                                        offset = clampOffset((offset - centroid) * k + centroid + pan, ns)
                                        scale = ns
                                    }
                                    event.changes.forEach { if (it.positionChanged()) it.consume() }
                                }
                            } while (event.changes.any { it.pressed })
                        }
                    }
                    .pointerInput(pts) {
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
                                val lim = 0.0025f / (scale * scale)
                                pts.minByOrNull { (_, xy) -> (xy.first - fx) * (xy.first - fx) + (xy.second - fy) * (xy.second - fy) }
                                    ?.takeIf { (_, xy) -> (xy.first - fx) * (xy.first - fx) + (xy.second - fy) * (xy.second - fy) < lim }
                                    ?.let { picked = it.first }
                            },
                        )
                    },
            ) {
                val w = size.width
                val h = size.height
                fun at(fx: Float, fy: Float) = Offset(fx * w * scale + offset.x, fy * h * scale + offset.y)
                provinces.forEach { pr ->
                    val path = Path()
                    pr.rings.forEach { r ->
                        for (i in 0 until r.size / 2) {
                            val (fx, fy) = NationalMap.project(r[2 * i + 1], r[2 * i])
                            val o = at(fx, fy)
                            if (i == 0) path.moveTo(o.x, o.y) else path.lineTo(o.x, o.y)
                        }
                        path.close()
                    }
                    drawPath(path, p.track.copy(alpha = 0.08f))
                    drawPath(path, p.inkFaint.copy(alpha = 0.5f), style = Stroke(width = 1f * scale.coerceAtMost(2f)))
                }
                pts.forEach { (ph, xy) ->
                    val c = colors.getValue(ph.kind.family)
                    val o = at(xy.first, xy.second)
                    drawCircle(p.card, radius = 7.dp.toPx(), center = o)
                    drawCircle(c, radius = 5.dp.toPx(), center = o)
                }
                picked?.let { ph -> pts.firstOrNull { it.first == ph }?.let { (_, xy) -> drawCircle(p.ink, 9.dp.toPx(), at(xy.first, xy.second), style = Stroke(2.dp.toPx())) } }
            }
            if (scale > 1.01f) {
                OutlinedButton(
                    onClick = { scale = 1f; offset = Offset.Zero },
                    modifier = Modifier.align(Alignment.TopStart).padding(6.dp),
                ) { Text(UiText.RESET_ZOOM, color = p.ink, style = MaterialTheme.typography.labelMedium) }
            }
        }
        picked?.let { Text(it.kind.label + " · " + it.obs.station.nameFa, color = p.ink, style = MaterialTheme.typography.bodyMedium, modifier = Modifier.padding(top = 6.dp)) }
    }
}

/** «دمای استان‌ها»: provinces ranked by their warmest station, and every station's minimum and maximum. */
@Composable
fun ProvinceTempsScreen(state: WeatherUiState, onBack: () -> Unit, onReload: () -> Unit, onSelect: (Station) -> Unit) {
    val p = LocalOrsi.current
    val ui = state.boardUi
    var tab by rememberSaveable { mutableStateOf(0) }
    val ranked = remember(ui.board) { ui.board?.let { IrimoBoard.provinceTemps(it) } ?: emptyList() }
    val minmax = remember(ui.board) { ui.board?.let { IrimoBoard.minMaxByProvince(it) } ?: emptyList() }
    Column(Modifier.fillMaxSize().background(p.bg).statusBarsPadding()) {
        RainHeader(BoardText.PROVINCE_TEMPS, ui.loading, onBack, onReload)
        Row(Modifier.padding(horizontal = 12.dp, vertical = 6.dp), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            Chip(BoardText.TAB_PROVINCES, tab == 0) { tab = 0 }
            Chip(BoardText.TAB_MINMAX, tab == 1) { tab = 1 }
        }
        LazyColumn(Modifier.fillMaxSize(), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            when {
                ui.board == null && (ui.loading || !ui.error) -> item { BoardLoading() }
                ui.board == null -> item { RainNotice(BoardText.ERROR, onReload) }
                tab == 0 -> {
                    if (ui.error) item { RainNotice(BoardText.REFRESH_FAILED, onReload) }
                    if (IrimoBoard.staleAt(ui.board, System.currentTimeMillis())) item { RainNotice(BoardText.STALE, null) }
                    ranked.forEachIndexed { i, pt ->
                        item(key = "pt_" + pt.province) {
                            OrsiCard(Modifier.padding(horizontal = 12.dp), padding = 10) {
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    Text(Fmt.int(i + 1), color = p.inkDim, style = MaterialTheme.typography.titleSmall, modifier = Modifier.width(28.dp))
                                    Text(pt.province, color = p.ink, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold, modifier = Modifier.weight(1f).semantics { heading() })
                                    Text(BoardText.stations(pt.stations), color = p.inkDim, style = MaterialTheme.typography.labelSmall)
                                }
                                pt.warmestNow?.let { PickRow(BoardText.WARMEST, it, onSelect) }
                                pt.coldestNow?.takeIf { it.station.id != pt.warmestNow?.station?.id }?.let { PickRow(BoardText.COLDEST, it, onSelect) }
                            }
                        }
                        if (i == 2 && ranked.size > 4) item(key = "ad") { AdSlot(AdPlacement.PROVINCE_TEMPS_LIST) }
                    }
                    item { RainFoot(ui.fetchedAtMillis, ui.board.newestMillis, ui.offline, BoardText.TEMPS_NOTE) }
                }
                else -> {
                    if (ui.error) item { RainNotice(BoardText.REFRESH_FAILED, onReload) }
                    minmax.forEachIndexed { i, (prov, list) ->
                        item(key = "mm_" + prov) {
                            OrsiCard(Modifier.padding(horizontal = 12.dp), padding = 10) {
                                Text(prov, color = p.ink, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold, modifier = Modifier.semantics { heading() })
                                list.forEach { o ->
                                    Row(Modifier.fillMaxWidth().clickable { onSelect(o.station) }.padding(vertical = 4.dp), verticalAlignment = Alignment.CenterVertically) {
                                        Text(o.station.nameFa, color = p.ink, style = MaterialTheme.typography.bodyMedium, modifier = Modifier.weight(1f))
                                        Text(BoardText.MIN + " " + Fmt.temp(o.tMin) + "   " + BoardText.MAX + " " + Fmt.temp(o.tMax), color = p.ink, style = MaterialTheme.typography.bodyMedium)
                                    }
                                }
                            }
                        }
                        if (i == 2 && minmax.size > 4) item(key = "ad2") { AdSlot(AdPlacement.PROVINCE_TEMPS_LIST) }
                    }
                    item { RainFoot(ui.fetchedAtMillis, ui.board.newestMillis, ui.offline, BoardText.TEMPS_NOTE) }
                }
            }
            item { Spacer(Modifier.navigationBarsPadding().height(16.dp)) }
        }
    }
}

@Composable
private fun PickRow(label: String, pick: IrimoBoard.Pick, onSelect: (Station) -> Unit) {
    val p = LocalOrsi.current
    Row(Modifier.fillMaxWidth().clickable { onSelect(pick.station) }.padding(top = 4.dp), verticalAlignment = Alignment.CenterVertically) {
        Text(label, color = p.inkDim, style = MaterialTheme.typography.labelMedium, modifier = Modifier.width(64.dp))
        Text(pick.station.nameFa, color = p.ink, style = MaterialTheme.typography.bodyMedium, modifier = Modifier.weight(1f))
        Text(Fmt.temp(pick.value), color = p.ink, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
    }
}

/** «بارش لحظه‌ای شهرها»: the organisation's city rain list, largest first, with intensity words. */
@Composable
fun CityRainScreen(state: WeatherUiState, onBack: () -> Unit, onReload: () -> Unit) {
    val p = LocalOrsi.current
    val ui = state.boardUi
    val list = ui.cityRain
    Column(Modifier.fillMaxSize().background(p.bg).statusBarsPadding()) {
        RainHeader(BoardText.CITY_RAIN, ui.loading, onBack, onReload)
        LazyColumn(Modifier.fillMaxSize(), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            item { Spacer(Modifier.height(4.dp)) }
            when {
                list == null && (ui.loading || !ui.error) -> item { BoardLoading() }
                list == null -> item { RainNotice(BoardText.ERROR, onReload) }
                list.isEmpty() -> item { RainNotice(BoardText.NO_CITY_RAIN, null) }
                else -> {
                    // 0.12.0: the list is the organisation's own; when its newest entry is over a day old, say so first.
                    if (ui.error) item { RainNotice(BoardText.REFRESH_FAILED, onReload) }
                    val newestCity = list.mapNotNull { it.stampMillis }.maxOrNull()
                    if (newestCity != null && System.currentTimeMillis() - newestCity > CITY_STALE_MS) item { RainNotice(BoardText.CITY_STALE, null) }
                    list.forEachIndexed { i, c ->
                        item(key = "c_" + i) {
                            OrsiCard(Modifier.padding(horizontal = 12.dp), padding = 10) {
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    Column(Modifier.weight(1f)) {
                                        Text(c.city, color = p.ink, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                                        Text(c.province, color = p.inkDim, style = MaterialTheme.typography.labelSmall)
                                    }
                                    Column(horizontalAlignment = Alignment.End) {
                                        Text(Fmt.mm(c.mm), color = p.ink, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                                        Text(RainIntensity.label(c.mm), color = p.inkDim, style = MaterialTheme.typography.labelSmall)
                                    }
                                }
                            }
                        }
                        if (i == 4 && list.size > 6) item(key = "ad") { AdSlot(AdPlacement.CITY_RAIN_LIST) }
                    }
                    item { RainFoot(ui.cityFetchedAtMillis, list.mapNotNull { it.stampMillis }.maxOrNull(), ui.offline, BoardText.CITY_NOTE) }
                }
            }
            item { Spacer(Modifier.navigationBarsPadding().height(16.dp)) }
        }
    }
}
