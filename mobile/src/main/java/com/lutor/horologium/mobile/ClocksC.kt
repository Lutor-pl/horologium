/*
 * Horologium – Wecker für Handy und Watch
 * © 2026 Lutor. Alle Rechte vorbehalten.
 */
package com.lutor.horologium.mobile

import android.os.SystemClock
import androidx.compose.foundation.gestures.detectVerticalDragGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Flag
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.lutor.horologium.shared.StopwatchLogic
import com.lutor.horologium.shared.T
import com.lutor.horologium.shared.TimerLogic

@Composable
private fun Num(text: String, size: TextUnit, color: Color = hc.fg, weight: Int = 200, modifier: Modifier = Modifier) =
    Text(text, modifier, color = color, fontSize = size, fontWeight = FontWeight(weight), fontFamily = AppFont, maxLines = 1,
        style = TextStyle(fontFeatureSettings = "tnum", lineHeight = size))

@Composable
private fun Ctl(icon: ImageVector, desc: String, big: Boolean = false, onClick: () -> Unit) =
    Icon(icon, desc, tint = if (big) hc.acc else hc.mut, modifier = Modifier.size(if (big) 64.dp else 56.dp).clip(RoundedCornerShape(32.dp)).tap(onClick).padding(if (big) 12.dp else 14.dp))

// ------------------------------------------------------------------ Timer

@Composable
fun TimerPage() {
    val ctx = LocalContext.current
    val st by TimerLogic.state.collectAsStateWithLifecycle()
    val tick = rememberTick()
    val now = rememberFrameTime()
    Column(Modifier.fillMaxSize()) {
        PageTitle(T("Timer"))
        if (!st.running && !st.paused) {
            // Auswahl: nach oben/unten ziehen = ±1 Minute
            val total = (st.totalMs / 60_000L).toInt().coerceAtLeast(1)
            var acc by remember { mutableFloatStateOf(0f) }
            Column(Modifier.fillMaxWidth().weight(1f).pointerInput(Unit) {
                val step = 30.dp.toPx()
                detectVerticalDragGestures(onDragEnd = { acc = 0f }) { ch, dy ->
                    ch.consume(); acc += dy
                    var m = (TimerLogic.state.value.totalMs / 60_000L).toInt()
                    while (acc <= -step) { acc += step; m = (m + 1).coerceAtMost(599); tick() }
                    while (acc >= step) { acc -= step; m = (m - 1).coerceAtLeast(1); tick() }
                    if (m * 60_000L != TimerLogic.state.value.totalMs) TimerLogic.setTotal(ctx, m * 60_000L)
                }
            }, horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.Center) {
                val h = total / 60; val m = total % 60
                Row(verticalAlignment = Alignment.Bottom) {
                    if (h > 0) Num("$h ", 64.sp, hc.dim, 300, Modifier.padding(bottom = 18.dp))
                    Num(if (h > 0) pad2(m) else "$m", 150.sp)
                }
                Text(if (h > 0) T("Std. · Min.") else if (m == 1) T("Minute") else T("Minuten"), color = hc.mut, fontSize = 16.sp, fontWeight = FontWeight.SemiBold, fontFamily = AppFont)
                Gap(36)
                TextAction(T("Start")) { TimerLogic.start(ctx); tick() }
                Gap(60)
            }
        } else {
            val left = st.left(now)
            val run = st.running
            val secF = (left % 1000L) / 1000f
            val beat = if (run) 1f + heart(1f - secF) * 0.6f else 1f
            val mins = left / 60_000L; val secs = (left / 1000L) % 60
            Column(Modifier.fillMaxWidth().weight(1f), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.Center) {
                if (mins > 0) {
                    Num(pad2(secs.toInt()), 44.sp, if (run) hc.acc else hc.mut, 300, Modifier.graphicsLayer { scaleX = beat; scaleY = beat })
                    Num(if (mins >= 60) "${mins / 60}:${pad2((mins % 60).toInt())}" else "$mins", 170.sp, if (run) hc.fg else hc.mut)
                    Text(if (mins == 1L) T("Minute") else T("Minuten"), color = hc.mut, fontSize = 16.sp, fontWeight = FontWeight.SemiBold, fontFamily = AppFont)
                } else {
                    // Letzte Minute: die Sekunden werden groß
                    Num("$secs", 170.sp, if (run) hc.acc else hc.mut, modifier = Modifier.graphicsLayer { scaleX = beat; scaleY = beat })
                    Text(T("Sekunden"), color = hc.mut, fontSize = 16.sp, fontWeight = FontWeight.SemiBold, fontFamily = AppFont)
                }
                Gap(30)
                Row(horizontalArrangement = Arrangement.spacedBy(28.dp), verticalAlignment = Alignment.CenterVertically) {
                    Ctl(Icons.Rounded.Refresh, T("Neu starten")) { TimerLogic.reset(ctx); TimerLogic.start(ctx); tick() }
                    Ctl(if (run) Icons.Rounded.Pause else Icons.Rounded.PlayArrow, if (run) T("Pause") else T("Weiter"), big = true) { if (run) TimerLogic.pause(ctx) else TimerLogic.start(ctx); tick() }
                    Ctl(Icons.Rounded.Close, T("Abbrechen")) { TimerLogic.reset(ctx); tick() }
                }
                Gap(40)
            }
        }
    }
}

