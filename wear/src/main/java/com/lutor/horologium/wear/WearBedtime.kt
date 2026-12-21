/*
 * Horologium – Wecker für Handy und Watch
 * © 2026 Lutor. Alle Rechte vorbehalten.
 */
package com.lutor.horologium.wear

import android.content.Context
import android.util.Log

/**
 * Test: Bettmodus beim Ausschalten des Weckers mit beenden.
 * Google beschreibt dafür com.google.wear.modes.ModeManager / BedtimeMode.setConfigured(false) im Wear SDK,
 * mit der Berechtigung WRITE_FOCUS_MODES. Ob eine normale App sie bekommt, ist offen – deshalb hier per
 * Reflexion, ohne festen Bezug, und mit ausführlichem Protokoll (adb logcat -s HoroBett).
 */
object WearBedtime {
    private const val TAG = "HoroBett"

    fun turnOff(ctx: Context) {
        runCatching {
            val perms = Class.forName("com.google.wear.services.Permissions")
            for (n in listOf("READ_FOCUS_MODES", "WRITE_FOCUS_MODES")) Log.i(TAG, "Berechtigung $n = " + runCatching { perms.getField(n).get(null) }.getOrNull())
        }.onFailure { Log.i(TAG, "Permissions-Klasse fehlt: $it") }
        runCatching {
            val mmc = Class.forName("com.google.wear.modes.ModeManager")
            Log.i(TAG, "ModeManager-Methoden: " + mmc.methods.filter { it.declaringClass == mmc }.joinToString { it.name + "(" + it.parameterTypes.joinToString { p -> p.simpleName } + ")" })
            // Wear SDK: Dienste kommen über com.google.wear.Sdk.getWearManager(context, Klasse)
            val sdk = runCatching { Class.forName("com.google.wear.Sdk") }.getOrNull()
            Log.i(TAG, "Sdk-Klasse: ${sdk != null} · " + (sdk?.methods?.filter { java.lang.reflect.Modifier.isStatic(it.modifiers) }?.joinToString { it.name } ?: "-"))
            val mm = runCatching { sdk!!.getMethod("getWearManager", Context::class.java, Class::class.java).invoke(null, ctx, mmc) }
                .onFailure { Log.w(TAG, "getWearManager: " + (it.cause ?: it)) }.getOrNull() ?: error("kein ModeManager über Sdk")
            Log.i(TAG, "ModeManager erhalten: ${mm.javaClass.name}")
            // Bettmodus abfragen und ausschalten – Namen variieren je nach SDK-Stand, darum alle Kandidaten probieren
            val bm = runCatching { mmc.getMethod("getBedtimeMode").invoke(mm) }.getOrNull()
            if (bm != null) {
                Log.i(TAG, "BedtimeMode-Methoden: " + bm.javaClass.methods.filter { it.declaringClass == bm.javaClass }.joinToString { it.name + "(" + it.parameterTypes.joinToString { p -> p.simpleName } + ")" })
                Log.i(TAG, "Bettmodus aktiv: " + runCatching { bm.javaClass.getMethod("isActive").invoke(bm) }.getOrNull())
                for (name in listOf("setConfigured", "setEnabled", "setActive"))
                    runCatching { bm.javaClass.getMethod(name, Boolean::class.javaPrimitiveType).invoke(bm, false); Log.i(TAG, "$name(false) ✔") }
                        .onFailure { Log.w(TAG, "$name: " + (it.cause ?: it)) }
            } else {
                for (m in mmc.methods.filter { it.declaringClass == mmc && it.name.contains("edtime", true) && it.parameterTypes.size == 1 && it.parameterTypes[0] == Boolean::class.javaPrimitiveType })
                    runCatching { m.invoke(mm, false); Log.i(TAG, "${m.name}(false) ✔") }.onFailure { Log.w(TAG, "${m.name}: " + (it.cause ?: it)) }
            }
        }.onFailure { Log.w(TAG, "Bettmodus nicht schaltbar: " + (it.cause ?: it)) }
    }
}
