/*
 * Horologium – Wecker für Handy und Watch
 * © 2026 Lutor. Alle Rechte vorbehalten.
 */
package com.lutor.horologium.shared

import android.content.Context
import android.content.SharedPreferences
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.serialization.json.Json

val HJson = Json { ignoreUnknownKeys = true; encodeDefaults = true }

/** Sync-Status für die Hinweise T("nicht synchronisiert"). */
data class SyncStatus(
    val pending: Boolean = false,      // lokale Änderung noch nicht bestätigt
    val failed: Boolean = false,       // Übertragung fehlgeschlagen (Hinweis zeigen)
    val lastAck: Long = 0L,
    val pendingAlarmIds: Set<String> = emptySet(),
)

/**
 * Zentrale Datenhaltung (Wecker, Schlaf, Weltzeit). Speichert als JSON in SharedPreferences,
 * damit alles ein App-Update übersteht und im Android-Backup landet.
 */
class Store private constructor(ctx: Context) {
    private val app = ctx.applicationContext
    private val prefs: SharedPreferences = app.getSharedPreferences("horologium", Context.MODE_PRIVATE)

    private val _alarms = MutableStateFlow(load("alarms") { emptyList<Alarm>() })
    private val _sleep = MutableStateFlow(load("sleep") { SleepState() })
    private val _cities = MutableStateFlow(load("cities") { CityList() })
    private val _sync = MutableStateFlow(SyncStatus(
        pending = prefs.getBoolean("syncPending", false),
        failed = prefs.getBoolean("syncFailed", false),
        lastAck = prefs.getLong("lastAck", 0L),
        pendingAlarmIds = prefs.getStringSet("pendingIds", emptySet()) ?: emptySet(),
    ))
    private val _watchTones = MutableStateFlow(load("watchTones") { ToneList() })
    private val _ui = MutableStateFlow(load("ui") { UiState() })
    private val _nights = MutableStateFlow(load("nights") { emptyList<Night>() })
    val ui: StateFlow<UiState> = _ui.asStateFlow()
    /** Aufgezeichnete Nächte (Zeit im Bett), neueste zuletzt. */
    val nights: StateFlow<List<Night>> = _nights.asStateFlow()

    fun setAccent(key: String, argb: Long) {
        val n = UiState(argb, key, System.currentTimeMillis())
        _ui.value = n; save("ui", n); SyncManager.push(app)
    }

    /** Bettzeit beginnt (Bettmodus der Watch an). Eine schon laufende Bettzeit bleibt bestehen. */
    fun bedStart(at: Long = System.currentTimeMillis()) {
        if (prefs.getLong("bedStart", 0L) > 0L) return
        prefs.edit().putLong("bedStart", at).apply()
    }

    /** Nächte aus Health Connect übernehmen (gleiche Nacht = Einschlafen innerhalb von 5 Min. – vorhandene wird ersetzt). */
    fun importNights(list: List<Night>) {
        if (list.isEmpty()) return
        val keep = _nights.value.filter { l -> list.none { sameNight(it, l) } }
        val merged = (keep + list).sortedBy { it.up }.takeLast(60)
        if (merged == _nights.value) return
        _nights.value = merged; save("nights", merged)
    }

    /** Läuft gerade eine Bettzeit? */
    fun inBed() = prefs.getLong("bedStart", 0L) > 0L

    /** Wecker endgültig aus: Nacht abschließen, wenn eine Bettzeit läuft (max. 16 Std.). */
    fun bedEnd(at: Long = System.currentTimeMillis()) {
        val b = prefs.getLong("bedStart", 0L); if (b <= 0L) return
        prefs.edit().remove("bedStart").apply()
        if (at - b !in 20 * 60_000L..16 * 3_600_000L) return
        val list = (_nights.value + Night(b, at)).takeLast(60)
        _nights.value = list; save("nights", list)
    }

    val alarmsAll: StateFlow<List<Alarm>> = _alarms.asStateFlow()
    val sleep: StateFlow<SleepState> = _sleep.asStateFlow()
    val cities: StateFlow<CityList> = _cities.asStateFlow()
    val sync: StateFlow<SyncStatus> = _sync.asStateFlow()
    val watchTones: StateFlow<ToneList> = _watchTones.asStateFlow()

