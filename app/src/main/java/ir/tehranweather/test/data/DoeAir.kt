package ir.tehranweather.test.data

import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonNull
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.booleanOrNull
import java.util.Calendar
import java.util.Locale
import java.util.TimeZone
import kotlin.math.asin
import kotlin.math.cos
import kotlin.math.roundToInt
import kotlin.math.sin
import kotlin.math.sqrt

/** One monitoring station of the national network (LoadAQIMap, "now" index). */
@Serializable
data class DoeStation(
    val name: String,
    val province: String,
    val city: String? = null,
    val lat: Double? = null,
    val lon: Double? = null,
    val aqi: Int? = null,
    /** Raw pollutant text, e.g. "PM 2.5" or "SO2,PM 10". */
    val pollutant: String? = null,
)

/** One city row of the national network (GetAQIDataByRegion, "now" index): the city's own published value. */
@Serializable
data class DoeCity(
    val province: String,
    val city: String,
    val aqi: Int? = null,
    val pollutant: String? = null,
    /** "1405/07/11 07:00" (Jalali, Tehran time, ASCII digits). */
    val time: String? = null,
    val subIndices: List<PollutantIndex> = emptyList(),
)

/** A pollutant's own index (not a concentration). [code] is one of [DoeAir.POLLUTANTS]. */
@Serializable
data class PollutantIndex(val code: String, val index: Int)

/** The whole national answer, cached on disk and shared by every station. */
@Serializable
data class DoeNational(
    val fetchedAtMillis: Long,
    /** Map time "1405/07/11 05:00" (Jalali, Tehran time, ASCII digits). */
    val time: String? = null,
    val stations: List<DoeStation> = emptyList(),
    val cities: List<DoeCity> = emptyList(),
)

/**
 * Air quality from Iran's national air-quality monitoring network (aqms.doe.ir, public and unauthenticated).
 *
 * Request formats follow the open-source client ZethRise/AirCheck (MIT), which matches the official app:
 *  - GET  https://aqms.doe.ir/Home/LoadAQIMap?id=2  -> {"T":"1405/07/11 05:00:00","D":[{"t":lat,"n":lon,"V":true,"S":station,"R":"province - city","P":"PM 2.5","A":88}]}
 *    (an older array form with Latitude/Longitude/StationIsActive/StationName_Fa/StateName_Fa/Region_Fa/Pollutant/AQI/Date_Shamsi is accepted too)
 *  - POST https://aqms.doe.ir/Home/GetAQIDataByRegion/  form Date=1405/07/11 05:00&type=2
 *    -> {"Data":[{"StateName_Fa","Region_Fa","Pollutant","Date_Shamsi","AQI","CO","O3","NO2","SO2","PM2_5","PM10"}]}
 * id=2 / type=2 is the "now" index the official app shows. Dates are Jalali in Tehran time with ASCII digits.
 */
object DoeAir {
    const val MAP_URL = "https://aqms.doe.ir/Home/LoadAQIMap?id=2"
    const val REGION_URL = "https://aqms.doe.ir/Home/GetAQIDataByRegion/"
    const val INDEX_TYPE = "2"

    // ---- diagnostics (shown in grey on the air card when nothing could be shown, and logged) --------

    fun failureReason(e: Throwable): String = when (e) {
        is java.net.SocketTimeoutException -> "timeout"
        is java.net.UnknownHostException -> "DNS"
        is java.net.ConnectException -> "connect"
        is javax.net.ssl.SSLException -> "SSL" + (e.message?.trim()?.takeIf { it.isNotEmpty() }?.let { ": " + it.take(40) } ?: "")
        is java.io.InterruptedIOException -> "timeout"
        else -> "net: " + e.javaClass.simpleName.ifEmpty { "error" }
    }

    /** "parse: <first 30 characters>" for a body that is not the expected answer (an HTML block page, say). */
    fun parseReason(body: String): String =
        "parse: " + body.trimStart('\uFEFF').trim().replace(Regex("\\s+"), " ").take(30).ifEmpty { "empty" }

    fun joinReasons(map: String?, city: String?): String? =
        listOfNotNull(map?.let { "map: $it" }, city?.let { "city: $it" }).joinToString(" · ").ifEmpty { null }

    /** The only header the air-quality requests carry, in AirCheck's form ("AirCheck/0.2 (+https://github.com/ZethRise/AirCheck)"). */
    fun userAgent(versionName: String): String = "Orsi/$versionName (+https://github.com/Aboumansour111/tehran-weather-test)"

