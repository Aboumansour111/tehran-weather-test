package ir.tehranweather.test.data

import java.util.Calendar
import java.util.GregorianCalendar

/** Gregorian -> Shamsi (Jalali) conversion. */
object Jalali {
    private val MONTHS = listOf(
        "فروردین", "اردیبهشت", "خرداد", "تیر", "مرداد", "شهریور",
        "مهر", "آبان", "آذر", "دی", "بهمن", "اسفند",
    )
    private val WEEKDAYS = mapOf(
        Calendar.SATURDAY to "شنبه", Calendar.SUNDAY to "یکشنبه", Calendar.MONDAY to "دوشنبه",
        Calendar.TUESDAY to "سه‌شنبه", Calendar.WEDNESDAY to "چهارشنبه", Calendar.THURSDAY to "پنجشنبه",
        Calendar.FRIDAY to "جمعه",
    )

    /** 1 -> "فروردین" … 12 -> "اسفند"; empty for anything else. */
    fun monthName(jm: Int): String = MONTHS.getOrElse(jm - 1) { "" }

    fun fromGregorian(gy: Int, gm: Int, gd: Int): Triple<Int, Int, Int> {
        val gdm = intArrayOf(0, 31, 59, 90, 120, 151, 181, 212, 243, 273, 304, 334)
        val gy2 = if (gm > 2) gy + 1 else gy
        var days = 355666 + 365 * gy + (gy2 + 3) / 4 - (gy2 + 99) / 100 + (gy2 + 399) / 400 + gd + gdm[gm - 1]
        var jy = -1595 + 33 * (days / 12053)
        days %= 12053
        jy += 4 * (days / 1461)
        days %= 1461
        if (days > 365) {
            jy += (days - 1) / 365
            days = (days - 1) % 365
        }
        val jm = if (days < 186) 1 + days / 31 else 7 + (days - 186) / 30
        val jd = 1 + if (days < 186) days % 31 else (days - 186) % 30
        return Triple(jy, jm, jd)
    }

    /** "2026-12-10" -> "پنجشنبه ۱۹ آذر". Returns the input unchanged if it is not an ISO date. */
    fun formatIsoDate(iso: String): String {
        val parts = iso.split("-").mapNotNull { it.toIntOrNull() }
        if (parts.size != 3) return iso
        val (y, m, d) = parts
        val (_, jm, jd) = fromGregorian(y, m, d)
        val weekday = WEEKDAYS[GregorianCalendar(y, m - 1, d).get(Calendar.DAY_OF_WEEK)].orEmpty()
        return "$weekday ${Digits.toPersian(jd.toString())} ${MONTHS[jm - 1]}"
    }

    /** "2026-12-10" -> "پنجشنبه ۱۹ آذر ۱۴۰۵". */
    fun formatIsoDateWithYear(iso: String): String {
        val parts = iso.split("-").mapNotNull { it.toIntOrNull() }
        if (parts.size != 3) return iso
        val (jy, _, _) = fromGregorian(parts[0], parts[1], parts[2])
        return formatIsoDate(iso) + " " + Digits.toPersian(jy.toString())
    }
}
