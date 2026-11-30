/*
 * Horologium – Wecker für Handy und Watch
 * © 2026 Lutor. Alle Rechte vorbehalten.
 */
package com.lutor.horologium.mobile

import com.lutor.horologium.shared.T
import androidx.compose.animation.animateContentSize
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.KeyboardArrowDown
import androidx.compose.material.icons.filled.KeyboardArrowUp
import androidx.compose.material.icons.outlined.Delete
import androidx.compose.material.icons.outlined.Edit
import androidx.compose.material.icons.outlined.Settings
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.FilledTonalIconButton
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.IconButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.lutor.horologium.shared.Alarm
import com.lutor.horologium.shared.Scheduler
import com.lutor.horologium.shared.Store
import com.lutor.horologium.shared.SyncManager
import com.lutor.horologium.shared.Vib
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import java.time.ZonedDateTime

@Composable
fun rememberNow(periodMs: Long = 15_000L): ZonedDateTime {
    var now by remember { mutableStateOf(ZonedDateTime.now()) }
    LaunchedEffect(periodMs) { while (true) { now = ZonedDateTime.now(); delay(periodMs) } }
    return now
}

@Composable
fun AlarmsScreen(onEdit: (String?) -> Unit, onSettings: () -> Unit) {
    val ctx = LocalContext.current
    val store = Store.get(ctx)
    val all by store.alarmsAll.collectAsStateWithLifecycle()
    val sync by store.sync.collectAsStateWithLifecycle()
    val alarms = store.visibleAlarms(all)
    val now = rememberNow()
    val next = Scheduler.nextAlarm(alarms)
    var expanded by remember { mutableStateOf<String?>(null) }
    var busy by remember { mutableStateOf(false) }
    var confirmDelete by remember { mutableStateOf<Alarm?>(null) }
    val scope = rememberCoroutineScope()

    BoxWithConstraints(Modifier.fillMaxSize().windowInsetsPadding(WindowInsets.safeDrawing)) {
        val wide = maxWidth > 640.dp
        val header: @Composable () -> Unit = {
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                ScreenTitle(T("Wecker"), Modifier.weight(1f))
                IconButton(onClick = onSettings) { Icon(Icons.Outlined.Settings, T("Einstellungen")) }
            }
        }
        val banner: @Composable () -> Unit = {
            if (sync.failed) SyncFailedBanner(busy = busy, onSync = {
                busy = true; scope.launch { SyncManager.syncNowAndWait(ctx); busy = false }
            })
        }
        val hero: @Composable (Modifier) -> Unit = { m ->
            if (next != null) NextAlarmHero(next.first, next.second, now, m)
            else Card(m.fillMaxWidth(), radius = 26) { Text(T("Kein Wecker aktiv"), style = MaterialTheme.typography.titleMedium, color = cs.onSurfaceVariant) }
        }
        val list: @Composable (Modifier) -> Unit = { m ->
            LazyColumn(m, verticalArrangement = Arrangement.spacedBy(10.dp), contentPadding = PaddingValues(bottom = 96.dp)) {
                items(alarms, key = { it.id }) { a ->
                    AlarmCard(
                        a = a,
                        expanded = expanded == a.id,
                        unsynced = sync.failed && a.id in sync.pendingAlarmIds,
                        onToggleExpand = { expanded = if (expanded == a.id) null else a.id },
                        onEnabled = { store.setEnabled(a.id, it) },
                        onEdit = { onEdit(a.id) },
                        onDelete = { confirmDelete = a },
                    )
                }
                if (alarms.isEmpty()) item {
                    Text(T("Noch keine Wecker. Tippe auf +, um einen hinzuzufügen."), color = cs.onSurfaceVariant, modifier = Modifier.padding(8.dp))
                }
            }
        }
        if (wide) {
            Row(Modifier.fillMaxSize().padding(horizontal = 24.dp, vertical = 16.dp), horizontalArrangement = Arrangement.spacedBy(20.dp)) {
                Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(14.dp)) { header(); banner(); hero(Modifier) }
                list(Modifier.width(340.dp).padding(top = 52.dp))
            }
        } else {
            Column(Modifier.fillMaxSize().padding(horizontal = 18.dp, vertical = 12.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                header(); banner(); hero(Modifier); list(Modifier.weight(1f))
            }
        }
        FloatingActionButton(
            onClick = { onEdit(null) },
            modifier = Modifier.align(Alignment.BottomEnd).padding(18.dp),
            containerColor = cs.primary, contentColor = cs.onPrimary, shape = RoundedCornerShape(20.dp),
        ) { Icon(Icons.Filled.Add, T("Wecker hinzufügen")) }
    }

    confirmDelete?.let { a ->
        AlertDialog(
            onDismissRequest = { confirmDelete = null },
            title = { Text(T("Wecker löschen?")) },
            text = { Text(T("%s wird auf Handy und Watch gelöscht.", "${a.name.ifBlank { T("Wecker") }} · ${a.timeText}")) },
            confirmButton = { Button(onClick = { store.delete(a.id); confirmDelete = null }) { Text(T("Löschen")) } },
            dismissButton = { TextButton(onClick = { confirmDelete = null }) { Text(T("Abbrechen")) } },
        )
    }
}

