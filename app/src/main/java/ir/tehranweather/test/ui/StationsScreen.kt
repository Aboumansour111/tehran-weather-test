package ir.tehranweather.test.ui

import androidx.compose.ui.draw.rotate
import androidx.compose.material.icons.filled.KeyboardArrowDown
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.snap
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Clear
import androidx.compose.material.icons.filled.LocationOn
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.TextButton
import androidx.compose.material.icons.filled.Star
import androidx.compose.material.icons.filled.Search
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
import ir.tehranweather.test.ads.AdPlacement
import ir.tehranweather.test.data.PublicReading
import ir.tehranweather.test.data.Station
import ir.tehranweather.test.data.StationParsers

@OptIn(ExperimentalFoundationApi::class)
@Composable
fun StationsScreen(
    state: WeatherUiState,
    onBack: (() -> Unit)?,
    onSelect: (Station) -> Unit,
    onToggleFavorite: (String) -> Unit,
    title: String = UiText.STATIONS,
    /** 0.10.0: «موقعیت من» (nearest station). Null hides the button. */
    onLocate: (() -> Unit)? = null,
) {
    var query by rememberSaveable { mutableStateOf("") }
    var openProvinces by rememberSaveable { mutableStateOf(emptyList<String>()) }
    val collapse = ProvinceCollapse(openProvinces.toSet())
    val results = remember(state.stations, query) { StationParsers.search(state.stations, query) }
    val groups = remember(results) { StationParsers.groupByProvince(results) }
    val favs = remember(state.stations, state.favorites) {
        state.favorites.mapNotNull { id -> state.stations.firstOrNull { it.id == id } }
    }
    val p = LocalOrsi.current
    Box(Modifier.fillMaxSize().background(p.bg)) {
        Column(Modifier.fillMaxSize().statusBarsPadding().imePadding()) {
            Row(Modifier.fillMaxWidth().padding(8.dp), verticalAlignment = Alignment.CenterVertically) {
                if (onBack != null) {
                    IconButton(onClick = onBack) { Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = null, tint = p.ink) }
                } else {
                    Spacer(Modifier.width(12.dp))
                }
                Text(title, color = p.ink, style = MaterialTheme.typography.headlineSmall, modifier = Modifier.weight(1f))
                if (onLocate != null) {
                    TextButton(onClick = onLocate, enabled = !state.locate.busy) {
                        if (state.locate.busy) CircularProgressIndicator(Modifier.size(18.dp), color = p.warm, strokeWidth = 2.dp)
                        else Icon(Icons.Filled.LocationOn, contentDescription = null, tint = p.warm)
                        Spacer(Modifier.width(6.dp))
                        Text(TripText.MY_LOCATION, color = p.ink)
                    }
                }
            }
            HeaderLattice()
            val note = if (state.locate.busy) TripText.LOCATING else state.locate.message
            if (onLocate != null && note != null) {
                Text(note, color = p.inkDim, style = MaterialTheme.typography.bodySmall, modifier = Modifier.padding(start = 20.dp, end = 20.dp, bottom = 6.dp))
            }
            TextField(
                value = query,
                onValueChange = { query = it },
                placeholder = { Text(UiText.SEARCH_HINT, color = p.inkFaint) },
                leadingIcon = { Icon(Icons.Filled.Search, contentDescription = null, tint = p.inkDim) },
                trailingIcon = {
                    if (query.isNotEmpty()) IconButton(onClick = { query = "" }) { Icon(Icons.Filled.Clear, contentDescription = null, tint = p.inkDim) }
                },
                singleLine = true,
                shape = RoundedCornerShape(24.dp),
                colors = TextFieldDefaults.colors(
                    focusedContainerColor = p.card, unfocusedContainerColor = p.card,
                    focusedIndicatorColor = Color.Transparent, unfocusedIndicatorColor = Color.Transparent,
                    focusedTextColor = p.ink, unfocusedTextColor = p.ink, cursorColor = p.warm,
                ),
                modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp),
            )
            Spacer(Modifier.height(8.dp))
            LazyColumn(Modifier.fillMaxSize()) {
                if (query.isBlank() && favs.isNotEmpty()) {
                    stickyHeader(key = "h_fav") { Header(UiText.FAVORITES) }
                    items(favs, key = { "f_" + it.id }) { st ->
                        StationRow(st, state, true, onSelect, onToggleFavorite)
                    }
                    item(key = "ad") { AdSlot(AdPlacement.STATION_LIST) }
                }
                if (groups.isEmpty()) {
                    item { Text(UiText.NOT_FOUND, color = p.inkDim, modifier = Modifier.padding(24.dp)) }
                }
                groups.forEachIndexed { gi, (province, list) ->
                    val open = collapse.isExpanded(province, query)
                    stickyHeader(key = "h_$province") {
                        ProvinceHeader(province + "  ·  " + Fmt.int(list.size), open, toggleable = query.isBlank()) {
                            openProvinces = collapse.toggle(province).expanded.toList()
                        }
                    }
                    if (open) {
                        items(list, key = { "s_" + it.id }) { st ->
                            Box(Modifier.animateItem()) {
                                StationRow(st, state, st.id in state.favorites, onSelect, onToggleFavorite)
                            }
                        }
                    }
                    // 0.11.0: one banner between province groups (after the sixth), only in the unfiltered list.
                    if (gi == 5 && query.isBlank() && groups.size > 6) item(key = "ad_groups") { AdSlot(AdPlacement.STATION_GROUPS) }
                }
                item { Spacer(Modifier.navigationBarsPadding().height(16.dp)) }
            }
        }
    }
}

