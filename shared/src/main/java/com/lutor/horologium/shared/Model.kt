/*
 * Horologium – Wecker für Handy und Watch
 * © 2026 Lutor. Alle Rechte vorbehalten.
 */
package com.lutor.horologium.shared

import kotlinx.serialization.Serializable
import java.util.UUID

/** Vibrationsstärke: 0 = sanft, 1 = mittel, 2 = stark. */
object Vib {
    const val SANFT = 0
    const val MITTEL = 1
    const val STARK = 2
    const val ANSTEIGEND = 3
    val ALL = listOf(SANFT, MITTEL, STARK, ANSTEIGEND)
    fun label(v: Int) = when (v) { SANFT -> T("Sanft"); MITTEL -> T("Mittel"); ANSTEIGEND -> T("Ansteigend"); else -> T("Stark") }
}

/** Eigene Töne von Horologium (liegen in der App, auf Handy und Watch). */
object OwnTone {
    const val HEART = "horologium:herzschlag"
    fun isOwn(s: String?) = s?.startsWith("horologium:") == true
    fun title(s: String?) = when (s) { HEART -> T("Herzschlag"); else -> null }
}

/**
 * Ein Wecker. Wochentage: 1 = Montag … 7 = Sonntag. Leere Menge = einmalig.
 * [updatedAt] entscheidet bei der Synchronisierung: die neuere Änderung gewinnt.
 * Gelöschte Wecker bleiben als "deleted" stehen, damit das Löschen auch synchronisiert wird.
 */
@Serializable
data class Alarm(
    val id: String = UUID.randomUUID().toString(),
    val hour: Int = 7,
    val minute: Int = 0,
    val name: String = "",
    val days: Set<Int> = emptySet(),
    val enabled: Boolean = true,
    // Handy
    val phoneTone: String? = null,        // null = Systemton aus den Einstellungen
    val phoneToneTitle: String? = null,
    val ascending: Boolean = true,
    val volume: Int = 80,
    val vibration: Int = Vib.STARK,
    val snoozeMinutes: Int = 9,
    // Watch
    val watchRing: Boolean = true,
    val watchTone: String? = null,        // null = Standard-Weckton der Watch
    val watchToneTitle: String? = null,
    val watchSameAsPhone: Boolean = true,  // Watch bekommt denselben Ton wie das Handy (wird übertragen)
    val watchAscending: Boolean = true,
    val watchVibration: Int = Vib.STARK,
    val updatedAt: Long = System.currentTimeMillis(),
    val deleted: Boolean = false,
) {
    val timeText: String get() = clockText(hour, minute)
    val isOnce: Boolean get() = days.isEmpty()
}

@Serializable
data class SleepState(
    val goalMinutes: Int = 8 * 60,
    val reminder: Boolean = true,
    val reminderBefore: Int = 30,
    val updatedAt: Long = 0L,
)

/** Aussehen, das Handy und Watch teilen: Akzentfarbe (ARGB, 0 = Systemfarbe/Orange auf der Watch). */
@Serializable
data class UiState(val accent: Long = 0xFFFF8C32, val accentKey: String = "orange", val updatedAt: Long = 0L)

/** Eine Nacht: im Bett ab [bed] bis [up] (Wanduhrzeit in ms). */
@Serializable
data class Night(val bed: Long, val up: Long)

@Serializable
data class WorldCity(val zone: String, val name: String)

@Serializable
data class CityList(val cities: List<WorldCity> = DEFAULT_CITIES, val updatedAt: Long = 0L)

val DEFAULT_CITIES: List<WorldCity> get() = listOf(
    WorldCity("America/New_York", T("New York")),
    WorldCity("Europe/London", T("London")),
    WorldCity("Asia/Tokyo", T("Tokio")),
)

/** Alles, was zwischen Handy und Watch abgeglichen wird. */
@Serializable
data class SyncState(
    val alarms: List<Alarm> = emptyList(),
    val sleep: SleepState = SleepState(),
    val cities: CityList = CityList(),
    val ui: UiState = UiState(),
    val nights: List<Night> = emptyList(),
    val sentAt: Long = System.currentTimeMillis(),
    val sender: String = "",
)

@Serializable
data class ToneInfo(val uri: String, val title: String)

@Serializable
data class ToneList(val tones: List<ToneInfo> = emptyList())

object Paths {
    const val STATE = "/horologium/state"
    const val TONES = "/horologium/tones"
    const val MSG_ACK = "/horologium/ack"
    const val MSG_DISMISS = "/horologium/dismiss"
    const val MSG_PREVIEW = "/horologium/preview"
    const val MSG_SYNC_NOW = "/horologium/sync-now"
    const val MSG_DELETE_TONE = "/horologium/delete-tone"
    const val MSG_TIMER = "/horologium/timer"
    const val CHANNEL_TONE = "/horologium/tonefile/"
}
