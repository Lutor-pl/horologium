/*
 * Horologium – Wecker für Handy und Watch
 * © 2026 Lutor. Alle Rechte vorbehalten.
 */
package com.lutor.horologium.mobile

import com.lutor.horologium.shared.T
import android.app.Activity
import android.content.Intent
import android.media.RingtoneManager
import android.net.Uri
import android.os.Build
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
import androidx.compose.foundation.selection.selectable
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
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material3.ButtonDefaults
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
import androidx.compose.material3.RadioButton
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.Slider
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TextField
import androidx.compose.material3.TextFieldDefaults
import androidx.compose.material3.TimePicker
import androidx.compose.material3.rememberTimePickerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.produceState
import com.lutor.horologium.shared.HJson
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.Role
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

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun EditorScreen(id: String?, onClose: () -> Unit) {
    val ctx = LocalContext.current
    val store = Store.get(ctx)
    val isNew = id == null || store.alarm(id) == null
    // rememberSaveable: Änderungen gehen nicht verloren, wenn Android die App beim Öffnen der Tonauswahl neu aufbaut.
    var a by rememberSaveable(stateSaver = AlarmSaver) { mutableStateOf(id?.let { store.alarm(it) } ?: store.newAlarm(7, 0).copy(days = setOf(1, 2, 3, 4, 5))) }
    var sub by rememberSaveable { mutableStateOf(Sub.NONE) }
    var pickTime by remember { mutableStateOf(false) }
    var savedSheet by remember { mutableStateOf(false) }
    var confirmDelete by remember { mutableStateOf(false) }
    val scope = rememberCoroutineScope()

    when (sub) {
        Sub.TONE -> { BackHandler { sub = Sub.NONE }; PhoneToneScreen(a, { a = it }) { sub = Sub.NONE }; return }
        Sub.WATCH_TONE -> { BackHandler { sub = Sub.NONE }; WatchToneScreen(a, { a = it }) { sub = Sub.NONE }; return }
        Sub.VOLUME -> { BackHandler { sub = Sub.NONE }; VolumeScreen(a, { a = it }) { sub = Sub.NONE }; return }
        Sub.NONE -> {}
    }

    var editName by remember { mutableStateOf(false) }
    val save: () -> Unit = {
        scope.launch {
            var out = a.copy(enabled = true)
            if (out.watchSameAsPhone) out = transferPhoneToneToWatch(ctx, out)
            store.upsert(out)
            val ok = SyncManager.pushNow(ctx)
            if (ok) onClose() else { a = out; savedSheet = true }
        }
    }
    val next = remember(a.hour, a.minute, a.days) { com.lutor.horologium.shared.Scheduler.nextTrigger(a.copy(enabled = true)) }
    Column(
        Modifier.fillMaxSize().windowInsetsPadding(WindowInsets.safeDrawing).imePadding()
            .verticalScroll(rememberScrollState()).padding(horizontal = 16.dp, vertical = 8.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            IconButton(onClick = onClose) { Icon(Icons.AutoMirrored.Filled.ArrowBack, T("Zurück")) }
            Text(if (isNew) T("Neuer Wecker") else T("Wecker bearbeiten"), style = MaterialTheme.typography.titleMedium, color = cs.onSurfaceVariant)
        }
        // Uhrzeit groß, daneben „Bearbeiten“ (öffnet die Zeitauswahl)
        Row(Modifier.fillMaxWidth().padding(horizontal = 8.dp), verticalAlignment = Alignment.CenterVertically) {
            Text(a.timeText, fontSize = 60.sp, fontWeight = FontWeight.Bold, modifier = Modifier.weight(1f).clickable { pickTime = true })
            Button(onClick = { pickTime = true }, colors = ButtonDefaults.buttonColors(containerColor = cs.surfaceContainerHigh, contentColor = cs.onSurface),
                modifier = Modifier.height(52.dp)) { Text(T("Bearbeiten"), fontWeight = FontWeight.Bold) }
        }
        Box(Modifier.fillMaxWidth(), contentAlignment = Alignment.Center) {
            DayPills(a.days, size = 44, onToggle = { d -> a = a.copy(days = if (d in a.days) a.days - d else a.days + d) })
        }
        if (next != null) Text(T("Nächster Wecker · %s", com.lutor.horologium.shared.Scheduler.untilText(next, java.time.ZonedDateTime.now())),
            fontWeight = FontWeight.SemiBold, modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp))
        Card(pad = PaddingValues(0.dp)) {
            Column {
                IconRow(Icons.AutoMirrored.Outlined.Label, T("Name"), a.name.ifBlank { T("Wecker") }) { editName = true }
                RowDivider()
                IconRow(Icons.Outlined.Notifications, T("Ton"), a.phoneToneTitle ?: T("Standard")) { sub = Sub.TONE }
                RowDivider()
                IconRow(Icons.AutoMirrored.Outlined.VolumeUp, T("Lautstärke"), "${a.volume} %") { sub = Sub.VOLUME }
                RowDivider()
                IconRow(Icons.Outlined.Vibration, T("Vibration"), Vib.label(a.vibration)) { a = a.copy(vibration = (a.vibration + 1) % 3) }
                RowDivider()
                IconRow(Icons.Outlined.Snooze, T("Schlummern"), T("%d Min.", a.snoozeMinutes)) {
                    val opts = listOf(5, 9, 10, 15); a = a.copy(snoozeMinutes = opts[(opts.indexOf(a.snoozeMinutes) + 1) % opts.size])
                }
                RowDivider()
                IconRow(Icons.Outlined.Watch, T("Watch"), "") { sub = Sub.WATCH_TONE }
            }
        }
        Row(Modifier.fillMaxWidth().padding(top = 10.dp), verticalAlignment = Alignment.CenterVertically) {
            if (!isNew) Button(onClick = { confirmDelete = true }, colors = ButtonDefaults.buttonColors(containerColor = cs.surfaceContainerHigh, contentColor = cs.error),
                modifier = Modifier.height(56.dp)) { Text(T("Löschen"), fontWeight = FontWeight.Bold, fontSize = 17.sp) }
            Spacer(Modifier.weight(1f))
            Button(onClick = save, modifier = Modifier.height(56.dp).widthIn(min = 150.dp)) { Text(T("Speichern"), fontWeight = FontWeight.ExtraBold, fontSize = 17.sp) }
        }
        Spacer(Modifier.height(24.dp))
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
    if (confirmDelete) AlertDialog(
        onDismissRequest = { confirmDelete = false },
        title = { Text(T("Wecker löschen?")) },
        text = { Text(T("Der Wecker wird auf Handy und Watch gelöscht.")) },
        confirmButton = { Button(onClick = { store.delete(a.id); confirmDelete = false; onClose() }) { Text(T("Löschen")) } },
        dismissButton = { TextButton(onClick = { confirmDelete = false }) { Text(T("Abbrechen")) } },
    )
    if (savedSheet) SyncFailedSheet(a, onDone = { savedSheet = false; onClose() })
}

