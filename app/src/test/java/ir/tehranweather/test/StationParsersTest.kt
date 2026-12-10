package ir.tehranweather.test

import ir.tehranweather.test.data.Provinces
import ir.tehranweather.test.data.StationParsers
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/** stationlist_sample.json / public_sample.json are rows copied unchanged from real responses (2026-12-10). */
class StationParsersTest {
    private fun res(name: String) = javaClass.classLoader!!.getResource(name)!!.readText(Charsets.UTF_8)

    @Test fun parsesStationList() {
        val list = StationParsers.parseStationList(res("stationlist_sample.json"))
        assertEquals(4, list.size)
        val m = list.first { it.id == "40754" }
        assertEquals(7, m.provinceId)
        assertEquals("تهران", m.province)
        assertTrue(m.lat!! in 35.0..36.0)
        assertTrue(m.lon!! in 51.0..52.0)
        val ahar = list.first { it.id == "40704" }
        assertEquals("آذربایجان شرقی", ahar.province)
        assertEquals("Ahar", ahar.nameEn)
    }

    @Test fun brokenRowGoesToOtherAndHasNoCoordinates() {
        val s = StationParsers.parseStationList(res("stationlist_sample.json")).first { it.id == "18719" }
        assertEquals(Provinces.OTHER, s.provinceId)
        assertNull(s.lat)
    }

    @Test fun fullBundledListCoversAllProvinces() {
        val f = java.io.File("src/main/assets/stations.json")
        val list = StationParsers.parseStationList(f.readText())
        assertTrue(list.size > 500)
        val groups = StationParsers.groupByProvince(list)
        assertTrue(groups.size >= 31)
        assertTrue(list.any { it.id == StationParsers.DEFAULT_STATION_ID })
    }

    @Test fun searchPersianEnglishAndArabicLetters() {
        val list = StationParsers.parseStationList(res("stationlist_sample.json"))
        assertEquals("40704", StationParsers.search(list, "اهر").single().id)
        assertEquals("40704", StationParsers.search(list, "ahar").single().id)
        assertTrue(StationParsers.search(list, "مهرآباد").any { it.id == "40754" })
        assertTrue(StationParsers.search(list, "تهران").size >= 2) // name or province
        assertEquals(list.size, StationParsers.search(list, "  ").size)
    }

    @Test fun parsesPublicSnapshot() {
        val r = StationParsers.parsePublic(res("public_sample.json"))
        val m = r.getValue("40754")
        assertEquals(7.0, m.tempC!!, 0.0)
        assertEquals("تهران مهرآباد", m.nameFa)
        assertEquals("تهران", m.province)
        assertEquals(1796884200000L, m.dataTimeMillis)
        val farsan = r.getValue("19375")
        assertNull(farsan.tempC)
        assertEquals("فارسان", farsan.nameFa)
        assertEquals("داراب", r.getValue("19837").nameFa) // trimmed
    }
}
