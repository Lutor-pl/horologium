/*
 * Horologium – Wecker für Handy und Watch
 * © 2026 Lutor. Alle Rechte vorbehalten.
 *
 * Design „C“ (Dezember 2026): schwarz, dünne Schrift, Orange als einzige Akzentfarbe.
 * Startseite mit vier Seiten (Wecker · Timer · Stoppuhr · Weltzeit), Bedienung über Krone, Wischen,
 * Doppeltippen und langes Drücken – ohne Kacheln und ohne Hinweistexte.
 */
package com.lutor.horologium.wear

import android.os.Build
import android.view.HapticFeedbackConstants
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.Canvas
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.graphics.toArgb
import androidx.compose.foundation.background
import androidx.compose.foundation.focusable
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.gestures.detectVerticalDragGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.BoxWithConstraintsScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Pause
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameMillis
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.input.rotary.onRotaryScrollEvent
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.compose.currentStateAsState
import androidx.wear.compose.foundation.pager.HorizontalPager
import androidx.wear.compose.foundation.pager.rememberPagerState
import androidx.wear.compose.material3.Icon
import androidx.wear.compose.material3.Text
import com.lutor.horologium.shared.Alarm
import com.lutor.horologium.shared.StopwatchLogic
import com.lutor.horologium.shared.Store
import com.lutor.horologium.shared.T
import com.lutor.horologium.shared.TimerLogic
import com.lutor.horologium.shared.clockFormatterPadded
import kotlinx.coroutines.delay
import java.time.Instant
import java.time.ZoneId
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.exp
import kotlin.math.floor
import kotlin.math.max
import kotlin.math.min
import kotlin.math.pow
import kotlin.math.sign
import kotlin.math.sin
import kotlin.math.sqrt

// ------------------------------------------------------------------ Farben und Grundbausteine

object C {
    /** Akzentfarbe – kommt vom Handy (Einstellungen → Akzentfarbe), Standard Orange. */
    var accent by mutableStateOf(Color(0xFFFF8C32))
    val orange: Color get() = accent
    /** Hellere Variante für Wellen und Schein. */
    val orangeLight: Color get() = androidx.compose.ui.graphics.lerp(accent, Color.White, 0.28f)
    val text = Color(0xFFE8EAF2)
    val grey = Color(0xFF8A90A0)
    val dim = Color(0xFF4A505C)
    val ambient = Color(0xFF9AA3B8)
    val pausedText = Color(0xFFB8BDC9)
}

/** Herzschlag „ba-dum“: kräftiger und schwächerer Schlag; p = 0..1 innerhalb einer Sekunde. */
fun heart(p: Float): Float {
    fun g(c: Float) = exp(-((p - c) / 0.055f).pow(2))
    return 0.22f * g(0.08f) + 0.12f * g(0.30f)
}

private fun smooth(t: Float) = t.coerceIn(0f, 1f).let { it * it * (3 - 2 * it) }
private fun pad2(n: Int) = "%02d".format(n)
private fun mmss(ms: Long): String { val t = (ms / 1000).toInt(); return "${t / 60}:${pad2(t % 60)}" }

/** Größe relativ zum Display: d * f als sp. */
@Composable
private fun BoxWithConstraintsScope.sz(f: Float): TextUnit = with(LocalDensity.current) { (minOf(maxWidth, maxHeight) * f).toSp() }

@Composable
private fun dsz(d: Dp, f: Float): TextUnit = with(LocalDensity.current) { (d * f).toSp() }

/** Uhrzeit in Millisekunden, die bei jedem Bild neu gelesen wird – nur solange [active]. */
@Composable
fun frameClock(active: Boolean): Long = produceState(System.currentTimeMillis(), active) {
    value = System.currentTimeMillis()
    while (active) { withFrameMillis { }; value = System.currentTimeMillis() }
}.value

/** Kurzer, feiner Vibrations-Tick (Krone, Stufen). */
@Composable
fun rememberTick(): () -> Unit {
    val view = LocalView.current
    return remember(view) {
        {
            val c = if (Build.VERSION.SDK_INT >= 34) HapticFeedbackConstants.SEGMENT_FREQUENT_TICK else HapticFeedbackConstants.CLOCK_TICK
            view.performHapticFeedback(c)
        }
    }
}

/** Kräftigere Bestätigung (Ein/Aus, Speichern). Muster in Millisekunden: aus, an, aus, an … */
fun buzz(ctx: android.content.Context, vararg pattern: Long) {
    val v = if (Build.VERSION.SDK_INT >= 31) ctx.getSystemService(android.os.VibratorManager::class.java).defaultVibrator
            else @Suppress("DEPRECATION") ctx.getSystemService(android.os.Vibrator::class.java)
    runCatching { v?.vibrate(android.os.VibrationEffect.createWaveform(longArrayOf(0L, *pattern), -1)) }
}

// ------------------------------------------------------------------ Krone

/** Stand der Kronen-Striche (Verschiebung und Zeitpunkt der letzten Drehung). */
class CrownState { var off by mutableFloatStateOf(0f); var t by mutableLongStateOf(0L); var acc = 0f; var lock = 0L }

