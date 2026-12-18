package ir.tehranweather.test.ui

import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.snap
import androidx.compose.animation.core.spring
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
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
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.KeyboardArrowDown
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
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
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import ir.tehranweather.test.ads.AdPlacement
import ir.tehranweather.test.data.ObservedRain
import ir.tehranweather.test.data.RainPeriod
import ir.tehranweather.test.data.RainProvince
import ir.tehranweather.test.data.RainRecord
import ir.tehranweather.test.data.RainRecordState
import ir.tehranweather.test.data.RainStation
import ir.tehranweather.test.data.Station

/** Province sections after which the banner slot sits on the 6-/24-hour screens (between sections, never inside one). */
private const val AD_AFTER_PROVINCES = 3

@Composable
internal fun RainHeader(title: String, loading: Boolean, onBack: () -> Unit, onReload: () -> Unit) {
    val p = LocalOrsi.current
    Row(Modifier.fillMaxWidth().padding(8.dp), verticalAlignment = Alignment.CenterVertically) {
        IconButton(onClick = onBack) { Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = null, tint = p.ink) }
        Text(title, color = p.ink, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold, modifier = Modifier.weight(1f), maxLines = 2)
        IconButton(onClick = onReload, enabled = !loading) {
            Icon(Icons.Filled.Refresh, contentDescription = UiText.RELOAD, tint = if (loading) p.inkFaint else p.ink)
        }
    }
    HeaderLattice()
    ScreenTabs()
}

@Composable
private fun RainLoading() {
    val p = LocalOrsi.current
    OrsiCard(Modifier.padding(horizontal = 12.dp)) {
        Text(RainText.LOADING, color = p.ink, style = MaterialTheme.typography.bodyMedium)
        Spacer(Modifier.height(10.dp))
        LatticeLoading(progress = null)
    }
}

@Composable
internal fun RainNotice(message: String, onRetry: (() -> Unit)?) {
    val p = LocalOrsi.current
    OrsiCard(Modifier.padding(horizontal = 12.dp)) {
        Text(message, color = p.ink, style = MaterialTheme.typography.bodyMedium)
        if (onRetry != null) {
            Spacer(Modifier.height(10.dp))
            OutlinedButton(onClick = onRetry) { Text(UiText.RETRY, color = p.ink) }
        }
    }
}

@Composable
internal fun RainFoot(fetchedAt: Long, reportAt: Long?, offline: Boolean, note: String) {
    val p = LocalOrsi.current
    val now = System.currentTimeMillis()
    Column(Modifier.fillMaxWidth().padding(horizontal = 20.dp, vertical = 4.dp)) {
        if (reportAt != null) Text(RainText.reportTime(reportAt, now), color = p.inkDim, style = MaterialTheme.typography.labelMedium)
        Text(UpdatedLabel.of(fetchedAt, now), color = p.inkDim, style = MaterialTheme.typography.labelSmall)
        if (offline) Text(UiText.OFFLINE, color = p.inkDim, style = MaterialTheme.typography.labelSmall)
        Text(note, color = p.inkDim, style = MaterialTheme.typography.labelSmall)
    }
}

