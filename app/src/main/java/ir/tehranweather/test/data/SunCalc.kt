package ir.tehranweather.test.data

import java.util.Calendar
import java.util.Locale
import java.util.TimeZone
import kotlin.math.PI
import kotlin.math.acos
import kotlin.math.cos
import kotlin.math.sin
import kotlin.math.tan

/** Sunrise/sunset computed on the device (NOAA approximation, about ±2 minutes); no network call. */
object SunCalc {
    private val TEHRAN: TimeZone = TimeZone.getTimeZone("Asia/Tehran")

    /** Sunrise and sunset in UTC minutes after midnight of [isoDate], or null in polar day/night. */
    fun utcMinutes(lat: Double, lon: Double, isoDate: String): Pair<Double, Double>? {
        val y = isoDate.substring(0, 4).toInt()
        val m = isoDate.substring(5, 7).toInt()
        val d = isoDate.substring(8, 10).toInt()
        val c = Calendar.getInstance(TimeZone.getTimeZone("UTC")).apply { clear(); set(y, m - 1, d, 12, 0) }
        val n = c.get(Calendar.DAY_OF_YEAR)
        val g = 2 * PI / 365.0 * (n - 1)
        val eqTime = 229.18 * (0.000075 + 0.001868 * cos(g) - 0.032077 * sin(g) - 0.014615 * cos(2 * g) - 0.040849 * sin(2 * g))
        val decl = 0.006918 - 0.399912 * cos(g) + 0.070257 * sin(g) - 0.006758 * cos(2 * g) + 0.000907 * sin(2 * g) -
            0.002697 * cos(3 * g) + 0.00148 * sin(3 * g)
        val latR = Math.toRadians(lat)
        val x = cos(Math.toRadians(90.833)) / (cos(latR) * cos(decl)) - tan(latR) * tan(decl)
        if (x < -1 || x > 1) return null
        val ha = Math.toDegrees(acos(x))
        return (720 - 4 * (lon + ha) - eqTime) to (720 - 4 * (lon - ha) - eqTime)
    }

    /** ("07:03", "16:52") in Tehran time for [isoDate], or null. */
    fun sunTimes(lat: Double, lon: Double, isoDate: String): Pair<String, String>? {
        val (rise, set) = utcMinutes(lat, lon, isoDate) ?: return null
        val offsetMin = offsetMinutes(isoDate)
        return hhmm(rise + offsetMin) to hhmm(set + offsetMin)
    }

    fun isDay(lat: Double, lon: Double, nowMillis: Long): Boolean? {
        val date = MetNo.localDate(nowMillis)
        val (rise, set) = utcMinutes(lat, lon, date) ?: return null
        val c = Calendar.getInstance(TimeZone.getTimeZone("UTC")).apply { timeInMillis = nowMillis }
        val offsetMin = offsetMinutes(date)
        val localNow = ((c.get(Calendar.HOUR_OF_DAY) * 60 + c.get(Calendar.MINUTE) + offsetMin) % 1440 + 1440) % 1440
        return localNow >= rise + offsetMin && localNow < set + offsetMin
    }

    private fun offsetMinutes(isoDate: String): Int {
        val c = Calendar.getInstance(TEHRAN).apply {
            clear(); set(isoDate.substring(0, 4).toInt(), isoDate.substring(5, 7).toInt() - 1, isoDate.substring(8, 10).toInt(), 12, 0)
        }
        return TEHRAN.getOffset(c.timeInMillis) / 60_000
    }

    private fun hhmm(minutes: Double): String {
        val m = ((Math.round(minutes).toInt() % 1440) + 1440) % 1440
        return String.format(Locale.US, "%02d:%02d", m / 60, m % 60)
    }
}
