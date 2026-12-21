/*
 * Horologium – Wecker für Handy und Watch
 * © 2026 Lutor. Alle Rechte vorbehalten.
 */
package com.lutor.horologium.mobile

import android.view.HapticFeedbackConstants
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameMillis
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.composed
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shadow
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlin.math.exp
import kotlin.math.pow

/** Herzschlag „ba-dum“: kräftiger und schwächerer Schlag; p = 0..1 innerhalb eines Schlags. */
fun heart(p: Float): Float {
    fun g(c: Float) = exp(-((p - c) / 0.055f).pow(2))
    return 0.22f * g(0.08f) + 0.12f * g(0.30f)
}

/** Laufende Zeit in ms – wird in jedem Bild neu gelesen (für Pochen und laufende Sekunden). */
@Composable
fun rememberFrameTime(active: Boolean = true): Long {
    var t by remember { mutableLongStateOf(System.currentTimeMillis()) }
    // Nur solange etwas läuft jedes Bild neu zeichnen – spart Akku und hält Knöpfe bedienbar
    LaunchedEffect(active) { while (active) withFrameMillis { t = System.currentTimeMillis() } }
    return t
}

/** Leichter Tick (Haptik), z. B. beim Umschalten oder Wischen. */
@Composable
fun rememberTick(): () -> Unit {
    val v = LocalView.current
    return remember(v) { { v.performHapticFeedback(HapticFeedbackConstants.CLOCK_TICK) } }
}

/** Kurzer, deutlich spürbarer Tick über den Vibrationsmotor (unabhängig von den Touch-Feedback-Einstellungen). */
@Composable
fun rememberVibTick(): () -> Unit {
    val ctx = androidx.compose.ui.platform.LocalContext.current
    return remember(ctx) { {
        val vib = if (android.os.Build.VERSION.SDK_INT >= 31) ctx.getSystemService(android.os.VibratorManager::class.java).defaultVibrator
            else @Suppress("DEPRECATION") ctx.getSystemService(android.os.Vibrator::class.java)
        runCatching { vib?.vibrate(android.os.VibrationEffect.createOneShot(22, 200)) }
        Unit
    } }
}

/** Deutliches Feedback als Herzschlag „ba-dum“ (Wecker an/aus). */
@Composable
fun rememberStrongTick(): () -> Unit {
    val ctx = androidx.compose.ui.platform.LocalContext.current
    val v = LocalView.current
    return remember(ctx) { {
        val vib = if (android.os.Build.VERSION.SDK_INT >= 31) ctx.getSystemService(android.os.VibratorManager::class.java).defaultVibrator
            else @Suppress("DEPRECATION") ctx.getSystemService(android.os.Vibrator::class.java)
        runCatching {
            val t = longArrayOf(0, 45, 120, 35)
            vib.vibrate(if (vib.hasAmplitudeControl()) android.os.VibrationEffect.createWaveform(t, intArrayOf(0, 255, 0, 150), -1)
                else android.os.VibrationEffect.createWaveform(t, -1))
        }.onFailure { v.performHapticFeedback(HapticFeedbackConstants.LONG_PRESS) }
        Unit
    } }
}

/** Antippen ohne grauen Klick-Schatten (das Design arbeitet nur mit Schrift). */
// Die Interaktionsquelle muss gemerkt werden: eine neue bei jedem Neuzeichnen bricht laufende Tipper ab
// (das war der Grund, warum Start/Pause/Runde bei laufender Stoppuhr oft nicht reagiert haben).
fun Modifier.tap(onClick: () -> Unit): Modifier = this.composed {
    clickable(interactionSource = remember { MutableInteractionSource() }, indication = null, onClick = onClick)
}