/** «بارش ۶ ساعته» / «بارش ۲۴ ساعته»: every station grouped by province, expandable sections, wettest first. */
@Composable
fun RainScreen(
    period: RainPeriod,
    state: WeatherUiState,
    onBack: () -> Unit,
    onReload: () -> Unit,
    onSelect: (Station) -> Unit,
) {
    val p = LocalOrsi.current
    val ui = state.rain
    val result = ui.result
    val groups: List<RainProvince> = remember(result, state.stations, period) {
        if (result == null || state.stations.isEmpty()) emptyList() else ObservedRain.groupByProvince(result, state.stations, period)
    }
    val countryMax = remember(groups) { groups.mapNotNull { it.max }.maxOrNull() ?: 0.0 }
    // The wettest province starts open; a tap flips any section.
    var flipped by rememberSaveable(period) { mutableStateOf(listOf<String>()) }
    Box(Modifier.fillMaxSize().background(p.bg)) {
        Column(Modifier.fillMaxSize().statusBarsPadding()) {
            RainHeader(RainText.title(period), ui.loading, onBack, onReload)
            LazyColumn(Modifier.fillMaxSize(), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                if (ui.loading || (groups.isEmpty() && !ui.error)) item(key = "loading") { RainLoading() }
                if (groups.isEmpty()) {
                    if (!ui.loading && ui.error) item(key = "error") { RainNotice(RainText.ERROR, onReload) }
                } else {
                    if (ui.error && !ui.loading) item(key = "stale") { RainNotice(RainText.REFRESH_FAILED, onReload) }
                    groups.forEachIndexed { i, g ->
                        val open = (i == 0) != (g.province in flipped)
                        item(key = "p_" + g.province) {
                            ProvinceSection(g, open, countryMax, onToggle = {
                                flipped = if (g.province in flipped) flipped - g.province else flipped + g.province
                            }, onSelect = onSelect)
                        }
                        if (i == AD_AFTER_PROVINCES - 1 && groups.size > AD_AFTER_PROVINCES) {
                            item(key = "ad") { AdSlot(if (period == RainPeriod.H6) AdPlacement.RAIN6_LIST else AdPlacement.RAIN24_LIST) }
                        }
                    }
                    if (result != null) item(key = "foot") { RainFoot(result.fetchedAtMillis, result.reportAtMillis, ui.offline, RainText.note(period)) }
                }
                item { Spacer(Modifier.navigationBarsPadding().height(16.dp)) }
            }
        }
    }
}

