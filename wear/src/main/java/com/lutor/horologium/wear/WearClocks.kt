package com.lutor.horologium.wear

import android.graphics.Paint
import android.graphics.Typeface
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Flag
import androidx.compose.material.icons.filled.Pause
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.drawIntoCanvas
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.compose.currentStateAsState
import androidx.wear.compose.foundation.lazy.TransformingLazyColumn
import androidx.wear.compose.foundation.lazy.rememberTransformingLazyColumnState
import androidx.wear.compose.material3.Button
import androidx.wear.compose.material3.ButtonDefaults
import androidx.wear.compose.material3.Icon
import androidx.wear.compose.material3.ScreenScaffold
import androidx.wear.compose.material3.SurfaceTransformation
import androidx.wear.compose.material3.Text
import androidx.wear.compose.material3.TimePicker
import androidx.wear.compose.material3.TimePickerType
import androidx.wear.compose.material3.lazy.rememberTransformationSpec
import androidx.wear.compose.material3.lazy.transformedHeight
import com.lutor.horologium.shared.StopwatchLogic
import com.lutor.horologium.shared.Store
import com.lutor.horologium.shared.T
import com.lutor.horologium.shared.TimerLogic
import com.lutor.horologium.shared.fmtTimer
import kotlinx.coroutines.delay
import kotlin.math.cos
import kotlin.math.sin

/** Ruhezustand (Display gedimmt). Timer und Stoppuhr zeigen dann nur das Nötigste, in Umrissen. */
object Ambient {
    val on = mutableStateOf(false)
    /** Wird bei jedem Ruhezustands-Update (etwa einmal pro Minute) hochgezählt. */
    val tick = mutableIntStateOf(0)
    /** true, solange ein Bildschirm offen ist, der den Ruhezustand selbst darstellt. */
    val handled = mutableStateOf(false)
}

private val Selected = Color(0xFF2E4A9A)
private val Light = Color(0xFFD7E0FA)
private val SECONDS = (5..60 step 5).map { it.toString() }

/**
 * Lünette wie bei der Google-Stoppuhr: Zahlen am Rand mitgedreht, Striche dazwischen,
 * Fortschritt als breiter Bogen darunter. Zahlen und Striche auf dem Bogen werden dunkel.
 */
@Composable
fun Bezel(labels: List<String>, ticksPer: Int, frac: Float, ambient: Boolean, modifier: Modifier = Modifier.fillMaxSize()) {
    val ctx = LocalContext.current
    val tf = remember {
        runCatching { androidx.core.content.res.ResourcesCompat.getFont(ctx, com.lutor.horologium.shared.R.font.redhat_display) }.getOrNull()
            ?.let { Typeface.create(it, Typeface.BOLD) } ?: Typeface.DEFAULT_BOLD
    }
    val acc = if (ambient) W.muted else W.accent
    Canvas(modifier) {
        val r = size.minDimension / 2f
        val c = Offset(size.width / 2f, size.height / 2f)
        val rr = r * 0.905f
        val n = labels.size; val total = n * ticksPer
        fun covered(deg: Float) = !ambient && frac > 0f && deg / 360f <= frac + 1e-4f
        if (!ambient && frac > 0f) drawArc(W.accent, -90f, 360f * frac, false,
            topLeft = Offset(c.x - rr, c.y - rr), size = Size(rr * 2, rr * 2), style = Stroke(r * 0.124f, cap = StrokeCap.Round))
        val tl = r * 0.024f
        for (i in 0 until total) {
            if (i % ticksPer == 0) continue
            val deg = 360f * i / total; val a = Math.toRadians((deg - 90).toDouble())
            val cs = cos(a).toFloat(); val sn = sin(a).toFloat()
            drawLine(if (covered(deg)) W.onAccent else acc, Offset(c.x + (rr - tl) * cs, c.y + (rr - tl) * sn),
                Offset(c.x + (rr + tl) * cs, c.y + (rr + tl) * sn), strokeWidth = r * 0.014f, cap = StrokeCap.Round)
        }
        val paint = Paint(Paint.ANTI_ALIAS_FLAG).apply { textAlign = Paint.Align.CENTER; typeface = tf; textSize = r * 0.082f }
        drawIntoCanvas { cv ->
            labels.forEachIndexed { k, l ->
                val deg = 360f * (k + 1) / n
                if (deg >= 359f) return@forEachIndexed   // oben steht die Uhrzeit
                val a = Math.toRadians((deg - 90).toDouble())
                val x = c.x + rr * cos(a).toFloat(); val y = c.y + rr * sin(a).toFloat()
                val rot = if (deg > 90f && deg < 270f) deg - 180f else deg
                paint.color = (if (covered(deg)) W.onAccent else acc).toArgb()
                cv.nativeCanvas.save(); cv.nativeCanvas.rotate(rot, x, y)
                cv.nativeCanvas.drawText(l, x, y - (paint.descent() + paint.ascent()) / 2f, paint)
                cv.nativeCanvas.restore()
            }
        }
    }
}

