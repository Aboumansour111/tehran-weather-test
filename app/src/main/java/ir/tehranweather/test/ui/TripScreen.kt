package ir.tehranweather.test.ui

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
import androidx.compose.material.icons.filled.Refresh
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
    var selected by remember { mutableStateOf<TripStop?>(null) }
    Box(Modifier.fillMaxSize().background(p.bg)) {
        Column(Modifier.fillMaxSize().statusBarsPadding()) {
            Row(Modifier.fillMaxWidth().padding(8.dp), verticalAlignment = Alignment.CenterVertically) {
                IconButton(onClick = onBack) { Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = null, tint = p.ink) }
                Text(TripText.TRIP, color = p.ink, style = MaterialTheme.typography.headlineSmall, modifier = Modifier.weight(1f))
            }
            HeaderLattice()
            OrsiCard(Modifier.padding(horizontal = 12.dp), padding = 10) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Column(Modifier.weight(1f)) {
                        EndpointRow(TripText.ORIGIN, trip.origin, if (p.night) Pane.EMERALD_LIGHT else Pane.EMERALD, trip.locatingOrigin) { picking = 1 }
                        Spacer(Modifier.height(6.dp))
                        EndpointRow(TripText.DESTINATION, trip.dest, HAZARD_RED, false) { picking = 2 }
                    }
                    IconButton(onClick = onSwap) { Icon(Icons.Filled.Refresh, contentDescription = TripText.SWAP, tint = p.inkDim) }
                }
                Spacer(Modifier.height(8.dp))
                Button(
                    onClick = onPlan,
                    enabled = trip.origin != null && trip.dest != null && !trip.loading,
                    colors = ButtonDefaults.buttonColors(containerColor = p.warm, contentColor = if (p.night) p.bg else Color.White),
                    modifier = Modifier.fillMaxWidth(),
                ) { Text(TripText.PLAN, fontWeight = FontWeight.Bold) }
                if (trip.loading) {
                    Spacer(Modifier.height(8.dp))
                    Text(TripText.PLANNING, color = p.inkDim, style = MaterialTheme.typography.bodySmall)
                    if (trip.progressTotal > 0) {
                        LatticeLoading(
                            progress = (trip.progressDone / trip.progressTotal.toFloat()).coerceIn(0f, 1f),
                            modifier = Modifier.padding(top = 4.dp),
                        )
                    }
                }
                trip.error?.let {
                    Spacer(Modifier.height(6.dp))
                    Text(it, color = HAZARD_RED, style = MaterialTheme.typography.bodySmall)
                }
            }
            trip.plan?.let { plan ->
                Spacer(Modifier.height(8.dp))
                Summary(plan, Modifier.padding(horizontal = 12.dp))
                Row(Modifier.padding(horizontal = 12.dp, vertical = 6.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Pill(TripText.VIEW_MAP, !showList) { showList = false }
                    Pill(TripText.VIEW_LIST, showList) { showList = true }
                }
            }
            Box(Modifier.fillMaxWidth().weight(1f)) {
                if (showList && trip.plan != null) {
                    StopList(trip.plan, Modifier.fillMaxSize())
                } else {
                    TripMap(
                        plan = trip.plan,
                        origin = trip.origin,
                        dest = trip.dest,
                        onStop = { selected = it },
                        modifier = Modifier.fillMaxSize().padding(start = 12.dp, end = 12.dp, top = 6.dp)
                            .navigationBarsPadding().padding(bottom = 8.dp).clip(RoundedCornerShape(18.dp)),
                    )
                    selected?.let { s ->
                        // 0.10.1: the tapped station opens as a card docked at the bottom of the map (sheet-like), above the attribution.
                        Box(Modifier.align(Alignment.BottomCenter).navigationBarsPadding().padding(start = 20.dp, end = 20.dp, bottom = 34.dp)) {
                            OrsiCard(padding = 10) {
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    Box(Modifier.weight(1f)) { StopBody(s, trip.plan?.departMillis ?: 0L) }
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
            allowCurrent = picking == 1,
            onCurrent = { picking = 0; onCurrentLocation() },
            onPick = { st -> if (picking == 1) onOrigin(st) else onDest(st); picking = 0; selected = null },
            onDismiss = { picking = 0 },
        )
    }
}

@Composable
private fun EndpointRow(label: String, ep: TripEndpoint?, dot: Color, busy: Boolean, onClick: () -> Unit) {
    val p = LocalOrsi.current
    Row(
        Modifier.fillMaxWidth().clip(RoundedCornerShape(12.dp)).background(p.bg.copy(alpha = 0.6f)).clickable(onClick = onClick)
            .padding(horizontal = 10.dp, vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(Modifier.size(10.dp).clip(CircleShape).background(dot))
        Spacer(Modifier.width(8.dp))
        Text(label, color = p.inkDim, style = MaterialTheme.typography.labelMedium, modifier = Modifier.width(44.dp))
        Text(
            if (busy) TripText.LOCATING else ep?.name ?: TripText.CHOOSE,
            color = if (ep == null) p.inkFaint else p.ink, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold,
        )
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

@Composable
private fun Summary(plan: TripPlan, modifier: Modifier) {
    val p = LocalOrsi.current
    OrsiCard(modifier, padding = 10) {
        // 0.10.1: three equal columns; before, the «estimated» suffix squeezed the last column to one word per line.
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            Fact(TripText.DISTANCE, TripText.km(plan.route.distanceKm) + if (plan.route.estimated) " · " + TripText.ESTIMATED else "", Modifier.weight(1f))
            Fact(TripText.DURATION, TripText.hours(plan.route.durationH) + if (plan.route.estimated) " · " + TripText.ESTIMATED else "", Modifier.weight(1f))
            Fact(TripText.WINDOW, TripText.windowHours(plan.windowH), Modifier.weight(1f))
        }
        if (plan.route.estimated) {
            Text(TripText.ESTIMATED_NOTE, color = p.inkDim, style = MaterialTheme.typography.bodySmall, modifier = Modifier.padding(top = 4.dp))
        }
        Spacer(Modifier.height(6.dp))
        val hz = plan.hazards
        if (hz.isEmpty()) {
            Text(TripText.NO_HAZARDS, color = p.inkDim, style = MaterialTheme.typography.bodySmall)
        } else {
            Text(TripText.HAZARDS, color = p.ink, style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.Bold)
            TripHazard.entries.filter { it in hz }.forEach { h ->
                val where = plan.stops.filter { h in it.hazards }.joinToString("، ") { it.station.displayName }
                Text("⚠ " + h.label + ": " + where, color = HAZARD_RED, style = MaterialTheme.typography.bodySmall)
            }
        }
        if (plan.stops.isEmpty()) {
            Text(TripText.NO_STATIONS, color = p.inkDim, style = MaterialTheme.typography.bodySmall)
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
    LazyColumn(modifier, verticalArrangement = Arrangement.spacedBy(8.dp)) {
        item { Text(TripText.STATIONS_ON_ROUTE, color = LocalOrsi.current.ink, style = MaterialTheme.typography.titleMedium, modifier = Modifier.padding(horizontal = 16.dp)) }
        items(plan.stops, key = { it.station.id }) { s ->
            OrsiCard(Modifier.padding(horizontal = 12.dp), padding = 10) { StopBody(s, plan.departMillis) }
        }
        // 0.11.0: banner at the end of the route list (list view only, never over the trip map).
        if (plan.stops.isNotEmpty()) item(key = "ad") { AdSlot(AdPlacement.TRIP_LIST) }
        item { Spacer(Modifier.navigationBarsPadding().height(16.dp)) }
    }
}

@Composable
private fun StopBody(s: TripStop, departMillis: Long) {
    val p = LocalOrsi.current
    Column {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(s.station.displayName, color = p.ink, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold, modifier = Modifier.weight(1f))
            Text(
                TripText.km(s.alongKm) + " " + TripText.FROM_ORIGIN + " · " + etaLabel(s.etaMillis, departMillis),
                color = p.inkDim, style = MaterialTheme.typography.labelMedium,
            )
        }
        Spacer(Modifier.height(4.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(16.dp)) {
            Column(Modifier.weight(1f)) {
                Text(TripText.NOW + if (s.nowObserved) " · " + TripText.OBSERVED else "", color = p.inkFaint, style = MaterialTheme.typography.labelSmall)
                Text(
                    Fmt.temp(s.nowTempC) + (s.nowCode?.let { " · " + WeatherCodes.persian(it) } ?: ""),
                    color = p.ink, style = MaterialTheme.typography.bodyMedium,
                )
            }
            Column(Modifier.weight(1f)) {
                Text(TripText.AT_ARRIVAL, color = p.inkFaint, style = MaterialTheme.typography.labelSmall)
                if (s.hasForecast) {
                    Text(
                        Fmt.temp(s.etaTempC) + (s.etaCode?.let { " · " + WeatherCodes.persian(it) } ?: ""),
                        color = p.ink, style = MaterialTheme.typography.bodyMedium,
                    )
                    val extra = listOfNotNull(
                        s.etaWindKmh?.let { UiText.WIND + " " + Fmt.windKmh(it) },
                        s.etaPrecipMm?.takeIf { it >= 0.1 }?.let { UiText.PRECIP + " " + Fmt.mm(it) },
                    ).joinToString(" · ")
                    if (extra.isNotEmpty()) Text(extra, color = p.inkDim, style = MaterialTheme.typography.labelSmall)
                } else {
                    Text(TripText.NO_FORECAST, color = p.inkDim, style = MaterialTheme.typography.bodySmall)
                }
            }
        }
        if (s.hazards.isNotEmpty()) {
            Spacer(Modifier.height(4.dp))
            Text(
                "⚠ " + TripHazard.entries.filter { it in s.hazards }.joinToString("، ") { it.label },
                color = if (LocalOrsi.current.night) LocalOrsi.current.bg else Color.White, style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.Bold,
                modifier = Modifier.clip(RoundedCornerShape(8.dp)).background(HAZARD_RED).padding(horizontal = 8.dp, vertical = 2.dp),
            )
        }
    }
}

@Composable
private fun StationPickerDialog(
    stations: List<Station>,
    allowCurrent: Boolean,
    onCurrent: () -> Unit,
    onPick: (Station) -> Unit,
    onDismiss: () -> Unit,
) {
    val p = LocalOrsi.current
    var query by rememberSaveable { mutableStateOf("") }
    val results = remember(stations, query) {
        StationParsers.search(stations.filter { it.lat != null && it.lon != null }, query).sortedBy { it.displayName }.take(120)
    }
    Dialog(onDismissRequest = onDismiss) {
        Column(Modifier.fillMaxWidth().fillMaxHeight(0.8f).clip(RoundedCornerShape(20.dp)).background(p.bg).imePadding().padding(12.dp)) {
            TextField(
                value = query,
                onValueChange = { query = it },
                placeholder = { Text(TripText.PICK_HINT, color = p.inkFaint) },
                leadingIcon = { Icon(Icons.Filled.Search, contentDescription = null, tint = p.inkDim) },
                singleLine = true,
                shape = RoundedCornerShape(24.dp),
                colors = TextFieldDefaults.colors(
                    focusedContainerColor = p.card, unfocusedContainerColor = p.card,
                    focusedIndicatorColor = Color.Transparent, unfocusedIndicatorColor = Color.Transparent,
                    focusedTextColor = p.ink, unfocusedTextColor = p.ink, cursorColor = p.warm,
                ),
                modifier = Modifier.fillMaxWidth(),
            )
            Spacer(Modifier.height(6.dp))
            LazyColumn(Modifier.fillMaxSize()) {
                if (allowCurrent) {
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
                items(results, key = { it.id }) { st ->
                    Column(Modifier.fillMaxWidth().clip(RoundedCornerShape(12.dp)).clickable { onPick(st) }.padding(horizontal = 12.dp, vertical = 8.dp)) {
                        Text(st.displayName, color = p.ink, style = MaterialTheme.typography.titleSmall)
                        Text(st.province, color = p.inkFaint, style = MaterialTheme.typography.labelSmall)
                    }
                }
            }
        }
    }
}
