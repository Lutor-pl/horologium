/*
 * Horologium – Wecker für Handy und Watch
 * © 2026 Lutor. Alle Rechte vorbehalten.
 */
package com.lutor.horologium.mobile

import com.lutor.horologium.shared.T
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

val cs @Composable get() = MaterialTheme.colorScheme

@Composable
fun Card(modifier: Modifier = Modifier, color: Color = cs.surfaceContainer, radius: Int = 28, pad: PaddingValues = PaddingValues(horizontal = 18.dp, vertical = 14.dp), content: @Composable () -> Unit) {
    Box(modifier.clip(RoundedCornerShape(radius.dp)).background(color).padding(pad)) { content() }
}

@Composable
fun SectionLabel(text: String, modifier: Modifier = Modifier) =
    Text(text, modifier.padding(start = 4.dp, top = 4.dp), style = MaterialTheme.typography.labelLarge, color = cs.onSurfaceVariant)

/** Einstellungszeile: Titel, optional Untertitel, rechts Wert oder Element. */
@Composable
fun SettingRow(title: String, sub: String? = null, value: String? = null, divider: Boolean = true, onClick: (() -> Unit)? = null,
               shape: androidx.compose.ui.graphics.Shape? = null, trailing: (@Composable RowScope.() -> Unit)? = null) {
    Column {
        Row(
            Modifier.fillMaxWidth()
                .then(if (shape != null) Modifier.tile(shape, tileColor) else Modifier)
                .then(if (onClick != null) Modifier.clickable(role = Role.Button, onClick = onClick) else Modifier)
                .heightIn(min = if (shape != null) 58.dp else 52.dp)
                .padding(horizontal = if (shape != null) 20.dp else 0.dp, vertical = 6.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Column(Modifier.weight(1f)) {
                Text(title, fontSize = 15.sp, fontWeight = FontWeight.SemiBold)
                if (sub != null) Text(sub, fontSize = 13.sp, color = cs.onSurfaceVariant)
            }
            if (value != null) Text(value, fontSize = 14.sp, color = cs.onSurfaceVariant, textAlign = TextAlign.End, modifier = Modifier.padding(start = 8.dp))
            if (trailing != null) trailing()
            else if (onClick != null) Icon(Icons.AutoMirrored.Filled.KeyboardArrowRight, null, tint = cs.onSurfaceVariant)
        }
        if (divider && shape == null) HorizontalDivider(color = cs.outlineVariant)
    }
}

@Composable
fun DayPills(days: Set<Int>, size: Int = 30, onToggle: ((Int) -> Unit)? = null, onColor: Color = cs.primary, onText: Color = cs.onPrimary, offColor: Color = cs.surfaceContainerHighest, offText: Color = cs.onSurfaceVariant) {
    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
        for (d in 1..7) {
            val on = d in days
            Box(
                Modifier.size(size.dp).clip(CircleShape).background(if (on) onColor else offColor)
                    .then(if (onToggle != null) Modifier.clickable(role = Role.Checkbox) { onToggle(d) } else Modifier),
                contentAlignment = Alignment.Center,
            ) { CenteredLetter(com.lutor.horologium.shared.Scheduler.dayShort(d).take(if (size >= 40) 1 else 2), if (on) onText else offText, (size * 0.42f)) }
        }
    }
}

@Composable
fun warnColors(): Pair<Color, Color> = if (isDark()) Signal.warnBgDark to Signal.warnFgDark else Signal.warnBgLight to Signal.warnFgLight

@Composable
fun okColors(): Pair<Color, Color> = if (isDark()) Signal.okBgDark to Signal.okFgDark else Signal.okBgLight to Signal.okFgLight

