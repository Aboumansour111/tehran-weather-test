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

    /** 0.12.0: stations picked in the trip screen, newest first (at most [RECENT_MAX]); shown before searching. */
    var recentTrip: List<String>
        get() = sp.getString(KEY_RECENT_TRIP, null)?.split(',')?.filter { it.isNotBlank() } ?: emptyList()
        set(v) = sp.edit().putString(KEY_RECENT_TRIP, v.distinct().take(RECENT_MAX).joinToString(",")).apply()

    /** 0.10.0: the first-launch location prompt was shown once (never asked again automatically). */
    var locationAsked: Boolean
        get() = sp.getBoolean(KEY_LOC_ASKED, false)
        set(v) = sp.edit().putBoolean(KEY_LOC_ASKED, v).apply()

    /** 0.10.0 warning notifications switch; null = never chosen (then on when notifications are allowed). */
    var warningsEnabled: Boolean?
        get() = if (sp.contains(KEY_WARN)) sp.getBoolean(KEY_WARN, true) else null
        set(v) = sp.edit().apply { if (v == null) remove(KEY_WARN) else putBoolean(KEY_WARN, v) }.apply()

    /** The notification permission prompt was shown once (Android 13+). */
    var notifAsked: Boolean
        get() = sp.getBoolean(KEY_NOTIF_ASKED, false)
        set(v) = sp.edit().putBoolean(KEY_NOTIF_ASKED, v).apply()

    /** Dedupe: end of the last notified window of [kind] for [stationId]. */
    fun lastWarnEnd(stationId: String, kind: WarnKind): Long? =
        sp.getLong("warn_${stationId}_${kind.name}", Long.MIN_VALUE).takeIf { it != Long.MIN_VALUE }

    fun setLastWarnEnd(stationId: String, kind: WarnKind, end: Long) =
        sp.edit().putLong("warn_${stationId}_${kind.name}", end).apply()

    private companion object {
        const val KEY_WARN = "warnings_enabled"
        const val KEY_NOTIF_ASKED = "notif_asked"
        const val KEY_LOC_ASKED = "location_asked"
        const val KEY_RECENT_TRIP = "recent_trip"
        const val RECENT_MAX = 5
        const val KEY_LAST = "last_station"
        const val KEY_FAV = "favorites"
    }
}
