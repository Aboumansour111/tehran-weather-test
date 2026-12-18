package ir.tehranweather.test.data

import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonNull
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive

/**
 * 0.12.0: the organisation's own boards, rebuilt from the same responses its web app reads
 * (webapp.irimo.ir, logic read from assets/index-*.js on 2026-12-18):
 *  - «پدیده‌ها» (/phenomena): present-weather code `ww` of each station's last report in public.json;
 *  - «دمای استان‌ها» (/ostan, /maxmin): `t`, `t_min`, `t_max` of public.json, grouped by province;
 *  - «بارش لحظه‌ای شهرها»: pwrain.php (amount, city, province, timestamp in epoch millis).
 * Only observations of the organisation are used here; no model value is mixed in.
 */
object IrimoBoard {
    const val PWRAIN_URL = "https://webapp.irimo.ir/metapi/pwrain.php"

    /** Web app rules: reports within 180 minutes of the newest one; the feed is stale when the newest is over 8 h old. */
    const val WINDOW_MS = 180L * 60 * 1000
    const val STALE_MS = 8L * 60 * 60 * 1000
    /** A report more than an hour in the future (clock error) is dropped. */
    const val FUTURE_MS = 60L * 60 * 1000
    /** Phenomena: only reports within 90 minutes of the newest («ساعت گذشته»). */
    const val PHENOMENA_WINDOW_MS = 90L * 60 * 1000
    /** Plausible temperature range, as in the web app. */
    const val T_MIN = -40.0
    const val T_MAX = 55.0

    private val json = Json { ignoreUnknownKeys = true }

    /** One station's last report, restricted to the stations of the app. */
    @Serializable
    data class Obs(
        val station: Station,
        val t: Double?,
        val tMin: Double?,
        val tMax: Double?,
        val ww: Int?,
        val stampMillis: Long,
    )

    @Serializable
    data class Board(val obs: List<Obs>, val newestMillis: Long?, val stale: Boolean)

    /** 0.13.0: the last good board saved on the device (shown offline, like the rain screens). */
    @Serializable
    data class SavedBoard(val board: Board, val fetchedAtMillis: Long)

    /** 0.13.0: the last good city rain list saved on the device. */
    @Serializable
    data class SavedCityRain(val list: List<CityRain>, val fetchedAtMillis: Long)

    fun encodeBoard(b: Board, fetchedAtMillis: Long): String = json.encodeToString(SavedBoard.serializer(), SavedBoard(b, fetchedAtMillis))
    fun decodeBoard(s: String): SavedBoard? = runCatching { json.decodeFromString(SavedBoard.serializer(), s) }.getOrNull()
    fun encodeCityRain(l: List<CityRain>, fetchedAtMillis: Long): String = json.encodeToString(SavedCityRain.serializer(), SavedCityRain(l, fetchedAtMillis))
    fun decodeCityRain(s: String): SavedCityRain? = runCatching { json.decodeFromString(SavedCityRain.serializer(), s) }.getOrNull()

    /** Stale at [nowMillis]: flagged when parsed, or a saved board whose newest report is now over [STALE_MS] old. */
    fun staleAt(b: Board, nowMillis: Long): Boolean = b.stale || b.newestMillis == null || nowMillis - b.newestMillis > STALE_MS