/** Erscheint nur, wenn die automatische Synchronisierung fehlgeschlagen ist. */
@Composable
fun SyncFailedBanner(onSync: () -> Unit, busy: Boolean) {
    val (bg, fg) = warnColors()
    Row(
        Modifier.fillMaxWidth().clip(RoundedCornerShape(16.dp)).background(bg).padding(start = 14.dp, end = 6.dp, top = 6.dp, bottom = 6.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(Icons.Filled.Warning, null, tint = fg, modifier = Modifier.size(18.dp))
        Spacer(Modifier.width(10.dp))
        Text(T("Automatische Synchronisierung fehlgeschlagen. Jetzt erneut versuchen?"), color = fg, fontSize = 13.sp, fontWeight = FontWeight.SemiBold, modifier = Modifier.weight(1f))
        Button(onClick = onSync, enabled = !busy, colors = ButtonDefaults.buttonColors(containerColor = fg, contentColor = bg), shape = RoundedCornerShape(12.dp), contentPadding = PaddingValues(horizontal = 12.dp)) {
            Icon(Icons.Filled.Refresh, null, modifier = Modifier.size(16.dp)); Spacer(Modifier.width(6.dp))
            Text(if (busy) "…" else T("Synchronisieren"), fontSize = 13.sp)
        }
    }
}

@Composable
fun WarnChip(text: String) {
    val (bg, fg) = warnColors()
    Row(Modifier.clip(RoundedCornerShape(8.dp)).background(bg).padding(horizontal = 8.dp, vertical = 2.dp), verticalAlignment = Alignment.CenterVertically) {
        Icon(Icons.Filled.Refresh, null, tint = fg, modifier = Modifier.size(12.dp)); Spacer(Modifier.width(4.dp))
        Text(text, color = fg, fontSize = 12.sp, fontWeight = FontWeight.Bold)
    }
}

@Composable
fun ScreenTitle(text: String, modifier: Modifier = Modifier) =
    Text(text, modifier, style = MaterialTheme.typography.headlineSmall)


/** Buchstabe exakt mittig im Kreis – ohne die zusätzlichen Schrift-Abstände oben/unten. */
@Composable
fun CenteredLetter(t: String, color: Color, sizeSp: Float) {
    Text(t, color = color, fontSize = sizeSp.sp, fontWeight = FontWeight.ExtraBold, textAlign = androidx.compose.ui.text.style.TextAlign.Center,
        style = androidx.compose.ui.text.TextStyle(
            platformStyle = androidx.compose.ui.text.PlatformTextStyle(includeFontPadding = false),
            lineHeight = sizeSp.sp,
            lineHeightStyle = androidx.compose.ui.text.style.LineHeightStyle(
                androidx.compose.ui.text.style.LineHeightStyle.Alignment.Center,
                androidx.compose.ui.text.style.LineHeightStyle.Trim.Both)))
}

/** Kleiner Tag-Kreis mit zentriertem Buchstaben. */
@Composable
fun DayDot(letter: String, size: Int, bg: Color, fg: Color) {
    Box(Modifier.size(size.dp).clip(CircleShape).background(bg), contentAlignment = Alignment.Center) { CenteredLetter(letter, fg, size * 0.5f) }
}

/**
 * Gruppierte Kacheln (wie Android-Benachrichtigungen): die erste Kachel ist oben stark gerundet,
 * die letzte unten, dazwischen kleinere Rundung. Zwischen den Kacheln 4 dp Abstand.
 */
fun groupShape(i: Int, n: Int, outer: Int = 28, inner: Int = 14): androidx.compose.ui.graphics.Shape {
    val top = if (i == 0) outer else inner
    val bottom = if (i == n - 1) outer else inner
    return RoundedCornerShape(top.dp, top.dp, bottom.dp, bottom.dp)
}

/** Abstand zwischen gruppierten Kacheln. */
val TileGap = 4.dp

/** Hintergrund einer Kachel innerhalb eines Fensters (etwas heller als das Fenster). */
val tileColor @Composable get() = cs.surfaceContainerHighest

fun Modifier.tile(shape: androidx.compose.ui.graphics.Shape, color: Color) = this.fillMaxWidth().clip(shape).background(color)