/**
 * Krone auswerten: Drehung sammeln, ab [threshold] Pixeln eine Stufe auslösen, danach [lockMs] sperren
 * (ein kräftiger Dreh ergibt so genau eine Stufe). Die Striche am Rand bewegen sich bei jeder Drehung mit.
 */
fun Modifier.crown(fr: FocusRequester, cs: CrownState, threshold: Float, lockMs: Long, onStep: (Int) -> Unit): Modifier {
    // Zähler und Sperre liegen in [cs], damit sie Neuzeichnungen überstehen
    return this.onRotaryScrollEvent { e ->
        val now = System.currentTimeMillis()
        cs.off += e.verticalScrollPixels * 0.05f; cs.t = now
        if (now < cs.lock) cs.acc = 0f
        else { cs.acc += e.verticalScrollPixels; if (abs(cs.acc) >= threshold) { onStep(sign(cs.acc).toInt()); cs.acc = 0f; cs.lock = now + lockMs } }
        true
    }.focusRequester(fr).focusable()
}

/** Holt den Fokus für die Krone, sobald [active] wahr wird. */
@Composable
fun CrownFocus(fr: FocusRequester, active: Boolean = true) {
    LaunchedEffect(active) { if (active) { delay(50); runCatching { fr.requestFocus() } } }
}

/** Gewölbte Striche neben der Krone (rechts), sichtbar während und kurz nach dem Drehen. */
@Composable
fun CrownTicks(cs: CrownState, ambient: Boolean) {
    val now = frameClock(System.currentTimeMillis() - cs.t < 900 && !ambient)
    val age = now - cs.t
    if (ambient || age > 900) return
    val fade = if (age < 500) 1f else 1f - (age - 500) / 400f
    // Kurze Striche schmiegen sich außen an den Rand neben der Krone (nicht nach innen) und laufen beim Drehen mit
    Canvas(Modifier.fillMaxSize()) {
        val cx = size.width / 2f; val cy = size.height / 2f; val r = size.minDimension / 2f
        val sp = 7f; val off = ((cs.off * 2) % sp + sp) % sp
        var p = -42f
        while (p <= 42f) {
            val a = Math.toRadians((p + off).toDouble()).toFloat()
            val c = cos(a * 2.1f).coerceAtLeast(0f)            // in der Mitte (3 Uhr) am kräftigsten
            if (c > 0.02f) {
                val ro = r - 2.5f; val ri = ro - r * (0.035f + 0.04f * c)
                val ux = cos(a); val uy = sin(a)
                drawLine(Brush.linearGradient(listOf(C.orange, C.orange.copy(alpha = 0f)), Offset(cx + ro * ux, cy + ro * uy), Offset(cx + ri * ux, cy + ri * uy)),
                    Offset(cx + ro * ux, cy + ro * uy), Offset(cx + ri * ux, cy + ri * uy), strokeWidth = r * (0.006f + 0.012f * c), cap = StrokeCap.Round,
                    alpha = (c.pow(1.3f) * fade).coerceIn(0f, 1f))
            }
            p += sp
        }
    }
}

// ------------------------------------------------------------------ Timer-Sitzung (für „Insgesamt“)

/** Merkt sich eingestellte Zeit, Verlängerungen und überzogene Zeit eines Timer-Durchlaufs. */
object TimerSession {
    var set = 0L; var extSum = 0L; var overSum = 0L
    fun begin(ms: Long) { set = ms; extSum = 0L; overSum = 0L }
    fun total(currentOver: Long) = (if (set > 0) set else TimerLogic.state.value.totalMs) + extSum + overSum + currentOver
}

// ------------------------------------------------------------------ Startseite

private const val PAGES = 4

@Composable
fun HomePager(openTab: String?, consumed: () -> Unit, edit: (String) -> Unit) {
    val ps = rememberPagerState { PAGES }
    LaunchedEffect(openTab) {
        when (openTab) { "timer" -> ps.scrollToPage(1); "stopwatch" -> ps.scrollToPage(2); "world" -> ps.scrollToPage(3); "home" -> ps.scrollToPage(0) }
        if (openTab != null) consumed()
    }
    Box(Modifier.fillMaxSize().background(Color.Black)) {
        HorizontalPager(state = ps, modifier = Modifier.fillMaxSize()) { page ->
            val current = ps.currentPage == page
            when (page) {
                0 -> AlarmPage(current, edit)
                1 -> TimerPage(current)
                2 -> StopwatchPage(current)
                else -> WorldPage(current)
            }
        }
        if (!Ambient.on.value) PageDots(ps.currentPage, PAGES)
    }
}

@Composable
private fun PageDots(page: Int, n: Int) = BoxWithConstraints(Modifier.fillMaxSize()) {
    val d = minOf(maxWidth, maxHeight)
    Row(Modifier.align(Alignment.TopCenter).padding(top = d * 0.915f), horizontalArrangement = Arrangement.spacedBy(d * 0.035f)) {
        repeat(n) { k ->
            val s = if (k == page) d * 0.022f else d * 0.016f
            Box(Modifier.size(s).clip(CircleShape).background(if (k == page) C.orange else C.dim))
        }
    }
}

/** Obere Zeile auf jeder Seite: orange Überschrift. */
@Composable
private fun BoxWithConstraintsScope.Header(title: String) {
    val d = minOf(maxWidth, maxHeight)
    val amb = Ambient.on.value
    ArcTitle(title, if (amb) C.ambient else C.orange)
}

