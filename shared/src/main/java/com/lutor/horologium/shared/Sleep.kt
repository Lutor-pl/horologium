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
import androidx.core.app.NotificationCompat
import java.time.Instant
import java.time.ZoneId
import java.time.ZonedDateTime
import java.time.format.DateTimeFormatter

object SleepManager {
    private val HM = DateTimeFormatter.ofPattern("H:mm")

    fun fmtDur(ms: Long): String { val m = ms / 60_000; return "${m / 60} Std. ${m % 60} Min." }
    fun fmtTime(ms: Long): String = HM.format(Instant.ofEpochMilli(ms).atZone(ZoneId.systemDefault()))

    /** Empfohlene Zeit zum Schlafengehen: nächster Wecker minus Schlafziel. */
    fun bedtimeFor(ctx: Context): Pair<ZonedDateTime, ZonedDateTime>? {
        val store = Store.get(ctx)
        val (_, wake) = Scheduler.nextAlarm(store.alarmsAll.value) ?: return null
        return wake.minusMinutes(store.sleep.value.goalMinutes.toLong()) to wake
    }

    /** "Ins Bett" (Kachel, Komplikation oder Knopf). */
    fun goToBed(ctx: Context) {
        Store.get(ctx).updateSleep { it.copy(bedtimeAt = System.currentTimeMillis()) }
        setDnd(ctx, true)
    }

    fun hasDndAccess(ctx: Context) = ctx.getSystemService(NotificationManager::class.java).isNotificationPolicyAccessGranted

    fun setDnd(ctx: Context, on: Boolean) {
        val nm = ctx.getSystemService(NotificationManager::class.java)
        if (!nm.isNotificationPolicyAccessGranted) return
        val store = Store.get(ctx)
        runCatching {
            if (on) {
                if (nm.currentInterruptionFilter == NotificationManager.INTERRUPTION_FILTER_ALL) {
                    nm.setInterruptionFilter(NotificationManager.INTERRUPTION_FILTER_PRIORITY)
                    store.putBool("dndByUs", true)
                }
            } else if (store.getBool("dndByUs")) {
                nm.setInterruptionFilter(NotificationManager.INTERRUPTION_FILTER_ALL)
                store.putBool("dndByUs", false)
            }
        }
    }

    /** Gegenstelle hat "Ins Bett" bzw. das Aufstehen gemeldet. */
    fun onRemoteSleepChange(ctx: Context, before: SleepState, after: SleepState) {
        if (before.bedtimeAt == null && after.bedtimeAt != null) setDnd(ctx, true)
        if (before.bedtimeAt != null && after.bedtimeAt == null) {
            setDnd(ctx, false)
            if (!Platform.isWatch && after.lastBedFrom != null && after.lastBedTo != null) postMorning(ctx, after.lastBedFrom, after.lastBedTo)
        }
    }

    fun onAlarmDismissed(ctx: Context) {
        val store = Store.get(ctx)
        val from = store.sleep.value.bedtimeAt ?: return
        val to = System.currentTimeMillis()
        if (to - from < 30 * 60_000L || to - from > 20 * 3_600_000L) {
            store.updateSleep { it.copy(bedtimeAt = null) }; setDnd(ctx, false); return
        }
        store.updateSleep { it.copy(bedtimeAt = null, lastBedFrom = from, lastBedTo = to) }
        setDnd(ctx, false)
        RingService.lastBedSummary.value = from to to
        if (!Platform.isWatch) postMorning(ctx, from, to)
    }

    private fun postMorning(ctx: Context, from: Long, to: Long) {
        Notif.ensure(ctx)
        val goal = Store.get(ctx).sleep.value.goalMinutes * 60_000L
        val diff = (to - from) - goal
        val cmp = when {
            kotlin.math.abs(diff) < 5 * 60_000L -> "Genau dein Ziel"
            diff < 0 -> "${fmtDur(-diff).removePrefix("0 Std. ")} unter deinem Ziel"
            else -> "${fmtDur(diff).removePrefix("0 Std. ")} über deinem Ziel"
        }
        val n = NotificationCompat.Builder(ctx, Notif.CH_INFO)
            .setSmallIcon(Platform.smallIcon)
            .setContentTitle("Guten Morgen · im Bett verbracht: ${fmtDur(to - from)}")
            .setContentText("${fmtTime(from)} – ${fmtTime(to)} · $cmp")
            .setContentIntent(Notif.openAppPi(ctx, "sleep"))
            .setAutoCancel(true)
            .build()
        runCatching { ctx.getSystemService(NotificationManager::class.java).notify(Notif.ID_BED, n) }
    }

    private fun reminderPi(ctx: Context) = PendingIntent.getBroadcast(ctx, 3131,
        Intent(ctx, SleepReminderReceiver::class.java), PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE)

    /** Erinnerung vor dem Schlafengehen – nur das Handy plant sie (die Watch zeigt sie gespiegelt an). */
    fun scheduleReminder(ctx: Context, at: Long? = null) {
        if (Platform.isWatch) return
        val am = ctx.getSystemService(AlarmManager::class.java)
        val s = Store.get(ctx).sleep.value
        am.cancel(reminderPi(ctx))
        if (!s.reminder) return
        val time = at ?: bedtimeFor(ctx)?.first?.minusMinutes(s.reminderBefore.toLong())?.toInstant()?.toEpochMilli() ?: return
        if (time <= System.currentTimeMillis()) return
        am.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, time, reminderPi(ctx))
    }
}

class SleepReminderReceiver : BroadcastReceiver() {
    override fun onReceive(ctx: Context, intent: Intent) {
        if (intent.action == "later") {
            ctx.getSystemService(NotificationManager::class.java).cancel(Notif.ID_SLEEP)
            SleepManager.scheduleReminder(ctx, System.currentTimeMillis() + 15 * 60_000L); return
        }
        if (intent.action == "ok") { ctx.getSystemService(NotificationManager::class.java).cancel(Notif.ID_SLEEP); return }
        val (bed, wake) = SleepManager.bedtimeFor(ctx) ?: return
        val goal = Store.get(ctx).sleep.value.goalMinutes
        Notif.ensure(ctx)
        fun pi(a: String, r: Int) = PendingIntent.getBroadcast(ctx, r, Intent(ctx, SleepReminderReceiver::class.java).setAction(a), PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE)
        val mins = java.time.Duration.between(ZonedDateTime.now(), bed).toMinutes().coerceAtLeast(0)
        val hm = DateTimeFormatter.ofPattern("H:mm")
        val n = NotificationCompat.Builder(ctx, Notif.CH_INFO)
            .setSmallIcon(Platform.smallIcon)
            .setContentTitle("Schlafenszeit in $mins Min.")
            .setContentText("Geh um ${hm.format(bed)} ins Bett, dann schläfst du ${goal / 60} Std.${if (goal % 60 > 0) " ${goal % 60} Min." else ""} bis zum Wecker um ${hm.format(wake)}.")
            .setStyle(NotificationCompat.BigTextStyle())
            .setContentIntent(Notif.openAppPi(ctx, "sleep"))
            .addAction(0, "Okay", pi("ok", 3132))
            .addAction(0, "In 15 Min. erinnern", pi("later", 3133))
            .setAutoCancel(true)
            .build()
        runCatching { ctx.getSystemService(NotificationManager::class.java).notify(Notif.ID_SLEEP, n) }
    }
}
