/*
 * Horologium – Wecker für Handy und Watch
 * © 2026 Lutor. Alle Rechte vorbehalten.
 */
package com.lutor.horologium.mobile

import android.content.Context
import android.media.RingtoneManager
import android.net.Uri
import com.lutor.horologium.shared.Alarm
import com.lutor.horologium.shared.OwnTone
import com.lutor.horologium.shared.Store
import com.lutor.horologium.shared.SyncManager
import com.lutor.horologium.shared.T

/**
 * Töne gelten für alle Wecker gemeinsam (Einstellungen → Töne):
 * Wecker am Handy, Wecker auf der Uhr („wie am Handy“, eigener Ton, nur Vibration) und Timer.
 * Standard ist überall der eigene Ton „Herzschlag“.
 */
object Tones {
    const val WATCH_SAME = "same"
    const val NONE = "none"

    fun phone(ctx: Context): String = Store.get(ctx).getString("phoneTone") ?: OwnTone.HEART
    fun phoneTitle(ctx: Context): String = title(ctx, phone(ctx), Store.get(ctx).getString("phoneToneTitle"))
    fun watch(ctx: Context): String = Store.get(ctx).getString("watchToneMode") ?: WATCH_SAME
    fun watchTitle(ctx: Context): String = when (val w = watch(ctx)) {
        WATCH_SAME -> T("wie am Handy"); NONE -> T("nur Vibration")
        else -> title(ctx, w, Store.get(ctx).getString("watchToneTitle"))
    }
    fun timer(ctx: Context): String = Store.get(ctx).getString("timerTone") ?: OwnTone.HEART
    fun timerTitle(ctx: Context): String = if (timer(ctx) == NONE) T("nur Vibration") else title(ctx, timer(ctx), Store.get(ctx).getString("timerToneTitle"))

    private fun title(ctx: Context, uri: String, stored: String?): String =
        OwnTone.title(uri) ?: stored ?: runCatching { RingtoneManager.getRingtone(ctx, Uri.parse(uri))?.getTitle(ctx) }.getOrNull() ?: T("Systemton")

    /** Neuer Wecker bekommt die eingestellten Töne. */
    fun applyDefaults(ctx: Context, a: Alarm): Alarm {
        val st = Store.get(ctx)
        val p = phone(ctx); val w = watch(ctx)
        return a.copy(
            phoneTone = p, phoneToneTitle = OwnTone.title(p) ?: st.getString("phoneToneTitle"),
            watchRing = w != NONE,
            watchSameAsPhone = w == WATCH_SAME,
            watchTone = when (w) { WATCH_SAME -> if (OwnTone.isOwn(p)) p else st.getString("watchCustom"); NONE -> null; else -> if (OwnTone.isOwn(w)) w else st.getString("watchCustom") },
            watchToneTitle = when (w) { WATCH_SAME -> OwnTone.title(p) ?: st.getString("phoneToneTitle"); NONE -> null; else -> OwnTone.title(w) ?: st.getString("watchToneTitle") },
        )
    }

    /** Handy-Ton für alle Wecker setzen. Spielt die Uhr „wie am Handy“, wird ein Systemton auf die Uhr übertragen. */
    suspend fun setPhone(ctx: Context, uri: String, title: String?) {
        val st = Store.get(ctx)
        st.putString("phoneTone", uri); st.putString("phoneToneTitle", title)
        if (watch(ctx) == WATCH_SAME && !OwnTone.isOwn(uri)) transfer(ctx, uri, title)
        st.updateAll { applyDefaults(ctx, it) }
    }

    /** Uhr-Ton für alle Wecker setzen: [WATCH_SAME], [NONE], eigener Ton oder Systemton. */
    suspend fun setWatch(ctx: Context, mode: String, title: String?) {
        val st = Store.get(ctx)
        st.putString("watchToneMode", mode); st.putString("watchToneTitle", title)
        when {
            mode == WATCH_SAME && !OwnTone.isOwn(phone(ctx)) -> transfer(ctx, phone(ctx), st.getString("phoneToneTitle"))
            mode != WATCH_SAME && mode != NONE && !OwnTone.isOwn(mode) -> transfer(ctx, mode, title)
        }
        st.updateAll { applyDefaults(ctx, it) }
    }

    /** Ton etwa 10 Sekunden vorspielen (Herzschlag: aus dem kräftigen Teil). */
    fun preview(ctx: Context, uri: String) {
        if (uri == NONE || uri == WATCH_SAME) { com.lutor.horologium.shared.TonePreview.stop(); return }
        val u = if (uri == OwnTone.HEART) "android.resource://" + ctx.packageName + "/" + com.lutor.horologium.shared.R.raw.herzschlag_loop else uri
        com.lutor.horologium.shared.TonePreview.play(ctx, u, seconds = 10)
    }

    fun setTimer(ctx: Context, uri: String, title: String?) {
        val st = Store.get(ctx); st.putString("timerTone", uri); st.putString("timerToneTitle", title)
    }

    /** Systemton als Datei auf die Uhr schicken (die Uhr hat die Töne des Handys nicht). */
    private suspend fun transfer(ctx: Context, uri: String, title: String?) {
        val t = title ?: runCatching { RingtoneManager.getRingtone(ctx, Uri.parse(uri))?.getTitle(ctx) }.getOrNull() ?: "Handy"
        if (SyncManager.sendToneFile(ctx, Uri.parse(uri), t))
            Store.get(ctx).putString("watchCustom", "custom:tone_" + t.replace(Regex("[^A-Za-z0-9._-]"), "_"))
    }
}
