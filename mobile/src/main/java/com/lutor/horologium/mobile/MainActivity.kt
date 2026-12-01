/*
 * Horologium – Wecker für Handy und Watch
 * © 2026 Lutor. Alle Rechte vorbehalten.
 */
package com.lutor.horologium.mobile

import com.lutor.horologium.shared.T
import android.Manifest
import android.app.NotificationManager
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.provider.Settings
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Alarm
import androidx.compose.material.icons.outlined.Bedtime
import androidx.compose.material.icons.outlined.HourglassEmpty
import androidx.compose.material.icons.outlined.Public
import androidx.compose.material.icons.outlined.Timer
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.adaptive.navigationsuite.NavigationSuiteScaffold
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import com.lutor.horologium.shared.Scheduler
import com.lutor.horologium.shared.SleepManager
import com.lutor.horologium.shared.Store

enum class Tab(private val key: String) { WECKER("Wecker"), WELTZEIT("Weltzeit"), TIMER("Timer"), STOPPUHR("Stoppuhr"), SCHLAF("Schlaf");
    val label: String get() = T(key) }

/** Unterseiten, die über der Leiste liegen. */
sealed interface Route {
    data class Edit(val id: String?) : Route
}

/** Damit ein geöffneter Editor erhalten bleibt (Falten/Drehen, Rückkehr aus der Tonauswahl). */
val RouteSaver = androidx.compose.runtime.saveable.Saver<Route?, String>(
    save = { r -> when (r) { is Route.Edit -> "edit:" + (r.id ?: ""); null -> "" } },
    restore = { s -> if (s.startsWith("edit:")) Route.Edit(s.removePrefix("edit:").ifEmpty { null }) else null },
)

class MainActivity : ComponentActivity() {
    override fun onResume() { super.onResume(); com.lutor.horologium.shared.I18n.refreshClock(this) }

    private val openExtra = mutableStateOf<String?>(null)

