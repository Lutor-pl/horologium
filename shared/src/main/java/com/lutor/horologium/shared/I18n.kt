/*
 * Horologium – Wecker für Handy und Watch
 * © 2026 Lutor. Alle Rechte vorbehalten.
 */
package com.lutor.horologium.shared

import android.content.Context
import android.text.format.DateFormat
import kotlinx.serialization.builtins.MapSerializer
import kotlinx.serialization.builtins.serializer
import java.time.DayOfWeek
import java.time.format.DateTimeFormatter
import java.time.format.TextStyle
import java.util.Locale

/**
 * Übersetzungen: Der deutsche Text ist der Schlüssel. Die App übernimmt die Sprache des Geräts
 * (Deutsch, Englisch, Polnisch, Französisch, Spanisch, Italienisch, Türkisch – sonst Englisch).
 * Platzhalter wie %s / %1$d funktionieren wie bei String.format.
 */
object I18n {
    private var table: Map<String, Map<String, String>> = emptyMap()
    @Volatile private var loaded = false

    fun init(ctx: Context) {
        if (loaded) return
        table = runCatching {
            ctx.resources.openRawResource(R.raw.i18n).bufferedReader().use {
                HJson.decodeFromString(MapSerializer(String.serializer(), MapSerializer(String.serializer(), String.serializer())), it.readText())
            }
        }.getOrDefault(emptyMap())
        loaded = true
        refreshClock(ctx)
    }

    /** 12- oder 24-Stunden-Anzeige wie in den Systemeinstellungen. */
    fun refreshClock(ctx: Context) { Platform.is24h = DateFormat.is24HourFormat(ctx) }

    val lang: String get() = Locale.getDefault().language

    fun tr(de: String, vararg args: Any?): String {
        val l = lang
        val s = if (l == "de") de else table[de]?.let { it[l] ?: it["en"] } ?: de
        return if (args.isEmpty()) s else runCatching { String.format(Locale.getDefault(), s, *args) }.getOrDefault(s)
    }
}

/** Kurzform für Übersetzungen im Code. */
fun T(de: String, vararg args: Any?): String = I18n.tr(de, *args)

/** "7 Std. 12 Min." usw. */
fun durText(totalMinutes: Long): String {
    val h = totalMinutes / 60; val m = totalMinutes % 60
    return when {
        h == 0L -> T("%d Min.", m)
        m == 0L -> T("%d Std.", h)
        else -> T("%1\$d Std. %2\$d Min.", h, m)
    }
}

fun dayShort(d: Int): String {
    val s = DayOfWeek.of(d).getDisplayName(TextStyle.SHORT, Locale.getDefault()).removeSuffix(".")
    return s.take(3).replaceFirstChar { it.titlecase(Locale.getDefault()) }
}

fun dayLong(d: Int): String = DayOfWeek.of(d).getDisplayName(TextStyle.FULL, Locale.getDefault())
    .replaceFirstChar { it.titlecase(Locale.getDefault()) }

/** Uhrzeit-Formatierer passend zur 12/24-Stunden-Einstellung. */
private val fmtCache = java.util.concurrent.ConcurrentHashMap<String, DateTimeFormatter>()
private fun cached(pattern: String): DateTimeFormatter {
    val loc = Locale.getDefault()
    return fmtCache.getOrPut(pattern + "|" + loc.toLanguageTag()) { DateTimeFormatter.ofPattern(pattern, loc) }
}

/** Uhrzeit-Formatierer passend zur 12/24-Stunden-Einstellung (zwischengespeichert, da oft pro Frame genutzt). */
fun clockFormatter(): DateTimeFormatter = cached(if (Platform.is24h) "H:mm" else "h:mm a")

fun clockFormatterPadded(): DateTimeFormatter = cached(if (Platform.is24h) "HH:mm" else "h:mm a")

fun clockText(hour: Int, minute: Int): String =
    if (Platform.is24h) "%d:%02d".format(hour, minute)
    else "%d:%02d %s".format(if (hour % 12 == 0) 12 else hour % 12, minute, if (hour < 12) "AM" else "PM")