/** Uhrzeit groß und dünn, Doppelpunkt in der Akzentfarbe. */
@Composable
fun BigTime(h: String, m: String, size: TextUnit, color: Color, colon: Color, colonAlpha: Float = 1f, weight: Int = 200, modifier: Modifier = Modifier) {
    Text(buildAnnotatedString {
        append(h)
        withStyle(SpanStyle(color = colon.copy(alpha = colon.alpha * colonAlpha))) { append(":") }
        append(m)
    }, modifier, color = color, fontSize = size, fontWeight = FontWeight(weight), fontFamily = AppFont, maxLines = 1,
        style = TextStyle(fontFeatureSettings = "tnum", lineHeight = size))
}

/** Titel oben links in der Akzentfarbe. */
@Composable
fun PageTitle(text: String, modifier: Modifier = Modifier, trailing: @Composable RowScope.() -> Unit = {}) {
    Row(modifier.fillMaxWidth().padding(start = 24.dp, end = 12.dp, top = 14.dp).heightIn(min = 40.dp), verticalAlignment = Alignment.CenterVertically) {
        Text(text, color = hc.acc, fontSize = 16.sp, fontWeight = FontWeight.SemiBold, fontFamily = AppFont, modifier = Modifier.weight(1f))
        trailing()
    }
}

/** Abschnitt-Überschrift (klein, Akzentfarbe, Großbuchstaben). */
@Composable
fun Sec(text: String) = Text(text.uppercase(), color = hc.acc, fontSize = 13.sp, fontWeight = FontWeight.Bold, fontFamily = AppFont,
    letterSpacing = 0.6.sp, modifier = Modifier.padding(start = 24.dp, top = 22.dp, bottom = 6.dp))

/** Einstellungszeile: links Name, rechts Wert (optional in Akzentfarbe). Nur Schrift, unten eine feine Linie. */
@Composable
fun CRow(label: String, value: String? = null, accent: Boolean = false, onClick: (() -> Unit)? = null, trailing: (@Composable RowScope.() -> Unit)? = null) {
    Column {
        Row(Modifier.fillMaxWidth().then(if (onClick != null) Modifier.tap(onClick) else Modifier).heightIn(min = 56.dp).padding(horizontal = 24.dp),
            verticalAlignment = Alignment.CenterVertically) {
            Text(label, color = hc.fg, fontSize = 16.sp, fontFamily = AppFont, modifier = Modifier.weight(1f))
            if (value != null) Text(value, color = if (accent) hc.acc else hc.mut, fontSize = 15.sp, fontFamily = AppFont, textAlign = TextAlign.End, modifier = Modifier.padding(start = 12.dp))
            trailing?.invoke(this)
        }
        HorizontalDivider(color = hc.line, thickness = 1.dp)
    }
}

/** Auswahl als Schrift: die gewählte Option leuchtet in der Akzentfarbe. */
@Composable
fun GlowText(text: String, on: Boolean, size: TextUnit = 15.sp, modifier: Modifier = Modifier) =
    Text(text, modifier, color = if (on) hc.acc else hc.mut, fontSize = size, fontFamily = AppFont,
        fontWeight = if (on) FontWeight.Bold else FontWeight.Normal,
        style = TextStyle(shadow = if (on) Shadow(hc.acc.copy(alpha = 0.6f), blurRadius = 18f) else null))

/** Aktion nur als Schrift in der Akzentfarbe (statt Knopf). */
@Composable
fun TextAction(text: String, modifier: Modifier = Modifier, size: TextUnit = 19.sp, color: Color = hc.acc, onClick: () -> Unit) =
    Box(modifier.fillMaxWidth().tap(onClick).padding(vertical = 14.dp), contentAlignment = Alignment.Center) {
        Text(text, color = color, fontSize = size, fontWeight = FontWeight.SemiBold, fontFamily = AppFont)
    }

/** Kleine Leerzeile. */
@Composable
fun Gap(h: Int) = androidx.compose.foundation.layout.Spacer(Modifier.height(h.dp))

/** Spaltenabstand-Helfer. */
val Col8 = Arrangement.spacedBy(8.dp)

fun pad2(n: Int) = n.toString().padStart(2, '0')