    /** The national answer is reused for 20 minutes (the network publishes hourly). */
    const val CACHE_TTL_MS = 20L * 60 * 1000

    /** A stale national answer may still be shown (with its time) for this long when the network is unreachable. */
    const val STALE_MAX_MS = 3L * 3600 * 1000

    /** Nearest-station fallback radius. */
    const val NEAR_KM = 25.0

    /** A city's own row is used for a weather station this close to one of that city's monitoring stations. */
    const val CITY_KM = 20.0

    /** Province fallback: nearest stations of the same province, no farther than this. */
    const val PROVINCE_KM = 150.0

    val POLLUTANTS = listOf("PM25", "PM10", "O3", "NO2", "SO2", "CO")

    private val json = Json { ignoreUnknownKeys = true }
    private val TIME = Regex("""(\d{4})/(\d{1,2})/(\d{1,2})\s+(\d{1,2}):(\d{2})""")

    // ---- parsing ---------------------------------------------------------------------------------

    /** LoadAQIMap body -> (time, stations). Null when the body is not a map answer. */
    fun parseMap(body: String): Pair<String?, List<DoeStation>>? {
        val root = parseRoot(body) ?: return null
        return when (root) {
            is JsonObject -> {
                val d = root["D"] as? JsonArray ?: return null
                val time = normalizeTime(root["T"].str())
                time to d.mapNotNull { (it as? JsonObject)?.let(::compactStation) }
            }
            is JsonArray -> {
                val rows = root.mapNotNull { it as? JsonObject }
                val time = rows.firstNotNullOfOrNull { normalizeTime(it["Date_Shamsi"].str()) }
                time to rows.mapNotNull(::longStation)
            }
            else -> null
        }
    }

    /** Parses a body; tolerates a byte-order mark and JSON sent as one JSON string (ASP.NET double encoding). */
    private fun parseRoot(body: String): JsonElement? {
        val first = runCatching { json.parseToJsonElement(body.trimStart('\uFEFF').trim()) }.getOrNull() ?: return null
        val p = first as? JsonPrimitive
        return if (p != null && p.isString) runCatching { json.parseToJsonElement(p.content.trim()) }.getOrNull() else first
    }

    private fun compactStation(o: JsonObject): DoeStation? {
        if (o["V"].bool() == false) return null
        val name = o["S"].str()?.trim().orEmpty()
        if (name.isEmpty()) return null
        val (province, city) = splitRegion(o["R"].str().orEmpty())
        return DoeStation(name, province, city, o["t"].num(), o["n"].num(), o["A"].num()?.roundToInt()?.takeIf { it >= 0 }, o["P"].str())
    }

    private fun longStation(o: JsonObject): DoeStation? {
        if (o["StationIsActive"].bool() == false) return null
        val name = o["StationName_Fa"].str()?.trim().orEmpty()
        if (name.isEmpty()) return null
        return DoeStation(
            name = name,
            province = o["StateName_Fa"].str()?.trim().orEmpty(),
            city = o["Region_Fa"].str()?.trim()?.takeIf { it.isNotEmpty() },
            lat = o["Latitude"].num(),
            lon = o["Longitude"].num(),
            aqi = o["AQI"].num()?.roundToInt()?.takeIf { it >= 0 },
            pollutant = o["Pollutant"].str(),
        )
    }

    /** GetAQIDataByRegion body -> city rows (rows without a city name are dropped). Null when not an answer. */
    fun parseRegions(body: String): List<DoeCity>? {
        val root = parseRoot(body) ?: return null
        val rows = when (root) {
            is JsonObject -> root["Data"] as? JsonArray ?: return null
            is JsonArray -> root
            else -> return null
        }
        return rows.mapNotNull { e ->
            val o = e as? JsonObject ?: return@mapNotNull null
            val city = o["Region_Fa"].str()?.trim().orEmpty()
            if (city.isEmpty()) return@mapNotNull null
            DoeCity(
                province = o["StateName_Fa"].str()?.trim().orEmpty(),
                city = city,
                aqi = o["AQI"].num()?.roundToInt()?.takeIf { it >= 0 },
                pollutant = o["Pollutant"].str(),
                time = normalizeTime(o["Date_Shamsi"].str()),
                subIndices = listOf("PM25" to "PM2_5", "PM10" to "PM10", "O3" to "O3", "NO2" to "NO2", "SO2" to "SO2", "CO" to "CO")
                    .mapNotNull { (code, key) -> o[key].num()?.roundToInt()?.takeIf { it >= 0 }?.let { PollutantIndex(code, it) } },
            )
        }
    }

