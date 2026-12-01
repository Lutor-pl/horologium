/*
 * Horologium – Wecker für Handy und Watch
 * © 2026 Lutor. Alle Rechte vorbehalten.
 */
package com.lutor.horologium.shared

import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.pm.ServiceInfo
import android.media.AudioAttributes
import android.media.MediaPlayer
import android.media.RingtoneManager
import android.net.Uri
import android.os.Build
import android.os.Handler
import android.os.IBinder
import android.os.Looper
import android.os.PowerManager
import android.os.VibrationEffect
import android.os.Vibrator
import android.os.VibratorManager
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.core.app.ServiceCompat
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow

object Notif {
    const val CH_ALARM = "alarm"
    const val CH_INFO = "info"
    const val CH_SYNC = "sync"
    const val ID_RING = 1001
    const val ID_SYNC = 1002
    const val ID_SLEEP = 1003
    const val ID_BED = 1004
    const val ID_TIMER_RUN = 1005
    const val ID_RING_ALERT = 1006

    fun ensure(ctx: Context) {
        val nm = ctx.getSystemService(NotificationManager::class.java)
        nm.createNotificationChannel(NotificationChannel(CH_ALARM, T("Wecker & Timer"), NotificationManager.IMPORTANCE_HIGH).apply {
            setSound(null, null); enableVibration(false); setBypassDnd(true)
        })
        nm.createNotificationChannel(NotificationChannel(CH_INFO, T("Schlaf & Hinweise"), NotificationManager.IMPORTANCE_DEFAULT))
        nm.createNotificationChannel(NotificationChannel(CH_SYNC, T("Synchronisierung"), NotificationManager.IMPORTANCE_DEFAULT))
    }

    fun openAppPi(ctx: Context, extra: String? = null): PendingIntent {
        val i = Intent(Scheduler.ACTION_MAIN).setPackage(ctx.packageName)
            .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP)
        extra?.let { i.putExtra("open", it) }
        return PendingIntent.getActivity(ctx, (extra ?: "main").hashCode(), i, PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE)
    }
}

/** Plattform-spezifische Einstellungen: Handy oder Watch? (setzt die jeweilige App beim Start). */
object Platform {
    @Volatile var isWatch: Boolean = false
    @Volatile var smallIcon: Int = android.R.drawable.ic_lock_idle_alarm
    @Volatile var is24h: Boolean = true
}

class AlarmReceiver : BroadcastReceiver() {
    override fun onReceive(ctx: Context, intent: Intent) {
        val id = intent.getStringExtra(Scheduler.EXTRA_ID) ?: return
        val kind = intent.getStringExtra(Scheduler.EXTRA_KIND) ?: Scheduler.KIND_ALARM
        if (kind == Scheduler.KIND_ALARM || kind == Scheduler.KIND_SNOOZE) {
            val a = Store.get(ctx).alarm(id) ?: return
            if (kind == Scheduler.KIND_SNOOZE) Store.get(ctx).putLong("snoozeUntil:$id", 0L)
            // Auf der Watch: nur klingeln, wenn "Klingeln" oder Vibration gewünscht – Vibration immer.
            if (!a.enabled && kind == Scheduler.KIND_ALARM) return
        }
        val svc = Intent(ctx, RingService::class.java).putExtra(Scheduler.EXTRA_ID, id).putExtra(Scheduler.EXTRA_KIND, kind)
        androidx.core.content.ContextCompat.startForegroundService(ctx, svc)
        // Klingel-Bildschirm direkt hier öffnen: Während der Wecker-Übertragung von setAlarmClock erlaubt
        // Android den Start aus dem Hintergrund (aus dem Dienst heraus wird er blockiert).
        runCatching {
            ctx.startActivity(Intent(Scheduler.ACTION_RING_UI).setPackage(ctx.packageName)
                .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_NO_USER_ACTION))
        }
        // Wiederkehrende Wecker neu planen
        Scheduler.rescheduleAll(ctx)
    }
}

class BootReceiver : BroadcastReceiver() {
    override fun onReceive(ctx: Context, intent: Intent) {
        Scheduler.rescheduleAll(ctx)
        SleepManager.scheduleReminder(ctx)
        TimerLogic.restore(ctx)
    }
}

