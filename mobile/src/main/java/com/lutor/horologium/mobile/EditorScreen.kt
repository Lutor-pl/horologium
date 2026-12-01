/*
 * Horologium – Wecker für Handy und Watch
 * © 2026 Lutor. Alle Rechte vorbehalten.
 */
package com.lutor.horologium.mobile

import androidx.compose.runtime.setValue
import androidx.compose.runtime.getValue
import androidx.compose.foundation.basicMarquee
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.gestures.draggable
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.animation.togetherWith
import androidx.compose.material.icons.outlined.Info
import kotlin.math.roundToInt
import com.lutor.horologium.shared.T
import android.content.Intent
import android.media.RingtoneManager
import android.net.Uri
import android.provider.OpenableColumns
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material.icons.outlined.Delete
import androidx.compose.material.icons.outlined.Watch
import androidx.compose.material.icons.outlined.Notifications
import androidx.compose.material.icons.outlined.Vibration
import androidx.compose.material.icons.outlined.Snooze
import androidx.compose.material.icons.outlined.Search
import androidx.compose.material.icons.outlined.MusicNote
import androidx.compose.material.icons.filled.Add
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.automirrored.outlined.Label
import androidx.compose.material.icons.automirrored.outlined.VolumeUp
import androidx.compose.material.icons.automirrored.outlined.TrendingUp
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material3.IconButton
import androidx.compose.foundation.layout.heightIn
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledTonalIconButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Slider
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TextField
import androidx.compose.material3.TextFieldDefaults
import androidx.compose.material3.TimePicker
import androidx.compose.material3.rememberTimePickerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.produceState
import com.lutor.horologium.shared.HJson
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.lutor.horologium.shared.Alarm
import com.lutor.horologium.shared.Store
import com.lutor.horologium.shared.SyncManager
import com.lutor.horologium.shared.TonePreview
import com.lutor.horologium.shared.Vib
import kotlinx.coroutines.launch

private enum class Sub { NONE, TONE, WATCH_TONE, VOLUME }

private val AlarmSaver = androidx.compose.runtime.saveable.Saver<Alarm, String>(
    save = { HJson.encodeToString(Alarm.serializer(), it) },
    restore = { HJson.decodeFromString(Alarm.serializer(), it) },
)

/** Vorhören; weist darauf hin, wenn die Wecker-Lautstärke des Handys auf 0 steht. */
private fun preview(ctx: android.content.Context, uri: String?, volume: Int) {
    if (!TonePreview.play(ctx, uri, volumePct = volume))
        android.widget.Toast.makeText(ctx, T("Wecker-Lautstärke steht auf 0 – mit den Lautstärketasten erhöhen"), android.widget.Toast.LENGTH_LONG).show()
}

/** Ein Weckton des Handys aus dem RingtoneManager. */
private data class PhoneTone(val title: String, val uri: String)

/** Alle Wecktöne (und Klingeltöne) des Handys – direkt in der App, ohne die Systemauswahl. */
private fun loadPhoneTones(ctx: android.content.Context): List<PhoneTone> {
    val out = LinkedHashMap<String, PhoneTone>()
    for (type in intArrayOf(RingtoneManager.TYPE_ALARM, RingtoneManager.TYPE_RINGTONE)) {
        runCatching {
            val rm = RingtoneManager(ctx).apply { setType(type) }
            val c = rm.cursor
            while (c.moveToNext()) {
                val title = c.getString(RingtoneManager.TITLE_COLUMN_INDEX) ?: continue
                val uri = rm.getRingtoneUri(c.position)?.toString() ?: continue
                if (uri !in out) out[uri] = PhoneTone(title, uri)
            }
        }
    }
    return out.values.toList()
}

