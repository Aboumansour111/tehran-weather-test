package ir.tehranweather.test.warn

import android.Manifest
import android.annotation.SuppressLint
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat
import androidx.work.Constraints
import androidx.work.CoroutineWorker
import androidx.work.ExistingPeriodicWorkPolicy
import androidx.work.NetworkType
import androidx.work.PeriodicWorkRequestBuilder
import androidx.work.WorkManager
import androidx.work.WorkerParameters
import ir.tehranweather.test.MainActivity
import ir.tehranweather.test.R
import ir.tehranweather.test.data.Prefs
import ir.tehranweather.test.data.WarnKind
import ir.tehranweather.test.data.WarningRules
import ir.tehranweather.test.data.WeatherRepository
import ir.tehranweather.test.data.MetNo
import java.util.concurrent.TimeUnit

/**
 * 0.10.0: weather-warning notifications. Every ~3 h (network required, not on low battery) the saved station's
 * hourly model forecast is checked for the next 24 h; each new hazard window is notified once.
 * Only the saved station is used, never the device position (no background location).
 */
object Warnings {
    const val CHANNEL_ID = "orsi_weather_warnings"
    const val CHANNEL_NAME = "هشدارهای هواشناسی"
    const val WORK_NAME = "orsi_warnings"
    const val EXTRA_STATION = "orsi_station"
    private const val NOTIFICATION_ID = 4075

    fun canNotify(ctx: Context): Boolean =
        Build.VERSION.SDK_INT < 33 ||
            ContextCompat.checkSelfPermission(ctx, Manifest.permission.POST_NOTIFICATIONS) == PackageManager.PERMISSION_GRANTED

    /** Effective switch: the saved choice, else on when notifications are allowed. */
    fun enabled(ctx: Context): Boolean = Prefs(ctx).warningsEnabled ?: canNotify(ctx)

    /** Schedules or cancels the periodic check to match the switch (idempotent; call on every start). */
    fun sync(ctx: Context) {
        val wm = runCatching { WorkManager.getInstance(ctx.applicationContext) }.getOrNull() ?: return
        if (enabled(ctx) && canNotify(ctx)) {
            val req = PeriodicWorkRequestBuilder<WarningWorker>(3, TimeUnit.HOURS, 1, TimeUnit.HOURS)
                .setConstraints(Constraints.Builder().setRequiredNetworkType(NetworkType.CONNECTED).setRequiresBatteryNotLow(true).build())
                .build()
            wm.enqueueUniquePeriodicWork(WORK_NAME, ExistingPeriodicWorkPolicy.KEEP, req)
        } else {
            wm.cancelUniqueWork(WORK_NAME)
        }
    }

    fun ensureChannel(ctx: Context) {
        if (Build.VERSION.SDK_INT >= 26) {
            val nm = ctx.getSystemService(NotificationManager::class.java) ?: return
            nm.createNotificationChannel(NotificationChannel(CHANNEL_ID, CHANNEL_NAME, NotificationManager.IMPORTANCE_DEFAULT))
        }
    }

    @SuppressLint("MissingPermission")
    fun notify(ctx: Context, stationId: String, stationName: String, text: String) {
        if (!canNotify(ctx)) return
        ensureChannel(ctx)
        val open = Intent(ctx, MainActivity::class.java)
            .putExtra(EXTRA_STATION, stationId)
            .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP)
        val pi = PendingIntent.getActivity(ctx, 0, open, PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE)
        val n = NotificationCompat.Builder(ctx, CHANNEL_ID)
            .setSmallIcon(R.drawable.ic_launcher_monochrome)
            .setContentTitle("هشدار هواشناسی · $stationName")
            .setContentText(text)
            .setStyle(NotificationCompat.BigTextStyle().bigText(text))
            .setContentIntent(pi)
            .setAutoCancel(true)
            .setPriority(NotificationCompat.PRIORITY_DEFAULT)
            .build()
        runCatching { NotificationManagerCompat.from(ctx).notify(NOTIFICATION_ID, n) }
    }

    /** "برف از ساعت ۱۴:۰۰ تا ۲۰:۰۰" lines, Tehran time. */
    fun describe(kind: WarnKind, start: Long, end: Long): String {
        fun clock(t: Long) = ir.tehranweather.test.ui.Fmt.clock(MetNo.localIso(t).substringAfter('T'))
        return kind.label + " از ساعت " + clock(start) + " تا " + clock(end)
    }
}

class WarningWorker(ctx: Context, params: WorkerParameters) : CoroutineWorker(ctx, params) {
    override suspend fun doWork(): Result {
        val ctx = applicationContext
        if (!Warnings.enabled(ctx) || !Warnings.canNotify(ctx)) return Result.success()
        val prefs = Prefs(ctx)
        val id = prefs.savedStationId ?: return Result.success()
        val repo = WeatherRepository(ctx)
        val st = repo.stations().firstOrNull { it.id == id } ?: return Result.success()
        val lat = st.lat ?: return Result.success()
        val lon = st.lon ?: return Result.success()
        val steps = repo.modelSteps(lat, lon) ?: return Result.retry()
        val now = System.currentTimeMillis()
        val windows = WarningRules.windows(steps, now)
        val last = { k: WarnKind -> prefs.lastWarnEnd(id, k) }
        val fresh = WarningRules.toNotify(windows, last)
        if (fresh.isNotEmpty()) {
            Warnings.notify(ctx, st.id, st.displayName, fresh.joinToString("\n") { Warnings.describe(it.kind, it.startMillis, it.endMillis) })
        }
        WarningRules.remember(windows, last).forEach { (k, end) -> prefs.setLastWarnEnd(id, k, end) }
        return Result.success()
    }
}
