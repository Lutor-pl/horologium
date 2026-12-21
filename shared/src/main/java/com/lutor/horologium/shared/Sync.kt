/*
 * Horologium – Wecker für Handy und Watch
 * © 2026 Lutor. Alle Rechte vorbehalten.
 */
package com.lutor.horologium.shared

import android.app.AlarmManager
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.util.Log
import androidx.core.app.NotificationCompat
import com.google.android.gms.wearable.ChannelClient
import com.google.android.gms.wearable.DataEvent
import com.google.android.gms.wearable.DataEventBuffer
import com.google.android.gms.wearable.DataMapItem
import com.google.android.gms.wearable.MessageEvent
import com.google.android.gms.wearable.PutDataMapRequest
import com.google.android.gms.wearable.Wearable
import com.google.android.gms.wearable.WearableListenerService
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.tasks.await
import kotlinx.coroutines.withTimeoutOrNull
import java.io.File

/**
 * Synchronisierung über die Wearable Data Layer API.
 * - Gesamtzustand als DataItem (wird von Google Play-Diensten zugestellt, auch verspätet).
 * - Gegenstelle bestätigt per Nachricht (ACK). Bleibt die Bestätigung aus, erscheint ein Hinweis.
 */
/** Handy-Einstellung „Mit Smartwatch abgleichen“ – aus = kein Abgleich, keine Hinweise, kein Google-Health-Schlaf. */
object WatchPref {
    private fun p(ctx: Context) = ctx.applicationContext.getSharedPreferences("horo_watch", Context.MODE_PRIVATE)
    fun on(ctx: Context): Boolean = Platform.isWatch || p(ctx).getBoolean("on", true)
    fun set(ctx: Context, on: Boolean) {
        p(ctx).edit().putBoolean("on", on).apply()
        val store = Store.get(ctx)
        if (on) SyncManager.push(ctx) else {
            store.markAcked()   // offene Änderungen und Fehlerhinweis verwerfen
            runCatching { ctx.getSystemService(android.app.NotificationManager::class.java).cancel(Notif.ID_SYNC) }
        }
    }
}

object SyncManager {
    private const val TAG = "HoroSync"
    val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    fun push(ctx: Context) {
        if (!WatchPref.on(ctx)) return
        val app = ctx.applicationContext
        scope.launch { pushNow(app) }
    }

    /** @return true, wenn die Gegenstelle erreichbar war. */
    suspend fun pushNow(ctx: Context): Boolean {
        if (!WatchPref.on(ctx)) return false
        val store = Store.get(ctx)
        return runCatching {
            val me = Wearable.getNodeClient(ctx).localNode.await().id
            val json = HJson.encodeToString(SyncState.serializer(), store.snapshot(me))
            val req = PutDataMapRequest.create(Paths.STATE).apply {
                dataMap.putString("json", json)
                dataMap.putLong("t", System.currentTimeMillis())
            }.asPutDataRequest().setUrgent()
            Wearable.getDataClient(ctx).putDataItem(req).await()
            val nodes = Wearable.getNodeClient(ctx).connectedNodes.await()
            if (nodes.isEmpty()) {
                scheduleCheck(ctx); false
            } else {
                for (n in nodes) Wearable.getMessageClient(ctx).sendMessage(n.id, Paths.MSG_SYNC_NOW, ByteArray(0)).await()
                scheduleCheck(ctx); true
            }
        }.getOrElse { Log.w(TAG, "push failed", it); scheduleCheck(ctx); false }
    }

    /** T("Jetzt synchronisieren"): sofort senden und bis zu 8 s auf die Bestätigung warten. */
    suspend fun syncNowAndWait(ctx: Context): Boolean {
        val store = Store.get(ctx)
        if (!pushNow(ctx)) { store.markFailed(); return false }
        val ok = withTimeoutOrNull(8_000) {
            while (store.sync.value.pending) delay(250)
            true
        } ?: false
        if (!ok) store.markFailed()
        return ok
    }

    suspend fun isPeerConnected(ctx: Context): Boolean =
        runCatching { Wearable.getNodeClient(ctx).connectedNodes.await().isNotEmpty() }.getOrDefault(false)