/**
 * Wecker bearbeiten als Fenster, das von unten bis knapp unter „Wecker in …“ hochfährt.
 * Untermenüs (Ton, Lautstärke, Watch) schieben sich im selben Fenster von rechts nach links herein.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun EditorSheet(id: String?, top: androidx.compose.ui.unit.Dp, onClose: () -> Unit) {
    val ctx = LocalContext.current
    val store = Store.get(ctx)
    val isNew = id == null || store.alarm(id) == null
    // rememberSaveable: Änderungen gehen nicht verloren, wenn Android die App beim Öffnen der Dateiauswahl neu aufbaut.
    var a by rememberSaveable(stateSaver = AlarmSaver) { mutableStateOf(id?.let { store.alarm(it) } ?: store.newAlarm(7, 0).copy(days = setOf(1, 2, 3, 4, 5))) }
    val original = rememberSaveable(stateSaver = AlarmSaver) { mutableStateOf(a) }.value
    var sub by rememberSaveable { mutableStateOf(Sub.NONE) }
    var pickTime by remember { mutableStateOf(false) }
    var savedSheet by remember { mutableStateOf(false) }
    var askDiscard by remember { mutableStateOf(false) }
    var editName by remember { mutableStateOf(false) }
    val scope = rememberCoroutineScope()
    val dirty = a != original

    BoxWithConstraints(Modifier.fillMaxSize()) {
        val panelH = with(androidx.compose.ui.platform.LocalDensity.current) { (maxHeight - top).toPx() }
        val offset = remember { androidx.compose.animation.core.Animatable(panelH) }
        LaunchedEffect(Unit) { offset.animateTo(0f, androidx.compose.animation.core.spring(dampingRatio = 0.9f, stiffness = 500f)) }
        val close: () -> Unit = {
            scope.launch { offset.animateTo(panelH, androidx.compose.animation.core.tween(220)); onClose() }
        }
        // Ungespeicherte Änderungen → erst nachfragen
        val tryClose: () -> Unit = {
            if (dirty) { scope.launch { offset.animateTo(0f) }; askDiscard = true } else close()
        }
        BackHandler { if (sub != Sub.NONE) sub = Sub.NONE else tryClose() }

        // Abgedunkelter Hintergrund; Antippen schließt
        val alpha = (0.55f * (1f - offset.value / panelH.coerceAtLeast(1f))).coerceIn(0f, 0.55f)
        Box(Modifier.fillMaxSize().background(Color.Black.copy(alpha = alpha))
            .clickable(interactionSource = remember { androidx.compose.foundation.interaction.MutableInteractionSource() }, indication = null) { tryClose() })

        val drag = androidx.compose.foundation.gestures.rememberDraggableState { d ->
            scope.launch { offset.snapTo((offset.value + d).coerceIn(0f, panelH)) }
        }
        Column(
            Modifier.fillMaxWidth().height(maxHeight - top).align(Alignment.BottomCenter)
                .offset { androidx.compose.ui.unit.IntOffset(0, offset.value.roundToInt()) }
                .clip(RoundedCornerShape(topStart = 32.dp, topEnd = 32.dp))
                .background(cs.surfaceContainer)
                .clickable(interactionSource = remember { androidx.compose.foundation.interaction.MutableInteractionSource() }, indication = null) {},
        ) {
            // Griff: nach unten ziehen schließt das Fenster
            Box(Modifier.fillMaxWidth().height(28.dp).draggable(drag, androidx.compose.foundation.gestures.Orientation.Vertical,
                onDragStopped = { v -> if (offset.value > panelH * 0.25f || v > 1800f) tryClose() else offset.animateTo(0f) }),
                contentAlignment = Alignment.Center) {
                Box(Modifier.width(40.dp).height(5.dp).clip(CircleShape).background(cs.outlineVariant))
            }
            androidx.compose.animation.AnimatedContent(
                targetState = sub,
                transitionSpec = {
                    if (targetState != Sub.NONE)
                        androidx.compose.animation.slideInHorizontally { it } togetherWith androidx.compose.animation.slideOutHorizontally { -it }
                    else
                        androidx.compose.animation.slideInHorizontally { -it } togetherWith androidx.compose.animation.slideOutHorizontally { it }
                },
                label = "sub",
                modifier = Modifier.fillMaxSize(),
            ) { s ->
                when (s) {
                    Sub.TONE -> PhoneToneScreen(a, { a = it }) { sub = Sub.NONE }
                    Sub.WATCH_TONE -> WatchToneScreen(a, { a = it }) { sub = Sub.NONE }
                    Sub.VOLUME -> VolumeScreen(a, { a = it }) { sub = Sub.NONE }
                    Sub.NONE -> EditorMain(a, { a = it }, showSave = isNew || dirty,
                        onSave = {
                            scope.launch {
                                // Die Watch nutzt immer denselben Ton wie das Handy – er wird beim Speichern übertragen.
                                var out = a.copy(enabled = true, watchSameAsPhone = true)
                                out = transferPhoneToneToWatch(ctx, out)
                                store.upsert(out)
                                val ok = SyncManager.pushNow(ctx)
                                if (ok) close() else { a = out; savedSheet = true }
                            }
                        },
                        onTime = { pickTime = true }, onName = { editName = true }, onSub = { sub = it })
                }
            }
        }
    }

    if (editName) {
        var t by remember { mutableStateOf(a.name) }
        AlertDialog(
            onDismissRequest = { editName = false },
            title = { Text(T("Name des Weckers")) },
            text = { TextField(t, { t = it.take(30) }, singleLine = true, placeholder = { Text(T("z. B. Arbeit")) }) },
            confirmButton = { TextButton(onClick = { a = a.copy(name = t.trim()); editName = false }) { Text(T("OK")) } },
            dismissButton = { TextButton(onClick = { editName = false }) { Text(T("Abbrechen")) } },
        )
    }
    if (pickTime) {
        val st = rememberTimePickerState(a.hour, a.minute, is24Hour = true)
        AlertDialog(
            onDismissRequest = { pickTime = false },
            confirmButton = { TextButton(onClick = { a = a.copy(hour = st.hour, minute = st.minute); pickTime = false }) { Text(T("OK")) } },
            dismissButton = { TextButton(onClick = { pickTime = false }) { Text(T("Abbrechen")) } },
            text = { TimePicker(st) },
        )
    }
    if (askDiscard) AlertDialog(
        onDismissRequest = { askDiscard = false },
        title = { Text(T("Änderungen verwerfen?")) },
        text = { Text(T("Deine Änderungen wurden noch nicht gespeichert.")) },
        confirmButton = { TextButton(onClick = { askDiscard = false; TonePreview.stop(); onClose() }) { Text(T("Verwerfen")) } },
        dismissButton = { Button(onClick = { askDiscard = false }) { Text(T("Weiter bearbeiten")) } },
    )
    if (savedSheet) SyncFailedSheet(a, onDone = { savedSheet = false; onClose() })
}

/** Hauptseite im Fenster: Uhrzeit, Speichern, Tage und die Kacheln. */
@Composable
private fun EditorMain(a: Alarm, set: (Alarm) -> Unit, showSave: Boolean, onSave: () -> Unit, onTime: () -> Unit, onName: () -> Unit, onSub: (Sub) -> Unit) {
    val next = remember(a.hour, a.minute, a.days) { com.lutor.horologium.shared.Scheduler.nextTrigger(a.copy(enabled = true)) }
    Column(
        Modifier.fillMaxSize().imePadding().verticalScroll(rememberScrollState())
            .padding(horizontal = 14.dp).padding(bottom = 24.dp).navigationBarsPadding(),
        verticalArrangement = Arrangement.spacedBy(TileGap),
    ) {
        Row(Modifier.fillMaxWidth().padding(start = 10.dp, end = 4.dp), verticalAlignment = Alignment.CenterVertically) {
            Text(a.timeText, fontSize = 58.sp, fontWeight = FontWeight.Bold, modifier = Modifier.weight(1f).clickable(onClick = onTime))
            // „Speichern“ erscheint erst nach der ersten Änderung (bei neuem Wecker sofort).
            if (showSave) Button(onClick = onSave, modifier = Modifier.height(52.dp)) { Text(T("Speichern"), fontWeight = FontWeight.ExtraBold) }
        }
        Box(Modifier.fillMaxWidth().padding(vertical = 8.dp), contentAlignment = Alignment.Center) {
            DayPills(a.days, size = 44, onToggle = { d -> set(a.copy(days = if (d in a.days) a.days - d else a.days + d)) })
        }
        if (next != null) Text(T("Nächster Wecker · %s", com.lutor.horologium.shared.Scheduler.untilText(next, java.time.ZonedDateTime.now())),
            fontWeight = FontWeight.SemiBold, color = cs.onSurfaceVariant, modifier = Modifier.padding(start = 12.dp, bottom = 8.dp))
        val n = 7
        IconRow(Icons.AutoMirrored.Outlined.Label, T("Name"), a.name.ifBlank { T("Wecker") }, groupShape(0, n), onClick = onName)
        IconRow(Icons.Outlined.Notifications, T("Ton"), a.phoneToneTitle ?: T("Standard"), groupShape(1, n)) { onSub(Sub.TONE) }
        IconRow(Icons.AutoMirrored.Outlined.VolumeUp, T("Lautstärke"), "${a.volume} %", groupShape(2, n)) { onSub(Sub.VOLUME) }
        IconRow(Icons.AutoMirrored.Outlined.TrendingUp, T("Ansteigend"), "", groupShape(3, n), trailing = { Switch(a.ascending, { set(a.copy(ascending = it)) }) }) { set(a.copy(ascending = !a.ascending)) }
        IconRow(Icons.Outlined.Vibration, T("Vibration"), Vib.label(a.vibration), groupShape(4, n)) { set(a.copy(vibration = (a.vibration + 1) % 3)) }
        IconRow(Icons.Outlined.Snooze, T("Schlummern"), T("%d Min.", a.snoozeMinutes), groupShape(5, n)) {
            val opts = listOf(5, 9, 10, 15); set(a.copy(snoozeMinutes = opts[(opts.indexOf(a.snoozeMinutes) + 1) % opts.size]))
        }
        IconRow(Icons.Outlined.Watch, T("Watch"), "", groupShape(6, n)) { onSub(Sub.WATCH_TONE) }
    }
}

