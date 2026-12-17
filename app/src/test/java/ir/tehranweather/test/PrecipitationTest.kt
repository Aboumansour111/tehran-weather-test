package ir.tehranweather.test

import ir.tehranweather.test.data.DailyForecast
import ir.tehranweather.test.data.ForecastSource
import ir.tehranweather.test.data.IrimoDay
import ir.tehranweather.test.data.Jalali
import ir.tehranweather.test.data.MetNo
import ir.tehranweather.test.data.WeatherSnapshot
import ir.tehranweather.test.ui.DayCaption
import ir.tehranweather.test.ui.Fmt
import ir.tehranweather.test.ui.UiText
import ir.tehranweather.test.ui.dayCaption
import kotlinx.serialization.json.Json
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/** 0.5.0: daily/hourly precipitation amounts from the external model and how they are shown. */
class PrecipitationTest {
    private fun res(name: String) = javaClass.classLoader!!.getResource(name)!!.readText(Charsets.UTF_8)

    @Test fun parsesDailyAndHourlyAmountsFromRealResponse() {
        val d = MetNo.parse(res("metno_complete_tehran.json"), MetNoTest.NOW, 35.69, 51.31)!!
        assertEquals(7, d.daily.size)
        assertEquals(48, d.hourly.size)
        assertEquals(0.0, d.daily[0].precipSumMm!!, 0.001)
        assertEquals(1.0, d.daily[1].precipSumMm!!, 0.001)
        // 0.12.0: the 21:30–03:30 period is split across midnight (was 15.3 here and 1.7 on the next day).
        assertEquals(13.6, d.daily[4].precipSumMm!!, 0.001)
        assertEquals(3.4, d.daily[5].precipSumMm!!, 0.001)
        assertTrue(d.daily.all { it.snowfallSumCm == null && it.precipProbability == null })
        assertEquals(0.0, d.hourly[0].precipMm!!, 0.001)
    }

    @Test fun offlineCacheFromBeforeThisVersionStillLoads() {
        val old = """{"stationId":"40754","tempC":6.0,"feelsLikeC":2.0,"condition":"صاف","humidity":20,"windKmh":10.0,
            "irimoForecast":[],"daily":[{"date":"2026-12-10","maxC":9.0,"minC":-1.0,"precipProbability":0,"weatherCode":0}],
            "fetchedAtMillis":1,"hourly":[{"time":"2026-12-10T13:00","tempC":6.0}]}"""
        val s = Json { ignoreUnknownKeys = true }.decodeFromString(WeatherSnapshot.serializer(), old)
        assertNull(s.daily[0].precipSumMm)
        assertNull(s.hourly[0].precipMm)
        // And the new fields round-trip.
        val withAmount = s.copy(daily = listOf(s.daily[0].copy(precipSumMm = 3.4)))
        val back = Json.decodeFromString(WeatherSnapshot.serializer(), Json.encodeToString(WeatherSnapshot.serializer(), withAmount))
        assertEquals(3.4, back.daily[0].precipSumMm!!, 0.001)
    }

    @Test fun amountFormatting() {
        assertNull(Fmt.precipAmount(null))
        assertNull(Fmt.precipAmount(0.0))
        assertNull(Fmt.precipAmount(0.04))
        assertEquals("۰٫۳ میلی‌متر", Fmt.precipAmount(0.3))
        assertEquals("۰٫۱ میلی‌متر", Fmt.precipAmount(0.05))
        assertEquals("۲٫۱ میلی‌متر", Fmt.precipAmount(2.14))
        assertEquals("۴ میلی‌متر", Fmt.precipAmount(4.0))
        assertEquals("۱ میلی‌متر", Fmt.precipAmount(0.96))
        assertEquals("۱۳ میلی‌متر", Fmt.precipAmount(12.6))
        assertNull(Fmt.snowAmount(0.0))
        assertEquals("برف ۱٫۴ سانتی‌متر", Fmt.snowAmount(1.4))
        assertEquals("۰٫۷", Fmt.decimal1(0.7))
    }

    @Test fun dayCaptionJoinsConditionChanceAndAmount() {
        assertEquals("بارانی · ۷۰٪ · ۴ میلی‌متر", DayCaption.build("بارانی", 70, 4.0))
        assertEquals("آفتابی", DayCaption.build("آفتابی", 0, 0.0))
        assertEquals("ابری · ۰٫۳ میلی‌متر", DayCaption.build("ابری", null, 0.3))
        assertNull(DayCaption.build(null, null, null))
        assertNull(DayCaption.build("  ", 0, 0.0))
    }

    @Test fun captionPerTab() {
        val irimo = IrimoDay("پنجشنبه", "ابری همراه با بارش باران", 4.0, 10.0, "2026-12-14")
        val model = DailyForecast("2026-12-14", 9.0, 3.0, 70, 61, precipSumMm = 4.2)
        // 0.10.1: IRIMO tab = IRIMO data only (IRIMO gives no amount): never the model's mm, chance or name.
        assertEquals("ابری همراه با بارش باران", dayCaption(irimo, model, ForecastSource.IRIMO))
        assertFalse(dayCaption(irimo, model, ForecastSource.IRIMO)!!.contains("میلی‌متر"))
        assertEquals("باران خفیف · ۷۰٪ · ۴٫۲ میلی‌متر", dayCaption(irimo, model, ForecastSource.MODEL))
        // Compare: model amounts are labelled with their source.
        assertEquals("ابری همراه با بارش باران · مدل اروپا: ۷۰٪ · ۴٫۲ میلی‌متر", dayCaption(irimo, model, null))
        assertEquals("ابری همراه با بارش باران", dayCaption(irimo, DailyForecast("2026-12-14", 9.0, 3.0, null, 1, precipSumMm = 0.0), null))
        assertEquals("ابری همراه با بارش باران", dayCaption(irimo, null, ForecastSource.IRIMO))
        listOf(ForecastSource.IRIMO, ForecastSource.MODEL, null).forEach { src ->
            val c = dayCaption(irimo, model, src)!!
            assertFalse(c.contains("منبع"))
            assertFalse(c.contains("Open-Meteo", ignoreCase = true))
        }
    }

    @Test fun newUiStringsAndDates() {
        assertEquals("پیش‌بینی روزانه", UiText.FORECAST)
        assertEquals("۴۸ ساعت آینده", UiText.HOURLY)
        assertTrue(UiText.all.contains(UiText.HOURLY_PRECIP))
        assertEquals("پنجشنبه ۱۹ آذر ۱۴۰۵", Jalali.formatIsoDateWithYear("2026-12-10"))
    }
}
