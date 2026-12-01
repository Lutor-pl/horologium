/*
 * Horologium – Wecker für Handy und Watch
 * © 2026 Lutor. Alle Rechte vorbehalten.
 */
package com.lutor.horologium.wear

import androidx.compose.runtime.setValue
import androidx.compose.runtime.getValue
import androidx.compose.foundation.layout.offset
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import com.lutor.horologium.shared.T
import com.lutor.horologium.shared.clockFormatterPadded
import com.lutor.horologium.shared.dayLong
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Pause
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material.icons.outlined.Alarm
import androidx.compose.material.icons.outlined.Delete
import androidx.compose.material.icons.outlined.Edit
import androidx.compose.material.icons.outlined.HourglassEmpty
import androidx.compose.material.icons.outlined.Public
import androidx.compose.material.icons.outlined.Timer
import androidx.compose.material.icons.outlined.VolumeUp
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.wear.compose.foundation.lazy.ScalingLazyColumn
import androidx.wear.compose.foundation.lazy.ScalingLazyListScope
import androidx.wear.compose.foundation.lazy.items
import androidx.wear.compose.foundation.lazy.rememberScalingLazyListState
import androidx.wear.compose.material3.AppScaffold
import androidx.wear.compose.material3.Button
import androidx.wear.compose.material3.ButtonDefaults
import androidx.wear.compose.material3.Icon
import androidx.wear.compose.material3.ListHeader
import androidx.wear.compose.material3.MaterialTheme
import androidx.wear.compose.material3.ScreenScaffold
import androidx.wear.compose.material3.SplitSwitchButton
import androidx.wear.compose.material3.SwitchButton
import androidx.wear.compose.material3.Text
import androidx.wear.compose.material3.TimePicker
import androidx.wear.compose.material3.TimePickerType
import androidx.wear.compose.navigation.SwipeDismissableNavHost
import androidx.wear.compose.navigation.composable
import androidx.wear.compose.navigation.rememberSwipeDismissableNavController
import com.lutor.horologium.shared.Alarm
import com.lutor.horologium.shared.Scheduler
import com.lutor.horologium.shared.StopwatchLogic
import com.lutor.horologium.shared.Store
import com.lutor.horologium.shared.SyncManager
import com.lutor.horologium.shared.TimerLogic
import com.lutor.horologium.shared.Tones
import com.lutor.horologium.shared.Vib
import com.lutor.horologium.shared.fmtTimer
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import java.time.Instant
import java.time.LocalTime
import java.time.ZoneId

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
    AppScaffold {
        SwipeDismissableNavHost(navController = nav, startDestination = "home") {
            composable("home") { Home(nav::navigate) }
            composable("detail/{id}") { b -> Detail(b.arguments?.getString("id") ?: "", nav::navigate) { nav.popBackStack() } }
            composable("time/{id}") { b -> SetTime(b.arguments?.getString("id") ?: "new") { id -> nav.navigate("days/$id") } }
            composable("days/{id}") { b -> SetDays(b.arguments?.getString("id") ?: "") { id -> nav.navigate("saved/$id") { popUpTo("home") } } }
            composable("saved/{id}") { b -> Saved(b.arguments?.getString("id") ?: "") { nav.popBackStack("home", false) } }
            composable("tone") { ToneVib() }
            composable("world") { World() }
            composable("timer") { TimerW() }
            composable("stopwatch") { StopwatchW() }
        }
    }
    // Sprachbefehl „Timer …“ / „Timer anzeigen“ öffnet direkt den Timer
    val target = WearMainActivity.openTab.value
    androidx.compose.runtime.LaunchedEffect(target) {
        if (target != null) {
            WearMainActivity.openTab.value = null
            nav.popBackStack("home", false)
            if (target != "home") nav.navigate(target)
        }
    }
}

// Zwischenspeicher für einen neuen, noch nicht gespeicherten Wecker
private object Draft { var alarm: Alarm? = null }