    fun parse(body: String, stations: List<Station>, nowMillis: Long): Board? {
        val root = runCatching { json.parseToJsonElement(body) }.getOrNull() as? JsonArray ?: return null
        val known = stations.associateBy { it.id }
        val rows = root.mapNotNull { e ->
            val o = e as? JsonObject ?: return@mapNotNull null
            val st = o.str("wmo_code")?.trim()?.let { known[it] } ?: return@mapNotNull null
            val stamp = o.str("data_time")?.toDoubleOrNull()?.toLong() ?: return@mapNotNull null
            if (stamp - nowMillis > FUTURE_MS) return@mapNotNull null
            var tMin = temp(o.str("t_min"))
            var tMax = temp(o.str("t_max"))
            if (tMin != null && tMax != null && tMin > tMax) { tMin = null; tMax = null }
            val ww = o.str("ww")?.toDoubleOrNull()?.toInt()?.takeIf { it in 0..99 }
            Obs(st, temp(o.str("t")), tMin, tMax, ww, stamp)
        }
        val newest = rows.maxOfOrNull { it.stampMillis }
        val stale = newest == null || nowMillis - newest > STALE_MS
        val kept = if (newest == null) emptyList() else rows
            .filter { newest - it.stampMillis <= WINDOW_MS }
            .groupBy { it.station.id }.values.map { l -> l.maxBy { it.stampMillis } }
        return Board(kept, newest, stale)
    }

    private fun temp(s: String?): Double? = Digits.parseNumber(s)?.takeIf { !it.isNaN() && it in T_MIN..T_MAX }

    // ---- phenomena ------------------------------------------------------------------------------

    /** Filter groups of the phenomena screen, most disruptive first. */
    enum class Family(val label: String) {
        DUST("گردوخاک"),
        SNOW("برف و کولاک"),
        HAIL("تگرگ"),
        THUNDER("رعدوبرق"),
        FREEZING("باران یخ‌زده"),
        FOG("مه"),
        SQUALL("تندباد"),
        RAIN("باران"),
    }

    data class Kind(val family: Family, val label: String, val severity: Int)

    /**
     * SYNOP present weather `ww` -> group, Persian label and severity. Labels and severities follow the web app's
     * table; the app adds fog (41–49) and dust in suspension or raised by wind (06–09), which the web app leaves out.
     */
    val WW: Map<Int, Kind> = buildMap {
        fun k(f: Family, label: String, sev: Int, vararg codes: Int) = codes.forEach { put(it, Kind(f, label, sev)) }
        k(Family.DUST, "گرد و خاک معلق", 60, 6)
        k(Family.DUST, "گرد و خاک برخاسته از باد", 70, 7)
        k(Family.DUST, "گردباد خاک", 74, 8)
        k(Family.DUST, "طوفان گرد و خاک در دید", 78, 9)
        k(Family.DUST, "گرد و خاک ملایم", 74, 30)
        k(Family.DUST, "گرد و خاک", 76, 31)
        k(Family.DUST, "گرد و خاک", 78, 32)
        k(Family.DUST, "طوفان گرد و خاک", 84, 33)
        k(Family.DUST, "طوفان گرد و خاک", 86, 34)
        k(Family.DUST, "طوفان شدید گرد و خاک", 90, 35)
        k(Family.SNOW, "برف بادآوردهٔ ملایم", 72, 36)
        k(Family.SNOW, "کولاک برف", 82, 37)
        k(Family.SNOW, "برف بادآورده", 80, 38)
        k(Family.SNOW, "کولاک شدید برف", 88, 39)
        k(Family.SQUALL, "بوران ناگهانی", 92, 17)
        k(Family.SQUALL, "تندباد", 96, 18)
        k(Family.SQUALL, "گردباد", 96, 19)
        k(Family.THUNDER, "رگبار همراه با رعدوبرق شدید", 88, 29)
        k(Family.HAIL, "رگبار تگرگ", 86, 87, 89)
        k(Family.HAIL, "رگبار شدید تگرگ", 90, 88, 90)
        k(Family.THUNDER, "رعدوبرق", 60, 95)
        k(Family.HAIL, "رعدوبرق با تگرگ", 64, 96)
        k(Family.THUNDER, "رعدوبرق شدید", 66, 97)
        k(Family.DUST, "رعدوبرق با طوفان گرد و خاک", 68, 98)
        k(Family.HAIL, "رعدوبرق شدید با تگرگ", 70, 99)
        k(Family.FOG, "مه پراکنده", 30, 41)
        k(Family.FOG, "مه", 34, 42, 43, 44, 45, 46, 47)
        k(Family.FOG, "مه یخ‌زده", 38, 48, 49)
        k(Family.SNOW, "برف پراکنده", 22, 70)
        k(Family.SNOW, "برف ملایم", 24, 71)
        k(Family.SNOW, "برف متوسط", 26, 72)
        k(Family.SNOW, "برف", 27, 73)
        k(Family.SNOW, "برف شدید", 30, 74)
        k(Family.SNOW, "برف سنگین", 32, 75)
        k(Family.SNOW, "بلورهای یخ", 18, 76)
        k(Family.SNOW, "دانه‌های برف", 18, 77)
        k(Family.SNOW, "رگبار برف", 28, 85)
        k(Family.SNOW, "رگبار سنگین برف", 34, 86)
        k(Family.SNOW, "بارش برف همراه با رعد", 36, 93)
        k(Family.RAIN, "نم‌نم ملایم", 6, 51)
        k(Family.RAIN, "نم‌نم", 7, 53)
        k(Family.RAIN, "نم‌نم شدید", 8, 55)
        k(Family.FREEZING, "نم‌نم یخ‌زده", 8, 56)
        k(Family.FREEZING, "نم‌نم یخ‌زدهٔ شدید", 9, 57)
        k(Family.RAIN, "باران ملایم همراه با رگبار", 12, 58)
        k(Family.RAIN, "باران ملایم متناوب", 10, 60)
        k(Family.RAIN, "باران ملایم", 11, 61)
        k(Family.RAIN, "باران متوسط متناوب", 12, 62)
        k(Family.RAIN, "باران متوسط", 13, 63)
        k(Family.RAIN, "باران شدید متناوب", 14, 64)
        k(Family.RAIN, "باران شدید", 15, 65)
        k(Family.FREEZING, "باران یخ‌زده", 14, 66)
        k(Family.FREEZING, "باران یخ‌زدهٔ شدید", 15, 67)
        k(Family.RAIN, "رگبار ملایم", 12, 80)
        k(Family.RAIN, "رگبار", 13, 81)
        k(Family.RAIN, "رگبار شدید", 16, 82)
        k(Family.RAIN, "باران پس از رعدوبرق", 12, 91)
    }

