/*
 * Horologium – Wecker für Handy und Watch
 * © 2026 Lutor. Alle Rechte vorbehalten.
 */
package com.lutor.horologium.shared

import android.content.Context
import android.os.SystemClock
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow

/** Timer: Ende wird beim System eingeplant, damit er auch bei geschlossener App klingelt. */
data class TimerState(
    val totalMs: Long = 10 * 60_000L,
    val endAt: Long = 0L,          // Wanduhrzeit, wenn läuft
    val pausedLeft: Long = 0L,     // > 0, wenn pausiert
    val label: String = T("Timer"),
) {
    val running get() = endAt > 0L
    val paused get() = !running && pausedLeft > 0L
    fun left(now: Long = System.currentTimeMillis()) = when {
        running -> (endAt - now).coerceAtLeast(0L)
        paused -> pausedLeft
        else -> totalMs
    }
}

object TimerLogic {
    private val _s = MutableStateFlow(TimerState())
    val state: StateFlow<TimerState> = _s

    private var lastAt = 0L

    /** Speichert den Timer und überträgt ihn aufs andere Gerät (Handy ↔ Watch). */
    private fun save(ctx: Context, s: TimerState, remote: Boolean = false, at: Long = System.currentTimeMillis()) {
        _s.value = s; lastAt = at
        val json = HJson.encodeToString(TimerStateJ.serializer(), TimerStateJ(s.totalMs, s.endAt, s.pausedLeft, s.label, at))
        Store.get(ctx).putString("timer", json)
        Store.get(ctx).putString("timerLabel", s.label)
        if (!remote) SyncManager.sendTimer(ctx, json)
    }

    /** Timer-Stand vom anderen Gerät übernehmen (neuerer Stand gewinnt). */
    fun applyRemote(ctx: Context, json: String) {
        val t = runCatching { HJson.decodeFromString(TimerStateJ.serializer(), json) }.getOrNull() ?: return
        if (t.at <= lastAt) return
        val n = TimerState(t.totalMs, t.endAt, t.pausedLeft, t.label)
        if (n.running && n.endAt > System.currentTimeMillis()) Scheduler.scheduleTimer(ctx, n.endAt) else Scheduler.cancelTimer(ctx)
        save(ctx, if (n.running && n.endAt <= System.currentTimeMillis()) n.copy(endAt = 0L) else n, remote = true, at = t.at)
    }

    fun restore(ctx: Context) {
        val j = Store.get(ctx).getString("timer") ?: return
        val t = runCatching { HJson.decodeFromString(TimerStateJ.serializer(), j) }.getOrNull() ?: return
        _s.value = TimerState(t.totalMs, t.endAt, t.pausedLeft, t.label); lastAt = t.at
        if (_s.value.running) {
            if (_s.value.endAt > System.currentTimeMillis()) Scheduler.scheduleTimer(ctx, _s.value.endAt)
            else save(ctx, _s.value.copy(endAt = 0L))
        }
    }

    fun setTotal(ctx: Context, ms: Long) = save(ctx, TimerState(totalMs = ms.coerceAtLeast(1000L), label = _s.value.label))
    fun setLabel(ctx: Context, l: String) = save(ctx, _s.value.copy(label = l))

    fun start(ctx: Context) {
        val s = _s.value
        val left = if (s.paused) s.pausedLeft else s.totalMs
        val end = System.currentTimeMillis() + left
        Scheduler.scheduleTimer(ctx, end)
        save(ctx, s.copy(endAt = end, pausedLeft = 0L))
    }

    fun pause(ctx: Context) {
        val s = _s.value; if (!s.running) return
        Scheduler.cancelTimer(ctx)
        save(ctx, s.copy(endAt = 0L, pausedLeft = s.left()))
    }

    fun reset(ctx: Context) { Scheduler.cancelTimer(ctx); save(ctx, TimerState(totalMs = _s.value.totalMs, label = _s.value.label)) }

    fun addMinute(ctx: Context) {
        val s = _s.value
        when {
            s.running -> { val e = s.endAt + 60_000L; Scheduler.scheduleTimer(ctx, e); save(ctx, s.copy(endAt = e, totalMs = s.totalMs + 60_000L)) }
            s.paused -> save(ctx, s.copy(pausedLeft = s.pausedLeft + 60_000L, totalMs = s.totalMs + 60_000L))
            else -> save(ctx, s.copy(totalMs = s.totalMs + 60_000L))
        }
    }

    fun finished(ctx: Context) = save(ctx, TimerState(totalMs = _s.value.totalMs, label = _s.value.label))
}

@kotlinx.serialization.Serializable
private data class TimerStateJ(val totalMs: Long, val endAt: Long, val pausedLeft: Long, val label: String, val at: Long = 0L)

/** Stoppuhr (rein lokal, übersteht das Schließen der App). */
data class StopwatchState(val startedAt: Long = 0L, val accumulated: Long = 0L, val laps: List<Long> = emptyList()) {
    val running get() = startedAt > 0L
    fun elapsed(now: Long = SystemClock.elapsedRealtime()) = accumulated + if (running) now - startedAt else 0L
}

object StopwatchLogic {
    private val _s = MutableStateFlow(StopwatchState())
    val state: StateFlow<StopwatchState> = _s
    private var loaded = false

    fun load(ctx: Context) {
        if (loaded) return; loaded = true
        val st = Store.get(ctx)
        // elapsedRealtime überlebt keinen Neustart – dann nur die akkumulierte Zeit behalten
        val bootOk = kotlin.math.abs(st.getLong("swBoot") - bootId()) <= 1L
        val laps = st.getString("swLaps")?.split(",")?.mapNotNull { it.toLongOrNull() } ?: emptyList()
        _s.value = StopwatchState(if (bootOk) st.getLong("swStart") else 0L, st.getLong("swAcc"), laps)
    }

    /** Startzeitpunkt des Geräts (Minuten) – ändert sich nur nach einem Neustart. */
    private fun bootId() = (System.currentTimeMillis() - SystemClock.elapsedRealtime()) / 60_000L
    private fun save(ctx: Context, s: StopwatchState) {
        _s.value = s
        val st = Store.get(ctx)
        st.putLong("swStart", s.startedAt); st.putLong("swAcc", s.accumulated)
        st.putString("swLaps", s.laps.joinToString(",")); st.putLong("swBoot", bootId())
    }

    fun toggle(ctx: Context) {
        val s = _s.value; val now = SystemClock.elapsedRealtime()
        save(ctx, if (s.running) s.copy(startedAt = 0L, accumulated = s.elapsed(now)) else s.copy(startedAt = now))
    }

    fun lap(ctx: Context) {
        val s = _s.value; if (!s.running) return
        save(ctx, s.copy(laps = s.laps + s.elapsed()))
    }

    fun reset(ctx: Context) = save(ctx, StopwatchState())

    fun fmt(ms: Long): String {
        val cs = (ms / 10) % 100; val s = (ms / 1000) % 60; val m = (ms / 60_000) % 60; val h = ms / 3_600_000
        return if (h > 0) "%d:%02d:%02d,%02d".format(h, m, s, cs) else "%d:%02d,%02d".format(m, s, cs)
    }
}

fun fmtTimer(ms: Long): String {
    val t = (ms + 999) / 1000; val h = t / 3600; val m = (t % 3600) / 60; val s = t % 60
    return if (h > 0) "%d:%02d:%02d".format(h, m, s) else "%d:%02d".format(m, s)
}
