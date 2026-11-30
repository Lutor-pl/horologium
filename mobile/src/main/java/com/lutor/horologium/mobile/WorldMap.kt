/*
 * Horologium – Wecker für Handy und Watch
 * © 2026 Lutor. Alle Rechte vorbehalten.
 */
package com.lutor.horologium.mobile

import com.lutor.horologium.shared.clockFormatter
import android.content.Context
import android.net.ConnectivityManager
import android.net.NetworkCapabilities
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.gestures.detectTransformGestures
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asAndroidPath
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.withTransform
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalLifecycleOwner
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.drawText
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import kotlinx.coroutines.delay
import org.maplibre.android.MapLibre
import org.maplibre.android.camera.CameraPosition
import org.maplibre.android.camera.CameraUpdateFactory
import org.maplibre.android.geometry.LatLng
import org.maplibre.android.maps.MapLibreMap
import org.maplibre.android.maps.MapView
import org.maplibre.android.maps.Style
import org.maplibre.android.style.expressions.Expression
import org.maplibre.android.style.layers.CircleLayer
import org.maplibre.android.style.layers.FillLayer
import org.maplibre.android.style.layers.PropertyFactory
import org.maplibre.android.style.layers.SymbolLayer
import org.maplibre.android.style.sources.GeoJsonSource
import org.maplibre.geojson.Feature
import org.maplibre.geojson.FeatureCollection
import org.maplibre.geojson.Point
import org.maplibre.geojson.Polygon
import java.time.Instant
import java.time.format.DateTimeFormatter
import kotlin.math.hypot

private val HM: DateTimeFormatter get() = clockFormatter()

/** Steuerung von außen (Knöpfe +, −, Zentrieren). */
class MapControl {
    var zoomBy: (Float) -> Unit = {}
    var recenter: () -> Unit = {}
}

fun isOnline(ctx: Context): Boolean {
    val cm = ctx.getSystemService(ConnectivityManager::class.java)
    val caps = cm.getNetworkCapabilities(cm.activeNetwork) ?: return false
    return caps.hasCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET)
}

