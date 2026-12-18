package ir.tehranweather.test.ui

import ir.tehranweather.test.data.TripOrigin
import ir.tehranweather.test.ads.AdPlacement

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.LocationOn
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextField
import androidx.compose.material3.TextFieldDefaults
import androidx.compose.runtime.Composable
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import ir.tehranweather.test.data.MetNo
import ir.tehranweather.test.data.Station
import ir.tehranweather.test.data.StationParsers
import ir.tehranweather.test.data.TripEndpoint
import ir.tehranweather.test.data.TripHazard
import ir.tehranweather.test.data.TripPlan
import ir.tehranweather.test.data.TripStop
import ir.tehranweather.test.data.WeatherCodes

/** 0.10.1: hazard red from the orsi palette, AA on paper by day and on the dark card at night. */
private val HAZARD_RED: Color @Composable get() = if (LocalOrsi.current.night) Pane.RED_LIGHT else Pane.RED

/** Arrival clock in Tehran time; «فردا» / «پس‌فردا» when it falls on a later day. */
internal fun etaLabel(etaMillis: Long, nowMillis: Long): String {
    val iso = MetNo.localIso(etaMillis)
    val days = (epochDay(iso.substringBefore('T')) - epochDay(MetNo.localDate(nowMillis))).toInt()
    val clock = Fmt.clock(iso.substringAfter('T'))
    return when (days) {
        1 -> "فردا $clock"
        2 -> "پس‌فردا $clock"
        else -> clock
    }
}

/** "yyyy-MM-dd" -> days since 1970 (java.time needs API 26; minSdk is 24). */
private fun epochDay(date: String): Long {
    val f = java.text.SimpleDateFormat("yyyy-MM-dd", java.util.Locale.US).apply { timeZone = java.util.TimeZone.getTimeZone("UTC") }
    return (runCatching { f.parse(date)?.time }.getOrNull() ?: 0L) / 86_400_000L
}

