package ir.tehranweather.test.data

import android.content.Context

/** Favorites and last viewed station (SharedPreferences). */
class Prefs(context: Context) {
    private val sp = context.getSharedPreferences("weather_prefs", Context.MODE_PRIVATE)

    /** The station the user explicitly chose, or null on a fresh install (onboarding picker). */
    val savedStationId: String?
        get() = sp.getString(KEY_LAST, null)?.takeIf { it.isNotBlank() }

    var lastStationId: String
        get() = sp.getString(KEY_LAST, null) ?: StationParsers.DEFAULT_STATION_ID
        set(v) = sp.edit().putString(KEY_LAST, v).apply()

    /** True when favorites were ever written (an install that predates the onboarding picker). */
    val hasFavoritesKey: Boolean get() = sp.contains(KEY_FAV)

    var favorites: List<String>
        get() = sp.getString(KEY_FAV, null)?.split(',')?.filter { it.isNotBlank() } ?: listOf(StationParsers.DEFAULT_STATION_ID)
        set(v) = sp.edit().putString(KEY_FAV, v.distinct().joinToString(",")).apply()

    /** 0.10.0: the first-launch location prompt was shown once (never asked again automatically). */
    var locationAsked: Boolean
        get() = sp.getBoolean(KEY_LOC_ASKED, false)
        set(v) = sp.edit().putBoolean(KEY_LOC_ASKED, v).apply()

    private companion object {
        const val KEY_LOC_ASKED = "location_asked"
        const val KEY_LAST = "last_station"
        const val KEY_FAV = "favorites"
    }
}