@Composable
private fun WList(content: ScalingLazyListScope.() -> Unit) {
    val st = rememberScalingLazyListState()
    ScreenScaffold(scrollState = st) { pad ->
        ScalingLazyColumn(state = st, contentPadding = pad, modifier = Modifier.fillMaxSize(), content = content)
    }
}

@Composable
private fun NavButton(icon: ImageVector, label: String, onClick: () -> Unit) =
    Button(onClick = onClick, modifier = Modifier.fillMaxWidth(), colors = ButtonDefaults.filledTonalButtonColors(),
        icon = { Icon(icon, null) }, label = { Text(label) })

@Composable
fun Home(go: (String) -> Unit) {
    val ctx = LocalContext.current
    val store = Store.get(ctx)
    val all by store.alarmsAll.collectAsStateWithLifecycle()
    val sync by store.sync.collectAsStateWithLifecycle()
    val alarms = store.visibleAlarms(all)
    val scope = rememberCoroutineScope()
    var busy by remember { mutableStateOf(false) }
    WList {
        item { ListHeader { Text(T("Wecker")) } }
        // Ohne Benachrichtigungs-Erlaubnis erscheint beim Klingeln nichts zum Ausschalten
        if (android.os.Build.VERSION.SDK_INT >= 33 && ctx.checkSelfPermission(android.Manifest.permission.POST_NOTIFICATIONS) != android.content.pm.PackageManager.PERMISSION_GRANTED) item {
            Button(onClick = { runCatching { ctx.startActivity(android.content.Intent(android.provider.Settings.ACTION_APP_NOTIFICATION_SETTINGS)
                .putExtra(android.provider.Settings.EXTRA_APP_PACKAGE, ctx.packageName).addFlags(android.content.Intent.FLAG_ACTIVITY_NEW_TASK)) } },
                modifier = Modifier.fillMaxWidth(), colors = ButtonDefaults.buttonColors(containerColor = W.warnBg, contentColor = W.warnFg),
                label = { Text(T("Benachrichtigungen erlauben"), maxLines = 2) })
        }
        // Ohne „Vollbild-Benachrichtigungen“ kann der Klingel-Bildschirm nicht von selbst erscheinen
        if (android.os.Build.VERSION.SDK_INT >= 34 && !ctx.getSystemService(android.app.NotificationManager::class.java).canUseFullScreenIntent()) item {
            Button(onClick = { runCatching { ctx.startActivity(android.content.Intent(android.provider.Settings.ACTION_MANAGE_APP_USE_FULL_SCREEN_INTENT)
                .setData(android.net.Uri.parse("package:" + ctx.packageName)).addFlags(android.content.Intent.FLAG_ACTIVITY_NEW_TASK)) } },
                modifier = Modifier.fillMaxWidth(), colors = ButtonDefaults.buttonColors(containerColor = W.warnBg, contentColor = W.warnFg),
                label = { Text(T("Vollbild für Wecker erlauben"), maxLines = 2) })
        }
        if (sync.failed) item {
            Button(onClick = { busy = true; scope.launch { SyncManager.syncNowAndWait(ctx); busy = false } }, modifier = Modifier.fillMaxWidth(),
                colors = ButtonDefaults.buttonColors(containerColor = W.warnBg, contentColor = W.warnFg),
                icon = { Icon(Icons.Filled.Refresh, null) }, label = { Text(if (busy) T("Verbinde …") else T("Jetzt synchronisieren?")) })
        }
        item {
            Button(onClick = { Draft.alarm = null; go("time/new") }, modifier = Modifier.fillMaxWidth(),
                icon = { Icon(Icons.Filled.Add, null) }, label = { Text(T("Neuer Wecker")) })
        }
        items(alarms, key = { it.id }) { a ->
            val unsynced = sync.failed && a.id in sync.pendingAlarmIds
            SwipeDelete(onDelete = { store.delete(a.id) }) {
                SplitSwitchButton(
                    checked = a.enabled,
                    onCheckedChange = { store.setEnabled(a.id, it) },
                    toggleContentDescription = T("Wecker %s an oder aus", a.timeText),
                    onContainerClick = { go("detail/${a.id}") },
                    modifier = Modifier.fillMaxWidth(),
                    label = { Text(a.timeText, fontSize = 24.sp, fontWeight = FontWeight.ExtraBold) },
                    secondaryLabel = {
                        if (unsynced) Text(T("Noch nicht synchronisiert"), color = W.warnFg)
                        else Text((if (a.name.isNotBlank()) a.name + " · " else "") + Scheduler.daysText(a.days))
                    },
                )
            }
        }
        item { Spacer(Modifier.height(6.dp)) }
        item { NavButton(Icons.Outlined.Public, T("Weltzeit")) { go("world") } }
        item { NavButton(Icons.Outlined.HourglassEmpty, T("Timer")) { go("timer") } }
        item { NavButton(Icons.Outlined.Timer, T("Stoppuhr")) { go("stopwatch") } }
        item { NavButton(Icons.Outlined.VolumeUp, T("Ton & Vibration")) { go("tone") } }
    }
}

