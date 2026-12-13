package ir.tehranweather.test.ui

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
import androidx.compose.foundation.lazy.items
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
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import ir.tehranweather.test.ads.AdPlacement
import ir.tehranweather.test.data.Digits
import ir.tehranweather.test.data.ExtremeKind
import ir.tehranweather.test.data.Jalali
import ir.tehranweather.test.data.NationalExtremes
import ir.tehranweather.test.data.RankedStation
import ir.tehranweather.test.data.Sky
import ir.tehranweather.test.data.Station
import ir.tehranweather.test.data.WeatherCodes
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.TimeZone

/** "به‌روزشده: ساعت ۱۹:۴۵", with the Persian date in front when the sweep is not from today (Tehran time). */
object UpdatedLabel {
    fun of(fetchedAtMillis: Long, nowMillis: Long): String {
        val tz = TimeZone.getTimeZone("Asia/Tehran")
        val day = SimpleDateFormat("yyyy-MM-dd", Locale.US).apply { timeZone = tz }
        val clock = SimpleDateFormat("HH:mm", Locale.US).apply { timeZone = tz }
        val iso = day.format(Date(fetchedAtMillis))
        val time = Digits.toPersian(clock.format(Date(fetchedAtMillis)))
        return if (iso == day.format(Date(nowMillis))) UiText.UPDATED_AT + " " + time
        else "به‌روزشده: " + Jalali.formatIsoDate(iso) + "، ساعت " + time
    }
}

@Composable
fun ExtremesScreen(
    kind: ExtremeKind,
    state: WeatherUiState,
    onBack: () -> Unit,
    onReload: () -> Unit,
    onSelect: (Station) -> Unit,
) {
    val p = LocalOrsi.current
    val ex = state.extremes
    val result = ex.result
    val ranked: List<RankedStation> = remember(result, state.stations, kind) {
        if (result == null) emptyList() else NationalExtremes.rank(result, state.stations, kind)
    }
    val title = if (kind == ExtremeKind.COLDEST) UiText.COLDEST_NOW else UiText.WARMEST_NOW
    Box(Modifier.fillMaxSize().background(p.bg)) {
        Column(Modifier.fillMaxSize().statusBarsPadding()) {
            Row(Modifier.fillMaxWidth().padding(8.dp), verticalAlignment = Alignment.CenterVertically) {
                IconButton(onClick = onBack) { Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = null, tint = p.ink) }
                Text(
                    title, color = p.ink, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold,
                    modifier = Modifier.weight(1f), maxLines = 2,
                )
                IconButton(onClick = onReload, enabled = !ex.loading) {
                    Icon(Icons.Filled.Refresh, contentDescription = UiText.RELOAD, tint = if (ex.loading) p.inkFaint else p.ink)
                }
            }
            LazyColumn(
                Modifier.fillMaxSize(),
                verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                if (ex.loading || (ranked.isEmpty() && !ex.error)) item(key = "progress") { Progress(ex.progressDone, ex.progressTotal) }
                if (ranked.isEmpty()) {
                    if (!ex.loading && ex.error) item(key = "error") { ErrorCard(UiText.EXTREMES_ERROR, onReload) }
                } else {
                    if (ex.error && !ex.loading) item(key = "stale") { StaleNote(onReload) }
                    item(key = "lead") { LeaderCard(ranked.first(), kind, onSelect) }
                    val rest = ranked.drop(1)
                    if (rest.isNotEmpty()) item(key = "list") {
                        OrsiCard(Modifier.padding(horizontal = 12.dp), padding = 6) {
                            rest.forEachIndexed { i, r -> RankRow(r, showDivider = i > 0, onSelect = onSelect) }
                        }
                    }
                    item(key = "ad") { AdSlot(AdPlacement.EXTREMES_BOTTOM) }
                    if (result != null) item(key = "foot") {
                        Column(Modifier.fillMaxWidth().padding(horizontal = 20.dp, vertical = 4.dp)) {
                            Text(UpdatedLabel.of(result.fetchedAtMillis, System.currentTimeMillis()), color = p.inkDim, style = MaterialTheme.typography.labelMedium)
                            if (ex.offline) Text(UiText.OFFLINE, color = p.inkDim, style = MaterialTheme.typography.labelSmall)
                            if (result.partial) Text(UiText.checked(result.checked, result.total), color = p.inkDim, style = MaterialTheme.typography.labelSmall)
                            Text(UiText.OBSERVED_NOTE, color = p.inkFaint, style = MaterialTheme.typography.labelSmall)
                        }
                    }
                }
                item { Spacer(Modifier.navigationBarsPadding().height(16.dp)) }
            }
        }
    }
}

