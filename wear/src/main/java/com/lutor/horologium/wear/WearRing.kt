/*
 * Horologium – Wecker für Handy und Watch
 * © 2026 Lutor. Alle Rechte vorbehalten.
 */
package com.lutor.horologium.wear

import android.content.Context
import android.os.Handler
import android.os.Looper
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.BoxWithConstraintsScope
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.dp
import androidx.wear.compose.material3.Text
import com.lutor.horologium.shared.RingService
import com.lutor.horologium.shared.T
import com.lutor.horologium.shared.TimerLogic
import kotlinx.coroutines.delay

@Composable
private fun BoxWithConstraintsScope.sz(f: Float): TextUnit = with(LocalDensity.current) { (minOf(maxWidth, maxHeight) * f).toSp() }
private fun mmss(ms: Long): String { val t = (ms / 1000).toInt(); return "${t / 60}:${"%02d".format(t % 60)}" }

/** Timer verlängern: Alarm aus, kurz warten (bis der Dienst den Timer zurückgesetzt hat), dann neu starten. */
private fun extendTimer(ctx: Context, ms: Long) {
    TimerSession.overSum += System.currentTimeMillis() - RingService.startedAt
    TimerSession.extSum += ms
    val app = ctx.applicationContext
    RingService.dismiss(app)
    Handler(Looper.getMainLooper()).postDelayed({ TimerLogic.setTotal(app, ms); TimerLogic.start(app) }, 350)
}

/**
 * „Zeit um“: mittig pochend (Antippen = Stopp), oben „Insgesamt“, unten „+1 Min.“.
 * Krone = +30 Sekunden je Schritt; die eingestellte Verlängerung startet nach Antippen.
 */
@Composable
fun TimeUpScreen(ctx: Context) {
    var add by remember { mutableLongStateOf(0L) }
    val fr = remember { FocusRequester() }; CrownFocus(fr)
    val cs = remember { CrownState() }
    val tick = rememberTick()
    val amb = Ambient.on.value
    val now = frameClock(!amb)
    LaunchedEffect(Unit) { if (TimerSession.set == 0L) TimerSession.begin(TimerLogic.state.value.totalMs) }
    BoxWithConstraints(Modifier.fillMaxSize().background(Color.Black)
        .crown(fr, cs, 100f, 350L) { st -> val o = add; add = (add + st * 30_000L).coerceAtLeast(0L); if (add != o) tick() }) {
        val d = minOf(maxWidth, maxHeight)
        val h = if (amb) 0f else heart((now / 1000f) % 1f)
        val over = now - RingService.startedAt
        Text(buildAnnotatedString {
            append(T("Insgesamt") + " ")
            withStyle(SpanStyle(color = C.orange)) { append(mmss(TimerSession.total(over))) }
        }, Modifier.fillMaxWidth().padding(top = d * 0.2f), color = C.text, fontSize = sz(0.05f), fontWeight = FontWeight.Medium, textAlign = TextAlign.Center)
        Text(T("Zeit um"), Modifier.align(Alignment.Center).graphicsLayer { scaleX = 1 + h * .35f; scaleY = 1 + h * .35f }
            .pointerInput(Unit) { detectTapGestures { TimerSession.begin(0); RingService.dismiss(ctx) } }.padding(12.dp),
            color = if (amb) C.ambient else C.orange, fontSize = sz(0.22f), fontWeight = FontWeight.Medium)
        if (add > 0) Text("+" + mmss(add), Modifier.align(Alignment.TopCenter).padding(top = d * 0.72f)
            .pointerInput(add) { detectTapGestures { extendTimer(ctx, add) } }.padding(8.dp),
            color = C.orange, fontSize = sz(0.075f), fontWeight = FontWeight.Medium)
        else Text(T("+1 Min."), Modifier.align(Alignment.TopCenter).padding(top = d * 0.74f)
            .pointerInput(Unit) { detectTapGestures { extendTimer(ctx, 60_000L) } }.padding(8.dp),
            color = C.orange, fontSize = sz(0.085f), fontWeight = FontWeight.Bold, maxLines = 1)
        CrownTicks(cs, amb)
    }
}

private val SNOOZE = listOf(5, 10, 15, 20, 30)

/**
 * „Wecker klingelt“: Name oben, „Wecker“ pochend (Antippen = Aus), darunter die Uhrzeit,
 * unten „Schlummern 5 Min.“; jeder Dreh an der Krone geht eine Stufe weiter (5 → 10 → 15 → 20 → 30).
 */
@Composable
fun AlarmRingScreen(ctx: Context, name: String, time: String) {
    var si by remember { mutableIntStateOf(0) }
    val fr = remember { FocusRequester() }; CrownFocus(fr)
    val cs = remember { CrownState() }
    val tick = rememberTick()
    val amb = Ambient.on.value
    val now = frameClock(!amb)
    var clock by remember { mutableLongStateOf(System.currentTimeMillis()) }
    LaunchedEffect(Unit) { while (true) { clock = System.currentTimeMillis(); delay(10_000) } }
    BoxWithConstraints(Modifier.fillMaxSize().background(Color.Black)
        .crown(fr, cs, 100f, 450L) { _ -> val o = si; si = (si + 1).coerceAtMost(SNOOZE.size - 1); if (si != o) tick() }) {
        val d = minOf(maxWidth, maxHeight)
        val h = if (amb) 0f else heart((now / 1000f) % 1f)
        Text(name, Modifier.fillMaxWidth().padding(top = d * 0.085f).padding(horizontal = d * 0.18f), color = C.grey, fontSize = sz(0.055f), textAlign = TextAlign.Center, maxLines = 1)
        Text(T("Wecker"), Modifier.align(Alignment.TopCenter).padding(top = d * 0.13f).graphicsLayer { scaleX = 1 + h * .35f; scaleY = 1 + h * .35f }
            .pointerInput(Unit) { detectTapGestures { RingService.dismiss(ctx) } }.padding(8.dp),
            color = if (amb) C.ambient else C.orange, fontSize = sz(0.22f), fontWeight = FontWeight.Medium)
        Text(java.time.Instant.ofEpochMilli(clock).atZone(java.time.ZoneId.systemDefault()).toLocalTime().format(com.lutor.horologium.shared.clockFormatterPadded()),
            Modifier.fillMaxWidth().padding(top = d * 0.41f), color = if (amb) C.ambient else C.text, fontSize = sz(0.2f), fontWeight = FontWeight.Normal, textAlign = TextAlign.Center)
        // Schlummern groß in zwei Zeilen, damit es auf den runden Bildschirm passt
        val f9 = sz(0.09f); val f10 = sz(0.1f)
        androidx.compose.foundation.layout.Column(Modifier.align(Alignment.TopCenter).padding(top = d * 0.67f)
            .pointerInput(si) { detectTapGestures { RingService.snoozeMinutes = SNOOZE[si]; RingService.snooze(ctx) } }.padding(4.dp),
            horizontalAlignment = Alignment.CenterHorizontally) {
            Text(T("Schlummern"), color = C.orange, fontSize = f9, fontWeight = FontWeight.Bold, maxLines = 1, lineHeight = f10)
            Text(T("%d Min.", SNOOZE[si]), color = C.text, fontSize = f9, fontWeight = FontWeight.Medium, maxLines = 1, lineHeight = f10)
        }
        CrownTicks(cs, amb)
    }
    @Suppress("UNUSED_VARIABLE") val u = time
}
