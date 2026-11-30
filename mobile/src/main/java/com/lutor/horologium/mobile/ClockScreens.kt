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
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            for (m in listOf(1, 5, 10, 15)) FilterChip(selected = !s.running && s.totalMs == m * 60_000L && !s.paused, onClick = {
                TimerLogic.setTotal(ctx, m * 60_000L)
            }, label = { Text(T("%d Min.", m)) }, enabled = !s.running)
        }
    }
    if (edit) {
        var mins by remember { mutableStateOf((s.totalMs / 60_000).toString()) }
        var secs by remember { mutableStateOf(((s.totalMs / 1000) % 60).toString()) }
        var label by remember { mutableStateOf(s.label) }
        AlertDialog(onDismissRequest = { edit = false }, title = { Text(T("Timer einstellen")) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlinedTextField(mins, { mins = it.filter(Char::isDigit).take(3) }, label = { Text(T("Minuten")) }, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number), modifier = Modifier.weight(1f))
                        OutlinedTextField(secs, { secs = it.filter(Char::isDigit).take(2) }, label = { Text(T("Sekunden")) }, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number), modifier = Modifier.weight(1f))
                    }
                    OutlinedTextField(label, { label = it.take(24) }, label = { Text(T("Bezeichnung")) }, singleLine = true)
                }
            },
            confirmButton = { TextButton(onClick = {
                val ms = ((mins.toLongOrNull() ?: 0) * 60 + (secs.toLongOrNull() ?: 0).coerceAtMost(59)) * 1000
                if (ms > 0) TimerLogic.setTotal(ctx, ms)
                TimerLogic.setLabel(ctx, label.ifBlank { T("Timer") }); edit = false
            }) { Text(T("OK")) } },
            dismissButton = { TextButton(onClick = { edit = false }) { Text(T("Abbrechen")) } })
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
                Text(if (s.running || el == 0L) T("Runde") else T("Zurücksetzen"), fontSize = 16.sp)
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
        // Morgen-Info: im Bett verbracht
        val from = sleep.lastBedFrom; val to = sleep.lastBedTo
        if (from != null && to != null && System.currentTimeMillis() - to < 12 * 3_600_000L) {
            val dur = to - from; val goal = sleep.goalMinutes * 60_000L
            Card(Modifier.fillMaxWidth().then(Modifier), radius = 22) {
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text(T("Guten Morgen · im Bett verbracht"), fontSize = 13.sp, fontWeight = FontWeight.Bold, color = cs.onSurfaceVariant)
                    Row(verticalAlignment = Alignment.Bottom) {
                        Text(SleepManager.fmtDur(dur), fontSize = 30.sp, fontWeight = FontWeight.ExtraBold, modifier = Modifier.weight(1f))
                        Text("${SleepManager.fmtTime(from)} – ${SleepManager.fmtTime(to)}", fontSize = 13.sp, color = cs.onSurfaceVariant)
                    }
                    Bar((dur.toFloat() / goal).coerceIn(0f, 1f))
                    val diff = dur - goal
                    Text(if (kotlin.math.abs(diff) < 5 * 60_000) T("Genau dein Ziel") else if (diff < 0) T("%s unter deinem Ziel", SleepManager.fmtDur(-diff)) else T("%s über deinem Ziel", SleepManager.fmtDur(diff)),
                        fontSize = 13.sp, color = cs.onSurfaceVariant)
                }
            }
        }
        val heroBg = if (dark) cs.surfaceContainer else cs.primary
        val heroFg = if (dark) cs.primary else cs.onPrimary
        val heroMuted = if (dark) cs.onSurfaceVariant else cs.onPrimary.copy(alpha = 0.85f)
        Card(Modifier.fillMaxWidth(), color = heroBg, radius = 26, pad = PaddingValues(horizontal = 20.dp, vertical = 16.dp)) {
            Column {
                val inBed = sleep.bedtimeAt
                if (inBed != null) {
                    Text(T("Im Bett seit"), color = heroMuted, fontSize = 13.sp, fontWeight = FontWeight.SemiBold)
                    Text(SleepManager.fmtTime(inBed), color = heroFg, fontSize = 60.sp, fontWeight = FontWeight.ExtraBold)
                    if (bed != null) Text(T("Noch %1\$s bis zum Wecker um %2\$s", fmtDuration(Duration.between(now, bed.second)), hm.format(bed.second)), color = heroMuted, fontSize = 14.sp)
                } else if (bed != null) {
                    Text(T("Heute ins Bett um"), color = heroMuted, fontSize = 13.sp, fontWeight = FontWeight.SemiBold)
                    Text(hm.format(bed.first), color = heroFg, fontSize = 60.sp, fontWeight = FontWeight.ExtraBold)
                    Text(T("für %1\$s Schlaf bis zum Wecker um %2\$s", goalText(sleep.goalMinutes), hm.format(bed.second)), color = heroMuted, fontSize = 14.sp)
                } else {
                    Text(T("Kein Wecker aktiv"), color = heroFg, fontSize = 22.sp, fontWeight = FontWeight.ExtraBold)
                    Text(T("Stell einen Wecker, dann berechne ich deine Schlafenszeit."), color = heroMuted, fontSize = 14.sp)
                }
            }
        }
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
                if (sleep.reminder) Row(Modifier.padding(vertical = 8.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    for (m in listOf(15, 30, 45, 60)) FilterChip(selected = sleep.reminderBefore == m, onClick = { store.updateSleep { it.copy(reminderBefore = m) } }, label = { Text(T("%d Min.", m)) })
                }
            }
        }
        if (sleep.bedtimeAt == null) Button(onClick = { SleepManager.goToBed(ctx) }, modifier = Modifier.fillMaxWidth().height(56.dp)) {
            Icon(Icons.Outlined.Bedtime, null); Spacer(Modifier.width(8.dp)); Text(T("Ins Bett"))
        } else FilledTonalButton(onClick = { store.updateSleep { it.copy(bedtimeAt = null) }; SleepManager.setDnd(ctx, false) }, modifier = Modifier.fillMaxWidth().height(56.dp)) {
            Text(T("„Ins Bett“ zurücknehmen"))
        }
        if (!SleepManager.hasDndAccess(ctx)) Text(T("Tipp: Erlaube in den Einstellungen den Zugriff auf „Nicht stören“, dann schaltet „Ins Bett“ es automatisch ein."),
            fontSize = 13.sp, color = cs.onSurfaceVariant)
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
fun fmtDuration(d: Duration): String = durText(d.toMinutes().coerceAtLeast(0))