    /** "تهران - تهران" -> ("تهران", "تهران"); "قم" -> ("قم", null). */
    fun splitRegion(region: String): Pair<String, String?> {
        val parts = region.split(" - ", limit = 2).map { it.trim() }
        return parts[0] to parts.getOrNull(1)?.takeIf { it.isNotEmpty() }
    }

    /** "۱۴۰۵/۷/۱۱ ۵:۰۰:۰۰" or "1405/07/11 05:00:00" -> "1405/07/11 05:00". */
    fun normalizeTime(raw: String?): String? {
        if (raw.isNullOrBlank()) return null
        val m = TIME.find(Digits.toAscii(raw)) ?: return null
        val (y, mo, d, h, mi) = m.destructured
        return String.format(Locale.ROOT, "%04d/%02d/%02d %02d:%02d", y.toInt(), mo.toInt(), d.toInt(), h.toInt(), mi.toInt())
    }

    /** The Date form value for a map time: the same hour, minutes zeroed ("1405/07/11 05:00"). */
    fun requestDate(mapTime: String?, nowMillis: Long): String {
        normalizeTime(mapTime)?.let { return it.substring(0, 14) + "00" }
        val c = Calendar.getInstance(TimeZone.getTimeZone("Asia/Tehran")).apply { timeInMillis = nowMillis }
        val (jy, jm, jd) = Jalali.fromGregorian(c.get(Calendar.YEAR), c.get(Calendar.MONTH) + 1, c.get(Calendar.DAY_OF_MONTH))
        return String.format(Locale.ROOT, "%04d/%02d/%02d %02d:00", jy, jm, jd, c.get(Calendar.HOUR_OF_DAY))
    }

    /** The hour before a request date on the same day, or null at midnight. */
    fun previousHour(date: String): String? {
        val h = date.substring(11, 13).toIntOrNull() ?: return null
        return if (h <= 0) null else date.substring(0, 11) + String.format(Locale.ROOT, "%02d", h - 1) + ":00"
    }

    /** "PM 2.5" / "SO2,PM 10" -> ["PM25"] / ["SO2", "PM10"]. Unknown names are dropped. */
    fun pollutantCodes(raw: String?): List<String> =
        raw.orEmpty().split(',', '،').mapNotNull { t ->
            when (Digits.toAscii(t).replace(" ", "").replace(".", "").replace("_", "").uppercase(Locale.ROOT)) {
                "PM25" -> "PM25"
                "PM10" -> "PM10"
                "O3" -> "O3"
                "NO2" -> "NO2"
                "SO2" -> "SO2"
                "CO" -> "CO"
                else -> null
            }
        }.distinct()

    // ---- choosing the value for one weather station ------------------------------------------------

    /**
     * The air quality to show for a weather station, in this order:
     *  1. the city's own published row, matched by name within the province;
     *  2. the own row of the city whose monitoring station is nearest (within [CITY_KM]);
     *  3. the mean of the nearest monitoring stations within [NEAR_KM];
     *  4. the mean of the nearest stations of the same province (within [PROVINCE_KM]).
     * Null when none of these exists.
     */
    fun resolve(nat: DoeNational, stationName: String, province: String, lat: Double?, lon: Double?): AirQuality? {
        val cities = nat.cities.filter { it.aqi != null }
        val provKey = key(province)

        matchCityByName(cities, stationName, provKey)?.let { return fromCity(it) }

        val located = nat.stations.filter { it.aqi != null && it.lat != null && it.lon != null }
        if (lat != null && lon != null && located.isNotEmpty()) {
            val byDistance = located.map { it to km(lat, lon, it.lat!!, it.lon!!) }.sortedBy { it.second }
            val (nearest, d0) = byDistance.first()
            if (d0 <= CITY_KM && nearest.city != null) {
                cities.firstOrNull { key(it.city) == key(nearest.city) && key(it.province) == key(nearest.province) }
                    ?.let { return fromCity(it) }
            }
            val near = byDistance.filter { it.second <= NEAR_KM }.take(5)
            if (near.isNotEmpty()) return mean(near, AirBasis.NEARBY_STATIONS, null, nat.time)
            val inProvince = byDistance.filter { key(it.first.province) == provKey && it.second <= PROVINCE_KM }.take(3)
            if (inProvince.isNotEmpty()) return mean(inProvince, AirBasis.PROVINCE_STATIONS, province, nat.time)
            return null
        }
        val inProvince = nat.stations.filter { it.aqi != null && key(it.province) == provKey }
        if (inProvince.isNotEmpty()) return mean(inProvince.map { it to Double.NaN }, AirBasis.PROVINCE_STATIONS, province, nat.time)
        return null
    }