/** Überschrift oben im Bogen an der Lünette entlang – überall gleich, kräftig und gut lesbar. */
@Composable
fun ArcTitle(title: String, color: Color) {
    val col = color.toArgb()
    Canvas(Modifier.fillMaxSize()) {
        val ts = size.minDimension * 0.1f
        val paint = android.graphics.Paint(android.graphics.Paint.ANTI_ALIAS_FLAG).apply {
            this.color = col; textSize = ts; textAlign = android.graphics.Paint.Align.CENTER
            typeface = android.graphics.Typeface.create(android.graphics.Typeface.DEFAULT, 700, false)
            letterSpacing = 0.04f
        }
        val r = size.minDimension / 2f - ts * 1.1f
        val c = center
        val path = android.graphics.Path().apply { addArc(c.x - r, c.y - r, c.x + r, c.y + r, -90f - 60f, 120f) }
        drawContext.canvas.nativeCanvas.drawTextOnPath(title, path, 0f, 0f, paint)
    }
}

// ------------------------------------------------------------------ Seite 1: Wecker

/** Doppelpunkt-Effekt nach Ein/Aus bzw. Speichern: an = Aufblitzen, aus = Erlöschen. */
object ColonFx { var id by mutableStateOf<String?>(null); var on by mutableStateOf(true); var t0 by mutableLongStateOf(0L) }

@Composable
private fun AlarmPage(current: Boolean, edit: (String) -> Unit) {
    val ctx = LocalContext.current
    val store = Store.get(ctx)
    val all by store.alarmsAll.collectAsStateWithLifecycle()
    val alarms = store.visibleAlarms(all)
    var ai by remember { mutableIntStateOf(0) }
    if (ai > alarms.size) ai = alarms.size
    val fr = remember { FocusRequester() }; CrownFocus(fr, current)
    val cs = remember { CrownState() }
    val tick = rememberTick()
    var waveT0 by remember { mutableLongStateOf(0L) }; var waveOn by remember { mutableStateOf(true) }
    val amb = Ambient.on.value
    BoxWithConstraints(Modifier.fillMaxSize().background(Color.Black)
        .crown(fr, cs, 50f, 120L) { st -> val n = (ai + st).coerceIn(0, alarms.size); if (n != ai) { ai = n; tick() } }
        .pointerInput(alarms.size, ai) {
            detectTapGestures(
                onTap = { if (ai >= alarms.size) edit("new") },
                onDoubleTap = { if (ai < alarms.size) edit(alarms[ai].id) else edit("new") },
                onLongPress = {
                    run {
                        // Immer den aktuellen Stand lesen – sonst schaltet ein zweites Halten den alten Zustand erneut
                        val cur = store.visibleAlarms(store.alarmsAll.value)
                        val a = cur.getOrNull(ai) ?: return@detectTapGestures; val on = !a.enabled
                        store.setEnabled(a.id, on)
                        waveT0 = System.currentTimeMillis(); waveOn = on
                        ColonFx.id = a.id; ColonFx.on = on; ColonFx.t0 = System.currentTimeMillis() + if (on) 450 else 0
                        if (on) buzz(ctx, 55, 220, 25) else buzz(ctx, 40, 220, 18)
                    }
                })
        }) {
        val d = minOf(maxWidth, maxHeight)
        Header(T("Wecker"))
        if (ai >= alarms.size) {
            Text("+", Modifier.align(Alignment.Center), color = C.orange, fontSize = sz(0.22f), fontWeight = FontWeight.Normal)
            Text(T("Neuer Wecker"), Modifier.fillMaxWidth().padding(top = d * 0.67f), color = C.grey, fontSize = sz(0.062f), fontWeight = FontWeight.Medium, textAlign = TextAlign.Center)
        } else {
            val a = alarms[ai]
            // Name (z. B. „Spätschicht“) direkt unter der Überschrift, etwas größer als „Wecker“
            if (a.name.isNotBlank()) Text(a.name, Modifier.fillMaxWidth().padding(top = d * 0.225f).padding(horizontal = d * 0.12f),
                color = if (amb) C.ambient else if (a.enabled) C.text else C.dim, fontSize = sz(0.1f), fontWeight = FontWeight.Medium, textAlign = TextAlign.Center, maxLines = 1)
            AlarmTime(a, d, amb)
            Text(daysTxt(a.days) + if (a.enabled) "" else " · " + T("aus"),
                Modifier.fillMaxWidth().padding(top = d * 0.67f), color = if (a.enabled) C.grey else C.dim, fontSize = sz(0.062f), fontWeight = FontWeight.Medium, textAlign = TextAlign.Center, maxLines = 1)
            PositionBars(alarms.size + 1, ai, d)
        }
        if (!amb) Wave(waveT0, waveOn)
        CrownTicks(cs, amb)
    }
}

