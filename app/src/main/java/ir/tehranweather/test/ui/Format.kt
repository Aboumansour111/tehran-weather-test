package ir.tehranweather.test.ui

import ir.tehranweather.test.data.Digits
import ir.tehranweather.test.data.ForecastSource
import kotlin.math.roundToInt

/** Every fixed piece of UI text lives here (scanned by tests: no technical or vendor wording). */
object UiText {
    const val APP_NAME = "اُرسی"
    const val APP_TITLE = "اُرسی — هواشناسی ایستگاه‌های ایران"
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
    const val NO_MODEL_FORECAST = "پیش‌بینی مدل اروپا برای این ایستگاه در دسترس نیست."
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
    const val INSTALL_LABEL = "اُرسی: هواشناسی شهرهای کشور"
    const val SNOW = "برف"
    const val MM = "میلی‌متر"
    const val CM = "سانتی‌متر"
    const val MENU = "منو"
    const val COLDEST_NOW = "سردترین ایستگاه کشور در حال حاضر"
    const val WARMEST_NOW = "گرم‌ترین ایستگاه کشور در حال حاضر"
    const val UPDATED_AT = "به‌روزشده: ساعت"
    const val OBSERVED_NOTE = "دمای دیدبانی‌شده · سازمان هواشناسی"
    const val MAP_SOURCE_NOTE = "دیدبانی ایستگاه‌های سازمان هواشناسی · بارش: ۶ ساعت گذشته"
    const val RELOAD = "بازنشانی"
    const val EXTREMES_LOADING = "در حال بررسی دمای ایستگاه‌های کشور…"
    const val EXTREMES_ERROR = "دریافت دمای ایستگاه‌ها ممکن نشد. اتصال اینترنت را بررسی کنید."
    const val EXTREMES_REFRESH_FAILED = "به‌روزرسانی ممکن نشد؛ آخرین نتیجهٔ ذخیره‌شده نمایش داده می‌شود."
    const val STATION_WORD = "ایستگاه"
    const val DETAILS = "جزئیات بیشتر"
    const val MAP = "نقشهٔ هوای کشور"
    const val LAYER_CLOUD = "ابر"
    const val LAYER_PRECIP = "بارش"
    const val LAYER_THUNDER = "رعدوبرق"
    const val CLOUDS = "ابرناکی"
    const val CLOUD_LOW = "ابر پایین"
    const val CLOUD_MID = "ابر میانی"
    const val CLOUD_HIGH = "ابر بالا"
    const val THUNDER_RISK = "خطر رعدوبرق"
    const val UV = "شاخص فرابنفش"
    const val UV_CLEAR_SKY = "در آسمان صاف"
    const val UV_MAX = "بیشینهٔ امروز"
    const val DEW_POINT = "نقطهٔ شبنم"
    const val PRESSURE = "فشار هوا"
    const val GUSTS = "تندباد"
    const val FREEZING_LEVEL = "ارتفاع یخبندان"
    const val SUNSHINE = "ساعات آفتابی امروز"
    const val EVAPORATION = "تبخیر و تعرق امروز"
    const val SOIL_TEMP = "دمای سطح خاک"
    const val SOIL_MOISTURE = "رطوبت خاک"
    const val AIR_QUALITY = "کیفیت هوا"
    const val AQI = "شاخص کیفیت هوا"
    const val PM25 = "ذرات معلق ۲٫۵"
    const val PM10 = "ذرات معلق ۱۰"
    const val OZONE = "ازن"
    const val NO2 = "دی‌اکسید نیتروژن"
    const val SO2 = "دی‌اکسید گوگرد"
    const val CO = "مونوکسید کربن"
    const val AIR_NO_DATA = "داده کیفیت هوا در دسترس نیست"
    const val AIR_REASON = "علت"
    const val AIR_REASON_SLOW = "پاسخ سامانهٔ پایش به‌موقع نرسید"
    const val AIR_REASON_DOWN = "سامانهٔ پایش کیفیت هوا پاسخ نداد"
    const val AIR_REASON_NO_STATION = "ایستگاه پایش نزدیکی پیدا نشد"
    const val AIR_REASON_NETWORK = "اتصال برقرار نشد"