// ------------------------------------------------------------------ Stoppuhr

@Composable
fun StopwatchPage() {
    val ctx = LocalContext.current
    androidx.compose.runtime.LaunchedEffect(Unit) { StopwatchLogic.load(ctx) }
    val st by StopwatchLogic.state.collectAsStateWithLifecycle()
    val tick = rememberTick()
    rememberFrameTime(st.running)
    val el = st.elapsed(SystemClock.elapsedRealtime())
    val run = st.running
    Column(Modifier.fillMaxSize()) {
        PageTitle(T("Stoppuhr"))
        // Gleicher Aufbau und gleiche Größen wie beim laufenden Timer; die Runden liegen unten darunter
        Box(Modifier.fillMaxWidth().weight(1f)) {
            Column(Modifier.fillMaxSize(), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.Center) {
                val mins = el / 60_000L; val secs = (el / 1000L) % 60
                val secF = (el % 1000L) / 1000f
                val beat = if (run) 1f + heart(secF) * 0.6f else 1f
                if (mins > 0) {
                    Num(pad2(secs.toInt()), 44.sp, if (run) hc.acc else hc.mut, 300, Modifier.graphicsLayer { scaleX = beat; scaleY = beat })
                    Num(if (mins >= 60) "${mins / 60}:${pad2((mins % 60).toInt())}" else "$mins", 170.sp, if (run) hc.fg else hc.mut)
                    Text(if (mins == 1L) T("Minute") else T("Minuten"), color = hc.mut, fontSize = 16.sp, fontWeight = FontWeight.SemiBold, fontFamily = AppFont)
                } else {
                    // Erste Minute: die Sekunden groß
                    Num("$secs", 170.sp, if (run) hc.acc else hc.mut, modifier = Modifier.graphicsLayer { scaleX = beat; scaleY = beat })
                    Text(T("Sekunden"), color = hc.mut, fontSize = 16.sp, fontWeight = FontWeight.SemiBold, fontFamily = AppFont)
                }
                Gap(30)
                Row(horizontalArrangement = Arrangement.spacedBy(28.dp), verticalAlignment = Alignment.CenterVertically) {
                    if (run) Ctl(Icons.Outlined.Flag, T("Runde")) { StopwatchLogic.lap(ctx); tick() }
                    else Ctl(Icons.Rounded.Refresh, T("Zurücksetzen")) { StopwatchLogic.reset(ctx); tick() }
                    Ctl(if (run) Icons.Rounded.Pause else Icons.Rounded.PlayArrow, if (run) T("Pause") else T("Start"), big = true) { StopwatchLogic.toggle(ctx); tick() }
                }
                Gap(40)
            }
            if (st.laps.isNotEmpty()) {
                val laps = st.laps.mapIndexed { i, t -> t - (if (i == 0) 0L else st.laps[i - 1]) }
                LazyColumn(Modifier.align(Alignment.BottomCenter).fillMaxWidth().height(96.dp)) {
                    itemsIndexed(laps.reversed()) { i, d ->
                        val n = laps.size - i
                        Row(Modifier.fillMaxWidth().padding(horizontal = 24.dp, vertical = 10.dp)) {
                            Text(T("Runde %d", n), color = hc.mut, fontSize = 15.sp, fontFamily = AppFont, modifier = Modifier.weight(1f))
                            Text(StopwatchLogic.fmt(d), color = if (i == 0) hc.acc else hc.fg, fontSize = 15.sp, fontFamily = AppFont, style = TextStyle(fontFeatureSettings = "tnum"))
                        }
                        HorizontalDivider(Modifier.padding(horizontal = 24.dp), color = hc.line)
                    }
                }
            }
        }
    }
}