/** Große Weckzeit; der Doppelpunkt leuchtet orange und atmet, solange der Wecker an ist. */
@Composable
private fun BoxWithConstraintsScope.AlarmTime(a: Alarm, d: Dp, amb: Boolean) {
    // Atmen mit 20 Bildern/s statt voller Bildrate – spart Akku, sieht gleich aus
    val breathe by produceState(0.8f, amb, a.enabled) {
        if (amb || !a.enabled) { value = 0.8f; return@produceState }
        val t0 = System.currentTimeMillis()
        while (true) {
            val ph = ((System.currentTimeMillis() - t0) % 2500L) / 2500f
            val tri = if (ph < .5f) ph * 2f else 2f - ph * 2f
            value = 0.55f + 0.45f * FastOutSlowInEasing.transform(tri)
            delay(50)
        }
    }
    val fx = ColonFx
    val now = frameClock(fx.id == a.id && System.currentTimeMillis() - fx.t0 < 1000)
    var colCol = if (a.enabled) C.orange else C.dim; var colA = if (a.enabled) breathe else 1f; var colScale = 1f
    if (fx.id == a.id && now >= fx.t0) {
        val t = (now - fx.t0) / if (fx.on) 700f else 900f
        if (t < 1f) {
            if (fx.on) { val k = sin(Math.PI.toFloat() * t); colA = max(colA, k); colScale = 1f + 0.5f * k; colCol = Color(0xFFFFC27A) }
            else { colCol = C.orange; colA = 1f - t }
        }
    }
    val main = if (amb) C.ambient else if (a.enabled) C.text else C.dim
    val txt = clockTextPadded(a.hour, a.minute)
    Row(Modifier.align(Alignment.Center), verticalAlignment = Alignment.CenterVertically) {
        Text(txt.first, color = main, fontSize = dsz(d, 0.29f), fontWeight = FontWeight.Normal)
        Text(":", Modifier.graphicsLayer { scaleX = colScale; scaleY = colScale; alpha = colA }, color = if (amb) C.orange else colCol, fontSize = dsz(d, 0.29f), fontWeight = FontWeight.Normal)
        Text(txt.second, color = main, fontSize = dsz(d, 0.29f), fontWeight = FontWeight.Normal)
    }
}

/** Stunde und Minute getrennt (für den leuchtenden Doppelpunkt). */
private fun clockTextPadded(h: Int, m: Int): Pair<String, String> = pad2(h) to pad2(m)

/** Kleine Striche, die zeigen, an welcher Stelle der Liste man ist. */
@Composable
private fun BoxWithConstraintsScope.PositionBars(n: Int, i: Int, d: Dp) {
    if (n <= 1) return
    Row(Modifier.align(Alignment.TopCenter).padding(top = d * 0.82f), horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
        repeat(n) { k -> Box(Modifier.size(4.dp, if (k == i) 12.dp else 4.dp).clip(CircleShape).background(if (k == i) C.grey else Color(0xFF2A2F3A))) }
    }
}

/** Zwei orange Wellen von der Mitte nach außen (Wecker ein/aus). */
@Composable
private fun Wave(t0: Long, on: Boolean) {
    val dur = 1700f
    val now = frameClock(System.currentTimeMillis() - t0 < dur)
    val t = (now - t0) / dur
    if (t0 == 0L || t >= 1f) return
    Canvas(Modifier.fillMaxSize()) {
        val s = size.minDimension / 400f
        val rw = (-40f + t * 460f); val lam = 70f
        val amps = floatArrayOf(1f, 0.5f); val amp = if (on) 1f else 0.6f
        fun wave(r: Float): Float {
            var v = 0f
            amps.forEachIndexed { j, a -> val c = rw - j * lam; if (c >= -30f) { val z = (r - c) / (lam * 0.28f); v += amp * a * exp(-z * z) * exp(-max(0f, c) / 520f) } }
            return v
        }
        val stops = Array(49) { i -> val r = i / 48f * 290f; (i / 48f) to C.orangeLight.copy(alpha = min(0.6f, wave(r) * 0.6f)) }
        drawCircle(Brush.radialGradient(*stops, center = center, radius = 290f * s), radius = 290f * s)
    }
}

/** Tage als Text: „Mo–Fr“, „Mo–Mi, Fr“, „täglich“, „einmalig“. */
fun daysTxt(days: Set<Int>): String {
    if (days.isEmpty()) return T("einmalig"); if (days.size == 7) return T("täglich")
    val parts = mutableListOf<String>(); var i = 1
    while (i <= 7) {
        if (i !in days) { i++; continue }
        var j = i; while (j + 1 <= 7 && (j + 1) in days) j++
        if (j - i >= 2) parts += com.lutor.horologium.shared.dayShort(i) + "–" + com.lutor.horologium.shared.dayShort(j)
        else for (k in i..j) parts += com.lutor.horologium.shared.dayShort(k)
        i = j + 1
    }
    return parts.joinToString(", ")
}

// ------------------------------------------------------------------ Wecker bearbeiten