    /** Groups important enough for the small card on the home screen. */
    val ALERT_FAMILIES = setOf(Family.DUST, Family.SNOW, Family.HAIL)

    data class Phenomenon(val obs: Obs, val kind: Kind)

    /** Stations that reported a phenomenon in the last [PHENOMENA_WINDOW_MS], most severe first. */
    fun phenomena(board: Board): List<Phenomenon> {
        val newest = board.newestMillis ?: return emptyList()
        return board.obs.filter { newest - it.stampMillis <= PHENOMENA_WINDOW_MS }
            .mapNotNull { o -> o.ww?.let { WW[it] }?.let { Phenomenon(o, it) } }
            .sortedWith(compareByDescending<Phenomenon> { it.kind.severity }.thenBy { it.obs.station.nameFa })
    }

    /**
     * Whether the home card shows: an alert-worthy phenomenon in [province] (the province of the station on screen).
     * Plain suspended dust (ww 06), common in the south, does not raise the card by itself.
     */
    fun alertFor(list: List<Phenomenon>, province: String): Phenomenon? =
        list.firstOrNull { it.obs.station.province == province && it.kind.family in ALERT_FAMILIES && it.obs.ww != 6 }

    // ---- province temperatures ------------------------------------------------------------------

    data class Pick(val station: Station, val value: Double)

    data class ProvinceTemp(
        val province: String,
        val stations: Int,
        /** Highest current temperature (`t`) and lowest. */
        val warmestNow: Pick?,
        val coldestNow: Pick?,
        /** Highest `t_max` and lowest `t_min` reported by a station of the province. */
        val highest: Pick?,
        val lowest: Pick?,
    )

