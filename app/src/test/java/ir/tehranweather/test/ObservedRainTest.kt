package ir.tehranweather.test

import ir.tehranweather.test.data.ObservedRain
import ir.tehranweather.test.data.RainPeriod
import ir.tehranweather.test.data.RainReading
import ir.tehranweather.test.data.RainRecordState
import ir.tehranweather.test.data.RainResult
import ir.tehranweather.test.data.Station
import ir.tehranweather.test.data.StationParsers
import ir.tehranweather.test.ui.RainText
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File

/** 0.11.0: observed 6-/24-hour precipitation (public.json rrr6/rrr24), province grouping and the daily record. */
class ObservedRainTest {
    private val bundled by lazy { StationParsers.parseStationList(File("src/main/assets/stations.json").readText()) }
    private val sample by lazy { javaClass.classLoader!!.getResource("public_rain_sample.json")!!.readText() }

    private fun st(id: String, name: String, province: Int = 7) = Station(id, name, "", 35.0, 51.0, province)

    @Test fun parsesRealSnapshot() {
        val r = ObservedRain.parse(sample, bundled, 1L)
        assertNotNull(r); r!!
        assertEquals(8, r.readings.size) // the 2022 row has no amount and is dropped
        val koohrang = r.readings.first { it.stationId == "40797" }
        assertEquals(13.0, koohrang.mm6!!, 1e-9)
        assertEquals(112.5, koohrang.mm24!!, 1e-9)
        assertEquals(1797521400000L, r.reportAtMillis) // 2026-12-17 15:30 UTC = 19:00 Tehran
        assertEquals(1L, r.fetchedAtMillis)
    }

    @Test fun rejectsBadBodiesStaleRowsAndFaultyAmounts() {
        assertNull(ObservedRain.parse("<html>", bundled, 0))
        assertNull(ObservedRain.parse("[]", bundled, 0))
        val stations = listOf(st("1", "الف"), st("2", "ب"), st("3", "پ"), st("4", "ت"))
        val body = """[
          {"wmo_code":"1","data_time":10800000,"rrr6":"2.0","rrr24":"5.5"},
          {"wmo_code":"2","data_time":0,"rrr6":"9.0","rrr24":"9.0"},
          {"wmo_code":"3","data_time":10800000,"rrr6":"-1","rrr24":"999"},
          {"wmo_code":"4","data_time":10800000,"rrr6":null,"rrr24":"0.0"},
          {"wmo_code":"99","data_time":10800000,"rrr6":"50","rrr24":"50"}
        ]"""
        val r = ObservedRain.parse(body, stations, 5)!!
        // 2 is exactly 3 h older than the newest: still kept; 3 has only faulty values; 99 is not an app station
        assertEquals(setOf("1", "2", "4"), r.readings.map { it.stationId }.toSet())
        assertNull(r.readings.first { it.stationId == "4" }.mm6)
        assertEquals(0.0, r.readings.first { it.stationId == "4" }.mm24!!, 0.0)
        val stale = body.replace("\"data_time\":0", "\"data_time\":-1")
        assertFalse(ObservedRain.parse(stale, stations, 5)!!.readings.any { it.stationId == "2" })
    }

    @Test fun groupsByProvinceWettestFirstWithUnreportedLast() {
        val stations = listOf(
            st("a", "آبعلی", 7), st("b", "بومهن", 7), st("c", "چیتگر", 7), st("d", "دماوند", 7),
            st("e", "رشت", 9), st("f", "فومن", 9),
            st("g", "یزد", 30),
        )
        val r = RainResult(
            listOf(
                RainReading("a", mm6 = 0.0, mm24 = 3.0), RainReading("b", mm6 = 4.5, mm24 = 4.5),
                RainReading("c", mm6 = 4.5, mm24 = null), RainReading("e", mm6 = 30.0, mm24 = 60.0),
                RainReading("f", mm6 = 12.0, mm24 = 40.0),
            ),
            fetchedAtMillis = 0,
        )
        val g = ObservedRain.groupByProvince(r, stations, RainPeriod.H6)
        assertEquals(3, g.size)
        assertEquals(listOf(30.0, 12.0), g[0].stations.map { it.mm }) // wettest province first
        assertEquals(42.0, g[0].total!!, 1e-9)
        val tehran = g[1]
        // equal amounts by name, then zero, then «گزارش نشده»
        assertEquals(listOf("b", "c", "a", "d"), tehran.stations.map { it.station.id })
        assertNull(tehran.stations.last().mm)
        assertEquals(3, tehran.reported)
        assertEquals(4.5, tehran.max!!, 0.0)
        assertEquals(9.0, tehran.total!!, 1e-9)
        val yazd = g[2] // no report at all: last, no total/max
        assertNull(yazd.total); assertNull(yazd.max); assertEquals(0, yazd.reported)
        // the 24-hour view of the same sweep: c has no 24-hour report
        val g24 = ObservedRain.groupByProvince(r, stations, RainPeriod.H24)
        assertNull(g24.first { it.stations.any { s -> s.station.id == "c" } }.stations.first { it.station.id == "c" }.mm)
    }