    /** Nach 60 s prüfen, ob die Bestätigung da ist – sonst Hinweis bzw. Benachrichtigung. */
    private fun scheduleCheck(ctx: Context) {
        val pi = PendingIntent.getBroadcast(ctx, 4242, Intent(ctx, SyncCheckReceiver::class.java), PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE)
        ctx.getSystemService(AlarmManager::class.java).set(AlarmManager.ELAPSED_REALTIME_WAKEUP, android.os.SystemClock.elapsedRealtime() + 60_000L, pi)
    }

    fun sendAck(ctx: Context, nodeId: String) = scope.launch {
        runCatching { Wearable.getMessageClient(ctx).sendMessage(nodeId, Paths.MSG_ACK, ByteArray(0)).await() }
    }

    fun sendDismiss(ctx: Context, id: String, snooze: Boolean) = scope.launch {
        if (!WatchPref.on(ctx)) return@launch
        runCatching {
            val payload = ((if (snooze) "S:" else "D:") + id).toByteArray()
            for (n in Wearable.getNodeClient(ctx).connectedNodes.await())
                Wearable.getMessageClient(ctx).sendMessage(n.id, Paths.MSG_DISMISS, payload).await()
        }
    }

    fun sendPreview(ctx: Context, uri: String?) = scope.launch {
        if (!WatchPref.on(ctx)) return@launch
        runCatching {
            for (n in Wearable.getNodeClient(ctx).connectedNodes.await())
                Wearable.getMessageClient(ctx).sendMessage(n.id, Paths.MSG_PREVIEW, (uri ?: "").toByteArray()).await()
        }
    }

    /** Timer-Stand ans andere Gerät senden. */
    fun sendTimer(ctx: Context, json: String) = scope.launch {
        if (!WatchPref.on(ctx)) return@launch
        runCatching {
            for (n in Wearable.getNodeClient(ctx).connectedNodes.await())
                Wearable.getMessageClient(ctx).sendMessage(n.id, Paths.MSG_TIMER, json.toByteArray()).await()
        }
    }

    /** Handy → Watch: einen übertragenen Ton auf der Watch löschen. */
    fun sendDeleteTone(ctx: Context, fileName: String) = scope.launch {
        if (!WatchPref.on(ctx)) return@launch
        runCatching {
            for (n in Wearable.getNodeClient(ctx).connectedNodes.await())
                Wearable.getMessageClient(ctx).sendMessage(n.id, Paths.MSG_DELETE_TONE, fileName.toByteArray()).await()
        }
    }

    /** Watch: verfügbare Wecktöne ans Handy melden. */
    fun publishTones(ctx: Context, tones: ToneList) = scope.launch {
        if (!WatchPref.on(ctx)) return@launch
        runCatching {
            val req = PutDataMapRequest.create(Paths.TONES).apply {
                dataMap.putString("json", HJson.encodeToString(ToneList.serializer(), tones))
                dataMap.putLong("t", System.currentTimeMillis())
            }.asPutDataRequest().setUrgent()
            Wearable.getDataClient(ctx).putDataItem(req).await()
        }
    }

    /** Handy: eigene Audiodatei an die Watch schicken. Rückgabe: true bei Erfolg. */
    suspend fun sendToneFile(ctx: Context, src: Uri, name: String): Boolean = runCatching {
        val tmp = File(ctx.cacheDir, "tone_" + name.replace(Regex("[^A-Za-z0-9._-]"), "_"))
        ctx.contentResolver.openInputStream(src)!!.use { i -> tmp.outputStream().use { o -> i.copyTo(o) } }
        val node = Wearable.getNodeClient(ctx).connectedNodes.await().firstOrNull() ?: return false
        val ch = Wearable.getChannelClient(ctx).openChannel(node.id, Paths.CHANNEL_TONE + tmp.name).await()
        Wearable.getChannelClient(ctx).sendFile(ch, Uri.fromFile(tmp)).await()
        true
    }.getOrDefault(false)
}

class SyncCheckReceiver : BroadcastReceiver() {
    override fun onReceive(ctx: Context, intent: Intent) {
        val store = Store.get(ctx)
        if (!store.sync.value.pending || !WatchPref.on(ctx)) return
        store.markFailed()
        Notif.ensure(ctx)
        val other = if (Platform.isWatch) T("Handy") else T("Watch")
        val n = NotificationCompat.Builder(ctx, Notif.CH_SYNC)
            .setSmallIcon(Platform.smallIcon)
            .setContentTitle(T("Synchronisierung fehlgeschlagen"))
            .setContentText(T("Änderungen sind nur auf diesem Gerät gespeichert. %s nicht erreichbar.", other))
            .setContentIntent(Notif.openAppPi(ctx, "sync"))
            .setAutoCancel(true)
            .setLocalOnly(true)
            .addAction(0, T("Erneut versuchen"), PendingIntent.getBroadcast(ctx, 4243,
                Intent(ctx, SyncRetryReceiver::class.java), PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE))
            .build()
        runCatching { ctx.getSystemService(NotificationManager::class.java).notify(Notif.ID_SYNC, n) }
    }
}

