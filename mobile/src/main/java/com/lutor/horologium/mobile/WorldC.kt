/*
 * Horologium – Wecker für Handy und Watch
 * © 2026 Lutor. Alle Rechte vorbehalten.
 */
package com.lutor.horologium.mobile

import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.gestures.snapping.rememberSnapFlingBehavior
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.MyLocation
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Icon
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.lutor.horologium.shared.Store
import com.lutor.horologium.shared.T
import com.lutor.horologium.shared.WorldCity
import com.lutor.horologium.shared.clockFormatterPadded
import java.time.Instant
import java.time.ZoneId
import kotlin.math.abs

/** Stundenabstand zur eigenen Zeit, z. B. „+8“, „−6“, „0“. */
private fun relOffset(zone: String, now: Instant): String {
    val o = (ZoneId.of(zone).rules.getOffset(now).totalSeconds - ZoneId.systemDefault().rules.getOffset(now).totalSeconds) / 60
    if (o == 0) return "0"
    val h = abs(o) / 60; val m = abs(o) % 60
    return (if (o > 0) "+" else "−") + h + if (m != 0) ":" + pad2(m) else ""
}

@Composable
fun WorldPage() {
    val ctx = LocalContext.current
    val store = Store.get(ctx)
    val cityList by store.cities.collectAsStateWithLifecycle()
    val now = rememberNowMinute().toInstant()
    val control = remember { MapControl() }
    val tick = rememberTick()
    val locate: () -> Unit = { MyLocation.get(ctx) { lon, lat -> if (lon != null && lat != null) control.locate(lon, lat)
        else { android.widget.Toast.makeText(ctx, T("Standort gerade nicht verfügbar"), android.widget.Toast.LENGTH_SHORT).show(); control.recenter() } } }
    val permLauncher = androidx.activity.compose.rememberLauncherForActivityResult(
        androidx.activity.result.contract.ActivityResultContracts.RequestPermission()) { ok -> if (ok) locate() else control.recenter() }
    var adding by remember { mutableStateOf(false) }
    var deleting by remember { mutableStateOf<WorldCity?>(null) }
    fun add(c: City) {
        if (cityList.cities.none { it.zone == c.z && it.name == c.name }) {
            store.updateCities(cityList.cities + WorldCity(c.z, c.name))
            android.widget.Toast.makeText(ctx, T("%s hinzugefügt · Uhr wird aktualisiert", c.name), android.widget.Toast.LENGTH_SHORT).show()
        }
    }
    val hhmm = clockFormatterPadded()

    BoxWithConstraints(Modifier.fillMaxSize()) {
        val mapH = maxHeight * 0.42f
        Column(Modifier.fillMaxSize()) {
            PageTitle(T("Weltzeit"))
            // Karte: zwei Finger = zoomen, ziehen = verschieben, Stadt antippen = hinzufügen
            Box(Modifier.fillMaxWidth().height(mapH).clipToBounds()) {
                BuiltinMap(Modifier.fillMaxSize(), control, hc.dark, cityList.cities) { add(it) }
                // Weicher Übergang oben und unten; links und rechts geht die Karte bis zum Rand
                val bg = hc.bg
                androidx.compose.foundation.Canvas(Modifier.fillMaxSize()) {
                    val f = 34.dp.toPx(); val tr = androidx.compose.ui.graphics.Color.Transparent
                    drawRect(androidx.compose.ui.graphics.Brush.verticalGradient(listOf(bg, tr), 0f, f), size = androidx.compose.ui.geometry.Size(size.width, f))
                    drawRect(androidx.compose.ui.graphics.Brush.verticalGradient(listOf(tr, bg), size.height - f, size.height), topLeft = androidx.compose.ui.geometry.Offset(0f, size.height - f), size = androidx.compose.ui.geometry.Size(size.width, f))
                }
                Icon(Icons.Outlined.MyLocation, T("Mein Standort"), tint = hc.acc,
                    modifier = Modifier.align(Alignment.BottomEnd).padding(10.dp).size(44.dp).clip(RoundedCornerShape(22.dp)).tap {
                        if (androidx.core.content.ContextCompat.checkSelfPermission(ctx, android.Manifest.permission.ACCESS_COARSE_LOCATION) == android.content.pm.PackageManager.PERMISSION_GRANTED) locate()
                        else permLauncher.launch(android.Manifest.permission.ACCESS_COARSE_LOCATION)
                    }.padding(10.dp))
            }
            // Städte: die mittlere Zeile ist groß, nach oben/unten wischen
            val list = cityList.cities
            val state = rememberLazyListState()
            BoxWithConstraints(Modifier.fillMaxWidth().weight(1f)) {
                val rowH = 64.dp
                val padV = ((maxHeight - rowH) / 2).coerceAtLeast(0.dp)
                LazyColumn(Modifier.fillMaxSize(), state = state, flingBehavior = rememberSnapFlingBehavior(state),
                    contentPadding = PaddingValues(top = padV, bottom = padV)) {
                    itemsIndexed(list, key = { _, c -> c.zone + c.name }) { i, c ->
                        val info = state.layoutInfo
                        val center = (info.viewportStartOffset + info.viewportEndOffset) / 2f
                        val it = info.visibleItemsInfo.firstOrNull { v -> v.index == i }
                        val d = if (it != null) abs(it.offset + it.size / 2f - center) / it.size else 2f
                        val sc = (1f - 0.22f * d).coerceIn(0.55f, 1f)
                        val alpha = (1f - 0.35f * d).coerceIn(0.3f, 1f)
                        Row(Modifier.fillMaxWidth().height(rowH).graphicsLayer { scaleX = sc; scaleY = sc; this.alpha = alpha }
                            .pointerInput(c) { detectTapGestures(onLongPress = { tick(); deleting = c }) },
                            horizontalArrangement = androidx.compose.foundation.layout.Arrangement.Center, verticalAlignment = Alignment.CenterVertically) {
                            Text(buildAnnotatedString {
                                withStyle(SpanStyle(color = hc.acc, fontSize = 18.sp)) { append(relOffset(c.zone, now) + "  ") }
                                append(c.name)
                                withStyle(SpanStyle(color = hc.acc, fontWeight = FontWeight(300))) { append("  " + hhmm.format(WorldData.localTime(c.zone, now))) }
                            }, color = hc.fg, fontSize = 34.sp, fontWeight = FontWeight(200), fontFamily = AppFont, maxLines = 1)
                        }
                    }
                    // „+ Stadt hinzufügen“ läuft als letzte Zeile in der Liste mit
                    item(key = "add") {
                        Box(Modifier.fillMaxWidth().height(rowH).tap { adding = true }, contentAlignment = Alignment.Center) {
                            Text(T("+ Stadt hinzufügen"), color = hc.acc, fontSize = 18.sp, fontWeight = FontWeight.SemiBold, fontFamily = AppFont)
                        }
                    }
                }
            }
        }
    }
    if (adding) AddCityDialogC(onPick = { add(it); adding = false }, onClose = { adding = false })
    deleting?.let { c -> AlertDialog(
        onDismissRequest = { deleting = null },
        title = { Text(T("%s entfernen?", c.name)) },
        confirmButton = { TextButton({ store.updateCities(cityList.cities - c); deleting = null }) { Text(T("Entfernen")) } },
        dismissButton = { TextButton({ deleting = null }) { Text(T("Abbrechen")) } },
    ) }
}

