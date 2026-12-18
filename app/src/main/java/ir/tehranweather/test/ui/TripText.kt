package ir.tehranweather.test.ui

/** 0.10.0 strings: «موقعیت من» and trip mode. Kept apart from [UiText]; TripTextTest applies the same wording rules. */
object TripText {
    const val MY_LOCATION = "موقعیت من"
    const val LOCATING = "در حال یافتن موقعیت…"
    const val LOCATION_DENIED = "اجازهٔ موقعیت داده نشد؛ ایستگاه را از فهرست انتخاب کنید."
    const val LOCATION_OFF = "موقعیت‌یاب گوشی خاموش است؛ روشنش کنید یا ایستگاه را از فهرست انتخاب کنید."
    const val LOCATION_TIMEOUT = "موقعیت پیدا نشد؛ دوباره «موقعیت من» را بزنید یا ایستگاه را از فهرست انتخاب کنید."
    const val NO_NEARBY = "ایستگاهی با مختصات پیدا نشد."

    const val TRIP = "سفر جاده‌ای"
    const val ORIGIN = "مبدأ"
    const val DESTINATION = "مقصد"
    const val CURRENT_LOCATION = "موقعیت فعلی"
    const val CHOOSE = "انتخاب کنید"
    const val SWAP = "جابه‌جایی مبدأ و مقصد"
    const val PLAN = "بررسی هوای مسیر"
    const val PLANNING = "در حال مسیریابی و دریافت پیش‌بینی…"
    fun progress(done: Int, total: Int): String = "دریافت پیش‌بینی ایستگاه‌ها: " + Fmt.int(done) + " از " + Fmt.int(total)
    const val SAME_PLACE = "مبدأ و مقصد یکی است."
    const val ESTIMATED = "تخمینی"
    const val ESTIMATED_NOTE = "مسیر جاده‌ای در دسترس نبود؛ فاصله و زمان تخمینی است (فاصلهٔ مستقیم × ۱٫۳ با میانگین ۸۰ کیلومتر بر ساعت)."
    const val DISTANCE = "مسافت"
    const val DURATION = "زمان رانندگی"
    const val WINDOW = "بازهٔ پیش‌بینی"
    const val STATIONS_ON_ROUTE = "ایستگاه‌های مسیر"
    const val NO_STATIONS = "در فاصلهٔ ۲۵ کیلومتری مسیر ایستگاهی نیست."
    const val NOW = "اکنون"
    const val AT_ARRIVAL = "هنگام رسیدن"
    const val NO_FORECAST = "پیش‌بینی برای این زمان در دسترس نیست"
    const val HAZARDS = "هشدارهای مسیر"
    const val NO_HAZARDS = "در بازهٔ سفر هشدار جوی مهمی پیش‌بینی نشده است."
    const val VIEW_MAP = "نقشه"
    const val VIEW_LIST = "فهرست"
    const val FROM_ORIGIN = "از مبدأ"
    const val OFF_ROUTE = "تا جاده"
    const val OBSERVED = "دیدبانی"
    const val CLOSE = "بستن"
    const val ERROR = "پاسخی برای مسیر نرسید؛ کمی بعد «تلاش دوباره» را بزنید."
    const val ERROR_OFFLINE = "اینترنت وصل نیست؛ پس از اتصال «تلاش دوباره» را بزنید."
    const val RETRY = "تلاش دوباره"
    const val EDIT = "تغییر"
    const val RECENT = "انتخاب‌های اخیر"
    const val NO_MATCH = "چیزی پیدا نشد؛ نام شهر را کوتاه‌تر بنویسید."
    const val PICK_BOTH = "مبدأ و مقصد را انتخاب کنید تا هوای مسیر بررسی شود."
    const val SHOW_LEGEND = "راهنمای نقشه"
    const val HIDE_LEGEND = "بستن راهنما"
    const val PICK_HINT = "جستجوی شهر یا ایستگاه…"
    const val NEED_LOCATION = "برای «موقعیت فعلی» اجازهٔ موقعیت لازم است."
    const val DEPART_NOW = "حرکت: اکنون"
    const val WARNINGS = "هشدارهای هواشناسی"
    const val LEGEND_ROUTE = "مسیر"
    const val LEGEND_HAZARD = "خطر هنگام رسیدن"
    const val LEGEND_ESTIMATED = "مسیر تخمینی"
    const val LEGEND_GROUP = "چند ایستگاه (بزنید تا باز شود)"

