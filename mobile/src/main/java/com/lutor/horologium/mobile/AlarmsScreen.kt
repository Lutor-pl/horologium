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
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.SnackbarDuration
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.SnackbarResult
import androidx.compose.material3.SwipeToDismissBox
import androidx.compose.material3.SwipeToDismissBoxValue
import androidx.compose.material3.rememberSwipeToDismissBoxState
import androidx.compose.material.icons.outlined.Alarm
import androidx.compose.ui.graphics.Color
import com.lutor.horologium.shared.durText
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
    var busy by remember { mutableStateOf(false) }
    val scope = rememberCoroutineScope()
    val snack = remember { SnackbarHostState() }

    BoxWithConstraints(Modifier.fillMaxSize().windowInsetsPadding(WindowInsets.safeDrawing)) {
        val wide = maxWidth > 640.dp
        Column(Modifier.fillMaxSize().padding(horizontal = if (wide) 24.dp else 16.dp, vertical = 8.dp)) {
            // Kopfzeile: Überschrift „Wecker“ nur, wenn es noch gar keine Wecker gibt.
            Row(Modifier.fillMaxWidth().padding(start = 4.dp), verticalAlignment = Alignment.CenterVertically) {
                Box(Modifier.weight(1f)) {
                    when {
                        alarms.isEmpty() -> ScreenTitle(T("Wecker"))
                        next != null -> Text(T("Wecker in %s", durText(java.time.Duration.between(now, next.second).toMinutes().coerceAtLeast(0) + 1)),
                            color = signalOrange(), fontSize = 18.sp, fontWeight = FontWeight.Bold)
                        else -> Text(T("Kein Wecker aktiv"), color = cs.onSurfaceVariant, fontSize = 18.sp, fontWeight = FontWeight.Bold)
                    }
                }
                IconButton(onClick = onSettings) { Icon(Icons.Outlined.Settings, T("Einstellungen")) }
            }
            if (sync.failed) Box(Modifier.padding(vertical = 6.dp)) {
                SyncFailedBanner(busy = busy, onSync = { busy = true; scope.launch { SyncManager.syncNowAndWait(ctx); busy = false } })
            }
            Spacer(Modifier.height(8.dp))
            if (alarms.isEmpty()) {
                Column(Modifier.fillMaxWidth().weight(1f), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.Center) {
                    Icon(Icons.Outlined.Alarm, null, Modifier.size(64.dp), tint = cs.onSurfaceVariant.copy(alpha = 0.5f))
                    Spacer(Modifier.height(12.dp))
                    Text(T("Noch keine Wecker. Tippe auf +, um einen hinzuzufügen."), color = cs.onSurfaceVariant, textAlign = androidx.compose.ui.text.style.TextAlign.Center)
                }
            } else {
                LazyColumn(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(10.dp), contentPadding = PaddingValues(bottom = 96.dp)) {
                    items(alarms, key = { it.id }) { a ->
                        SwipeAlarm(a, onDelete = {
                            store.delete(a.id)
                            scope.launch {
                                val r = snack.showSnackbar(T("Wecker gelöscht"), actionLabel = T("Rückgängig"), duration = SnackbarDuration.Short)
                                if (r == SnackbarResult.ActionPerformed) store.upsert(a.copy(updatedAt = System.currentTimeMillis()))
                            }
                        }) {
                            AlarmCard(a, unsynced = sync.failed && a.id in sync.pendingAlarmIds,
                                onEnabled = { store.setEnabled(a.id, it) }, onClick = { onEdit(a.id) })
                        }
                    }
                }
            }
        }
        SnackbarHost(snack, Modifier.align(Alignment.BottomCenter).padding(bottom = 90.dp))
        FloatingActionButton(
            onClick = { onEdit(null) },
            modifier = Modifier.align(Alignment.BottomEnd).padding(18.dp),
            containerColor = cs.primary, contentColor = cs.onPrimary, shape = RoundedCornerShape(20.dp),
        ) { Icon(Icons.Filled.Add, T("Wecker hinzufügen")) }
    }
}

/** Orange für „Nächster Wecker in …“ – passend zum orangen Minutenzeiger im Icon. */
@Composable
fun signalOrange(): Color = if (isDark()) Color(0xFFF5A04A) else Color(0xFFB45309)

/** Zur Seite wischen (links oder rechts) löscht den Wecker. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun SwipeAlarm(a: Alarm, onDelete: () -> Unit, content: @Composable () -> Unit) {
    val state = rememberSwipeToDismissBoxState(confirmValueChange = { v ->
        if (v != SwipeToDismissBoxValue.Settled) { onDelete(); true } else false
    }, positionalThreshold = { it * 0.35f })
    SwipeToDismissBox(state, backgroundContent = {
        val left = state.dismissDirection == SwipeToDismissBoxValue.StartToEnd
        Row(Modifier.fillMaxSize().clip(RoundedCornerShape(24.dp)).background(cs.error).padding(horizontal = 24.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = if (left) Arrangement.Start else Arrangement.End) {
            Icon(Icons.Outlined.Delete, null, tint = cs.onError)
            Spacer(Modifier.width(8.dp))
            Text(T("Löschen"), color = cs.onError, fontWeight = FontWeight.Bold)
        }
    }) { content() }
}

@Composable
fun AlarmCard(a: Alarm, unsynced: Boolean, onEnabled: (Boolean) -> Unit, onClick: () -> Unit) {
    val on = a.enabled
    val bg = if (on) cs.primaryContainer else cs.surfaceContainer
    val fg = if (on) cs.onPrimaryContainer else cs.onSurface
    val muted = if (on) cs.onPrimaryContainer.copy(alpha = 0.8f) else cs.onSurfaceVariant
    Row(
        Modifier.fillMaxWidth().clip(RoundedCornerShape(22.dp)).background(bg).clickable(onClick = onClick)
            .padding(start = 18.dp, end = 12.dp, top = 6.dp, bottom = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(Modifier.weight(1f)) {
            Text(a.timeText, fontSize = 40.sp, lineHeight = 46.sp, fontWeight = if (on) FontWeight.ExtraBold else FontWeight.Medium, color = fg)
            if (unsynced) WarnChip(T("Noch nicht synchronisiert"))
            else Row(verticalAlignment = Alignment.CenterVertically) {
                if (a.days.isEmpty()) Text(T("Einmalig"), fontSize = 13.sp, fontWeight = FontWeight.SemiBold, color = muted)
                else Row(horizontalArrangement = Arrangement.spacedBy(5.dp)) {
                    for (d in 1..7) {
                        val act = d in a.days
                        DayDot(Scheduler.dayShort(d).take(1), 22,
                            bg = if (act) (if (on) cs.onPrimaryContainer else cs.primary) else (if (on) cs.onPrimaryContainer.copy(alpha = 0.12f) else cs.surfaceContainerHighest),
                            fg = if (act) (if (on) cs.primaryContainer else cs.onPrimary) else muted)
                    }
                }
                // Name rechts neben den Tagen (spart eine Zeile)
                if (a.name.isNotBlank()) Text(" · " + a.name, fontSize = 13.sp, fontWeight = FontWeight.SemiBold, color = muted,
                    maxLines = 1, overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis, modifier = Modifier.padding(start = 6.dp))
            }
        }
        Switch(checked = on, onCheckedChange = onEnabled)
    }
}
