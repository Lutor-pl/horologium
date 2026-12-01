/*
 * Horologium – Wecker für Handy und Watch
 * © 2026 Lutor. Alle Rechte vorbehalten.
 */
package com.lutor.horologium.wear

import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.clickable
import androidx.compose.foundation.basicMarquee
import com.lutor.horologium.shared.T
import com.lutor.horologium.shared.durText
import com.lutor.horologium.shared.clockFormatter
import android.app.PendingIntent
import android.content.ComponentName
import android.content.Intent
import android.graphics.drawable.Icon
import android.os.Build
import android.os.Bundle
import android.view.WindowManager
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.outlined.Bedtime
import androidx.compose.material.icons.outlined.WbSunny
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.wear.compose.material3.Button
import androidx.wear.compose.material3.ButtonDefaults
import androidx.wear.compose.material3.Icon as WIcon
import androidx.wear.compose.material3.MaterialTheme
import androidx.wear.compose.material3.Text
import com.lutor.horologium.shared.RingService
import com.lutor.horologium.shared.Scheduler
import com.lutor.horologium.shared.SleepManager
import com.lutor.horologium.shared.Store
import kotlinx.coroutines.delay
import java.time.Duration
import java.time.ZonedDateTime

/** Klingel-Bildschirm auf der Watch, danach ggf. T("Guten Morgen · im Bett verbracht"). */
class WearRingActivity : ComponentActivity() {
    /** Vom Wecker direkt geöffnet: Ton und Vibration hier starten (die App ist jetzt im Vordergrund). */
    private fun startRingFrom(i: Intent?) {
        val id = i?.getStringExtra(Scheduler.EXTRA_ID) ?: return
        val kind = i.getStringExtra(Scheduler.EXTRA_KIND) ?: Scheduler.KIND_ALARM
        if (RingService.ringing.value?.id == id) return   // klingelt schon (Sicherheits-Signal war schneller) → nur anzeigen
        // Nicht auf „an“ prüfen: einmalige Wecker werden beim Klingeln schon ausgeschaltet.
        if (kind == Scheduler.KIND_ALARM && Store.get(this).alarm(id) == null) { finish(); return }
        runCatching {
            androidx.core.content.ContextCompat.startForegroundService(this,
                Intent(this, RingService::class.java).putExtra(Scheduler.EXTRA_ID, id).putExtra(Scheduler.EXTRA_KIND, kind))
        }
        Scheduler.rescheduleAll(this)
        i.removeExtra(Scheduler.EXTRA_ID)
    }

    override fun onNewIntent(intent: Intent) { super.onNewIntent(intent); startRingFrom(intent) }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        if (savedInstanceState == null) startRingFrom(intent)
        if (Build.VERSION.SDK_INT >= 27) { setShowWhenLocked(true); setTurnScreenOn(true) }
        window.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
        setContent {
            WearTheme {
                val st by RingService.ringing.collectAsStateWithLifecycle()
                val s = st
                if (s == null) {
                    // Dienst startet evtl. gerade erst – kurz warten, bevor geschlossen wird
                    LaunchedEffect(Unit) { delay(4000); if (RingService.ringing.value == null) finish() }
                    return@WearTheme
                }
                RingScreen(s.kind == Scheduler.KIND_TIMER, if (s.kind == Scheduler.KIND_TIMER) T("Timer abgelaufen") else s.title,
                    if (s.kind == Scheduler.KIND_TIMER) "0:00" else s.time,
                    onOff = { RingService.dismiss(this@WearRingActivity) }, onSnooze = { RingService.snooze(this@WearRingActivity) })
            }
        }
    }
}


/**
 * Klingel-Bildschirm (Entwurf „Vorschlag 3“): Name und Uhrzeit oben, großer „Aus“-Knopf, der sich seitlich
 * an den runden Rand schmiegt, darunter ein roter „Schlummern“-Knopf mit Abstand zum Rand.
 * Alle Maße relativ zur Display-Größe, damit es auf jeder Uhr passt.
 */
