package ir.tehranweather.test.data

/**
 * Regex parser for the irimo.ir station page (module=web_directory&wd_id=701&id=1639).
 * irimo.ir has no official API; the markup was matched against a real capture of the station page.
 */
object IrimoParser {
    private const val SP = "(?:&nbsp;|\\s)*"
    private val CURRENT_TEMP = Regex("font-size:48px;direction:ltr\">([^<]*)</div>")
    private val CURRENT_CONDITION =
        Regex("font-size:48px;direction:ltr\">[^<]*</div>\\s*<div[^>]*font-size:18px;\">([^<]*)</div>")
    private val META_TEMP = Regex("دمای هوا:\\s*([^°\\s]+)°")
    private val HUMIDITY = Regex("نم نسبی:</span>$SP<span[^>]*>([^<]*)</span>")
    private val WIND = Regex("سرعت باد:</span>$SP<span[^>]*>([^<]*)</span>")
    private val WIND_KMH = Regex("([-\\d.]+)\\s*کیلومتر")
    private val WIND_MS = Regex("([-\\d.]+)\\s*متر بر ثانیه")
    private val DAY_HEADER = Regex("24 ساعت (اول|دوم|سوم)</div>")
    private val DAY_CONDITION = Regex("height:70px\">([^<]*)</div>")
    private val DAY_MIN = Regex("direction:ltr\">([^<]*?)$SP<img[^>]*downL")
    private val DAY_MAX = Regex("upL\\.png\"\\s*>$SP([^<]*)<")

    /** Current temperature in °C, or null when the page shows "-", "--", nothing, or is not the expected page. */
    fun extractCurrentTemp(html: String): Double? {
        val block = CURRENT_TEMP.find(html)
        if (block != null) return Digits.parseNumber(block.groupValues[1])
        // Only when the main block is missing entirely: the meta description also carries the temperature.
        return META_TEMP.find(html)?.let { Digits.parseNumber(it.groupValues[1]) }
    }

    fun parse(html: String): IrimoData {
        val condition = CURRENT_CONDITION.find(html)?.groupValues?.get(1)?.let(::cleanText)
        val humidity = HUMIDITY.find(html)?.groupValues?.get(1)?.let { Digits.parseNumber(it)?.toInt() }
        val wind = WIND.find(html)?.groupValues?.get(1)?.let { raw ->
            val t = Digits.toAscii(raw)
            WIND_KMH.find(t)?.let { Digits.parseNumber(it.groupValues[1]) }
                ?: WIND_MS.find(t)?.let { m -> Digits.parseNumber(m.groupValues[1])?.let { it * 3.6 } }
        }
        return IrimoData(
            tempC = extractCurrentTemp(html),
            condition = condition,
            humidity = humidity,
            windKmh = wind,
            forecast = extractForecast(html),
        )
    }

    /** The 3-day (24h first/second/third) forecast with min/max, if the page has it. */
    fun extractForecast(html: String): List<IrimoDay> {
        val headers = DAY_HEADER.findAll(html).toList()
        return headers.mapIndexedNotNull { i, h ->
            val end = if (i + 1 < headers.size) headers[i + 1].range.first else minOf(html.length, h.range.last + 3000)
            val slice = html.substring(h.range.last + 1, end)
            val min = DAY_MIN.find(slice)?.let { Digits.parseNumber(it.groupValues[1]) }
            val max = DAY_MAX.find(slice)?.let { Digits.parseNumber(it.groupValues[1]) }
            if (min == null && max == null) return@mapIndexedNotNull null
            IrimoDay(
                label = "۲۴ ساعت " + h.groupValues[1],
                condition = DAY_CONDITION.find(slice)?.groupValues?.get(1)?.let(::cleanText),
                minC = min,
                maxC = max,
            )
        }
    }

    private fun cleanText(s: String): String? {
        val t = s.replace("&nbsp;", " ").trim()
        return if (t.isEmpty() || t.all { it == '-' }) null else t
    }
}
