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

    fun snapshot(sender: String) = SyncState(_alarms.value, _sleep.value, _cities.value, System.currentTimeMillis(), sender)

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
            val before = _sleep.value
            _sleep.value = remote.sleep; save("sleep", remote.sleep); changed = true
        }
        if (remote.cities.updatedAt > _cities.value.updatedAt) {
            _cities.value = remote.cities; save("cities", remote.cities); changed = true
        }
        if (changed) { Scheduler.rescheduleAll(app); SleepManager.scheduleReminder(app) }
        return changed
    }

    /** Lokal geänderte Wecker, die die Gegenstelle noch nicht hat. */
    fun localNewerThan(remote: SyncState): Boolean {
        val r = remote.alarms.associateBy { it.id }
        return _alarms.value.any { l -> (r[l.id]?.updatedAt ?: -1) < l.updatedAt } ||
            _sleep.value.updatedAt > remote.sleep.updatedAt ||
            _cities.value.updatedAt > remote.cities.updatedAt
    }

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
