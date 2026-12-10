package ir.tehranweather.test

import ir.tehranweather.test.data.DailyForecast
import ir.tehranweather.test.data.ForecastSource
import ir.tehranweather.test.data.IrimoDay
import ir.tehranweather.test.data.Jalali
import ir.tehranweather.test.data.OpenMeteoParser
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

    @Test fun urlRequestsAmounts() {
        val u = OpenMeteoParser.url(35.69, 51.31)
        assertTrue(u.contains("precipitation_sum"))
        assertTrue(u.contains("snowfall_sum"))
        assertTrue(u.contains("&hourly=temperature_2m,weather_code,precipitation_probability,precipitation&"))
    }

    @Test fun parsesDailyAndHourlyAmountsFromRealResponse() {
        val d = OpenMeteoParser.parse(res("open_meteo_precip_sample.json"))
        assertEquals(7, d.daily.size)
        assertEquals(48, d.hourly.size)
        assertEquals(2.1, d.daily[5].precipSumMm!!, 0.001)
        assertEquals(0.0, d.daily[0].precipSumMm!!, 0.001)
        assertEquals(0.0, d.daily[5].snowfallSumCm!!, 0.001)
        assertEquals(0.0, d.hourly[0].precipMm!!, 0.001)
    }

    @Test fun parsesNonZeroAndNullHourlyAmounts() {
        val json = """{"hourly":{"time":["2026-12-14T10:00","2026-12-14T11:00","2026-12-14T12:00"],
            "temperature_2m":[5.0,4.0,3.5],"precipitation":[0.3,null,1.25]},
            "daily":{"time":["2026-12-14"],"temperature_2m_max":[8.0],"temperature_2m_min":[1.0],
            "precipitation_sum":[4.2],"snowfall_sum":[1.4]}}"""
        val d = OpenMeteoParser.parse(json)
        assertEquals(0.3, d.hourly[0].precipMm!!, 0.001)
        assertNull(d.hourly[1].precipMm)
        assertEquals(1.25, d.hourly[2].precipMm!!, 0.001)
        assertEquals(4.2, d.daily[0].precipSumMm!!, 0.001)
        assertEquals(1.4, d.daily[0].snowfallSumCm!!, 0.001)
    }

    @Test fun olderResponsesWithoutAmountsGiveNull() {
        val d = OpenMeteoParser.parse(res("open_meteo_full_sample.json"))
        assertTrue(d.daily.isNotEmpty())
        assertTrue(d.daily.all { it.precipSumMm == null && it.snowfallSumCm == null })
        assertTrue(d.hourly.all { it.precipMm == null })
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
        assertEquals("بارانی · ٪۷۰ · ۴ میلی‌متر", DayCaption.build("بارانی", 70, 4.0))
        assertEquals("آفتابی", DayCaption.build("آفتابی", 0, 0.0))
        assertEquals("ابری · ۰٫۳ میلی‌متر", DayCaption.build("ابری", null, 0.3))
        assertNull(DayCaption.build(null, null, null))
        assertNull(DayCaption.build("  ", 0, 0.0))
    }

    @Test fun captionPerTab() {
        val irimo = IrimoDay("پنجشنبه", "ابری همراه با بارش باران", 4.0, 10.0, "2026-12-14")
        val model = DailyForecast("2026-12-14", 9.0, 3.0, 70, 61, precipSumMm = 4.2)
        // IRIMO tab: IRIMO's own wording plus the amount, never the model's chance or name.
        assertEquals("ابری همراه با بارش باران · ۴٫۲ میلی‌متر", dayCaption(irimo, model, ForecastSource.IRIMO))
        assertEquals("باران خفیف · ٪۷۰ · ۴٫۲ میلی‌متر", dayCaption(irimo, model, ForecastSource.MODEL))
        assertEquals("ابری همراه با بارش باران · ٪۷۰ · ۴٫۲ میلی‌متر", dayCaption(irimo, model, null))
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