/** Untermenü „Lautstärke“: ansteigend und Lautstärke-Regler. */
@Composable
private fun VolumeScreen(a: Alarm, onChange: (Alarm) -> Unit, onBack: () -> Unit) {
    val ctx = LocalContext.current
    DisposableEffect(Unit) { onDispose { TonePreview.stop() } }
    Column(Modifier.fillMaxSize().windowInsetsPadding(WindowInsets.safeDrawing).padding(18.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        SubHeader(T("Lautstärke"), onBack)
        Card(pad = PaddingValues(horizontal = 16.dp, vertical = 6.dp)) {
            Column {
                SettingRow(T("Ansteigend"), T("Startet leise, wird in 30 Sek. laut"), trailing = { Switch(a.ascending, { onChange(a.copy(ascending = it)) }) })
                Text(T("Lautstärke") + " · ${a.volume} %", fontWeight = FontWeight.Bold, fontSize = 15.sp, modifier = Modifier.padding(top = 10.dp))
                Slider(value = a.volume / 100f, onValueChange = { onChange(a.copy(volume = (it * 100).toInt())) },
                    onValueChangeFinished = { preview(ctx, a.phoneTone, a.volume) }, valueRange = 0.1f..1f)
            }
        }
    }
}

@Composable
private fun ToneSection(t: String) = Text(t, color = cs.primary, fontWeight = FontWeight.Bold, fontSize = 15.sp, modifier = Modifier.padding(start = 8.dp, top = 16.dp, bottom = 2.dp))

/** Ein Ton in der Liste: runder Knopf links, Name, Haken wenn gewählt. */
@Composable
private fun ToneItem(title: String, selected: Boolean, icon: androidx.compose.ui.graphics.vector.ImageVector, accent: Boolean = false, onClick: () -> Unit) {
    Row(Modifier.fillMaxWidth().clip(RoundedCornerShape(16.dp)).clickable(onClick = onClick).padding(horizontal = 8.dp, vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically) {
        Box(Modifier.size(44.dp).clip(CircleShape).background(when { accent -> cs.primaryContainer; selected -> cs.primary; else -> cs.surfaceContainerHigh }),
            contentAlignment = Alignment.Center) {
            Icon(icon, null, tint = when { accent -> cs.onPrimaryContainer; selected -> cs.onPrimary; else -> cs.onSurfaceVariant }, modifier = Modifier.size(22.dp))
        }
        Spacer(Modifier.width(16.dp))
        Text(title, fontSize = 16.5.sp, fontWeight = FontWeight.SemiBold, color = if (selected) cs.primary else cs.onSurface, modifier = Modifier.weight(1f))
        if (selected) Icon(Icons.Filled.Check, null, tint = cs.primary)
    }
}

/** Einstellungszeile mit Symbol; lange Werte brechen um und die Zeile wird höher. */
@Composable
private fun IconRow(icon: androidx.compose.ui.graphics.vector.ImageVector, label: String, value: String, sub: String? = null, onClick: () -> Unit) {
    Row(Modifier.fillMaxWidth().clickable(onClick = onClick).padding(horizontal = 18.dp, vertical = 11.dp).heightIn(min = 26.dp),
        verticalAlignment = Alignment.Top) {
        Icon(icon, null, tint = cs.onSurfaceVariant, modifier = Modifier.padding(top = 1.dp).size(24.dp))
        Spacer(Modifier.width(16.dp))
        Text(label, fontSize = 16.sp, fontWeight = FontWeight.SemiBold, modifier = Modifier.padding(top = 1.dp))
        Spacer(Modifier.width(16.dp))
        Column(Modifier.weight(1f), horizontalAlignment = Alignment.End) {
            if (value.isNotEmpty()) Text(value, fontSize = 15.sp, textAlign = TextAlign.End, color = cs.onSurfaceVariant)
            else Icon(Icons.AutoMirrored.Filled.KeyboardArrowRight, null, tint = cs.onSurfaceVariant)
            if (!sub.isNullOrBlank()) Text(sub, fontSize = 13.sp, textAlign = TextAlign.End, color = cs.onSurfaceVariant)
        }
    }
}

@Composable
private fun RowDivider() = Box(Modifier.fillMaxWidth().height(2.dp).background(cs.surface))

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

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun VibChooser(value: Int, onChange: (Int) -> Unit) {
    SingleChoiceSegmentedButtonRow(Modifier.fillMaxWidth()) {
        for (v in 0..2) SegmentedButton(
            selected = value == v, onClick = { onChange(v) },
            shape = SegmentedButtonDefaults.itemShape(v, 3),
        ) { Text(Vib.label(v)) }
    }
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

@Composable
private fun ToneOption(title: String, sub: String, selected: Boolean, onClick: () -> Unit) {
    Row(
        Modifier.fillMaxWidth().clip(RoundedCornerShape(14.dp))
            .background(if (selected) cs.secondaryContainer else Color.Transparent)
            .selectable(selected, role = Role.RadioButton, onClick = onClick).padding(horizontal = 8.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(Modifier.weight(1f)) {
            Text(title, fontWeight = FontWeight.Bold, fontSize = 15.sp)
            if (sub.isNotBlank()) Text(sub, color = cs.onSurfaceVariant, fontSize = 13.sp)
        }
        RadioButton(selected = selected, onClick = null)
    }
}

@Composable
private fun SubHeader(title: String, onBack: () -> Unit) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        FilledTonalIconButton(onClick = onBack) { Icon(Icons.AutoMirrored.Filled.ArrowBack, T("Zurück")) }
        Spacer(Modifier.width(8.dp))
        Text(title, style = MaterialTheme.typography.headlineSmall)
    }
}

private fun displayName(ctx: android.content.Context, uri: Uri): String =
    runCatching {
        ctx.contentResolver.query(uri, arrayOf(OpenableColumns.DISPLAY_NAME), null, null, null)?.use { c ->
            if (c.moveToFirst()) c.getString(0) else null
        }
    }.getOrNull() ?: T("Eigene Datei")

@Composable
fun PhoneToneScreen(a: Alarm, onChange: (Alarm) -> Unit, onBack: () -> Unit) {
    val ctx = LocalContext.current
    val picker = rememberLauncherForActivityResult(ActivityResultContracts.StartActivityForResult()) { r ->
        if (r.resultCode == Activity.RESULT_OK) {
            val uri: Uri? = if (Build.VERSION.SDK_INT >= 33) r.data?.getParcelableExtra(RingtoneManager.EXTRA_RINGTONE_PICKED_URI, Uri::class.java)
            else @Suppress("DEPRECATION") r.data?.getParcelableExtra(RingtoneManager.EXTRA_RINGTONE_PICKED_URI)
            if (uri == null || RingtoneManager.isDefault(uri)) onChange(a.copy(phoneTone = null, phoneToneTitle = null))
            else {
                val title = runCatching { RingtoneManager.getRingtone(ctx, uri)?.getTitle(ctx) }.getOrNull() ?: T("Systemton")
                onChange(a.copy(phoneTone = uri.toString(), phoneToneTitle = title))
            }
        }
    }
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
    Column(Modifier.fillMaxSize().windowInsetsPadding(WindowInsets.safeDrawing).verticalScroll(rememberScrollState()).padding(horizontal = 16.dp, vertical = 8.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
        IconButton(onClick = onBack) { Icon(Icons.AutoMirrored.Filled.ArrowBack, T("Zurück")) }
        Text(T("Weckton"), fontSize = 36.sp, fontWeight = FontWeight.Bold, modifier = Modifier.padding(start = 8.dp, bottom = 6.dp))
        TextField(query, { query = it }, singleLine = true, placeholder = { Text(T("Töne durchsuchen")) },
            leadingIcon = { Icon(Icons.Outlined.Search, null) }, shape = RoundedCornerShape(28.dp),
            colors = TextFieldDefaults.colors(focusedIndicatorColor = Color.Transparent, unfocusedIndicatorColor = Color.Transparent),
            modifier = Modifier.fillMaxWidth())
        ToneSection(T("Meine Töne"))
        if (custom) ToneItem(a.phoneToneTitle ?: T("Eigene Datei"), true, Icons.Outlined.MusicNote) { preview(ctx, pt, a.volume) }
        ToneItem(T("Hinzufügen"), false, Icons.Filled.Add, accent = true) { file.launch(arrayOf("audio/*")) }
        ToneSection(T("Töne des Handys"))
        ToneItem(T("Standard") + (defTitle?.let { " ($it)" } ?: ""), pt == null, if (pt == null) Icons.Filled.PlayArrow else Icons.Outlined.Notifications) {
            onChange(a.copy(phoneTone = null, phoneToneTitle = null)); preview(ctx, null, a.volume)
        }
        val list = tones
        when {
            list == null -> Text(T("Lade Töne …"), color = cs.onSurfaceVariant, modifier = Modifier.padding(16.dp))
            list.isEmpty() -> Text(T("Keine Töne gefunden"), color = cs.onSurfaceVariant, modifier = Modifier.padding(16.dp))
            else -> list.filter { query.isBlank() || it.title.contains(query.trim(), ignoreCase = true) }.forEach { t ->
                val sel = pt == t.uri
                ToneItem(t.title, sel, if (sel) Icons.Filled.PlayArrow else Icons.Outlined.Notifications) {
                    onChange(a.copy(phoneTone = t.uri, phoneToneTitle = t.title)); preview(ctx, t.uri, a.volume)
                }
            }
        }
        if (pt != null && !inList && !custom) ToneItem(a.phoneToneTitle ?: T("Systemton"), true, Icons.Filled.PlayArrow) { preview(ctx, pt, a.volume) }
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
    val scope = rememberCoroutineScope()
    var sending by remember { mutableStateOf<String?>(null) }
    val file = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri != null) {
            val name = displayName(ctx, uri)
            sending = T("Übertrage „%s“ …", name)
            scope.launch {
                val ok = SyncManager.sendToneFile(ctx, uri, name)
                sending = if (ok) null else T("Übertragung fehlgeschlagen – ist die Watch verbunden?")
                if (ok) {
                    val fileName = "tone_" + name.replace(Regex("[^A-Za-z0-9._-]"), "_")
                    onChange(a.copy(watchSameAsPhone = false, watchTone = "custom:$fileName", watchToneTitle = T("Eigene: %s", name)))
                }
            }
        }
    }
    val list = tones.tones.ifEmpty { listOf(com.lutor.horologium.shared.ToneInfo("", T("Standard-Weckton"))) }
    val phoneTones by produceState<List<PhoneTone>?>(null) {
        value = kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.IO) { loadPhoneTones(ctx) }
    }
    var showAll by remember { mutableStateOf(false) }
    Column(Modifier.fillMaxSize().windowInsetsPadding(WindowInsets.safeDrawing).verticalScroll(rememberScrollState()).padding(18.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        SubHeader(T("Watch"), onBack)
        Card(pad = PaddingValues(horizontal = 16.dp, vertical = 2.dp)) {
            Column {
                SettingRow(T("Klingeln"), trailing = { Switch(a.watchRing, { a.copy(watchRing = it).let(onChange) }) })
                SettingRow(T("Ansteigend"), sub = T("Ton und Vibration werden stärker"), trailing = { Switch(a.watchAscending, { onChange(a.copy(watchAscending = it)) }) })
                Text(T("Vibration"), fontSize = 15.sp, fontWeight = FontWeight.SemiBold, modifier = Modifier.padding(top = 10.dp, bottom = 6.dp))
                VibChooser(a.watchVibration) { onChange(a.copy(watchVibration = it)) }
                Spacer(Modifier.height(12.dp))
            }
        }
        if (sending != null) Text(sending!!, color = cs.onSurfaceVariant, fontSize = 13.sp, modifier = Modifier.padding(start = 6.dp))
        Card(pad = PaddingValues(10.dp)) {
            ToneOption(T("Wie am Handy"), T("%s – wird beim Speichern übertragen", a.phoneToneTitle ?: T("Systemton")), a.watchSameAsPhone) {
                onChange(a.copy(watchSameAsPhone = true))
            }
        }
        SectionLabel(T("Töne des Handys"))
        Card(pad = PaddingValues(10.dp)) {
            Column {
                val pl = phoneTones
                if (pl == null) Text(T("Lade Töne …"), color = cs.onSurfaceVariant, modifier = Modifier.padding(8.dp))
                else (if (showAll) pl else pl.take(6)).forEach { t ->
                    val sel = !a.watchSameAsPhone && a.watchToneTitle == t.title && a.watchTone?.startsWith("custom:") == true
                    ToneOption(t.title, T("→ Watch"), sel) {
                        sending = T("Übertrage „%s“ …", t.title)
                        scope.launch {
                            val ok = SyncManager.sendToneFile(ctx, Uri.parse(t.uri), t.title)
                            sending = if (ok) null else T("Übertragung fehlgeschlagen – ist die Watch verbunden?")
                            if (ok) {
                                val fileName = "tone_" + t.title.replace(Regex("[^A-Za-z0-9._-]"), "_")
                                onChange(a.copy(watchSameAsPhone = false, watchTone = "custom:$fileName", watchToneTitle = t.title))
                                SyncManager.sendPreview(ctx, "custom:$fileName")
                            }
                        }
                    }
                }
                if (pl != null && pl.size > 6 && !showAll) TextButton(onClick = { showAll = true }) { Text(T("Alle anzeigen")) }
                ToneOption(T("Eigene Audiodatei"), T("Wird auf die Watch übertragen und dort gespeichert"),
                    !a.watchSameAsPhone && a.watchTone?.startsWith("custom:") == true && phoneTones?.none { it.title == a.watchToneTitle } != false) { file.launch(arrayOf("audio/*")) }
            }
        }
        SectionLabel(T("Töne der Watch"))
        Card(pad = PaddingValues(10.dp)) {
            Column {
                for (t in list) {
                    val sel = !a.watchSameAsPhone && (a.watchTone ?: "") == t.uri
                    ToneOption(t.title, if (t.uri.isBlank()) T("Systemton der Watch") else "", sel) {
                        onChange(a.copy(watchSameAsPhone = false, watchTone = t.uri.ifBlank { null }, watchToneTitle = if (t.uri.isBlank()) null else t.title))
                        SyncManager.sendPreview(ctx, t.uri.ifBlank { null })
                    }
                }
                if (tones.tones.isEmpty()) Text(T("Weitere Töne erscheinen, sobald Horologium auf der Watch einmal geöffnet wurde."),
                    color = cs.onSurfaceVariant, fontSize = 13.sp, modifier = Modifier.padding(8.dp))
            }
        }
        OutlinedButton(onClick = { SyncManager.sendPreview(ctx, a.watchTone) }, modifier = Modifier.fillMaxWidth().height(52.dp).widthIn(max = 600.dp)) {
            Icon(Icons.Filled.PlayArrow, null); Spacer(Modifier.width(8.dp)); Text(T("Auf der Watch anhören"))
        }
    }
}
