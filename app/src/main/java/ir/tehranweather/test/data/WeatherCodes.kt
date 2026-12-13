package ir.tehranweather.test.data

/** Visual sky family the animated background draws. */
enum class Sky { CLEAR, PARTLY, CLOUDY, FOG, DUST, RAIN, SNOW, STORM }

/** WMO weather code (the model's symbols are mapped onto it, see [MetNo.wmoOf]) -> Persian condition text and sky family. */
object WeatherCodes {
    /** «مه» as a whole word (not inside همراه or مهرآباد). */
    private val FOG_WORD = Regex("(^|[\\s،])مه($|[\\s،\u200c]|آلود)")

    fun persian(code: Int?): String = when (code) {
        null -> "نامشخص"
        0 -> "صاف"
        1 -> "عمدتاً صاف"
        2 -> "نیمه‌ابری"
        3 -> "ابری"
        45, 48 -> "مه"
        51, 53, 55 -> "نم‌نم باران"
        56, 57 -> "نم‌نم باران یخ‌زده"
        61 -> "باران خفیف"
        63 -> "باران"
        65 -> "باران شدید"
        66, 67 -> "باران یخ‌زده"
        68 -> "برف و باران"
        69 -> "برف و باران شدید"
        71 -> "برف خفیف"
        73 -> "برف"
        75 -> "برف سنگین"
        77 -> "دانه‌های برف"
        80, 81, 82 -> "رگبار باران"
        85, 86 -> "رگبار برف"
        95 -> "رعد و برق"
        96, 99 -> "رعد و برق همراه با تگرگ"
        else -> "نامشخص"
    }

    fun skyOfCode(code: Int?): Sky? = when (code) {
        null -> null
        0, 1 -> Sky.CLEAR
        2 -> Sky.PARTLY
        3 -> Sky.CLOUDY
        45, 48 -> Sky.FOG
        in 51..67, in 80..82 -> Sky.RAIN
        68, 69, in 71..77, 85, 86 -> Sky.SNOW
        in 95..99 -> Sky.STORM
        else -> null
    }

    /** IRIMO Persian text (current or forecast) -> sky family; null when the text says nothing useful. */
    fun skyOfText(text: String?): Sky? {
        val t = text ?: return null
        return when {
            t.contains("رعد") || t.contains("تگرگ") -> Sky.STORM
            t.contains("برف") -> Sky.SNOW
            t.contains("باران") || t.contains("رگبار") || t.contains("بارش") -> Sky.RAIN
            t.contains("گرد") || t.contains("غبار") || t.contains("خاک") -> Sky.DUST
            t.contains("صاف") && t.contains("ابر") -> Sky.PARTLY
            t.contains("نیمه") || t.contains("قسمتی") || t.contains("کمی ابر") -> Sky.PARTLY
            t.contains("ابری") || t.contains("ابر") -> Sky.CLOUDY
            FOG_WORD.containsMatchIn(t) -> Sky.FOG
            t.contains("صاف") || t.contains("آفتاب") -> Sky.CLEAR
            else -> null
        }
    }

    /** IRIMO text wins (it is the official observation), then the model code, then clear. */
    fun sky(irimoText: String?, code: Int?): Sky = skyOfText(irimoText) ?: skyOfCode(code) ?: Sky.CLEAR
}
