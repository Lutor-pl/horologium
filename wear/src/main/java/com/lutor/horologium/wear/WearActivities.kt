/*
 * Horologium – Wecker für Handy und Watch
 * © 2026 Lutor. Alle Rechte vorbehalten.
 */
package com.lutor.horologium.wear

import androidx.compose.runtime.getValue
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.clickable
import androidx.compose.foundation.basicMarquee
import com.lutor.horologium.shared.T
import android.content.Intent
import android.os.Build
import android.os.Bundle
import android.view.WindowManager
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.foundation.background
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
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.wear.compose.material3.Icon as WIcon
import androidx.wear.compose.material3.MaterialTheme
import androidx.wear.compose.material3.Text
import com.lutor.horologium.shared.RingService
import com.lutor.horologium.shared.Scheduler
import com.lutor.horologium.shared.Store
import kotlinx.coroutines.delay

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
                if (s.kind == Scheduler.KIND_TIMER) TimeUpScreen(this@WearRingActivity)
                else AlarmRingScreen(this@WearRingActivity, s.title, s.time)
            }
        }
    }
}


