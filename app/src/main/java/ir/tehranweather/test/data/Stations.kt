package ir.tehranweather.test.data

import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonNull
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive

@Serializable
data class Station(
    val id: String,
    val nameFa: String,
    val nameEn: String,
    val lat: Double?,
    val lon: Double?,
    val provinceId: Int,
) {
    val province: String get() = Provinces.name(provinceId)
}

/** IRIMO ostan_id -> Persian province name (verified against public.json local_province, 2026-12-10). */
object Provinces {
    const val OTHER = 0
    private val NAMES = mapOf(
        1 to "آذربایجان شرقی", 2 to "آذربایجان غربی", 3 to "اردبیل", 4 to "اصفهان", 5 to "ایلام",
        6 to "بوشهر", 7 to "تهران", 8 to "چهارمحال و بختیاری", 9 to "خراسان جنوبی", 10 to "خراسان رضوی",
        11 to "خراسان شمالی", 12 to "خوزستان", 13 to "زنجان", 14 to "سمنان", 15 to "سیستان و بلوچستان",
        16 to "فارس", 17 to "قزوین", 18 to "قم", 19 to "کردستان", 20 to "کرمان", 21 to "کرمانشاه",
        22 to "کهگیلویه و بویراحمد", 23 to "گلستان", 24 to "گیلان", 25 to "لرستان", 26 to "مازندران",
        27 to "مرکزی", 28 to "هرمزگان", 29 to "همدان", 30 to "یزد", 31 to "البرز",
    )

    fun name(id: Int): String = NAMES[id] ?: "سایر ایستگاه‌ها"
}

/** A light per-station reading from public.json (national snapshot). */
data class PublicReading(
    val stationId: String,
    val nameFa: String?,
    val province: String?,
    val tempC: Double?,
    val humidity: Double?,
    val lat: Double?,
    val lon: Double?,
    val dataTimeMillis: Long?,
)

object StationParsers {
    const val DEFAULT_STATION_ID = "40754" // Tehran Mehrabad

    fun normalize(s: String?): String? {
        val t = s?.replace('ي', 'ی')?.replace('ك', 'ک')?.replace(Regex("\\s+"), " ")?.trim() ?: return null
        return t.ifEmpty { null }
    }

    /** stationlist.php -> stations. Rows without id or name are dropped; a non-integer ostan_id goes to "other". */
    fun parseStationList(json: String): List<Station> {
        val root = Json.parseToJsonElement(json) as? JsonArray ?: return emptyList()
        return root.mapNotNull { e ->
            val o = e as? JsonObject ?: return@mapNotNull null
            val id = o.str("id") ?: return@mapNotNull null
            val name = normalize(o.str("station_name")) ?: return@mapNotNull null
            val en = o.str("en_name")?.trim().orEmpty().replaceFirstChar { it.uppercaseChar() }
            Station(
                id = id,
                nameFa = name,
                nameEn = en,
                lat = Digits.parseNumber(o.str("lat")),
                lon = Digits.parseNumber(o.str("lon")),
                provinceId = o.str("ostan_id")?.toIntOrNull() ?: Provinces.OTHER,
            )
        }.distinctBy { it.id }
    }

    /** public.json -> readings keyed by WMO code (= station id). */
    fun parsePublic(json: String): Map<String, PublicReading> {
        val root = Json.parseToJsonElement(json) as? JsonArray ?: return emptyMap()
        val out = LinkedHashMap<String, PublicReading>()
        for (e in root) {
            val o = e as? JsonObject ?: continue
            val id = o.str("wmo_code") ?: continue
            out[id] = PublicReading(
                stationId = id,
                nameFa = normalize(o.str("local_station")),
                province = normalize(o.str("local_province")),
                tempC = Digits.parseNumber(o.str("t")),
                humidity = Digits.parseNumber(o.str("u")),
                lat = Digits.parseNumber(o.str("lat")),
                lon = Digits.parseNumber(o.str("lon")),
                dataTimeMillis = o.str("data_time")?.toDoubleOrNull()?.toLong(),
            )
        }
        return out
    }

    /** Search by Persian or English name (Arabic ی/ک, zero-width non-joiner and case insensitive). */
    fun search(stations: List<Station>, query: String): List<Station> {
        val q = key(query)
        if (q.isEmpty()) return stations
        return stations.filter { key(it.nameFa).contains(q) || it.nameEn.lowercase().replace(" ", "").contains(q) || key(it.province).contains(q) }
    }

    /**
     * 0.12.0 trip picker: Persian-tolerant search (آ/ا، ة/ه، ئ/ی، اعراب، نیم‌فاصله، ارقام فارسی) ranked by match:
     * exact name, name prefix, word prefix, anywhere in the name, English name, province. Shorter names first in a tier.
     */
    fun searchRanked(stations: List<Station>, query: String): List<Station> {
        val q = loose(query)
        if (q.isEmpty()) return stations.sortedBy { it.nameFa }
        return stations.mapNotNull { st ->
            val n = loose(st.nameFa)
            val rank = when {
                n == q -> 0
                n.startsWith(q) -> 1
                st.nameFa.split(' ', '-', '\u200c', '(').any { loose(it).startsWith(q) } -> 2
                n.contains(q) -> 3
                st.nameEn.lowercase().replace(" ", "").contains(q) -> 4
                loose(st.province).contains(q) -> 5
                else -> return@mapNotNull null
            }
            Triple(rank, n.length, st)
        }.sortedWith(compareBy<Triple<Int, Int, Station>>({ it.first }, { it.second }, { it.third.nameFa })).map { it.third }
    }

    private val MARKS = Regex("[\\u064B-\\u065F\\u0670\\u0640\\u200c\\u200d\\s\\-_.()]")

    /** Folding used by [searchRanked]. */
    internal fun loose(s: String): String {
        val sb = StringBuilder()
        for (ch in MARKS.replace(s, "")) {
            sb.append(
                when (ch) {
                    'آ', 'أ', 'إ', 'ٱ' -> 'ا'
                    'ة' -> 'ه'
                    'ؤ' -> 'و'
                    'ئ', 'ي', 'ى' -> 'ی'
                    'ك' -> 'ک'
                    in '۰'..'۹' -> '0' + (ch - '۰')
                    in '٠'..'٩' -> '0' + (ch - '٠')
                    else -> ch.lowercaseChar()
                },
            )
        }
        return sb.toString()
    }

    /** Provinces in Persian alphabetical order, stations sorted by name inside each. */
    fun groupByProvince(stations: List<Station>): List<Pair<String, List<Station>>> =
        stations.groupBy { it.province }
            .map { (p, list) -> p to list.sortedBy { it.nameFa } }
            .sortedWith(compareBy({ it.second.first().provinceId == Provinces.OTHER }, { it.first }))

    private fun key(s: String): String =
        (normalize(s) ?: "").replace("\u200c", "").replace(" ", "").lowercase()

    private fun JsonObject.str(key: String): String? {
        val e: JsonElement = this[key] ?: return null
        if (e is JsonNull) return null
        return (e as? JsonPrimitive)?.content
    }
}
