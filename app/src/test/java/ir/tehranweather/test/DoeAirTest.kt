package ir.tehranweather.test

import ir.tehranweather.test.data.AirBasis
import ir.tehranweather.test.data.AqiBand
import ir.tehranweather.test.data.DetailsParser
import ir.tehranweather.test.data.DoeAir
import ir.tehranweather.test.data.DoeNational
import ir.tehranweather.test.data.PollutantIndex
import ir.tehranweather.test.ui.UiText
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File

/**
 * 0.8.6: air quality from the national monitoring network (aqms.doe.ir). The live service answers only from Iranian
 * networks, so these samples are the fixtures of the open-source client ZethRise/AirCheck (MIT, ParsersTest.kt).
 */
class DoeAirTest {

    private fun res(name: String) = javaClass.classLoader!!.getResource(name)!!.readText(Charsets.UTF_8)

    private fun national(withCities: Boolean = true): DoeNational {
        val (time, stations) = DoeAir.parseMap(res("doe_map_sample.json"))!!
        val cities = if (withCities) DoeAir.parseRegions(res("doe_region_sample.json"))!! else emptyList()
        return DoeNational(fetchedAtMillis = 0L, time = time, stations = stations, cities = cities)
    }

    // ---- requests -------------------------------------------------------------------------------

    @Test fun requestsTheNowIndexOverHttps() {
        assertEquals("https://aqms.doe.ir/Home/LoadAQIMap?id=2", DoeAir.MAP_URL)
        assertEquals("https://aqms.doe.ir/Home/GetAQIDataByRegion/", DoeAir.REGION_URL)
        assertEquals("2", DoeAir.INDEX_TYPE)
    }

    @Test fun requestDateIsTheMapHourWithAsciiDigits() {
        assertEquals("1405/07/11 05:00", DoeAir.requestDate("1405/07/11 05:00", 0L))
        assertEquals("1405/07/11 05:00", DoeAir.requestDate("۱۴۰۵/۷/۱۱ ۵:۳۷:۰۰", 0L))
        // No map time: the current Tehran hour. 2026-12-13 10:21 Tehran = 06:51 UTC = 22 Azar 1405.
        assertEquals("1405/09/22 10:00", DoeAir.requestDate(null, 1_797_144_660_000L))
        assertEquals("1405/07/11 04:00", DoeAir.previousHour("1405/07/11 05:00"))
        assertNull(DoeAir.previousHour("1405/07/11 00:00"))
    }

    // ---- parsing --------------------------------------------------------------------------------

    @Test fun parsesTheMapAndSkipsInactiveStations() {
        val (time, stations) = DoeAir.parseMap(res("doe_map_sample.json"))!!
        assertEquals("1405/07/11 05:00", time)
        assertEquals(2, stations.size)
        assertFalse(stations.any { it.name == "غیرفعال" })
        val karaj = stations.single { it.city == "کرج" }
        assertEquals("البرز", karaj.province)
        assertEquals(89, karaj.aqi)
        assertEquals(35.795521, karaj.lat!!, 1e-9)
        assertEquals(listOf("SO2", "PM10"), DoeAir.pollutantCodes(karaj.pollutant))
    }

    @Test fun parsesCityRowsVerbatim() {
        val cities = DoeAir.parseRegions(res("doe_region_sample.json"))!!
        assertEquals(3, cities.size)
        val ahvaz = cities.single { it.city == "اهواز" }
        assertEquals(213, ahvaz.aqi)
        assertEquals("1405/07/11 07:00", ahvaz.time)
        assertEquals(listOf(PollutantIndex("PM25", 118), PollutantIndex("PM10", 213)), ahvaz.subIndices)
        assertEquals(6, cities.single { it.city == "کرج" }.subIndices.size)
        assertTrue(cities.single { it.city == "تهران" }.subIndices.isEmpty())
    }

