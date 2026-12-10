package ir.tehranweather.test.ui

import ir.tehranweather.test.data.Digits
import ir.tehranweather.test.data.ForecastSource
import kotlin.math.roundToInt

/** Every fixed piece of UI text lives here (scanned by tests: no technical or vendor wording). */
object UiText {
    const val APP_NAME = "اُرُسی"
    const val APP_TITLE = "اُرُسی — هواشناسی ایستگاه‌های ایران"
    val SOURCE_IRIMO = ForecastSource.IRIMO.label
    val SOURCE_MODEL = ForecastSource.MODEL.label
    const val COMPARE = "مقایسه"
    const val HOURLY = "۴۸ ساعت آینده"
    const val FORECAST = "پیش‌بینی روزانه"
    const val FEELS_LIKE = "دمای محسوس"
    const val HUMIDITY = "رطوبت"
    const val WIND = "باد"
    const val VISIBILITY = "دید افقی"
    const val SUN = "طلوع و غروب"
    const val RAIN = "بارش ۲۴ ساعت"
    const val MAX = "بیشینه"
    const val MIN = "کمینه"
    const val UPDATED = "به‌روزرسانی"
    const val ESTIMATE = "برآورد"
    const val OFFLINE = "آفلاین · آخرین داده ذخیره‌شده"
    const val LOADING = "در حال دریافت…"
    const val NO_DATA = "فعلاً داده‌ای نرسید. صفحه را پایین بکشید تا دوباره تلاش کنیم."
    const val RETRY = "تلاش دوباره"
    const val NO_IRIMO_FORECAST = "پیش‌بینی هواشناسی ایران برای این ایستگاه فعلاً منتشر نشده است."
    const val NO_MODEL_FORECAST = "پیش‌بینی مدل خارجی برای این ایستگاه در دسترس نیست."
    const val STATIONS = "ایستگاه‌ها"
    const val PICK_STATION = "ایستگاه خود را انتخاب کنید"
    const val SEARCH_HINT = "جستجوی ایستگاه، شهر یا استان…"
    const val FAVORITES = "علاقه‌مندی‌ها"
    const val NOT_FOUND = "ایستگاهی پیدا نشد."
    const val ABOUT = "درباره"
    const val TODAY = "امروز"
    const val NOW = "اکنون"
    const val CHANCE = "احتمال بارش"
    const val PRECIP = "بارش"
    const val HOURLY_PRECIP = "بارش ساعتی · میلی‌متر"
    const val HOURLY_PROB = "احتمال بارش ٪"
    const val NO_RAIN_48H = "بارشی در ۴۸ ساعت آینده پیش‌بینی نشده"
    const val INSTALL_LABEL = "اُرُسی: هواشناسی شهرهای کشور"
    const val SNOW = "برف"
    const val MM = "میلی‌متر"
    const val CM = "سانتی‌متر"
    const val MENU = "منو"
    const val COLDEST_NOW = "سردترین ایستگاه کشور در حال حاضر"
    const val WARMEST_NOW = "گرم‌ترین ایستگاه کشور در حال حاضر"
    const val UPDATED_AT = "به‌روزشده: ساعت"
    const val MODEL_ESTIMATE_NOTE = "دمای تخمینی مدل برای محل ایستگاه"
    const val RELOAD = "بازنشانی"
    const val EXTREMES_LOADING = "در حال بررسی دمای ایستگاه‌های کشور…"
    const val EXTREMES_ERROR = "دریافت دمای ایستگاه‌ها ممکن نشد. اتصال اینترنت را بررسی کنید."
    const val EXTREMES_REFRESH_FAILED = "به‌روزرسانی ممکن نشد؛ آخرین نتیجهٔ ذخیره‌شده نمایش داده می‌شود."
    const val STATION_WORD = "ایستگاه"

    val all: List<String> get() = listOf(
        APP_NAME, APP_TITLE, PICK_STATION, SOURCE_IRIMO, SOURCE_MODEL, COMPARE, HOURLY, FORECAST, FEELS_LIKE, HUMIDITY, WIND, VISIBILITY, SUN,
        RAIN, MAX, MIN, UPDATED, ESTIMATE, OFFLINE, LOADING, NO_DATA, RETRY, NO_IRIMO_FORECAST, NO_MODEL_FORECAST,
        STATIONS, SEARCH_HINT, FAVORITES, NOT_FOUND, ABOUT, TODAY, NOW, CHANCE, PRECIP, HOURLY_PRECIP, HOURLY_PROB, NO_RAIN_48H, INSTALL_LABEL, SNOW, MM, CM,
        MENU, COLDEST_NOW, WARMEST_NOW, UPDATED_AT, MODEL_ESTIMATE_NOTE, RELOAD, EXTREMES_LOADING, EXTREMES_ERROR,
        EXTREMES_REFRESH_FAILED, STATION_WORD,
    )

