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
fun BuiltinMap(modifier: Modifier, control: MapControl, dark: Boolean, saved: List<com.lutor.horologium.shared.WorldCity> = emptyList(), onCity: (City) -> Unit) {
    val ctx = LocalContext.current
    val land = remember { WorldData.land(ctx) }
    val borders = remember { WorldData.borders(ctx) }
    val cities = remember { WorldData.cities(ctx) }
    val places = remember { WorldData.places(ctx) }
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
    // Pro Land nur ein Punkt (die wichtigste Stadt), dazu die eigenen Städte
    val perCountry = remember(cities) { cities.groupBy { it.k.ifEmpty { it.c } }.values.map { g -> g.minWith(compareBy<City>({ it.r }, { -it.p })) } }
    val savedCities = remember(cities, saved) { saved.mapNotNull { w -> cities.firstOrNull { it.z == w.zone && it.name == w.name } ?: cities.firstOrNull { it.z == w.zone } } }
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
        if (size.width > 0) center(lon, lat, (size.width / 11f).coerceIn(minScale(), size.width / 6f))   // Landesebene
    }

    // Design C: Meer = Hintergrund, Land leicht abgesetzt, Städte als Punkte in der Akzentfarbe
    val h = hc
    val sea = h.bg
    val landC = if (dark) Color(0xFF16191F) else Color(0xFFEFE8DF)
    val bordC = if (dark) Color(0xFF262A33) else Color(0xFFDDD3C7)
    val nightC = if (dark) Color(0x66000000) else Color(0x22181C3C)
    val labC = h.fg
    val subC = Color(0xFF5CD47A)
    val homeC = h.acc
    val meC = Color(0xFFE53935)

    val tStyle = remember(labC) { TextStyle(fontFamily = AppFont, fontSize = 11.sp, fontWeight = FontWeight.ExtraBold, color = labC) }
    val cStyle = remember(h.mut) { TextStyle(fontFamily = AppFont, fontSize = 9.5.sp, fontWeight = FontWeight.SemiBold, color = h.mut) }
    val hereStyle = remember(homeC) { TextStyle(fontFamily = AppFont, fontSize = 10.sp, fontWeight = FontWeight.ExtraBold, color = homeC) }
    val zoneStyle = remember(meC) { TextStyle(fontFamily = AppFont, fontSize = 10.sp, fontWeight = FontWeight.ExtraBold, color = meC) }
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
                    val best = perCountry.minByOrNull { hypot((it.x - lon) * scale, (it.y - lat) * scale) }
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
        val boxes = mutableListOf<Rect>()
        val dot = 2.6f * density.density
        fun pos(c: City) = Offset(off.x + (c.x + 180).toFloat() * scale, off.y + (90 - c.y).toFloat() * scale)
        fun inside(p: Offset, m: Float = 3f) = p.x >= m && p.y >= m && p.x <= size.width - m && p.y <= size.height - m
        val zoneCity = me?.let { (lon, lat) -> cities.filter { it.r <= 4 && it.z == java.time.ZoneId.systemDefault().id || it.r <= 3 }
            .minByOrNull { hypot((it.x - lon) * kotlin.math.cos(Math.toRadians(lat)), it.y - lat) } } ?: home
        // Ort, an dem ich bin (GPS): nächste Stadt für die Beschriftung
        val hereCity = me?.let { (lon, lat) -> places.minByOrNull { hypot((it.x - lon) * kotlin.math.cos(Math.toRadians(lat)), it.y - lat) } }
        val meP = me?.let { (lon, lat) -> Offset(off.x + ((lon + 180) * scale).toFloat(), off.y + ((90 - lat) * scale).toFloat()) }

        // 1) Punkte: grün pro Land, eigene Städte größer, rot die Stadt meiner Zeitzone, orange mein Standort
        for (c in perCountry) { val p = pos(c); if (inside(p)) drawCircle(subC.copy(alpha = 0.85f), dot, p) }
        for (c in savedCities) { val p = pos(c); if (inside(p)) { drawCircle(sea, dot + 2.6f, p); drawCircle(subC, dot + 1.4f, p) } }
        zoneCity?.let { val p = pos(it); if (inside(p)) { drawCircle(sea, dot + 3f, p); drawCircle(meC, dot + 1.8f, p) } }
        meP?.let { p ->
            drawCircle(homeC.copy(alpha = 0.25f), 10.dp.toPx(), p)
            drawCircle(sea, 5.5.dp.toPx(), p)
            drawCircle(homeC, 4.dp.toPx(), p)
        }
        // Alle Punkte als Sperrflächen, damit Namen keinen Punkt verdecken
        val dotR = dot + 3f
        fun block(p: Offset) { boxes += Rect(p.x - dotR, p.y - dotR, p.x + dotR, p.y + dotR) }
        meP?.let { boxes += Rect(it.x - 10.dp.toPx(), it.y - 10.dp.toPx(), it.x + 10.dp.toPx(), it.y + 10.dp.toPx()) }
        zoneCity?.let { block(pos(it)) }; savedCities.forEach { block(pos(it)) }

        // 2) Beschriftungen ohne Überlappung – wichtigste zuerst: Standort, Zeitzone, eigene Städte, Länder
        fun label(p: Offset, name: String, zone: String?, gap: Float, color: TextStyle = nStyle): Boolean {
            if (!inside(p)) return false
            val n = measurer.measure(name, color)
            val t = zone?.let { measurer.measure(times.getOrPut(it) { HM.format(WorldData.localTime(it, now)) }, tStyle) }
            val w = maxOf(n.size.width, t?.size?.width ?: 0).toFloat()
            val hh = (n.size.height + (t?.size?.height ?: 0)).toFloat()
            for ((dx, dy) in listOf(1 to 0, -1 to 0, 0 to -1, 0 to 1)) {
                val x0 = when (dx) { 1 -> p.x + gap; -1 -> p.x - gap - w; else -> p.x - w / 2 }
                val y0 = when (dy) { -1 -> p.y - gap - hh; 1 -> p.y + gap; else -> p.y - hh / 2 }
                val r = Rect(x0, y0, x0 + w, y0 + hh)
                if (r.left < 2 || r.top < 2 || r.right > size.width - 2 || r.bottom > size.height - 2 || boxes.any { it.overlaps(r) }) continue
                boxes += r
                var y = r.top
                if (t != null) { drawText(t, topLeft = Offset(r.left, y)); y += t.size.height - 2 }
                drawText(n, topLeft = Offset(r.left, y)); return true
            }
            return false
        }
        // Erst der rote Punkt (Stadt der Zeitzone), dann der orange (Ort in meiner Nähe) – jeweils direkt daneben
        zoneCity?.let { label(pos(it), it.name, it.z, dot + 6, zoneStyle) }
        if (meP != null && hereCity != null) label(meP, hereCity.name, null, 11.dp.toPx(), hereStyle)
        for (c in savedCities) label(pos(c), c.name, c.z, dot + 6)
        var n = 0
        for (c in perCountry.sortedWith(compareBy<City>({ it.r }, { -it.p }))) {
            if (c == zoneCity || c in savedCities) continue
            if (label(pos(c), c.name, null, dot + 4, cStyle)) n++
            if (n > 60) break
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