/** Eingebaute Offline-Karte (Natural Earth): verschieben, zoomen, antippen. */
@Composable
fun BuiltinMap(modifier: Modifier, control: MapControl, dark: Boolean, onCity: (City) -> Unit) {
    val ctx = LocalContext.current
    val land = remember { WorldData.land(ctx) }
    val borders = remember { WorldData.borders(ctx) }
    val cities = remember { WorldData.cities(ctx) }
    val home = remember { WorldData.homeCity(ctx) }
    var now by remember { mutableStateOf(Instant.now()) }
    var night by remember { mutableStateOf(WorldData.nightPath()) }
    LaunchedEffect(Unit) { while (true) { delay(30_000); now = Instant.now(); night = WorldData.nightPath(now) } }

    var size by remember { mutableStateOf(IntSize.Zero) }
    var scale by remember { mutableFloatStateOf(0f) }      // Pixel pro Grad
    var off by remember { mutableStateOf(Offset.Zero) }     // Verschiebung in Pixel
    // Großer Cache: Beschriftungen werden nicht in jedem Frame neu gesetzt (wichtig beim Verschieben/Zoomen).
    val measurer = rememberTextMeasurer(cacheSize = 256)
    val density = LocalDensity.current
    val byRank = remember(cities) { (1..10).associateWith { r -> cities.filter { it.r <= r && it != home } } }
    val times = remember(now) { HashMap<String, String>() }

    fun minScale() = size.width / 360f
    fun clampOff(o: Offset, s: Float): Offset {
        val w = 360f * s; val h = 180f * s
        val x = if (w <= size.width) (size.width - w) / 2 else o.x.coerceIn(size.width - w, 0f)
        val y = if (h <= size.height) (size.height - h) / 2 else o.y.coerceIn(size.height - h, 0f)
        return Offset(x, y)
    }
    fun center(lon: Double, lat: Double, s: Float) {
        scale = s
        off = clampOff(Offset(size.width / 2f - (lon + 180).toFloat() * s, size.height / 2f - (90 - lat).toFloat() * s), s)
    }
    fun initial() {
        val s = (size.width / 240f).coerceAtLeast(size.height / 150f)
        center(home?.x ?: 10.0, (home?.y ?: 45.0) - 12, s)
    }
    control.zoomBy = { f ->
        val ns = (scale * f).coerceIn(minScale(), size.width / 6f)
        val c = Offset(size.width / 2f, size.height / 2f)
        off = clampOff(c - (c - off) * (ns / scale), ns); scale = ns
    }
    control.recenter = { initial() }

    val sea = if (dark) Color(0xFF101828) else Color(0xFFDCE4F7)
    val landC = if (dark) Color(0xFF2A3A66) else Color.White
    val bordC = if (dark) Color(0xFF3E5088) else Color(0xFFC9D2ED)
    val nightC = if (dark) Color(0x6B000000) else Color(0x2E181C3C)
    val labC = if (dark) Color(0xFFE8EAF2) else Color(0xFF181C25)
    val subC = if (dark) Color(0xFF8BA4EE) else Color(0xFF293D7A)

    val tStyle = remember(labC) { TextStyle(fontFamily = Manrope, fontSize = 11.sp, fontWeight = FontWeight.ExtraBold, color = labC) }
    val nStyle = remember(subC) { TextStyle(fontFamily = Manrope, fontSize = 9.5.sp, fontWeight = FontWeight.SemiBold, color = subC) }

    Canvas(
        modifier
            .onSizeChanged { size = it; if (scale == 0f && it.width > 0) initial() }
            .pointerInput(size) {
                detectTransformGestures { centroid, pan, zoom, _ ->
                    if (scale == 0f) return@detectTransformGestures
                    val ns = (scale * zoom).coerceIn(minScale(), size.width / 6f)
                    off = clampOff(centroid - (centroid - off) * (ns / scale) + pan, ns); scale = ns
                }
            }
            .pointerInput(size, scale, off) {
                detectTapGestures { p ->
                    val lon = (p.x - off.x) / scale - 180; val lat = 90 - (p.y - off.y) / scale
                    val maxR = rankFor(size.width / scale)
                    val best = cities.filter { it.r <= maxR + 2 }.minByOrNull { hypot((it.x - lon) * scale, (it.y - lat) * scale) }
                    if (best != null && hypot((best.x - lon) * scale, (best.y - lat) * scale) < 60 * density.density) onCity(best)
                }
            },
    ) {
        drawRect(sea)
        if (scale == 0f) return@Canvas
        withTransform({ translate(off.x, off.y); scale(scale, scale, Offset.Zero) }) {
            drawPath(land, landC)
            drawPath(borders, bordC, style = Stroke(width = 0.8f / scale))
            drawPath(night, nightC)
        }
        // Städte mit Uhrzeit – je weiter hineingezoomt, desto mehr
        val maxR = rankFor(size.width / scale)
        val boxes = mutableListOf<Rect>()
        val dot = 3.2f * density.density
        val list = buildList { home?.let { add(it) }; addAll(byRank[maxR.coerceIn(1, 10)].orEmpty()) }
        var labels = 0
        for (c in list) {
            val x = off.x + (c.x + 180).toFloat() * scale; val y = off.y + (90 - c.y).toFloat() * scale
            if (x < 4 || y < 4 || x > size.width - 4 || y > size.height - 4) continue
            val isHome = c == home
            drawCircle(sea, dot + 1.4f, Offset(x, y))
            drawCircle(if (isHome) Signal.orange else subC, if (isHome) dot + 1.5f else dot, Offset(x, y))
            if (labels > 70) continue
            val t = measurer.measure(times.getOrPut(c.z) { HM.format(WorldData.localTime(c.z, now)) }, tStyle)
            val n = measurer.measure(c.name, nStyle)
            val w = maxOf(t.size.width, n.size.width).toFloat(); val h = (t.size.height + n.size.height).toFloat()
            var placed: Rect? = null
            for (side in listOf(1, -1)) {
                val x0 = if (side == 1) x + dot + 5 else x - dot - 5 - w
                val r = Rect(x0, y - t.size.height + 2, x0 + w, y - t.size.height + 2 + h)
                if (r.left < 2 || r.right > size.width - 2) continue
                if (boxes.none { it.overlaps(r) }) { placed = r; break }
            }
            val r = placed ?: continue
            boxes += r; labels++
            drawText(t, topLeft = Offset(r.left, r.top))
            drawText(n, topLeft = Offset(r.left, r.top + t.size.height - 2))
        }
    }
}

