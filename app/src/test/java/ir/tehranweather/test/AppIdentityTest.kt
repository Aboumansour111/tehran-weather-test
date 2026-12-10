package ir.tehranweather.test

import ir.tehranweather.test.ui.UiText
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File

/** v0.5.1 rename: launcher label «اُرُسی», applicationId ir.orosi.weather, Kotlin namespace unchanged. */
class AppIdentityTest {
    @Test fun appNameIsOrosi() {
        assertEquals("اُرُسی", UiText.APP_NAME)
        assertEquals("اُرُسی — هواشناسی ایستگاه‌های ایران", UiText.APP_TITLE)
        val strings = File("src/main/res/values/strings.xml").readText()
        assertTrue(strings.contains("<string name=\"app_name\">اُرُسی</string>"))
    }

    @Test fun applicationIdIsOrosi() {
        val gradle = File("build.gradle.kts").readText()
        assertTrue(gradle.contains("applicationId = \"ir.orosi.weather\""))
        assertTrue(gradle.contains("namespace = \"ir.tehranweather.test\""))
        assertTrue(gradle.contains("versionName = \"0.5.1\""))
        assertTrue(gradle.contains("versionCode = 7"))
        assertTrue(gradle.contains("minSdk = 24"))
    }

    @Test fun irimoSourceLabelUnchanged() {
        assertEquals("هواشناسی ایران", UiText.SOURCE_IRIMO)
    }
}