    @Test fun recordRanksTopTenWithSharedRanksForTies() {
        val stations = (1..14).map { st("s$it", "ایستگاه " + ('آ' + it)) }
        val amounts = listOf(50.0, 40.0, 40.0, 30.0, 20.0, 10.0, 9.0, 8.0, 7.0, 6.0, 5.0, 0.0)
        val readings = amounts.mapIndexed { i, mm -> RainReading("s${i + 1}", mm6 = null, mm24 = mm) } +
            RainReading("s13", mm6 = 99.0, mm24 = null) // only a 6-hour amount: not in the 24-hour record
        val rec = ObservedRain.record(RainResult(readings, 0), stations) as RainRecordState.Ranked
        assertEquals(10, rec.rows.size)
        assertEquals(listOf(1, 2, 2, 4, 5, 6, 7, 8, 9, 10), rec.rows.map { it.rank })
        assertEquals(listOf("s2", "s3"), rec.rows.subList(1, 3).map { it.station.id }) // tie ordered by name
        assertFalse(rec.rows.any { it.station.id == "s13" || it.station.id == "s14" })
    }

    @Test fun recordOnRealSnapshot() {
        val r = ObservedRain.parse(sample, bundled, 0)!!
        val rec = ObservedRain.record(r, bundled) as RainRecordState.Ranked
        assertEquals("40797", rec.rows[0].station.id) // Koohrang 112.5 mm
        assertEquals(listOf(112.5, 70.2, 67.1, 63.2, 60.8, 11.6, 1.1, 0.9), rec.rows.map { it.mm })
    }

    @Test fun recordDistinguishesDryDayFromNoReports() {
        val stations = listOf(st("1", "الف"), st("2", "ب"))
        val dry = RainResult(listOf(RainReading("1", mm24 = 0.0), RainReading("2", mm6 = 1.0, mm24 = 0.0)), 0)
        assertEquals(RainRecordState.NoRainToday, ObservedRain.record(dry, stations))
        val none = RainResult(listOf(RainReading("1", mm6 = 3.0)), 0)
        assertEquals(RainRecordState.NoReports, ObservedRain.record(none, stations))
        assertEquals("امروز بارشی گزارش نشده", RainText.NO_RAIN_TODAY)
    }

    @Test fun cacheRoundTripAndFreshness() {
        val r = RainResult(listOf(RainReading("1", 1.5, null, 9)), 100, 9)
        assertEquals(r, ObservedRain.decode(ObservedRain.encode(r)))
        assertNull(ObservedRain.decode("x"))
        assertTrue(ObservedRain.isFresh(0, 29 * 60_000L))
        assertFalse(ObservedRain.isFresh(0, 30 * 60_000L))
        assertFalse(ObservedRain.isFresh(10, 0))
    }

    @Test fun persianAmountsAndWording() {
        assertEquals("۰", RainText.amount(0.0))
        assertEquals("گزارش نشده", RainText.amount(null))
        assertEquals("۱۱۲٫۵ میلی‌متر", RainText.amount(112.5))
        // 0.13.0: intensity word on the station rows of the 6- and 24-hour screens
        assertNull(RainText.intensity(null))
        assertNull(RainText.intensity(0.0))
        assertEquals("ناچیز", RainText.intensity(0.4))
        assertEquals("متوسط", RainText.intensity(6.0))
        assertEquals("سهمگین", RainText.intensity(112.5))
        assertEquals("۴ میلی‌متر", RainText.amount(4.0))
        assertEquals("بیشینه ۴٫۵، مجموع ۹ میلی‌متر", RainText.provinceSummary(4.5, 9.0))
        assertEquals("زمان گزارش: ساعت ۱۹:۰۰", RainText.reportTime(1797521400000L, 1797521400000L + 60_000))
        assertEquals("بارش ۶ ساعته", RainText.RAIN_6H)
        assertEquals("بارش ۲۴ ساعته", RainText.RAIN_24H)
        assertEquals("رکورد بارش امروز", RainText.RECORD)
        val banned = listOf("open-meteo", "http", "api", "timeout", "json", "rrr", "synop", "metar", "منبع:", "مدل")
        RainText.all.forEach { s -> banned.forEach { b -> assertFalse("$b in $s", s.lowercase().contains(b)) } }
    }
}