@Composable
private fun Progress(done: Int, total: Int) {
    val p = LocalOrsi.current
    OrsiCard(Modifier.padding(horizontal = 12.dp)) {
        Text(UiText.EXTREMES_LOADING, color = p.ink, style = MaterialTheme.typography.bodyMedium)
        Spacer(Modifier.height(10.dp))
        val frac = if (total > 0) (done.toFloat() / total).coerceIn(0f, 1f) else 0f
        LinearProgressIndicator(
            progress = { frac },
            modifier = Modifier.fillMaxWidth().height(6.dp).clip(CircleShape),
            color = p.warm,
            trackColor = p.track,
        )
        Spacer(Modifier.height(6.dp))
        Text(UiText.progress(done, total), color = p.inkDim, style = MaterialTheme.typography.labelSmall)
    }
}

@Composable
private fun ErrorCard(message: String, onRetry: () -> Unit) {
    val p = LocalOrsi.current
    OrsiCard(Modifier.padding(horizontal = 12.dp)) {
        Text(message, color = p.ink, style = MaterialTheme.typography.bodyLarge)
        Spacer(Modifier.height(12.dp))
        OutlinedButton(onClick = onRetry) { Text(UiText.RETRY, color = p.ink) }
    }
}

@Composable
private fun StaleNote(onRetry: () -> Unit) {
    val p = LocalOrsi.current
    OrsiCard(Modifier.padding(horizontal = 12.dp)) {
        Text(UiText.EXTREMES_REFRESH_FAILED, color = p.ink, style = MaterialTheme.typography.bodyMedium)
        Spacer(Modifier.height(8.dp))
        OutlinedButton(onClick = onRetry) { Text(UiText.RETRY, color = p.ink) }
    }
}

private fun skyOf(r: RankedStation): Sky = WeatherCodes.skyOfText(r.conditionFa) ?: WeatherCodes.skyOfCode(r.weatherCode) ?: Sky.CLEAR

@Composable
private fun LeaderCard(r: RankedStation, kind: ExtremeKind, onSelect: (Station) -> Unit) {
    val p = LocalOrsi.current
    val accent = if (kind == ExtremeKind.COLDEST) p.cool else p.warm
    Box(Modifier.padding(horizontal = 12.dp)) {
        Column(
            Modifier.fillMaxWidth()
                .clip(RoundedCornerShape(22.dp))
                .background(p.card)
                .clickable { onSelect(r.station) }
                .padding(horizontal = 18.dp, vertical = 16.dp),
        ) {
            Box(Modifier.size(width = 36.dp, height = 4.dp).clip(RoundedCornerShape(2.dp)).background(accent))
            Spacer(Modifier.height(10.dp))
            Row(verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f)) {
                    Text(r.station.nameFa, color = p.ink, style = MaterialTheme.typography.headlineSmall, maxLines = 2)
                    Text(r.station.province, color = p.inkDim, style = MaterialTheme.typography.bodyMedium)
                    Spacer(Modifier.height(4.dp))
                    Text(r.conditionFa ?: WeatherCodes.persian(r.weatherCode), color = p.inkDim, style = MaterialTheme.typography.labelMedium)
                }
                WeatherGlyph(
                    skyOf(r), !p.night, Modifier.size(56.dp),
                    cloud = p.ink.copy(alpha = if (p.night) 0.75f else 0.55f), moonCutout = p.card,
                )
                Spacer(Modifier.width(10.dp))
                Text(Fmt.temp(r.tempC), color = accent, fontFamily = Display, fontSize = 52.sp)
            }
        }
    }
}

@Composable
private fun RankRow(r: RankedStation, showDivider: Boolean, onSelect: (Station) -> Unit) {
    val p = LocalOrsi.current
    Column(Modifier.fillMaxWidth()) {
        if (showDivider) Box(Modifier.fillMaxWidth().height(1.dp).background(p.hairline))
        Row(
            Modifier.fillMaxWidth()
                .clip(RoundedCornerShape(14.dp))
                .clickable { onSelect(r.station) }
                .padding(horizontal = 8.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Box(Modifier.size(28.dp).clip(CircleShape).background(p.panes[r.rank % 4]), contentAlignment = Alignment.Center) {
                Text(Fmt.int(r.rank), color = p.onPane, style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.Bold)
            }
            Spacer(Modifier.width(12.dp))
            Column(Modifier.weight(1f)) {
                Text(r.station.nameFa, color = p.ink, style = MaterialTheme.typography.titleSmall, maxLines = 1)
                Text(r.station.province, color = p.inkFaint, style = MaterialTheme.typography.labelSmall, maxLines = 1)
            }
            WeatherGlyph(
                skyOf(r), !p.night, Modifier.size(24.dp),
                cloud = p.ink.copy(alpha = if (p.night) 0.75f else 0.55f), moonCutout = p.card,
            )
            Spacer(Modifier.width(8.dp))
            Text(Fmt.temp(r.tempC), color = p.ink, fontFamily = Display, style = MaterialTheme.typography.titleLarge)
        }
    }
}
