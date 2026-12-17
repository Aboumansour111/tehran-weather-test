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
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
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

/**
 * Night mode: tiles turned to grey first, then inverted and warmed toward the night ink (0.10.1). A plain RGB
 * inversion turned forests and parks purple; going through luminance keeps the map calm next to the dark UI.
 */
private val NIGHT_TILES = ColorMatrixColorFilter(
    ColorMatrix(
        floatArrayOf(
            -0.80f * 0.299f, -0.80f * 0.587f, -0.80f * 0.114f, 0f, 226f,
            -0.80f * 0.299f, -0.80f * 0.587f, -0.80f * 0.114f, 0f, 218f,
            -0.80f * 0.299f, -0.80f * 0.587f, -0.80f * 0.114f, 0f, 214f,
            0f, 0f, 0f, 1f, 0f,
        ),
    ),
)

private fun dp(ctx: Context, v: Float) = v * ctx.resources.displayMetrics.density

/** Drawn (not emoji) weather glyph for map chips: line-art in [ink], sun in amber, bolt in amber. */
internal fun drawGlyph(c: Canvas, code: Int?, cx: Float, cy: Float, size: Float, ink: Int) {
    val stroke = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE; strokeWidth = size * 0.09f; strokeCap = Paint.Cap.ROUND; color = ink
    }
    val fill = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = ink }
    val sun = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Pane.AMBER.toArgb() }
    fun sunAt(x: Float, y: Float, r: Float) {
        c.drawCircle(x, y, r, sun)
        val rays = Paint(sun).apply { style = Paint.Style.STROKE; strokeWidth = size * 0.08f; strokeCap = Paint.Cap.ROUND }
        for (k in 0 until 8) {
            val a = Math.PI * k / 4
            val cs = Math.cos(a).toFloat(); val sn = Math.sin(a).toFloat()
            c.drawLine(x + cs * r * 1.45f, y + sn * r * 1.45f, x + cs * r * 1.9f, y + sn * r * 1.9f, rays)
        }
    }
    fun cloud(x: Float, y: Float, w: Float) {
        val path = android.graphics.Path().apply {
            addCircle(x - w * 0.22f, y + w * 0.05f, w * 0.2f, android.graphics.Path.Direction.CW)
            addCircle(x + w * 0.05f, y - w * 0.08f, w * 0.27f, android.graphics.Path.Direction.CW)
            addCircle(x + w * 0.28f, y + w * 0.07f, w * 0.18f, android.graphics.Path.Direction.CW)
            addRoundRect(RectF(x - w * 0.42f, y + w * 0.02f, x + w * 0.46f, y + w * 0.25f), w * 0.1f, w * 0.1f, android.graphics.Path.Direction.CW)
        }
        c.drawPath(path, fill)
    }
    val w = size
    when (code) {
        0, 1 -> sunAt(cx, cy, w * 0.22f)
        2 -> { sunAt(cx - w * 0.14f, cy - w * 0.14f, w * 0.16f); cloud(cx + w * 0.05f, cy + w * 0.06f, w * 0.8f) }
        45, 48 -> for (k in -1..1) c.drawLine(cx - w * 0.38f + (k + 1) * w * 0.04f, cy + k * w * 0.2f, cx + w * 0.38f - (1 - k) * w * 0.04f, cy + k * w * 0.2f, stroke)
        in 71..77, 85, 86 -> {
            cloud(cx, cy - w * 0.12f, w * 0.85f)
            for (k in -1..1) c.drawCircle(cx + k * w * 0.24f, cy + w * 0.34f + (if (k == 0) w * 0.06f else 0f), w * 0.055f, fill)
        }
        in 51..69, in 80..82 -> {
            cloud(cx, cy - w * 0.12f, w * 0.85f)
            for (k in -1..1) c.drawLine(cx + k * w * 0.22f, cy + w * 0.22f, cx + k * w * 0.22f - w * 0.07f, cy + w * 0.42f, stroke)
        }
        in 95..99 -> {
            cloud(cx, cy - w * 0.14f, w * 0.85f)
            val bolt = android.graphics.Path().apply {
                moveTo(cx + w * 0.05f, cy + w * 0.08f); lineTo(cx - w * 0.1f, cy + w * 0.3f); lineTo(cx + w * 0.02f, cy + w * 0.3f)
                lineTo(cx - w * 0.06f, cy + w * 0.48f); lineTo(cx + w * 0.14f, cy + w * 0.24f); lineTo(cx + w * 0.02f, cy + w * 0.24f); close()
            }
            c.drawPath(bolt, sun)
        }
        null -> c.drawCircle(cx, cy, w * 0.08f, fill)
        else -> cloud(cx, cy, w)
    }
}

