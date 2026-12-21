/*
 * Horologium – Wecker für Handy und Watch
 * © 2026 Lutor. Alle Rechte vorbehalten.
 */
package com.lutor.horologium.mobile

import android.app.NotificationManager
import android.content.Intent
import android.content.pm.PackageManager
import android.media.RingtoneManager
import android.net.Uri
import android.os.Build
import android.provider.Settings
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.lutor.horologium.shared.OwnTone
import com.lutor.horologium.shared.Scheduler
import com.lutor.horologium.shared.Store
import com.lutor.horologium.shared.T
import kotlinx.coroutines.launch

/** Einstellungen als eigene Seite (kommt von rechts; nach rechts wischen = zurück). */
@Composable
fun SettingsPage(onClose: () -> Unit) {
    val ctx = LocalContext.current
    val store = Store.get(ctx)
    val ui by store.ui.collectAsStateWithLifecycle()
    val tick = rememberTick()
    val scope = rememberCoroutineScope()
    var pick by remember { mutableStateOf<String?>(null) }      // "phone" | "watch" | "timer"
    var refresh by remember { mutableIntStateOf(0) }
    val version = remember { runCatching { ctx.packageManager.getPackageInfo(ctx.packageName, 0).versionName }.getOrNull() ?: "" }
    BackHandler { if (pick != null) pick = null else onClose() }

    // Systemton wählen (Android-Tonauswahl)
    var sysFor by remember { mutableStateOf<String?>(null) }
    val sysPicker = rememberLauncherForActivityResult(ActivityResultContracts.StartActivityForResult()) { r ->
        @Suppress("DEPRECATION") val uri: Uri? = r.data?.getParcelableExtra(RingtoneManager.EXTRA_RINGTONE_PICKED_URI)
        val target = sysFor; sysFor = null
        if (uri != null && target != null) {
            val title = runCatching { RingtoneManager.getRingtone(ctx, uri)?.getTitle(ctx) }.getOrNull()
            scope.launch {
                when (target) { "phone" -> Tones.setPhone(ctx, uri.toString(), title); "watch" -> Tones.setWatch(ctx, uri.toString(), title); else -> Tones.setTimer(ctx, uri.toString(), title) }
                refresh++
            }
        }
    }
    fun openSystem(target: String) {
        sysFor = target; pick = null
        sysPicker.launch(Intent(RingtoneManager.ACTION_RINGTONE_PICKER)
            .putExtra(RingtoneManager.EXTRA_RINGTONE_TYPE, RingtoneManager.TYPE_ALARM or RingtoneManager.TYPE_RINGTONE)
            .putExtra(RingtoneManager.EXTRA_RINGTONE_SHOW_SILENT, false)
            .putExtra(RingtoneManager.EXTRA_RINGTONE_TITLE, T("Systemtöne")))
    }

    Column(Modifier.fillMaxSize().background(hc.sheet).verticalScroll(rememberScrollState())) {
        Row(Modifier.fillMaxWidth().padding(start = 10.dp, top = 12.dp).heightIn(min = 48.dp), verticalAlignment = Alignment.CenterVertically) {
            Icon(Icons.AutoMirrored.Rounded.ArrowBack, T("Zurück"), tint = hc.mut, modifier = Modifier.size(44.dp).clip(CircleShape).tap(onClose).padding(10.dp))
            Text(T("Einstellungen"), color = hc.acc, fontSize = 16.sp, fontWeight = FontWeight.SemiBold, fontFamily = AppFont)
        }
        Sec(T("Aussehen"))
        CRow(T("Design")) {
            Row(horizontalArrangement = Arrangement.spacedBy(16.dp)) {
                for ((k, n) in listOf("sys" to T("System"), "light" to T("Hell"), "dark" to T("Dunkel")))
                    GlowText(n, UiMode.theme == k, modifier = Modifier.tap { UiMode.set(ctx, k); tick() }.padding(vertical = 6.dp))
            }
        }
        // Akzentfarbe: gilt für Handy und Uhr
        Column(Modifier.fillMaxWidth().padding(horizontal = 24.dp, vertical = 14.dp)) {
            Row(Modifier.fillMaxWidth()) {
                Text(T("Akzentfarbe"), color = hc.fg, fontSize = 16.sp, fontFamily = AppFont, modifier = Modifier.weight(1f))
                Text(if (ui.accentKey == "sys") T("Systemfarbe") else T(ACCENTS.firstOrNull { it.key == ui.accentKey }?.label ?: "Orange"), color = hc.acc, fontSize = 15.sp, fontFamily = AppFont)
            }
            Gap(12)
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                for (a in ACCENTS) {
                    val on = ui.accentKey == a.key; val c = Color(a.dark)
                    Box(Modifier.size(16.dp).scale(if (on) 1.35f else 1f)
                        .then(if (on) Modifier.shadow(8.dp, CircleShape, ambientColor = c, spotColor = c) else Modifier)
                        .clip(CircleShape).background(c.copy(alpha = if (on) 1f else 0.75f)).tap {
                            store.setAccent(a.key, a.dark); tick()
                            android.widget.Toast.makeText(ctx, T("Uhr wird auch %s", T(a.label)), android.widget.Toast.LENGTH_SHORT).show()
                        })
                }
                Box(Modifier.weight(1f))
                GlowText(T("Systemfarbe"), ui.accentKey == "sys", modifier = Modifier.tap {
                    store.setAccent("sys", systemAccent(ctx, true).toArgb().toLong() and 0xFFFFFFFFL); tick()
                })
            }
        }
        androidx.compose.material3.HorizontalDivider(color = hc.line)
        // Ohne Smartwatch: kein Abgleich, keine Hinweise, kein Schlaf aus Google Health
        var watchOn by remember { mutableStateOf(com.lutor.horologium.shared.WatchPref.on(ctx)) }
        Sec(T("Smartwatch"))
        CRow(T("Mit Smartwatch abgleichen")) {
            Row(horizontalArrangement = Arrangement.spacedBy(16.dp)) {
                for ((v, n) in listOf(true to T("An"), false to T("Aus")))
                    GlowText(n, watchOn == v, modifier = Modifier.tap { com.lutor.horologium.shared.WatchPref.set(ctx, v); watchOn = v; tick() }.padding(vertical = 6.dp))
            }
        }
        if (!watchOn) Text(T("Wecker bleiben nur auf diesem Handy. Schlafwerte aus Google Health werden nicht übernommen."),
            color = hc.mut, fontSize = 13.sp, fontFamily = AppFont, modifier = Modifier.padding(horizontal = 24.dp, vertical = 10.dp))
        Sec(T("Töne"))
        key(refresh) {
            CRow(T("Wecker am Handy"), Tones.phoneTitle(ctx), accent = Tones.phone(ctx) == OwnTone.HEART, onClick = { pick = "phone" })
            if (watchOn) CRow(T("Wecker auf der Uhr"), Tones.watchTitle(ctx), accent = Tones.watch(ctx) == Tones.WATCH_SAME, onClick = { pick = "watch" })
            CRow(T("Timer"), Tones.timerTitle(ctx), onClick = { pick = "timer" })
        }
        // System: nur, was noch fehlt
        val needExact = !Scheduler.canExact(ctx)
        val needFull = Build.VERSION.SDK_INT >= 34 && !ctx.getSystemService(NotificationManager::class.java).canUseFullScreenIntent()
        Sec(T("System"))
        if (needExact) CRow(T("Genaue Wecker erlauben"), onClick = { ctx.startActivity(Intent(Settings.ACTION_REQUEST_SCHEDULE_EXACT_ALARM, Uri.parse("package:" + ctx.packageName))) })
        if (needFull) CRow(T("Wecker im Vollbild anzeigen"), onClick = { ctx.startActivity(Intent(Settings.ACTION_MANAGE_APP_USE_FULL_SCREEN_INTENT, Uri.parse("package:" + ctx.packageName))) })
        CRow(T("Benachrichtigungen"), onClick = { ctx.startActivity(Intent(Settings.ACTION_APP_NOTIFICATION_SETTINGS).putExtra(Settings.EXTRA_APP_PACKAGE, ctx.packageName)) })
        OtherClockAppsC()
        Sec(T("Über"))
        CRow("Horologium", "© 2026 Lutor")
        CRow(T("Version"), version)
        Gap(30)
    }
    pick?.let { target -> TonePickSheet(target, refresh, onSystem = { com.lutor.horologium.shared.TonePreview.stop(); openSystem(target) },
        onClose = { com.lutor.horologium.shared.TonePreview.stop(); pick = null }) { v ->
        scope.launch {
            when (target) { "phone" -> Tones.setPhone(ctx, v, OwnTone.title(v)); "watch" -> Tones.setWatch(ctx, v, OwnTone.title(v)); else -> Tones.setTimer(ctx, v, OwnTone.title(v)) }
            refresh++
        }
        tick(); Tones.preview(ctx, if (v == Tones.WATCH_SAME) Tones.phone(ctx) else v)
    } }
}

