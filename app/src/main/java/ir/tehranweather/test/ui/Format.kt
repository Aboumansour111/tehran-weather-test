package ir.tehranweather.test.ui

import ir.tehranweather.test.data.Digits
import ir.tehranweather.test.data.ForecastSource
import kotlin.math.roundToInt

/** Every fixed piece of UI text lives here (scanned by tests: no technical or vendor wording). */
object UiText {
    const val APP_NAME = "هواشناسی ایران"
    val SOURCE_IRIMO = ForecastSource.IRIMO.label
    val SOURCE_MODEL = ForecastSource.MODEL.label
    const val COMPARE = "مقایسه"
    const val HOURLY = "۴۸ ساعت آینده"
    const val FORECAST = "پیش‌بینی روزهای آینده"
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
    const val GREET_MORNING = "صبح بخیر"
    const val GREET_NOON = "ظهر بخیر"
    const val GREET_EVENING = "عصر بخیر"
    const val GREET_NIGHT = "شب بخیر"
    const val NOW_WEATHER = "هوای الان"
    const val DETAILS = "جزئیات"
    const val HOME = "خانه"
    const val SEARCH_HINT = "جستجوی ایستگاه، شهر یا استان…"
    const val FAVORITES = "علاقه‌مندی‌ها"
    const val NOT_FOUND = "ایستگاهی پیدا نشد."
    const val ABOUT = "درباره"
    const val TODAY = "امروز"
    const val NOW = "اکنون"
    const val CHANCE = "احتمال بارش"
    const val HOUR = "ساعت"
    const val FEELS_COLDER = "سردتر از دمای واقعی"
    const val FEELS_WARMER = "گرم‌تر از دمای واقعی"
    const val FEELS_SAME = "هم‌اندازهٔ دمای واقعی"
    const val SUNRISE = "طلوع"
    const val SUNSET = "غروب"

    val all: List<String> get() = listOf(
        APP_NAME, GREET_MORNING, GREET_NOON, GREET_EVENING, GREET_NIGHT, NOW_WEATHER, DETAILS, HOME, SOURCE_IRIMO, SOURCE_MODEL, COMPARE, HOURLY, FORECAST, FEELS_LIKE, HUMIDITY, WIND, VISIBILITY, SUN,
        RAIN, MAX, MIN, UPDATED, ESTIMATE, OFFLINE, LOADING, NO_DATA, RETRY, NO_IRIMO_FORECAST, NO_MODEL_FORECAST,
        STATIONS, SEARCH_HINT, FAVORITES, NOT_FOUND, ABOUT, TODAY, NOW, CHANCE, HOUR, FEELS_COLDER, FEELS_WARMER,
        FEELS_SAME, SUNRISE, SUNSET,
    )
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

    fun hour(h: Int): String = Digits.toPersian(String.format(java.util.Locale.US, "%02d", h))

    fun clock(hhmm: String?): String = if (hhmm.isNullOrBlank()) "–" else Digits.toPersian(hhmm.take(5))

    /** 16 Persian compass points for a direction the wind blows FROM. */
    fun windDir(deg: Int?): String {
        if (deg == null || deg < 0) return ""
        val names = listOf("شمال", "شمال‌شرق", "شرق", "جنوب‌شرق", "جنوب", "جنوب‌غرب", "غرب", "شمال‌غرب")
        return "از " + names[((deg % 360) / 45.0).roundToInt() % 8]
    }
}