    /** Provinces ranked warmest first by their warmest station right now. */
    fun provinceTemps(board: Board): List<ProvinceTemp> =
        board.obs.groupBy { it.station.province }.map { (prov, list) ->
            fun pick(sel: (Obs) -> Double?, max: Boolean): Pick? {
                val c = list.mapNotNull { o -> sel(o)?.let { Pick(o.station, it) } }
                val order = compareBy<Pick> { it.value }.thenBy { it.station.nameFa }
                return if (max) c.sortedWith(compareByDescending<Pick> { it.value }.thenBy { it.station.nameFa }).firstOrNull() else c.sortedWith(order).firstOrNull()
            }
            ProvinceTemp(prov, list.size, pick({ it.t }, true), pick({ it.t }, false), pick({ it.tMax }, true), pick({ it.tMin }, false))
        }.filter { it.warmestNow != null || it.highest != null }
            .sortedWith(compareByDescending<ProvinceTemp> { it.warmestNow?.value ?: it.highest?.value ?: Double.NEGATIVE_INFINITY }.thenBy { it.province })

    /** Every station with a reported minimum or maximum, grouped by province (Persian order), stations by name. */
    fun minMaxByProvince(board: Board): List<Pair<String, List<Obs>>> =
        board.obs.filter { it.tMin != null || it.tMax != null }
            .groupBy { it.station.province }
            .map { (p, l) -> p to l.sortedBy { it.station.nameFa } }
            .sortedBy { it.first }

    // ---- city rain (pwrain.php) -----------------------------------------------------------------

    /** 0.13.1: the city rain entry is hidden while the newest entry of the list is older than this. */
    const val CITY_HIDE_MS = 48L * 60 * 60 * 1000

    /** Whether the menu shows «بارش لحظه‌ای شهرها»: unknown or empty lists show it; a list older than [CITY_HIDE_MS] hides it. */
    fun cityRainShown(list: List<CityRain>?, nowMillis: Long): Boolean {
        val newest = list?.mapNotNull { it.stampMillis }?.maxOrNull() ?: return true
        return nowMillis - newest <= CITY_HIDE_MS
    }

    @Serializable
    data class CityRain(val city: String, val province: String, val mm: Double, val stampMillis: Long?)

    fun parsePwRain(body: String): List<CityRain>? {
        val root = runCatching { json.parseToJsonElement(body) }.getOrNull() as? JsonArray ?: return null
        return root.mapNotNull { e ->
            val o = e as? JsonObject ?: return@mapNotNull null
            val city = StationParsers.normalize(o.str("city")) ?: return@mapNotNull null
            val mm = Digits.parseNumber(o.str("amount"))?.takeIf { !it.isNaN() && it >= 0 && it <= 500 } ?: return@mapNotNull null
            CityRain(city, StationParsers.normalize(o.str("province")) ?: "", mm, o.str("timestamp")?.toDoubleOrNull()?.toLong())
        }.sortedWith(compareByDescending<CityRain> { it.mm }.thenBy { it.city })
    }

    private fun JsonObject.str(key: String): String? {
        val e: JsonElement = this[key] ?: return null
        return if (e is JsonNull) null else (e as? JsonPrimitive)?.content
    }
}

/** 0.12.0: precipitation intensity words used by the organisation's web app (amount in mm). */
object RainIntensity {
    fun level(mm: Double?): Int = when {
        mm == null || mm.isNaN() || mm <= 0 -> 0
        mm < 1 -> 1
        mm < 5 -> 2
        mm < 10 -> 3
        mm < 25 -> 4
        mm < 50 -> 5
        else -> 6
    }

    val LABELS = listOf("بدون بارش", "ناچیز", "سبک", "متوسط", "شدید", "خیلی شدید", "سهمگین")

    fun label(mm: Double?): String = LABELS[level(mm)]
}