@Composable
fun NextAlarmHero(a: Alarm, at: ZonedDateTime, now: ZonedDateTime, modifier: Modifier = Modifier) {
    val dark = isDark()
    val bg = if (dark) cs.surfaceContainer else cs.primary
    val fg = if (dark) cs.onSurface else cs.onPrimary
    val time = if (dark) cs.primary else cs.onPrimary
    val muted = if (dark) cs.onSurfaceVariant else cs.onPrimary.copy(alpha = 0.85f)
    Card(modifier.fillMaxWidth(), color = bg, radius = 26, pad = PaddingValues(horizontal = 20.dp, vertical = 16.dp)) {
        Column {
            Text(T("Nächster Wecker · %s", Scheduler.untilText(at, now)) + (if (a.name.isNotBlank()) " · ${a.name}" else ""), color = muted, fontSize = 13.sp, fontWeight = FontWeight.SemiBold)
            Text(a.timeText, color = time, fontSize = 64.sp, fontWeight = FontWeight.ExtraBold, lineHeight = 68.sp)
            Spacer(Modifier.height(6.dp))
            if (dark) DayPills(a.days)
            else DayPills(a.days, onColor = cs.onPrimary, onText = cs.primary, offColor = cs.onPrimary.copy(alpha = 0.16f), offText = cs.onPrimary)
            if (a.days.isEmpty()) Text(T("Einmalig"), color = muted, fontSize = 13.sp, modifier = Modifier.padding(top = 6.dp))
        }
    }
}

@Composable
fun AlarmCard(a: Alarm, expanded: Boolean, unsynced: Boolean, onToggleExpand: () -> Unit, onEnabled: (Boolean) -> Unit, onEdit: () -> Unit, onDelete: () -> Unit) {
    val shape = RoundedCornerShape(if (expanded) 22.dp else 18.dp)
    Column(
        Modifier.fillMaxWidth().animateContentSize()
            .then(if (expanded) Modifier.border(BorderStroke(2.dp, cs.primary), shape) else Modifier)
            .clip(shape).background(cs.surfaceContainer).clickable(onClick = onToggleExpand)
            .padding(start = 18.dp, end = 8.dp, top = 10.dp, bottom = 10.dp),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) {
                if (a.name.isNotBlank()) Text(a.name, fontSize = 12.sp, fontWeight = FontWeight.Bold, color = if (expanded) cs.primary else cs.onSurfaceVariant)
                Text(a.timeText, fontSize = if (expanded) 40.sp else 26.sp, fontWeight = FontWeight.ExtraBold,
                    color = if (a.enabled) cs.onSurface else cs.onSurfaceVariant)
                if (unsynced) WarnChip(T("Noch nicht synchronisiert"))
                else if (!expanded) Text(Scheduler.daysText(a.days), fontSize = 12.sp, color = cs.onSurfaceVariant)
            }
            IconButton(onClick = onToggleExpand) {
                Icon(if (expanded) Icons.Filled.KeyboardArrowUp else Icons.Filled.KeyboardArrowDown, if (expanded) T("Zuklappen") else T("Aufklappen"), tint = cs.onSurfaceVariant)
            }
            Switch(checked = a.enabled, onCheckedChange = onEnabled, modifier = Modifier.padding(end = 6.dp))
        }
        if (expanded) {
            Spacer(Modifier.height(8.dp))
            DayPills(a.days)
            Spacer(Modifier.height(10.dp))
            InfoLine(T("Weckton"), (a.phoneToneTitle ?: T("Systemton")) + if (a.ascending) " · ansteigend" else "")
            InfoLine(T("Vibration"), Vib.label(a.vibration) + " · " + T("Schlummern %d Min.", a.snoozeMinutes))
            InfoLine(T("Watch"), if (a.watchRing) T("Ton + Vibration (%s)", Vib.label(a.watchVibration)) else T("Nur Vibration (%s)", Vib.label(a.watchVibration)))
            Spacer(Modifier.height(10.dp))
            Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.padding(end = 6.dp)) {
                Button(onClick = onEdit, modifier = Modifier.weight(1f).height(48.dp)) {
                    Icon(Icons.Outlined.Edit, null, Modifier.size(18.dp)); Spacer(Modifier.width(8.dp)); Text(T("Bearbeiten"))
                }
                Spacer(Modifier.width(8.dp))
                FilledTonalIconButton(onClick = onDelete, modifier = Modifier.size(48.dp),
                    colors = IconButtonDefaults.filledTonalIconButtonColors(contentColor = cs.error)) {
                    Icon(Icons.Outlined.Delete, T("Wecker löschen"))
                }
            }
        }
    }
}

@Composable
private fun InfoLine(k: String, v: String) {
    Row(Modifier.fillMaxWidth().padding(end = 8.dp, top = 2.dp)) {
        Text(k, fontSize = 13.sp, color = cs.onSurfaceVariant, modifier = Modifier.weight(1f))
        Text(v, fontSize = 13.sp, fontWeight = FontWeight.Bold)
    }
}

