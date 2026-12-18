package ir.tehranweather.test

import ir.tehranweather.test.data.ExtremesResult
import ir.tehranweather.test.data.FieldSample
import ir.tehranweather.test.data.MapLayer
import ir.tehranweather.test.data.NationalMap
import ir.tehranweather.test.data.ObservedField
import ir.tehranweather.test.data.RainReading
import ir.tehranweather.test.data.RainResult
import ir.tehranweather.test.data.Station
import ir.tehranweather.test.data.StationTemp
import ir.tehranweather.test.ui.MapText
import ir.tehranweather.test.ui.fieldArgb
import androidx.compose.ui.graphics.Color
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/** 0.13.0: quality control of the national temperature and 24-hour rain colour maps. */
class ObservedFieldTest {
    private fun st(id: String, lat: Double, lon: Double) = Station(id, "ایستگاه $id", "S$id", lat, lon, 7)

    // five stations around Tehran (within one degree of each other) and one far away in the south-east
    private val ring = listOf(
        st("1", 35.70, 51.40), st("2", 35.80, 51.20), st("3", 35.60, 51.60), st("4", 35.90, 51.50), st("5", 35.50, 51.30),
    )
    private val far = st("9", 27.20, 60.70)

    @Test fun temperatureOutlierAmongNeighboursIsSetAside() {
        val s = listOf(10.0, 11.0, 9.5, 10.5, 40.0).zip(ring) { v, st -> FieldSample(st, v) } + FieldSample(far, 24.0)
        val c = ObservedField.cleanTemperature(s)
        assertEquals(listOf("5"), c.dropped.map { it.station.id })
        // a station without enough neighbours is never judged by them
        assertTrue(c.kept.any { it.station.id == "9" })
    }

    @Test fun realMountainContrastIsKept() {
        // −1° beside +10° (11 degrees, as between a pass and a valley) stays: the floor is 12 degrees
        val s = listOf(10.0, 11.0, 9.5, 10.5, -1.0).zip(ring) { v, st -> FieldSample(st, v) }
        assertTrue(ObservedField.cleanTemperature(s).dropped.isEmpty())
    }

    @Test fun temperatureOutOfRangeIsSetAside() {
        val s = listOf(FieldSample(ring[0], 61.0), FieldSample(ring[1], Double.NaN), FieldSample(ring[2], 12.0))
        val c = ObservedField.cleanTemperature(s)
        assertEquals(listOf("3"), c.kept.map { it.station.id })
        assertEquals(2, c.dropped.size)
    }

    @Test fun isolatedLargeRainAmongDryStationsIsSetAside() {
        val dry = listOf(0.0, 0.2, 0.0, 0.0, 85.0).zip(ring) { v, st -> FieldSample(st, v) }
        assertEquals(listOf("5"), ObservedField.cleanRain(dry).dropped.map { it.station.id })
        // the same amount with a wet neighbour (a real storm) is kept
        val wet = listOf(0.0, 6.0, 0.0, 0.0, 85.0).zip(ring) { v, st -> FieldSample(st, v) }
        assertTrue(ObservedField.cleanRain(wet).dropped.isEmpty())
        // small amounts are never judged
        val small = listOf(0.0, 0.0, 0.0, 0.0, 12.0).zip(ring) { v, st -> FieldSample(st, v) }
        assertTrue(ObservedField.cleanRain(small).dropped.isEmpty())
    }

    @Test fun samplesComeOnlyFromObservationsOfAppStations() {
        val stations = ring + far + Station("8", "بی‌مختصات", "x", null, null, 7)
        val ex = ExtremesResult(
            listOf(StationTemp("1", 10.0), StationTemp("2", 11.0), StationTemp("8", 3.0), StationTemp("77", 5.0)),
            fetchedAtMillis = 0L, checked = 4, total = 4,
        )
        assertEquals(setOf("1", "2"), ObservedField.temperature(ex, stations).kept.map { it.station.id }.toSet())
        val rain = RainResult(listOf(RainReading("1", 1.0, 4.0, 0L), RainReading("2", 0.0, null, 0L), RainReading("9", null, 0.0, 0L)), 0L, 0L)
        val r = ObservedField.rain24(rain, stations)
        assertEquals(mapOf("1" to 4.0, "9" to 0.0), r.kept.associate { it.station.id to it.value })
    }

    @Test fun colourMapsUseRealValues() {
        assertTrue(MapLayer.TEMP.continuous && MapLayer.RAIN24.continuous)
        assertFalse(MapLayer.CLOUD.continuous)
        val ink = Color.Black
        // freezing temperatures are coloured, never transparent; dry stations leave the rain map clear
        assertNotEquals(0, fieldArgb(MapLayer.TEMP, -12f, ink))
        assertNotEquals(fieldArgb(MapLayer.TEMP, -12f, ink), fieldArgb(MapLayer.TEMP, 30f, ink))
        assertEquals(0, fieldArgb(MapLayer.RAIN24, 0f, ink))
        assertNotEquals(0, fieldArgb(MapLayer.RAIN24, 3f, ink))
        // the smooth field interpolates the values themselves
        val pts = NationalMap.samplePoints(listOf(FieldSample(ring[0], 10.0), FieldSample(ring[1], 20.0)), MapLayer.TEMP)
        val f = NationalMap.field(pts, MapLayer.TEMP, 220, 170).filter { !it.isNaN() }
        assertTrue(f.isNotEmpty() && f.all { it in 10f..20f })
    }

    @Test fun mapStringsFollowTheUiWordingRules() {
        val banned = listOf("open-meteo", "http", "api", "json", "model", "مدل", "qc", "outlier")
        MapText.all.forEach { s -> banned.forEach { b -> assertFalse("$b in $s", s.lowercase().contains(b)) } }
        assertEquals("۳ گزارش ناهمخوان کنار گذاشته شد", MapText.dropped(3))
        assertEquals(listOf("ناچیز", "سبک", "متوسط", "شدید", "خیلی شدید", "سهمگین"), MapText.RAIN_LEGEND.map { MapText.rainLegend(it) })
    }
}