    fun visibleAlarms(list: List<Alarm> = _alarms.value) =
        list.filter { !it.deleted }.sortedWith(compareBy({ it.hour }, { it.minute }))

    fun alarm(id: String) = _alarms.value.firstOrNull { it.id == id && !it.deleted }

    private inline fun <reified T> load(key: String, def: () -> T): T =
        prefs.getString(key, null)?.let { runCatching { HJson.decodeFromString<T>(it) }.getOrNull() } ?: def()

    private inline fun <reified T> save(key: String, v: T) {
        prefs.edit().putString(key, HJson.encodeToString(v)).apply()
    }

    // ---------- lokale Änderungen (lösen Sync aus) ----------

    fun upsert(a: Alarm, sync: Boolean = true) {
        val n = a.copy(updatedAt = System.currentTimeMillis())
        val list = _alarms.value.filter { it.id != n.id } + n
        _alarms.value = list; save("alarms", list)
        markPending(setOf(n.id))
        Scheduler.rescheduleAll(app)
        if (sync) SyncManager.push(app)
    }

    fun delete(id: String) {
        val cur = _alarms.value.firstOrNull { it.id == id } ?: return
        upsert(cur.copy(deleted = true, enabled = false))
    }

    fun setEnabled(id: String, enabled: Boolean) {
        val cur = alarm(id) ?: return
        upsert(cur.copy(enabled = enabled))
    }

    /** Ändert alle (nicht gelöschten) Wecker auf einmal und synchronisiert einmal. */
    fun updateAll(f: (Alarm) -> Alarm) {
        val now = System.currentTimeMillis()
        val list = _alarms.value.map { if (it.deleted) it else f(it).copy(updatedAt = now) }
        _alarms.value = list; save("alarms", list)
        markPending(list.map { it.id }.toSet())
        Scheduler.rescheduleAll(app)
        SyncManager.push(app)
    }

    /** Ton/Vibration der Watch für alle Wecker setzen (Watch-Einstellungsseite). */
    fun setWatchDefaults(ring: Boolean? = null, ascending: Boolean? = null, vibration: Int? = null) {
        val now = System.currentTimeMillis()
        val list = _alarms.value.map {
            if (it.deleted) it else it.copy(
                watchRing = ring ?: it.watchRing,
                watchAscending = ascending ?: it.watchAscending,
                watchVibration = vibration ?: it.watchVibration,
                updatedAt = now,
            )
        }
        _alarms.value = list; save("alarms", list)
        prefs.edit().apply {
            ring?.let { putBoolean("defWatchRing", it) }
            ascending?.let { putBoolean("defWatchAsc", it) }
            vibration?.let { putInt("defWatchVib", it) }
        }.apply()
        markPending(list.map { it.id }.toSet())
        SyncManager.push(app)
    }

    fun watchDefaults() = Triple(
        prefs.getBoolean("defWatchRing", true),
        prefs.getBoolean("defWatchAsc", true),
        prefs.getInt("defWatchVib", Vib.STARK),
    )

    /** Neuer Wecker übernimmt Ton (Handy + Watch) und Toneinstellungen des zuletzt gespeicherten Weckers. */
    fun newAlarm(hour: Int, minute: Int): Alarm {
        val (r, a, v) = watchDefaults()
        val base = Alarm(hour = hour, minute = minute, watchRing = r, watchAscending = a, watchVibration = v)
        val last = _alarms.value.filter { !it.deleted }.maxByOrNull { it.updatedAt } ?: return base
        return base.copy(
            phoneTone = last.phoneTone, phoneToneTitle = last.phoneToneTitle,
            watchTone = last.watchTone, watchToneTitle = last.watchToneTitle, watchSameAsPhone = last.watchSameAsPhone,
            volume = last.volume, ascending = last.ascending,
        )
    }

