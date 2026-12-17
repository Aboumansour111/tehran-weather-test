package ir.tehranweather.test.ui

import ir.tehranweather.test.data.IrimoDay

/** 0.12.0: plain text of the organisation's forecast, for «کپی» and «اشتراک‌گذاری» (unit-tested). */
object ShareText {
    const val TITLE = "پیش‌بینی هوا"
    const val COPY = "کپی متن پیش‌بینی"
    const val COPIED = "کپی شد"
    const val SHARE = "اشتراک‌گذاری"

    /** null when the organisation sent no forecast text. */
    fun forecast(stationName: String?, days: List<IrimoDay>): String? {
        val lines = days.mapNotNull { d ->
            val parts = listOfNotNull(
                d.condition?.trim()?.takeIf { it.isNotEmpty() },
                d.minC?.let { "کمینه " + Fmt.temp(it) },
                d.maxC?.let { "بیشینه " + Fmt.temp(it) },
            )
            if (parts.isEmpty()) null else d.label.trim() + ": " + parts.joinToString("، ")
        }
        if (lines.isEmpty()) return null
        val head = TITLE + (stationName?.let { " $it" } ?: "") + " · سازمان هواشناسی"
        return (listOf(head) + lines).joinToString("\n")
    }

    val all: List<String> get() = listOf(TITLE, COPY, COPIED, SHARE)
}
