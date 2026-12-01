/*
 * Horologium – Wecker für Handy und Watch
 * © 2026 Lutor. Alle Rechte vorbehalten.
 */
package com.lutor.horologium.mobile

import androidx.compose.runtime.setValue
import androidx.compose.runtime.getValue
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.background
import androidx.compose.ui.draw.clip
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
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
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import com.lutor.horologium.shared.Scheduler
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
    // Unterkante der Zeile „Wecker in …“ – bis dahin fährt das Bearbeiten-Fenster hoch
    var headerBottom by remember { mutableStateOf(0f) }
    val density = androidx.compose.ui.platform.LocalDensity.current
    androidx.compose.foundation.layout.Box(Modifier.fillMaxSize()) {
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
            Tab.WECKER -> AlarmsScreen(onEdit = { route = Route.Edit(it) }, onSettings = { settings = true }, onHeaderBottom = { headerBottom = it })
            Tab.WELTZEIT -> WorldScreen()
            Tab.TIMER -> TimerScreen()
            Tab.STOPPUHR -> StopwatchScreen()
            Tab.SCHLAF -> SleepScreen()
        }
    }
    if (r is Route.Edit) {
        val top = if (headerBottom > 0f) with(density) { headerBottom.toDp() } + 6.dp else 110.dp
        // key: ein anderer Wecker startet ein frisches Fenster
        androidx.compose.runtime.key(r.id) { EditorSheet(r.id, top, onClose = { route = null }) }
    }
    }
    if (settings) SettingsSheet(dynamic, setDynamic) { settings = false }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SettingsSheet(dynamic: Boolean, setDynamic: (Boolean) -> Unit, onClose: () -> Unit) {
    val ctx = LocalContext.current
    val version = remember { runCatching { ctx.packageManager.getPackageInfo(ctx.packageName, 0).versionName }.getOrNull() ?: "" }
    var about by remember { mutableStateOf(false) }
    if (about) androidx.compose.material3.AlertDialog(
        onDismissRequest = { about = false },
        icon = {
            // App-Icon (Vordergrund auf blauem Kreis – adaptive Icons lassen sich nicht direkt zeichnen)
            androidx.compose.foundation.layout.Box(Modifier.size(64.dp).clip(androidx.compose.foundation.shape.CircleShape).background(androidx.compose.ui.graphics.Color(0xFF293D7A))) {
                androidx.compose.foundation.Image(androidx.compose.ui.res.painterResource(R.drawable.ic_launcher_foreground), null, Modifier.fillMaxSize())
            }
        },
        title = { Text("Horologium") },
        text = {
            Column(horizontalAlignment = androidx.compose.ui.Alignment.CenterHorizontally, modifier = Modifier.fillMaxWidth()) {
                Text(T("Entwickelt von Lutor"), style = MaterialTheme.typography.bodyLarge)
                Text(T("Version %s", version), style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        },
        confirmButton = { androidx.compose.material3.TextButton(onClick = { about = false }) { Text(T("Schließen")) } },
    )
    // Öffnet direkt in voller Inhaltshöhe (kein Zwischenzustand, der beim Hochwischen springt/zittert)
    // und bleibt höchstens 80 % hoch – die Anzeige „Wecker in …“ oben bleibt sichtbar.
    val maxH = (androidx.compose.ui.platform.LocalConfiguration.current.screenHeightDp * 0.8f).dp
    ModalBottomSheet(onDismissRequest = onClose, sheetState = androidx.compose.material3.rememberModalBottomSheetState(skipPartiallyExpanded = true)) {
        Column(Modifier.fillMaxWidth().heightIn(max = maxH).verticalScroll(rememberScrollState()).padding(horizontal = 14.dp, vertical = 8.dp), verticalArrangement = Arrangement.spacedBy(TileGap)) {
            Text(T("Einstellungen"), style = MaterialTheme.typography.titleLarge, modifier = Modifier.padding(start = 8.dp))
            // Gruppierte Kacheln wie im Editor
            val rows = mutableListOf<@Composable (androidx.compose.ui.graphics.Shape) -> Unit>()
            rows += { sh -> SettingRow(T("Systemfarbe verwenden"), if (Build.VERSION.SDK_INT >= 31) T("Farben aus Android übernehmen (sonst Blau)") else T("Ab Android 12 verfügbar – es gilt Blau"),
                shape = sh, trailing = { Switch(checked = dynamic && Build.VERSION.SDK_INT >= 31, onCheckedChange = setDynamic, enabled = Build.VERSION.SDK_INT >= 31) }) }
            if (!Scheduler.canExact(ctx)) rows += { sh -> SettingRow(T("Genaue Wecker erlauben"), T("Nötig, damit Wecker pünktlich klingeln"), shape = sh, onClick = {
                ctx.startActivity(Intent(Settings.ACTION_REQUEST_SCHEDULE_EXACT_ALARM, Uri.parse("package:" + ctx.packageName)))
            }) }
            if (Build.VERSION.SDK_INT >= 34 && !ctx.getSystemService(NotificationManager::class.java).canUseFullScreenIntent())
                rows += { sh -> SettingRow(T("Wecker im Vollbild anzeigen"), T("Damit der Wecker auch bei gesperrtem Bildschirm erscheint"), shape = sh, onClick = {
                    ctx.startActivity(Intent(Settings.ACTION_MANAGE_APP_USE_FULL_SCREEN_INTENT, Uri.parse("package:" + ctx.packageName)))
                }) }
            rows += { sh -> SettingRow(T("Benachrichtigungen"), T("Wecker, Timer und Erinnerungen"), shape = sh, onClick = {
                ctx.startActivity(Intent(Settings.ACTION_APP_NOTIFICATION_SETTINGS).putExtra(Settings.EXTRA_APP_PACKAGE, ctx.packageName))
            }) }
            Spacer(Modifier.height(8.dp))
            rows.forEachIndexed { i, row -> row(groupShape(i, rows.size)) }
            OtherClockApps()
            // „Über Horologium“ als Knopf – die Angaben stehen in einem eigenen Fenster
            Spacer(Modifier.height(10.dp))
            SettingRow(T("Über Horologium"), onClick = { about = true }, shape = groupShape(0, 1))
            Spacer(Modifier.height(28.dp))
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
    Spacer(Modifier.height(10.dp))
    Text(T("Andere Wecker-Apps"), color = MaterialTheme.colorScheme.primary, fontSize = androidx.compose.ui.unit.TextUnit(14f, androidx.compose.ui.unit.TextUnitType.Sp),
        fontWeight = androidx.compose.ui.text.font.FontWeight.Bold, modifier = Modifier.padding(start = 14.dp))
    Text(T("Damit Sprachbefehle wie „Stell einen Wecker“ bei Horologium landen, kannst du andere Uhr-Apps deaktivieren. Übertrage vorher deine Wecker!"),
        style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.padding(start = 14.dp, end = 8.dp, bottom = 6.dp))
    apps.forEachIndexed { i, (pkg, label) -> SettingRow(label, T("Tippen → „Deaktivieren“"), shape = groupShape(i, apps.size), onClick = {
        ctx.startActivity(Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS, Uri.parse("package:$pkg")))
    }) }
}