/** Seite 1: Uhrzeit (Wischen = Stunde, Krone = Minute, Tippen = Speichern) · Seite 2: Tage und Löschen. */
@Composable
fun EditAlarm(id: String, close: () -> Unit) {
    val ctx = LocalContext.current
    val store = Store.get(ctx)
    val orig = remember { if (id == "new") null else store.alarm(id) }
    var h by remember { mutableIntStateOf(orig?.hour ?: 7) }
    var m by remember { mutableIntStateOf(orig?.minute ?: 0) }
    var days by remember { mutableStateOf(orig?.days ?: setOf(1, 2, 3, 4, 5)) }
    var fh by remember { mutableLongStateOf(0L) }; var fm by remember { mutableLongStateOf(0L) }
    var del by remember { mutableStateOf(false) }
    val ps = rememberPagerState { 2 }
    val fr = remember { FocusRequester() }; CrownFocus(fr, ps.currentPage == 0)
    val cs = remember { CrownState() }
    val tick = rememberTick()
    fun save() {
        val a = (orig ?: store.newAlarm(h, m)).copy(hour = h, minute = m, days = days, enabled = true, updatedAt = System.currentTimeMillis())
        store.upsert(a)
        ColonFx.id = a.id; ColonFx.on = true; ColonFx.t0 = System.currentTimeMillis() + 150
        buzz(ctx, 25, 80, 25); close()
    }
    Box(Modifier.fillMaxSize().background(Color.Black)) {
        HorizontalPager(state = ps, modifier = Modifier.fillMaxSize()) { page ->
            if (page == 0) BoxWithConstraints(Modifier.fillMaxSize()
                .crown(fr, cs, 40f, 60L) { st -> var t = (h * 60 + m + st + 1440) % 1440; if (t / 60 != h) fh = System.currentTimeMillis(); h = t / 60; m = t % 60; fm = System.currentTimeMillis(); tick() }
                .pointerInput(Unit) {
                    var acc = 0f
                    detectVerticalDragGestures(onDragStart = { acc = 0f }) { ch, dy ->
                        ch.consume(); acc += dy
                        if (abs(acc) >= 40.dp.toPx()) { h = (h + (if (acc < 0) 1 else -1) + 24) % 24; fh = System.currentTimeMillis(); acc = 0f; tick() }
                    }
                }
                .pointerInput(Unit) { detectTapGestures(onTap = { save() }) }) {
                val d = minOf(maxWidth, maxHeight)
                val now = frameClock(System.currentTimeMillis() - max(fh, fm) < 500)
                fun fl(t: Long) = max(0f, 1f - (now - t) / 500f)
                ArcTitle(orig?.name?.ifBlank { T("Wecker") } ?: T("Neuer Wecker"), C.orange)
                Text(buildAnnotatedString {
                    withStyle(SpanStyle(color = if (fl(fh) > 0f) C.orange else C.text)) { append(pad2(h)) }
                    withStyle(SpanStyle(color = C.orange)) { append(":") }
                    withStyle(SpanStyle(color = if (fl(fm) > 0f) C.orange else C.text)) { append(pad2(m)) }
                }, Modifier.align(Alignment.Center), fontSize = sz(0.29f), fontWeight = FontWeight.Normal)
                Text(daysTxt(days), Modifier.fillMaxWidth().padding(top = d * 0.68f).padding(horizontal = d * 0.1f), color = C.text, fontSize = sz(0.08f), fontWeight = FontWeight.SemiBold, textAlign = TextAlign.Center, maxLines = 1)
                CrownTicks(cs, false)
            } else BoxWithConstraints(Modifier.fillMaxSize()) {
                val d = minOf(maxWidth, maxHeight)
                // Tage als Buchstaben im Bogen am oberen Rand
                for (i in 0 until 7) {
                    val ang = Math.toRadians((-63 + i * 21).toDouble())
                    val r = d * 0.37f
                    val x = d / 2 + r * sin(ang).toFloat() - d * 0.06f
                    val y = d / 2 - r * cos(ang).toFloat() + d * 0.04f - d * 0.06f
                    val on = (i + 1) in days
                    Box(Modifier.offset(x, y).size(d * 0.12f).clip(CircleShape)
                        .pointerInput(days) { detectTapGestures { days = if (on) days - (i + 1) else days + (i + 1); del = false; tick() } },
                        contentAlignment = Alignment.Center) {
                        Text(com.lutor.horologium.shared.dayShort(i + 1).take(1), color = if (on) C.orange else C.dim,
                            fontSize = dsz(d, 0.066f), fontWeight = if (on) FontWeight.Bold else FontWeight.SemiBold)
                    }
                }
                Text(daysTxt(days), Modifier.align(Alignment.Center), color = C.text, fontSize = sz(0.088f), fontWeight = FontWeight.Medium, textAlign = TextAlign.Center, maxLines = 1)
                if (orig != null) Text(if (del) T("Wirklich löschen?") else T("Löschen"),
                    Modifier.align(Alignment.TopCenter).padding(top = d * 0.72f).pointerInput(del) {
                        detectTapGestures { if (!del) { del = true; tick() } else { store.delete(orig.id); buzz(ctx, 60); close() } }
                    }.padding(8.dp), color = if (del) C.orange else Color(0xFF9CA3AF), fontSize = sz(0.055f), fontWeight = FontWeight.SemiBold)
            }
        }
        PageDots(ps.currentPage, 2)
    }
}

// ------------------------------------------------------------------ Seite 2: Timer

@Composable
private fun TimerPage(current: Boolean) {
    val s by TimerLogic.state.collectAsStateWithLifecycle()
    if (s.running || s.paused) TimerRun(current) else TimerPick(current)
}