    /** 0.10.1: the raw technical reason (e.g. "map: timeout · city: HTTP 403") as plain Persian, without codes. */
    fun airReason(raw: String): String {
        val r = raw.lowercase()
        return when {
            "timeout" in r -> AIR_REASON_SLOW
            "http" in r -> AIR_REASON_DOWN
            "match" in r || "no city" in r -> AIR_REASON_NO_STATION
            else -> AIR_REASON_NETWORK
        }
    }
    const val AIR_DOMINANT = "آلایندهٔ اصلی"
    const val AIR_SUB_INDEX = "شاخص هر آلاینده"
    const val AIR_MEASURED_AT = "زمان سنجش"
    const val AIR_MEASURED_NOTE = "سنجش ایستگاه‌های پایش کیفیت هوا (شاخص لحظه‌ای)"
    const val NEXT_24H = "۲۴ ساعت آینده"
    const val DETAILS_LOADING = "در حال دریافت جزئیات…"
    const val DETAILS_ERROR = "دریافت جزئیات ممکن نشد. اتصال اینترنت را بررسی کنید."
    const val NO_COORDS = "برای این ایستگاه مختصات ثبت نشده است."
    const val MODEL_NOTE = "مقادیر تخمینی مدل برای محل ایستگاه"
    const val MAP_HINT = "با دو انگشت بزرگ و جابه‌جا کنید یا دوبار بزنید؛ روی هر نقطه بزنید تا ایستگاه باز شود."
    const val RESET_ZOOM = "اندازهٔ اول"
    const val NO_CLOUD = "صاف"
    const val LEVEL_LOW = "کم"
    const val LEVEL_MID = "متوسط"
    const val LEVEL_HIGH = "زیاد"
    const val CLOUD_FULL = "ابری"
    const val NO_PRECIP = "بدون بارش"
    const val NO_THUNDER = "ناچیز"
    const val AQI_SHORT = "شاخص آلودگی هوا"

    val all: List<String> get() = listOf(
        APP_NAME, APP_TITLE, PICK_STATION, SOURCE_IRIMO, SOURCE_MODEL, COMPARE, HOURLY, FORECAST, FEELS_LIKE, HUMIDITY, WIND, VISIBILITY, SUN,
        RAIN, MAX, MIN, UPDATED, ESTIMATE, OFFLINE, LOADING, NO_DATA, RETRY, NO_IRIMO_FORECAST, NO_MODEL_FORECAST,
        STATIONS, SEARCH_HINT, FAVORITES, NOT_FOUND, ABOUT, TODAY, NOW, CHANCE, PRECIP, HOURLY_PRECIP, HOURLY_PROB, NO_RAIN_48H, INSTALL_LABEL, SNOW, MM, CM,
        MENU, COLDEST_NOW, WARMEST_NOW, UPDATED_AT, OBSERVED_NOTE, MAP_SOURCE_NOTE, RELOAD, EXTREMES_LOADING, EXTREMES_ERROR,
        EXTREMES_REFRESH_FAILED, STATION_WORD,
        DETAILS, MAP, LAYER_CLOUD, LAYER_PRECIP, LAYER_THUNDER, CLOUDS, CLOUD_LOW, CLOUD_MID, CLOUD_HIGH, THUNDER_RISK, UV, UV_CLEAR_SKY, UV_MAX,
        DEW_POINT, PRESSURE, GUSTS, FREEZING_LEVEL, SUNSHINE, EVAPORATION, SOIL_TEMP, SOIL_MOISTURE, AIR_QUALITY, AQI, PM25,
        PM10, OZONE, NO2, SO2, CO, NEXT_24H, DETAILS_LOADING, DETAILS_ERROR, NO_COORDS, MODEL_NOTE, MAP_HINT, RESET_ZOOM, NO_CLOUD,
        LEVEL_LOW, LEVEL_MID, LEVEL_HIGH, CLOUD_FULL, NO_PRECIP, NO_THUNDER,
        AQI_SHORT,
        AIR_NO_DATA, AIR_REASON, AIR_REASON_SLOW, AIR_REASON_DOWN, AIR_REASON_NO_STATION, AIR_REASON_NETWORK, AIR_DOMINANT, AIR_SUB_INDEX, AIR_MEASURED_AT, AIR_MEASURED_NOTE,
    )

    /** Persian name of a pollutant code from the air-quality data. */
    fun pollutant(code: String): String = when (code) {
        "PM25" -> PM25
        "PM10" -> PM10
        "O3" -> OZONE
        "NO2" -> NO2
        "SO2" -> SO2
        "CO" -> CO
        else -> code
    }

    /** Where the air-quality number comes from: the city's own value or a labelled station mean. */
    fun airBasis(a: ir.tehranweather.test.data.AirQuality): String = when (a.basis) {
        ir.tehranweather.test.data.AirBasis.CITY -> "شاخص شهر " + a.placeFa.orEmpty()
        ir.tehranweather.test.data.AirBasis.NEARBY_STATIONS ->
            "میانگین " + Fmt.int(a.stationCount) + " ایستگاه سنجش نزدیک" + (a.radiusKm?.let { " (تا " + Fmt.int(it) + " کیلومتر)" } ?: "")
        ir.tehranweather.test.data.AirBasis.PROVINCE_STATIONS ->
            "میانگین نزدیک‌ترین ایستگاه‌های سنجش استان " + a.placeFa.orEmpty() + (a.radiusKm?.let { " (تا " + Fmt.int(it) + " کیلومتر)" } ?: "")
    }

