/*
 * Horologium – Wecker für Handy und Watch
 * © 2026 Lutor. Alle Rechte vorbehalten.
 */
package com.lutor.horologium.wear

import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.sp
import androidx.wear.compose.material3.AppScaffold
import androidx.wear.compose.material3.Text
import androidx.wear.compose.navigation.SwipeDismissableNavHost
import androidx.wear.compose.navigation.composable
import androidx.wear.compose.navigation.rememberSwipeDismissableNavController
import com.lutor.horologium.shared.Tones

class WearMainActivity : ComponentActivity() {
    override fun onResume() {
        super.onResume()
        com.lutor.horologium.shared.I18n.refreshClock(this)
        // Klingelt gerade ein Wecker? Dann direkt den Klingel-Bildschirm mit „Aus“/„Schlummern“ zeigen.
        if (com.lutor.horologium.shared.RingService.ringing.value != null)
            runCatching { startActivity(android.content.Intent(this, WearRingActivity::class.java).addFlags(android.content.Intent.FLAG_ACTIVITY_NEW_TASK)) }
        askFullScreenOnce()
    }

    /** Ab Wear OS 5 muss „Vollbild-Benachrichtigungen“ erlaubt sein, damit der Wecker den Bildschirm übernimmt. */
    private fun askFullScreenOnce() {
        if (android.os.Build.VERSION.SDK_INT < 34) return
        val nm = getSystemService(android.app.NotificationManager::class.java)
        if (nm.canUseFullScreenIntent()) return
        val p = getSharedPreferences("horologium_ui", MODE_PRIVATE)
        if (p.getBoolean("fsiAsked", false)) return
        p.edit().putBoolean("fsiAsked", true).apply()
        runCatching {
            startActivity(android.content.Intent(android.provider.Settings.ACTION_MANAGE_APP_USE_FULL_SCREEN_INTENT)
                .setData(android.net.Uri.parse("package:$packageName")))
        }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        // Ab Wear OS 4 nötig – ohne diese Erlaubnis zeigt die Watch beim Klingeln weder Karte noch Vollbild.
        if (android.os.Build.VERSION.SDK_INT >= 33 &&
            checkSelfPermission(android.Manifest.permission.POST_NOTIFICATIONS) != android.content.pm.PackageManager.PERMISSION_GRANTED)
            requestPermissions(arrayOf(android.Manifest.permission.POST_NOTIFICATIONS), 7)
        Thread({ runCatching { Tones.publishLocal(applicationContext) } }, "horo-tones").start()
        openTab.value = intent?.getStringExtra("open")
        // Ruhezustand (Display gedimmt): Timer und Stoppuhr bleiben sichtbar, nur mit Minuten und Umrissen
        lifecycle.addObserver(androidx.wear.ambient.AmbientLifecycleObserver(this, object : androidx.wear.ambient.AmbientLifecycleObserver.AmbientLifecycleCallback {
            override fun onEnterAmbient(ambientDetails: androidx.wear.ambient.AmbientLifecycleObserver.AmbientDetails) {
                Ambient.on.value = true
                // Läuft ein Timer oder die Stoppuhr, wird diese Ansicht gedimmt gezeigt.
                // Sonst bleibt die aktuelle Seite (auch der Wecker-Editor) gedimmt offen – kein Sprung zum Zifferblatt.
                val t = com.lutor.horologium.shared.TimerLogic.state.value
                val sw = com.lutor.horologium.shared.StopwatchLogic.state.value
                when {
                    t.running || t.paused -> { if (!Ambient.handled.value) openTab.value = "timer" }
                    sw.running -> { if (!Ambient.handled.value) openTab.value = "stopwatch" }
                    else -> Unit
                }
            }
            override fun onUpdateAmbient() { Ambient.tick.intValue++ }
            override fun onExitAmbient() { Ambient.on.value = false }
        }))
        setContent { WearTheme { WearNav() } }
    }

    override fun onNewIntent(intent: android.content.Intent) {
        super.onNewIntent(intent)
        openTab.value = intent.getStringExtra("open")
    }

    companion object {
        /** Ziel, das ein Sprachbefehl öffnen will (z. B. "timer"); wird nach dem Öffnen geleert. */
        val openTab = androidx.compose.runtime.mutableStateOf<String?>(null)
    }
}

@Composable
fun WearNav() {
    val nav = rememberSwipeDismissableNavController()
    // Akzentfarbe vom Handy übernehmen
    val ui by com.lutor.horologium.shared.Store.get(androidx.compose.ui.platform.LocalContext.current).ui.collectAsState()
    androidx.compose.runtime.LaunchedEffect(ui.accent) { C.accent = androidx.compose.ui.graphics.Color(ui.accent.toInt()) }
    AppScaffold(timeText = {}) {   // keine System-Uhrzeit oben – die Seiten zeigen die Zeit selbst
        SwipeDismissableNavHost(navController = nav, startDestination = "home") {
            // Startseite mit vier Seiten: Wecker · Timer · Stoppuhr · Weltzeit
            composable("home") {
                HomePager(WearMainActivity.openTab.value, consumed = { WearMainActivity.openTab.value = null }) { id -> nav.navigate("edit/$id") }
            }
            // Wecker bearbeiten oder neu anlegen
            composable("edit/{id}") { b -> EditAlarm(b.arguments?.getString("id") ?: "new") { nav.popBackStack() } }
        }
    }
    // Ruhezustand: Seiten ohne eigene Ruhe-Ansicht werden schwarz mit grauer Uhrzeit – schont Akku und Display
    if (Ambient.on.value && !Ambient.handled.value) {
        Box(Modifier.fillMaxSize().background(androidx.compose.ui.graphics.Color.Black), contentAlignment = Alignment.Center) {
            Text(java.time.LocalTime.now().format(com.lutor.horologium.shared.clockFormatter()), color = C.ambient, fontSize = 34.sp)
        }
    }
    // Sprachbefehl oder laufende Aktivität: zur Startseite zurück, die Seite wählt HomePager
    val target = WearMainActivity.openTab.value
    androidx.compose.runtime.LaunchedEffect(target) { if (target != null) nav.popBackStack("home", false) }
}