@Composable
fun TripScreen(
    state: WeatherUiState,
    onBack: () -> Unit,
    onOrigin: (Station) -> Unit,
    onDest: (Station) -> Unit,
    onCurrentLocation: () -> Unit,
    onSwap: () -> Unit,
    onPlan: () -> Unit,
) {
    val p = LocalOrsi.current
    val trip = state.trip
    var picking by rememberSaveable { mutableStateOf(0) } // 0 none, 1 origin, 2 destination
    var showList by rememberSaveable { mutableStateOf(false) }
    var editing by rememberSaveable { mutableStateOf(false) }
    var selected by remember { mutableStateOf<TripStop?>(null) }
    val plan = trip.plan
    // 0.12.0: once a result is shown the endpoints fold into one line, so the verdict and the map get the room.
    val compact = plan != null && !editing && !trip.loading
    Box(Modifier.fillMaxSize().background(p.bg)) {
        Column(Modifier.fillMaxSize().statusBarsPadding()) {
            Row(Modifier.fillMaxWidth().padding(8.dp), verticalAlignment = Alignment.CenterVertically) {
                IconButton(onClick = onBack) { Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = null, tint = p.ink) }
                Text(TripText.TRIP, color = p.ink, style = MaterialTheme.typography.headlineSmall, modifier = Modifier.weight(1f).semantics { heading() })
            }
            HeaderLattice()
            OrsiCard(Modifier.padding(horizontal = 12.dp), padding = 10) {
                if (compact) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text(
                            (trip.origin?.name ?: "") + "  ←  " + (trip.dest?.name ?: ""),
                            color = p.ink, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold,
                            modifier = Modifier.weight(1f),
                        )
                        IconButton(onClick = onSwap) { SwapGlyph(p.inkDim) }
                        Text(
                            TripText.EDIT, color = p.warm, style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.Bold,
                            modifier = Modifier.clip(RoundedCornerShape(12.dp)).clickable { editing = true }.padding(horizontal = 10.dp, vertical = 8.dp),
                        )
                    }
                } else {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Column(Modifier.weight(1f)) {
                            EndpointRow(TripText.ORIGIN, trip.origin, if (p.night) Pane.EMERALD_LIGHT else Pane.EMERALD, trip.locatingOrigin) { picking = 1 }
                            Spacer(Modifier.height(6.dp))
                            EndpointRow(TripText.DESTINATION, trip.dest, HAZARD_RED, false) { picking = 2 }
                        }
                        IconButton(onClick = { editing = false; onSwap() }) { SwapGlyph(p.inkDim) }
                    }
                    when {
                        trip.loading -> {
                            Spacer(Modifier.height(8.dp))
                            Text(
                                if (trip.progressTotal > 0) TripText.progress(trip.progressDone, trip.progressTotal) else TripText.PLANNING,
                                color = p.inkDim, style = MaterialTheme.typography.bodySmall,
                                modifier = Modifier.semantics { liveRegion = LiveRegionMode.Polite },
                            )
                            LatticeLoading(
                                progress = if (trip.progressTotal > 0) (trip.progressDone / trip.progressTotal.toFloat()).coerceIn(0f, 1f) else null,
                                modifier = Modifier.padding(top = 4.dp),
                            )
                        }
                        trip.error != null -> {
                            Spacer(Modifier.height(6.dp))
                            Text(trip.error, color = HAZARD_RED, style = MaterialTheme.typography.bodySmall, modifier = Modifier.semantics { liveRegion = LiveRegionMode.Polite })
                            if (trip.origin != null && trip.dest != null) PlanButton(TripText.RETRY, onPlan)
                        }
                        trip.origin == null || trip.dest == null -> {
                            Spacer(Modifier.height(6.dp))
                            Text(TripText.PICK_BOTH, color = p.inkDim, style = MaterialTheme.typography.bodySmall)
                        }
                        else -> PlanButton(TripText.PLAN) { editing = false; onPlan() }
                    }
                }
            }
            if (plan != null && !trip.loading) {
                Spacer(Modifier.height(8.dp))
                Verdict(plan, Modifier.padding(horizontal = 12.dp))
                Row(Modifier.padding(horizontal = 12.dp, vertical = 6.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Pill(TripText.VIEW_MAP, !showList) { showList = false }
                    Pill(TripText.VIEW_LIST, showList) { showList = true }
                }
            }
            Box(Modifier.fillMaxWidth().weight(1f)) {
                if (showList && plan != null && !trip.loading) {
                    StopList(plan, Modifier.fillMaxSize())
                } else {
                    Column(Modifier.fillMaxSize().navigationBarsPadding().padding(bottom = 8.dp)) {
                        TripMap(
                            plan = plan,
                            origin = trip.origin,
                            dest = trip.dest,
                            onStop = { selected = it },
                            modifier = Modifier.fillMaxWidth().weight(1f).padding(start = 12.dp, end = 12.dp, top = 6.dp)
                                .clip(RoundedCornerShape(18.dp)),
                        )
                        // 0.12.0: the legend sits under the map, so it never covers the origin chip or a station.
                        if (plan != null) TripLegend(plan.route.estimated, plan.stops.size > 1, Modifier.padding(horizontal = 16.dp, vertical = 4.dp))
                    }
                    selected?.let { s ->
                        Box(Modifier.align(Alignment.BottomCenter).navigationBarsPadding().padding(start = 20.dp, end = 20.dp, bottom = 64.dp)) {
                            OrsiCard(padding = 10) {
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    Box(Modifier.weight(1f)) { StopBody(s, plan?.departMillis ?: 0L) }
                                    IconButton(onClick = { selected = null }) { Icon(Icons.Filled.Close, contentDescription = TripText.CLOSE, tint = p.inkDim) }
                                }
                            }
                        }
                    }
                }
            }
        }
    }
    if (picking != 0) {
        StationPickerDialog(
            stations = state.stations,
            recent = trip.recent,
            allowCurrent = picking == 1,
            onCurrent = { picking = 0; editing = false; onCurrentLocation() },
            onPick = { st -> if (picking == 1) onOrigin(st) else onDest(st); picking = 0; editing = false; selected = null },
            onDismiss = { picking = 0 },
        )
    }
}

@Composable
private fun PlanButton(text: String, onClick: () -> Unit) {
    val p = LocalOrsi.current
    Spacer(Modifier.height(8.dp))
    Button(
        onClick = onClick,
        colors = ButtonDefaults.buttonColors(containerColor = p.warm, contentColor = if (p.night) p.bg else Color.White),
        modifier = Modifier.fillMaxWidth(),
    ) { Text(text, fontWeight = FontWeight.Bold) }
}