/** Runder Knopf als Pille; im Ruhezustand nur als Umriss. */
@Composable
private fun Pill(icon: ImageVector, desc: String, w: Dp, h: Dp, bg: Color, fg: Color, ambient: Boolean, enabled: Boolean = true, onClick: () -> Unit) {
    val shape = RoundedCornerShape(h / 2)
    Box(
        Modifier.size(w, h).clip(shape)
            .then(if (ambient) Modifier.border(2.dp, W.muted, shape) else Modifier.background(if (enabled) bg else bg.copy(alpha = 0.4f)))
            .clickable(enabled = enabled && !ambient, onClick = onClick),
        contentAlignment = Alignment.Center,
    ) { Icon(icon, desc, tint = if (ambient) W.muted else if (enabled) fg else fg.copy(alpha = 0.4f), modifier = Modifier.size(h * 0.5f)) }
}

/** Zeit für die Auswahl-Kacheln: 1:00, 5:00, 1:30:00 */
private fun presetText(ms: Long): String {
    val s = ms / 1000; val h = s / 3600; val m = (s % 3600) / 60; val sec = s % 60
    return if (h > 0) "%d:%02d:%02d".format(h, m, sec) else "%d:%02d".format(m, sec)
}

/** Meldet, dass dieser Bildschirm den Ruhezustand selbst darstellt (nur solange [active]). */
@Composable
private fun RegisterAmbient(active: Boolean) = DisposableEffect(active) {
    Ambient.handled.value = active
    onDispose { Ambient.handled.value = false }
}

/** true, solange die App wirklich sichtbar ist – im Hintergrund laufen keine Anzeige-Schleifen (spart Akku). */
@Composable
private fun isVisible(): Boolean {
    val st by androidx.lifecycle.compose.LocalLifecycleOwner.current.lifecycle.currentStateAsState()
    return st.isAtLeast(androidx.lifecycle.Lifecycle.State.STARTED)
}

// ------------------------------------------------------------------ Timer

@Composable
fun TimerW(onCustom: () -> Unit) {
    val s by TimerLogic.state.collectAsStateWithLifecycle()
    if (s.running || s.paused) TimerRun() else TimerPick(onCustom)
}

private fun customPresets(ctx: android.content.Context): List<Long> =
    (Store.get(ctx).getString("wearTimerPresets") ?: "").split(",").mapNotNull { it.toLongOrNull() }