class SyncRetryReceiver : BroadcastReceiver() {
    override fun onReceive(ctx: Context, intent: Intent) {
        val p = goAsync()
        SyncManager.scope.launch {
            SyncManager.syncNowAndWait(ctx.applicationContext)
            p.finish()
        }
    }
}

/** Empfängt Änderungen und Nachrichten der Gegenstelle (läuft auch bei geschlossener App). */
class HoroListenerService : WearableListenerService() {
    override fun onDataChanged(events: DataEventBuffer) {
        val store = Store.get(this)
        val me = runCatching { com.google.android.gms.tasks.Tasks.await(Wearable.getNodeClient(this).localNode).id }.getOrNull()
        for (e in events) {
            if (e.type != DataEvent.TYPE_CHANGED) continue
            val item = e.dataItem
            val host = item.uri.host
            if (host == me) continue
            val json = DataMapItem.fromDataItem(item).dataMap.getString("json") ?: continue
            when (item.uri.path) {
                Paths.STATE -> runCatching {
                    val remote = HJson.decodeFromString(SyncState.serializer(), json)
                    store.merge(remote)
                    if (host != null) SyncManager.sendAck(this, host)
                    // Hat die Gegenstelle ältere Daten, schicken wir unsere neueren zurück.
                    if (store.localNewerThan(remote)) SyncManager.push(this)
                }
                Paths.TONES -> runCatching { store.setWatchTones(HJson.decodeFromString(ToneList.serializer(), json)) }
            }
        }
    }

    override fun onMessageReceived(m: MessageEvent) {
        val store = Store.get(this)
        when (m.path) {
            Paths.MSG_ACK -> {
                store.markAcked()
                runCatching { getSystemService(NotificationManager::class.java).cancel(Notif.ID_SYNC) }
            }
            Paths.MSG_SYNC_NOW -> SyncManager.sendAck(this, m.sourceNodeId)
            Paths.MSG_DISMISS -> {
                val s = String(m.data)
                val id = s.substringAfter(":")
                val cur = RingService.current.value
                if (cur != null && cur.id == id) {
                    startService(Intent(this, RingService::class.java).setAction(
                        if (s.startsWith("S:")) RingService.ACT_SNOOZE else RingService.ACT_DISMISS).putExtra("remote", true))
                }
            }
            Paths.MSG_PREVIEW -> TonePreview.play(this, String(m.data).ifBlank { null }, seconds = 6)
            Paths.MSG_TIMER -> TimerLogic.applyRemote(this, String(m.data))
            Paths.MSG_DELETE_TONE -> {
                val name = String(m.data)
                if (name.isNotBlank() && !name.contains('/')) runCatching { File(File(filesDir, "tones"), name).delete() }
                Tones.publishLocal(this)
            }
        }
    }

    override fun onChannelOpened(channel: ChannelClient.Channel) {
        if (!channel.path.startsWith(Paths.CHANNEL_TONE)) return
        val name = channel.path.removePrefix(Paths.CHANNEL_TONE)
        val dir = File(filesDir, "tones").apply { mkdirs() }
        val f = File(dir, name)
        Wearable.getChannelClient(this).receiveFile(channel, Uri.fromFile(f), false)
            .addOnCompleteListener { Tones.publishLocal(this) }
    }
}

/** Kurzes Probehören eines Wecktons (Handy oder Watch). */
object TonePreview {
    private var mp: android.media.MediaPlayer? = null
    private var rt: android.media.Ringtone? = null
    private val h = android.os.Handler(android.os.Looper.getMainLooper())
    private val stopper = Runnable { stop() }

