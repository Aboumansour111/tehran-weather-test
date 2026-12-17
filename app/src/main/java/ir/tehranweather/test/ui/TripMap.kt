package ir.tehranweather.test.ui

import android.content.Context
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.ColorMatrix
import android.graphics.ColorMatrixColorFilter
import android.graphics.DashPathEffect
import android.graphics.Paint
import android.graphics.RectF
import android.graphics.drawable.BitmapDrawable
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import ir.tehranweather.test.BuildConfig
import ir.tehranweather.test.data.LatLon
import ir.tehranweather.test.data.TripEndpoint
import ir.tehranweather.test.data.TripPlan
import ir.tehranweather.test.data.TripStop
import java.io.File
import org.osmdroid.config.Configuration
import org.osmdroid.tileprovider.tilesource.TileSourceFactory
import org.osmdroid.util.BoundingBox
import org.osmdroid.util.GeoPoint
import org.osmdroid.views.CustomZoomButtonsController
import org.osmdroid.views.MapView
import org.osmdroid.views.overlay.Marker
import org.osmdroid.views.overlay.Polyline

/**
 * Trip map: osmdroid + OpenStreetMap standard tiles (no API key, no Play Services).
 * OSM tile policy: identifying User-Agent (the application id), tiles cached on the device (osmdroid's
 * file cache honours the tile expiry), no bulk download, and the attribution always visible on the map.
 */
object OsmSetup {
    @Volatile private var done = false

    fun init(ctx: Context) {
        if (done) return
        Configuration.getInstance().apply {
            userAgentValue = BuildConfig.APPLICATION_ID + "/" + BuildConfig.VERSION_NAME
            osmdroidBasePath = File(ctx.cacheDir, "osmdroid")
            osmdroidTileCache = File(ctx.cacheDir, "osmdroid/tiles")
            tileFileSystemCacheMaxBytes = 80L * 1024 * 1024
            tileFileSystemCacheTrimBytes = 60L * 1024 * 1024
        }
        done = true
    }
}

/** WMO code -> a small glyph for map markers (emoji render on API 24+). */
internal fun weatherGlyph(code: Int?): String = when (code) {
    null -> "•"
    0, 1 -> "☀"
    2 -> "⛅"
    3 -> "☁"
    45, 48 -> "🌫"
    68, 69, 85, 86 -> "🌨"
    in 71..77 -> "❄"
    in 51..67, in 80..82 -> "🌧"
    in 95..99 -> "⛈"
    else -> "☁"
}

/** Night mode: inverted, slightly dimmed tiles (the map stays readable next to the dark UI). */
private val NIGHT_TILES = ColorMatrixColorFilter(
    ColorMatrix(
        floatArrayOf(
            -0.85f, 0f, 0f, 0f, 235f,
            0f, -0.85f, 0f, 0f, 235f,
            0f, 0f, -0.85f, 0f, 245f,
            0f, 0f, 0f, 1f, 0f,
        ),
    ),
)

private fun dp(ctx: Context, v: Float) = v * ctx.resources.displayMetrics.density

/** Round badge with the weather glyph at arrival and a temperature pill; red ring when there is a hazard. */
private fun stopIcon(ctx: Context, stop: TripStop, p: Orsi): BitmapDrawable {
    val w = dp(ctx, 54f).toInt()
    val h = dp(ctx, 58f).toInt()
    val bmp = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888)
    val c = Canvas(bmp)
    val r = dp(ctx, 17f)
    val cx = w / 2f
    val cy = r + dp(ctx, 2f)
    val hazard = stop.hazards.isNotEmpty()
    val fill = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = p.card.toArgb() }
    val ring = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE
        strokeWidth = dp(ctx, 3f)
        color = if (hazard) 0xFFE5484D.toInt() else p.cool.toArgb()
    }
    c.drawCircle(cx, cy, r, fill)
    c.drawCircle(cx, cy, r, ring)
    val glyph = Paint(Paint.ANTI_ALIAS_FLAG).apply { textSize = dp(ctx, 17f); textAlign = Paint.Align.CENTER }
    c.drawText(weatherGlyph(stop.etaCode ?: stop.nowCode), cx, cy + dp(ctx, 6f), glyph)
    val label = Fmt.temp(stop.etaTempC ?: stop.nowTempC)
    val tp = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        textSize = dp(ctx, 12f)
        textAlign = Paint.Align.CENTER
        isFakeBoldText = true
        color = if (hazard) 0xFFFFFFFF.toInt() else p.ink.toArgb()
    }
    val tw = tp.measureText(label) + dp(ctx, 10f)
    val top = cy + r + dp(ctx, 2f)
    val pill = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = if (hazard) 0xFFE5484D.toInt() else p.card.toArgb() }
    c.drawRoundRect(RectF(cx - tw / 2, top, cx + tw / 2, top + dp(ctx, 17f)), dp(ctx, 8f), dp(ctx, 8f), pill)
    c.drawText(label, cx, top + dp(ctx, 13f), tp)
    return BitmapDrawable(ctx.resources, bmp)
}

