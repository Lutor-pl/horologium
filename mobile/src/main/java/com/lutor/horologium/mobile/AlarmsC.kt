/*
 * Horologium – Wecker für Handy und Watch
 * © 2026 Lutor. Alle Rechte vorbehalten.
 */
package com.lutor.horologium.mobile

import androidx.activity.compose.BackHandler
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.gestures.detectVerticalDragGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Settings
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.lutor.horologium.shared.Alarm
import com.lutor.horologium.shared.Scheduler
import com.lutor.horologium.shared.Store
import com.lutor.horologium.shared.T
import com.lutor.horologium.shared.Vib
import kotlinx.coroutines.launch
import java.time.Duration
import java.time.ZonedDateTime

// ------------------------------------------------------------------ Wecker-Liste

@Composable
fun AlarmsPage(onEdit: (String?) -> Unit, onSettings: () -> Unit) {
    val ctx = LocalContext.current
    val store = Store.get(ctx)
    val all by store.alarmsAll.collectAsStateWithLifecycle()
    val list = store.visibleAlarms(all)
    val now = rememberNowMinute()
    Box(Modifier.fillMaxSize()) {
        Column(Modifier.fillMaxSize()) {
            PageTitle(T("Wecker")) {
                Icon(Icons.Outlined.Settings, T("Einstellungen"), tint = hc.mut, modifier = Modifier.size(44.dp).clip(RoundedCornerShape(22.dp)).tap(onSettings).padding(11.dp))
            }
            val next = Scheduler.nextAlarm(all)
            Text(buildNext(next?.second, now), color = hc.mut, fontSize = 15.sp, fontFamily = AppFont, modifier = Modifier.padding(start = 24.dp, top = 4.dp, bottom = 10.dp))
            LazyColumn(Modifier.fillMaxSize(), contentPadding = androidx.compose.foundation.layout.PaddingValues(bottom = 110.dp)) {
                items(list, key = { it.id }) { a -> AlarmItem(a, onEdit = { onEdit(a.id) }) }
            }
        }
        // Neuer Wecker: nur ein oranges Plus, ohne Kreis
        Icon(Icons.Rounded.Add, T("Neuer Wecker"), tint = hc.acc,
            modifier = Modifier.align(Alignment.BottomEnd).padding(end = 18.dp, bottom = 18.dp).size(64.dp).clip(RoundedCornerShape(32.dp)).tap { onEdit(null) }.padding(14.dp))
    }
}

@Composable
private fun buildNext(at: ZonedDateTime?, now: ZonedDateTime): androidx.compose.ui.text.AnnotatedString = androidx.compose.ui.text.buildAnnotatedString {
    if (at == null) { append(T("Kein Wecker aktiv")); return@buildAnnotatedString }
    val mins = Duration.between(now, at).toMinutes().coerceAtLeast(0)
    append(T("Nächster Wecker in") + " ")
    pushStyle(androidx.compose.ui.text.SpanStyle(color = hc.fg))
    append(T("%1\$d Std. %2\$d Min.", (mins / 60).toInt(), (mins % 60).toInt()))
    pop()
}

/** Aktuelle Zeit, minutengenau aktualisiert. */
@Composable
fun rememberNowMinute(): ZonedDateTime {
    var n by remember { mutableStateOf(ZonedDateTime.now()) }
    androidx.compose.runtime.LaunchedEffect(Unit) { while (true) { kotlinx.coroutines.delay(1000); val x = ZonedDateTime.now(); if (x.minute != n.minute) n = x } }
    return n
}