@Composable
private fun AddCityDialogC(onPick: (City) -> Unit, onClose: () -> Unit) {
    val ctx = LocalContext.current
    val all = remember { WorldData.cities(ctx) }
    var q by remember { mutableStateOf("") }
    val res = remember(q) {
        val s = q.trim().lowercase()
        (if (s.isEmpty()) all.filter { it.r <= 2 } else all.filter { it.name.lowercase().contains(s) || it.n.lowercase().contains(s) || it.country.lowercase().contains(s) }).take(40)
    }
    val hhmm = clockFormatterPadded()
    AlertDialog(
        onDismissRequest = onClose,
        title = { Text(T("Stadt hinzufügen")) },
        text = {
            Column {
                OutlinedTextField(q, { q = it }, singleLine = true, placeholder = { Text(T("Stadt oder Land suchen")) }, modifier = Modifier.fillMaxWidth())
                Spacer(Modifier.height(8.dp))
                LazyColumn(Modifier.heightIn(max = 340.dp)) {
                    items(res) { c ->
                        Row(Modifier.fillMaxWidth().clip(RoundedCornerShape(12.dp)).clickable { onPick(c) }.padding(10.dp), verticalAlignment = Alignment.CenterVertically) {
                            Column(Modifier.weight(1f)) {
                                Text(c.name, fontWeight = FontWeight.Bold)
                                Text("${c.country} · ${WorldData.offsetText(c.z)}", fontSize = 12.sp, color = hc.mut)
                            }
                            Text(hhmm.format(WorldData.localTime(c.z)), color = hc.acc)
                        }
                    }
                }
            }
        },
        confirmButton = { TextButton(onClick = onClose) { Text(T("Schließen")) } },
    )
}

/** Ungefährer Standort über den LocationManager (ohne Google-Dienste). Liefert null, wenn nichts verfügbar ist. */
object MyLocation {
    @android.annotation.SuppressLint("MissingPermission")
    fun get(ctx: android.content.Context, cb: (Double?, Double?) -> Unit) {
        val lm = ctx.getSystemService(android.location.LocationManager::class.java)
        val providers = listOf(android.location.LocationManager.NETWORK_PROVIDER, "fused", android.location.LocationManager.GPS_PROVIDER, android.location.LocationManager.PASSIVE_PROVIDER)
            .filter { runCatching { lm.isProviderEnabled(it) }.getOrDefault(false) }
        val last = providers.mapNotNull { runCatching { lm.getLastKnownLocation(it) }.getOrNull() }.maxByOrNull { it.time }
        if (last != null && System.currentTimeMillis() - last.time < 30 * 60_000L) { cb(last.longitude, last.latitude); return }
        val p = providers.firstOrNull { it != android.location.LocationManager.PASSIVE_PROVIDER }
        if (p == null || android.os.Build.VERSION.SDK_INT < 30) { cb(last?.longitude, last?.latitude); return }
        runCatching {
            lm.getCurrentLocation(p, null, ctx.mainExecutor) { loc -> val l = loc ?: last; cb(l?.longitude, l?.latitude) }
        }.onFailure { cb(last?.longitude, last?.latitude) }
    }
}