@Composable
fun Detail(id: String, go: (String) -> Unit, back: () -> Unit) {
    val ctx = LocalContext.current
    val store = Store.get(ctx)
    val all by store.alarmsAll.collectAsStateWithLifecycle()
    val a = all.firstOrNull { it.id == id && !it.deleted } ?: run { LaunchedEffect(Unit) { back() }; return }
    WList {
        item { Text(a.name.ifBlank { T("Wecker") }, color = MaterialTheme.colorScheme.primary, fontWeight = FontWeight.ExtraBold, fontSize = 14.sp) }
        item { Text(a.timeText, fontSize = 52.sp, fontWeight = FontWeight.ExtraBold) }
        item {
            Text(Scheduler.daysText(a.days) + " · " + if (a.watchRing) T("Ton + Vibration (%s)", Vib.label(a.watchVibration)) else T("Nur Vibration (%s)", Vib.label(a.watchVibration)),
                color = W.muted, fontSize = 13.sp, textAlign = TextAlign.Center)
        }
        item {
            SwitchButton(checked = a.enabled, onCheckedChange = { store.setEnabled(a.id, it) }, modifier = Modifier.fillMaxWidth(), label = { Text(T("Aktiv")) })
        }
        item {
            Button(onClick = { Draft.alarm = a; go("time/${a.id}") }, modifier = Modifier.fillMaxWidth(),
                icon = { Icon(Icons.Outlined.Edit, null) }, label = { Text(T("Bearbeiten")) })
        }
        item {
            Button(onClick = { store.delete(a.id); back() }, modifier = Modifier.fillMaxWidth(),
                colors = ButtonDefaults.filledTonalButtonColors(contentColor = Color(0xFFFFB4A8)),
                icon = { Icon(Icons.Outlined.Delete, null) }, label = { Text(T("Löschen")) })
        }
    }
}

@Composable
fun SetTime(id: String, next: (String) -> Unit) {
    val ctx = LocalContext.current
    val store = Store.get(ctx)
    val base = Draft.alarm ?: store.alarm(id) ?: store.newAlarm(7, 0).copy(days = setOf(1, 2, 3, 4, 5))
    TimePicker(
        initialTime = LocalTime.of(base.hour, base.minute),
        onTimePicked = { t ->
            val a = base.copy(hour = t.hour, minute = t.minute)
            Draft.alarm = a
            next(a.id)
        },
        timePickerType = TimePickerType.HoursMinutes24H,
    )
}