    override fun onCreate(savedInstanceState: Bundle?) {
        enableEdgeToEdge()
        super.onCreate(savedInstanceState)
        openExtra.value = intent?.getStringExtra("open")
        setContent {
            val store = Store.get(this)
            var dynamic by remember { mutableStateOf(store.getBool("dynamicColor", true)) }
            HoroTheme(dynamic = dynamic) {
                Surface(Modifier.fillMaxSize(), color = MaterialTheme.colorScheme.background) {
                    HoroRoot(openExtra.value, dynamic) { dynamic = it; store.putBool("dynamicColor", it) }
                }
            }
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        openExtra.value = intent.getStringExtra("open")
    }
}

@Composable
fun HoroRoot(open: String?, dynamic: Boolean, setDynamic: (Boolean) -> Unit) {
    val ctx = LocalContext.current
    var tab by rememberSaveable { mutableStateOf(Tab.WECKER) }
    var route by rememberSaveable(stateSaver = RouteSaver) { mutableStateOf<Route?>(null) }
    var settings by remember { mutableStateOf(false) }
    LaunchedEffect(open) { when (open) { "sleep" -> tab = Tab.SCHLAF; "sync" -> tab = Tab.WECKER; "timer" -> tab = Tab.TIMER } }

    // Benachrichtigungen (Android 13+) einmalig anfragen
    val notifLauncher = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) {}
    LaunchedEffect(Unit) {
        if (Build.VERSION.SDK_INT >= 33 &&
            ContextCompat.checkSelfPermission(ctx, Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED
        ) notifLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
    }

    val r = route
    if (r is Route.Edit) {
        BackHandler { route = null }
        EditorScreen(r.id, onClose = { route = null })
        return
    }

    NavigationSuiteScaffold(
        navigationSuiteItems = {
            for (t in Tab.entries) item(
                selected = tab == t,
                onClick = { tab = t },
                icon = {
                    Icon(when (t) {
                        Tab.WECKER -> Icons.Outlined.Alarm
                        Tab.WELTZEIT -> Icons.Outlined.Public
                        Tab.TIMER -> Icons.Outlined.HourglassEmpty
                        Tab.STOPPUHR -> Icons.Outlined.Timer
                        Tab.SCHLAF -> Icons.Outlined.Bedtime
                    }, t.label, modifier = Modifier.size(30.dp))   // ohne Beschriftung, dafür größere Symbole
                },
                label = null,
                alwaysShowLabel = false,
            )
        },
    ) {
        when (tab) {
            Tab.WECKER -> AlarmsScreen(onEdit = { route = Route.Edit(it) }, onSettings = { settings = true })
            Tab.WELTZEIT -> WorldScreen()
            Tab.TIMER -> TimerScreen()
            Tab.STOPPUHR -> StopwatchScreen()
            Tab.SCHLAF -> SleepScreen()
        }
    }
    if (settings) SettingsSheet(dynamic, setDynamic) { settings = false }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SettingsSheet(dynamic: Boolean, setDynamic: (Boolean) -> Unit, onClose: () -> Unit) {
    val ctx = LocalContext.current
    val version = remember { runCatching { ctx.packageManager.getPackageInfo(ctx.packageName, 0).versionName }.getOrNull() ?: "" }
    ModalBottomSheet(onDismissRequest = onClose) {
        Column(Modifier.fillMaxWidth().verticalScroll(rememberScrollState()).padding(horizontal = 22.dp, vertical = 8.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Text(T("Einstellungen"), style = MaterialTheme.typography.titleLarge)
            SettingRow(T("Systemfarbe verwenden"), if (Build.VERSION.SDK_INT >= 31) T("Farben aus Android übernehmen (sonst Blau)") else T("Ab Android 12 verfügbar – es gilt Blau"),
                trailing = { Switch(checked = dynamic && Build.VERSION.SDK_INT >= 31, onCheckedChange = setDynamic, enabled = Build.VERSION.SDK_INT >= 31) })
            if (!Scheduler.canExact(ctx)) SettingRow(T("Genaue Wecker erlauben"), T("Nötig, damit Wecker pünktlich klingeln"), onClick = {
                ctx.startActivity(Intent(Settings.ACTION_REQUEST_SCHEDULE_EXACT_ALARM, Uri.parse("package:" + ctx.packageName)))
            })
            if (Build.VERSION.SDK_INT >= 34 && !ctx.getSystemService(NotificationManager::class.java).canUseFullScreenIntent())
                SettingRow(T("Wecker im Vollbild anzeigen"), T("Damit der Wecker auch bei gesperrtem Bildschirm erscheint"), onClick = {
                    ctx.startActivity(Intent(Settings.ACTION_MANAGE_APP_USE_FULL_SCREEN_INTENT, Uri.parse("package:" + ctx.packageName)))
                })
            SettingRow(T("Zugriff auf „Nicht stören“"), if (SleepManager.hasDndAccess(ctx)) T("Erteilt – „Ins Bett“ schaltet Nicht stören ein") else T("Für „Ins Bett“ nötig – tippen zum Erteilen"),
                onClick = { ctx.startActivity(Intent(Settings.ACTION_NOTIFICATION_POLICY_ACCESS_SETTINGS)) })
            SettingRow(T("Benachrichtigungen"), T("Wecker, Timer und Erinnerungen"), onClick = {
                ctx.startActivity(Intent(Settings.ACTION_APP_NOTIFICATION_SETTINGS).putExtra(Settings.EXTRA_APP_PACKAGE, ctx.packageName))
            })
            OtherClockApps()
            SectionLabel(T("Über Horologium"))
            SettingRow("Horologium", T("Entwickelt von Lutor"), value = T("Version %s", version), divider = false)
            Text(T("Karten: © OpenStreetMap-Mitwirkende, Natural Earth. Schrift: Manrope (SIL Open Font License)."),
                style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.padding(bottom = 28.dp))
        }
    }
}

/** Andere installierte Uhr-Apps (z. B. Samsung Uhr, Google Uhr) – Abkürzung zum Deaktivieren. */
@Composable
fun OtherClockApps() {
    val ctx = LocalContext.current
    val apps = remember {
        val pm = ctx.packageManager
        val q = Intent(android.provider.AlarmClock.ACTION_SET_ALARM)
        val found = if (Build.VERSION.SDK_INT >= 33) pm.queryIntentActivities(q, PackageManager.ResolveInfoFlags.of(0)) else @Suppress("DEPRECATION") pm.queryIntentActivities(q, 0)
        found.map { it.activityInfo.packageName }.distinct().filter { it != ctx.packageName }
            .map { pkg -> pkg to runCatching { pm.getApplicationLabel(pm.getApplicationInfo(pkg, 0)).toString() }.getOrDefault(pkg) }
    }
    if (apps.isEmpty()) return
    SectionLabel(T("Andere Wecker-Apps"))
    Text(T("Damit Sprachbefehle wie „Stell einen Wecker“ bei Horologium landen, kannst du andere Uhr-Apps deaktivieren. Übertrage vorher deine Wecker!"),
        style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
    for ((pkg, label) in apps) SettingRow(label, T("Tippen → „Deaktivieren“"), onClick = {
        ctx.startActivity(Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS, Uri.parse("package:$pkg")))
    })
}
