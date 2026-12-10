package ir.tehranweather.test.data

import android.content.Context

/** Favorites and last viewed station (SharedPreferences). */
class Prefs(context: Context) {
    private val sp = context.getSharedPreferences("weather_prefs", Context.MODE_PRIVATE)

    var lastStationId: String
        get() = sp.getString(KEY_LAST, null) ?: StationParsers.DEFAULT_STATION_ID
        set(v) = sp.edit().putString(KEY_LAST, v).apply()

    var favorites: List<String>
        get() = sp.getString(KEY_FAV, null)?.split(',')?.filter { it.isNotBlank() } ?: listOf(StationParsers.DEFAULT_STATION_ID)
        set(v) = sp.edit().putString(KEY_FAV, v.distinct().joinToString(",")).apply()

    private companion object {
        const val KEY_LAST = "last_station"
        const val KEY_FAV = "favorites"
    }
}
