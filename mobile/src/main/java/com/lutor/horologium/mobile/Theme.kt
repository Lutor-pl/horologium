/*
 * Horologium – Wecker für Handy und Watch
 * © 2026 Lutor. Alle Rechte vorbehalten.
 */
package com.lutor.horologium.mobile

import android.os.Build
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.ColorScheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Typography
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.dynamicDarkColorScheme
import androidx.compose.material3.dynamicLightColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.setValue
import androidx.compose.runtime.collectAsState
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontVariation
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.sp
import com.lutor.horologium.shared.R as SR

// Standardfarben (Blau) – gelten, wenn Android keine Systemfarbe liefert.
private val LightBlue = lightColorScheme(
    primary = Color(0xFF293D7A), onPrimary = Color.White,
    primaryContainer = Color(0xFFC9D2ED), onPrimaryContainer = Color(0xFF181C25),
    secondaryContainer = Color(0xFFE2E7F3), onSecondaryContainer = Color(0xFF181C25),
    background = Color(0xFFF2F3F8), onBackground = Color(0xFF181C25),
    surface = Color(0xFFF2F3F8), onSurface = Color(0xFF181C25),
    surfaceContainer = Color(0xFFFFFFFF), surfaceContainerHigh = Color(0xFFFFFFFF),
    surfaceContainerLow = Color(0xFFFFFFFF), surfaceContainerHighest = Color(0xFFE2E7F3),
    surfaceVariant = Color(0xFFE2E7F3), onSurfaceVariant = Color(0xFF535765),
    outline = Color(0xFFCACED8), outlineVariant = Color(0xFFE0E3EB),
)
private val DarkBlue = darkColorScheme(
    primary = Color(0xFF8BA4EE), onPrimary = Color(0xFF0E1220),
    primaryContainer = Color(0xFF2B3450), onPrimaryContainer = Color(0xFFE8EAF2),
    secondaryContainer = Color(0xFF22304A), onSecondaryContainer = Color(0xFFE8EAF2),
    background = Color(0xFF0E1220), onBackground = Color(0xFFE8EAF2),
    surface = Color(0xFF0E1220), onSurface = Color(0xFFE8EAF2),
    surfaceContainer = Color(0xFF171C2E), surfaceContainerHigh = Color(0xFF171C2E),
    surfaceContainerLow = Color(0xFF141929), surfaceContainerHighest = Color(0xFF22304A),
    surfaceVariant = Color(0xFF22304A), onSurfaceVariant = Color(0xFF9AA3B8),
    outline = Color(0xFF39415C), outlineVariant = Color(0xFF252B40),
)

/** Signalfarben – bleiben unabhängig von der Systemfarbe gleich. */
object Signal {
    val warnBgDark = Color(0xFF3A2A12); val warnFgDark = Color(0xFFFFD27A)
    val warnBgLight = Color(0xFFFCEBD6); val warnFgLight = Color(0xFF6B3E0E)
    val okBgDark = Color(0xFF13261F); val okFgDark = Color(0xFF9BE7C1)
    val okBgLight = Color(0xFFDDF3E6); val okFgLight = Color(0xFF1C5A3A)
    val orange = Color(0xFFFF8A3D)
}

@OptIn(androidx.compose.ui.text.ExperimentalTextApi::class)
private fun appFont(w: Int) = Font(SR.font.redhat_display, FontWeight(w), variationSettings = FontVariation.Settings(FontVariation.weight(w)))

@OptIn(androidx.compose.ui.text.ExperimentalTextApi::class)
val AppFont = FontFamily(appFont(200), appFont(300), appFont(400), appFont(500), appFont(600), appFont(700), appFont(800))

private val base = Typography()
private fun TextStyle.m() = copy(fontFamily = AppFont)
val HTypography = Typography(
    displayLarge = base.displayLarge.m().copy(fontWeight = FontWeight.ExtraBold),
    displayMedium = base.displayMedium.m().copy(fontWeight = FontWeight.ExtraBold),
    displaySmall = base.displaySmall.m().copy(fontWeight = FontWeight.ExtraBold),
    headlineLarge = base.headlineLarge.m().copy(fontWeight = FontWeight.ExtraBold),
    headlineMedium = base.headlineMedium.m().copy(fontWeight = FontWeight.ExtraBold),
    headlineSmall = base.headlineSmall.m().copy(fontWeight = FontWeight.ExtraBold, fontSize = 24.sp),
    titleLarge = base.titleLarge.m().copy(fontWeight = FontWeight.Bold),
    titleMedium = base.titleMedium.m().copy(fontWeight = FontWeight.Bold),
    titleSmall = base.titleSmall.m().copy(fontWeight = FontWeight.Bold),
    bodyLarge = base.bodyLarge.m(), bodyMedium = base.bodyMedium.m(), bodySmall = base.bodySmall.m(),
    labelLarge = base.labelLarge.m().copy(fontWeight = FontWeight.Bold),
    labelMedium = base.labelMedium.m().copy(fontWeight = FontWeight.SemiBold),
    labelSmall = base.labelSmall.m().copy(fontWeight = FontWeight.SemiBold),
)

/** Farben des Designs C (schwarz/warmweiß, dünne Schrift, eine Akzentfarbe). */
data class HoroColors(
    val dark: Boolean, val bg: Color, val fg: Color, val mut: Color, val dim: Color,
    val line: Color, val sheet: Color, val acc: Color, val accL: Color,
)

