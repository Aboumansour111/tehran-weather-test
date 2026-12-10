package ir.tehranweather.test.ui

import androidx.compose.foundation.background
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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import ir.tehranweather.test.BuildConfig
import ir.tehranweather.test.data.Digits
import ir.tehranweather.test.data.Sky

/** Credits and licenses. The only screen that may name the external model's provider (CC BY 4.0 attribution). */
object Credits {
    const val DATA_IRIMO = "دمای فعلی، وضعیت جوی و «پیش‌بینی سازمان هواشناسی» از سامانه عمومی سازمان هواشناسی کشور (webapp.irimo.ir) دریافت می‌شود."
    const val DATA_MODEL = "«مدل خارجی»: Weather data by Open-Meteo.com — مجوز CC BY 4.0. نمودار ساعتی و پیش‌بینی هفت‌روزه مدل از این منبع است."
    const val FONTS = "قلم‌ها: وزیرمتن (Vazirmatn، صابر راستی‌کردار) و لاله‌زار (Lalezar، برنا ایزدپناه) — هر دو با مجوز SIL Open Font License 1.1."
    const val DISCLAIMER = "این برنامه وابسته به سازمان هواشناسی نیست. برای تصمیم‌های حساس، اطلاعیه‌ها و هشدارهای رسمی را ببینید."
}

@Composable
fun AboutScreen(onBack: () -> Unit) {
    Box(Modifier.fillMaxSize()) {
        SkyBackground(Sky.CLEAR, day = false, modifier = Modifier.fillMaxSize())
        Column(Modifier.fillMaxSize().statusBarsPadding().navigationBarsPadding().verticalScroll(rememberScrollState())) {
            Row(Modifier.fillMaxWidth().padding(8.dp), verticalAlignment = Alignment.CenterVertically) {
                IconButton(onClick = onBack) { Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = null, tint = Color.White) }
                Text(UiText.ABOUT, color = Color.White, style = MaterialTheme.typography.headlineSmall)
            }
            Column(Modifier.fillMaxWidth().padding(vertical = 24.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                WeatherGlyph(Sky.PARTLY, true, Modifier.size(96.dp))
                Text(UiText.APP_NAME, color = Color.White, style = MaterialTheme.typography.displaySmall)
                Text("نسخه " + Digits.toPersian(BuildConfig.VERSION_NAME), color = Glass.textDim, style = MaterialTheme.typography.bodyMedium)
            }
            GlassCard(Modifier.padding(horizontal = 16.dp)) {
                listOf(Credits.DATA_IRIMO, Credits.DATA_MODEL, Credits.FONTS, Credits.DISCLAIMER).forEach {
                    Text(it, color = Color.White, style = MaterialTheme.typography.bodyMedium, modifier = Modifier.padding(vertical = 8.dp))
                }
            }
            Spacer(Modifier.height(24.dp).background(Color.Transparent))
        }
    }
}