private fun rankFor(degVisible: Float): Int = when {
    degVisible > 250 -> 1
    degVisible > 150 -> 2
    degVisible > 90 -> 3
    degVisible > 45 -> 5
    degVisible > 20 -> 7
    else -> 10
}

/** OpenStreetMap-Karte (MapLibre + OpenFreeMap, Kartendaten © OpenStreetMap-Mitwirkende). */
@Composable
fun OsmMap(modifier: Modifier, control: MapControl, dark: Boolean, onCity: (City) -> Unit) {
    val ctx = LocalContext.current
    val lifecycle = LocalLifecycleOwner.current.lifecycle
    val cities = remember { WorldData.cities(ctx) }
    val home = remember { WorldData.homeCity(ctx) }
    var mapRef by remember { mutableStateOf<MapLibreMap?>(null) }
    var styleRef by remember { mutableStateOf<Style?>(null) }
    val mapView = remember {
        MapLibre.getInstance(ctx)
        MapView(ctx).apply { onCreate(null) }
    }
    DisposableEffect(lifecycle) {
        val obs = LifecycleEventObserver { _, e ->
            when (e) {
                Lifecycle.Event.ON_START -> mapView.onStart()
                Lifecycle.Event.ON_RESUME -> mapView.onResume()
                Lifecycle.Event.ON_PAUSE -> mapView.onPause()
                Lifecycle.Event.ON_STOP -> mapView.onStop()
                else -> {}
            }
        }
        lifecycle.addObserver(obs)
        if (lifecycle.currentState.isAtLeast(Lifecycle.State.STARTED)) mapView.onStart()
        if (lifecycle.currentState.isAtLeast(Lifecycle.State.RESUMED)) mapView.onResume()
        onDispose { lifecycle.removeObserver(obs); mapView.onPause(); mapView.onStop(); mapView.onDestroy() }
    }
    val initial = CameraPosition.Builder().target(LatLng((home?.y ?: 45.0) - 8, home?.x ?: 10.0)).zoom(1.3).build()
    control.zoomBy = { f -> mapRef?.animateCamera(CameraUpdateFactory.zoomBy(if (f > 1) 1.0 else -1.0)) }
    control.recenter = { mapRef?.animateCamera(CameraUpdateFactory.newCameraPosition(initial)) }

    fun cityFeatures(now: Instant): FeatureCollection {
        val list = cities.filter { it.r <= 4 }.take(220)
        return FeatureCollection.fromFeatures(list.map { c ->
            Feature.fromGeometry(Point.fromLngLat(c.x, c.y)).apply {
                addStringProperty("label", HM.format(WorldData.localTime(c.z, now)) + "\n" + c.name)
                addNumberProperty("rank", c.r)
                addBooleanProperty("home", c == home)
            }
        })
    }
    fun nightFeature(now: Instant): Feature {
        val z = now
        val pts = mutableListOf<Point>()
        val path = WorldData.nightPath(z)
        // Pfad wieder in Länge/Breite umrechnen (Punkte im 2°-Raster)
        val m = android.graphics.PathMeasure(path.asAndroidPath(), true)
        val pos = FloatArray(2); var d = 0f
        while (d < m.length) { m.getPosTan(d, pos, null); pts += Point.fromLngLat((pos[0] - 180).toDouble(), (90 - pos[1]).toDouble().coerceIn(-85.0, 85.0)); d += 2f }
        if (pts.isNotEmpty()) pts += pts.first()
        return Feature.fromGeometry(Polygon.fromLngLats(listOf(pts)))
    }

    LaunchedEffect(styleRef) {
        val st = styleRef ?: return@LaunchedEffect
        while (true) {
            val now = Instant.now()
            (st.getSource("cities") as? GeoJsonSource)?.setGeoJson(cityFeatures(now))
            (st.getSource("night") as? GeoJsonSource)?.setGeoJson(nightFeature(now))
            delay(30_000)
        }
    }

    AndroidView(modifier = modifier, factory = {
        mapView.getMapAsync { map ->
            mapRef = map
            map.uiSettings.isRotateGesturesEnabled = false
            map.uiSettings.isTiltGesturesEnabled = false
            map.uiSettings.isCompassEnabled = false
            map.cameraPosition = initial
            val url = if (dark) "https://tiles.openfreemap.org/styles/dark" else "https://tiles.openfreemap.org/styles/positron"
            map.setStyle(Style.Builder().fromUri(url)) { st ->
                val now = Instant.now()
                st.addSource(GeoJsonSource("night", nightFeature(now)))
                st.addLayer(FillLayer("night-fill", "night").withProperties(
                    PropertyFactory.fillColor(if (dark) android.graphics.Color.BLACK else 0xFF181C3C.toInt()),
                    PropertyFactory.fillOpacity(if (dark) 0.35f else 0.16f)))
                st.addSource(GeoJsonSource("cities", cityFeatures(now)))
                st.addLayer(CircleLayer("city-dots", "cities").withProperties(
                    PropertyFactory.circleRadius(Expression.switchCase(Expression.get("home"), Expression.literal(5f), Expression.literal(3.5f))),
                    PropertyFactory.circleColor(Expression.switchCase(Expression.get("home"), Expression.color(Signal.orange.toArgb()), Expression.color(if (dark) 0xFF8BA4EE.toInt() else 0xFF293D7A.toInt()))),
                    PropertyFactory.circleStrokeColor(if (dark) 0xFF101828.toInt() else android.graphics.Color.WHITE),
                    PropertyFactory.circleStrokeWidth(1.4f)))
                st.addLayer(SymbolLayer("city-labels", "cities").withProperties(
                    PropertyFactory.textField(Expression.get("label")),
                    PropertyFactory.textSize(11f),
                    PropertyFactory.textAnchor("left"),
                    PropertyFactory.textJustify("left"),
                    PropertyFactory.textOffset(arrayOf(0.7f, 0f)),
                    PropertyFactory.textColor(if (dark) 0xFFE8EAF2.toInt() else 0xFF181C25.toInt()),
                    PropertyFactory.textHaloColor(if (dark) 0xFF101828.toInt() else android.graphics.Color.WHITE),
                    PropertyFactory.textHaloWidth(1.6f),
                    PropertyFactory.symbolSortKey(Expression.get("rank"))))
                styleRef = st
            }
            map.addOnMapClickListener { ll ->
                val sc = map.projection
                val p = sc.toScreenLocation(ll)
                val best = cities.filter { it.r <= 6 }.minByOrNull {
                    val q = sc.toScreenLocation(LatLng(it.y, it.x)); hypot((q.x - p.x).toDouble(), (q.y - p.y).toDouble())
                }
                if (best != null) {
                    val q = sc.toScreenLocation(LatLng(best.y, best.x))
                    if (hypot((q.x - p.x).toDouble(), (q.y - p.y).toDouble()) < 120) onCity(best)
                }
                true
            }
        }
        mapView
    })
}
