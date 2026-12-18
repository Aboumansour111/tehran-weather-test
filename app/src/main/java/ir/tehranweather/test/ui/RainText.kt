package ir.tehranweather.test.ui

import ir.tehranweather.test.data.Digits
import ir.tehranweather.test.data.Jalali
import ir.tehranweather.test.data.RainPeriod
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.TimeZone

/** 0.11.0 strings: observed precipitation screens and the grouped drawer. RainTextTest applies the UI wording rules. */
object RainText {
    const val RAIN_6H = "بارش ۶ ساعته"
    const val RAIN_24H = "بارش ۲۴ ساعته"
    const val RECORD = "رکورد بارش امروز"
    const val NOT_REPORTED = "گزارش نشده"
    const val LOADING = "در حال دریافت بارش ایستگاه‌ها…"
    const val ERROR = "دریافت بارش ایستگاه‌ها ممکن نشد."
    const val REFRESH_FAILED = "تازه‌سازی ممکن نشد؛ آخرین بارش ذخیره‌شده نمایش داده می‌شود."
    const val NO_RAIN_TODAY = "امروز بارشی گزارش نشده"
    const val NO_RAIN_TODAY_NOTE = "همهٔ ایستگاه‌هایی که بارش ۲۴ ساعته گزارش کرده‌اند صفر ثبت کرده‌اند."
    const val NO_REPORTS = "گزارش بارش ۲۴ ساعته فعلاً در دسترس نیست."
    const val NOTE_6H = "بارش دیدبانی‌شدهٔ ۶ ساعت منتهی به زمان گزارش · سازمان هواشناسی"
    const val NOTE_24H = "بارش دیدبانی‌شدهٔ ۲۴ ساعت منتهی به زمان گزارش · سازمان هواشناسی"
    const val RECORD_NOTE = "ده ایستگاه پربارش کشور بر پایهٔ بارش دیدبانی‌شدهٔ ۲۴ ساعته · سازمان هواشناسی"
    const val MAX = "بیشینه"
    const val TOTAL = "مجموع"
    const val UNIT = "میلی‌متر"
    const val EXPAND = "باز کردن"
    const val COLLAPSE = "بستن"
    const val NO_PROVINCE_REPORT = "هیچ ایستگاهی گزارش نکرده"

    // Drawer groups
    const val GROUP_STATIONS = "ایستگاه‌ها"
    const val GROUP_MAP_TRIP = "نقشه و سفر"
    const val GROUP_RECORDS = "رکوردها و بارش"
    const val GROUP_SETTINGS = "درباره و تنظیمات"
    const val HOME = "صفحهٔ اصلی"
    const val CURRENT = "صفحهٔ فعلی"

    fun title(period: RainPeriod): String = if (period == RainPeriod.H6) RAIN_6H else RAIN_24H
    fun note(period: RainPeriod): String = if (period == RainPeriod.H6) NOTE_6H else NOTE_24H

    /** "۱۲٫۴ میلی‌متر"; zero is a bare "۰"; null is «گزارش نشده». */
    /** 0.13.0: intensity word under a station's amount (only when it rained); the same words as the city rain list. */
    fun intensity(mm: Double?): String? = mm?.takeIf { !it.isNaN() && it > 0.0 }?.let { ir.tehranweather.test.data.RainIntensity.label(it) }

    fun amount(mm: Double?): String = when {
        mm == null -> NOT_REPORTED
        mm == 0.0 -> Digits.toPersian("0")
        else -> Fmt.decimal1(mm) + " " + UNIT
    }

    /** "بیشینه ۱۲٫۴، مجموع ۴۰ میلی‌متر" (a Persian comma: a middle dot next to digits reads like «۰») or «هیچ ایستگاهی گزارش نکرده». */
    fun provinceSummary(max: Double?, total: Double?): String =
        if (max == null || total == null) NO_PROVINCE_REPORT
        else MAX + " " + Fmt.decimal1(max) + "، " + TOTAL + " " + Fmt.decimal1(total) + " " + UNIT

    fun reported(reported: Int, all: Int): String = Fmt.int(reported) + " از " + Fmt.int(all) + " ایستگاه گزارش داده"

    fun rank(n: Int): String = "رتبهٔ " + Fmt.int(n)

    /** "زمان گزارش: ساعت ۱۹:۰۰" (Tehran time), with the Jalali date in front when not today. */
    fun reportTime(reportAtMillis: Long, nowMillis: Long): String {
        val tz = TimeZone.getTimeZone("Asia/Tehran")
        val day = SimpleDateFormat("yyyy-MM-dd", Locale.US).apply { timeZone = tz }
        val clock = SimpleDateFormat("HH:mm", Locale.US).apply { timeZone = tz }
        val iso = day.format(Date(reportAtMillis))
        val time = Digits.toPersian(clock.format(Date(reportAtMillis)))
        return if (iso == day.format(Date(nowMillis))) "زمان گزارش: ساعت $time"
        else "زمان گزارش: " + Jalali.formatIsoDate(iso) + "، ساعت " + time
    }

    val all: List<String> get() = listOf(
        RAIN_6H, RAIN_24H, RECORD, NOT_REPORTED, LOADING, ERROR, REFRESH_FAILED, NO_RAIN_TODAY, NO_RAIN_TODAY_NOTE, NO_REPORTS,
        NOTE_6H, NOTE_24H, RECORD_NOTE, MAX, TOTAL, UNIT, EXPAND, COLLAPSE, NO_PROVINCE_REPORT,
        GROUP_STATIONS, GROUP_MAP_TRIP, GROUP_RECORDS, GROUP_SETTINGS, HOME, CURRENT,
    )
}