    // 0.14.0: weather now at the origin
    const val ORIGIN_NOW = "هوای مبدأ، الان"
    const val ORIGIN_FORECAST = "برآورد؛ اندازه‌گیری تازه‌ای نرسید"
    fun measuredAt(hhmm: String): String = "اندازه‌گیری‌شده ساعت " + Fmt.clock(hhmm)

    /** «هوای مبدأ، الان: ۱۲° صاف · اندازه‌گیری‌شده ساعت ۰۶:۳۰» (or «… · برآورد؛ …» when it is the forecast). */
    fun originLine(tempText: String, condition: String?, measuredHhmm: String?): String =
        ORIGIN_NOW + ": " + tempText + (condition?.let { " $it" } ?: "") + " · " +
            (measuredHhmm?.let { measuredAt(it) } ?: ORIGIN_FORECAST)

    /** Legally required tile attribution; shown on the map itself, never translated. */
    const val OSM_ATTRIBUTION = "© OpenStreetMap contributors"

    fun nearest(name: String, km: Double): String =
        "نزدیک‌ترین ایستگاه: " + name + " (" + Fmt.int(Math.round(km).toInt()) + " کیلومتر)"

    fun km(v: Double): String = Fmt.int(Math.round(v).toInt()) + " کیلومتر"

    fun hours(h: Double): String {
        val total = Math.round(h * 60).toInt()
        val hh = total / 60
        val mm = total % 60
        return when {
            hh == 0 -> Fmt.int(mm) + " دقیقه"
            mm == 0 -> Fmt.int(hh) + " ساعت"
            else -> Fmt.int(hh) + " ساعت و " + Fmt.int(mm) + " دقیقه"
        }
    }

    fun windowHours(h: Int): String = Fmt.int(h) + " ساعت آینده"

    val all: List<String> get() = listOf(
        MY_LOCATION, LOCATING, LOCATION_DENIED, LOCATION_OFF, LOCATION_TIMEOUT, NO_NEARBY, TRIP, ORIGIN, DESTINATION,
        CURRENT_LOCATION, CHOOSE, SWAP, PLAN, PLANNING, SAME_PLACE, ESTIMATED, ESTIMATED_NOTE, DISTANCE, DURATION, WINDOW,
        STATIONS_ON_ROUTE, NO_STATIONS, NOW, AT_ARRIVAL, NO_FORECAST, HAZARDS, NO_HAZARDS, VIEW_MAP, VIEW_LIST,
        FROM_ORIGIN, OFF_ROUTE, OBSERVED, CLOSE, ERROR, PICK_HINT, NEED_LOCATION, DEPART_NOW, WARNINGS,
        LEGEND_ROUTE, LEGEND_HAZARD, LEGEND_ESTIMATED, LEGEND_GROUP,
        ORIGIN_NOW, ORIGIN_FORECAST, measuredAt("06:30"), originLine("۱۲°", "صاف", "06:30"), originLine("۱۲°", null, null),
        ERROR_OFFLINE, RETRY, EDIT, RECENT, NO_MATCH, PICK_BOTH, SHOW_LEGEND, HIDE_LEGEND, progress(3, 11),
        TripSummary.SAFE, TripSummary.SAFE_NOTE, TripSummary.UNKNOWN, TripSummary.UNKNOWN_NOTE, TripSummary.NO_STATIONS_TITLE,
    )
}
