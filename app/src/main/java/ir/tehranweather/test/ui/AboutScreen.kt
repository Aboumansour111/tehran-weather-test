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
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.foundation.clickable
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import ir.tehranweather.test.BuildConfig
import ir.tehranweather.test.data.Digits
import ir.tehranweather.test.data.Sky

/** Credits and licenses. The only screen that may name the model providers (CC BY 4.0 attribution). */
object Credits {
    const val DATA_IRIMO = "دمای فعلی، وضعیت جوی، «پیش‌بینی هواشناسی ایران» و دیدبانی ایستگاه‌ها در صفحه‌های سردترین و گرم‌ترین و نقشه از سامانه عمومی سازمان هواشناسی کشور (webapp.irimo.ir) دریافت می‌شود."
    const val DATA_MODEL = "پیش‌بینی مدل: مؤسسه هواشناسی نروژ (MET Norway)، مجوز CC BY 4.0. «مدل اروپا» (برای ایران بر پایهٔ مدل مرکز اروپایی پیش‌بینی میان‌مدت، ECMWF)، نمودار ساعتی، پیش‌بینی روزانه و جزئیات بیشتر از این منبع است (Data from MET Norway, api.met.no)."
    const val DATA_AIR = "داده کیفیت هوا: سامانه پایش کیفی هوای کشور، سازمان حفاظت محیط زیست (aqms.doe.ir)"
    const val BOUNDARIES = "مرزهای استانی: geoBoundaries (ODbL)"
    const val FONTS = "قلم‌ها: وزیرمتن (Vazirmatn، صابر راستی‌کردار) و لاله‌زار (Lalezar، برنا ایزدپناه) — هر دو با مجوز SIL Open Font License 1.1."
    const val DISCLAIMER = "این برنامه وابسته به سازمان هواشناسی نیست. برای تصمیم‌های حساس، اطلاعیه‌ها و هشدارهای رسمی را ببینید."
}

@Composable
fun AboutScreen(onBack: () -> Unit) {
    val p = LocalOrsi.current
    Box(Modifier.fillMaxSize().background(p.bg)) {
        Column(Modifier.fillMaxSize().statusBarsPadding().navigationBarsPadding().verticalScroll(rememberScrollState())) {
            Row(Modifier.fillMaxWidth().padding(8.dp), verticalAlignment = Alignment.CenterVertically) {
                IconButton(onClick = onBack) { Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = null, tint = p.ink) }
                Text(UiText.ABOUT, color = p.ink, style = MaterialTheme.typography.headlineSmall)
            }
            HeaderLattice()
            Column(Modifier.fillMaxWidth().padding(vertical = 24.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                WeatherGlyph(Sky.PARTLY, true, Modifier.size(96.dp), cloud = p.ink.copy(alpha = 0.55f), moonCutout = p.bg)
                Text(UiText.APP_NAME, color = p.ink, style = MaterialTheme.typography.displaySmall)
                Text(UiText.APP_TITLE, color = p.inkDim, style = MaterialTheme.typography.titleMedium, textAlign = TextAlign.Center, modifier = Modifier.padding(horizontal = 24.dp))
                Text("نسخه " + Digits.toPersian(BuildConfig.VERSION_NAME), color = p.inkDim, style = MaterialTheme.typography.bodyMedium)
                // 0.14.0: debug builds only — the last ad events, to see on a real phone why no banner shows.
                if (BuildConfig.DEBUG) Text(ir.tehranweather.test.ads.AdsDiag.summary(), color = p.inkFaint, style = MaterialTheme.typography.labelSmall)
            }
            OrsiCard(Modifier.padding(horizontal = 16.dp)) {
                listOf(Credits.DATA_IRIMO, Credits.DATA_MODEL, Credits.DATA_AIR, Credits.BOUNDARIES, Credits.FONTS, Credits.DISCLAIMER).forEach {
                    Text(it, color = p.ink, style = MaterialTheme.typography.bodyMedium, modifier = Modifier.padding(vertical = 8.dp))
                }
            }
            Spacer(Modifier.height(16.dp))
            PrivacyCard()
            Spacer(Modifier.height(24.dp).background(Color.Transparent))
        }
    }
}

@Composable
private fun PrivacyCard() {
    val p = LocalOrsi.current
    val uri = LocalUriHandler.current
    OrsiCard(Modifier.padding(horizontal = 16.dp)) {
        Text(PrivacyText.TITLE, color = p.ink, style = MaterialTheme.typography.titleLarge, modifier = Modifier.padding(top = 4.dp))
        Text(PrivacyText.UPDATED, color = p.inkDim, style = MaterialTheme.typography.bodySmall)
        PrivacyText.SECTIONS.forEach { (heading, body) ->
            Text(heading, color = p.ink, style = MaterialTheme.typography.titleSmall, modifier = Modifier.padding(top = 12.dp))
            Text(body, color = p.ink, style = MaterialTheme.typography.bodyMedium, modifier = Modifier.padding(top = 4.dp))
        }
        listOf("سیاست حریم خصوصی تپسل" to PrivacyText.TAPSELL_POLICY_URL).forEach { (label, url) ->
            Text(
                label, color = p.ink, style = MaterialTheme.typography.bodyMedium, textDecoration = TextDecoration.Underline,
                modifier = Modifier.padding(vertical = 8.dp).clickable { runCatching { uri.openUri(url) } },
            )
        }
    }
}
