/*
 * Horologium – Wecker für Handy und Watch
 * © 2026 Lutor. Alle Rechte vorbehalten.
 */
package com.lutor.horologium.shared

import android.app.AlarmManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.os.Build
import java.time.DayOfWeek
import java.time.ZonedDateTime

/** Plant alle Wecker beim System ein (AlarmManager.setAlarmClock – zuverlässig auch im Doze-Modus). */
object Scheduler {
    const val EXTRA_ID = "alarmId"
    const val EXTRA_KIND = "kind"
    const val KIND_ALARM = "alarm"
    const val KIND_SNOOZE = "snooze"
    const val KIND_TIMER = "timer"
    const val ACTION_FIRE = "com.lutor.horologium.action.FIRE"
    const val ACTION_RING_UI = "com.lutor.horologium.action.RING"
    const val ACTION_MAIN = "com.lutor.horologium.action.MAIN"

    /**
     * Nächster Termin in Ortszeit – Sommer-/Winterzeit wird automatisch berücksichtigt.
     * Jeder Tag wird neu aus Datum + Uhrzeit berechnet, damit eine in der Umstellungsnacht
     * verschobene Zeit (z. B. 02:30 → 03:30) nicht auf die folgenden Tage übertragen wird.
     */
    fun nextTrigger(a: Alarm, now: ZonedDateTime = ZonedDateTime.now()): ZonedDateTime {
        val time = java.time.LocalTime.of(a.hour, a.minute)
        var date = now.toLocalDate()
        repeat(9) {
            val t = ZonedDateTime.of(date, time, now.zone)
            if (t.isAfter(now) && (a.days.isEmpty() || t.dayOfWeek.value in a.days)) return t
            date = date.plusDays(1)
        }
        return ZonedDateTime.of(date, time, now.zone)
    }

    fun nextAlarm(list: List<Alarm>): Pair<Alarm, ZonedDateTime>? =
        list.filter { it.enabled && !it.deleted }.map { it to nextTrigger(it) }.minByOrNull { it.second }

    private fun am(ctx: Context) = ctx.getSystemService(AlarmManager::class.java)

    private fun firePi(ctx: Context, id: String, kind: String, req: Int): PendingIntent {
        val i = Intent(ctx, AlarmReceiver::class.java).setAction(ACTION_FIRE)
            .putExtra(EXTRA_ID, id).putExtra(EXTRA_KIND, kind)
        return PendingIntent.getBroadcast(ctx, req, i, PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE)
    }

    private fun showPi(ctx: Context): PendingIntent {
        val i = Intent(ACTION_MAIN).setPackage(ctx.packageName).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        return PendingIntent.getActivity(ctx, 1, i, PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE)
    }

    fun canExact(ctx: Context) = Build.VERSION.SDK_INT < 31 || am(ctx).canScheduleExactAlarms()

    /**
     * Watch: Der Wecker öffnet beim Auslösen direkt den Klingel-Bildschirm (Activity-PendingIntent über
     * setAlarmClock – einzige Startart, die Wear OS aus dem Hintergrund zulässt). Der Bildschirm startet
     * dann Ton und Vibration. Zusätzlich läuft das normale Signal als Sicherheit mit.
     */
    private fun ringUiPi(ctx: Context, id: String, kind: String, req: Int): PendingIntent {
        val i = Intent(ACTION_RING_UI).setPackage(ctx.packageName)
            .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_NO_USER_ACTION)
            .putExtra(EXTRA_ID, id).putExtra(EXTRA_KIND, kind)
        val opts = if (Build.VERSION.SDK_INT >= 34) android.app.ActivityOptions.makeBasic()
            .setPendingIntentCreatorBackgroundActivityStartMode(android.app.ActivityOptions.MODE_BACKGROUND_ACTIVITY_START_ALLOWED).toBundle() else null
        return PendingIntent.getActivity(ctx, req xor 0x1111, i, PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE, opts)
    }

    private fun setClock(ctx: Context, at: Long, pi: PendingIntent, id: String, kind: String, req: Int) {
        if (!canExact(ctx)) {
            am(ctx).setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, at, pi); return
        }
        if (Platform.isWatch) {
            am(ctx).setAlarmClock(AlarmManager.AlarmClockInfo(at, showPi(ctx)), ringUiPi(ctx, id, kind, req))
            am(ctx).setExactAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, at, pi)
        } else am(ctx).setAlarmClock(AlarmManager.AlarmClockInfo(at, showPi(ctx)), pi)
    }

    private fun cancelBoth(ctx: Context, pi: PendingIntent, id: String, kind: String, req: Int) {
        am(ctx).cancel(pi); if (Platform.isWatch) am(ctx).cancel(ringUiPi(ctx, id, kind, req))
    }

    fun rescheduleAll(ctx: Context) {
        val store = Store.get(ctx)
        for (a in store.alarmsAll.value) {
            val req = a.id.hashCode()
            val pi = firePi(ctx, a.id, KIND_ALARM, req)
            if (a.enabled && !a.deleted) setClock(ctx, nextTrigger(a).toInstant().toEpochMilli(), pi, a.id, KIND_ALARM, req)
            else cancelBoth(ctx, pi, a.id, KIND_ALARM, req)
        }
    }

    fun snooze(ctx: Context, a: Alarm) {
        val at = System.currentTimeMillis() + a.snoozeMinutes * 60_000L
        val req = a.id.hashCode() xor 0x5A5A
        setClock(ctx, at, firePi(ctx, a.id, KIND_SNOOZE, req), a.id, KIND_SNOOZE, req)
        Store.get(ctx).putLong("snoozeUntil:" + a.id, at)
    }

    fun cancelSnooze(ctx: Context, id: String) {
        val req = id.hashCode() xor 0x5A5A
        cancelBoth(ctx, firePi(ctx, id, KIND_SNOOZE, req), id, KIND_SNOOZE, req)
        Store.get(ctx).putLong("snoozeUntil:$id", 0L)
    }

    // ---------- Timer ----------
    fun scheduleTimer(ctx: Context, endAt: Long) = setClock(ctx, endAt, firePi(ctx, "timer", KIND_TIMER, 777), "timer", KIND_TIMER, 777)
    fun cancelTimer(ctx: Context) = cancelBoth(ctx, firePi(ctx, "timer", KIND_TIMER, 777), "timer", KIND_TIMER, 777)

    fun dayShort(d: Int) = com.lutor.horologium.shared.dayShort(d)

    fun daysText(days: Set<Int>): String = when {
        days.isEmpty() -> T("Einmalig")
        days.size == 7 -> T("Täglich")
        days == setOf(1, 2, 3, 4, 5) -> "${dayShort(1)} – ${dayShort(5)}"
        days == setOf(6, 7) -> "${dayShort(6)}, ${dayShort(7)}"
        else -> days.sorted().joinToString(", ") { dayShort(it) }
    }

    fun untilText(t: ZonedDateTime, now: ZonedDateTime = ZonedDateTime.now()): String {
        val mins = java.time.Duration.between(now, t).toMinutes().coerceAtLeast(0)
        return T("in %s", durText(mins))
    }

    @Suppress("unused")
    private val dow = DayOfWeek.MONDAY
}
