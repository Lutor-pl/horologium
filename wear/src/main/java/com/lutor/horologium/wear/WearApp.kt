/*
 * Horologium – Wecker für Handy und Watch
 * © 2026 Lutor. Alle Rechte vorbehalten.
 */
package com.lutor.horologium.wear

import android.app.Application
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontVariation
import androidx.compose.ui.text.font.FontWeight
import androidx.wear.compose.material3.ColorScheme
import androidx.wear.compose.material3.MaterialTheme
import androidx.wear.compose.material3.Typography
import androidx.wear.compose.material3.dynamicColorScheme
import com.lutor.horologium.shared.Notif
import com.lutor.horologium.shared.Platform
import com.lutor.horologium.shared.Scheduler
import com.lutor.horologium.shared.Store
import com.lutor.horologium.shared.SyncManager
import com.lutor.horologium.shared.TimerLogic
import com.lutor.horologium.shared.Tones
import com.lutor.horologium.shared.R as SR

import kotlinx.coroutines.launch

class WearApp : Application() {
    override fun onCreate() {
        super.onCreate()
        Platform.isWatch = true
        Platform.smallIcon = R.drawable.ic_stat_horologium
        com.lutor.horologium.shared.I18n.init(this)
        Notif.ensure(this)
        Store.get(this)
        TimerLogic.restore(this)
        com.lutor.horologium.shared.StopwatchLogic.load(this)
        WearOngoing.start(this)
        com.lutor.horologium.shared.RingService.onAlarmOff = { WearBedtime.turnOff(it) }
        Scheduler.rescheduleAll(this)
        // Tonliste der Uhr abseits des Hauptthreads einlesen (RingtoneManager ist langsam).
        Thread({ runCatching { Tones.publishLocal(this) } }, "horo-tones").apply { priority = Thread.MIN_PRIORITY }.start()
        SyncManager.push(this)
        // Zifferblatt-Feld „Nächster Wecker“ aktuell halten
        kotlinx.coroutines.CoroutineScope(kotlinx.coroutines.Dispatchers.Default).launch {
            Store.get(this@WearApp).alarmsAll.collect { refreshNextAlarmComplication(this@WearApp) }
        }
    }

    override fun onConfigurationChanged(newConfig: android.content.res.Configuration) {
        super.onConfigurationChanged(newConfig)
        com.lutor.horologium.shared.I18n.refreshClock(this)
        Notif.ensure(this)
    }
}

object W {
    val del = androidx.compose.ui.graphics.Color(0xFFD64545)
    val bg = Color(0xFF0E1220)
    val surf = Color(0xFF171C2E)
    val surf2 = Color(0xFF22304A)
    val text = Color(0xFFE8EAF2)
    val muted = Color(0xFF9AA3B8)
    val accent = Color(0xFF8BA4EE)
    val onAccent = Color(0xFF0E1220)
    val warnBg = Color(0xFF3A2A12)
    val warnFg = Color(0xFFFFD27A)
    val okBg = Color(0xFF13261F)
    val okFg = Color(0xFF9BE7C1)
}

@OptIn(androidx.compose.ui.text.ExperimentalTextApi::class)
private fun mr(w: Int) = Font(SR.font.redhat_display, FontWeight(w), variationSettings = FontVariation.Settings(FontVariation.weight(w)))
@OptIn(androidx.compose.ui.text.ExperimentalTextApi::class)
val AppFont = FontFamily(mr(200), mr(300), mr(400), mr(500), mr(600), mr(700), mr(800))

private val BlueScheme = ColorScheme(
    primary = W.accent, onPrimary = W.onAccent,
    primaryContainer = Color(0xFF2B3450), onPrimaryContainer = W.text,
    secondaryContainer = W.surf2, onSecondaryContainer = W.text,
    surfaceContainer = W.surf, surfaceContainerLow = W.surf, surfaceContainerHigh = W.surf2,
    onSurface = W.text, onSurfaceVariant = W.muted, background = Color.Black, onBackground = W.text,
)

@Composable
fun WearTheme(content: @Composable () -> Unit) {
    // Farbe vom Zifferblatt (Wear OS 6), sonst Blau – Hintergrund bleibt immer dunkel.
    val dyn = dynamicColorScheme(LocalContext.current)
    val t = Typography()
    fun TextStyle.m() = copy(fontFamily = AppFont)
    MaterialTheme(
        colorScheme = dyn ?: BlueScheme,
        typography = Typography(
            displayLarge = t.displayLarge.m(), displayMedium = t.displayMedium.m(), displaySmall = t.displaySmall.m(),
            titleLarge = t.titleLarge.m(), titleMedium = t.titleMedium.m(), titleSmall = t.titleSmall.m(),
            labelLarge = t.labelLarge.m(), labelMedium = t.labelMedium.m(), labelSmall = t.labelSmall.m(),
            bodyLarge = t.bodyLarge.m(), bodyMedium = t.bodyMedium.m(), bodySmall = t.bodySmall.m(),
        ),
        content = content,
    )
}