/** Auswahl: Wischen = ±10 Minuten, Krone = ±1 Minute, Tippen = Start. Ab 60 Minuten Stunde klein und grau. */
@Composable
private fun TimerPick(current: Boolean) {
    val ctx = LocalContext.current
    val store = Store.get(ctx)
    var min by remember { mutableIntStateOf(store.getLong("wearPickMin", 5L).toInt().coerceIn(1, 599)) }
    fun set(v: Int) { min = v.coerceIn(1, 599); store.putLong("wearPickMin", min.toLong()) }
    var flash by remember { mutableLongStateOf(0L) }
    val fr = remember { FocusRequester() }; CrownFocus(fr, current)
    val cs = remember { CrownState() }
    val tick = rememberTick()
    BoxWithConstraints(Modifier.fillMaxSize().background(Color.Black)
        .crown(fr, cs, 40f, 60L) { st -> val o = min; set(min + st); if (min != o) tick() }
        .pointerInput(Unit) {
            var acc = 0f
            detectVerticalDragGestures(onDragStart = { acc = 0f }) { ch, dy ->
                ch.consume(); acc += dy
                if (abs(acc) >= 40.dp.toPx()) { val o = min; set(min + if (acc < 0) 10 else -10); if (min != o) tick(); acc = 0f }
            }
        }
        .pointerInput(Unit) {
            detectTapGestures {
                flash = System.currentTimeMillis(); buzz(ctx, 20, 60, 20)
                TimerSession.begin(min * 60_000L)
                TimerLogic.setTotal(ctx, min * 60_000L); TimerLogic.start(ctx)
            }
        }) {
        val d = minOf(maxWidth, maxHeight)
        Header(T("Timer"))
        val hh = min / 60; val mm = min % 60
        val now = frameClock(System.currentTimeMillis() - flash < 500)
        val fl = max(0f, 1f - (now - flash) / 500f)
        val col = if (fl > 0f) C.orange else C.text
        Row(Modifier.align(Alignment.Center).graphicsLayer { scaleX = 1 + fl * .08f; scaleY = 1 + fl * .08f },
            verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(d * 0.035f)) {
            if (hh > 0) AnimatedContent(hh, transitionSpec = {
                val up = targetState > initialState
                slideInVertically { if (up) it else -it } togetherWith slideOutVertically { if (up) -it else it }
            }, label = "stunde") { v -> Text("$v", color = C.dim, fontSize = dsz(d, 0.19f), fontWeight = FontWeight.Medium) }
            Text(if (hh > 0) pad2(mm) else "$mm", color = col, fontSize = dsz(d, 0.38f), fontWeight = FontWeight.Normal)
        }
        CrownTicks(cs, Ambient.on.value)
    }
}

/** Laufender Timer: oben pocht die Sekunde, Minuten mittig; letzte Minute: Sekunden groß in der Mitte. */
@Composable
private fun TimerRun(current: Boolean) {
    RegisterAmbient(current)
    val ctx = LocalContext.current
    val s by TimerLogic.state.collectAsStateWithLifecycle()
    val amb = Ambient.on.value; Ambient.tick.intValue
    val now = frameClock(s.running && !amb && isVisibleNow() && current)
    val left = s.left(now)
    val sec = (left / 1000f) % 60f
    val m = if (amb) 0f else ((60_000f - left) / 800f).coerceIn(0f, 1f)
    BigClock(
        secValue = sec, dirDown = true, morph = m, running = s.running, ambient = amb,
        minutes = if (amb) max(1, ((left + 59_999) / 60_000).toInt()) else (left / 60_000).toInt().let { if (m > 0f && m < 1f) max(1, it) else it },
        extra = null, extraFlash = 0L,
        buttons = if (s.running) emptyList() else listOf(
            Btn(Icons.Filled.Refresh, T("Reset"), C.grey) { TimerLogic.reset(ctx); TimerSession.begin(TimerLogic.state.value.totalMs); TimerLogic.start(ctx) },
            Btn(Icons.Filled.PlayArrow, T("Start"), C.orange) { TimerLogic.start(ctx) },
            Btn(Icons.Filled.Close, T("Schließen"), C.grey) { TimerLogic.reset(ctx) },
        ),
        onDoubleTap = { if (s.running) TimerLogic.pause(ctx) else TimerLogic.start(ctx) },
        crown = null,
    )
}

// ------------------------------------------------------------------ Seite 3: Stoppuhr

@Composable
private fun StopwatchPage(current: Boolean) {
    val ctx = LocalContext.current
    LaunchedEffect(Unit) { StopwatchLogic.load(ctx) }
    val s by StopwatchLogic.state.collectAsStateWithLifecycle()
    RegisterAmbient(current && s.running)
    val amb = Ambient.on.value; Ambient.tick.intValue
    val now = frameClock(s.running && !amb && isVisibleNow() && current)
    val el = s.elapsed(if (s.running) android.os.SystemClock.elapsedRealtime() else android.os.SystemClock.elapsedRealtime())
    @Suppress("UNUSED_VARIABLE") val unused = now
    val sec = (el / 1000f) % 60f
    val m = if (amb) 0f else (1f - (el - 60_000f) / 800f).coerceIn(0f, 1f)
    var lapFlash by remember { mutableLongStateOf(0L) }
    val tick = rememberTick()
    val laps = s.laps
    BigClock(
        secValue = sec, dirDown = false, morph = m, running = s.running || el == 0L, ambient = amb,
        minutes = (el / 60_000).toInt(),
        extra = if (laps.isNotEmpty() && !amb) T("Runde %d", laps.size + 1) + " · " + mmss(el - laps.last()) else null, extraFlash = lapFlash,
        buttons = if (s.running || el == 0L) emptyList() else listOf(
            Btn(Icons.Filled.Refresh, T("Reset"), C.grey) { StopwatchLogic.reset(ctx) },
            Btn(Icons.Filled.PlayArrow, T("Start"), C.orange) { StopwatchLogic.toggle(ctx) },
        ),
        onDoubleTap = { StopwatchLogic.toggle(ctx) },
        crown = { if (StopwatchLogic.state.value.running) { StopwatchLogic.lap(ctx); lapFlash = System.currentTimeMillis(); tick() } },
        crownActive = current,
    )
}

