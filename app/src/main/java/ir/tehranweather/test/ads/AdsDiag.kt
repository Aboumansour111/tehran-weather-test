package ir.tehranweather.test.ads

/**
 * 0.14.0: the last few ad events (init per network, request, no-fill, show error), shown only in debug builds
 * at the bottom of About so the owner can read why a banner did not appear on a real phone. Never in release.
 */
object AdsDiag {
    private const val KEEP = 8
    @Volatile var lines: List<String> = emptyList()
        private set

    fun log(event: String) {
        val t = java.text.SimpleDateFormat("HH:mm:ss", java.util.Locale.US).format(java.util.Date())
        synchronized(this) { lines = (lines + "$t $event").takeLast(KEEP) }
    }

    fun summary(): String =
        "ads (debug only): enabled=" + AdsConfig.ENABLED + "\n" + lines.ifEmpty { listOf("no ad event yet; open the home screen and scroll to the end") }.joinToString("\n")
}