    @Test fun persianDigitsAndStringNumbers() {
        val body = """{"T":"۱۴۰۵/۰۹/۲۲ ۱۴:۰۰:۰۰","D":[{"t":"35.7","n":"51.4","V":"true","S":"ایستگاه","R":"تهران - تهران","P":"PM 2.5","A":"۱۲۳"}]}"""
        val (time, stations) = DoeAir.parseMap(body)!!
        assertEquals("1405/09/22 14:00", time)
        assertEquals(123, stations.single().aqi)
        assertEquals(35.7, stations.single().lat!!, 1e-9)
    }

    @Test fun acceptsTheOlderLongNameArrayAndDoubleEncodedJson() {
        val legacy = """[{"Latitude":35.7,"Longitude":51.35,"StationIsActive":true,"StationName_Fa":"شریف","StationName_En":"Sharif",
            "StateName_Fa":"تهران","StateName_En":"Tehran","Region_Fa":"تهران","Region_En":"Tehran","Pollutant":"PM 2.5","AQI":95,
            "Date_Shamsi":"1405/07/11 05:00:00"},{"StationIsActive":false,"StationName_Fa":"خاموش","StateName_Fa":"تهران","AQI":5}]"""
        val (time, stations) = DoeAir.parseMap(legacy)!!
        assertEquals("1405/07/11 05:00", time)
        assertEquals(1, stations.size)
        assertEquals("تهران", stations.single().city)
        val encoded = "\uFEFF\"" + res("doe_region_sample.json").replace("\\", "\\\\").replace("\"", "\\\"").replace("\n", " ") + "\""
        assertEquals(3, DoeAir.parseRegions(encoded)!!.size)
    }

    @Test fun badBodiesGiveNull() {
        assertNull(DoeAir.parseMap("<html>blocked</html>"))
        assertNull(DoeAir.parseMap("{}"))
        assertNull(DoeAir.parseRegions("not json"))
        assertEquals(0, DoeAir.parseRegions("""{"Data":[],"Total":0}""")!!.size)
    }

    // ---- choosing a value for a weather station ---------------------------------------------------

    @Test fun cityRowByName() {
        val a = DoeAir.resolve(national(), "اهواز", "خوزستان", 31.33, 48.67)!!
        assertEquals(213, a.aqi)
        assertEquals(AirBasis.CITY, a.basis)
        assertEquals("اهواز", a.placeFa)
        assertEquals(listOf("PM10"), a.dominant)
        assertEquals("1405/07/11 07:00", a.observedAt)
        assertEquals(AqiBand.VERY_UNHEALTHY, AqiBand.of(a.aqi))
    }

    @Test fun cityRowByNamePartOfAStationName() {
        val a = DoeAir.resolve(national(), "تهران مهرآباد", "تهران", null, null)!!
        assertEquals(88, a.aqi)
        assertEquals("تهران", a.placeFa)
        assertEquals(88, DoeAir.resolve(national(), "تهران-ژئوفیزیک", "تهران", null, null)!!.aqi)
    }

    @Test fun cityRowOfTheNearestMonitoringStation() {
        val a = DoeAir.resolve(national(), "چیتگر", "تهران", 35.70, 51.35)!!
        assertEquals(AirBasis.CITY, a.basis)
        assertEquals(88, a.aqi)
        val k = DoeAir.resolve(national(), "ناشناخته", "البرز", 35.75, 51.16)!!
        assertEquals("کرج", k.placeFa)
        assertEquals(81, k.aqi)
    }

    @Test fun meanOfNearbyStationsWhenTheCityHasNoRow() {
        val a = DoeAir.resolve(national(withCities = false), "ناشناخته", "البرز", 35.75, 51.16)!!
        assertEquals(AirBasis.NEARBY_STATIONS, a.basis)
        assertEquals(2, a.stationCount)
        assertEquals(89, a.aqi) // (88 + 89) / 2 rounded
        assertEquals(19, a.radiusKm)
        assertEquals("1405/07/11 05:00", a.observedAt)
        assertTrue(UiText.airBasis(a).startsWith("میانگین ۲ ایستگاه"))
    }

