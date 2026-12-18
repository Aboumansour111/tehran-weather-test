package ir.tehranweather.test.ui

import ir.tehranweather.test.data.RainIntensity

/** 0.13.0 strings of the national colour maps (temperature and 24-hour rain); ObservedFieldTest applies the UI wording rules. */
object MapText {
    const val LAYER_TEMP = "دما"
    const val LAYER_RAIN24 = "بارش ۲۴ ساعته"
    const val TEMP_NOTE = "دمای آخرین گزارش ایستگاه‌های سازمان هواشناسی؛ گزارش‌های ناهمخوان با ایستگاه‌های اطراف کنار گذاشته می‌شوند."
    const val RAIN24_NOTE = "بارش ۲۴ ساعت گذشتهٔ ایستگاه‌های سازمان هواشناسی؛ گزارش‌های ناهمخوان با ایستگاه‌های اطراف کنار گذاشته می‌شوند."
    const val RAIN_LOADING = "در حال دریافت بارش ایستگاه‌ها…"
    const val RAIN_ERROR = "دریافت بارش ایستگاه‌ها ممکن نشد."
    const val NO_RAIN24 = "در ۲۴ ساعت گذشته در هیچ ایستگاهی بارش گزارش نشده است."

    /** Representative values of the legend chips. */
    val TEMP_LEGEND: List<Double> = listOf(-10.0, 0.0, 10.0, 20.0, 30.0)
    /** One value inside each intensity band (ناچیز … سهمگین). */
    val RAIN_LEGEND: List<Double> = listOf(0.5, 3.0, 7.0, 15.0, 35.0, 60.0)

    /** "دمای ۴۱۲ ایستگاه، از −۸° تا ۲۴°". */
    fun tempSummary(n: Int, min: Double?, max: Double?): String =
        "دمای " + Fmt.int(n) + " ایستگاه، از " + ltr(Fmt.temp(min)) + " تا " + ltr(Fmt.temp(max))

    /** Keeps a signed temperature ("−۹°") in one piece inside a right-to-left sentence (screenshot review 0.13.0). */
    private fun ltr(s: String): String = "\u2066" + s + "\u2069"

    /** "بارش در ۵۲ ایستگاه از ۴۳۰ ایستگاه گزارش‌دهنده". */
    fun rainSummary(wet: Int, n: Int): String = "بارش در " + Fmt.int(wet) + " ایستگاه از " + Fmt.int(n) + " ایستگاه گزارش‌دهنده"

    /** "۳ گزارش ناهمخوان کنار گذاشته شد". */
    fun dropped(n: Int): String = Fmt.int(n) + " گزارش ناهمخوان کنار گذاشته شد"

    fun tempLegend(v: Double): String = Fmt.temp(v)
    fun rainLegend(v: Double): String = RainIntensity.label(v)

    val all: List<String> get() = listOf(
        LAYER_TEMP, LAYER_RAIN24, TEMP_NOTE, RAIN24_NOTE, RAIN_LOADING, RAIN_ERROR, NO_RAIN24,
        tempSummary(412, -8.0, 24.0), rainSummary(52, 430), dropped(3),
    ) + TEMP_LEGEND.map { tempLegend(it) } + RAIN_LEGEND.map { rainLegend(it) }
}