/** Auswahl: symmetrische Kacheln, die dem runden Rand folgen; unten die Plus-Kachel für eigene Zeiten. */
@Composable
private fun TimerPick(onCustom: () -> Unit) {
    val ctx = LocalContext.current
    val s by TimerLogic.state.collectAsStateWithLifecycle()
    var custom by remember { mutableStateOf(customPresets(ctx)) }
    val presets = listOf(1L, 5L, 10L, 15L).map { it * 60_000L } + custom.filter { it !in listOf(60_000L, 300_000L, 600_000L, 900_000L) }
    val st = rememberTransformingLazyColumnState()
    val spec = rememberTransformationSpec()
    ScreenScaffold(scrollState = st) { pad ->
        TransformingLazyColumn(state = st, contentPadding = pad, modifier = Modifier.fillMaxSize()) {
            items(presets.size) { i ->
                val ms = presets[i]
                val isCustom = ms in custom
                Button(
                    onClick = { TimerLogic.setTotal(ctx, ms); TimerLogic.start(ctx) },
                    onLongClick = if (isCustom) ({ custom = custom - ms; Store.get(ctx).putString("wearTimerPresets", custom.joinToString(",")) }) else null,
                    modifier = Modifier.fillMaxWidth().transformedHeight(this, spec),
                    transformation = SurfaceTransformation(spec),
                    colors = if (ms == s.totalMs) ButtonDefaults.buttonColors(containerColor = Selected, contentColor = Light)
                             else ButtonDefaults.filledTonalButtonColors(),
                    label = { Text(presetText(ms), Modifier.fillMaxWidth(), textAlign = TextAlign.Center, fontSize = 22.sp, fontWeight = FontWeight.Bold) },
                )
            }
            item {
                Button(
                    onClick = onCustom,
                    modifier = Modifier.fillMaxWidth(0.55f).transformedHeight(this, spec),
                    transformation = SurfaceTransformation(spec),
                    colors = ButtonDefaults.buttonColors(containerColor = Light, contentColor = W.onAccent),
                    label = { Box(Modifier.fillMaxWidth(), contentAlignment = Alignment.Center) { Icon(Icons.Filled.Add, T("Eigene Zeit")) } },
                )
            }
        }
    }
}

/** Eigene Zeit wählen (Std./Min./Sek.); wird gespeichert und gestartet. */
@Composable
fun TimerCustomTime(onDone: () -> Unit) {
    val ctx = LocalContext.current
    TimePicker(
        initialTime = java.time.LocalTime.of(0, 3, 0),
        onTimePicked = { t ->
            val ms = t.toSecondOfDay() * 1000L
            if (ms >= 1000L) {
                val l = (customPresets(ctx) + ms).distinct().takeLast(6)
                Store.get(ctx).putString("wearTimerPresets", l.joinToString(","))
                TimerLogic.setTotal(ctx, ms); TimerLogic.start(ctx)
            }
            onDone()
        },
        timePickerType = TimePickerType.HoursMinutesSeconds24H,
    )
}

/** Laufender Timer: Lünette 5–60 wie bei Google (Bogen = Sekunden der laufenden Minute). */
@Composable
private fun TimerRun() {
    RegisterAmbient(true)
    val ctx = LocalContext.current
    val s by TimerLogic.state.collectAsStateWithLifecycle()
    val ambient = Ambient.on.value
    val atick = Ambient.tick.intValue
    val visible = isVisible()
    var tick by remember { mutableLongStateOf(System.currentTimeMillis()) }
    LaunchedEffect(s.running, ambient, atick, visible) {
        tick = System.currentTimeMillis()
        // Nur bei sichtbarem, hellem Display jede Viertelsekunde aktualisieren
        while (s.running && !ambient && visible) { tick = System.currentTimeMillis(); delay(250) }
    }
    val left = s.left(tick)
    val secFrac = ((left % 60_000L) / 60_000f).let { if (it == 0f && left > 0) 1f else it }
    BoxWithConstraints(Modifier.fillMaxSize().background(Color.Black), contentAlignment = Alignment.Center) {
        val d = minOf(maxWidth, maxHeight)
        Bezel(SECONDS, 5, if (ambient) 0f else secFrac, ambient)
        Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.Center) {
            Row(horizontalArrangement = Arrangement.spacedBy(d * 0.03f)) {
                // Reset: von vorn mit derselben Zeit
                Pill(Icons.Filled.Refresh, T("Reset"), d * 0.24f, d * 0.13f, W.surf2, W.accent, ambient) {
                    TimerLogic.reset(ctx); TimerLogic.start(ctx)
                }
                // Schließen: Timer beenden, zurück zur Auswahl
                Pill(Icons.Filled.Close, T("Schließen"), d * 0.24f, d * 0.13f, Selected, Light, ambient) { TimerLogic.reset(ctx) }
            }
            Spacer(Modifier.height(d * 0.03f))
            if (ambient) {
                val min = ((left + 59_999L) / 60_000L).coerceAtLeast(1L)
                Text(T("%d Min.", min.toInt()), fontSize = (d.value * 0.13f).sp, fontWeight = FontWeight.SemiBold, color = W.text)
            } else {
                Text(fmtTimer(left), fontSize = (d.value * 0.165f).sp, fontWeight = FontWeight.ExtraBold, color = W.text)
            }
            Text(if (ambient) s.label else s.label + " · " + T("von %s", fmtTimer(s.totalMs)),
                fontSize = (d.value * 0.04f).sp, color = W.muted, fontWeight = FontWeight.SemiBold, maxLines = 1)
            Spacer(Modifier.height(d * 0.04f))
            Pill(if (s.running) Icons.Filled.Pause else Icons.Filled.PlayArrow, if (s.running) T("Pause") else T("Start"),
                d * 0.36f, d * 0.17f, W.accent, W.onAccent, ambient) {
                if (s.running) TimerLogic.pause(ctx) else TimerLogic.start(ctx)
            }
        }
    }
}