    /** "۲۰۰ از ۵۸۰ ایستگاه" (progress). */
    fun progress(done: Int, total: Int): String = Fmt.int(done) + " از " + Fmt.int(total) + " " + STATION_WORD

    /** "۴۸۰ ایستگاه از ۵۸۰ ایستگاه بررسی شد" (some batches failed). */
    fun checked(checked: Int, total: Int): String =
        Fmt.int(checked) + " " + STATION_WORD + " از " + Fmt.int(total) + " " + STATION_WORD + " بررسی شد"
}

object Fmt {
    private const val LRM = "\u200E"

    fun int(v: Int): String = if (v < 0) LRM + "−" + Digits.toPersian((-v).toString()) else Digits.toPersian(v.toString())

    fun temp(v: Double?): String = if (v == null) "–" else int(v.roundToInt()) + "°"

    fun tempBare(v: Double?): String = if (v == null) "–" else int(v.roundToInt())

    fun percent(v: Int?): String = if (v == null) "–" else "٪" + Digits.toPersian(v.toString())

    fun windKmh(v: Double?): String = if (v == null) "–" else Digits.toPersian(v.roundToInt().toString()) + " کیلومتر بر ساعت"

    fun visibility(m: Double?): String = when {
        m == null -> "–"
        m >= 9999 -> "بیش از ۱۰ کیلومتر"
        m >= 1000 -> Digits.toPersian(((m / 100).roundToInt() / 10.0).let { if (it % 1.0 == 0.0) it.toInt().toString() else it.toString() }) + " کیلومتر"
        else -> Digits.toPersian(m.roundToInt().toString()) + " متر"
    }

    fun mm(v: Double?): String = if (v == null) "–" else Digits.toPersian(
        if (v % 1.0 == 0.0) v.toInt().toString() else ((v * 10).roundToInt() / 10.0).toString(),
    ) + " میلی‌متر"

    /** Persian decimal with one fraction digit at most: 0.3 -> "۰٫۳", 4.0 -> "۴". */
    fun decimal1(v: Double): String {
        val r = (v * 10).roundToInt()
        val whole = Digits.toPersian((r / 10).toString())
        return if (r % 10 == 0) whole else whole + "٫" + Digits.toPersian((r % 10).toString())
    }

    /**
     * Precipitation amount for captions, or null when there is nothing worth showing (null, 0, or < 0.05 mm).
     * Below 10 mm one decimal is kept ("۰٫۳ میلی‌متر", "۲٫۱ میلی‌متر", "۴ میلی‌متر"); from 10 mm it is rounded.
     */
    fun precipAmount(mm: Double?): String? {
        if (mm == null || mm.isNaN() || mm < 0.05) return null
        val n = if (mm >= 10) Digits.toPersian(mm.roundToInt().toString()) else decimal1(mm)
        return n + " " + UiText.MM
    }

    /** Snowfall in cm for captions, or null when below 0.1 cm. */
    fun snowAmount(cm: Double?): String? {
        if (cm == null || cm.isNaN() || cm < 0.1) return null
        return UiText.SNOW + " " + decimal1(cm) + " " + UiText.CM
    }

    fun hour(h: Int): String = Digits.toPersian(String.format(java.util.Locale.US, "%02d", h))

    fun clock(hhmm: String?): String = if (hhmm.isNullOrBlank()) "–" else Digits.toPersian(hhmm.take(5))

    /** 16 Persian compass points for a direction the wind blows FROM. */
    fun windDir(deg: Int?): String {
        if (deg == null || deg < 0) return ""
        val names = listOf("شمال", "شمال‌شرق", "شرق", "جنوب‌شرق", "جنوب", "جنوب‌غرب", "غرب", "شمال‌غرب")
        return "از " + names[((deg % 360) / 45.0).roundToInt() % 8]
    }
}

/** Caption line under each day row: "بارانی · ٪۷۰ · ۴ میلی‌متر". Empty parts are dropped. */
object DayCaption {
    fun build(condition: String?, precipProbability: Int?, precipMm: Double?, snowCm: Double? = null): String? =
        listOfNotNull(
            condition?.trim()?.ifEmpty { null },
            precipProbability?.takeIf { it > 0 }?.let { Fmt.percent(it) },
            Fmt.precipAmount(precipMm),
            Fmt.snowAmount(snowCm),
        ).joinToString(" · ").ifEmpty { null }
}