/** Zustand des gerade klingelnden Weckers – für die Klingel-Oberfläche. */
data class RingState(val id: String, val kind: String, val title: String, val time: String, val subtitle: String)

/**
 * Spielt Weckton (ansteigend) und Vibration (stark/mittel/sanft, ansteigend) ab und zeigt die
 * Klingel-Oberfläche als Vollbild-Benachrichtigung.
 */
class RingService : Service() {
    private var player: MediaPlayer? = null
    private var screenWake: PowerManager.WakeLock? = null
    private var vibrator: Vibrator? = null
    private val h = Handler(Looper.getMainLooper())
    private var wake: PowerManager.WakeLock? = null
    private var step = 0

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        val action = intent?.action
        if (action == ACT_DISMISS || action == ACT_SNOOZE) {
            val id = current.value?.id
            if (id != null) handleStop(this, id, current.value!!.kind, action == ACT_SNOOZE, fromRemote = intent.getBooleanExtra("remote", false))
            stopSelfClean(); return START_NOT_STICKY
        }
        val id = intent?.getStringExtra(Scheduler.EXTRA_ID) ?: run { stopSelfClean(); return START_NOT_STICKY }
        val kind = intent.getStringExtra(Scheduler.EXTRA_KIND) ?: Scheduler.KIND_ALARM
        Notif.ensure(this)
        val store = Store.get(this)
        val state: RingState
        var toneUri: Uri? = null
        var ascending = true
        var vib = Vib.STARK
        var volume = 100
        var withSound = true
        if (kind == Scheduler.KIND_TIMER) {
            state = RingState(id, kind, T("Timer"), "0:00", store.getString("timerLabel") ?: T("Timer abgelaufen"))
            toneUri = RingtoneManager.getDefaultUri(RingtoneManager.TYPE_ALARM)
            ascending = false
        } else {
            val a = store.alarm(id) ?: run { stopSelfClean(); return START_NOT_STICKY }
            state = RingState(id, kind, a.name.ifBlank { T("Wecker") }, a.timeText, Scheduler.daysText(a.days))
            if (Platform.isWatch) {
                withSound = a.watchRing
                ascending = a.watchAscending
                vib = a.watchVibration
                toneUri = resolveTone(this, a.watchTone)
            } else {
                ascending = a.ascending; vib = a.vibration; volume = a.volume
                toneUri = resolveTone(this, a.phoneTone)
            }
            if (toneUri == null) toneUri = RingtoneManager.getDefaultUri(RingtoneManager.TYPE_ALARM)
                ?: RingtoneManager.getDefaultUri(RingtoneManager.TYPE_RINGTONE)
        }
        current.value = state
        startForegroundWithUi(state)
        wake = getSystemService(PowerManager::class.java).newWakeLock(PowerManager.PARTIAL_WAKE_LOCK, "horologium:ring").apply { acquire(10 * 60_000L) }
        // Display einschalten (auch im Schlafenszeitmodus der Watch, wo Anheben/Tippen das Display nicht weckt)
        screenWake = runCatching {
            @Suppress("DEPRECATION")
            getSystemService(PowerManager::class.java).newWakeLock(
                PowerManager.SCREEN_BRIGHT_WAKE_LOCK or PowerManager.ACQUIRE_CAUSES_WAKEUP, "horologium:screen").apply { acquire(60_000L) }
        }.getOrNull()
        if (withSound) startSound(toneUri, ascending, volume)
        startVibration(vib, ascending)
        // Nach 10 Minuten automatisch schlummern bzw. beenden
        h.postDelayed({ if (current.value?.id == id) { handleStop(this, id, kind, snooze = kind != Scheduler.KIND_TIMER, fromRemote = false); stopSelfClean() } }, 10 * 60_000L)
        return START_NOT_STICKY
    }

    private fun startForegroundWithUi(s: RingState) {
        val ui = Intent(Scheduler.ACTION_RING_UI).setPackage(packageName).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_NO_USER_ACTION)
        val full = PendingIntent.getActivity(this, 5, ui, PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE)
        fun act(a: String, req: Int) = PendingIntent.getService(this, req, Intent(this, RingService::class.java).setAction(a), PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE)
        val b = NotificationCompat.Builder(this, Notif.CH_ALARM)
            .setSmallIcon(Platform.smallIcon)
            .setContentTitle(if (s.kind == Scheduler.KIND_TIMER) T("Timer abgelaufen") else "${s.title} · ${s.time}")
            .setContentText(s.subtitle)
            .setCategory(NotificationCompat.CATEGORY_ALARM)
            .setPriority(NotificationCompat.PRIORITY_MAX)
            .setOngoing(true)
            .setFullScreenIntent(full, true)
            .setContentIntent(full)
            .setLocalOnly(true)
            .addAction(0, T("Aus"), act(ACT_DISMISS, 11))
        if (s.kind != Scheduler.KIND_TIMER) b.addAction(0, T("Schlummern"), act(ACT_SNOOZE, 12))
        val type = if (Build.VERSION.SDK_INT >= 29) ServiceInfo.FOREGROUND_SERVICE_TYPE_MEDIA_PLAYBACK else 0
        ServiceCompat.startForeground(this, Notif.ID_RING, b.build(), type)
        if (Platform.isWatch) {
            // Wear OS zeigt laufende (ongoing) Benachrichtigungen nicht als Karte an.
            // Deshalb zusätzlich eine normale Alarm-Benachrichtigung mit „Aus“ und „Schlummern“.
            val alert = NotificationCompat.Builder(this, Notif.CH_ALARM)
                .setSmallIcon(Platform.smallIcon)
                .setContentTitle(if (s.kind == Scheduler.KIND_TIMER) T("Timer abgelaufen") else "${s.title} · ${s.time}")
                .setContentText(s.subtitle)
                .setCategory(NotificationCompat.CATEGORY_ALARM)
                .setPriority(NotificationCompat.PRIORITY_MAX)
                .setOngoing(false).setAutoCancel(false)
                .setFullScreenIntent(full, true)
                .setContentIntent(full)
                .setDeleteIntent(act(ACT_DISMISS, 13))
                .setLocalOnly(true)
                .setOnlyAlertOnce(true)   // erscheint als Karte; Ton/Vibration kommen vom Dienst
                .addAction(0, T("Aus"), act(ACT_DISMISS, 11))
            if (s.kind != Scheduler.KIND_TIMER) alert.addAction(0, T("Schlummern"), act(ACT_SNOOZE, 12))
            runCatching { NotificationManagerCompat.from(this).notify(Notif.ID_RING_ALERT, alert.build()) }
        }
        runCatching { startActivity(ui) }
    }

    private fun startSound(uri: Uri?, ascending: Boolean, volumePct: Int) {
        if (uri == null) return
        val target = (volumePct.coerceIn(10, 100)) / 100f
        player = runCatching {
            MediaPlayer().apply {
                setAudioAttributes(AudioAttributes.Builder().setUsage(AudioAttributes.USAGE_ALARM)
                    .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION).build())
                setDataSource(this@RingService, uri)
                isLooping = true
                prepare()
                val v = if (ascending) 0.05f else target
                setVolume(v, v)
                start()
            }
        }.getOrNull() ?: TonePreview.fallbackUris(this).firstNotNullOfOrNull { u ->
            // Ausweichtöne, falls der gewählte Ton fehlt (z. B. Samsung ohne gesetzten Standard-Weckton)
            runCatching {
                MediaPlayer().apply {
                    setAudioAttributes(AudioAttributes.Builder().setUsage(AudioAttributes.USAGE_ALARM).build())
                    setDataSource(this@RingService, u)
                    isLooping = true; prepare(); setVolume(target, target); start()
                }
            }.getOrNull()
        }
        if (ascending) {
            // 30 Sekunden von leise auf die eingestellte Lautstärke
            val steps = 30
            for (i in 1..steps) h.postDelayed({
                val v = 0.05f + (target - 0.05f) * i / steps
                runCatching { player?.setVolume(v, v) }
            }, i * 1000L)
        }
    }

    private fun startVibration(strength: Int, ascending: Boolean) {
        vibrator = if (Build.VERSION.SDK_INT >= 31) getSystemService(VibratorManager::class.java).defaultVibrator
        else @Suppress("DEPRECATION") getSystemService(Vibrator::class.java)
        val maxAmp = when (strength) { Vib.SANFT -> 90; Vib.MITTEL -> 170; else -> 255 }
        step = if (ascending) 0 else 3
        fun play() {
            val amp = (maxAmp * (step + 1) / 4).coerceIn(40, 255)
            val timings = longArrayOf(0, 600, 400, 600, 900)
            val amps = intArrayOf(0, amp, 0, amp, 0)
            runCatching {
                val effect = if (vibrator?.hasAmplitudeControl() == true) VibrationEffect.createWaveform(timings, amps, 0)
                    else VibrationEffect.createWaveform(timings, 0)
                alarmVibrate(vibrator, effect)
            }
        }
        play()
        if (ascending) for (i in 1..3) h.postDelayed({ step = i; vibrator?.cancel(); play() }, i * 10_000L)
    }

    private fun stopSelfClean() {
        runCatching { screenWake?.release() }; screenWake = null
        h.removeCallbacksAndMessages(null)
        runCatching { player?.stop(); player?.release() }; player = null
        runCatching { vibrator?.cancel() }
        runCatching { wake?.release() }
        current.value = null
        runCatching { NotificationManagerCompat.from(this).cancel(Notif.ID_RING_ALERT) }
        ServiceCompat.stopForeground(this, ServiceCompat.STOP_FOREGROUND_REMOVE)
        stopSelf()
    }

    override fun onDestroy() { stopSelfClean(); super.onDestroy() }

    companion object {
        const val ACT_DISMISS = "com.lutor.horologium.action.DISMISS"
        const val ACT_SNOOZE = "com.lutor.horologium.action.SNOOZE"
        val current = MutableStateFlow<RingState?>(null)
        val ringing: StateFlow<RingState?> get() = current
        /** Nach dem Ausschalten: T("Im Bett verbracht")-Info für die Oberfläche. */
        val lastBedSummary = MutableStateFlow<Pair<Long, Long>?>(null)

        fun dismiss(ctx: Context) = ctx.startService(Intent(ctx, RingService::class.java).setAction(ACT_DISMISS))
        fun snooze(ctx: Context) = ctx.startService(Intent(ctx, RingService::class.java).setAction(ACT_SNOOZE))

        /** Gemeinsame Logik beim Beenden: Einmal-Wecker abschalten, Schlummern, Gegenstelle informieren, Zeit im Bett. */
        fun handleStop(ctx: Context, id: String, kind: String, snooze: Boolean, fromRemote: Boolean) {
            val store = Store.get(ctx)
            if (kind == Scheduler.KIND_TIMER) { TimerLogic.finished(ctx); return }
            val a = store.alarm(id) ?: return
            if (snooze) {
                Scheduler.snooze(ctx, a)
            } else {
                if (a.isOnce) store.upsert(a.copy(enabled = false))
            }
            if (!fromRemote) SyncManager.sendDismiss(ctx, id, snooze)
        }
    }
}

/** "custom:<datei>" = vom Handy übertragene Datei im Watch-Speicher. */
fun resolveTone(ctx: Context, s: String?): Uri? = when {
    s.isNullOrBlank() -> null
    s.startsWith("custom:") -> Uri.fromFile(java.io.File(java.io.File(ctx.filesDir, "tones"), s.removePrefix("custom:")))
    else -> Uri.parse(s)
}


/**
 * Vibriert als Wecker. Ohne diese Kennzeichnung unterdrücken „Nicht stören“ und der
 * Schlafenszeitmodus der Watch die Vibration.
 */
fun alarmVibrate(v: android.os.Vibrator?, effect: VibrationEffect) {
    if (v == null) return
    if (Build.VERSION.SDK_INT >= 33) v.vibrate(effect, android.os.VibrationAttributes.createForUsage(android.os.VibrationAttributes.USAGE_ALARM))
    else @Suppress("DEPRECATION") v.vibrate(effect, android.media.AudioAttributes.Builder().setUsage(android.media.AudioAttributes.USAGE_ALARM).build())
}
