/*
 * Horologium – Wecker für Handy und Watch
 * © 2026 Lutor. Alle Rechte vorbehalten.
 */
package com.lutor.horologium.wear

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
                Column(Modifier.fillMaxSize().background(W.bg).padding(horizontal = 20.dp, vertical = 14.dp), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.Center) {
                    Text(if (s.kind == Scheduler.KIND_TIMER) T("Timer abgelaufen") else s.title, color = W.muted, fontSize = 14.sp, fontWeight = FontWeight.Bold, textAlign = TextAlign.Center, maxLines = 1, modifier = Modifier.fillMaxWidth(0.7f).basicMarquee())
                    Text(if (s.kind == Scheduler.KIND_TIMER) "0:00" else s.time, fontSize = 34.sp, fontWeight = FontWeight.ExtraBold, color = MaterialTheme.colorScheme.primary)
                    Spacer(Modifier.height(6.dp))
                    // Großer, eindeutiger Aus-Knopf
                    Button(onClick = { RingService.dismiss(this@WearRingActivity) }, modifier = Modifier.fillMaxWidth(0.9f).height(92.dp),
                        icon = { WIcon(Icons.Filled.Close, null, modifier = Modifier.size(32.dp)) }, label = { Text(T("Aus"), fontSize = 28.sp, fontWeight = FontWeight.ExtraBold) })
                    if (s.kind != Scheduler.KIND_TIMER) {
                        Spacer(Modifier.height(8.dp))
                        Button(onClick = { RingService.snooze(this@WearRingActivity) }, modifier = Modifier.fillMaxWidth(0.56f).height(38.dp),
                            colors = ButtonDefaults.filledTonalButtonColors(),
                            label = { Text(T("Schlummern"), fontSize = 13.sp, fontWeight = FontWeight.Bold) })
                    }
                }
            }
        }
    }
}