    /**
     * Spielt einen Ton kurz vor (über den Wecker-Kanal, wie später beim Klingeln).
     * Gibt false zurück, wenn die Wecker-Lautstärke des Geräts auf 0 steht.
     */
    fun play(ctx: Context, uri: String?, seconds: Int = 5, volumePct: Int = 100): Boolean {
        stop()
        val am = ctx.getSystemService(android.media.AudioManager::class.java)
        val alarmVol = runCatching { am.getStreamVolume(android.media.AudioManager.STREAM_ALARM) }.getOrDefault(1)
        val candidates = (listOfNotNull(resolveTone(ctx, uri)) + fallbackUris(ctx)).distinct()
        val attrs = android.media.AudioAttributes.Builder()
            .setUsage(android.media.AudioAttributes.USAGE_ALARM)
            .setContentType(android.media.AudioAttributes.CONTENT_TYPE_SONIFICATION).build()
        val v = volumePct.coerceIn(10, 100) / 100f
        for (u in candidates) {
            mp = runCatching {
                android.media.MediaPlayer().apply {
                    setAudioAttributes(attrs)
                    setDataSource(ctx.applicationContext, u)
                    prepare(); setVolume(v, v); start()
                }
            }.getOrNull()
            if (mp != null) break
        }
        if (mp == null) {
            // Letzter Versuch über die Ringtone-Klasse des Systems
            rt = candidates.firstNotNullOfOrNull { u ->
                runCatching { android.media.RingtoneManager.getRingtone(ctx, u)?.apply { audioAttributes = attrs; play() } }.getOrNull()
            }
        }
        h.removeCallbacks(stopper)
        h.postDelayed(stopper, seconds * 1000L)
        runCatching {
            val vib = if (android.os.Build.VERSION.SDK_INT >= 31) ctx.getSystemService(android.os.VibratorManager::class.java).defaultVibrator
            else @Suppress("DEPRECATION") ctx.getSystemService(android.os.Vibrator::class.java)
            alarmVibrate(vib, android.os.VibrationEffect.createOneShot(400, 255))
        }
        return alarmVol > 0
    }

    /** Standard-Weckton, Standard-Klingelton und der erste Weckton des Geräts – in dieser Reihenfolge. */
    fun fallbackUris(ctx: Context): List<android.net.Uri> = listOfNotNull(
        runCatching { android.media.RingtoneManager.getActualDefaultRingtoneUri(ctx, android.media.RingtoneManager.TYPE_ALARM) }.getOrNull(),
        android.media.RingtoneManager.getDefaultUri(android.media.RingtoneManager.TYPE_ALARM),
        runCatching { android.media.RingtoneManager.getActualDefaultRingtoneUri(ctx, android.media.RingtoneManager.TYPE_RINGTONE) }.getOrNull(),
        firstAlarmTone(ctx),
    ).distinct()

    private fun firstAlarmTone(ctx: Context): android.net.Uri? = runCatching {
        val rm = android.media.RingtoneManager(ctx).apply { setType(android.media.RingtoneManager.TYPE_ALARM) }
        if (rm.cursor.moveToFirst()) rm.getRingtoneUri(0) else null
    }.getOrNull()

    fun stop() {
        h.removeCallbacks(stopper)
        runCatching { mp?.stop() }; runCatching { mp?.release() }; mp = null
        runCatching { rt?.stop() }; rt = null
    }
}

/** Watch: Liste der Wecktöne (System + eigene, vom Handy übertragene Dateien). */
object Tones {
    fun local(ctx: Context): ToneList {
        val list = mutableListOf(ToneInfo("", T("Standard-Weckton")))
        runCatching {
            val rm = android.media.RingtoneManager(ctx).apply { setType(android.media.RingtoneManager.TYPE_ALARM) }
            val c = rm.cursor
            while (c.moveToNext()) {
                val title = c.getString(android.media.RingtoneManager.TITLE_COLUMN_INDEX)
                val uri = rm.getRingtoneUri(c.position).toString()
                list += ToneInfo(uri, title)
            }
        }
        File(ctx.filesDir, "tones").listFiles()?.sortedBy { it.name }?.forEach {
            list += ToneInfo("custom:" + it.name, it.name.removePrefix("tone_").replace('_', ' '))
        }
        return ToneList(list)
    }
    /** Tonliste nur senden, wenn sie sich geändert hat (spart Funk und Akku bei jedem Start). */
    fun publishLocal(ctx: Context) {
        val list = local(ctx)
        val prefs = ctx.getSharedPreferences("tones_sent", Context.MODE_PRIVATE)
        val h = list.toString().hashCode()
        if (prefs.getInt("h", 0) == h) return
        SyncManager.publishTones(ctx, list)
        prefs.edit().putInt("h", h).apply()
    }
}