@Composable
private fun AlarmItem(a: Alarm, onEdit: () -> Unit) {
    val ctx = LocalContext.current
    val tick = rememberStrongTick()
    val scope = rememberCoroutineScope()
    val wave = remember { Animatable(0f) }
    var origin by remember { mutableStateOf(Offset.Zero) }
    val colon = remember { Animatable(0f) }
    val on = a.enabled
    val acc = hc.acc; val accL = hc.accL
    Column(
        Modifier.fillMaxWidth()
            .drawBehind {
                // Lange gedrückt: zwei weiche Wellen in der Akzentfarbe, vom Finger aus
                val p = wave.value
                if (p > 0f && p < 1f) for (k in 0..1) {
                    val q = (p * 1.25f - k * 0.25f).coerceIn(0f, 1f); if (q <= 0f || q >= 1f) continue
                    val r = q * size.width * 1.1f + 1f
                    drawCircle(Brush.radialGradient(listOf(Color.Transparent, accL.copy(alpha = 0.35f * (1 - q)), Color.Transparent), origin, r), r, origin)
                }
            }
            .pointerInput(a.id) {
                detectTapGestures(onTap = { onEdit() }, onLongPress = { pos ->
                    origin = pos; tick()
                    val st = Store.get(ctx)   // immer den aktuellen Stand lesen – sonst schaltet ein zweites Halten den alten Zustand erneut
                    val cur = st.alarmsAll.value.firstOrNull { it.id == a.id } ?: a
                    st.setEnabled(a.id, !cur.enabled)
                    scope.launch { wave.snapTo(0f); wave.animateTo(1f, tween(1300)) }
                    scope.launch { colon.snapTo(1f); colon.animateTo(0f, tween(900)) }
                })
            }
            .padding(horizontal = 24.dp, vertical = 10.dp),
    ) {
        val c = if (on) hc.fg else hc.dim
        val colonCol = if (on) acc else hc.dim
        androidx.compose.foundation.layout.Box(Modifier) {
            BigTime(pad2(a.hour), pad2(a.minute), 64.sp, c, colonCol, colonAlpha = 1f, modifier = Modifier.graphicsScaleColon(colon.value))
        }
        val sub = listOf(a.name.ifBlank { null }, Scheduler.daysText(a.days) + if (on) "" else " · " + T("aus")).filterNotNull().joinToString(" · ")
        Text(sub, color = if (on) hc.mut else hc.dim, fontSize = 14.sp, fontFamily = AppFont)
    }
}

/** Kurzes Aufleuchten der Uhrzeit nach dem Umschalten. */
private fun Modifier.graphicsScaleColon(v: Float) = this.graphicsLayer { val sc = 1f + 0.03f * v; scaleX = sc; scaleY = sc; transformOrigin = androidx.compose.ui.graphics.TransformOrigin(0f, 0.5f) }

// ------------------------------------------------------------------ Wecker bearbeiten

private val SNOOZE = listOf(5, 10, 15, 20, 30)