/** Origin / destination pin: a filled disc with a white core. */
private fun endIcon(ctx: Context, color: Int): BitmapDrawable {
    val s = dp(ctx, 26f).toInt()
    val bmp = Bitmap.createBitmap(s, s, Bitmap.Config.ARGB_8888)
    val c = Canvas(bmp)
    c.drawCircle(s / 2f, s / 2f, s / 2f - dp(ctx, 1f), Paint(Paint.ANTI_ALIAS_FLAG).apply { this.color = color })
    c.drawCircle(s / 2f, s / 2f, s / 5f, Paint(Paint.ANTI_ALIAS_FLAG).apply { this.color = 0xFFFFFFFF.toInt() })
    return BitmapDrawable(ctx.resources, bmp)
}

private fun LatLon.geo() = GeoPoint(lat, lon)

@Composable
fun TripMap(
    plan: TripPlan?,
    origin: TripEndpoint?,
    dest: TripEndpoint?,
    onStop: (TripStop) -> Unit,
    modifier: Modifier = Modifier,
) {
    val p = LocalOrsi.current
    val ctx = LocalContext.current
    val map = remember {
        OsmSetup.init(ctx.applicationContext)
        MapView(ctx).apply {
            setTileSource(TileSourceFactory.MAPNIK)
            setMultiTouchControls(true)
            zoomController.setVisibility(CustomZoomButtonsController.Visibility.NEVER)
            minZoomLevel = 4.0
            maxZoomLevel = 17.0
            isTilesScaledToDpi = true
            controller.setZoom(5.0)
            controller.setCenter(GeoPoint(32.4, 53.7)) // Iran
        }
    }
    val owner = LocalLifecycleOwner.current
    DisposableEffect(owner) {
        val obs = LifecycleEventObserver { _, e ->
            when (e) {
                Lifecycle.Event.ON_RESUME -> map.onResume()
                Lifecycle.Event.ON_PAUSE -> map.onPause()
                else -> Unit
            }
        }
        owner.lifecycle.addObserver(obs)
        map.onResume()
        onDispose {
            owner.lifecycle.removeObserver(obs)
            map.onPause()
            map.onDetach()
        }
    }
    LaunchedEffect(plan, origin, dest, p.night) {
        map.overlayManager.tilesOverlay.setColorFilter(if (p.night) NIGHT_TILES else null)
        map.overlays.clear()
        val pts = ArrayList<GeoPoint>()
        if (plan != null) {
            val line = Polyline(map).apply {
                setPoints(plan.route.points.map { it.geo() })
                outlinePaint.color = p.warm.toArgb()
                outlinePaint.strokeWidth = dp(ctx, 5f)
                outlinePaint.strokeCap = Paint.Cap.ROUND
                if (plan.route.estimated) outlinePaint.pathEffect = DashPathEffect(floatArrayOf(dp(ctx, 10f), dp(ctx, 8f)), 0f)
            }
            map.overlays.add(line)
            pts += plan.route.points.map { it.geo() }
            plan.stops.forEach { s ->
                val lat = s.station.lat ?: return@forEach
                val lon = s.station.lon ?: return@forEach
                map.overlays.add(
                    Marker(map).apply {
                        position = GeoPoint(lat, lon)
                        icon = stopIcon(ctx, s, p)
                        setAnchor(Marker.ANCHOR_CENTER, 0.3f)
                        title = s.station.nameFa
                        setOnMarkerClickListener { _, _ -> onStop(s); true }
                    },
                )
            }
        }
        listOfNotNull(origin to 0xFF2E9E5B.toInt(), dest to 0xFFE5484D.toInt()).forEach { (ep, color) ->
            if (ep == null) return@forEach
            map.overlays.add(
                Marker(map).apply {
                    position = ep.point.geo()
                    icon = endIcon(ctx, color)
                    setAnchor(Marker.ANCHOR_CENTER, Marker.ANCHOR_CENTER)
                    title = ep.name
                    setOnMarkerClickListener { _, _ -> true }
                },
            )
            pts += ep.point.geo()
        }
        map.invalidate()
        fun fit() {
            if (pts.size >= 2) {
                val box = BoundingBox.fromGeoPoints(pts)
                if (box.latitudeSpan > 1e-4 || box.longitudeSpan > 1e-4) {
                    runCatching { map.zoomToBoundingBox(box.increaseByScale(1.15f), false, dp(ctx, 36f).toInt()) }
                }
            } else if (pts.size == 1) {
                map.controller.setZoom(9.0)
                map.controller.setCenter(pts[0])
            }
        }
        if (map.width > 0 && map.height > 0) fit() else map.addOnFirstLayoutListener { _, _, _, _, _ -> fit() }
    }
    Box(modifier) {
        AndroidView(factory = { map }, modifier = Modifier.matchParentSize())
        // Required by the OpenStreetMap licence: always visible on the map.
        Text(
            TripText.OSM_ATTRIBUTION,
            color = Color(0xFF1D2230),
            fontSize = 10.sp,
            // Latin text inside the RTL app: force LTR so «©» stays in front of the name.
            style = androidx.compose.ui.text.TextStyle(textDirection = androidx.compose.ui.text.style.TextDirection.Ltr),
            modifier = Modifier.align(Alignment.BottomStart).padding(6.dp).clip(RoundedCornerShape(6.dp))
                .background(Color.White.copy(alpha = 0.85f)).padding(horizontal = 6.dp, vertical = 2.dp),
        )
    }
}