    @Test fun provinceStationsAsLastResort() {
        val a = DoeAir.resolve(national(), "آبیک", "البرز", 36.10, 50.60)!!
        assertEquals(AirBasis.PROVINCE_STATIONS, a.basis)
        assertEquals(89, a.aqi)
        assertEquals("البرز", a.placeFa)
        assertEquals(1, a.stationCount)
    }

    @Test fun nothingNearbyMeansNoValue() {
        assertNull(DoeAir.resolve(national(), "شیراز", "فارس", 29.6, 52.5))
        assertNull(DoeAir.resolve(DoeNational(0L), "تهران", "تهران", 35.7, 51.4))
    }

    // ---- presentation and wiring --------------------------------------------------------------------

    @Test fun bandsAndLabels() {
        assertEquals("پاک", AqiBand.of(50)!!.label)
        assertEquals("قابل قبول", AqiBand.of(100)!!.label)
        assertEquals("ناسالم برای گروه‌های حساس", AqiBand.of(101)!!.label)
        assertEquals("ناسالم", AqiBand.of(200)!!.label)
        assertEquals("بسیار ناسالم", AqiBand.of(201)!!.label)
        assertEquals("خطرناک", AqiBand.of(301)!!.label)
        assertEquals("داده کیفیت هوا در دسترس نیست", UiText.AIR_NO_DATA)
        assertEquals("۲۲ آذر، ساعت ۱۴:۰۰", UiText.airTime("1405/09/22 14:00"))
        assertNull(UiText.airTime("garbage"))
        assertEquals(UiText.PM25, UiText.pollutant("PM25"))
    }

    @Test fun nationalCacheRoundTripAndFreshness() {
        val n = national().copy(fetchedAtMillis = 1_000L)
        assertEquals(n, DoeAir.decode(DoeAir.encode(n)))
        assertTrue(DoeAir.isFresh(n, 1_000L + 19 * 60_000L))
        assertFalse(DoeAir.isFresh(n, 1_000L + 20 * 60_000L))
        assertTrue(DoeAir.isUsableStale(n, 1_000L + 2 * 3_600_000L))
        assertFalse(DoeAir.isUsableStale(n, 1_000L + 3 * 3_600_000L))
    }

    @Test fun oldDetailsCacheDropsTheOldAirShape() {
        val old = """{"stationId":"1","fetchedAtMillis":1,"cloudCover":20,"air":{"usAqi":120,"pm25":40.0}}"""
        val d = DetailsParser.decode(old)!!
        assertNull(d.air)
        assertEquals(20, d.cloudCover)
    }

    @Test fun aboutCreditsTheAirQualitySource() {
        assertEquals("داده کیفیت هوا: سامانه پایش کیفی هوای کشور، سازمان حفاظت محیط زیست (aqms.doe.ir)", ir.tehranweather.test.ui.Credits.DATA_AIR)
        assertTrue(File("src/main/java/ir/tehranweather/test/ui/AboutScreen.kt").readText().contains("Credits.DATA_AIR,"))
    }

    @Test fun aboutCreditsProvinceBoundaries() {
        assertEquals("مرزهای استانی: geoBoundaries (ODbL)", ir.tehranweather.test.ui.Credits.BOUNDARIES)
        assertTrue(File("src/main/java/ir/tehranweather/test/ui/AboutScreen.kt").readText().contains("Credits.BOUNDARIES,"))
    }

    @Test fun noOpenMeteoAirQualityCallsLeft() {
        val main = File("src/main")
        val hits = main.walkTopDown().filter { it.isFile && (it.name.endsWith(".kt") || it.name.endsWith(".xml")) }
            .filter { it.readText().contains("air-quality-api") }.map { it.name }.toList()
        assertEquals(emptyList<String>(), hits)
    }

