/*
 * Horologium – Wecker für Handy und Watch
 * © 2026 Lutor. Alle Rechte vorbehalten.
 */
package com.lutor.horologium.mobile

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.gestures.detectVerticalDragGestures
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.boundsInParent
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.lutor.horologium.shared.RingState
import com.lutor.horologium.shared.Scheduler
import com.lutor.horologium.shared.Store
import com.lutor.horologium.shared.T
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import java.time.LocalTime

private val SNZ = listOf(5, 10, 15, 20, 30)

/**
 * Klingel-Bildschirm: oben der Name, groß die Uhrzeit (Ziffern pochen im Herzschlag-Takt, der Doppelpunkt
 * bleibt ruhig), darunter „Wecker“ (antippen = aus), unten „Schlummern 5 Min.“ (wischen = 5–30, antippen = schlummern).
 */
@Composable
fun RingScreenC(s: RingState, onDismiss: () -> Unit, onSnooze: (Int) -> Unit, onPlusMinute: () -> Unit, onGone: () -> Unit) {
    val ctx = LocalContext.current
    val tick = rememberTick()
    val scope = rememberCoroutineScope()
    val timer = s.kind == Scheduler.KIND_TIMER
    val base = remember(s.id) { Store.get(ctx).alarm(s.id)?.snoozeMinutes?.let { m -> SNZ.indexOfFirst { it >= m }.takeIf { it >= 0 } } ?: 0 }
    var si by remember(s.id) { mutableIntStateOf(base) }
    val t0 = remember(s.id) { System.currentTimeMillis() }
    val now = rememberFrameTime()
    val el = (now - t0) / 1000f
    val bpm = 56f + 16f * (el / 60f).coerceAtMost(1f)
    val per = 60f / bpm
    val h = heart((el % per) / per)
    val waves = remember { Animatable(0f) }
    val dark = remember { Animatable(0f) }
    var out by remember { mutableStateOf(false) }
    var origin by remember { mutableStateOf(Offset.Zero) }
    val acc = hc.acc; val accL = hc.accL

    BoxWithConstraints(Modifier.fillMaxSize().drawBehind {
        // Schlummern bestätigt: zwei Wellen laufen von der Zahl aus über den Bildschirm
        val p = waves.value
        if (p > 0f && p < 1f) for (k in 0..1) {
            val q = (p * 1.3f - k * 0.3f).coerceIn(0f, 1f); if (q <= 0f || q >= 1f) continue
            val r = q * size.height * 1.1f + 1f
            drawCircle(Brush.radialGradient(listOf(Color.Transparent, accL.copy(alpha = 0.45f * (1 - q)), Color.Transparent), origin, r), r, origin)
        }
    }) {
        val fade = 1f - dark.value
        // Name oben
        Text(s.title, color = hc.mut, fontSize = 18.sp, fontWeight = FontWeight.SemiBold, fontFamily = AppFont, textAlign = TextAlign.Center,
            modifier = Modifier.fillMaxWidth().padding(top = maxHeight * 0.13f).graphicsLayer { alpha = fade })
        Column(Modifier.align(Alignment.Center).graphicsLayer { alpha = fade }, horizontalAlignment = Alignment.CenterHorizontally) {
            if (timer) {
                Text("0:00", color = hc.fg, fontSize = 120.sp, fontWeight = FontWeight(200), fontFamily = AppFont)
            } else {
                val lt = LocalTime.now(); val sc = 1f + h * 0.45f
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Digits(pad2(lt.hour), sc, 1f)
                    Text(":", color = acc, fontSize = 128.sp, fontWeight = FontWeight(200), fontFamily = AppFont, modifier = Modifier.padding(horizontal = 4.dp))
                    Digits(pad2(lt.minute), sc, 0f)
                }
            }
            Text(if (timer) T("Zeit um") else T("Wecker"), color = acc, fontSize = 30.sp, fontWeight = FontWeight.SemiBold, fontFamily = AppFont,
                modifier = Modifier.padding(top = 28.dp).graphicsLayer { val k = 1f + h * 0.35f; scaleX = k; scaleY = k; alpha = (0.75f + h * 1.1f).coerceAtMost(1f) }
                    .tap { if (!out) { tick(); out = true; scope.launch { dark.animateTo(1f, tween(600)); onDismiss(); onGone() } } }
                    .padding(horizontal = 30.dp, vertical = 10.dp))
        }
        // Unten: Schlummern (Wecker) bzw. +1 Min. (Timer)
        var dragAcc by remember { mutableFloatStateOf(0f) }
        Box(Modifier.align(Alignment.BottomCenter).padding(bottom = maxHeight * 0.1f).graphicsLayer { alpha = fade }) {
            if (timer) Text("+1 Min.", color = hc.mut, fontSize = 23.sp, fontWeight = FontWeight.SemiBold, fontFamily = AppFont,
                modifier = Modifier.tap { tick(); onPlusMinute(); onGone() }.padding(horizontal = 30.dp, vertical = 16.dp))
            else Row(Modifier
                .onGloballyPositioned { }
                .pointerInput(Unit) {
                    val step = 40.dp.toPx()
                    detectVerticalDragGestures(onDragEnd = { dragAcc = 0f }) { ch, dy ->
                        ch.consume(); dragAcc += dy
                        while (dragAcc <= -step) { dragAcc += step; if (si < SNZ.size - 1) { si++; tick() } }
                        while (dragAcc >= step) { dragAcc -= step; if (si > 0) { si--; tick() } }
                    }
                }
                .pointerInput(Unit) {
                    detectTapGestures { p ->
                        if (out) return@detectTapGestures
                        out = true; tick()
                        // Wellen von der Zahl aus, alles wird dunkel und der Ton verstummt – kein weiterer Text
                        scope.launch { waves.snapTo(0f); waves.animateTo(1f, tween(1500, easing = LinearEasing)) }
                        scope.launch { dark.animateTo(1f, tween(1600)); onSnooze(SNZ[si]); delay(300); onGone() }
                    }
                }
                .padding(horizontal = 30.dp, vertical = 16.dp), verticalAlignment = Alignment.CenterVertically) {
                Text(T("Schlummern"), color = hc.mut, fontSize = 23.sp, fontWeight = FontWeight.SemiBold, fontFamily = AppFont)
                Box(Modifier.width(46.dp).onGloballyPositioned { c -> val b = c.boundsInParent(); origin = Offset(0f, 0f) + b.center }, contentAlignment = Alignment.Center) {
                    Text("${SNZ[si]}", color = if (si != base) acc else hc.fg, fontSize = 23.sp, fontWeight = FontWeight.SemiBold, fontFamily = AppFont, style = TextStyle(fontFeatureSettings = "tnum"))
                }
                Text(T("Min."), color = hc.fg, fontSize = 23.sp, fontWeight = FontWeight.SemiBold, fontFamily = AppFont)
            }
        }
        // Abdunkeln bis schwarz
        if (dark.value > 0f) Box(Modifier.fillMaxSize().graphicsLayer { alpha = dark.value }.background(Color.Black))
    }
}

/** Ziffern, die vom Doppelpunkt weg nach außen pochen. */
@Composable
private fun Digits(t: String, sc: Float, originX: Float) =
    Text(t, color = hc.fg, fontSize = 128.sp, fontWeight = FontWeight(200), fontFamily = AppFont, style = TextStyle(fontFeatureSettings = "tnum"),
        modifier = Modifier.graphicsLayer { scaleX = sc; scaleY = sc; transformOrigin = androidx.compose.ui.graphics.TransformOrigin(originX, 0.55f) })