/** Two opposed arrows (swap origin and destination); a drawn line glyph like the drawer icons. */
@Composable
private fun SwapGlyph(color: Color) {
    androidx.compose.foundation.Canvas(Modifier.size(22.dp).semantics { contentDescription = TripText.SWAP }) {
        val w = size.width
        val h = size.height
        val st = 1.8.dp.toPx()
        fun l(x1: Float, y1: Float, x2: Float, y2: Float) =
            drawLine(color, androidx.compose.ui.geometry.Offset(x1 * w, y1 * h), androidx.compose.ui.geometry.Offset(x2 * w, y2 * h), st, androidx.compose.ui.graphics.StrokeCap.Round)
        l(0.32f, 0.85f, 0.32f, 0.15f); l(0.32f, 0.15f, 0.14f, 0.34f); l(0.32f, 0.15f, 0.50f, 0.34f)
        l(0.68f, 0.15f, 0.68f, 0.85f); l(0.68f, 0.85f, 0.50f, 0.66f); l(0.68f, 0.85f, 0.86f, 0.66f)
    }
}

@Composable
private fun EndpointRow(label: String, ep: TripEndpoint?, dot: Color, busy: Boolean, onClick: () -> Unit) {
    val p = LocalOrsi.current
    Row(
        Modifier.fillMaxWidth().clip(RoundedCornerShape(12.dp)).background(p.bg.copy(alpha = 0.6f)).clickable(onClick = onClick)
            .padding(horizontal = 10.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(Modifier.size(10.dp).clip(CircleShape).background(dot))
        Spacer(Modifier.width(8.dp))
        Text(label, color = p.inkDim, style = MaterialTheme.typography.labelMedium, modifier = Modifier.width(44.dp))
        Text(
            if (busy) TripText.LOCATING else ep?.name ?: TripText.CHOOSE,
            color = if (ep == null) p.inkDim else p.ink, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold,
            modifier = Modifier.weight(1f),
        )
        Icon(Icons.Filled.Search, contentDescription = null, tint = p.inkDim, modifier = Modifier.size(18.dp))
    }
}

@Composable
private fun Pill(text: String, on: Boolean, onClick: () -> Unit) {
    val p = LocalOrsi.current
    Text(
        text,
        color = if (on) p.onPane else p.inkDim,
        style = MaterialTheme.typography.labelLarge,
        modifier = Modifier.clip(RoundedCornerShape(16.dp)).background(if (on) p.panes[0] else p.card)
            .clickable(onClick = onClick).padding(horizontal = 16.dp, vertical = 6.dp),
    )
}

/** 0.12.0: the verdict first («مسیر از نظر هوا امن است» / «برف از قدس تا نطنز»), then distance and the other hazards. */
@Composable
private fun Verdict(plan: TripPlan, modifier: Modifier) {
    val p = LocalOrsi.current
    val v = TripSummary.verdict(plan)
    val tone = when (v.level) {
        TripSummary.Level.SAFE -> if (p.night) Pane.EMERALD_LIGHT else Pane.EMERALD
        TripSummary.Level.CAUTION -> if (p.night) Pane.AMBER_LIGHT else Pane.AMBER
        TripSummary.Level.DANGER -> HAZARD_RED
        TripSummary.Level.UNKNOWN -> p.inkDim
    }
    OrsiCard(modifier, padding = 10) {
        Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.semantics(mergeDescendants = true) { liveRegion = LiveRegionMode.Polite }) {
            Box(Modifier.size(width = 5.dp, height = 28.dp).clip(RoundedCornerShape(3.dp)).background(tone))
            Spacer(Modifier.width(10.dp))
            Column(Modifier.weight(1f)) {
                // amber is too light for text on paper (AA), so caution titles stay in ink; the bar carries the colour.
                Text(v.title, color = if (v.level == TripSummary.Level.SAFE || v.level == TripSummary.Level.DANGER) tone else p.ink, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                Text(TripSummary.distanceLine(plan.route), color = p.inkDim, style = MaterialTheme.typography.bodySmall)
            }
        }
        plan.originNow?.let { on ->
            Text(
                TripText.originLine(Fmt.temp(on.tempC), on.condition, on.observedAtMillis?.takeIf { on.observed }?.let { TripOrigin.tehranClock(it) }),
                color = p.ink, style = MaterialTheme.typography.bodySmall, modifier = Modifier.padding(top = 4.dp),
            )
        }
        val more = v.lines.drop(1)
        if (more.isNotEmpty()) {
            Spacer(Modifier.height(4.dp))
            more.forEach { l ->
                Text("• " + l.text, color = p.ink, style = MaterialTheme.typography.bodySmall)
            }
        }
        when (v.level) {
            TripSummary.Level.SAFE -> Text(TripSummary.SAFE_NOTE, color = p.inkDim, style = MaterialTheme.typography.bodySmall, modifier = Modifier.padding(top = 2.dp))
            TripSummary.Level.UNKNOWN -> if (plan.stops.isEmpty()) Text(TripText.NO_STATIONS, color = p.inkDim, style = MaterialTheme.typography.bodySmall)
                else Text(TripSummary.UNKNOWN_NOTE, color = p.inkDim, style = MaterialTheme.typography.bodySmall)
            else -> {}
        }
        if (plan.route.estimated) {
            Text(TripText.ESTIMATED_NOTE, color = p.inkDim, style = MaterialTheme.typography.bodySmall, modifier = Modifier.padding(top = 4.dp))
        }
    }
}

@Composable
private fun Fact(label: String, value: String, modifier: Modifier = Modifier) {
    val p = LocalOrsi.current
    Column(modifier) {
        Text(label, color = p.inkFaint, style = MaterialTheme.typography.labelSmall)
        Text(value, color = p.ink, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
    }
}

@Composable
private fun StopList(plan: TripPlan, modifier: Modifier) {
    LazyColumn(modifier, verticalArrangement = Arrangement.spacedBy(6.dp)) {
        item { Text(TripText.STATIONS_ON_ROUTE, color = LocalOrsi.current.ink, style = MaterialTheme.typography.titleMedium, modifier = Modifier.padding(horizontal = 16.dp)) }
        items(plan.stops, key = { it.station.id }) { s ->
            OrsiCard(Modifier.padding(horizontal = 12.dp), padding = 8) { StopBody(s, plan.departMillis) }
        }
        // 0.11.0: banner at the end of the route list (list view only, never over the trip map).
        if (plan.stops.isNotEmpty()) item(key = "ad") { AdSlot(AdPlacement.TRIP_LIST) }
        item { Spacer(Modifier.navigationBarsPadding().height(16.dp)) }
    }
}

@Composable
private fun StopBody(s: TripStop, departMillis: Long) {
    val p = LocalOrsi.current
    // 0.13.0: compact card; «اکنون» and «هنگام رسیدن» share one row (each may wrap to a second line instead of cutting the rain amount; screenshot review).
    val nowText = TripText.NOW + (if (s.nowObserved) " (" + TripText.OBSERVED + ")" else "") + " " +
        Fmt.temp(s.nowTempC) + (s.nowCode?.let { " " + WeatherCodes.persian(it) } ?: "")
    val etaText = TripText.AT_ARRIVAL + " " + if (s.hasForecast) {
        Fmt.temp(s.etaTempC) + (s.etaCode?.let { " " + WeatherCodes.persian(it) } ?: "") +
            (s.etaPrecipMm?.takeIf { it >= 0.1 }?.let { "، " + UiText.PRECIP + " " + Fmt.mm(it) } ?: "") +
            (s.etaWindKmh?.let { "، " + UiText.WIND + " " + Fmt.windKmh(it) } ?: "")
    } else TripText.NO_FORECAST
    val hazards = TripHazard.entries.filter { it in s.hazards }.joinToString("، ") { it.label }
    Column(Modifier.semantics(mergeDescendants = true) {}) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(s.station.nameFa, color = p.ink, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold, maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.weight(1f))
            if (hazards.isNotEmpty()) {
                Text(
                    "⚠ $hazards",
                    color = if (p.night) p.bg else Color.White, style = MaterialTheme.typography.labelSmall, fontWeight = FontWeight.Bold, maxLines = 1,
                    modifier = Modifier.padding(horizontal = 6.dp).clip(RoundedCornerShape(8.dp)).background(HAZARD_RED).padding(horizontal = 6.dp, vertical = 1.dp),
                )
            }
            Text(TripText.km(s.alongKm) + " · " + etaLabel(s.etaMillis, departMillis), color = p.inkDim, style = MaterialTheme.typography.labelSmall, maxLines = 1)
        }
        Spacer(Modifier.height(2.dp))
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(nowText, color = p.ink, style = MaterialTheme.typography.bodySmall, maxLines = 2, overflow = TextOverflow.Ellipsis, modifier = Modifier.weight(1f))
            Box(Modifier.padding(horizontal = 8.dp).width(1.dp).height(14.dp).background(p.hairline))
            Text(etaText, color = if (s.hasForecast) p.ink else p.inkDim, style = MaterialTheme.typography.bodySmall, maxLines = 2, overflow = TextOverflow.Ellipsis, modifier = Modifier.weight(1.3f))
        }
    }
}

