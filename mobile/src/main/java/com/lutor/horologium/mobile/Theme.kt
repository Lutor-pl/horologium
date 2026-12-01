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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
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
val AppFont = FontFamily(appFont(400), appFont(500), appFont(600), appFont(700), appFont(800))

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

@Composable
fun HoroTheme(dynamic: Boolean = true, content: @Composable () -> Unit) {
    val dark = isSystemInDarkTheme()
    val ctx = LocalContext.current
    val scheme: ColorScheme = when {
        dynamic && Build.VERSION.SDK_INT >= 31 -> if (dark) dynamicDarkColorScheme(ctx) else dynamicLightColorScheme(ctx)
        dark -> DarkBlue
        else -> LightBlue
    }
    MaterialTheme(colorScheme = scheme, typography = HTypography, content = content)
}

@Composable
fun isDark() = isSystemInDarkTheme()
