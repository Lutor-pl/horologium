/*
 * Horologium – Wecker für Handy und Watch
 * © 2026 Lutor. Alle Rechte vorbehalten.
 */
package com.lutor.horologium.mobile

import androidx.compose.runtime.getValue
import androidx.compose.foundation.basicMarquee
import com.lutor.horologium.shared.T
import android.app.KeyguardManager
import android.content.Intent
import android.os.Build
import android.os.Bundle
import android.provider.AlarmClock
import android.view.WindowManager
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.NotificationsActive
import androidx.compose.material3.Button
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.lutor.horologium.shared.RingService
import com.lutor.horologium.shared.Scheduler
import com.lutor.horologium.shared.SleepManager
import com.lutor.horologium.shared.Store
import com.lutor.horologium.shared.TimerLogic
import java.util.Calendar

/** Vollbild beim Klingeln: Schlummern / Aus. */
class RingActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        if (Build.VERSION.SDK_INT >= 27) {
            setShowWhenLocked(true); setTurnScreenOn(true)
            getSystemService(KeyguardManager::class.java).requestDismissKeyguard(this, null)
        } else @Suppress("DEPRECATION") window.addFlags(WindowManager.LayoutParams.FLAG_SHOW_WHEN_LOCKED or WindowManager.LayoutParams.FLAG_TURN_SCREEN_ON)
        window.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
        setContent {
            HoroTheme {
                val st by RingService.ringing.collectAsStateWithLifecycle()
                LaunchedEffect(st) { if (st == null) { kotlinx.coroutines.delay(4000); if (RingService.ringing.value == null) finish() } }
                val s = st ?: return@HoroTheme
                Surface(Modifier.fillMaxSize(), color = MaterialTheme.colorScheme.background) {
                    Column(Modifier.fillMaxSize().padding(28.dp), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.Center) {
                        Icon(Icons.Outlined.NotificationsActive, null, tint = cs.primary, modifier = Modifier.size(40.dp))
                        Spacer(Modifier.height(10.dp))
                        Text(s.title, fontSize = 20.sp, fontWeight = FontWeight.Bold, color = cs.primary, maxLines = 1, modifier = Modifier.basicMarquee())
                        Text(if (s.kind == Scheduler.KIND_TIMER) "0:00" else s.time, fontSize = 96.sp, fontWeight = FontWeight.ExtraBold)
                        Text(if (s.kind == Scheduler.KIND_TIMER) s.subtitle else T("Guten Morgen") + " · " + s.subtitle, color = cs.onSurfaceVariant, fontSize = 16.sp, maxLines = 1, modifier = Modifier.basicMarquee())
                        Spacer(Modifier.height(48.dp))
                        Row(horizontalArrangement = Arrangement.spacedBy(16.dp)) {
                            if (s.kind != Scheduler.KIND_TIMER) FilledTonalButton(onClick = { RingService.snooze(this@RingActivity) }, modifier = Modifier.width(150.dp).height(64.dp), shape = RoundedCornerShape(32.dp)) {
                                Text(T("Schlummern"), fontSize = 17.sp, maxLines = 1, modifier = Modifier.basicMarquee())
                            }
                            Button(onClick = { RingService.dismiss(this@RingActivity) }, modifier = Modifier.width(150.dp).height(64.dp), shape = RoundedCornerShape(32.dp)) {
                                Text(T("Aus"), fontSize = 18.sp, fontWeight = FontWeight.Bold)
                            }
                        }
                    }
                }
            }
        }
    }
}

/**
 * Sprachbefehle (Gemini/Assistant) und andere Apps: Wecker stellen, Timer starten,
 * Wecker anzeigen, ausschalten, schlummern.
 */
class VoiceActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        handle(intent)
        finish()
    }

    private fun handle(i: Intent) {
        val store = Store.get(this)
        when (i.action) {
            AlarmClock.ACTION_SET_ALARM -> {
                if (!i.hasExtra(AlarmClock.EXTRA_HOUR)) { openMain(null); return }
                val h = i.getIntExtra(AlarmClock.EXTRA_HOUR, 7).coerceIn(0, 23)
                val m = i.getIntExtra(AlarmClock.EXTRA_MINUTES, 0).coerceIn(0, 59)
                // Android: 1 = Sonntag … 7 = Samstag  →  Horologium: 1 = Montag … 7 = Sonntag
                val days = i.getIntegerArrayListExtra(AlarmClock.EXTRA_DAYS)?.map { if (it == Calendar.SUNDAY) 7 else it - 1 }?.toSet() ?: emptySet()
                val a = store.newAlarm(h, m).copy(
                    name = i.getStringExtra(AlarmClock.EXTRA_MESSAGE) ?: "",
                    days = days,
                    vibration = if (i.getBooleanExtra(AlarmClock.EXTRA_VIBRATE, true)) com.lutor.horologium.shared.Vib.STARK else com.lutor.horologium.shared.Vib.SANFT,
                )
                store.upsert(a)
                android.widget.Toast.makeText(this, T("Wecker %s gestellt", a.timeText), android.widget.Toast.LENGTH_SHORT).show()
                if (!i.getBooleanExtra(AlarmClock.EXTRA_SKIP_UI, false)) openMain(null)
            }
            AlarmClock.ACTION_SET_TIMER -> {
                val sec = i.getIntExtra(AlarmClock.EXTRA_LENGTH, 0)
                if (sec <= 0) { openMain("timer"); return }
                TimerLogic.setTotal(this, sec * 1000L)
                TimerLogic.setLabel(this, i.getStringExtra(AlarmClock.EXTRA_MESSAGE) ?: T("Timer"))
                TimerLogic.start(this)
                android.widget.Toast.makeText(this, T("Timer gestartet"), android.widget.Toast.LENGTH_SHORT).show()
                if (!i.getBooleanExtra(AlarmClock.EXTRA_SKIP_UI, false)) openMain("timer")
            }
            AlarmClock.ACTION_DISMISS_ALARM, AlarmClock.ACTION_DISMISS_TIMER -> if (RingService.current.value != null) RingService.dismiss(this)
            AlarmClock.ACTION_SNOOZE_ALARM -> if (RingService.current.value != null) RingService.snooze(this)
            AlarmClock.ACTION_SHOW_TIMERS -> openMain("timer")
            else -> openMain(null)
        }
        SleepManager.scheduleReminder(this)
    }

    private fun openMain(tab: String?) =
        startActivity(Intent(this, MainActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK).apply { tab?.let { putExtra("open", it) } })
}