    /** "1405/09/22 14:00" -> "۲۲ آذر، ساعت ۱۴:۰۰"; null when not in that form. */
    fun airTime(observedAt: String?): String? {
        val m = Regex("""(\d{4})/(\d{2})/(\d{2}) (\d{2}):(\d{2})""").matchEntire(observedAt ?: return null) ?: return null
        val (_, mo, d, h, mi) = m.destructured
        val month = ir.tehranweather.test.data.Jalali.monthName(mo.toInt())
        return Fmt.int(d.toInt()) + " " + month + "، ساعت " + Digits.toPersian("$h:$mi")
    }

    /** Legend names for levels 0..3 of a map layer. */
    fun levels(layer: ir.tehranweather.test.data.MapLayer): List<String> = when (layer) {
        ir.tehranweather.test.data.MapLayer.CLOUD -> listOf(NO_CLOUD, LEVEL_LOW, LEVEL_MID, CLOUD_FULL)
        ir.tehranweather.test.data.MapLayer.PRECIP -> listOf(NO_PRECIP, LEVEL_LOW, LEVEL_MID, LEVEL_HIGH)
        ir.tehranweather.test.data.MapLayer.THUNDER -> listOf(NO_THUNDER, LEVEL_LOW, LEVEL_MID, LEVEL_HIGH)
        // 0.13.0: the colour maps draw their own value legend (MapText)
        ir.tehranweather.test.data.MapLayer.TEMP, ir.tehranweather.test.data.MapLayer.RAIN24 -> emptyList()
    }

    /** "بارش در ۱۲ ایستگاه از ۵۸۰ ایستگاه". */
    fun activeOn(layer: ir.tehranweather.test.data.MapLayer, active: Int, total: Int): String {
        val what = when (layer) {
            ir.tehranweather.test.data.MapLayer.CLOUD -> "ابر"
            ir.tehranweather.test.data.MapLayer.PRECIP -> "بارش"
            ir.tehranweather.test.data.MapLayer.THUNDER -> "خطر رعدوبرق"
            ir.tehranweather.test.data.MapLayer.TEMP -> "دما"
            ir.tehranweather.test.data.MapLayer.RAIN24 -> "بارش ۲۴ ساعته"
        }
        return what + " در " + Fmt.int(active) + " " + STATION_WORD + " از " + Fmt.int(total) + " " + STATION_WORD
    }

    /** "۲۰۰ از ۵۸۰ ایستگاه" (progress). */
    fun progress(done: Int, total: Int): String = Fmt.int(done) + " از " + Fmt.int(total) + " " + STATION_WORD

    /** "۴۸۰ ایستگاه از ۵۸۰ ایستگاه گزارش داده‌اند" (not every station has a recent report). */
    fun checked(checked: Int, total: Int): String =
        Fmt.int(checked) + " " + STATION_WORD + " از " + Fmt.int(total) + " " + STATION_WORD + " گزارش داده‌اند"
}

object Fmt {
    private const val LRM = "\u200E"

    fun int(v: Int): String = if (v < 0) LRM + "−" + Digits.toPersian((-v).toString()) else Digits.toPersian(v.toString())

    fun temp(v: Double?): String = if (v == null) "–" else int(v.roundToInt()) + "°"

    fun tempBare(v: Double?): String = if (v == null) "–" else int(v.roundToInt())

    fun percent(v: Int?): String = if (v == null) "–" else Digits.toPersian(v.toString()) + "٪"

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

    fun hpa(v: Double?): String = if (v == null) "–" else Digits.toPersian(v.roundToInt().toString()) + " هکتوپاسکال"

    fun meters(v: Double?): String = if (v == null) "–" else Digits.toPersian(v.roundToInt().toString()) + " متر"

    /** Sunshine seconds → "۹ ساعت و ۵ دقیقه". */
    fun duration(seconds: Double?): String {
        if (seconds == null || seconds.isNaN() || seconds < 0) return "–"
        val m = (seconds / 60).roundToInt()
        val h = m / 60
        val r = m % 60
        return when {
            h == 0 -> Digits.toPersian(r.toString()) + " دقیقه"
            r == 0 -> Digits.toPersian(h.toString()) + " ساعت"
            else -> Digits.toPersian(h.toString()) + " ساعت و " + Digits.toPersian(r.toString()) + " دقیقه"
        }
    }

    fun uv(v: Double?): String = if (v == null) "–" else decimal1(v)

    fun hour(h: Int): String = Digits.toPersian(String.format(java.util.Locale.US, "%02d", h))

    /** Per-hour rain line: the probability when a source gives one, else the amount when it rains, else empty (never "0%"). */
    fun hourRainLabel(probability: Int?, mm: Double?): String = when {
        probability != null -> percent(probability)
        mm != null && mm >= 0.05 -> decimal1(mm)
        else -> ""
    }

    /** Label for a local ISO time "2026-12-10T13:30": "۱۳" on the hour, "۱۳:۳۰" otherwise (model steps fall on :30 in Tehran). */
    fun hourOf(isoLocal: String): String {
        val hm = isoLocal.substringAfter('T', "").take(5)
        if (hm.length < 5) return "–"
        return Digits.toPersian(if (hm.endsWith(":00")) hm.take(2) else hm)
    }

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