@Composable
fun SetDays(id: String, done: (String) -> Unit) {
    val ctx = LocalContext.current
    val store = Store.get(ctx)
    var a by remember { mutableStateOf(Draft.alarm ?: store.alarm(id) ?: store.newAlarm(7, 0)) }
    WList {
        item { ListHeader { Text(T("Tage · %s", a.timeText)) } }
        items((1..7).toList()) { d ->
            SwitchButton(checked = d in a.days, onCheckedChange = { a = a.copy(days = if (it) a.days + d else a.days - d) },
                modifier = Modifier.fillMaxWidth(), label = { Text(dayLong(d)) })
        }
        item {
            Button(onClick = {
                val save = a.copy(enabled = true, name = a.name.ifBlank { if (store.alarm(a.id) == null) "" else a.name })
                store.upsert(save); Draft.alarm = null; done(save.id)
            }, modifier = Modifier.fillMaxWidth(), icon = { Icon(Icons.Filled.Check, null) }, label = { Text(T("Speichern")) })
        }
    }
}

/** Bestätigung nach dem Speichern – mit Hinweis, falls die erste Übertragung scheitert. */
@Composable
fun Saved(id: String, close: () -> Unit) {
    val ctx = LocalContext.current
    val store = Store.get(ctx)
    val a = store.alarm(id)
    var state by remember { mutableStateOf(0) } // 0 = prüfe, 1 = ok, 2 = fehlgeschlagen
    val scope = rememberCoroutineScope()
    LaunchedEffect(Unit) {
        state = if (SyncManager.pushNow(ctx)) 1 else 2
        if (state == 1) { delay(1800); close() }
    }
    Column(Modifier.fillMaxSize().padding(horizontal = 30.dp), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.Center) {
        if (state != 2) Box(Modifier.size(48.dp).clip(CircleShape).background(W.okBg), contentAlignment = Alignment.Center) { Icon(Icons.Filled.Check, null, tint = W.okFg) }
        Text(a?.timeText ?: "", fontSize = 44.sp, fontWeight = FontWeight.ExtraBold, color = MaterialTheme.colorScheme.primary)
        Text("${Scheduler.daysText(a?.days ?: emptySet())} · " + if (state == 2) T("auf der Watch gespeichert") else "gespeichert", color = W.muted, fontSize = 12.sp, textAlign = TextAlign.Center)
        if (state == 2) {
            Spacer(Modifier.height(8.dp))
            Column(Modifier.clip(RoundedCornerShape(22.dp)).background(W.warnBg).padding(10.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(Icons.Filled.Warning, null, tint = W.warnFg, modifier = Modifier.size(14.dp)); Spacer(Modifier.width(4.dp))
                    Text(T("Nicht aufs Handy übertragen"), color = W.warnFg, fontSize = 12.sp, fontWeight = FontWeight.Bold)
                }
                Spacer(Modifier.height(6.dp))
                Button(onClick = { scope.launch { if (SyncManager.syncNowAndWait(ctx)) { state = 1; delay(1200); close() } } },
                    colors = ButtonDefaults.buttonColors(containerColor = W.warnFg, contentColor = W.warnBg),
                    label = { Text(T("Jetzt synchronisieren"), fontSize = 12.sp) })
            }
            Text(T("Der Wecker klingelt trotzdem."), color = W.muted, fontSize = 11.sp)
        }
    }
}

@Composable
fun ToneVib() {
    val ctx = LocalContext.current
    val store = Store.get(ctx)
    val (ring, asc, vib) = remember { store.watchDefaults() }.let { Triple(mutableStateOf(it.first), mutableStateOf(it.second), mutableStateOf(it.third)) }
    WList {
        item { ListHeader { Text(T("Ton & Vibration")) } }
        item { SwitchButton(ring.value, { ring.value = it; store.setWatchDefaults(ring = it) }, Modifier.fillMaxWidth(), label = { Text(T("Klingeln")) }, secondaryLabel = { Text(T("Systemton der Watch")) }) }
        item { SwitchButton(asc.value, { asc.value = it; store.setWatchDefaults(ascending = it) }, Modifier.fillMaxWidth(), label = { Text(T("Ansteigend")) }, secondaryLabel = { Text(T("Ton und Vibration werden stärker")) }) }
        item { ListHeader { Text(T("Vibration")) } }
        items((0..2).toList()) { v ->
            Button(onClick = { vib.value = v; store.setWatchDefaults(vibration = v) }, modifier = Modifier.fillMaxWidth(),
                colors = if (vib.value == v) ButtonDefaults.buttonColors() else ButtonDefaults.filledTonalButtonColors(),
                label = { Text(Vib.label(v)) })
        }
        item { Text(T("Gilt für alle Wecker auf der Watch"), color = W.muted, fontSize = 11.sp, textAlign = TextAlign.Center) }
    }
}

