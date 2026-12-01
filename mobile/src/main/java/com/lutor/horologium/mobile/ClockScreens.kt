@file:OptIn(androidx.compose.foundation.ExperimentalFoundationApi::class)
/*
 * Horologium – Wecker für Handy und Watch
 * © 2026 Lutor. Alle Rechte vorbehalten.
 */
package com.lutor.horologium.mobile

import com.lutor.horologium.shared.T
import com.lutor.horologium.shared.durText
import com.lutor.horologium.shared.clockFormatter
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.material.icons.filled.Add
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Pause
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.outlined.Bedtime
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.lutor.horologium.shared.SleepManager
import com.lutor.horologium.shared.StopwatchLogic
import com.lutor.horologium.shared.Store
import com.lutor.horologium.shared.TimerLogic
import com.lutor.horologium.shared.fmtTimer
import kotlinx.coroutines.delay
import java.time.Duration
import java.time.format.DateTimeFormatter

// ------------------------------------------------------------------ Timer

@Composable
fun TimerScreen() {
    val ctx = LocalContext.current
    val s by TimerLogic.state.collectAsStateWithLifecycle()
    var tick by remember { mutableLongStateOf(System.currentTimeMillis()) }
    LaunchedEffect(s.running) { while (s.running) { tick = System.currentTimeMillis(); delay(200) } }
    val left = s.left(tick)
    val frac = if (s.totalMs > 0) (left.toFloat() / s.totalMs).coerceIn(0f, 1f) else 0f
    var edit by remember { mutableStateOf(false) }
    var addPreset by remember { mutableStateOf(false) }
    val ring = cs.primary; val track = cs.surfaceContainerHighest

    Column(Modifier.fillMaxSize().windowInsetsPadding(WindowInsets.safeDrawing).verticalScroll(rememberScrollState()).padding(horizontal = 18.dp, vertical = 12.dp),
        verticalArrangement = Arrangement.spacedBy(18.dp), horizontalAlignment = Alignment.CenterHorizontally) {
        ScreenTitle(T("Timer"), Modifier.fillMaxWidth())
        Box(Modifier.size(260.dp).clip(RoundedCornerShape(130.dp)).clickable(enabled = !s.running, role = Role.Button) { edit = true }, contentAlignment = Alignment.Center) {
            Canvas(Modifier.fillMaxSize().padding(8.dp)) {
                val st = Stroke(16.dp.toPx(), cap = StrokeCap.Round)
                drawArc(track, 0f, 360f, false, style = st)
                drawArc(ring, -90f, 360f * frac, false, style = st)
            }
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                Text(s.label, fontSize = 13.sp, fontWeight = FontWeight.Bold, color = cs.onSurfaceVariant)
                Text(fmtTimer(left), fontSize = 52.sp, fontWeight = FontWeight.ExtraBold)
                Text(T("von %s", fmtTimer(s.totalMs)), fontSize = 13.sp, color = cs.onSurfaceVariant)
            }
        }
        Row(horizontalArrangement = Arrangement.spacedBy(12.dp), verticalAlignment = Alignment.CenterVertically) {
            FilledTonalButton(onClick = { TimerLogic.addMinute(ctx) }, modifier = Modifier.height(52.dp)) { Text(T("+1 Min.")) }
            Button(onClick = { if (s.running) TimerLogic.pause(ctx) else TimerLogic.start(ctx) }, modifier = Modifier.width(120.dp).height(64.dp), shape = RoundedCornerShape(32.dp)) {
                Icon(if (s.running) Icons.Filled.Pause else Icons.Filled.PlayArrow, if (s.running) T("Pause") else T("Start"), Modifier.size(28.dp))
            }
            FilledTonalButton(onClick = { TimerLogic.reset(ctx) }, modifier = Modifier.height(52.dp)) { Text(T("Reset")) }
        }
        // Schnellwahl: große Kacheln in zwei Reihen, danach eigene Zeiten und die Plus-Kachel
        val store = Store.get(ctx)
        var custom by remember { mutableStateOf((store.getString("timerPresets") ?: "").split(",").mapNotNull { it.toLongOrNull() }) }
        fun saveCustom(l: List<Long>) { custom = l; store.putString("timerPresets", l.joinToString(",")) }
        var removePreset by remember { mutableStateOf<Long?>(null) }
        val presets: List<Pair<Long, Boolean>> = listOf(1L, 5L, 10L, 15L).map { it * 60_000L to false } + custom.map { it to true }
        Column(Modifier.fillMaxWidth().widthIn(max = 460.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            for (row in (presets.map { it as Pair<Long, Boolean>? } + listOf(null)).chunked(2)) Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                for (p in row) {
                    if (p == null) {
                        // Plus-Kachel: eigene Zeit eintragen
                        Box(Modifier.weight(1f).height(76.dp).clip(RoundedCornerShape(22.dp))
                            .border(2.dp, cs.outlineVariant, RoundedCornerShape(22.dp))
                            .clickable(enabled = !s.running) { addPreset = true }, contentAlignment = Alignment.Center) {
                            Icon(Icons.Filled.Add, T("Eigene Zeit"), Modifier.size(30.dp), tint = cs.primary)
                        }
                    } else {
                        val (ms, isCustom) = p
                        val sel = !s.running && s.totalMs == ms && !s.paused
                        Box(Modifier.weight(1f).height(76.dp).clip(RoundedCornerShape(22.dp))
                            .background(if (sel) cs.primaryContainer else cs.surfaceContainer)
                            .combinedClickable(enabled = !s.running, onLongClick = { if (isCustom) removePreset = ms }) { TimerLogic.setTotal(ctx, ms) },
                            contentAlignment = Alignment.Center) {
                            Text(presetText(ms), fontSize = 22.sp, fontWeight = FontWeight.ExtraBold,
                                color = if (s.running) cs.onSurfaceVariant.copy(alpha = 0.5f) else if (sel) cs.onPrimaryContainer else cs.onSurface)
                        }
                    }
                }
                if (row.size == 1) Spacer(Modifier.weight(1f))
            }
        }
        if (addPreset) TimeEntryDialog(title = T("Eigene Zeit"), initialMs = 0L, confirm = T("Hinzufügen"), onDismiss = { addPreset = false }) { ms ->
            if (ms !in custom) saveCustom((custom + ms).takeLast(6)); TimerLogic.setTotal(ctx, ms); addPreset = false
        }
        removePreset?.let { ms ->
            AlertDialog(onDismissRequest = { removePreset = null }, title = { Text(T("Zeit entfernen?")) }, text = { Text(presetText(ms)) },
                confirmButton = { TextButton(onClick = { saveCustom(custom - ms); removePreset = null }) { Text(T("Löschen")) } },
                dismissButton = { TextButton(onClick = { removePreset = null }) { Text(T("Abbrechen")) } })
        }
        Spacer(Modifier.height(60.dp))
    }
    if (edit) TimeEntryDialog(title = T("Timer einstellen"), initialMs = s.totalMs, confirm = T("OK"), onDismiss = { edit = false }) { ms ->
        TimerLogic.setTotal(ctx, ms); edit = false
    }
}