class Btn(val icon: ImageVector, val desc: String, val color: Color, val onClick: () -> Unit)

/**
 * Gemeinsame Anzeige für Timer und Stoppuhr.
 * [morph] 0 = Sekunde klein oben, Minuten mittig · 1 = Sekunden groß in der Mitte.
 */
@Composable
private fun BigClock(
    secValue: Float, dirDown: Boolean, morph: Float, running: Boolean, ambient: Boolean, minutes: Int,
    extra: String?, extraFlash: Long, buttons: List<Btn>, onDoubleTap: () -> Unit, crown: (() -> Unit)?, crownActive: Boolean = true,
) {
    val fr = remember { FocusRequester() }
    val cs = remember { CrownState() }
    if (crown != null) CrownFocus(fr, crownActive)
    var mod: Modifier = Modifier.fillMaxSize().background(Color.Black).pointerInput(Unit) { detectTapGestures(onDoubleTap = { onDoubleTap() }) }
    if (crown != null) mod = mod.crown(fr, cs, 120f, 600L) { crown() }
    BoxWithConstraints(mod) {
        val d = minOf(maxWidth, maxHeight)
        val e = smooth(morph)
        fun lerp(a: Float, b: Float) = a + (b - a) * e
        val fr2 = secValue - floor(secValue); val p = if (dirDown) 1f - fr2 else fr2
        val beat = if (running && !ambient) 1f + heart(p) * lerp(1f, 0.6f) else 1f
        val sv = floor(secValue).toInt() % 60
        val paused = !running && !ambient
        // Minuten (blenden in der Sekunden-Phase aus)
        Text("$minutes", Modifier.align(Alignment.Center).graphicsLayer { val k = 1 - e * .4f; scaleX = k; scaleY = k; alpha = 1 - e },
            color = if (ambient) C.ambient else if (paused) C.pausedText else C.text, fontSize = sz(0.38f), fontWeight = FontWeight.Normal)
        // Sekunde: klein oben → groß in der Mitte
        if (!ambient) Text(if (e < .5f) pad2(sv) else "$sv",
            Modifier.fillMaxWidth().align(Alignment.Center).offset(y = -d * 0.4f * (1f - e))
                .graphicsLayer { scaleX = beat; scaleY = beat },
            color = if (running) C.orange else Color(0xFF6B7280), fontSize = sz(lerp(0.13f, 0.38f)),
            fontWeight = if (e < .5f) FontWeight.Medium else FontWeight.Normal, textAlign = TextAlign.Center)
        val label = if (e > .5f) (if (sv == 1) T("Sekunde") else T("Sekunden")) else (if (minutes == 1) T("Minute") else T("Minuten"))
        // Kein Schriftzug („Minuten“/„Pause“) unter der Zahl – die Zahl spricht für sich
        @Suppress("UNUSED_VARIABLE") val unusedLabel = label
        if (extra != null) {
            val now = frameClock(System.currentTimeMillis() - extraFlash < 700)
            val f = max(0f, 1f - (now - extraFlash) / 700f)
            Text(extra, Modifier.fillMaxWidth().padding(top = d * 0.71f).graphicsLayer { scaleX = 1 + .15f * f; scaleY = 1 + .15f * f },
                color = if (f > 0f) C.orange else if (ambient) C.ambient else C.text, fontSize = sz(0.042f), fontWeight = FontWeight.Medium, textAlign = TextAlign.Center)
        }
        // Knöpfe groß genug für den Finger: Tippfläche ca. 46 dp, Symbol 24–30 dp
        if (buttons.isNotEmpty()) Row(Modifier.align(Alignment.TopCenter).padding(top = d * if (extra != null) 0.70f else 0.65f),
            horizontalArrangement = Arrangement.spacedBy(d * 0.01f), verticalAlignment = Alignment.CenterVertically) {
            buttons.forEachIndexed { i, b ->
                val s = d * if (i == 1 && buttons.size == 3 || i == 1 && buttons.size == 2) 0.17f else 0.13f
                Box(Modifier.size(d * 0.235f).clip(CircleShape).pointerInput(b) { detectTapGestures { b.onClick() } }, contentAlignment = Alignment.Center) {
                    Icon(b.icon, b.desc, tint = b.color, modifier = Modifier.size(s))
                }
            }
        }
        CrownTicks(cs, ambient)
    }
}

