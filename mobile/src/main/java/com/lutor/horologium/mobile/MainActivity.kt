/*
 * Horologium – Wecker für Handy und Watch
 * © 2026 Lutor. Alle Rechte vorbehalten.
 */
package com.lutor.horologium.mobile

import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.ui.input.pointer.pointerInput
import kotlinx.coroutines.launch
import androidx.compose.ui.draw.clipToBounds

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
        UiMode.load(this)
        openExtra.value = intent?.getStringExtra("open")
        setContent {
            HoroTheme {
                androidx.compose.foundation.layout.Box(Modifier.fillMaxSize().background(hc.bg)) { HoroRoot(openExtra.value) }
            }
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        openExtra.value = intent.getStringExtra("open")
    }
}

private val TABS = listOf(Tab.WECKER, Tab.TIMER, Tab.STOPPUHR, Tab.WELTZEIT, Tab.SCHLAF)

@Composable
fun HoroRoot(open: String?) {
    val ctx = LocalContext.current
    val pager = androidx.compose.foundation.pager.rememberPagerState { TABS.size }
    val scope = androidx.compose.runtime.rememberCoroutineScope()
    var route by rememberSaveable(stateSaver = RouteSaver) { mutableStateOf<Route?>(null) }
    var settings by rememberSaveable { mutableStateOf(false) }
    LaunchedEffect(open) {
        val t = when (open) { "sleep" -> Tab.SCHLAF; "timer" -> Tab.TIMER; "sync" -> Tab.WECKER; else -> null }
        if (t != null) pager.scrollToPage(TABS.indexOf(t))
    }
    // Benachrichtigungen (Android 13+) einmalig anfragen
    val notifLauncher = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) {}
    LaunchedEffect(Unit) {
        if (Build.VERSION.SDK_INT >= 33 &&
            ContextCompat.checkSelfPermission(ctx, Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED
        ) notifLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
    }
    val tick = rememberTick()

    androidx.compose.foundation.layout.Box(Modifier.fillMaxSize()) {
        Column(Modifier.fillMaxSize().statusBarsPadding()) {
            // Seiten: seitlich wischen = Wecker ↔ Timer ↔ Stoppuhr ↔ Weltzeit ↔ Schlaf
            androidx.compose.foundation.pager.HorizontalPager(pager, Modifier.fillMaxWidth().weight(1f), beyondViewportPageCount = 1) { page ->
                androidx.compose.foundation.layout.Box(Modifier.fillMaxSize().clipToBounds(), contentAlignment = androidx.compose.ui.Alignment.TopCenter) {
                    androidx.compose.foundation.layout.Box(Modifier.fillMaxHeight().then(if (TABS[page] == Tab.WELTZEIT) Modifier.fillMaxWidth() else Modifier.widthIn(max = 640.dp))) {
                        when (TABS[page]) {
                            Tab.WECKER -> AlarmsPage(onEdit = { route = Route.Edit(it) }, onSettings = { settings = true })
                            Tab.TIMER -> TimerPage()
                            Tab.STOPPUHR -> StopwatchPage()
                            Tab.WELTZEIT -> WorldPage()
                            Tab.SCHLAF -> SleepPage()
                        }
                    }
                }
            }
            // Leiste unten: nur Symbole
            Row(Modifier.fillMaxWidth().navigationBarsPadding().height(64.dp), horizontalArrangement = Arrangement.SpaceEvenly, verticalAlignment = androidx.compose.ui.Alignment.CenterVertically) {
                TABS.forEachIndexed { i, t ->
                    val on = pager.currentPage == i
                    Icon(when (t) {
                        Tab.WECKER -> Icons.Outlined.Alarm
                        Tab.TIMER -> Icons.Outlined.HourglassEmpty
                        Tab.STOPPUHR -> Icons.Outlined.Timer
                        Tab.WELTZEIT -> Icons.Outlined.Public
                        Tab.SCHLAF -> Icons.Outlined.Bedtime
                    }, t.label, tint = if (on) hc.acc else hc.mut,
                        modifier = Modifier.size(52.dp).clip(androidx.compose.foundation.shape.CircleShape).tap { scope.launch { pager.animateScrollToPage(i) }; tick() }.padding(13.dp))
                }
            }
        }
        // Wecker bearbeiten: von unten
        val r = route
        androidx.compose.animation.AnimatedVisibility(r != null, enter = androidx.compose.animation.fadeIn(), exit = androidx.compose.animation.fadeOut()) {
            androidx.compose.foundation.layout.Box(Modifier.fillMaxSize().background(androidx.compose.ui.graphics.Color(0x88000000)).tap { route = null })
        }
        androidx.compose.animation.AnimatedVisibility(r != null,
            enter = androidx.compose.animation.slideInVertically(androidx.compose.animation.core.tween(380)) { it },
            exit = androidx.compose.animation.slideOutVertically(androidx.compose.animation.core.tween(300)) { it }) {
            var last by remember { mutableStateOf<Route.Edit?>(null) }
            if (r is Route.Edit) last = r
            val e = last ?: return@AnimatedVisibility
            androidx.compose.foundation.layout.Box(Modifier.fillMaxSize().statusBarsPadding().padding(top = 26.dp), contentAlignment = androidx.compose.ui.Alignment.TopCenter) {
                androidx.compose.foundation.layout.Box(Modifier.fillMaxSize().widthIn(max = 640.dp).clip(RoundedCornerShape(topStart = 28.dp, topEnd = 28.dp)).background(hc.sheet).tap { }.navigationBarsPadding()) {
                    androidx.compose.runtime.key(e.id) { EditorC(e.id, onClose = { route = null }) }
                }
            }
        }
        // Einstellungen: ganze Seite von rechts, nach rechts wischen = zurück
        androidx.compose.animation.AnimatedVisibility(settings,
            enter = androidx.compose.animation.slideInHorizontally(androidx.compose.animation.core.tween(320)) { it },
            exit = androidx.compose.animation.slideOutHorizontally(androidx.compose.animation.core.tween(280)) { it }) {
            var dx by remember { mutableStateOf(0f) }
            androidx.compose.foundation.layout.BoxWithConstraints(Modifier.fillMaxSize()) {
                val w = constraints.maxWidth.toFloat()
                androidx.compose.foundation.layout.Box(Modifier.fillMaxSize()
                    .offset { androidx.compose.ui.unit.IntOffset(dx.toInt(), 0) }
                    .background(hc.sheet)
                    .pointerInput(Unit) {
                        detectHorizontalDragGestures(onDragEnd = { if (dx > w * 0.25f) { settings = false }; dx = 0f }, onDragCancel = { dx = 0f }) { ch, d ->
                            dx = (dx + d).coerceAtLeast(0f); if (dx > 0f) ch.consume()
                        }
                    }
                    .statusBarsPadding().navigationBarsPadding()) {
                    SettingsPage(onClose = { settings = false })
                }
            }
        }
    }
}