    fun updateSleep(f: (SleepState) -> SleepState) {
        val n = f(_sleep.value).copy(updatedAt = System.currentTimeMillis())
        _sleep.value = n; save("sleep", n)
        SleepManager.scheduleReminder(app)
        SyncManager.push(app)
    }

    fun updateCities(list: List<WorldCity>) {
        val n = CityList(list, System.currentTimeMillis())
        _cities.value = n; save("cities", n)
        SyncManager.push(app)
    }

    fun setWatchTones(t: ToneList) { _watchTones.value = t; save("watchTones", t) }

    // ---------- Sync ----------

    fun snapshot(sender: String) = SyncState(_alarms.value, _sleep.value, _cities.value, _ui.value, emptyList(), System.currentTimeMillis(), sender)   // Schlafnächte bleiben auf dem Handy

    /** Gegenstelle hat Daten geschickt: pro Wecker gewinnt die neuere Änderung. */
    fun merge(remote: SyncState): Boolean {
        var changed = false
        val map = _alarms.value.associateBy { it.id }.toMutableMap()
        for (r in remote.alarms) {
            val l = map[r.id]
            if (l == null || r.updatedAt > l.updatedAt) { map[r.id] = r; changed = true }
        }
        if (changed) { val list = map.values.toList(); _alarms.value = list; save("alarms", list) }
        if (remote.sleep.updatedAt > _sleep.value.updatedAt) {
            _sleep.value = remote.sleep; save("sleep", remote.sleep); changed = true
        }
        if (remote.cities.updatedAt > _cities.value.updatedAt) {
            _cities.value = remote.cities; save("cities", remote.cities); changed = true
        }
        if (remote.ui.updatedAt > _ui.value.updatedAt) { _ui.value = remote.ui; save("ui", remote.ui) }
        // Schlafnächte werden nicht mehr zwischen Uhr und Handy abgeglichen (kommen am Handy aus Health Connect)
        if (changed) { Scheduler.rescheduleAll(app); SleepManager.scheduleReminder(app) }
        return changed
    }

    /** Lokal geänderte Wecker, die die Gegenstelle noch nicht hat. */
    fun localNewerThan(remote: SyncState): Boolean {
        val r = remote.alarms.associateBy { it.id }
        return _alarms.value.any { l -> (r[l.id]?.updatedAt ?: -1) < l.updatedAt } ||
            _sleep.value.updatedAt > remote.sleep.updatedAt ||
            _cities.value.updatedAt > remote.cities.updatedAt ||
            _ui.value.updatedAt > remote.ui.updatedAt
    }

    private fun sameNight(a: Night, b: Night) = kotlin.math.abs(a.bed - b.bed) < 5 * 60_000L

    fun markPending(ids: Set<String>) {
        val s = _sync.value
        setSync(s.copy(pending = true, pendingAlarmIds = s.pendingAlarmIds + ids))
    }

    fun markFailed() { if (_sync.value.pending) setSync(_sync.value.copy(failed = true)) }

    fun markAcked() = setSync(SyncStatus(lastAck = System.currentTimeMillis()))

    private fun setSync(s: SyncStatus) {
        _sync.value = s
        prefs.edit().putBoolean("syncPending", s.pending).putBoolean("syncFailed", s.failed)
            .putLong("lastAck", s.lastAck).putStringSet("pendingIds", s.pendingAlarmIds).apply()
    }

    // ---------- einfache lokale Werte (Timer, Stoppuhr, Einrichtung) ----------
    fun getLong(k: String, d: Long = 0L) = prefs.getLong(k, d)
    fun putLong(k: String, v: Long) = prefs.edit().putLong(k, v).apply()
    fun getString(k: String) = prefs.getString(k, null)
    fun putString(k: String, v: String?) = prefs.edit().putString(k, v).apply()
    fun getBool(k: String, d: Boolean = false) = prefs.getBoolean(k, d)
    fun putBool(k: String, v: Boolean) = prefs.edit().putBoolean(k, v).apply()

    companion object {
        @Volatile private var inst: Store? = null
        fun get(ctx: Context): Store = inst ?: synchronized(this) { inst ?: Store(ctx).also { inst = it } }
    }
}