val LocalHoro = androidx.compose.runtime.staticCompositionLocalOf { HoroColors(true, Color.Black, Color(0xFFE8EAF2), Color(0xFF8A90A0), Color(0xFF4A505C), Color(0xFF1C1F27), Color(0xFF0C0E13), Color(0xFFFF8C32), Color(0xFFFFB25C)) }
val hc: HoroColors @Composable get() = LocalHoro.current

/** Akzentfarben: Schlüssel, Name, dunkel, dunkel-hell, hell, hell-hell. */
data class Accent(val key: String, val label: String, val dark: Long, val darkL: Long, val light: Long, val lightL: Long)
val ACCENTS = listOf(
    Accent("orange", "Orange", 0xFFFF8C32, 0xFFFFB25C, 0xFFEE7616, 0xFFF39A4A),
    Accent("rot", "Rot", 0xFFFF5A52, 0xFFFF8A84, 0xFFD93A33, 0xFFE66A64),
    Accent("rosa", "Rosa", 0xFFFF6FA8, 0xFFFF9BC4, 0xFFD9407E, 0xFFE570A0),
    Accent("lila", "Lila", 0xFFB07CFF, 0xFFCBA6FF, 0xFF7A45D9, 0xFF9C72E6),
    Accent("blau", "Blau", 0xFF5C9DFF, 0xFF8DBBFF, 0xFF2F6FD9, 0xFF5E8FE6),
    Accent("tuerkis", "Türkis", 0xFF2FD3C6, 0xFF6FE3DA, 0xFF0E9E93, 0xFF3DB8AE),
    Accent("gruen", "Grün", 0xFF5CD47A, 0xFF8DE3A2, 0xFF24A046, 0xFF52B86C),
    Accent("gelb", "Gelb", 0xFFFFD23F, 0xFFFFE07A, 0xFFC99A00, 0xFFD9B233),
)

/** Design-Einstellung (System / Hell / Dunkel) – lokal auf dem Handy. */
object UiMode {
    var theme by androidx.compose.runtime.mutableStateOf("sys")
    fun load(ctx: android.content.Context) { theme = com.lutor.horologium.shared.Store.get(ctx).getString("theme") ?: "sys" }
    fun set(ctx: android.content.Context, t: String) { theme = t; com.lutor.horologium.shared.Store.get(ctx).putString("theme", t) }
}

/** Systemfarbe von Android (ab Android 12), sonst Orange. */
fun systemAccent(ctx: android.content.Context, dark: Boolean): Color =
    if (Build.VERSION.SDK_INT >= 31) (if (dark) dynamicDarkColorScheme(ctx) else dynamicLightColorScheme(ctx)).primary
    else Color(if (dark) 0xFFFF8C32 else 0xFFEE7616)

@Composable
fun HoroTheme(content: @Composable () -> Unit) {
    val ctx = LocalContext.current
    val sysDark = isSystemInDarkTheme()
    val dark = when (UiMode.theme) { "dark" -> true; "light" -> false; else -> sysDark }
    val ui by com.lutor.horologium.shared.Store.get(ctx).ui.collectAsState()
    val acc: Color; val accL: Color
    if (ui.accentKey == "sys") { acc = systemAccent(ctx, dark); accL = androidx.compose.ui.graphics.lerp(acc, Color.White, 0.3f) }
    else { val a = ACCENTS.firstOrNull { it.key == ui.accentKey } ?: ACCENTS[0]; acc = Color(if (dark) a.dark else a.light); accL = Color(if (dark) a.darkL else a.lightL) }
    val h = if (dark) HoroColors(true, Color.Black, Color(0xFFE8EAF2), Color(0xFF8A90A0), Color(0xFF4A505C), Color(0xFF1C1F27), Color(0xFF0C0E13), acc, accL)
        else HoroColors(false, Color(0xFFFBF8F4), Color(0xFF1D1B19), Color(0xFF8C857E), Color(0xFFC9C2BA), Color(0xFFEDE6DD), Color.White, acc, accL)
    // Material-Farben passend zum Design (für Dialoge, Textfelder, System-Elemente)
    val scheme = (if (dark) darkColorScheme() else lightColorScheme()).copy(
        primary = acc, onPrimary = if (dark) Color(0xFF120800) else Color.White, secondary = acc,
        background = h.bg, onBackground = h.fg, surface = h.sheet, onSurface = h.fg,
        surfaceContainer = h.sheet, surfaceContainerHigh = h.sheet, surfaceContainerHighest = h.line, surfaceContainerLow = h.sheet,
        surfaceVariant = h.line, onSurfaceVariant = h.mut, outline = h.dim, outlineVariant = h.line,
    )
    // Statusleiste/Navigationsleiste hell oder dunkel passend zum Design
    val act = ctx as? android.app.Activity
    androidx.compose.runtime.SideEffect {
        act?.window?.let { w -> androidx.core.view.WindowCompat.getInsetsController(w, w.decorView).apply { isAppearanceLightStatusBars = !dark; isAppearanceLightNavigationBars = !dark } }
    }
    androidx.compose.runtime.CompositionLocalProvider(LocalHoro provides h) {
        MaterialTheme(colorScheme = scheme, typography = HTypography, content = content)
    }
}

@Composable
fun isDark() = hc.dark