@Composable
private fun StationPickerDialog(
    stations: List<Station>,
    recent: List<String>,
    allowCurrent: Boolean,
    onCurrent: () -> Unit,
    onPick: (Station) -> Unit,
    onDismiss: () -> Unit,
) {
    val p = LocalOrsi.current
    var query by rememberSaveable { mutableStateOf("") }
    val usable = remember(stations) { stations.filter { it.lat != null && it.lon != null } }
    // 0.12.0: ranked, Persian-tolerant search; before typing, the recent picks come first.
    val results = remember(usable, query) { StationParsers.searchRanked(usable, query).take(120) }
    val recentStations = remember(usable, recent) { recent.mapNotNull { id -> usable.firstOrNull { it.id == id } } }
    val focus = remember { FocusRequester() }
    LaunchedEffect(Unit) { runCatching { focus.requestFocus() } }
    Dialog(onDismissRequest = onDismiss) {
        Column(Modifier.fillMaxWidth().fillMaxHeight(0.8f).clip(RoundedCornerShape(20.dp)).background(p.bg).imePadding().padding(12.dp)) {
            TextField(
                value = query,
                onValueChange = { query = it },
                placeholder = { Text(TripText.PICK_HINT, color = p.inkDim) },
                leadingIcon = { Icon(Icons.Filled.Search, contentDescription = null, tint = p.inkDim) },
                trailingIcon = if (query.isNotEmpty()) {
                    { IconButton(onClick = { query = "" }) { Icon(Icons.Filled.Close, contentDescription = TripText.CLOSE, tint = p.inkDim) } }
                } else null,
                singleLine = true,
                shape = RoundedCornerShape(24.dp),
                colors = TextFieldDefaults.colors(
                    focusedContainerColor = p.card, unfocusedContainerColor = p.card,
                    focusedIndicatorColor = Color.Transparent, unfocusedIndicatorColor = Color.Transparent,
                    focusedTextColor = p.ink, unfocusedTextColor = p.ink, cursorColor = p.warm,
                ),
                modifier = Modifier.fillMaxWidth().focusRequester(focus),
            )
            Spacer(Modifier.height(6.dp))
            LazyColumn(Modifier.fillMaxSize()) {
                if (allowCurrent && query.isBlank()) {
                    item {
                        Row(
                            Modifier.fillMaxWidth().clip(RoundedCornerShape(12.dp)).clickable(onClick = onCurrent).padding(12.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Icon(Icons.Filled.LocationOn, contentDescription = null, tint = p.warm)
                            Spacer(Modifier.width(8.dp))
                            Text(TripText.CURRENT_LOCATION, color = p.ink, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                        }
                    }
                }
                if (query.isBlank() && recentStations.isNotEmpty()) {
                    item { PickerHeading(TripText.RECENT) }
                    items(recentStations, key = { "r" + it.id }) { st -> PickerRow(st) { onPick(st) } }
                    item { LatticeRule(Modifier.padding(vertical = 6.dp)) }
                }
                if (results.isEmpty()) {
                    item { Text(TripText.NO_MATCH, color = p.inkDim, style = MaterialTheme.typography.bodyMedium, modifier = Modifier.padding(12.dp)) }
                }
                items(results, key = { it.id }) { st -> PickerRow(st) { onPick(st) } }
            }
        }
    }
}

@Composable
private fun PickerHeading(text: String) {
    val p = LocalOrsi.current
    Text(text, color = p.inkDim, style = MaterialTheme.typography.labelMedium, modifier = Modifier.padding(horizontal = 12.dp, vertical = 4.dp).semantics { heading() })
}

@Composable
private fun PickerRow(st: Station, onClick: () -> Unit) {
    val p = LocalOrsi.current
    Column(Modifier.fillMaxWidth().clip(RoundedCornerShape(12.dp)).clickable(onClick = onClick).padding(horizontal = 12.dp, vertical = 10.dp)) {
        Text(st.nameFa, color = p.ink, style = MaterialTheme.typography.titleSmall)
        Text(st.province, color = p.inkDim, style = MaterialTheme.typography.labelSmall)
    }
}
