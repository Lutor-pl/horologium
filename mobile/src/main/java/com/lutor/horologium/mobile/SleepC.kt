/*
 * Horologium – Wecker für Handy und Watch
 * © 2026 Lutor. Alle Rechte vorbehalten.
 */
package com.lutor.horologium.mobile

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import kotlinx.coroutines.launch
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.lutor.horologium.shared.Night
import com.lutor.horologium.shared.SleepManager
import com.lutor.horologium.shared.Store
import com.lutor.horologium.shared.T
import com.lutor.horologium.shared.clockFormatter
import com.lutor.horologium.shared.dayShort
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId

private val GOALS = (12..20).map { it * 30 }          // 6 bis 10 Std.
private val REMIND = listOf(0, 15, 30, 45, 60)          // 0 = aus

@Composable
fun SleepPage() {
    val ctx = LocalContext.current
    val store = Store.get(ctx)
    val watchOn = remember { com.lutor.horologium.shared.WatchPref.on(ctx) }   // ohne Smartwatch keine Schlafwerte
    val nightsAll by store.nights.collectAsStateWithLifecycle()
    val nights = if (watchOn) nightsAll else emptyList()
    val sleep by store.sleep.collectAsStateWithLifecycle()
    store.alarmsAll.collectAsStateWithLifecycle().value   // Erinnerungszeit folgt dem nächsten Wecker
    val tick = rememberTick()
    val vtick = rememberVibTick()   // spürbarer Tick beim Wählen eines Tages
    val zone = ZoneId.systemDefault()
    val today = LocalDate.now(zone)
    // Letzte 7 Tage: jede Nacht gehört zu dem Tag, an dem man aufgestanden ist
    val days = (6 downTo 0).map { today.minusDays(it.toLong()) }
    val byDay = days.map { d -> nights.lastOrNull { Instant.ofEpochMilli(it.up).atZone(zone).toLocalDate() == d } }
    var sel by remember { mutableIntStateOf(-1) }          // gewählter Balken (-1 = letzte Nacht)
    var releasedAt by remember { mutableLongStateOf(0L) }
    LaunchedEffect(releasedAt) { if (releasedAt > 0) { kotlinx.coroutines.delay(1000); sel = -1 } }
    val shown: Night? = if (sel >= 0) byDay[sel] else nights.lastOrNull()
    val hm = clockFormatter()
    // Schlaf aus Health Connect (Google Health / Fitbit von der Pixel Watch) übernehmen
    val hcAvail = remember { watchOn && HealthSleep.available(ctx) }
    var hcOk by remember { androidx.compose.runtime.mutableStateOf(false) }
    val scope = androidx.compose.runtime.rememberCoroutineScope()
    val hcLauncher = androidx.activity.compose.rememberLauncherForActivityResult(HealthSleep.permissionContract()) { got ->
        hcOk = got.containsAll(HealthSleep.PERMS)
        if (hcOk) scope.launch { HealthSleep.sync(ctx) }
    }
    LaunchedEffect(Unit) { if (hcAvail) { hcOk = HealthSleep.granted(ctx); if (hcOk) HealthSleep.sync(ctx) } }

    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState())) {
        PageTitle(T("Schlaf"))
        Column(Modifier.fillMaxWidth().padding(top = 18.dp), horizontalAlignment = Alignment.CenterHorizontally) {
            if (shown != null) {
                val mins = ((shown.up - shown.bed) / 60_000L).toInt()
                val now = rememberFrameTime()   // Doppelpunkt pocht wie ein Herzschlag
                val pulse = heart(((now % 1200L) / 1200f))
                BigTime("${mins / 60}", pad2(mins % 60), 120.sp, hc.fg, hc.acc, colonAlpha = 0.35f + 0.65f * pulse)
                val label = if (hcOk) { if (sel < 0 || sel == 6) T("heute Nacht geschlafen") else T("Nacht auf %s geschlafen", dayLong(days[sel].dayOfWeek.value)) }
                    else if (sel < 0 || sel == 6) T("heute Nacht im Bett verbracht")
                    else T("Nacht auf %s im Bett verbracht", dayLong(days[sel].dayOfWeek.value))
                Text(label, color = hc.mut, fontSize = 16.sp, fontWeight = FontWeight.SemiBold, fontFamily = AppFont)
                Text(hm.format(Instant.ofEpochMilli(shown.bed).atZone(zone)) + " – " + hm.format(Instant.ofEpochMilli(shown.up).atZone(zone)) + " · " + T("Ziel %s Std.", goalText(sleep.goalMinutes)),
                    color = hc.mut, fontSize = 14.sp, fontFamily = AppFont, modifier = Modifier.padding(top = 4.dp))
            } else {
                BigTime("–", "––", 120.sp, hc.dim, hc.acc)
                Text(T("Noch keine Nacht aufgezeichnet"), color = hc.mut, fontSize = 16.sp, fontWeight = FontWeight.SemiBold, fontFamily = AppFont)
                Text(if (watchOn) T("Schalte abends auf der Uhr die Schlafenszeit ein – Horologium misst bis zum Wecker.") else T("Schlafwerte gibt es nur mit Smartwatch. Schalte den Abgleich in den Einstellungen ein."), color = hc.mut, fontSize = 14.sp, fontFamily = AppFont,
                    textAlign = TextAlign.Center, modifier = Modifier.padding(horizontal = 40.dp, vertical = 4.dp))
            }
            if (hcAvail && !hcOk) {
                TextAction(T("Schlaf aus Google Health übernehmen"), size = 16.sp) { hcLauncher.launch(HealthSleep.PERMS) }
            }
        }
        // Wochenbalken: lange drücken zeigt die Nacht, Finger seitlich schieben wechselt den Tag
        val goalH = sleep.goalMinutes / 60f; val max = 10f
        Box(Modifier.fillMaxWidth().padding(start = 28.dp, end = 28.dp, top = 26.dp).height(180.dp)
            .pointerInput(byDay) {
                awaitEachGesture {
                    val down = awaitFirstDown()
                    val w = size.width / 7f
                    fun idx(x: Float) = (x / w).toInt().coerceIn(0, 6)
                    val t0 = System.currentTimeMillis(); var active = false
                    while (true) {
                        val ev = awaitPointerEvent(); val c = ev.changes.first()
                        if (!active && System.currentTimeMillis() - t0 > 330) { active = true; sel = idx(c.position.x); releasedAt = 0; vtick() }
                        if (active) { val i = idx(c.position.x); if (i != sel) { sel = i; vtick() }; c.consume() }
                        if (!c.pressed) break
                    }
                    if (!active) { val i = idx(down.position.x); if (System.currentTimeMillis() - t0 > 330) { sel = i; vtick() } }
                    releasedAt = System.currentTimeMillis()
                }
            }) {
            val acc = hc.acc; val dim = hc.dim; val green = androidx.compose.ui.graphics.Color(0xFF4CD97B)
            Canvas(Modifier.fillMaxWidth().height(150.dp)) {
                val y = size.height - size.height * goalH / max
                drawLine(acc.copy(alpha = 0.5f), Offset(0f, y), Offset(size.width, y), 2f, pathEffect = PathEffect.dashPathEffect(floatArrayOf(10f, 10f)))
            }
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                byDay.forEachIndexed { i, n ->
                    val v = n?.let { (it.up - it.bed) / 3_600_000f } ?: 0f
                    val ok = v >= goalH - 0.01f
                    val on = i == (if (sel < 0) 6 else sel)
                    Column(Modifier.weight(1f), horizontalAlignment = Alignment.CenterHorizontally) {
                        Box(Modifier.height(150.dp), contentAlignment = Alignment.BottomCenter) {
                            // alle grau, der angetippte Tag leuchtet in der Akzentfarbe; was über das Ziel hinausgeht, ist grün
                            if (v > 0f) Column(Modifier.width(if (on) 14.dp else 10.dp).height((150 * (v / max).coerceAtMost(1f)).dp)
                                .then(if (on && sel >= 0) Modifier.shadow(10.dp, RoundedCornerShape(7.dp), ambientColor = acc, spotColor = acc) else Modifier)
                                .clip(RoundedCornerShape(7.dp))) {
                                val over = (v.coerceAtMost(max) - goalH).coerceAtLeast(0f)
                                if (over > 0f) Box(Modifier.fillMaxWidth().height((150 * over / max).dp).background(green))
                                Box(Modifier.fillMaxWidth().weight(1f).background(if (on && sel >= 0) acc else dim))
                            }
                        }
                        Gap(6)
                        Text(dayShort(days[i].dayOfWeek.value), color = if (on && sel >= 0) hc.acc else if (on) hc.fg else hc.mut, fontSize = 12.sp, fontWeight = if (on) FontWeight.Bold else FontWeight.SemiBold, fontFamily = AppFont)
                    }
                }
            }
        }
        Gap(150)   // Abstand, damit „Schlafenszeit“ erst beim Scrollen erscheint und nicht halb angeschnitten unten hängt
        Sec(T("Schlafenszeit"))
        CRow(T("Schlafziel"), T("%s Std.", goalText(sleep.goalMinutes)), accent = true, onClick = {
            store.updateSleep { s -> s.copy(goalMinutes = GOALS[(GOALS.indexOf(s.goalMinutes).coerceAtLeast(0) + 1) % GOALS.size]) }; tick()
        })
        val rem = if (sleep.reminder) sleep.reminderBefore else 0
        val remAt = SleepManager.bedtimeFor(ctx)?.first?.minusMinutes(rem.toLong())
        CRow(T("Erinnerung"), if (rem == 0) T("aus") else T("%d Min. vorher", rem) + (remAt?.let { " · " + hm.format(it) } ?: ""), onClick = {
            val n = REMIND[(REMIND.indexOf(rem).coerceAtLeast(0) + 1) % REMIND.size]
            store.updateSleep { s -> s.copy(reminder = n > 0, reminderBefore = if (n > 0) n else s.reminderBefore) }; tick()
        })
        Gap(30)
    }
}

private fun goalText(m: Int) = if (m % 60 == 0) "${m / 60}" else "${m / 60},5"

private fun dayLong(d: Int) = java.time.DayOfWeek.of(d).getDisplayName(java.time.format.TextStyle.FULL, java.util.Locale.getDefault())
