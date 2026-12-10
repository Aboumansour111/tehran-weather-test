package ir.tehranweather.test.ui

/**
 * Pure start-destination rule (unit-tested): a fresh install with no saved station opens the
 * onboarding station picker; an install that already has a saved station opens straight to home.
 */
object StartDestination {
    fun of(savedStationId: String?, hasLegacyData: Boolean = false): Screen =
        if (savedStationId.isNullOrBlank() && !hasLegacyData) Screen.PICK else Screen.HOME

    /**
     * Upgrades from <= 0.5.0 that never changed station have no saved id but do have data
     * (a cached snapshot or saved favorites): they keep the default station instead of the picker.
     */
    fun migratedStationId(savedStationId: String?, hasLegacyData: Boolean, defaultId: String): String? =
        savedStationId?.takeIf { it.isNotBlank() } ?: if (hasLegacyData) defaultId else null

    /** Weather is fetched only once a station is known; never for a default station before the user picks. */
    fun shouldLoadWeather(screen: Screen): Boolean = screen != Screen.PICK

    /** System back on the picker is not intercepted, so it leaves the app. */
    fun backReturnsHome(screen: Screen): Boolean = screen != Screen.HOME && screen != Screen.PICK
}
