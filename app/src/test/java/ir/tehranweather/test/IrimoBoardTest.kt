package ir.tehranweather.test

import ir.tehranweather.test.data.IrimoBoard
import ir.tehranweather.test.data.RainIntensity
import ir.tehranweather.test.data.StationParsers
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File

/**
 * 0.12.0: phenomena, province temperatures and city rain, against real answers of the organisation
 * (public.json rows and pwrain.php fetched 2026-12-18 ~02:45 Tehran; newest report 1797535800000).
 */
class IrimoBoardTest {
    private fun res(name: String) = javaClass.classLoader!!.getResource(name)!!.readText(Charsets.UTF_8)
    private val stations = StationParsers.parseStationList(File("src/main/assets/stations.json").readText())
    private val newest = 1_797_535_800_000L
    private val board = IrimoBoard.parse(res("public_board_sample.json"), stations, newest + 10 * 60_000L)!!

    @Test fun keepsOnlyRecentReportsOfAppStations() {
        assertEquals(newest, board.newestMillis)
        assertFalse(board.stale)
        assertEquals(73, board.obs.size)
        assertTrue(board.obs.all { newest - it.stampMillis <= IrimoBoard.WINDOW_MS })
        // the same sample read nine hours later is a stale feed
        assertTrue(IrimoBoard.parse(res("public_board_sample.json"), stations, newest + 9 * 3_600_000L)!!.stale)
    }

    @Test fun phenomenaFromPresentWeather() {
        val ph = IrimoBoard.phenomena(board)
        assertEquals(11, ph.size)
        // fog at Arak (ww 45) is the most severe report in this sample; mist (ww 10) is not a phenomenon
        assertEquals("اراک", ph.first().obs.station.nameFa)
        assertEquals(IrimoBoard.Family.FOG, ph.first().kind.family)
        assertTrue(ph.none { it.obs.ww == 10 })
        val urmia = ph.single { it.obs.station.nameFa == "ارومیه" }
        assertEquals(IrimoBoard.Family.SNOW, urmia.kind.family)
        assertEquals("برف پراکنده", urmia.kind.label)
        assertNotNull(IrimoBoard.alertFor(ph, urmia.obs.station.province))
        // rain alone never raises the home card
        val rasht = ph.single { it.obs.station.nameFa == "رشت" }
        assertNull(IrimoBoard.alertFor(ph, rasht.obs.station.province))
    }

    @Test fun provinceTemperatures() {
        val pt = IrimoBoard.provinceTemps(board)
        assertEquals("فهرج", pt.first().warmestNow!!.station.nameFa)
        assertEquals(21.2, pt.first().warmestNow!!.value, 1e-9)
        assertTrue(pt.zipWithNext().all { (a, b) -> (a.warmestNow?.value ?: -99.0) >= (b.warmestNow?.value ?: -99.0) })
        val mm = IrimoBoard.minMaxByProvince(board).flatMap { it.second }
        val arak = mm.single { it.station.nameFa == "اراک" }
        assertEquals(1.2, arak.tMin!!, 1e-9)
        assertEquals(3.8, arak.tMax!!, 1e-9)
    }

    @Test fun boardStringsFollowTheUiWordingRules() {
        val banned = listOf("open-meteo", "http", "api", "json", "php", "irimo", "منبع:", "ww", "synop", "metar")
        ir.tehranweather.test.ui.BoardText.all.forEach { s -> banned.forEach { b -> assertFalse("$b in $s", s.lowercase().contains(b)) } }
    }

    @Test fun cityRainAndIntensityWords() {
        val r = IrimoBoard.parsePwRain(res("pwrain_sample.json"))!!
        assertEquals(6, r.size)
        assertEquals("جویبار", r.first().city)
        assertEquals(19.0, r.first().mm, 1e-9)
        assertEquals(1_797_132_600_000L, r.first().stampMillis)
        assertEquals("شدید", RainIntensity.label(19.0))
        assertEquals(listOf("بدون بارش", "ناچیز", "سبک", "متوسط", "شدید", "خیلی شدید", "سهمگین"),
            listOf(0.0, 0.1, 1.0, 5.0, 10.0, 25.0, 50.0).map { RainIntensity.label(it) })
        assertNull(IrimoBoard.parsePwRain("<html>"))
    }

    @Test fun savedBoardAndCityRainRoundTrip() {
        val saved = IrimoBoard.decodeBoard(IrimoBoard.encodeBoard(board, newest))!!
        assertEquals(board, saved.board)
        assertEquals(newest, saved.fetchedAtMillis)
        val city = IrimoBoard.parsePwRain(res("pwrain_sample.json"))!!
        val c = IrimoBoard.decodeCityRain(IrimoBoard.encodeCityRain(city, newest))!!
        assertEquals(city, c.list)
        assertNull(IrimoBoard.decodeBoard("not json"))
    }

    @Test fun savedBoardBecomesStaleWithTime() {
        assertFalse(IrimoBoard.staleAt(board, newest + 60 * 60_000L))
        assertTrue(IrimoBoard.staleAt(board, newest + 9 * 3_600_000L))
    }

    @Test fun cityRainEntryHiddenWhileTheListIsStale() {
        val city = IrimoBoard.parsePwRain(res("pwrain_sample.json"))!!
        val newestCity = city.mapNotNull { it.stampMillis }.max()
        assertTrue(IrimoBoard.cityRainShown(null, newestCity))
        assertTrue(IrimoBoard.cityRainShown(emptyList(), newestCity))
        assertTrue(IrimoBoard.cityRainShown(city, newestCity + 47 * 3_600_000L))
        assertFalse(IrimoBoard.cityRainShown(city, newestCity + 49 * 3_600_000L))
    }
}
