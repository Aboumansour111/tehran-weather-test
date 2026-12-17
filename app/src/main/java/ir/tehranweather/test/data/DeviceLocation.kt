package ir.tehranweather.test.data

import android.Manifest
import android.annotation.SuppressLint
import android.content.Context
import android.content.pm.PackageManager
import android.location.Location
import android.location.LocationListener
import android.location.LocationManager
import android.os.Build
import android.os.Bundle
import android.os.Looper
import androidx.core.content.ContextCompat
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeoutOrNull

/**
 * One-shot device position with the platform LocationManager only (no Google Play Services, so it works on
 * Huawei and other phones without GMS). Foreground only: nothing runs after the answer, no background location.
 */
object DeviceLocation {
    /** A last-known fix younger than this is good enough to pick the nearest station. */
    const val FRESH_MS = 15L * 60 * 1000
    const val TIMEOUT_MS = 20_000L
    const val STALE_OK_MS = 6L * 3600 * 1000

    sealed class Result {
        data class Found(val point: LatLon) : Result()
        object NoPermission : Result()
        object Disabled : Result()
        object Timeout : Result()
    }

    val PERMISSIONS = arrayOf(Manifest.permission.ACCESS_FINE_LOCATION, Manifest.permission.ACCESS_COARSE_LOCATION)

    fun hasPermission(ctx: Context): Boolean = PERMISSIONS.any {
        ContextCompat.checkSelfPermission(ctx, it) == PackageManager.PERMISSION_GRANTED
    }

    /** Pure choice between candidate fixes (unit-tested through [pickFresh]). */
    fun pickFresh(fixes: List<Triple<Double, Double, Long>>, nowMillis: Long): LatLon? =
        fixes.filter { nowMillis - it.third in 0..FRESH_MS }.maxByOrNull { it.third }?.let { LatLon(it.first, it.second) }

    @SuppressLint("MissingPermission")
    suspend fun current(ctx: Context): Result {
        if (!hasPermission(ctx)) return Result.NoPermission
        val lm = ctx.getSystemService(Context.LOCATION_SERVICE) as? LocationManager ?: return Result.Disabled
        val providers = listOf(LocationManager.GPS_PROVIDER, LocationManager.NETWORK_PROVIDER)
            .filter { runCatching { lm.isProviderEnabled(it) }.getOrDefault(false) }
        if (providers.isEmpty()) return Result.Disabled
        val now = System.currentTimeMillis()
        val last = (providers + LocationManager.PASSIVE_PROVIDER).mapNotNull { p ->
            runCatching { lm.getLastKnownLocation(p) }.getOrNull()?.let { Triple(it.latitude, it.longitude, it.time) }
        }
        pickFresh(last, now)?.let { return Result.Found(it) }
        val got = CompletableDeferred<Location>()
        val listener = object : LocationListener {
            override fun onLocationChanged(location: Location) { got.complete(location) }
            // Implemented explicitly: on API < 30 these are abstract and the framework calls them.
            @Deprecated("Deprecated in Java")
            override fun onStatusChanged(provider: String?, status: Int, extras: Bundle?) {}
            override fun onProviderEnabled(provider: String) {}
            override fun onProviderDisabled(provider: String) {}
        }
        return try {
            withContext(Dispatchers.Main) {
                for (p in providers) {
                    runCatching {
                        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
                            lm.getCurrentLocation(p, null, ContextCompat.getMainExecutor(ctx)) { loc -> if (loc != null) got.complete(loc) }
                        } else {
                            @Suppress("DEPRECATION")
                            lm.requestSingleUpdate(p, listener, Looper.getMainLooper())
                        }
                    }
                }
            }
            val loc = withTimeoutOrNull(TIMEOUT_MS) { got.await() }
            if (loc != null) Result.Found(LatLon(loc.latitude, loc.longitude))
            else {
                // A fix of the last few hours is still good enough for choosing a city's station.
                last.filter { now - it.third in 0..STALE_OK_MS }.maxByOrNull { it.third }?.let { Result.Found(LatLon(it.first, it.second)) } ?: Result.Timeout
            }
        } finally {
            withContext(Dispatchers.Main) { runCatching { lm.removeUpdates(listener) } }
        }
    }
}