// ------------------------------------------------------------------ Stoppuhr

@Composable
fun StopwatchScreen() {
    val ctx = LocalContext.current
    LaunchedEffect(Unit) { StopwatchLogic.load(ctx) }
    val s by StopwatchLogic.state.collectAsStateWithLifecycle()
    var tick by remember { mutableLongStateOf(android.os.SystemClock.elapsedRealtime()) }
    LaunchedEffect(s.running) { while (s.running) { tick = android.os.SystemClock.elapsedRealtime(); delay(31) } }
    val el = s.elapsed(if (s.running) tick else android.os.SystemClock.elapsedRealtime())
    val txt = StopwatchLogic.fmt(el)
    Column(Modifier.fillMaxSize().windowInsetsPadding(WindowInsets.safeDrawing).padding(horizontal = 18.dp, vertical = 12.dp), verticalArrangement = Arrangement.spacedBy(16.dp)) {
        ScreenTitle(T("Stoppuhr"))
        Column(Modifier.fillMaxWidth().padding(top = 20.dp), horizontalAlignment = Alignment.CenterHorizontally) {
            Text(buildAnnotatedString {
                append(txt.substringBeforeLast(","))
                withStyle(SpanStyle(fontSize = 40.sp)) { append("," + txt.substringAfterLast(",")) }
            }, fontSize = 72.sp, fontWeight = FontWeight.ExtraBold, color = cs.primary)
            Text(if (txt.count { it == ':' } > 1) T("Stunden · Minuten · Sekunden") else T("Minuten · Sekunden"), fontSize = 13.sp, color = cs.onSurfaceVariant)
        }
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(12.dp, Alignment.CenterHorizontally)) {
            FilledTonalButton(onClick = { if (s.running) StopwatchLogic.lap(ctx) else StopwatchLogic.reset(ctx) }, modifier = Modifier.width(140.dp).height(60.dp)) {
                Text(if (s.running || el == 0L) T("Runde") else T("Reset"), fontSize = 16.sp)
            }
            Button(onClick = { StopwatchLogic.toggle(ctx) }, modifier = Modifier.width(140.dp).height(60.dp)) {
                Text(if (s.running) T("Pause") else if (el > 0) T("Weiter") else T("Start"), fontSize = 16.sp)
            }
        }
        if (s.laps.isNotEmpty()) Card(Modifier.fillMaxWidth(), pad = PaddingValues(horizontal = 18.dp, vertical = 4.dp)) {
            LazyColumn {
                val laps = s.laps.mapIndexed { i, t -> t - (if (i == 0) 0 else s.laps[i - 1]) }
                itemsIndexed(laps.reversed()) { i, d ->
                    Row(Modifier.fillMaxWidth().height(44.dp), verticalAlignment = Alignment.CenterVertically) {
                        Text(T("Runde %d", laps.size - i), color = cs.onSurfaceVariant, fontWeight = FontWeight.SemiBold, modifier = Modifier.weight(1f))
                        Text(StopwatchLogic.fmt(d), fontWeight = FontWeight.Bold)
                    }
                    if (i < laps.lastIndex) HorizontalDivider(color = cs.outlineVariant)
                }
            }
        }
    }
}

