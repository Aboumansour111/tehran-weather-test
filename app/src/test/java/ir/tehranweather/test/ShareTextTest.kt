package ir.tehranweather.test

import ir.tehranweather.test.data.IrimoDay
import ir.tehranweather.test.ui.ShareText
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class ShareTextTest {
    @Test fun forecastText() {
        val t = ShareText.forecast("تهران مهرآباد", listOf(IrimoDay("امروز", "نیمه ابری", 3.0, 11.4), IrimoDay("فردا", null, null, null)))
        assertEquals("پیش‌بینی هوا تهران مهرآباد · سازمان هواشناسی\nامروز: نیمه ابری، کمینه ۳°، بیشینه ۱۱°", t)
        assertNull(ShareText.forecast("x", emptyList()))
    }
}