@Composable
private fun Header(text: String) {
    val p = LocalOrsi.current
    Text(
        text,
        color = p.ink,
        style = MaterialTheme.typography.labelLarge,
        fontWeight = FontWeight.Bold,
        modifier = Modifier.fillMaxWidth().background(p.bg.copy(alpha = 0.96f)).padding(horizontal = 20.dp, vertical = 8.dp),
    )
}

@Composable
private fun ProvinceHeader(text: String, open: Boolean, toggleable: Boolean, onToggle: () -> Unit) {
    val p = LocalOrsi.current
    val reduceMotion = rememberReduceMotion()
    val rot by animateFloatAsState(
        if (open) 180f else 0f,
        if (reduceMotion) snap() else spring(stiffness = Spring.StiffnessMediumLow), label = "chev",
    )
    Row(
        Modifier.fillMaxWidth().background(p.bg.copy(alpha = 0.96f))
            .clickable(enabled = toggleable, onClick = onToggle)
            .padding(horizontal = 20.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(Modifier.size(width = 4.dp, height = 16.dp).clip(RoundedCornerShape(2.dp)).background(p.panes[(text.length) % 4]))
        Spacer(Modifier.width(10.dp))
        Text(text, color = p.ink, style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.Bold, modifier = Modifier.weight(1f))
        Icon(Icons.Filled.KeyboardArrowDown, contentDescription = null, tint = p.inkDim, modifier = Modifier.rotate(rot))
    }
}

@Composable
private fun StationRow(st: Station, state: WeatherUiState, fav: Boolean, onSelect: (Station) -> Unit, onToggleFavorite: (String) -> Unit) {
    val p = LocalOrsi.current
    val reading: PublicReading? = state.publicReadings[st.id]
    val selected = state.station?.id == st.id
    Row(
        Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 3.dp)
            .clip(RoundedCornerShape(18.dp))
            .background(if (selected) p.card else Color.Transparent)
            .clickable { onSelect(st) }
            .padding(start = 12.dp, end = 4.dp, top = 8.dp, bottom = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(Modifier.weight(1f)) {
            Text(st.displayName, color = p.ink, style = MaterialTheme.typography.titleMedium)
            Text(st.nameEn, color = p.inkFaint, style = MaterialTheme.typography.labelSmall)
        }
        if (reading?.tempC != null) {
            Text(Fmt.temp(reading.tempC), color = p.ink, fontFamily = Display, style = MaterialTheme.typography.headlineSmall)
            Spacer(Modifier.width(4.dp))
        }
        IconButton(onClick = { onToggleFavorite(st.id) }) {
            Icon(
                Icons.Filled.Star,
                contentDescription = UiText.FAVORITES,
                tint = if (fav) (if (p.night) Pane.AMBER_LIGHT else Pane.AMBER) else p.ink.copy(alpha = 0.25f),
            )
        }
    }
}