/**
 * Station chip: rounded label with a drawn weather glyph and the temperature at arrival, a coloured ring
 * (deep red = hazard at the ETA) and a small pointer to the station; groups carry a count badge.
 */
private fun chipIcon(ctx: Context, stop: TripStop, p: Orsi, count: Int): BitmapDrawable {
    val hazard = stop.hazards.isNotEmpty()
    val label = Fmt.temp(stop.etaTempC ?: stop.nowTempC)
    val ink = p.ink.toArgb()
    val tp = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        textSize = dp(ctx, 13f); isFakeBoldText = true; color = ink
        typeface = runCatching { androidx.core.content.res.ResourcesCompat.getFont(ctx, ir.tehranweather.test.R.font.vazirmatn_bold) }.getOrNull()
    }
    val glyph = dp(ctx, 20f)
    val padH = dp(ctx, 7f)
    val chipH = dp(ctx, 30f)
    val chipW = padH + glyph + dp(ctx, 4f) + tp.measureText(label) + padH
    val badge = if (count > 1) dp(ctx, 18f) else 0f
    val ptr = dp(ctx, 7f)
    val w = (chipW + badge / 2 + dp(ctx, 4f)).toInt()
    val h = (chipH + ptr + badge / 2 + dp(ctx, 4f)).toInt()
    val bmp = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888)
    val c = Canvas(bmp)
    val left = dp(ctx, 2f)
    val top = badge / 2 + dp(ctx, 2f)
    val rect = RectF(left, top, left + chipW, top + chipH)
    val ringColor = if (hazard) (if (p.night) Pane.RED_LIGHT else Pane.RED).toArgb() else (if (p.night) Pane.WOOD_NIGHT else Pane.WOOD).toArgb()
    // soft shadow
    c.drawRoundRect(RectF(rect.left, rect.top + dp(ctx, 1.5f), rect.right, rect.bottom + dp(ctx, 1.5f)), chipH / 2, chipH / 2,
        Paint(Paint.ANTI_ALIAS_FLAG).apply { color = 0x33000000 })
    val bg = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = p.card.toArgb() }
    val pointer = android.graphics.Path().apply {
        moveTo(rect.centerX() - ptr, rect.bottom - 1); lineTo(rect.centerX(), rect.bottom + ptr); lineTo(rect.centerX() + ptr, rect.bottom - 1); close()
    }
    c.drawPath(pointer, Paint(Paint.ANTI_ALIAS_FLAG).apply { color = ringColor })
    c.drawRoundRect(rect, chipH / 2, chipH / 2, bg)
    c.drawRoundRect(rect, chipH / 2, chipH / 2, Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE; strokeWidth = dp(ctx, if (hazard) 2.5f else 1.5f); color = ringColor
    })
    // RTL reading order: glyph on the right, temperature on the left.
    drawGlyph(c, stop.etaCode ?: stop.nowCode, rect.right - padH - glyph / 2, rect.centerY(), glyph, ink)
    c.drawText(label, rect.left + padH, rect.centerY() + tp.textSize * 0.36f, tp)
    if (count > 1) {
        val bx = rect.left + dp(ctx, 4f)
        val by = top
        // 0.10.1: light cobalt with dark digits at night so the badge does not sink into the dark map.
        c.drawCircle(bx, by, badge / 2, Paint(Paint.ANTI_ALIAS_FLAG).apply { color = (if (p.night) Pane.COBALT_LIGHT else Pane.COBALT).toArgb() })
        val bp = Paint(Paint.ANTI_ALIAS_FLAG).apply { textSize = dp(ctx, 10.5f); textAlign = Paint.Align.CENTER; color = if (p.night) p.bg.toArgb() else 0xFFFFFFFF.toInt(); isFakeBoldText = true }
        c.drawText(Fmt.int(count), bx, by + bp.textSize * 0.36f, bp)
    }
    return BitmapDrawable(ctx.resources, bmp)
}

