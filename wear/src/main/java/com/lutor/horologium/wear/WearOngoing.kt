package com.lutor.horologium.wear

import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.wear.ongoing.OngoingActivity
import androidx.wear.ongoing.Status
import com.lutor.horologium.shared.StopwatchLogic
import com.lutor.horologium.shared.T
import com.lutor.horologium.shared.TimerLogic
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.launch

/**
 * „Laufende Aktivität“ für Timer und Stoppuhr auf der Watch.
 * Solange ein Timer oder die Stoppuhr läuft, hält Wear OS Horologium im Vordergrund
 * (statt nach kurzer Zeit zum Zifferblatt zu wechseln) und zeigt auf dem Zifferblatt ein Symbol zum Zurückkehren.
 */
object WearOngoing {
    private const val CHANNEL = "running"
    private const val ID_TIMER = 41
    private const val ID_STOPWATCH = 42

    fun start(app: Context) {
        val nm = app.getSystemService(NotificationManager::class.java)
        nm.createNotificationChannel(NotificationChannel(CHANNEL, T("Läuft gerade"), NotificationManager.IMPORTANCE_LOW).apply { setSound(null, null); enableVibration(false) })
        CoroutineScope(SupervisorJob() + Dispatchers.Main).launch {
            combine(TimerLogic.state, StopwatchLogic.state) { t, s -> t to s }.collect { (t, s) ->
                if (t.running || t.paused) postTimer(app, t.running, t.endAt, t.pausedLeft, t.label) else cancel(app, ID_TIMER)
                if (s.running) postStopwatch(app, s.startedAt, s.accumulated) else cancel(app, ID_STOPWATCH)
            }
        }
    }

    private fun open(ctx: Context, tab: String, req: Int) = PendingIntent.getActivity(ctx, req,
        Intent(ctx, WearMainActivity::class.java).putExtra("open", tab)
            .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP or Intent.FLAG_ACTIVITY_SINGLE_TOP),
        PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE)

    private fun post(ctx: Context, id: Int, title: String, status: Status, touch: PendingIntent) {
        if (!NotificationManagerCompat.from(ctx).areNotificationsEnabled()) return
        val b = NotificationCompat.Builder(ctx, CHANNEL)
            .setSmallIcon(R.drawable.ic_stat_horologium)
            .setContentTitle(title)
            .setOngoing(true).setOnlyAlertOnce(true).setSilent(true)
            .setCategory(NotificationCompat.CATEGORY_STOPWATCH)
            .setContentIntent(touch)
        OngoingActivity.Builder(ctx, id, b)
            .setStaticIcon(R.drawable.ic_stat_horologium)
            .setTouchIntent(touch)
            .setStatus(status)
            .build().apply(ctx)
        runCatching { NotificationManagerCompat.from(ctx).notify(id, b.build()) }
    }

    private fun postTimer(ctx: Context, running: Boolean, endAt: Long, pausedLeft: Long, label: String) {
        // Countdown bis zum Ende; pausiert: stehende Restzeit
        val part = if (running) Status.TimerPart(endAt) else Status.TimerPart(System.currentTimeMillis() + pausedLeft, pausedLeft)
        val st = Status.Builder().addTemplate("#t#").addPart("t", part).build()
        post(ctx, ID_TIMER, label.ifBlank { T("Timer") }, st, open(ctx, "timer", ID_TIMER))
    }

    private fun postStopwatch(ctx: Context, startedAt: Long, accumulated: Long) {
        // startedAt ist elapsedRealtime → in Wanduhrzeit umrechnen
        val base = System.currentTimeMillis() - (android.os.SystemClock.elapsedRealtime() - startedAt) - accumulated
        val st = Status.Builder().addTemplate("#t#").addPart("t", Status.StopwatchPart(base)).build()
        post(ctx, ID_STOPWATCH, T("Stoppuhr"), st, open(ctx, "stopwatch", ID_STOPWATCH))
    }

    private fun cancel(ctx: Context, id: Int) = runCatching { NotificationManagerCompat.from(ctx).cancel(id) }
}