@Composable
fun World() {
    val ctx = LocalContext.current
    val cities by Store.get(ctx).cities.collectAsStateWithLifecycle()
    var now by remember { mutableStateOf(Instant.now()) }
    LaunchedEffect(Unit) { while (true) { delay(15_000); now = Instant.now() } }
    val f = clockFormatterPadded()
    WList {
        item { ListHeader { Text(T("Weltzeit")) } }
        items(cities.cities) { c ->
            val t = now.atZone(ZoneId.of(c.zone))
            val diff = (t.offset.totalSeconds - now.atZone(ZoneId.systemDefault()).offset.totalSeconds) / 3600.0
            Row(Modifier.fillMaxWidth().clip(RoundedCornerShape(24.dp)).background(W.surf).padding(horizontal = 16.dp, vertical = 8.dp), verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f)) {
                    Text(c.name, fontWeight = FontWeight.Bold, fontSize = 14.sp)
                    Text(T("%s Std.", (if (diff >= 0) "+" else "−") + (if (diff % 1.0 == 0.0) "${kotlin.math.abs(diff).toInt()}" else "%.1f".format(kotlin.math.abs(diff)))), color = W.muted, fontSize = 11.sp)
                }
                Text(f.format(t), fontWeight = FontWeight.ExtraBold, fontSize = 22.sp)
            }
        }
        if (cities.cities.isEmpty()) item { Text(T("Städte fügst du am Handy hinzu."), color = W.muted, textAlign = TextAlign.Center) }
    }
}

@Composable
fun TimerW() {
    val ctx = LocalContext.current
    val s by TimerLogic.state.collectAsStateWithLifecycle()
    var tick by remember { mutableLongStateOf(System.currentTimeMillis()) }
    LaunchedEffect(s.running) { while (s.running) { tick = System.currentTimeMillis(); delay(250) } }
    val left = s.left(tick)
    val frac = (left.toFloat() / s.totalMs.coerceAtLeast(1)).coerceIn(0f, 1f)
    val acc = MaterialTheme.colorScheme.primary
    Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
        Canvas(Modifier.fillMaxSize().padding(6.dp)) {
            val st = Stroke(10.dp.toPx(), cap = StrokeCap.Round)
            drawArc(Color(0xFF252B40), 0f, 360f, false, style = st)
            drawArc(acc, -90f, 360f * frac, false, style = st)
        }
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            Text(s.label, color = W.muted, fontSize = 13.sp, fontWeight = FontWeight.Bold)
            Text(fmtTimer(left), fontSize = 46.sp, fontWeight = FontWeight.ExtraBold)
            Text(T("von %s", fmtTimer(s.totalMs)), color = W.muted, fontSize = 12.sp)
            Spacer(Modifier.height(8.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                if (!s.running && !s.paused) {
                    Button(onClick = { TimerLogic.setTotal(ctx, (s.totalMs - 60_000L).coerceAtLeast(60_000L)) }, colors = ButtonDefaults.filledTonalButtonColors(), label = { Text("−1") })
                    Button(onClick = { TimerLogic.setTotal(ctx, s.totalMs + 60_000L) }, colors = ButtonDefaults.filledTonalButtonColors(), label = { Text("+1") })
                } else Button(onClick = { TimerLogic.addMinute(ctx) }, colors = ButtonDefaults.filledTonalButtonColors(), label = { Text(T("+1 Min.")) })
                Button(onClick = { if (s.running) TimerLogic.pause(ctx) else TimerLogic.start(ctx) },
                    icon = { Icon(if (s.running) Icons.Filled.Pause else Icons.Filled.PlayArrow, if (s.running) T("Pause") else T("Start")) }, label = {})
            }
            if (s.running || s.paused) Button(onClick = { TimerLogic.reset(ctx) }, colors = ButtonDefaults.childButtonColors(), label = { Text(T("Reset")) })
        }
    }
}

