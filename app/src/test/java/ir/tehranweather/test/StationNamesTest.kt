package ir.tehranweather.test

import ir.tehranweather.test.data.ExtremeKind
import ir.tehranweather.test.data.NationalExtremes
import ir.tehranweather.test.data.StationNames
import ir.tehranweather.test.data.StationParsers
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File

/** 0.11.1: owner-approved display name for station 99370 (Firuzkuh GAW, «آلودگی» in the station list). */
class StationNamesTest {
    private val bundled by lazy { StationParsers.parseStationList(File("src/main/assets/stations.json").readText()) }
    private val firuzkuhGaw by lazy { bundled.single { it.id == "99370" } }

    @Test fun station99370IsShownAsFiruzkuhPollution() {
        assertEquals("فیروزکوه آلودگی", firuzkuhGaw.displayName)
        assertEquals("فیروزکوه آلودگی", StationNames.display("99370", "آلودگی"))
    }

    @Test fun onlyTheNameChangesNotTheStationData() {
        val s = firuzkuhGaw
        assertEquals("آلودگی", s.nameFa) // source name kept as sent
        assertEquals("Firuzkuh (Gaw)", s.nameEn)
        assertEquals("تهران", s.province)
        assertEquals(35.7025, s.lat!!, 1e-9)
        assertEquals(52.5867, s.lon!!, 1e-9)
        assertTrue(bundled.any { it.id == "99370" }) // not removed
    }

    @Test fun otherStationsKeepTheirSourceNames() {
        bundled.filter { it.id != "99370" }.forEach { assertEquals(it.id, it.nameFa, it.displayName) }
        assertEquals("تهران مهرآباد", StationNames.display("40754", "تهران مهرآباد"))
        assertEquals("فیروزکوه", bundled.single { it.id == "40756" }.displayName)
    }

    @Test fun searchFindsItAsFiruzkuh() {
        listOf("فیروزکوه", "فیروز کوه", "فيروزكوه", "فیروز\u200cکوه", "فیروزکوه آلودگی").forEach { q ->
            val ids = StationParsers.search(bundled, q).map { it.id }
            assertTrue(q, "99370" in ids)
        }
        assertTrue("40756" in StationParsers.search(bundled, "فیروزکوه").map { it.id }) // the main Firuzkuh station too
        assertFalse("99370" in StationParsers.search(bundled, "اهر").map { it.id })
    }

    @Test fun listsAndExtremesUseTheDisplayName() {
        val tehran = StationParsers.groupByProvince(bundled).single { it.first == "تهران" }.second
        assertTrue(tehran.any { it.id == "99370" && it.displayName == "فیروزکوه آلودگی" })
        assertEquals(tehran.map { it.displayName }.sorted(), tehran.map { it.displayName })

        val sample = javaClass.classLoader!!.getResource("public_extremes_sample.json")!!.readText()
        val r = NationalExtremes.parsePublic(sample, bundled, 1L)!!
        val coldest = NationalExtremes.rank(r, bundled, ExtremeKind.COLDEST).first()
        assertEquals("99370", coldest.station.id)
        assertEquals("فیروزکوه آلودگی", coldest.station.displayName)
        assertEquals(-3.4, coldest.tempC, 0.0) // temperature untouched
    }

    @Test fun publicSnapshotNameIsOverriddenToo() {
        val sample = javaClass.classLoader!!.getResource("public_extremes_sample.json")!!.readText()
        val r = StationParsers.parsePublic(sample)
        assertEquals("فیروزکوه آلودگی", r.getValue("99370").nameFa)
        assertEquals(-3.4, r.getValue("99370").tempC!!, 0.0)
        assertEquals("تهران مهرآباد", r.getValue("40754").nameFa)
    }
}