/** Origin: emerald disc with a white ring. Destination: lacquer-red diamond. Different shapes, not only colours. */
private fun endIcon(ctx: Context, destination: Boolean): BitmapDrawable {
    if (!destination) {
        val s = dp(ctx, 24f).toInt()
        val bmp = Bitmap.createBitmap(s, s, Bitmap.Config.ARGB_8888)
        val c = Canvas(bmp)
        c.drawCircle(s / 2f, s / 2f, s / 2f - dp(ctx, 1f), Paint(Paint.ANTI_ALIAS_FLAG).apply { color = 0xFFFFFFFF.toInt() })
        c.drawCircle(s / 2f, s / 2f, s / 2f - dp(ctx, 4f), Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Pane.EMERALD.toArgb() })
        return BitmapDrawable(ctx.resources, bmp)
    }
    // 0.10.1: a compact lacquer-red diamond (a lattice lozenge) with a white border and centre, anchored on the
    // point itself. The old 38dp teardrop pin rose into the chip of the last station and hid its weather glyph.
    val s = dp(ctx, 24f)
    val bmp = Bitmap.createBitmap(s.toInt(), s.toInt(), Bitmap.Config.ARGB_8888)
    val c = Canvas(bmp)
    fun diamond(r: Float) = android.graphics.Path().apply {
        moveTo(s / 2, s / 2 - r); lineTo(s / 2 + r, s / 2); lineTo(s / 2, s / 2 + r); lineTo(s / 2 - r, s / 2); close()
    }
    c.drawPath(diamond(s / 2 - dp(ctx, 0.5f)), Paint(Paint.ANTI_ALIAS_FLAG).apply { color = 0xFFFFFFFF.toInt() })
    c.drawPath(diamond(s / 2 - dp(ctx, 3.5f)), Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Pane.RED.toArgb() })
    c.drawCircle(s / 2, s / 2, dp(ctx, 2.5f), Paint(Paint.ANTI_ALIAS_FLAG).apply { color = 0xFFFFFFFF.toInt() })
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
    val stopLayer = remember { org.osmdroid.views.overlay.FolderOverlay() }
    var zoomBucket by remember { mutableIntStateOf(-1) }
    fun placeStops() {
        stopLayer.items.toList().forEach { stopLayer.remove(it) }
        val stops = plan?.stops ?: return
        TripMapLogic.cluster(stops, map.zoomLevelDouble).forEach { g ->
            val lead = TripMapLogic.lead(g)
            val lat = lead.station.lat ?: return@forEach
            val lon = lead.station.lon ?: return@forEach
            stopLayer.add(
                Marker(map).apply {
                    position = GeoPoint(lat, lon)
                    icon = chipIcon(ctx, lead, p, g.size)
                    setAnchor(Marker.ANCHOR_CENTER, Marker.ANCHOR_BOTTOM)
                    title = lead.station.displayName
                    setOnMarkerClickListener { _, _ ->
                        if (g.size == 1) {
                            onStop(lead)
                        } else {
                            val box = BoundingBox.fromGeoPoints(g.mapNotNull { s -> s.station.lat?.let { la -> s.station.lon?.let { GeoPoint(la, it) } } })
                            val target = (map.zoomLevelDouble + 2).coerceAtMost(map.maxZoomLevel)
                            if (box.latitudeSpan < 1e-3 && box.longitudeSpan < 1e-3) onStop(lead)
                            else runCatching { map.zoomToBoundingBox(box.increaseByScale(1.6f), true, dp(ctx, 64f).toInt(), target, 400L) }
                        }
                        true
                    }
                },
            )
        }
        map.invalidate()
    }
    DisposableEffect(map) {
        val l = object : org.osmdroid.events.MapListener {
            override fun onScroll(event: org.osmdroid.events.ScrollEvent?) = false
            override fun onZoom(event: org.osmdroid.events.ZoomEvent?): Boolean {
                val b = (map.zoomLevelDouble * 2).toInt()
                if (b != zoomBucket) { zoomBucket = b; placeStops() }
                return false
            }
        }
        map.addMapListener(l)
        onDispose { map.removeMapListener(l) }
    }
    LaunchedEffect(plan, origin, dest, p.night) {
        map.overlayManager.tilesOverlay.setColorFilter(if (p.night) NIGHT_TILES else null)
        map.overlays.clear()
        val pts = ArrayList<GeoPoint>()
        if (plan != null) {
            val geo = plan.route.points.map { it.geo() }
            val dash = if (plan.route.estimated) DashPathEffect(floatArrayOf(dp(ctx, 9f), dp(ctx, 7f)), 0f) else null
            // Casing: a darker, wider line under the route so it reads on any tile colour.
            map.overlays.add(
                Polyline(map).apply {
                    setPoints(geo)
                    outlinePaint.color = if (p.night) 0xCC0B1220.toInt() else 0xE6FFFFFF.toInt()
                    outlinePaint.strokeWidth = dp(ctx, 9f)
                    outlinePaint.strokeCap = Paint.Cap.ROUND
                    outlinePaint.strokeJoin = Paint.Join.ROUND
                    setOnClickListener { _, _, _ -> false }
                },
            )
            val clear = (if (p.night) Pane.COBALT_LIGHT else Pane.COBALT).toArgb()
            val danger = (if (p.night) Pane.RED_LIGHT else Pane.RED).toArgb()
            TripMapLogic.hazardRuns(plan.route.points, plan.stops).forEach { run ->
                map.overlays.add(
                    Polyline(map).apply {
                        setPoints(geo.subList(run.from, run.to + 1))
                        outlinePaint.color = if (run.hazard) danger else clear
                        outlinePaint.strokeWidth = dp(ctx, 5f)
                        outlinePaint.strokeCap = Paint.Cap.ROUND
                        outlinePaint.strokeJoin = Paint.Join.ROUND
                        if (dash != null) outlinePaint.pathEffect = dash
                        setOnClickListener { _, _, _ -> false }
                    },
                )
            }
            pts += geo
        }
        // 0.10.1: endpoints first, station chips on top, so a chip is never hidden by a pin.
        listOf(origin to false, dest to true).forEach { (ep, isDest) ->
            if (ep == null) return@forEach
            map.overlays.add(
                Marker(map).apply {
                    position = ep.point.geo()
                    icon = endIcon(ctx, isDest)
                    setAnchor(Marker.ANCHOR_CENTER, Marker.ANCHOR_CENTER)
                    title = ep.name
                    setOnMarkerClickListener { _, _ -> true }
                },
            )
            pts += ep.point.geo()
        }
        map.overlays.add(stopLayer)
        fun fit() {
            if (pts.size >= 2) {
                val box = BoundingBox.fromGeoPoints(pts)
                if (box.latitudeSpan > 1e-4 || box.longitudeSpan > 1e-4) {
                    runCatching { map.zoomToBoundingBox(box.increaseByScale(1.12f), false, dp(ctx, 52f).toInt()) }
                }
            } else if (pts.size == 1) {
                map.controller.setZoom(9.0)
                map.controller.setCenter(pts[0])
            }
            zoomBucket = (map.zoomLevelDouble * 2).toInt()
            placeStops()
        }
        if (map.width > 0 && map.height > 0) fit() else map.addOnFirstLayoutListener { _, _, _, _, _ -> fit() }
    }
    Box(modifier) {
        AndroidView(factory = { map }, modifier = Modifier.matchParentSize())
        if (plan != null) TripLegend(plan.route.estimated, plan.stops.size > 1, Modifier.align(Alignment.TopStart).padding(8.dp))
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

/** Small legend card: route colour, hazard colour, dashed estimate and the group badge. */
@Composable
private fun TripLegend(estimated: Boolean, groups: Boolean, modifier: Modifier) {
    val p = LocalOrsi.current
    val route = if (p.night) Pane.COBALT_LIGHT else Pane.COBALT
    val danger = if (p.night) Pane.RED_LIGHT else Pane.RED
    androidx.compose.foundation.layout.Column(
        modifier.clip(RoundedCornerShape(10.dp)).background(p.card.copy(alpha = 0.92f))
            .padding(horizontal = 8.dp, vertical = 6.dp),
        verticalArrangement = androidx.compose.foundation.layout.Arrangement.spacedBy(3.dp),
    ) {
        LegendLine(route, if (estimated) TripText.LEGEND_ESTIMATED else TripText.LEGEND_ROUTE, estimated)
        LegendLine(danger, TripText.LEGEND_HAZARD, estimated)
        if (groups) {
            androidx.compose.foundation.layout.Row(verticalAlignment = Alignment.CenterVertically) {
                Box(Modifier.padding(horizontal = 4.dp).size(10.dp).clip(androidx.compose.foundation.shape.CircleShape).background(if (p.night) Pane.COBALT_LIGHT else Pane.COBALT))
                Text(TripText.LEGEND_GROUP, color = p.ink, fontSize = 11.sp)
            }
        }
    }
}

@Composable
private fun LegendLine(color: Color, label: String, dashed: Boolean) {
    val p = LocalOrsi.current
    androidx.compose.foundation.layout.Row(verticalAlignment = Alignment.CenterVertically) {
        androidx.compose.foundation.Canvas(Modifier.padding(end = 6.dp).size(18.dp)) {
            val y = size.height / 2
            drawLine(
                color, androidx.compose.ui.geometry.Offset(0f, y), androidx.compose.ui.geometry.Offset(size.width, y),
                strokeWidth = 4.dp.toPx(), cap = androidx.compose.ui.graphics.StrokeCap.Round,
                pathEffect = if (dashed) androidx.compose.ui.graphics.PathEffect.dashPathEffect(floatArrayOf(5.dp.toPx(), 4.dp.toPx())) else null,
            )
        }
        Text(label, color = p.ink, fontSize = 11.sp)
    }
}