    /** 0.8.7: request shape matches ZethRise/AirCheck (DoeApi.kt + AppModule.kt), the client known to work in Iran. */
    @Test fun clientMatchesAirCheck() {
        assertEquals("https://aqms.doe.ir/Home/LoadAQIMap?id=2", DoeAir.MAP_URL)
        assertEquals("https://aqms.doe.ir/Home/GetAQIDataByRegion/", DoeAir.REGION_URL)
        assertEquals("2", DoeAir.INDEX_TYPE)
        assertEquals("Orsi/0.8.7 (+https://github.com/Aboumansour111/tehran-weather-test)", DoeAir.userAgent("0.8.7"))
        val repo = File("src/main/java/ir/tehranweather/test/data/WeatherRepository.kt").readText()
        listOf("X-Requested-With", "Referer", "AspxAutoDetectCookieSupport").forEach { assertFalse(it, repo.contains(it)) }
        assertTrue(repo.contains(".readTimeout(30, TimeUnit.SECONDS)"))
        assertTrue(repo.contains("DoeAir.userAgent(BuildConfig.VERSION_NAME)"))
        // AirCheck talks https only; no cleartext exception is needed.
        val manifest = File("src/main/AndroidManifest.xml").readText()
        assertFalse(manifest.contains("usesCleartextTraffic"))
    }

    /** 0.8.7: when nothing can be shown, the card gets a short reason the user can report. */
    @Test fun failureReasons() {
        assertEquals("timeout", DoeAir.failureReason(java.net.SocketTimeoutException("read timed out")))
        assertEquals("DNS", DoeAir.failureReason(java.net.UnknownHostException("aqms.doe.ir")))
        assertEquals("connect", DoeAir.failureReason(java.net.ConnectException("refused")))
        assertEquals("SSL: Chain validation failed", DoeAir.failureReason(javax.net.ssl.SSLHandshakeException("Chain validation failed")))
        assertEquals("SSL", DoeAir.failureReason(javax.net.ssl.SSLException(null as String?)))
        assertEquals("timeout", DoeAir.failureReason(java.io.InterruptedIOException("timeout")))
        assertEquals("net: EOFException", DoeAir.failureReason(java.io.EOFException()))
        assertEquals("parse: <html> <head><title>403 Forbid", DoeAir.parseReason("<html>\n <head><title>403 Forbidden</title></head></html>"))
        assertEquals("parse: empty", DoeAir.parseReason("  "))
        assertEquals("map: HTTP 403 · city: timeout", DoeAir.joinReasons("HTTP 403", "timeout"))
        assertEquals("city: parse: x", DoeAir.joinReasons(null, "parse: x"))
        assertNull(DoeAir.joinReasons(null, null))
    }

    @Test fun reasonTravelsWithDetailsAndIsDroppedWhenAirArrives() {
        val f = ir.tehranweather.test.data.StationDetails("1", 1L, cloudCover = 40)
        assertEquals("HTTP 403", DetailsParser.combine(f, null, "1", 2L, "HTTP 403")!!.airError)
        val ok = DetailsParser.combine(f, ir.tehranweather.test.data.AirQuality(aqi = 80), "1", 2L, "ignored")!!
        assertNull(ok.airError)
        // Model failed too: the reason alone is still shown.
        assertEquals("timeout", DetailsParser.combine(null, null, "1", 2L, "timeout")!!.airError)
        assertNull(DetailsParser.combine(null, null, "1", 2L, null))
        // Without air quality the saved answer is retried on the next open.
        assertFalse(DetailsParser.isFresh(f.copy(fetchedAtMillis = 10L), 11L))
        assertTrue(DetailsParser.isFresh(ok.copy(fetchedAtMillis = 10L), 11L))
        assertTrue(UiText.all.contains(UiText.AIR_REASON))
        assertEquals(ok, DetailsParser.decode(DetailsParser.encode(ok)))
    }
}