// ------------------------------------------------------------------ Schlaf

@Composable
fun SleepScreen() {
    val ctx = LocalContext.current
    val store = Store.get(ctx)
    val sleep by store.sleep.collectAsStateWithLifecycle()
    val alarms by store.alarmsAll.collectAsStateWithLifecycle()
    val now = rememberNow()
    val bed = remember(sleep, alarms, now) { SleepManager.bedtimeFor(ctx) }
    val hm = clockFormatter()
    val dark = isDark()
    Column(Modifier.fillMaxSize().windowInsetsPadding(WindowInsets.safeDrawing).verticalScroll(rememberScrollState()).padding(horizontal = 18.dp, vertical = 12.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)) {
        ScreenTitle(T("Schlaf"))
        Card(Modifier.fillMaxWidth(), pad = PaddingValues(horizontal = 16.dp, vertical = 8.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f)) {
                    Text(T("Schlafziel"), fontSize = 15.sp, fontWeight = FontWeight.Bold)
                    Text(T("Wie lange du schlafen willst"), fontSize = 13.sp, color = cs.onSurfaceVariant)
                }
                Stepper("−", T("Schlafziel verkürzen")) { store.updateSleep { it.copy(goalMinutes = (it.goalMinutes - 15).coerceAtLeast(240)) } }
                Text(goalText(sleep.goalMinutes), fontSize = 17.sp, fontWeight = FontWeight.ExtraBold, textAlign = TextAlign.Center, modifier = Modifier.width(84.dp))
                Stepper("+", T("Schlafziel verlängern")) { store.updateSleep { it.copy(goalMinutes = (it.goalMinutes + 15).coerceAtMost(720)) } }
            }
        }
        Card(Modifier.fillMaxWidth(), pad = PaddingValues(horizontal = 16.dp, vertical = 4.dp)) {
            Column {
                SettingRow(T("Erinnerung"), T("%d Min. vorher · auf Handy und Watch", sleep.reminderBefore), divider = sleep.reminder,
                    trailing = { Switch(sleep.reminder, { v -> store.updateSleep { it.copy(reminder = v) } }) })
                if (sleep.reminder) Row(Modifier.fillMaxWidth().padding(vertical = 8.dp), horizontalArrangement = Arrangement.SpaceBetween) {
                    for (m in listOf(15, 30, 45)) FilterChip(selected = sleep.reminderBefore == m, onClick = { store.updateSleep { it.copy(reminderBefore = m) } }, label = { Text(T("%d Min.", m)) })
                }
            }
        }
        Spacer(Modifier.height(80.dp))
    }
}