@Composable
private fun key(k: Int, content: @Composable () -> Unit) = androidx.compose.runtime.key(k) { content() }

/** Tonauswahl von unten: eigene Töne, „nur Vibration“, ganz unten „Systemtöne …“. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun TonePickSheet(target: String, refresh: Int, onSystem: () -> Unit, onClose: () -> Unit, onPick: (String) -> Unit) {
    val ctx = LocalContext.current
    val cur = remember(refresh) { when (target) { "phone" -> Tones.phone(ctx); "watch" -> Tones.watch(ctx); else -> Tones.timer(ctx) } }
    val opts = buildList {
        if (target == "watch") add(Tones.WATCH_SAME to T("wie am Handy"))
        add(OwnTone.HEART to T("Herzschlag"))
        if (target != "phone") add(Tones.NONE to T("nur Vibration"))
    }
    ModalBottomSheet(onDismissRequest = onClose, containerColor = hc.sheet, shape = RoundedCornerShape(topStart = 26.dp, topEnd = 26.dp)) {
        Column(Modifier.fillMaxWidth().padding(bottom = 24.dp)) {
            Text(when (target) { "phone" -> T("Wecker am Handy"); "watch" -> T("Wecker auf der Uhr"); else -> T("Timer") }.uppercase(),
                color = hc.mut, fontSize = 13.sp, fontWeight = FontWeight.Bold, fontFamily = AppFont, modifier = Modifier.padding(start = 24.dp, bottom = 6.dp))
            for ((v, label) in opts) Row(Modifier.fillMaxWidth().tap { onPick(v) }.padding(horizontal = 24.dp, vertical = 14.dp)) {
                GlowText(label, cur == v, 16.sp, Modifier.weight(1f))
                if (v == OwnTone.HEART) Text("Horologium", color = hc.mut, fontSize = 14.sp, fontFamily = AppFont)
            }
            val sysSel = cur != Tones.WATCH_SAME && cur != Tones.NONE && !OwnTone.isOwn(cur)
            Row(Modifier.fillMaxWidth().tap(onSystem).padding(horizontal = 24.dp, vertical = 14.dp)) {
                GlowText(T("Systemtöne …"), sysSel, 16.sp, Modifier.weight(1f))
                if (sysSel) Text(when (target) { "phone" -> Tones.phoneTitle(ctx); "watch" -> Tones.watchTitle(ctx); else -> Tones.timerTitle(ctx) }, color = hc.mut, fontSize = 14.sp, fontFamily = AppFont)
            }
        }
    }
}

/** Andere installierte Uhr-Apps – Abkürzung zum Deaktivieren (damit Sprachbefehle bei Horologium landen). */
@Composable
private fun OtherClockAppsC() {
    val ctx = LocalContext.current
    val apps = remember {
        val pm = ctx.packageManager
        val q = Intent(android.provider.AlarmClock.ACTION_SET_ALARM)
        val found = if (Build.VERSION.SDK_INT >= 33) pm.queryIntentActivities(q, PackageManager.ResolveInfoFlags.of(0)) else @Suppress("DEPRECATION") pm.queryIntentActivities(q, 0)
        found.map { it.activityInfo.packageName }.distinct().filter { it != ctx.packageName }
            .map { pkg -> pkg to runCatching { pm.getApplicationLabel(pm.getApplicationInfo(pkg, 0)).toString() }.getOrDefault(pkg) }
    }
    for ((pkg, label) in apps) CRow(T("%s deaktivieren", label), onClick = {
        ctx.startActivity(Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS, Uri.parse("package:$pkg")))
    })
}