// ------------------------------------------------------------------ Stoppuhr

/** Stoppuhr mit Lünette 5–60 wie bei Google: Bogen läuft jede Minute einmal herum. */
@Composable
fun StopwatchW() {
    val ctx = LocalContext.current
    LaunchedEffect(Unit) { StopwatchLogic.load(ctx) }
    val s by StopwatchLogic.state.collectAsStateWithLifecycle()
    RegisterAmbient(s.running)
    val ambient = Ambient.on.value
    val atick = Ambient.tick.intValue
    val visible = isVisible()
    var tick by remember { mutableLongStateOf(android.os.SystemClock.elapsedRealtime()) }
    LaunchedEffect(s.running, ambient, atick, visible) {
        tick = android.os.SystemClock.elapsedRealtime()
        // Hundertstel nur bei sichtbarem, hellem Display; im Hintergrund und Ruhezustand keine Schleife
        while (s.running && !ambient && visible) { tick = android.os.SystemClock.elapsedRealtime(); delay(50) }
    }
    val el = s.elapsed(if (s.running) tick else android.os.SystemClock.elapsedRealtime())
    val txt = StopwatchLogic.fmt(el)
    BoxWithConstraints(Modifier.fillMaxSize().background(Color.Black), contentAlignment = Alignment.Center) {
        val d = minOf(maxWidth, maxHeight)
        Bezel(SECONDS, 5, if (ambient) 0f else (el % 60_000L) / 60_000f, ambient)
        Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.Center) {
            Row(horizontalArrangement = Arrangement.spacedBy(d * 0.03f)) {
                Pill(Icons.Filled.Flag, T("Runde"), d * 0.24f, d * 0.13f, W.surf2, W.accent, ambient, enabled = s.running) { StopwatchLogic.lap(ctx) }
                Pill(Icons.Filled.Refresh, T("Reset"), d * 0.24f, d * 0.13f, Selected, Light, ambient, enabled = !s.running && el > 0) { StopwatchLogic.reset(ctx) }
            }
            Spacer(Modifier.height(d * 0.03f))
            if (ambient) {
                Text(T("%d Min.", (el / 60_000L).toInt()), fontSize = (d.value * 0.13f).sp, fontWeight = FontWeight.SemiBold, color = W.text)
            } else {
                val main = txt.substringBeforeLast(","); val frac = if ("," in txt) "," + txt.substringAfterLast(",") else ""
                Row(verticalAlignment = Alignment.Bottom) {
                    Text(main, fontSize = (d.value * 0.14f).sp, fontWeight = FontWeight.ExtraBold, color = W.text)
                    Text(frac, fontSize = (d.value * 0.095f).sp, fontWeight = FontWeight.ExtraBold, color = W.text)
                }
            }
            val laps = s.laps
            Text(if (laps.isNotEmpty() && !ambient) T("Runde %d", laps.size + 1) + " · " + StopwatchLogic.fmt(el - laps.last()) else " ",
                fontSize = (d.value * 0.04f).sp, color = W.muted, fontWeight = FontWeight.SemiBold, maxLines = 1)
            Spacer(Modifier.height(d * 0.04f))
            Pill(if (s.running) Icons.Filled.Pause else Icons.Filled.PlayArrow, if (s.running) T("Pause") else T("Start"),
                d * 0.36f, d * 0.17f, W.accent, W.onAccent, ambient) { StopwatchLogic.toggle(ctx) }
        }
    }
}