    private fun matchCityByName(cities: List<DoeCity>, stationName: String, provKey: String): DoeCity? {
        val full = key(stationName)
        if (full.isEmpty()) return null
        val segments = stationName.split('-', '(', ')', '/').map { key(it) }.filter { it.length >= 2 }
        val words = stationName.split('-', '(', ')', '/', ' ', '\u200C').map { key(it) }.filter { it.length >= 3 }
        val sameProvince = cities.filter { key(it.province) == provKey }
        for (pool in listOf(sameProvince, cities)) {
            val strict = pool !== sameProvince
            pool.firstOrNull { key(it.city) == full }?.let { if (!strict || pool.count { c -> key(c.city) == full } == 1) return it }
            if (strict) continue // outside the province only an exact, unique name counts
            pool.firstOrNull { key(it.city) in segments }?.let { return it }
            pool.firstOrNull { key(it.city) in words }?.let { return it }
        }
        return null
    }

    private fun fromCity(c: DoeCity) = AirQuality(
        aqi = c.aqi,
        dominant = pollutantCodes(c.pollutant),
        subIndices = c.subIndices,
        observedAt = c.time,
        basis = AirBasis.CITY,
        placeFa = c.city,
    )

    private fun mean(used: List<Pair<DoeStation, Double>>, basis: AirBasis, place: String?, time: String?): AirQuality {
        val aqi = used.map { it.first.aqi!! }.average().roundToInt()
        val dominant = used.flatMap { pollutantCodes(it.first.pollutant) }.groupingBy { it }.eachCount()
            .entries.sortedByDescending { it.value }.take(2).map { it.key }
        val far = used.map { it.second }.filter { !it.isNaN() }.maxOrNull()
        return AirQuality(
            aqi = aqi,
            dominant = dominant,
            observedAt = time,
            basis = basis,
            placeFa = place,
            stationCount = used.size,
            radiusKm = far?.let { kotlin.math.ceil(it).toInt().coerceAtLeast(1) },
        )
    }

    /** Comparison key: Arabic/Persian letter variants unified, spaces, ZWNJ, dashes and tatweel removed. */
    fun key(s: String?): String =
        s.orEmpty()
            .replace('ي', 'ی').replace('ى', 'ی').replace('ئ', 'ی').replace('ك', 'ک')
            .replace('ۀ', 'ه').replace('ة', 'ه').replace('آ', 'ا').replace('أ', 'ا').replace('إ', 'ا')
            .replace("ـ", "")
            .filter { !it.isWhitespace() && it != '\u200C' && it != '-' && it != '.' }

    /** Great-circle distance in km. */
    fun km(lat1: Double, lon1: Double, lat2: Double, lon2: Double): Double {
        val r = 6371.0
        val dLat = Math.toRadians(lat2 - lat1)
        val dLon = Math.toRadians(lon2 - lon1)
        val a = sin(dLat / 2) * sin(dLat / 2) + cos(Math.toRadians(lat1)) * cos(Math.toRadians(lat2)) * sin(dLon / 2) * sin(dLon / 2)
        return 2 * r * asin(sqrt(a.coerceIn(0.0, 1.0)))
    }

    fun isFresh(n: DoeNational, nowMillis: Long): Boolean = (nowMillis - n.fetchedAtMillis) in 0 until CACHE_TTL_MS

    fun isUsableStale(n: DoeNational, nowMillis: Long): Boolean = (nowMillis - n.fetchedAtMillis) in 0 until STALE_MAX_MS

    fun encode(n: DoeNational): String = json.encodeToString(DoeNational.serializer(), n)

    fun decode(s: String): DoeNational? = runCatching { json.decodeFromString(DoeNational.serializer(), s) }.getOrNull()

    // ---- tolerant JSON helpers (numbers may arrive as strings, possibly with Persian digits) -------

    private fun JsonElement?.str(): String? =
        if (this == null || this is JsonNull) null else (this as? JsonPrimitive)?.content

    private fun JsonElement?.num(): Double? = Digits.parseNumber(str())?.takeIf { !it.isNaN() }

    private fun JsonElement?.bool(): Boolean? {
        val p = this as? JsonPrimitive ?: return null
        if (p is JsonNull) return null
        return p.booleanOrNull ?: when (p.content.trim().lowercase(Locale.ROOT)) {
            "1" -> true
            "0" -> false
            else -> null
        }
    }
}