@androidx.compose.runtime.Composable
fun RingScreen(isTimer: Boolean, title: String, time: String, onOff: () -> Unit, onSnooze: () -> Unit) {
    androidx.compose.foundation.layout.BoxWithConstraints(Modifier.fillMaxSize().background(androidx.compose.ui.graphics.Color.Black)) {
        val w = minOf(maxWidth, maxHeight)
        val d = androidx.compose.ui.platform.LocalDensity.current
        fun sp(f: Float) = with(d) { (w * f).toSp() }
        val cs = MaterialTheme.colorScheme
        // Name + Uhrzeit
        Column(Modifier.fillMaxWidth().padding(top = w * 0.115f), horizontalAlignment = Alignment.CenterHorizontally) {
            Text(title, color = W.muted, fontSize = sp(0.046f), fontWeight = FontWeight.Bold,
                maxLines = 1, textAlign = TextAlign.Center, modifier = Modifier.fillMaxWidth(0.6f).basicMarquee())
            Text(time, color = androidx.compose.ui.graphics.Color(0xFFF2F2F2), fontSize = sp(0.118f), fontWeight = FontWeight.ExtraBold, lineHeight = sp(0.125f))
        }
        // „Aus“: fast volle Breite, stark gerundet → folgt seitlich der runden Uhr
        Box(Modifier.align(Alignment.TopCenter).padding(top = w * 0.38f).width(w * 0.95f).height(w * 0.345f)
            .clip(androidx.compose.foundation.shape.RoundedCornerShape(percent = 50)).background(cs.primary).clickable(onClick = onOff),
            contentAlignment = Alignment.Center) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                WIcon(Icons.Filled.Close, null, tint = cs.onPrimary, modifier = Modifier.size(w * 0.12f))
                Spacer(Modifier.width(w * 0.03f))
                Text(T("Aus"), color = cs.onPrimary, fontSize = sp(0.12f), fontWeight = FontWeight.ExtraBold)
            }
        }
        // „Schlummern“: rot, folgt unten dem runden Rand (gleichmäßiger Abstand), alle Ecken gerundet
        if (!isTimer) Box(Modifier.align(Alignment.TopCenter).padding(top = w * SNOOZE_TOP).width(w).height(w * (1f - SNOOZE_TOP))
            .clip(SnoozeShape).background(androidx.compose.ui.graphics.Color(0xFFC9473F)).clickable(onClick = onSnooze),
            contentAlignment = Alignment.TopCenter) {
            Text(T("Schlummern"), color = androidx.compose.ui.graphics.Color.White, fontSize = sp(0.05f), fontWeight = FontWeight.ExtraBold,
                maxLines = 1, modifier = Modifier.padding(top = w * 0.045f))
        }
    }
}




private const val SNOOZE_TOP = 0.758f

/**
 * Form der Schlummern-Taste, berechnet für ein rundes Display: Unterkante = Kreisbogen parallel zum Rand,
 * Übergänge zu den Seiten und obere Ecken weich gerundet. Die Box ist so breit wie das Display und reicht
 * von SNOOZE_TOP bis ganz nach unten.
 */
private val SnoozeShape = androidx.compose.foundation.shape.GenericShape { size, _ ->
    val d = size.width                        // Display-Durchmesser
    val top = d * SNOOZE_TOP                  // Abstand Box-Oberkante zur Display-Oberkante
    val cx = d / 2f; val cy = d / 2f - top    // Kreismitte in Box-Koordinaten
    val r = d / 2f - d * 0.032f               // Rand-Abstand
    val xl = d * 0.19f; val xr = d - xl
    val rt = d * 0.059f; val f = d * 0.043f
    val yi = cy + kotlin.math.sqrt(r * r - (xr - cx) * (xr - cx))
    val th = kotlin.math.atan2(yi - cy, xr - cx); val dl = f / r
    val ex = cx + r * kotlin.math.cos(th + dl); val ey = cy + r * kotlin.math.sin(th + dl)
    val lx = cx + r * kotlin.math.cos(Math.PI.toFloat() - th - dl); val ly = cy + r * kotlin.math.sin(Math.PI.toFloat() - th - dl)
    val start = Math.toDegrees((th + dl).toDouble()).toFloat()
    val sweep = Math.toDegrees((Math.PI - 2 * th - 2 * dl)).toFloat()
    moveTo(xl + rt, 0f); lineTo(xr - rt, 0f)
    quadraticTo(xr, 0f, xr, rt)
    lineTo(xr, yi - f)
    quadraticTo(xr, yi, ex, ey)
    arcTo(androidx.compose.ui.geometry.Rect(cx - r, cy - r, cx + r, cy + r), start, sweep, false)
    quadraticTo(xl, yi, xl, yi - f)
    lineTo(xl, rt)
    quadraticTo(xl, 0f, xl + rt, 0f)
    close()
}
