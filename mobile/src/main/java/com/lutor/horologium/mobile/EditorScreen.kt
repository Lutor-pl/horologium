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

private enum class Sub { NONE, TONE, WATCH_TONE }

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
        Sub.NONE -> {}
    }

    Column(
        Modifier.fillMaxSize().windowInsetsPadding(WindowInsets.safeDrawing).imePadding()
            .verticalScroll(rememberScrollState()).padding(horizontal = 18.dp, vertical = 10.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            TextButton(onClick = onClose) { Text(T("Abbrechen"), color = cs.onSurfaceVariant) }
            Text(if (isNew) T("Neuer Wecker") else T("Wecker bearbeiten"), style = MaterialTheme.typography.titleMedium, textAlign = TextAlign.Center, modifier = Modifier.weight(1f))
            Button(onClick = {
                store.upsert(a.copy(enabled = true))
                scope.launch {
                    val ok = SyncManager.pushNow(ctx)
                    if (ok) onClose() else savedSheet = true
                }
            }) { Text(T("Speichern")) }
        }
        Box(Modifier.fillMaxWidth(), contentAlignment = Alignment.Center) {
            Text(a.timeText, fontSize = 60.sp, fontWeight = FontWeight.ExtraBold,
                modifier = Modifier.clip(RoundedCornerShape(16.dp)).clickable(role = Role.Button) { pickTime = true }.padding(horizontal = 12.dp))
        }
        Box(Modifier.fillMaxWidth(), contentAlignment = Alignment.Center) {
            DayPills(a.days, size = 44, onToggle = { d -> a = a.copy(days = if (d in a.days) a.days - d else a.days + d) })
        }
        Card(pad = PaddingValues(horizontal = 16.dp, vertical = 2.dp)) {
            Column {
                Row(Modifier.fillMaxWidth().height(56.dp), verticalAlignment = Alignment.CenterVertically) {
                    Text(T("Name"), fontSize = 15.sp, fontWeight = FontWeight.SemiBold)
                    Spacer(Modifier.width(12.dp))
                    TextField(
                        value = a.name, onValueChange = { a = a.copy(name = it.take(30)) },
                        placeholder = { Text(T("z. B. Arbeit")) }, singleLine = true,
                        modifier = Modifier.weight(1f),
                        shape = RoundedCornerShape(12.dp),
                        colors = TextFieldDefaults.colors(focusedIndicatorColor = Color.Transparent, unfocusedIndicatorColor = Color.Transparent),
                    )
                }
                SettingRow(T("Schlummern"), value = T("%d Min.", a.snoozeMinutes), onClick = {
                    val opts = listOf(5, 9, 10, 15); a = a.copy(snoozeMinutes = opts[(opts.indexOf(a.snoozeMinutes) + 1) % opts.size])
                })
                SettingRow(T("Weckton"), value = (a.phoneToneTitle ?: T("Systemton")) + if (a.ascending) " · " + T("ansteigend") else "", onClick = { sub = Sub.TONE })
                Text(T("Vibration"), fontSize = 15.sp, fontWeight = FontWeight.SemiBold, modifier = Modifier.padding(top = 10.dp, bottom = 6.dp))
                VibChooser(a.vibration) { a = a.copy(vibration = it) }
                Spacer(Modifier.height(12.dp))
            }
        }
        Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.padding(start = 4.dp, top = 4.dp)) {
            Icon(Icons.Outlined.Watch, null, tint = cs.onSurfaceVariant, modifier = Modifier.size(16.dp)); Spacer(Modifier.width(6.dp))
            Text(T("Auf der Pixel Watch"), style = MaterialTheme.typography.labelLarge, color = cs.onSurfaceVariant)
        }
        Card(pad = PaddingValues(horizontal = 16.dp, vertical = 2.dp)) {
            Column {
                SettingRow(T("Klingeln"), trailing = { Switch(a.watchRing, { a = a.copy(watchRing = it) }) })
                SettingRow(T("Weckton"), value = a.watchToneTitle ?: T("Standard-Weckton"), onClick = { sub = Sub.WATCH_TONE })
                SettingRow(T("Ansteigend"), sub = T("Ton und Vibration werden stärker"), trailing = { Switch(a.watchAscending, { a = a.copy(watchAscending = it) }) })
                Text(T("Vibration"), fontSize = 15.sp, fontWeight = FontWeight.SemiBold, modifier = Modifier.padding(top = 10.dp, bottom = 6.dp))
                VibChooser(a.watchVibration) { a = a.copy(watchVibration = it) }
                Spacer(Modifier.height(12.dp))
            }
        }
        if (!isNew) OutlinedButton(onClick = { confirmDelete = true }, modifier = Modifier.fillMaxWidth().height(50.dp)) {
            Icon(Icons.Outlined.Delete, null, tint = cs.error); Spacer(Modifier.width(8.dp)); Text(T("Wecker löschen"), color = cs.error)
        }
        Spacer(Modifier.height(24.dp))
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
    Column(Modifier.fillMaxSize().windowInsetsPadding(WindowInsets.safeDrawing).verticalScroll(rememberScrollState()).padding(18.dp), verticalArrangement = Arrangement.spacedBy(14.dp)) {
        SubHeader(T("Weckton"), onBack)
        Card(pad = PaddingValues(10.dp)) {
            Column {
                ToneOption(T("Systemton"), T("Wie in den Samsung-Einstellungen"), pt == null) {
                    onChange(a.copy(phoneTone = null, phoneToneTitle = null)); preview(ctx, null, a.volume)
                }
                ToneOption(T("Eigene Audiodatei"), if (custom) a.phoneToneTitle ?: "" else T("Musik oder Ton aus deinen Dateien"), custom) { file.launch(arrayOf("audio/*")) }
            }
        }
        SectionLabel(T("Töne des Handys"))
        Card(pad = PaddingValues(10.dp)) {
            Column {
                val list = tones
                when {
                    list == null -> Text(T("Lade Töne …"), color = cs.onSurfaceVariant, modifier = Modifier.padding(8.dp))
                    list.isEmpty() -> Text(T("Keine Töne gefunden"), color = cs.onSurfaceVariant, modifier = Modifier.padding(8.dp))
                    else -> list.forEach { t ->
                        ToneOption(t.title, "", pt == t.uri) {
                            onChange(a.copy(phoneTone = t.uri, phoneToneTitle = t.title)); preview(ctx, t.uri, a.volume)
                        }
                    }
                }
                // Falls ein Ton über die Systemauswahl gewählt wurde, der nicht in der Liste steht
                if (pt != null && !inList && !custom) ToneOption(a.phoneToneTitle ?: T("Systemton"), "", true) {}
                TextButton(onClick = {
                    runCatching {
                        picker.launch(Intent(RingtoneManager.ACTION_RINGTONE_PICKER)
                            .putExtra(RingtoneManager.EXTRA_RINGTONE_TYPE, RingtoneManager.TYPE_ALARM)
                            .putExtra(RingtoneManager.EXTRA_RINGTONE_SHOW_SILENT, false)
                            .putExtra(RingtoneManager.EXTRA_RINGTONE_SHOW_DEFAULT, true)
                            .putExtra(RingtoneManager.EXTRA_RINGTONE_EXISTING_URI, pt?.let { Uri.parse(it) })
                            .putExtra(RingtoneManager.EXTRA_RINGTONE_TITLE, T("Weckton wählen")))
                    }
                }) { Text(T("Weitere Töne (Systemauswahl)")) }
            }
        }
        Card(pad = PaddingValues(horizontal = 16.dp, vertical = 4.dp)) {
            Column {
                SettingRow(T("Ansteigend"), T("Startet leise, wird in 30 Sek. laut"), trailing = { Switch(a.ascending, { onChange(a.copy(ascending = it)) }) })
                Text(T("Lautstärke"), fontWeight = FontWeight.Bold, fontSize = 15.sp, modifier = Modifier.padding(top = 10.dp))
                Slider(value = a.volume / 100f, onValueChange = { onChange(a.copy(volume = (it * 100).toInt())) }, valueRange = 0.1f..1f)
            }
        }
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
                    onChange(a.copy(watchTone = "custom:$fileName", watchToneTitle = T("Eigene: %s", name)))
                }
            }
        }
    }
    val list = tones.tones.ifEmpty { listOf(com.lutor.horologium.shared.ToneInfo("", T("Standard-Weckton"))) }
    Column(Modifier.fillMaxSize().windowInsetsPadding(WindowInsets.safeDrawing).verticalScroll(rememberScrollState()).padding(18.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        SubHeader(T("Weckton für die Watch"), onBack)
        Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.padding(start = 4.dp)) {
            Icon(Icons.Outlined.Watch, null, tint = cs.onSurfaceVariant, modifier = Modifier.size(16.dp)); Spacer(Modifier.width(6.dp))
            Text(T("Töne auf deiner Pixel Watch"), style = MaterialTheme.typography.labelLarge, color = cs.onSurfaceVariant)
        }
        Card(pad = PaddingValues(10.dp)) {
            Column {
                for (t in list) {
                    val sel = (a.watchTone ?: "") == t.uri
                    ToneOption(t.title, if (t.uri.isBlank()) T("Systemton der Watch") else "", sel) {
                        onChange(a.copy(watchTone = t.uri.ifBlank { null }, watchToneTitle = if (t.uri.isBlank()) null else t.title))
                    }
                }
                if (tones.tones.isEmpty()) Text(T("Weitere Töne erscheinen, sobald Horologium auf der Watch einmal geöffnet wurde."),
                    color = cs.onSurfaceVariant, fontSize = 13.sp, modifier = Modifier.padding(8.dp))
            }
        }
        SectionLabel(T("Vom Handy"))
        Card(pad = PaddingValues(10.dp)) {
            ToneOption(T("Eigene Audiodatei"), sending ?: (if (a.watchTone?.startsWith("custom:") == true) a.watchToneTitle ?: "" else T("Wird auf die Watch übertragen und dort gespeichert")),
                a.watchTone?.startsWith("custom:") == true) { file.launch(arrayOf("audio/*")) }
        }
        OutlinedButton(onClick = { SyncManager.sendPreview(ctx, a.watchTone) }, modifier = Modifier.fillMaxWidth().height(52.dp).widthIn(max = 600.dp)) {
            Icon(Icons.Filled.PlayArrow, null); Spacer(Modifier.width(8.dp)); Text(T("Auf der Watch anhören"))
        }
    }
}
