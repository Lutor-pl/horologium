/*
 * Horologium – Wecker für Handy und Watch
 * © 2026 Lutor. Alle Rechte vorbehalten.
 */
package com.lutor.horologium.mobile

import androidx.compose.runtime.setValue
import androidx.compose.runtime.getValue
import com.lutor.horologium.shared.T
import com.lutor.horologium.shared.clockFormatter
import com.lutor.horologium.shared.clockFormatterPadded
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectDragGesturesAfterLongPress
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.DragIndicator
import androidx.compose.material.icons.filled.MyLocation
import androidx.compose.material.icons.filled.Remove
import androidx.compose.material.icons.outlined.Delete
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButtonDefaults
import androidx.compose.material3.FilledIconButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.foundation.lazy.items
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.lutor.horologium.shared.Store
import com.lutor.horologium.shared.WorldCity
import java.time.Instant
import java.time.format.DateTimeFormatter

private val HHMM: DateTimeFormatter get() = clockFormatterPadded()
private val HM: DateTimeFormatter get() = clockFormatter()

@Composable
fun WorldScreen() {
    val ctx = LocalContext.current
    val store = Store.get(ctx)
    val cityList by store.cities.collectAsStateWithLifecycle()
    val now = rememberNow(10_000)
    val control = remember { MapControl() }
    // Standort-Knopf: einmal nach „Ungefährer Standort“ fragen, dann hinspringen und hineinzoomen
    val locate: () -> Unit = { MyLocation.get(ctx) { lon, lat -> if (lon != null && lat != null) control.locate(lon, lat)
        else { android.widget.Toast.makeText(ctx, T("Standort gerade nicht verfügbar"), android.widget.Toast.LENGTH_SHORT).show(); control.recenter() } } }
    val permLauncher = androidx.activity.compose.rememberLauncherForActivityResult(
        androidx.activity.result.contract.ActivityResultContracts.RequestPermission()) { ok -> if (ok) locate() else control.recenter() }
    var popup by remember { mutableStateOf<City?>(null) }
    var adding by remember { mutableStateOf(false) }
    val home = remember { WorldData.homeCity(ctx) }
    val dark = isDark()

    fun add(c: City) {
        if (cityList.cities.none { it.zone == c.z && it.name == c.name })
            store.updateCities(cityList.cities + WorldCity(c.z, c.name))
    }

    BoxWithConstraints(Modifier.fillMaxSize().windowInsetsPadding(WindowInsets.safeDrawing)) {
        val wide = maxWidth > 640.dp
        val mapH = if (wide) maxHeight * 0.48f else maxHeight / 3
        Column(Modifier.fillMaxSize().padding(horizontal = if (wide) 24.dp else 18.dp, vertical = 12.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                ScreenTitle(T("Weltzeit"))
                Spacer(Modifier.weight(1f))
                Text((home?.name ?: T("Hier")) + " · ", fontSize = 14.sp, color = cs.onSurfaceVariant)
                Text(HM.format(now), fontSize = if (wide) 20.sp else 14.sp, fontWeight = FontWeight.ExtraBold, color = cs.primary)
            }
            Box(Modifier.fillMaxWidth().height(mapH).clip(RoundedCornerShape(24.dp))) {
                BuiltinMap(Modifier.fillMaxSize(), control, dark) { popup = it }
                Column(Modifier.align(Alignment.TopEnd).padding(10.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    MapBtn(Icons.Filled.Add, T("Hineinzoomen")) { control.zoomBy(1.6f) }
                    MapBtn(Icons.Filled.Remove, T("Herauszoomen")) { control.zoomBy(1 / 1.6f) }
                    MapBtn(Icons.Filled.MyLocation, T("Mein Standort")) {
                        if (androidx.core.content.ContextCompat.checkSelfPermission(ctx, android.Manifest.permission.ACCESS_COARSE_LOCATION) == android.content.pm.PackageManager.PERMISSION_GRANTED) locate()
                        else permLauncher.launch(android.Manifest.permission.ACCESS_COARSE_LOCATION)
                    }
                }
                popup?.let { c ->
                    CityPopup(c, Modifier.align(Alignment.BottomCenter).padding(12.dp), onAdd = { add(c); popup = null }, onClose = { popup = null })
                }
            }
            CityList(cityList.cities, wide, onReorder = { store.updateCities(it) }, onDelete = { del -> store.updateCities(cityList.cities - del) })
        }
        FloatingActionButton(onClick = { adding = true }, modifier = Modifier.align(Alignment.BottomEnd).padding(18.dp),
            containerColor = cs.primary, contentColor = cs.onPrimary, shape = RoundedCornerShape(20.dp)) { Icon(Icons.Filled.Add, T("Stadt hinzufügen")) }
    }
    if (adding) AddCityDialog(onPick = { add(it); adding = false }, onClose = { adding = false })
}

@Composable
private fun MapBtn(icon: androidx.compose.ui.graphics.vector.ImageVector, desc: String, onClick: () -> Unit) =
    FilledIconButton(onClick = onClick, modifier = Modifier.size(40.dp),
        colors = IconButtonDefaults.filledIconButtonColors(containerColor = cs.surfaceContainer.copy(alpha = 0.92f), contentColor = cs.onSurface)) { Icon(icon, desc) }

@Composable
private fun CityPopup(c: City, modifier: Modifier, onAdd: () -> Unit, onClose: () -> Unit) {
    val t = WorldData.localTime(c.z)
    Row(modifier.clip(RoundedCornerShape(18.dp)).background(cs.surfaceContainer).clickable(onClick = onClose).padding(start = 14.dp, end = 10.dp, top = 10.dp, bottom = 10.dp),
        verticalAlignment = Alignment.CenterVertically) {
        Column(Modifier.weight(1f, fill = false)) {
            Text("${c.name} · ${c.country}", fontSize = 13.sp, fontWeight = FontWeight.Bold, color = cs.onSurfaceVariant, maxLines = 1)
            Text(HHMM.format(t), fontSize = 28.sp, fontWeight = FontWeight.ExtraBold)
            Text(WorldData.offsetText(c.z), fontSize = 12.sp, color = cs.onSurfaceVariant)
        }
        Spacer(Modifier.width(12.dp))
        Button(onClick = onAdd) { Text(T("+ Zur Liste")) }
    }
}

@Composable
private fun CityList(list: List<WorldCity>, wide: Boolean, onReorder: (List<WorldCity>) -> Unit, onDelete: (WorldCity) -> Unit) {
    val state = rememberLazyListState()
    var items by remember(list) { mutableStateOf(list) }
    var dragIndex by remember { mutableIntStateOf(-1) }
    var dragDy by remember { mutableFloatStateOf(0f) }
    val now = rememberNow(10_000).toInstant()
    LazyColumn(state = state, modifier = Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(10.dp), contentPadding = PaddingValues(bottom = 96.dp)) {
        itemsIndexed(items, key = { _, c -> c.zone + c.name }) { idx, c ->
            CityRow(
                c, now, big = wide,
                dragging = idx == dragIndex, dragDy = if (idx == dragIndex) dragDy else 0f,
                onDragStart = { dragIndex = idx; dragDy = 0f },
                onDrag = { dy ->
                    dragDy += dy
                    val info = state.layoutInfo.visibleItemsInfo.firstOrNull { it.index == dragIndex } ?: return@CityRow
                    val step = info.size + 10 * 2.6f
                    if (dragDy > step * 0.55f && dragIndex < items.lastIndex) {
                        items = items.toMutableList().also { it.add(dragIndex + 1, it.removeAt(dragIndex)) }; dragIndex++; dragDy -= step
                    } else if (dragDy < -step * 0.55f && dragIndex > 0) {
                        items = items.toMutableList().also { it.add(dragIndex - 1, it.removeAt(dragIndex)) }; dragIndex--; dragDy += step
                    }
                },
                onDragEnd = { dragIndex = -1; dragDy = 0f; if (items != list) onReorder(items) },
                onDelete = { onDelete(c) },
            )
        }
        if (items.isEmpty()) item { Text(T("Noch keine Städte. Tippe auf + oder auf eine Stadt in der Karte."), color = cs.onSurfaceVariant, modifier = Modifier.padding(8.dp)) }
    }
}

@Composable
private fun CityRow(c: WorldCity, now: Instant, big: Boolean, dragging: Boolean, dragDy: Float, onDragStart: () -> Unit, onDrag: (Float) -> Unit, onDragEnd: () -> Unit, onDelete: () -> Unit) {
    var swipe by remember { mutableFloatStateOf(0f) }
    val density = LocalDensity.current
    val limit = with(density) { 120.dp.toPx() }
    Box(Modifier.fillMaxWidth()) {
        if (swipe != 0f) Row(Modifier.matchParentSize().clip(RoundedCornerShape(18.dp)).background(cs.errorContainer).padding(horizontal = 18.dp),
            verticalAlignment = Alignment.CenterVertically, horizontalArrangement = if (swipe > 0) Arrangement.Start else Arrangement.End) {
            Icon(Icons.Outlined.Delete, null, tint = cs.onErrorContainer)
        }
        Row(
            Modifier.fillMaxWidth()
                .graphicsLayer { translationX = swipe; translationY = dragDy; shadowElevation = if (dragging) 12f else 0f }
                .clip(RoundedCornerShape(18.dp)).background(if (dragging) cs.surfaceContainerHighest else cs.surfaceContainer)
                .pointerInput(c) {
                    detectHorizontalDragGestures(onDragEnd = { if (kotlin.math.abs(swipe) > limit) onDelete() else swipe = 0f }) { _, dx -> swipe += dx }
                }
                .heightIn(min = 64.dp).padding(start = 6.dp, end = 18.dp, top = 8.dp, bottom = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Box(Modifier.size(40.dp).pointerInput(c) {
                detectDragGesturesAfterLongPress(onDragStart = { onDragStart() }, onDragEnd = onDragEnd, onDragCancel = onDragEnd) { ch, d -> ch.consume(); onDrag(d.y) }
            }, contentAlignment = Alignment.Center) {
                Icon(Icons.Filled.DragIndicator, T("Verschieben"), tint = cs.onSurfaceVariant.copy(alpha = 0.7f))
            }
            Column(Modifier.weight(1f)) {
                Text(c.name, fontSize = 16.sp, fontWeight = FontWeight.Bold)
                Text(WorldData.offsetText(c.zone, now), fontSize = 13.sp, color = cs.onSurfaceVariant)
            }
            Text(HHMM.format(WorldData.localTime(c.zone, now)), fontSize = if (big) 26.sp else 28.sp, fontWeight = FontWeight.ExtraBold)
        }
    }
}

@Composable
private fun AddCityDialog(onPick: (City) -> Unit, onClose: () -> Unit) {
    val ctx = LocalContext.current
    val all = remember { WorldData.cities(ctx) }
    var q by remember { mutableStateOf("") }
    val res = remember(q) {
        val s = q.trim().lowercase()
        (if (s.isEmpty()) all.filter { it.r <= 2 } else all.filter { it.name.lowercase().contains(s) || it.n.lowercase().contains(s) || it.country.lowercase().contains(s) }).take(40)
    }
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
                                Text("${c.country} · ${WorldData.offsetText(c.z)}", fontSize = 12.sp, color = cs.onSurfaceVariant)
                            }
                            Text(HHMM.format(WorldData.localTime(c.z)), fontWeight = FontWeight.ExtraBold)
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
