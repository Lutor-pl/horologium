/*
 * Horologium – Wecker für Handy und Watch
 * © 2026 Lutor. Alle Rechte vorbehalten.
 */
package com.lutor.horologium.wear

import android.app.NotificationManager
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.util.Log
import com.lutor.horologium.shared.Store

/**
 * Bettzeit erkennen: Der Bettmodus der Uhr schaltet „Bitte nicht stören“ ein.
 * Geht es an, beginnt die Bettzeit; geht es aus, wird die Nacht gespeichert und ans Handy geschickt.
 */
object WearBedWatch {
    private const val TAG = "HoroBett"

    fun start(ctx: Context) {
        val app = ctx.applicationContext
        app.registerReceiver(object : BroadcastReceiver() {
            override fun onReceive(c: Context, i: Intent) = check(c)
        }, IntentFilter(NotificationManager.ACTION_INTERRUPTION_FILTER_CHANGED))
        check(app)
    }

    /** Aktuellen Zustand von „Bitte nicht stören“ lesen und die Bettzeit danach führen. */
    fun check(ctx: Context) {
        val nm = ctx.getSystemService(NotificationManager::class.java) ?: return
        val quiet = nm.currentInterruptionFilter.let { it != NotificationManager.INTERRUPTION_FILTER_ALL && it != NotificationManager.INTERRUPTION_FILTER_UNKNOWN }
        val store = Store.get(ctx)
        if (quiet && !store.inBed()) { store.bedStart(); Log.i(TAG, "Bitte nicht stören an – Bettzeit beginnt") }
        else if (!quiet && store.inBed()) { store.bedEnd(); Log.i(TAG, "Bitte nicht stören aus – Nacht gespeichert") }
    }
}
