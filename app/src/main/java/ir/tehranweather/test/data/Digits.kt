package ir.tehranweather.test.data

/** Persian/Arabic-Indic digit helpers. */
object Digits {
    private const val PERSIAN = "۰۱۲۳۴۵۶۷۸۹"
    private const val ARABIC = "٠١٢٣٤٥٦٧٨٩"
    private val NUMBER = Regex("-?\\d+(?:\\.\\d+)?")

    /** Converts Persian (۰-۹) and Arabic-Indic (٠-٩) digits to ASCII; Persian decimal separator and minus signs too. */
    fun toAscii(input: String): String {
        val sb = StringBuilder(input.length)
        for (ch in input) {
            val p = PERSIAN.indexOf(ch)
            val a = ARABIC.indexOf(ch)
            when {
                p >= 0 -> sb.append('0' + p)
                a >= 0 -> sb.append('0' + a)
                ch == '٫' -> sb.append('.')
                ch == '−' || ch == '–' -> sb.append('-')
                else -> sb.append(ch)
            }
        }
        return sb.toString()
    }

    fun toPersian(input: String): String {
        val sb = StringBuilder(input.length)
        for (ch in input) {
            if (ch in '0'..'9') sb.append(PERSIAN[ch - '0']) else if (ch == '.') sb.append('٫') else sb.append(ch)
        }
        return sb.toString()
    }

    /**
     * Parses the first number in a text that may use Persian digits. Returns null for "no data":
     * an empty string, only dashes ("-", "--"), or no digits at all. The word «صفر» (zero) counts as 0.
     */
    fun parseNumber(raw: String?): Double? {
        if (raw == null) return null
        val text = toAscii(raw).replace("&nbsp;", " ").replace("صفر", "0").trim()
        if (text.isEmpty() || text.all { it == '-' || it.isWhitespace() }) return null
        return NUMBER.find(text)?.value?.toDoubleOrNull()
    }
}