/** true, solange die App sichtbar ist (keine Bild-Schleifen im Hintergrund). */
@Composable
private fun isVisibleNow(): Boolean {
    val st by androidx.lifecycle.compose.LocalLifecycleOwner.current.lifecycle.currentStateAsState()
    return st.isAtLeast(androidx.lifecycle.Lifecycle.State.STARTED)
}

/** Meldet, dass dieser Bildschirm den Ruhezustand selbst darstellt (nur solange [active]). */
@Composable
fun RegisterAmbient(active: Boolean) = androidx.compose.runtime.DisposableEffect(active) {
    if (active) Ambient.handled.value = true
    onDispose { if (active) Ambient.handled.value = false }
}

// ------------------------------------------------------------------ Seite 4: Weltzeit

/** Alle Städte auf einen Blick: „+8 Tokio 21:59“; Mitte groß, oben/unten kleiner wie über eine Walze. */
@Composable
private fun WorldPage(current: Boolean) {
    val ctx = LocalContext.current
    val cities by Store.get(ctx).cities.collectAsStateWithLifecycle()
    val list = cities.cities
    var ci by remember { mutableIntStateOf(0) }
    var pos by remember { mutableFloatStateOf(0f) }
    var dragging by remember { mutableStateOf(false) }
    val fr = remember { FocusRequester() }; CrownFocus(fr, current)
    val cs = remember { CrownState() }
    val tick = rememberTick()
    val amb = Ambient.on.value
    val now = frameClock(!amb && current && abs(pos - ci) > 0.002f)
    if (!dragging) pos += (ci - pos) * 0.2f
    @Suppress("UNUSED_VARIABLE") val u = now
    var minuteNow by remember { mutableStateOf(Instant.now()) }
    LaunchedEffect(current) { while (current) { minuteNow = Instant.now(); delay(15_000) } }
    BoxWithConstraints(Modifier.fillMaxSize().background(Color.Black)
        .crown(fr, cs, 50f, 120L) { st -> val n = (ci + st).coerceIn(0, max(0, list.size - 1)); if (n != ci) { ci = n; tick() } }
        .pointerInput(list.size) {
            var start = 0f
            detectVerticalDragGestures(onDragStart = { dragging = true; start = pos }, onDragEnd = { dragging = false }, onDragCancel = { dragging = false }) { ch, dy ->
                ch.consume()
                pos = (pos - dy / (size.width * 0.2f)).coerceIn(-0.3f, list.size - 0.7f)
                val near = pos.let { Math.round(it) }.coerceIn(0, max(0, list.size - 1))
                if (near != ci) { ci = near; tick() }
                @Suppress("UNUSED_VALUE") start = start
            }
        }) {
        val d = minOf(maxWidth, maxHeight)
        Header(T("Weltzeit"))
        if (list.isEmpty()) Text(T("Städte fügst du am Handy hinzu."), Modifier.align(Alignment.Center).padding(horizontal = d * 0.15f),
            color = C.grey, fontSize = sz(0.045f), textAlign = TextAlign.Center)
        val here = minuteNow.atZone(ZoneId.systemDefault())
        val f = clockFormatterPadded()
        list.forEachIndexed { k, c ->
            val dk = k - pos
            val yF = 0.52f + dk * 0.2f
            val rel = (yF - 0.5f) / 0.5f
            if (rel < -0.5f || rel > 0.62f) return@forEachIndexed
            val chord = sqrt(max(0f, 1f - rel * rel))
            val sc = max(0.35f, chord * (1f - min(1f, abs(dk)) * 0.38f)) * 1.18f
            val op = (min(1f, chord * 1.25f - 0.15f) * (1f - abs(dk) * 0.25f)).coerceIn(0f, 1f)
            val t = minuteNow.atZone(ZoneId.of(c.zone))
            val diffH = (t.offset.totalSeconds - here.offset.totalSeconds) / 3600.0
            val offTxt = (if (diffH >= 0) "+" else "−") + (if (diffH % 1.0 == 0.0) "${abs(diffH).toInt()}" else "%.1f".format(abs(diffH)))
            val dd = t.toLocalDate().compareTo(here.toLocalDate())
            val est = 0.06f * 0.6f * offTxt.length + 0.105f * 0.56f * (c.name.length + 5) + 0.07f
            val fs = min(sc, 0.9f * chord / est)
            Row(Modifier.fillMaxWidth().offset(y = d * yF - d * 0.07f).graphicsLayer { scaleX = fs; scaleY = fs; alpha = op },
                horizontalArrangement = Arrangement.spacedBy(d * 0.03f, Alignment.CenterHorizontally), verticalAlignment = Alignment.Bottom) {
                Text(offTxt, color = if (amb) C.ambient else C.orange, fontSize = dsz(d, 0.06f), fontWeight = FontWeight.SemiBold)
                Text(c.name, color = if (amb) C.ambient else C.text, fontSize = dsz(d, 0.105f), fontWeight = FontWeight.Medium, maxLines = 1)
                Text(f.format(t), color = if (amb) C.ambient else C.orange, fontSize = dsz(d, 0.085f), fontWeight = FontWeight.Medium)
                if (dd != 0) Text(if (dd > 0) "+1 T." else "−1 T.", color = C.grey, fontSize = dsz(d, 0.035f), fontWeight = FontWeight.Medium)
            }
        }
        CrownTicks(cs, amb)
    }
}