@Composable
private fun Stepper(sym: String, desc: String, onClick: () -> Unit) =
    FilledTonalButton(onClick = onClick, modifier = Modifier.size(44.dp), contentPadding = PaddingValues(0.dp)) { Text(sym, fontSize = 22.sp, fontWeight = FontWeight.Bold) }

@Composable
fun Bar(frac: Float) {
    Box(Modifier.fillMaxWidth().height(10.dp).clip(RoundedCornerShape(5.dp)).background(cs.surfaceContainerHighest)) {
        Box(Modifier.fillMaxWidth(frac).height(10.dp).clip(RoundedCornerShape(5.dp)).background(cs.primary))
    }
}

fun goalText(min: Int) = durText(min.toLong())

/** Zeiteingabe: oben Std. / Min. / Sek., unten bündig „Abbrechen“ und „Hinzufügen“. */
@Composable
fun TimeEntryDialog(title: String, initialMs: Long, confirm: String, onDismiss: () -> Unit, onConfirm: (Long) -> Unit) {
    val total = initialMs / 1000
    var h by remember { mutableStateOf(if (total >= 3600) (total / 3600).toString() else "") }
    var m by remember { mutableStateOf(if (total > 0) ((total / 60) % 60).toString() else "") }
    var sec by remember { mutableStateOf(if (total > 0) (total % 60).toString() else "") }
    androidx.compose.ui.window.Dialog(onDismissRequest = onDismiss) {
        Column(Modifier.fillMaxWidth().clip(RoundedCornerShape(28.dp)).background(cs.surfaceContainerHigh).padding(20.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp)) {
            Text(title, fontSize = 22.sp, fontWeight = FontWeight.Bold)
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                @Composable fun field(v: String, max: Int, label: String, set: (String) -> Unit) =
                    OutlinedTextField(v, { set(it.filter(Char::isDigit).take(max)) }, label = { Text(label, maxLines = 1) }, singleLine = true,
                        textStyle = androidx.compose.ui.text.TextStyle(fontSize = 22.sp, fontWeight = FontWeight.Bold, textAlign = TextAlign.Center),
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number), modifier = Modifier.weight(1f))
                field(h, 2, T("Std."), { h = it }); Text("/", fontSize = 22.sp, color = cs.onSurfaceVariant)
                field(m, 2, T("Min."), { m = it }); Text("/", fontSize = 22.sp, color = cs.onSurfaceVariant)
                field(sec, 2, T("Sek."), { sec = it })
            }
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                FilledTonalButton(onClick = onDismiss, modifier = Modifier.weight(1f).height(52.dp)) { Text(T("Abbrechen"), fontWeight = FontWeight.Bold) }
                Button(onClick = {
                    val ms = ((h.toLongOrNull() ?: 0) * 3600 + (m.toLongOrNull() ?: 0).coerceAtMost(59) * 60 + (sec.toLongOrNull() ?: 0).coerceAtMost(59)) * 1000
                    if (ms >= 1000) onConfirm(ms) else onDismiss()
                }, modifier = Modifier.weight(1f).height(52.dp)) { Text(confirm, fontWeight = FontWeight.Bold) }
            }
        }
    }
}

/** „5 Min.“ oder „1:30 Min.“ für die Timer-Kacheln. */
fun presetText(ms: Long): String {
    val sec = ms / 1000; val m = sec / 60; val r = sec % 60
    if (m >= 60) return "${m / 60}:%02d:%02d".format(m % 60, r)
    return if (r == 0L) T("%d Min.", m.toInt()) else T("%s Min.", "$m:%02d".format(r))
}
fun fmtDuration(d: Duration): String = durText(d.toMinutes().coerceAtLeast(0))

