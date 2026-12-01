/*
 * Horologium – Wecker für Handy und Watch
 * © 2026 Lutor. Alle Rechte vorbehalten.
 */
package com.lutor.horologium.mobile

import androidx.compose.runtime.setValue
import androidx.compose.runtime.getValue
import androidx.compose.ui.unit.dp
import com.lutor.horologium.shared.clockFormatter
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.gestures.detectTransformGestures
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.withTransform
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.drawText
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.delay
import java.time.Instant
import java.time.format.DateTimeFormatter
import kotlin.math.hypot

private val HM: DateTimeFormatter get() = clockFormatter()

/** Steuerung von außen (Knöpfe +, −, Standort). */
class MapControl {
    var zoomBy: (Float) -> Unit = {}
    var recenter: () -> Unit = {}
    /** Zum Standort springen, hineinzoomen und ihn markieren. */
    var locate: (lon: Double, lat: Double) -> Unit = { _, _ -> }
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
    var me by remember { mutableStateOf<Pair<Double, Double>?>(null) }
    control.locate = { lon, lat ->
        me = lon to lat
        if (size.width > 0) center(lon, lat, (size.width / 40f).coerceIn(minScale(), size.width / 6f))
    }

    val sea = if (dark) Color(0xFF101828) else Color(0xFFDCE4F7)
    val landC = if (dark) Color(0xFF2A3A66) else Color.White
    val bordC = if (dark) Color(0xFF3E5088) else Color(0xFFC9D2ED)
    val nightC = if (dark) Color(0x6B000000) else Color(0x2E181C3C)
    val labC = if (dark) Color(0xFFE8EAF2) else Color(0xFF181C25)
    val subC = if (dark) Color(0xFF8BA4EE) else Color(0xFF293D7A)
    // Heimatstadt gelb, eigener Standort rot
    val homeC = if (dark) Color(0xFFFFD43B) else Color(0xFFE0A800)
    val meC = Color(0xFFE53935)

    val tStyle = remember(labC) { TextStyle(fontFamily = AppFont, fontSize = 11.sp, fontWeight = FontWeight.ExtraBold, color = labC) }
    val nStyle = remember(subC) { TextStyle(fontFamily = AppFont, fontSize = 9.5.sp, fontWeight = FontWeight.SemiBold, color = subC) }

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
            drawCircle(if (isHome) homeC else subC, if (isHome) dot + 1.5f else dot, Offset(x, y))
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
        // Eigener Standort: roter Punkt mit weißem Rand und Hof
        me?.let { (lon, lat) ->
            val p = Offset(off.x + ((lon + 180) * scale).toFloat(), off.y + ((90 - lat) * scale).toFloat())
            drawCircle(meC.copy(alpha = 0.22f), 9.dp.toPx(), p)
            drawCircle(Color.White, 5.5.dp.toPx(), p)
            drawCircle(meC, 4.dp.toPx(), p)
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
