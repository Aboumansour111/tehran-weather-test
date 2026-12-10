package ir.tehranweather.test.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CenterAlignedTopAppBar
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import ir.tehranweather.test.data.DailyForecast
import ir.tehranweather.test.data.Digits
import ir.tehranweather.test.data.IrimoDay
import ir.tehranweather.test.data.Jalali
import ir.tehranweather.test.data.Source
import ir.tehranweather.test.data.SourceStatus
import ir.tehranweather.test.data.WeatherCodes
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.TimeZone
import kotlin.math.roundToInt

private fun deg(v: Double?): String = v?.let { Digits.toPersian(it.roundToInt().toString()) + "°" } ?: "—"
private fun fa(v: Number?): String = v?.let { Digits.toPersian(it.toString()) } ?: "—"

private fun clock(millis: Long): String {
    val f = SimpleDateFormat("HH:mm", Locale.US)
    f.timeZone = TimeZone.getTimeZone("Asia/Tehran")
    return Digits.toPersian(f.format(Date(millis)))
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun WeatherScreen(vm: WeatherViewModel) {
    val s by vm.state.collectAsStateWithLifecycle()
    Scaffold(topBar = { CenterAlignedTopAppBar(title = { Text("هواشناسی تهران (تستی)") }) }) { pad ->
        Column(
            Modifier
                .padding(pad)
                .fillMaxSize()
                .verticalScroll(rememberScrollState())
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            CurrentCard(s)
            Row(verticalAlignment = Alignment.CenterVertically) {
                Button(onClick = vm::refresh, enabled = !s.loading) { Text("به‌روزرسانی") }
                if (s.loading) {
                    Spacer(Modifier.size(12.dp))
                    CircularProgressIndicator(Modifier.size(24.dp))
                }
            }
            StatusCard(s)
            val snap = s.snapshot
            if (snap != null && snap.irimoForecast.isNotEmpty()) IrimoForecastCard(snap.irimoForecast)
            if (snap != null && snap.daily.isNotEmpty()) DailyCard(snap.daily)
        }
    }
}

@Composable
private fun CurrentCard(s: WeatherUiState) {
    Card(Modifier.fillMaxWidth()) {
        Column(Modifier.padding(16.dp), horizontalAlignment = Alignment.CenterHorizontally) {
            val snap = s.snapshot
            if (snap == null) {
                Text(if (s.loading) "در حال دریافت…" else "هنوز داده‌ای نیست")
                return@Column
            }
            Text(deg(snap.tempC), fontSize = 64.sp, fontWeight = FontWeight.Bold)
            Text(
                "منبع: " + if (snap.source == Source.IRIMO) "سازمان هواشناسی" else "Open-Meteo",
                style = MaterialTheme.typography.labelLarge,
                color = MaterialTheme.colorScheme.primary,
            )
            Spacer(Modifier.height(8.dp))
            Text(snap.condition ?: "—", style = MaterialTheme.typography.titleMedium)
            val feels = if (snap.source == Source.IRIMO && snap.feelsLikeC != null) " (Open-Meteo)" else ""
            Text("دمای احساسی: ${deg(snap.feelsLikeC)}$feels")
            Text("رطوبت: ${snap.humidity?.let { "٪" + fa(it) } ?: "—"}")
            Text("سرعت باد: ${snap.windKmh?.let { fa((it * 10).roundToInt() / 10.0) + " کیلومتر بر ساعت" } ?: "—"}")
            Spacer(Modifier.height(8.dp))
            Text("آخرین به‌روزرسانی: ساعت ${clock(snap.fetchedAtMillis)}", style = MaterialTheme.typography.bodySmall)
            if (s.offline) {
                Text(
                    "آفلاین — نمایش آخرین داده‌های ذخیره‌شده",
                    color = MaterialTheme.colorScheme.error,
                    style = MaterialTheme.typography.bodySmall,
                )
            }
        }
    }
}

@Composable
private fun StatusCard(s: WeatherUiState) {
    Card(Modifier.fillMaxWidth()) {
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Text("وضعیت آزمایش منابع", style = MaterialTheme.typography.titleMedium)
            StatusLine("سازمان هواشناسی (irimo.ir)", s.irimoStatus, s.loading)
            StatusLine("Open-Meteo", s.openMeteoStatus, s.loading)
        }
    }
}

@Composable
private fun StatusLine(name: String, st: SourceStatus?, loading: Boolean) {
    val text = when {
        st == null -> if (loading) "⏳ در حال آزمایش…" else "—"
        st.ok -> "✅ موفق — ${fa(st.timeMs)} میلی‌ثانیه (HTTP ${fa(st.httpCode)})"
        else -> "❌ خطا: ${st.message ?: "نامشخص"} — کد HTTP: ${st.httpCode?.let { fa(it) } ?: "ندارد"} — ${fa(st.timeMs)} میلی‌ثانیه"
    }
    Column {
        Text(name, fontWeight = FontWeight.Bold)
        Text(text)
    }
}

@Composable
private fun IrimoForecastCard(days: List<IrimoDay>) {
    Card(Modifier.fillMaxWidth()) {
        Column(Modifier.padding(16.dp)) {
            Text("پیش‌بینی ۳ روزه (سازمان هواشناسی)", style = MaterialTheme.typography.titleMedium)
            days.forEach { d ->
                HorizontalDivider(Modifier.padding(vertical = 6.dp))
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                    Text(d.label)
                    Text("کمینه ${deg(d.minC)} / بیشینه ${deg(d.maxC)}")
                }
                d.condition?.let { Text(it, style = MaterialTheme.typography.bodySmall) }
            }
        }
    }
}

@Composable
private fun DailyCard(days: List<DailyForecast>) {
    Card(Modifier.fillMaxWidth()) {
        Column(Modifier.padding(16.dp)) {
            Text("پیش‌بینی ۷ روزه (Open-Meteo)", style = MaterialTheme.typography.titleMedium)
            days.forEach { d ->
                HorizontalDivider(Modifier.padding(vertical = 6.dp))
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                    Text(Jalali.formatIsoDate(d.date))
                    Text("${deg(d.minC)} / ${deg(d.maxC)}")
                }
                Text(
                    WeatherCodes.persian(d.weatherCode) +
                        (d.precipProbability?.let { " — احتمال بارش ٪" + fa(it) } ?: ""),
                    style = MaterialTheme.typography.bodySmall,
                )
            }
        }
    }
}
