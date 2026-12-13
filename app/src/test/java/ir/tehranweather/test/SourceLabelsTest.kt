package ir.tehranweather.test

import ir.tehranweather.test.data.ForecastSource
import ir.tehranweather.test.data.Sky
import ir.tehranweather.test.data.WeatherCodes
import ir.tehranweather.test.ui.Fmt
import ir.tehranweather.test.ui.ProvinceCollapse
import ir.tehranweather.test.ui.UiText
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File

class SourceLabelsTest {
    @Test fun forecastLabelsAreExact() {
        assertEquals("هواشناسی ایران", ForecastSource.IRIMO.label)
        assertEquals("هواشناسی ایران", UiText.SOURCE_IRIMO)
        assertEquals("مقایسه", UiText.COMPARE)
        // Only the two observation notes name the organisation; source labels stay "هواشناسی ایران".
        assertFalse(UiText.all.filter { it != UiText.OBSERVED_NOTE && it != UiText.MAP_SOURCE_NOTE }.any { it.contains("سازمان") })
        assertEquals("مدل خارجی", ForecastSource.MODEL.label)
        assertEquals("مدل خارجی", UiText.SOURCE_MODEL)
        assertFalse(UiText.all.any { it.contains("منبع:") })
    }

    @Test fun provincesStartCollapsedAndSearchExpands() {
        val c = ProvinceCollapse()
        assertFalse(c.isExpanded("تهران", ""))
        assertTrue(c.isExpanded("تهران", "مهر"))
        val o = c.toggle("تهران")
        assertTrue(o.isExpanded("تهران", ""))
        assertFalse(o.isExpanded("فارس", ""))
        assertFalse(o.toggle("تهران").isExpanded("تهران", ""))
        assertTrue(ProvinceCollapse.FAVORITES_EXPANDED)
    }

    @Test fun noVendorOrTechnicalWordingInUiStrings() {
        val banned = listOf("open-meteo", "openmeteo", "http", "ms", "api", "timeout", "json")
        UiText.all.forEach { s -> banned.forEach { b -> assertFalse("$b in $s", s.lowercase().contains(b)) } }
        val xml = File("src/main/res/values/strings.xml").readText()
        assertFalse(xml.contains("Open-Meteo", ignoreCase = true))
    }

    /** Only the About screen (CC BY attribution) may name the external model's provider. */
    @Test fun mainUiSourcesNeverNameTheModelProvider() {
        val ui = File("src/main/java/ir/tehranweather/test/ui")
        val files = ui.listFiles()!!.filter { it.name.endsWith(".kt") && it.name != "AboutScreen.kt" }
        assertTrue(files.size >= 5)
        files.forEach { f -> assertFalse(f.name, f.readText().contains("Open-Meteo", ignoreCase = true)) }
        // 0.8.9: Open-Meteo is no longer used, so About no longer credits it.
        assertFalse(File(ui, "AboutScreen.kt").readText().contains("Open-Meteo", ignoreCase = true))
    }

    @Test fun persianNumbersAndSky() {
        assertEquals("۷°", Fmt.temp(7.2))
        assertEquals("\u200E−۳°", Fmt.temp(-2.6))
        assertEquals("۴۵٪", Fmt.percent(45))
        assertEquals("بیش از ۱۰ کیلومتر", Fmt.visibility(9999.0))
        assertEquals("۴ کیلومتر", Fmt.visibility(4000.0))
        assertEquals(Sky.SNOW, WeatherCodes.sky("ابری همراه با بارش برف", 0))
        assertEquals(Sky.CLEAR, WeatherCodes.sky("صاف", 3))
        assertEquals(Sky.CLOUDY, WeatherCodes.sky(null, 3))
        assertEquals(Sky.PARTLY, WeatherCodes.sky("صاف تا کمی ابری", null))
        assertEquals(Sky.CLEAR, WeatherCodes.sky(null, null))
        assertEquals(Sky.CLEAR, WeatherCodes.sky("صاف همراه با وزش باد", null))
        assertEquals(Sky.FOG, WeatherCodes.sky("مه صبحگاهی", null))
        assertEquals(Sky.PARTLY, WeatherCodes.sky("کمی ابری تا نیمه ابری و مه صبحگاهی", null))
    }
}