/** Kopf eines Untermenüs: Pfeil zurück und Titel. */
@Composable
private fun SubHeader(title: String, onBack: () -> Unit) {
    Row(Modifier.padding(start = 4.dp, bottom = 10.dp), verticalAlignment = Alignment.CenterVertically) {
        IconButton(onClick = onBack) { Icon(Icons.AutoMirrored.Filled.ArrowBack, T("Zurück")) }
        Spacer(Modifier.width(4.dp))
        Text(title, fontSize = 24.sp, fontWeight = FontWeight.Bold)
    }
}

@Composable
private fun SubColumn(content: @Composable androidx.compose.foundation.layout.ColumnScope.() -> Unit) =
    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(horizontal = 14.dp).padding(bottom = 24.dp).navigationBarsPadding(),
        verticalArrangement = Arrangement.spacedBy(TileGap), content = content)

@Composable
private fun BlueLabel(t: String) = Text(t, color = cs.primary, fontWeight = FontWeight.Bold, fontSize = 14.sp, modifier = Modifier.padding(start = 16.dp, top = 14.dp, bottom = 6.dp))

/** Untermenü „Lautstärke“: Lautstärke-Regler in einer Kachel. */
@Composable
private fun VolumeScreen(a: Alarm, onChange: (Alarm) -> Unit, onBack: () -> Unit) {
    val ctx = LocalContext.current
    DisposableEffect(Unit) { onDispose { TonePreview.stop() } }
    SubColumn {
        SubHeader(T("Lautstärke"), onBack)
        Column(Modifier.tile(groupShape(0, 1), tileColor).padding(horizontal = 20.dp, vertical = 10.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(Icons.AutoMirrored.Outlined.VolumeUp, null, tint = cs.onSurfaceVariant)
                Spacer(Modifier.width(16.dp))
                Text(T("Lautstärke"), fontWeight = FontWeight.SemiBold, fontSize = 16.sp, modifier = Modifier.weight(1f))
                Text("${a.volume} %", color = cs.onSurfaceVariant, fontSize = 15.sp)
            }
            Slider(value = a.volume / 100f, onValueChange = { onChange(a.copy(volume = (it * 100).toInt())) },
                onValueChangeFinished = { preview(ctx, a.phoneTone, a.volume) }, valueRange = 0.1f..1f)
        }
    }
}

