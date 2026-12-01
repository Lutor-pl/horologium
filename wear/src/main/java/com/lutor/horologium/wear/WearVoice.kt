package com.lutor.horologium.wear

import android.content.Intent
import android.os.Bundle
import android.provider.AlarmClock
import android.widget.Toast
import androidx.activity.ComponentActivity
import com.lutor.horologium.shared.RingService
import com.lutor.horologium.shared.Store
import com.lutor.horologium.shared.T
import com.lutor.horologium.shared.TimerLogic
import com.lutor.horologium.shared.Vib
import java.util.Calendar

/**
 * Nimmt Sprachbefehle (Gemini) und Befehle anderer Apps auf der Watch an – wie die Handy-App.
 * Ein so gestellter Wecker wird gespeichert, geplant und mit dem Handy synchronisiert.
 */
class WearVoiceActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        runCatching { handle(intent) }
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
                    vibration = if (i.getBooleanExtra(AlarmClock.EXTRA_VIBRATE, true)) Vib.STARK else Vib.SANFT,
                )
                store.upsert(a)   // plant den Wecker und synchronisiert mit dem Handy
                runCatching { com.lutor.horologium.shared.SleepManager.scheduleReminder(this) }
                Toast.makeText(this, T("Wecker %s gestellt", a.timeText), Toast.LENGTH_SHORT).show()
                if (!i.getBooleanExtra(AlarmClock.EXTRA_SKIP_UI, false)) openMain(null)
            }
            AlarmClock.ACTION_SET_TIMER -> {
                val sec = i.getIntExtra(AlarmClock.EXTRA_LENGTH, 0)
                if (sec <= 0) { openMain("timer"); return }
                TimerLogic.setTotal(this, sec * 1000L)
                TimerLogic.setLabel(this, i.getStringExtra(AlarmClock.EXTRA_MESSAGE) ?: T("Timer"))
                TimerLogic.start(this)   // läuft synchron auch auf dem Handy
                Toast.makeText(this, T("Timer gestartet"), Toast.LENGTH_SHORT).show()
                if (!i.getBooleanExtra(AlarmClock.EXTRA_SKIP_UI, false)) openMain("timer")
            }
            AlarmClock.ACTION_DISMISS_ALARM, AlarmClock.ACTION_DISMISS_TIMER -> if (RingService.current.value != null) RingService.dismiss(this)
            AlarmClock.ACTION_SNOOZE_ALARM -> if (RingService.current.value != null) RingService.snooze(this)
            AlarmClock.ACTION_SHOW_TIMERS -> openMain("timer")
            else -> openMain(null)
        }
    }

    private fun openMain(tab: String?) = startActivity(
        Intent(this, WearMainActivity::class.java)
            .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP or Intent.FLAG_ACTIVITY_SINGLE_TOP)
            .apply { putExtra("open", tab ?: "home") })
}
