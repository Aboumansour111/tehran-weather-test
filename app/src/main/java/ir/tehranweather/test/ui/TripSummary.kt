package ir.tehranweather.test.ui

import ir.tehranweather.test.data.TripHazard
import ir.tehranweather.test.data.TripPlan
import ir.tehranweather.test.data.TripRoute
import ir.tehranweather.test.data.TripStop

/**
 * 0.12.0: the one-line verdict shown above a trip result («مسیر از نظر هوا امن است» / «برف از قدس تا نطنز»)
 * and the compact per-hazard lines under it (a count and a stretch instead of every station name).
 * Pure logic, unit-tested in TripSummaryTest.
 */
object TripSummary {
    enum class Level { SAFE, CAUTION, DANGER, UNKNOWN }

    data class Line(val hazard: TripHazard, val text: String)

    data class Verdict(val level: Level, val title: String, val lines: List<Line>)

    /** Most serious first; snow, ice, fog and thunder close or slow roads, rain and wind call for care. */
    val ORDER = listOf(TripHazard.SNOW, TripHazard.FREEZING, TripHazard.FOG, TripHazard.THUNDER, TripHazard.HEAVY_RAIN, TripHazard.WIND)
    private val DANGER = setOf(TripHazard.SNOW, TripHazard.FREEZING, TripHazard.FOG, TripHazard.THUNDER)

    const val SAFE = "مسیر از نظر هوا امن است"
    const val SAFE_NOTE = "در بازهٔ سفر هشدار جوی مهمی پیش‌بینی نشده است."
    const val UNKNOWN = "پیش‌بینی مسیر در دسترس نیست"
    const val UNKNOWN_NOTE = "برای ایستگاه‌های این مسیر پیش‌بینی دریافت نشد؛ کمی بعد دوباره بررسی کنید."
    const val NO_STATIONS_TITLE = "ایستگاهی کنار این مسیر نیست"

    /** «برف در نطنز» for one station, «برف از قدس تا نطنز» for a stretch (stops are ordered from the origin). */
    fun stretch(h: TripHazard, stops: List<TripStop>): String {
        val hit = stops.filter { h in it.hazards }
        if (hit.isEmpty()) return h.label
        val a = hit.first().station.nameFa
        val b = hit.last().station.nameFa
        return if (hit.size == 1 || a == b) "${h.label} در $a" else "${h.label} از $a تا $b"
    }

    fun verdict(plan: TripPlan): Verdict {
        if (plan.stops.isEmpty()) return Verdict(Level.UNKNOWN, NO_STATIONS_TITLE, emptyList())
        val hz = ORDER.filter { h -> plan.stops.any { h in it.hazards } }
        if (hz.isEmpty()) {
            return if (plan.stops.none { it.hasForecast }) Verdict(Level.UNKNOWN, UNKNOWN, emptyList())
            else Verdict(Level.SAFE, SAFE, emptyList())
        }
        val level = if (hz.any { it in DANGER }) Level.DANGER else Level.CAUTION
        val lines = hz.map { h ->
            val n = plan.stops.count { h in it.hazards }
            Line(h, stretch(h, plan.stops) + if (n > 2) " (" + Fmt.int(n) + " ایستگاه)" else "")
        }
        return Verdict(level, stretch(hz.first(), plan.stops), lines)
    }

    /** «۴۸۵ کیلومتر · ۵ ساعت و ۳۳ دقیقه رانندگی», with «حدود» when the route is a straight-line estimate. */
    fun distanceLine(route: TripRoute): String {
        val km = Fmt.int(Math.round(route.distanceKm).toInt()) + " کیلومتر"
        val h = run {
            val total = Math.round(route.durationH * 60).toInt()
            val hh = total / 60
            val mm = total % 60
            when {
                hh == 0 -> Fmt.int(mm) + " دقیقه"
                mm == 0 -> Fmt.int(hh) + " ساعت"
                else -> Fmt.int(hh) + " ساعت و " + Fmt.int(mm) + " دقیقه"
            }
        }
        return (if (route.estimated) "حدود " else "") + km + " · " + h + " رانندگی"
    }
}