/** Ein Ton in der Liste als Kachel: runder Knopf links, Name, Haken wenn gewählt. */
@Composable
private fun ToneItem(title: String, selected: Boolean, icon: androidx.compose.ui.graphics.vector.ImageVector, shape: androidx.compose.ui.graphics.Shape, accent: Boolean = false, onClick: () -> Unit) {
    Row(Modifier.tile(shape, tileColor).clickable(onClick = onClick).padding(horizontal = 12.dp, vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically) {
        Box(Modifier.size(42.dp).clip(CircleShape).background(when { accent -> cs.primaryContainer; selected -> cs.primary; else -> cs.surfaceContainer }),
            contentAlignment = Alignment.Center) {
            Icon(icon, null, tint = when { accent -> cs.onPrimaryContainer; selected -> cs.onPrimary; else -> cs.onSurfaceVariant }, modifier = Modifier.size(22.dp))
        }
        Spacer(Modifier.width(16.dp))
        Text(title, fontSize = 16.sp, fontWeight = FontWeight.SemiBold, color = if (selected) cs.primary else cs.onSurface, maxLines = 1, modifier = Modifier.weight(1f).basicMarquee())
        if (selected) Icon(Icons.Filled.Check, null, tint = cs.primary)
    }
}

/** Einstellungskachel mit Symbol; lange Werte brechen um und die Kachel wird höher. */
@Composable
private fun IconRow(icon: androidx.compose.ui.graphics.vector.ImageVector, label: String, value: String, shape: androidx.compose.ui.graphics.Shape,
                    trailing: (@Composable () -> Unit)? = null, onClick: () -> Unit) {
    Row(Modifier.tile(shape, tileColor).clickable(onClick = onClick).heightIn(min = 58.dp).padding(horizontal = 20.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically) {
        Icon(icon, null, tint = cs.onSurfaceVariant, modifier = Modifier.size(24.dp))
        Spacer(Modifier.width(16.dp))
        Text(label, fontSize = 16.sp, fontWeight = FontWeight.SemiBold)
        Spacer(Modifier.width(16.dp))
        Box(Modifier.weight(1f), contentAlignment = Alignment.CenterEnd) {
            if (trailing != null) trailing()
            else if (value.isNotEmpty()) Text(value, fontSize = 15.sp, textAlign = TextAlign.End, color = cs.onSurfaceVariant)
            else Icon(Icons.AutoMirrored.Filled.KeyboardArrowRight, null, tint = cs.onSurfaceVariant)
        }
    }
}

/** Überträgt den Handy-Ton (auch den Systemton) als Datei auf die Watch und trägt ihn dort ein. */
suspend fun transferPhoneToneToWatch(ctx: android.content.Context, a: Alarm): Alarm {
    val uri = com.lutor.horologium.shared.resolveTone(ctx, a.phoneTone)
        ?: com.lutor.horologium.shared.TonePreview.fallbackUris(ctx).firstOrNull() ?: return a
    val title = a.phoneToneTitle ?: runCatching { RingtoneManager.getRingtone(ctx, uri)?.getTitle(ctx) }.getOrNull() ?: "Handy"
    val ok = SyncManager.sendToneFile(ctx, uri, title)
    if (!ok) return a
    val fileName = "tone_" + title.replace(Regex("[^A-Za-z0-9._-]"), "_")
    return a.copy(watchTone = "custom:$fileName", watchToneTitle = title)
}

/** Nach dem Speichern, wenn die erste Übertragung zur Watch fehlschlägt. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SyncFailedSheet(a: Alarm, onDone: () -> Unit) {
    val ctx = LocalContext.current
    val scope = rememberCoroutineScope()
    var busy by remember { mutableStateOf(false) }
    val (okBg, okFg) = okColors()
    val (wBg, wFg) = warnColors()
    ModalBottomSheet(onDismissRequest = onDone) {
        Column(Modifier.fillMaxWidth().padding(horizontal = 22.dp).padding(bottom = 28.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Box(Modifier.size(48.dp).clip(RoundedCornerShape(24.dp)).background(okBg), contentAlignment = Alignment.Center) {
                    Icon(Icons.Filled.Check, null, tint = okFg)
                }
                Spacer(Modifier.width(14.dp))
                Column {
                    Text(a.timeText, fontSize = 30.sp, fontWeight = FontWeight.ExtraBold, color = cs.primary)
                    Text("${com.lutor.horologium.shared.Scheduler.daysText(a.days)} · " + T("auf dem Handy gespeichert"), color = cs.onSurfaceVariant, fontSize = 14.sp)
                }
            }
            Row(Modifier.fillMaxWidth().clip(RoundedCornerShape(18.dp)).background(wBg).padding(14.dp), verticalAlignment = Alignment.CenterVertically) {
                Icon(Icons.Filled.Warning, null, tint = wFg, modifier = Modifier.size(18.dp)); Spacer(Modifier.width(10.dp))
                Text(T("Nicht auf die Watch übertragen"), color = wFg, fontWeight = FontWeight.Bold, fontSize = 14.sp)
            }
            Button(onClick = {
                busy = true
                scope.launch { val ok = SyncManager.syncNowAndWait(ctx); busy = false; if (ok) onDone() }
            }, enabled = !busy, modifier = Modifier.fillMaxWidth().height(52.dp)) {
                Icon(Icons.Filled.Refresh, null); Spacer(Modifier.width(8.dp)); Text(if (busy) T("Verbinde …") else T("Jetzt synchronisieren"))
            }
            TextButton(onClick = onDone, modifier = Modifier.fillMaxWidth()) { Text(T("Später")) }
            Text(T("Der Wecker klingelt auf dem Handy trotzdem."), color = cs.onSurfaceVariant, fontSize = 13.sp, textAlign = TextAlign.Center, modifier = Modifier.fillMaxWidth())
        }
    }
}

private fun displayName(ctx: android.content.Context, uri: Uri): String =
    runCatching {
        ctx.contentResolver.query(uri, arrayOf(OpenableColumns.DISPLAY_NAME), null, null, null)?.use { c ->
            if (c.moveToFirst()) c.getString(0) else null
        }
    }.getOrNull() ?: T("Eigene Datei")


private class ToneEntry(val title: String, val selected: Boolean, val icon: androidx.compose.ui.graphics.vector.ImageVector, val accent: Boolean = false, val onClick: () -> Unit)

@Composable
private fun ToneGroup(items: List<ToneEntry>) = items.forEachIndexed { i, t -> ToneItem(t.title, t.selected, t.icon, groupShape(i, items.size), t.accent, t.onClick) }

@Composable
fun PhoneToneScreen(a: Alarm, onChange: (Alarm) -> Unit, onBack: () -> Unit) {
    val ctx = LocalContext.current
    val file = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri != null) {
            runCatching { ctx.contentResolver.takePersistableUriPermission(uri, Intent.FLAG_GRANT_READ_URI_PERMISSION) }
            onChange(a.copy(phoneTone = uri.toString(), phoneToneTitle = displayName(ctx, uri))); preview(ctx, uri.toString(), a.volume)
        }
    }
    val pt = a.phoneTone
    val tones by produceState<List<PhoneTone>?>(null) {
        value = kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.IO) { loadPhoneTones(ctx) }
    }
    DisposableEffect(Unit) { onDispose { TonePreview.stop() } }
    val inList = pt != null && tones?.any { it.uri == pt } == true
    val custom = pt != null && !inList && !pt.startsWith("content://media") && !pt.startsWith("content://settings")
    var query by rememberSaveable { mutableStateOf("") }
    val defTitle = remember { runCatching {
        RingtoneManager.getActualDefaultRingtoneUri(ctx, RingtoneManager.TYPE_ALARM)?.let { RingtoneManager.getRingtone(ctx, it)?.getTitle(ctx) }
    }.getOrNull() }
    SubColumn {
        SubHeader(T("Ton"), onBack)
        TextField(query, { query = it }, singleLine = true, placeholder = { Text(T("Töne durchsuchen")) },
            leadingIcon = { Icon(Icons.Outlined.Search, null) }, shape = RoundedCornerShape(28.dp),
            colors = TextFieldDefaults.colors(focusedIndicatorColor = Color.Transparent, unfocusedIndicatorColor = Color.Transparent,
                focusedContainerColor = tileColor, unfocusedContainerColor = tileColor),
            modifier = Modifier.fillMaxWidth())
        BlueLabel(T("Meine Töne"))
        ToneGroup(buildList {
            if (custom) add(ToneEntry(a.phoneToneTitle ?: T("Eigene Datei"), true, Icons.Outlined.MusicNote) { preview(ctx, pt, a.volume) })
            add(ToneEntry(T("Hinzufügen"), false, Icons.Filled.Add, accent = true) { file.launch(arrayOf("audio/*")) })
        })
        BlueLabel(T("Töne des Handys"))
        val list = tones
        ToneGroup(buildList {
            add(ToneEntry(T("Standard") + (defTitle?.let { " ($it)" } ?: ""), pt == null, if (pt == null) Icons.Filled.PlayArrow else Icons.Outlined.Notifications) {
                onChange(a.copy(phoneTone = null, phoneToneTitle = null)); preview(ctx, null, a.volume)
            })
            list?.filter { query.isBlank() || it.title.contains(query.trim(), ignoreCase = true) }?.forEach { t ->
                val sel = pt == t.uri
                add(ToneEntry(t.title, sel, if (sel) Icons.Filled.PlayArrow else Icons.Outlined.Notifications) {
                    onChange(a.copy(phoneTone = t.uri, phoneToneTitle = t.title)); preview(ctx, t.uri, a.volume)
                })
            }
            if (pt != null && !inList && !custom) add(ToneEntry(a.phoneToneTitle ?: T("Systemton"), true, Icons.Filled.PlayArrow) { preview(ctx, pt, a.volume) })
        })
        when {
            list == null -> Text(T("Lade Töne …"), color = cs.onSurfaceVariant, modifier = Modifier.padding(16.dp))
            list.isEmpty() -> Text(T("Keine Töne gefunden"), color = cs.onSurfaceVariant, modifier = Modifier.padding(16.dp))
        }
        Spacer(Modifier.height(10.dp))
        OutlinedButton(onClick = { preview(ctx, a.phoneTone, a.volume) }, modifier = Modifier.fillMaxWidth().height(52.dp)) {
            Icon(Icons.Filled.PlayArrow, null); Spacer(Modifier.width(8.dp)); Text(T("Ton anhören"))
        }
    }
}

@Composable
fun WatchToneScreen(a: Alarm, onChange: (Alarm) -> Unit, onBack: () -> Unit) {
    val ctx = LocalContext.current
    val store = Store.get(ctx)
    val tones by store.watchTones.collectAsStateWithLifecycle()
    var confirm by remember { mutableStateOf<com.lutor.horologium.shared.ToneInfo?>(null) }
    // Nur übertragene Töne lassen sich auf der Watch löschen (Systemtöne der Watch nicht)
    val stored = tones.tones.filter { it.uri.startsWith("custom:") }
    SubColumn {
        SubHeader(T("Watch"), onBack)
        IconRow(Icons.Outlined.Notifications, T("Klingeln"), "", groupShape(0, 3), trailing = { Switch(a.watchRing, { onChange(a.copy(watchRing = it)) }) }) { onChange(a.copy(watchRing = !a.watchRing)) }
        IconRow(Icons.AutoMirrored.Outlined.TrendingUp, T("Ansteigend"), "", groupShape(1, 3), trailing = { Switch(a.watchAscending, { onChange(a.copy(watchAscending = it)) }) }) { onChange(a.copy(watchAscending = !a.watchAscending)) }
        // Antippen wechselt Sanft → Mittel → Stark
        IconRow(Icons.Outlined.Vibration, T("Vibration"), Vib.label(a.watchVibration), groupShape(2, 3)) { onChange(a.copy(watchVibration = (a.watchVibration + 1) % 3)) }
        Spacer(Modifier.height(10.dp))
        // Nur Information: die Watch nutzt immer denselben Ton wie das Handy
        Row(Modifier.tile(groupShape(0, 1), cs.secondaryContainer).padding(horizontal = 20.dp, vertical = 16.dp), verticalAlignment = Alignment.CenterVertically) {
            Icon(Icons.Outlined.Info, null, tint = cs.onSecondaryContainer)
            Spacer(Modifier.width(14.dp))
            Column {
                Text(T("Wie am Handy"), fontSize = 16.sp, fontWeight = FontWeight.Bold, color = cs.onSecondaryContainer)
                Text(T("Der Ton wird beim Speichern auf die Watch übertragen."), fontSize = 14.sp, color = cs.onSecondaryContainer.copy(alpha = 0.8f))
            }
        }
        BlueLabel(T("Töne auf der Watch"))
        if (stored.isEmpty()) Text(T("Noch keine Töne übertragen."), color = cs.onSurfaceVariant, fontSize = 14.sp, modifier = Modifier.padding(start = 16.dp, bottom = 6.dp))
        stored.forEachIndexed { i, t ->
            Row(Modifier.tile(groupShape(i, stored.size), tileColor).padding(start = 20.dp, end = 6.dp).heightIn(min = 58.dp), verticalAlignment = Alignment.CenterVertically) {
                Icon(Icons.Outlined.MusicNote, null, tint = cs.onSurfaceVariant, modifier = Modifier.size(22.dp))
                Spacer(Modifier.width(16.dp))
                Text(t.title, fontSize = 16.sp, fontWeight = FontWeight.SemiBold, maxLines = 1, modifier = Modifier.weight(1f).basicMarquee())
                IconButton(onClick = { confirm = t }) { Icon(Icons.Outlined.Delete, T("Von der Watch löschen"), tint = cs.error) }
            }
        }
        Spacer(Modifier.height(10.dp))
        IconRow(Icons.Filled.PlayArrow, T("Auf der Watch anhören"), " ", groupShape(0, 1)) { SyncManager.sendPreview(ctx, a.watchTone) }
    }
    confirm?.let { t ->
        AlertDialog(onDismissRequest = { confirm = null },
            title = { Text(T("Ton löschen?")) },
            text = { Text(T("„%s“ wird von der Watch gelöscht.", t.title)) },
            confirmButton = { Button(onClick = { SyncManager.sendDeleteTone(ctx, t.uri.removePrefix("custom:")); confirm = null }) { Text(T("Löschen")) } },
            dismissButton = { TextButton(onClick = { confirm = null }) { Text(T("Abbrechen")) } })
    }
}