@Composable
private fun ProvinceSection(g: RainProvince, open: Boolean, countryMax: Double, onToggle: () -> Unit, onSelect: (Station) -> Unit) {
    val p = LocalOrsi.current
    val reduceMotion = rememberReduceMotion()
    val rot by animateFloatAsState(
        if (open) 180f else 0f,
        if (reduceMotion) snap() else spring(stiffness = Spring.StiffnessMediumLow), label = "chev",
    )
    OrsiCard(Modifier.padding(horizontal = 12.dp), padding = 6) {
        Row(
            Modifier.fillMaxWidth()
                .clip(RoundedCornerShape(14.dp))
                .clickable(onClickLabel = if (open) RainText.COLLAPSE else RainText.EXPAND, onClick = onToggle)
                .semantics(mergeDescendants = true) { heading(); stateDescription = if (open) RainText.COLLAPSE else RainText.EXPAND }
                .padding(horizontal = 8.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            val accent = if (g.max != null && g.max > 0.0) p.cool else p.wood.copy(alpha = 0.5f)
            Box(Modifier.size(width = 4.dp, height = 30.dp).clip(RoundedCornerShape(2.dp)).background(accent))
            Spacer(Modifier.width(10.dp))
            Column(Modifier.weight(1f)) {
                Text(g.province, color = p.ink, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                Text(RainText.provinceSummary(g.max, g.total), color = p.inkDim, style = MaterialTheme.typography.labelMedium)
                Text(RainText.reported(g.reported, g.stations.size), color = p.inkDim, style = MaterialTheme.typography.labelSmall)
            }
            Icon(Icons.Filled.KeyboardArrowDown, contentDescription = null, tint = p.inkDim, modifier = Modifier.rotate(rot))
        }
        if (open) {
            LatticeRule(Modifier.padding(horizontal = 8.dp, vertical = 2.dp))
            g.stations.forEachIndexed { i, s -> RainRow(s, countryMax, showDivider = i > 0, onSelect = onSelect) }
        }
    }
}

@Composable
private fun RainRow(s: RainStation, countryMax: Double, showDivider: Boolean, onSelect: (Station) -> Unit) {
    val p = LocalOrsi.current
    val label = RainText.amount(s.mm)
    val word = RainText.intensity(s.mm)
    Column(Modifier.fillMaxWidth()) {
        if (showDivider) Box(Modifier.fillMaxWidth().height(1.dp).background(p.hairline))
        Row(
            Modifier.fillMaxWidth()
                .clip(RoundedCornerShape(12.dp))
                .clickable { onSelect(s.station) }
                .semantics(mergeDescendants = true) { contentDescription = s.station.nameFa + "، " + label + (word?.let { "، $it" } ?: "") }
                .padding(horizontal = 8.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Column(Modifier.weight(1f)) {
                Text(s.station.nameFa, color = p.ink, style = MaterialTheme.typography.bodyMedium, maxLines = 1)
                val frac = if (s.mm != null && countryMax > 0) (s.mm / countryMax).toFloat().coerceIn(0f, 1f) else 0f
                if (frac > 0f) {
                    Spacer(Modifier.height(4.dp))
                    Box(Modifier.fillMaxWidth().height(4.dp).clip(RoundedCornerShape(2.dp)).background(p.track)) {
                        Box(Modifier.fillMaxWidth(frac).height(4.dp).clip(RoundedCornerShape(2.dp)).background(p.cool))
                    }
                }
            }
            Spacer(Modifier.width(12.dp))
            // fixed-width amount column so every bar track has the same length (screenshot review 0.11.0)
            Column(Modifier.width(104.dp), horizontalAlignment = Alignment.End) {
                Text(
                    label,
                    textAlign = TextAlign.End,
                    maxLines = 1,
                    color = if (s.mm == null) p.inkDim else p.ink,
                    style = if (s.mm == null) MaterialTheme.typography.labelMedium else MaterialTheme.typography.titleSmall,
                    fontWeight = if (s.mm != null && s.mm > 0) FontWeight.Bold else FontWeight.Normal,
                )
                // 0.13.0: intensity word (ناچیز … سهمگین) under the amount
                if (word != null) Text(word, color = p.inkDim, style = MaterialTheme.typography.labelSmall, maxLines = 1)
            }
        }
    }
}

/** «رکورد بارش امروز»: the ten wettest stations of the country by observed 24-hour precipitation. */
@Composable
fun RainRecordScreen(
    state: WeatherUiState,
    onBack: () -> Unit,
    onReload: () -> Unit,
    onSelect: (Station) -> Unit,
) {
    val p = LocalOrsi.current
    val ui = state.rain
    val result = ui.result
    val rec: RainRecordState? = remember(result, state.stations) {
        if (result == null || state.stations.isEmpty()) null else ObservedRain.record(result, state.stations)
    }
    Box(Modifier.fillMaxSize().background(p.bg)) {
        Column(Modifier.fillMaxSize().statusBarsPadding()) {
            RainHeader(RainText.RECORD, ui.loading, onBack, onReload)
            LazyColumn(Modifier.fillMaxSize(), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                if (ui.loading || (rec == null && !ui.error)) item(key = "loading") { RainLoading() }
                if (rec == null) {
                    if (!ui.loading && ui.error) item(key = "error") { RainNotice(RainText.ERROR, onReload) }
                } else {
                    if (ui.error && !ui.loading) item(key = "stale") { RainNotice(RainText.REFRESH_FAILED, onReload) }
                    when (rec) {
                        is RainRecordState.Ranked -> {
                            item(key = "lead") { RecordLeader(rec.rows.first(), onSelect) }
                            val rest = rec.rows.drop(1)
                            if (rest.isNotEmpty()) item(key = "list") {
                                OrsiCard(Modifier.padding(horizontal = 12.dp), padding = 6) {
                                    rest.forEachIndexed { i, r -> RecordRow(r, showDivider = i > 0, onSelect = onSelect) }
                                }
                            }
                            item(key = "ad") { AdSlot(AdPlacement.RAIN_RECORD_BOTTOM) }
                        }
                        RainRecordState.NoRainToday -> item(key = "dry") {
                            OrsiCard(Modifier.padding(horizontal = 12.dp)) {
                                Text(RainText.NO_RAIN_TODAY, color = p.ink, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                                Spacer(Modifier.height(4.dp))
                                Text(RainText.NO_RAIN_TODAY_NOTE, color = p.inkDim, style = MaterialTheme.typography.bodySmall)
                            }
                        }
                        RainRecordState.NoReports -> item(key = "none") { RainNotice(RainText.NO_REPORTS, onReload) }
                    }
                    if (result != null) item(key = "foot") { RainFoot(result.fetchedAtMillis, result.reportAtMillis, ui.offline, RainText.RECORD_NOTE) }
                }
                item { Spacer(Modifier.navigationBarsPadding().height(16.dp)) }
            }
        }
    }
}

@Composable
private fun RecordLeader(r: RainRecord, onSelect: (Station) -> Unit) {
    val p = LocalOrsi.current
    Column(
        Modifier.padding(horizontal = 12.dp).fillMaxWidth()
            .clip(RoundedCornerShape(22.dp))
            .background(p.card)
            .clickable { onSelect(r.station) }
            .semantics(mergeDescendants = true) {
                contentDescription = RainText.rank(r.rank) + "، " + r.station.nameFa + "، " + r.station.province + "، " + RainText.amount(r.mm)
            }
            .padding(horizontal = 18.dp, vertical = 16.dp),
    ) {
        Box(Modifier.size(width = 36.dp, height = 4.dp).clip(RoundedCornerShape(2.dp)).background(p.cool))
        Spacer(Modifier.height(10.dp))
        Row(verticalAlignment = Alignment.CenterVertically) {
            RankBadge(r.rank, 36)
            Spacer(Modifier.width(12.dp))
            Column(Modifier.weight(1f)) {
                Text(r.station.nameFa, color = p.ink, style = MaterialTheme.typography.headlineSmall, maxLines = 2)
                Text(r.station.province, color = p.inkDim, style = MaterialTheme.typography.bodyMedium)
            }
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                Text(Fmt.decimal1(r.mm), color = p.cool, fontFamily = Display, fontSize = 44.sp)
                // 0.12.0: the organisation's intensity word under the amount (ناچیز … سهمگین).
                Text(RainText.UNIT + " · " + ir.tehranweather.test.data.RainIntensity.label(r.mm), color = p.inkDim, style = MaterialTheme.typography.labelMedium)
            }
        }
    }
}

@Composable
private fun RankBadge(rank: Int, sizeDp: Int) {
    val p = LocalOrsi.current
    Box(Modifier.size(sizeDp.dp).clip(CircleShape).background(p.panes[rank % 4]), contentAlignment = Alignment.Center) {
        Text(Fmt.int(rank), color = p.onPane, style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.Bold)
    }
}

@Composable
private fun RecordRow(r: RainRecord, showDivider: Boolean, onSelect: (Station) -> Unit) {
    val p = LocalOrsi.current
    Column(Modifier.fillMaxWidth()) {
        if (showDivider) Box(Modifier.fillMaxWidth().height(1.dp).background(p.hairline))
        Row(
            Modifier.fillMaxWidth()
                .clip(RoundedCornerShape(14.dp))
                .clickable { onSelect(r.station) }
                .semantics(mergeDescendants = true) {
                    contentDescription = RainText.rank(r.rank) + "، " + r.station.nameFa + "، " + r.station.province + "، " + RainText.amount(r.mm)
                }
                .padding(horizontal = 8.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            RankBadge(r.rank, 28)
            Spacer(Modifier.width(12.dp))
            Column(Modifier.weight(1f)) {
                Text(r.station.nameFa, color = p.ink, style = MaterialTheme.typography.titleSmall, maxLines = 1)
                Text(r.station.province, color = p.inkDim, style = MaterialTheme.typography.labelSmall, maxLines = 1)
            }
            Text(RainText.amount(r.mm), color = p.ink, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
        }
    }
}
