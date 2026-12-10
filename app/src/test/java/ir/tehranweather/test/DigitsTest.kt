package ir.tehranweather.test

import ir.tehranweather.test.data.Digits
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class DigitsTest {
    @Test fun persianDigitsToAscii() {
        assertEquals("0123456789", Digits.toAscii("۰۱۲۳۴۵۶۷۸۹"))
        assertEquals("0123456789", Digits.toAscii("٠١٢٣٤٥٦٧٨٩"))
        assertEquals("15° c", Digits.toAscii("۱۵° c"))
        assertEquals("-2.5", Digits.toAscii("−۲٫۵"))
        assertEquals("abc 12", Digits.toAscii("abc 12"))
    }

    @Test fun parseNumberHandlesNoData() {
        assertEquals(15.0, Digits.parseNumber("۱۵° c")!!, 0.0)
        assertEquals(-2.0, Digits.parseNumber("-۲°")!!, 0.0)
        assertEquals(0.0, Digits.parseNumber("صفر°")!!, 0.0)
        assertNull(Digits.parseNumber("--"))
        assertNull(Digits.parseNumber("-"))
        assertNull(Digits.parseNumber(""))
        assertNull(Digits.parseNumber("   "))
        assertNull(Digits.parseNumber(null))
    }

    @Test fun toPersian() {
        assertEquals("۱۹:۰۵", Digits.toPersian("19:05"))
    }
}