@Composable
fun StopwatchW() {
    val ctx = LocalContext.current
    LaunchedEffect(Unit) { StopwatchLogic.load(ctx) }
    val s by StopwatchLogic.state.collectAsStateWithLifecycle()
    var tick by remember { mutableLongStateOf(android.os.SystemClock.elapsedRealtime()) }
    LaunchedEffect(s.running) { while (s.running) { tick = android.os.SystemClock.elapsedRealtime(); delay(100) } }
    val el = s.elapsed(if (s.running) tick else android.os.SystemClock.elapsedRealtime())
    Column(Modifier.fillMaxSize(), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.Center) {
        Text(T("Stoppuhr"), color = W.muted, fontSize = 13.sp, fontWeight = FontWeight.Bold)
        Text(StopwatchLogic.fmt(el), fontSize = 40.sp, fontWeight = FontWeight.ExtraBold, color = MaterialTheme.colorScheme.primary)
        if (s.laps.isNotEmpty()) {
            val last = s.laps.last() - (s.laps.getOrNull(s.laps.size - 2) ?: 0L)
            Text(T("Runde %d", s.laps.size) + " · " + StopwatchLogic.fmt(last), color = W.muted, fontSize = 12.sp)
        }
        Spacer(Modifier.height(10.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Button(onClick = { if (s.running) StopwatchLogic.lap(ctx) else StopwatchLogic.reset(ctx) }, colors = ButtonDefaults.filledTonalButtonColors(),
                label = { Text(if (s.running || el == 0L) T("Runde") else T("Reset")) })
            Button(onClick = { StopwatchLogic.toggle(ctx) }, label = { Text(if (s.running) T("Pause") else T("Start")) })
        }
    }
}

@Suppress("unused") private val unusedAlarmIcon = Icons.Outlined.Alarm


/** Zur Seite wischen (links oder rechts) löscht den Wecker – auch auf der Watch. */
@Composable
fun SwipeDelete(onDelete: () -> Unit, content: @Composable () -> Unit) {
    val scope = rememberCoroutineScope()
    val offset = remember { androidx.compose.animation.core.Animatable(0f) }
    var width by remember { mutableStateOf(1) }
    Box(Modifier.fillMaxWidth().onSizeChanged { width = it.width }) {
        if (offset.value != 0f) Box(Modifier.matchParentSize().clip(androidx.compose.foundation.shape.RoundedCornerShape(26.dp)).background(W.del),
            contentAlignment = if (offset.value > 0) Alignment.CenterStart else Alignment.CenterEnd) {
            Icon(Icons.Outlined.Delete, T("Wecker löschen"), tint = Color.White, modifier = Modifier.padding(horizontal = 18.dp))
        }
        Box(Modifier.offset { androidx.compose.ui.unit.IntOffset(offset.value.toInt(), 0) }
            .pointerInput(Unit) {
                detectHorizontalDragGestures(
                    onDragEnd = {
                        scope.launch {
                            if (kotlin.math.abs(offset.value) > width * 0.4f) {
                                offset.animateTo(if (offset.value > 0) width.toFloat() else -width.toFloat()); onDelete(); offset.snapTo(0f)
                            } else offset.animateTo(0f)
                        }
                    },
                    onDragCancel = { scope.launch { offset.animateTo(0f) } },
                ) { change, drag -> change.consume(); scope.launch { offset.snapTo(offset.value + drag) } }
            }) { content() }
    }
}