@Composable
fun EditorC(id: String?, onClose: () -> Unit) {
    val ctx = LocalContext.current
    val store = Store.get(ctx)
    val tick = rememberTick()
    val orig = remember(id) { id?.let { store.alarm(it) } ?: Tones.applyDefaults(ctx, store.newAlarm(7, 0)).let { it.copy(snoozeMinutes = if (it.snoozeMinutes in SNOOZE) it.snoozeMinutes else 5) } }
    var a by remember(id) { mutableStateOf(orig) }
    val changed = id == null || a != orig
    var confirmDelete by remember { mutableStateOf(false) }
    BackHandler { onClose() }

    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(bottom = 30.dp)) {
        // Griff oben
        Box(Modifier.fillMaxWidth().padding(top = 10.dp, bottom = 4.dp), contentAlignment = Alignment.Center) {
            Box(Modifier.size(width = 40.dp, height = 4.dp).clip(RoundedCornerShape(2.dp)).background(hc.dim).tap(onClose))
        }
        // Uhrzeit: Stunden und Minuten nach oben/unten ziehen
        Row(Modifier.fillMaxWidth().padding(top = 8.dp), horizontalArrangement = Arrangement.Center, verticalAlignment = Alignment.CenterVertically) {
            Drum(pad2(a.hour)) { d -> a = a.copy(hour = (a.hour + d + 24) % 24); tick() }
            Text(":", color = hc.acc, fontSize = 96.sp, fontWeight = FontWeight(200), fontFamily = AppFont, modifier = Modifier.padding(horizontal = 4.dp))
            Drum(pad2(a.minute)) { d -> a = a.copy(minute = (a.minute + d + 60) % 60); tick() }
        }
        Text(Scheduler.daysText(a.days), color = hc.mut, fontSize = 14.sp, fontFamily = AppFont, textAlign = TextAlign.Center, modifier = Modifier.fillMaxWidth())
        // Tage: nur Buchstaben, gewählte leuchten
        Row(Modifier.fillMaxWidth().padding(top = 12.dp, bottom = 4.dp), horizontalArrangement = Arrangement.Center) {
            for (d in 1..7) {
                val sel = d in a.days
                Box(Modifier.size(44.dp).tap { a = a.copy(days = if (sel) a.days - d else a.days + d); tick() }, contentAlignment = Alignment.Center) {
                    GlowText(Scheduler.dayShort(d).take(1), sel, 19.sp)
                }
            }
        }
        Sec(T("Wecker"))
        CRow(T("Name")) {
            BasicTextField(a.name, { a = a.copy(name = it.take(40)) }, singleLine = true, cursorBrush = SolidColor(hc.acc),
                textStyle = TextStyle(color = hc.fg, fontSize = 15.sp, fontFamily = AppFont, textAlign = TextAlign.End),
                modifier = Modifier.widthIn(min = 120.dp, max = 220.dp),
                decorationBox = { inner -> Box(contentAlignment = Alignment.CenterEnd) { if (a.name.isEmpty()) Text(T("ohne Namen"), color = hc.mut, fontSize = 15.sp, fontFamily = AppFont); inner() } })
        }
        Sec(T("Handy und Uhr"))
        CRow(T("Vibration"), Vib.label(a.vibration), onClick = {
            val n = Vib.ALL[(Vib.ALL.indexOf(a.vibration) + 1) % Vib.ALL.size]; a = a.copy(vibration = n, watchVibration = n, ascending = n == Vib.ANSTEIGEND, watchAscending = n == Vib.ANSTEIGEND); tick()
        })
        CRow(T("Schlummern"), T("%d Min.", a.snoozeMinutes), onClick = { a = a.copy(snoozeMinutes = SNOOZE[(SNOOZE.indexOf(a.snoozeMinutes) + 1) % SNOOZE.size]); tick() })
        Gap(18)
        if (changed) TextAction(T("Speichern")) { store.upsert(a.copy(enabled = true)); onClose() }
        if (id != null) TextAction(T("Löschen"), size = 16.sp, color = hc.mut) { confirmDelete = true }
    }
    if (confirmDelete) AlertDialog(
        onDismissRequest = { confirmDelete = false },
        title = { Text(T("Wecker löschen?")) },
        confirmButton = { TextButton({ store.delete(a.id); confirmDelete = false; onClose() }) { Text(T("Löschen")) } },
        dismissButton = { TextButton({ confirmDelete = false }) { Text(T("Abbrechen")) } },
    )
}

/** Zahl, die man nach oben/unten zieht (oben = mehr). */
@Composable
private fun Drum(text: String, onStep: (Int) -> Unit) {
    var acc by remember { mutableFloatStateOf(0f) }
    Box(Modifier.pointerInput(Unit) {
        val step = 34.dp.toPx()
        detectVerticalDragGestures(onDragEnd = { acc = 0f }) { ch, dy ->
            ch.consume(); acc += dy
            while (acc <= -step) { acc += step; onStep(1) }
            while (acc >= step) { acc -= step; onStep(-1) }
        }
    }.padding(horizontal = 6.dp)) {
        Text(text, color = hc.fg, fontSize = 96.sp, fontWeight = FontWeight(200), fontFamily = AppFont, style = TextStyle(fontFeatureSettings = "tnum"))
    }
}
