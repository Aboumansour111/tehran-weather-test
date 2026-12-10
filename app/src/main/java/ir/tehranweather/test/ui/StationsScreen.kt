package ir.tehranweather.test.ui

import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.draw.rotate
import androidx.compose.material.icons.filled.KeyboardArrowDown
import androidx.compose.animation.core.Spring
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
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Clear
import androidx.compose.material.icons.filled.Favorite
import androidx.compose.material.icons.filled.FavoriteBorder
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
    onBack: () -> Unit,
    onSelect: (Station) -> Unit,
    onToggleFavorite: (String) -> Unit,
) {
    var query by rememberSaveable { mutableStateOf("") }
    var openProvinces by rememberSaveable { mutableStateOf(emptyList<String>()) }
    val collapse = ProvinceCollapse(openProvinces.toSet())
    val results = remember(state.stations, query) { StationParsers.search(state.stations, query) }
    val groups = remember(results) { StationParsers.groupByProvince(results) }
    val favs = remember(state.stations, state.favorites) {
        state.favorites.mapNotNull { id -> state.stations.firstOrNull { it.id == id } }
    }
    val t = state.snapshot?.tempC
    val bg = TempScale.background(t)
    val surface = TempScale.surface(t)
    Box(Modifier.fillMaxSize().sharedContainer("stations").background(bg)) {
        Column(Modifier.fillMaxSize().statusBarsPadding().imePadding()) {
            Row(Modifier.fillMaxWidth().padding(8.dp), verticalAlignment = Alignment.CenterVertically) {
                IconButton(onClick = onBack) { Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = null, tint = Color.White) }
                Text(UiText.STATIONS, color = Color.White, style = MaterialTheme.typography.headlineSmall)
            }
            TextField(
                value = query,
                onValueChange = { query = it },
                placeholder = { Text(UiText.SEARCH_HINT, color = Glass.textFaint) },
                leadingIcon = { Icon(Icons.Filled.Search, contentDescription = null, tint = Glass.textDim) },
                trailingIcon = {
                    if (query.isNotEmpty()) IconButton(onClick = { query = "" }) { Icon(Icons.Filled.Clear, contentDescription = null, tint = Glass.textDim) }
                },
                singleLine = true,
                shape = RoundedCornerShape(24.dp),
                colors = TextFieldDefaults.colors(
                    focusedContainerColor = TempScale.surfaceHigh(t), unfocusedContainerColor = surface,
                    focusedIndicatorColor = Color.Transparent, unfocusedIndicatorColor = Color.Transparent,
                    focusedTextColor = Color.White, unfocusedTextColor = Color.White, cursorColor = Color.White,
                ),
                modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp),
            )
            Spacer(Modifier.height(8.dp))
            LazyColumn(Modifier.fillMaxSize()) {
                if (query.isBlank() && favs.isNotEmpty()) {
                    stickyHeader(key = "h_fav") { Header(UiText.FAVORITES, bg) }
                    items(favs, key = { "f_" + it.id }) { st ->
                        StationRow(st, state, true, onSelect, onToggleFavorite, surface)
                    }
                    item(key = "ad") { AdSlot(AdPlacement.STATION_LIST, container = surface) }
                }
                if (groups.isEmpty()) {
                    item { Text(UiText.NOT_FOUND, color = Glass.textDim, modifier = Modifier.padding(24.dp)) }
                }
                groups.forEach { (province, list) ->
                    val open = collapse.isExpanded(province, query)
                    stickyHeader(key = "h_$province") {
                        ProvinceHeader(province + "  ·  " + Fmt.int(list.size), open, toggleable = query.isBlank(), bg) {
                            openProvinces = collapse.toggle(province).expanded.toList()
                        }
                    }
                    if (open) {
                        items(list, key = { "s_" + it.id }) { st ->
                            Box(Modifier.animateItem()) {
                                StationRow(st, state, st.id in state.favorites, onSelect, onToggleFavorite, surface)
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
private fun Header(text: String, bg: Color) {
    Text(
        text,
        color = Color.White,
        style = MaterialTheme.typography.labelLarge,
        fontWeight = FontWeight.Bold,
        modifier = Modifier.fillMaxWidth().background(bg).padding(horizontal = 20.dp, vertical = 10.dp),
    )
}

@Composable
private fun ProvinceHeader(text: String, open: Boolean, toggleable: Boolean, bg: Color, onToggle: () -> Unit) {
    val rot by animateFloatAsState(if (open) 180f else 0f, spring(stiffness = Spring.StiffnessMediumLow), label = "chev")
    Row(
        Modifier.fillMaxWidth().background(bg)
            .clickable(enabled = toggleable, onClick = onToggle)
            .padding(horizontal = 20.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(text, color = Color.White, style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.Bold, modifier = Modifier.weight(1f))
        Icon(Icons.Filled.KeyboardArrowDown, contentDescription = null, tint = Glass.textDim, modifier = Modifier.rotate(rot))
    }
}

@Composable
private fun StationRow(st: Station, state: WeatherUiState, fav: Boolean, onSelect: (Station) -> Unit, onToggleFavorite: (String) -> Unit, surface: Color) {
    val reading: PublicReading? = state.publicReadings[st.id]
    val selected = state.station?.id == st.id
    Row(
        Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 3.dp)
            .clip(RoundedCornerShape(18.dp))
            .background(if (selected) surface else Color.Transparent)
            .clickable { onSelect(st) }
            .padding(start = 12.dp, end = 4.dp, top = 8.dp, bottom = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(Modifier.weight(1f)) {
            Text(st.nameFa, color = Color.White, style = MaterialTheme.typography.titleMedium)
            Text(st.nameEn, color = Glass.textFaint, style = MaterialTheme.typography.labelSmall)
        }
        if (reading?.tempC != null) {
            val chip = TempScale.color(reading.tempC)
            Text(
                Fmt.temp(reading.tempC), color = TempScale.onColor(chip), fontFamily = Display, style = MaterialTheme.typography.titleLarge,
                textAlign = TextAlign.Center,
                modifier = Modifier.width(58.dp).clip(RoundedCornerShape(14.dp)).background(chip).padding(vertical = 2.dp),
            )
            Spacer(Modifier.width(4.dp))
        }
        IconButton(onClick = { onToggleFavorite(st.id) }) {
            Icon(
                if (fav) Icons.Filled.Favorite else Icons.Filled.FavoriteBorder,
                contentDescription = UiText.FAVORITES,
                tint = if (fav) Color.White else Glass.textFaint,
            )
        }
    }
}
