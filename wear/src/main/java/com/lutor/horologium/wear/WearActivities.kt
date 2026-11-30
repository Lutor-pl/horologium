/*
 * Horologium – Wecker für Handy und Watch
 * © 2026 Lutor. Alle Rechte vorbehalten.
 */
package com.lutor.horologium.wear

import com.lutor.horologium.shared.T
import com.lutor.horologium.shared.durText
import com.lutor.horologium.shared.clockFormatter
import android.app.PendingIntent
import android.content.ComponentName
import android.content.Intent
import android.graphics.drawable.Icon
import android.os.Build
import android.os.Bundle
import android.view.WindowManager
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.outlined.Bedtime
import androidx.compose.material.icons.outlined.WbSunny
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.wear.compose.material3.Button
import androidx.wear.compose.material3.ButtonDefaults
import androidx.wear.compose.material3.Icon as WIcon
import androidx.wear.compose.material3.MaterialTheme
import androidx.wear.compose.material3.Text
import androidx.wear.protolayout.ActionBuilders
import androidx.wear.protolayout.ColorBuilders.argb
import androidx.wear.protolayout.DimensionBuilders.dp as pdp
import androidx.wear.protolayout.DimensionBuilders.expand
import androidx.wear.protolayout.DimensionBuilders.sp as psp
import androidx.wear.protolayout.LayoutElementBuilders
import androidx.wear.protolayout.ModifiersBuilders
import androidx.wear.protolayout.ResourceBuilders
import androidx.wear.protolayout.TimelineBuilders
import androidx.wear.tiles.RequestBuilders
import androidx.wear.tiles.TileBuilders
import androidx.wear.tiles.TileService
import androidx.wear.watchface.complications.data.ComplicationData
import androidx.wear.watchface.complications.data.ComplicationType
import androidx.wear.watchface.complications.data.MonochromaticImage
import androidx.wear.watchface.complications.data.MonochromaticImageComplicationData
import androidx.wear.watchface.complications.data.PlainComplicationText
import androidx.wear.watchface.complications.data.ShortTextComplicationData
import androidx.wear.watchface.complications.data.SmallImage
import androidx.wear.watchface.complications.data.SmallImageComplicationData
import androidx.wear.watchface.complications.data.SmallImageType
import androidx.wear.watchface.complications.datasource.ComplicationRequest
import androidx.wear.watchface.complications.datasource.SuspendingComplicationDataSourceService
import com.google.common.util.concurrent.Futures
import com.google.common.util.concurrent.ListenableFuture
import com.lutor.horologium.shared.RingService
import com.lutor.horologium.shared.Scheduler
import com.lutor.horologium.shared.SleepManager
import com.lutor.horologium.shared.Store
import kotlinx.coroutines.delay
import java.time.Duration
import java.time.ZonedDateTime

/** Klingel-Bildschirm auf der Watch, danach ggf. T("Guten Morgen · im Bett verbracht"). */
class WearRingActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        if (Build.VERSION.SDK_INT >= 27) { setShowWhenLocked(true); setTurnScreenOn(true) }
        window.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
        setContent {
            WearTheme {
                val st by RingService.ringing.collectAsStateWithLifecycle()
                val bed by RingService.lastBedSummary.collectAsStateWithLifecycle()
                val s = st
                if (s == null) {
                    val b = bed
                    if (b != null && System.currentTimeMillis() - b.second < 60_000L) MorningSummary(b.first, b.second) { RingService.lastBedSummary.value = null; finish() }
                    else LaunchedEffect(Unit) { finish() }
                    return@WearTheme
                }
                Column(Modifier.fillMaxSize().background(W.bg).padding(16.dp), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.Center) {
                    Text(if (s.kind == Scheduler.KIND_TIMER) T("Timer") else "${s.title} · ${s.subtitle}", color = W.muted, fontSize = 14.sp, fontWeight = FontWeight.Bold, textAlign = TextAlign.Center)
                    Text(if (s.kind == Scheduler.KIND_TIMER) "0:00" else s.time, fontSize = 64.sp, fontWeight = FontWeight.ExtraBold, color = MaterialTheme.colorScheme.primary)
                    Spacer(Modifier.height(12.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        if (s.kind != Scheduler.KIND_TIMER) Button(onClick = { RingService.snooze(this@WearRingActivity) }, modifier = Modifier.size(64.dp),
                            colors = ButtonDefaults.filledTonalButtonColors(), icon = { WIcon(Icons.Outlined.Bedtime, T("Schlummern")) }, label = {})
                        Button(onClick = { RingService.dismiss(this@WearRingActivity) }, modifier = Modifier.size(64.dp),
                            icon = { WIcon(Icons.Filled.Close, T("Aus")) }, label = {})
                    }
                }
            }
        }
    }
}

@androidx.compose.runtime.Composable
private fun MorningSummary(from: Long, to: Long, close: () -> Unit) {
    val goal = Store.get(androidx.compose.ui.platform.LocalContext.current).sleep.value.goalMinutes * 60_000L
    val dur = to - from
    LaunchedEffect(Unit) { delay(12_000); close() }
    Column(Modifier.fillMaxSize().background(W.bg).padding(horizontal = 28.dp), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.Center) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            WIcon(Icons.Outlined.WbSunny, null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(16.dp))
            Text(" " + T("Guten Morgen"), color = MaterialTheme.colorScheme.primary, fontWeight = FontWeight.Bold, fontSize = 13.sp)
        }
        Text(T("Im Bett verbracht"), color = W.muted, fontSize = 13.sp)
        Text(durText(dur / 60_000), fontSize = 40.sp, fontWeight = FontWeight.ExtraBold, color = MaterialTheme.colorScheme.primary)
        Text("${SleepManager.fmtTime(from)} – ${SleepManager.fmtTime(to)}", color = W.text, fontSize = 13.sp)
        val diff = (dur - goal) / 60_000
        Text(if (kotlin.math.abs(diff) < 5) T("Genau dein Ziel") else if (diff < 0) T("%s unter deinem Ziel", durText(-diff)) else T("%s über deinem Ziel", durText(diff)), color = W.muted, fontSize = 11.sp)
        Text(T("„Nicht stören“ ist wieder aus"), color = W.muted, fontSize = 11.sp)
        Spacer(Modifier.height(6.dp))
        Button(onClick = close, colors = ButtonDefaults.filledTonalButtonColors(), label = { Text(T("Schließen")) })
    }
}

/** T("Ins Bett"): Uhrzeit merken, Nicht stören an (Watch + Handy), kurz T("Gute Nacht"), dann geht das Display aus. */
class BedtimeActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        SleepManager.goToBed(this)
        val next = SleepManager.bedtimeFor(this)?.second
        val now = ZonedDateTime.now()
        setContent {
            WearTheme {
                LaunchedEffect(Unit) { delay(5_000); finish() }
                Column(Modifier.fillMaxSize().background(Color.Black).padding(28.dp), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.Center) {
                    WIcon(Icons.Outlined.Bedtime, null, tint = Color(0xFF5E6780), modifier = Modifier.size(30.dp))
                    Text(T("Gute Nacht"), color = Color(0xFFB4BCCD), fontSize = 18.sp, fontWeight = FontWeight.ExtraBold)
                    Text(T("Ins Bett um %s", SleepManager.fmtTime(System.currentTimeMillis())), color = Color(0xFF9AA3B8), fontSize = 13.sp)
                    if (next != null) {
                        val d = Duration.between(now, next).toMinutes()
                        Text(T("Noch %1\$s bis %2\$s", durText(d), clockFormatter().format(next)), color = Color(0xFF9AA3B8), fontSize = 13.sp, textAlign = TextAlign.Center)
                    }
                    Spacer(Modifier.height(8.dp))
                    Text(T("Nicht stören an · Watch & Handy"), color = Color(0xFF9AA3B8), fontSize = 11.sp, fontWeight = FontWeight.Bold,
                        modifier = Modifier.clip(RoundedCornerShape(50)).background(Color(0xFF141929)).padding(horizontal = 10.dp, vertical = 4.dp))
                    Text(T("Display geht gleich aus"), color = Color(0xFF8D96AB), fontSize = 10.sp, modifier = Modifier.padding(top = 6.dp))
                }
            }
        }
    }
}

/** Kachel T("Ins Bett") (seitlich vom Zifferblatt wischen). */
class BedTileService : TileService() {
    private val resVersion = "1"

    override fun onTileRequest(req: RequestBuilders.TileRequest): ListenableFuture<TileBuilders.Tile> {
        val next = Scheduler.nextAlarm(Store.get(this).alarmsAll.value)?.first?.timeText
        val launch = ModifiersBuilders.Clickable.Builder().setId("bed").setOnClick(
            ActionBuilders.LaunchAction.Builder().setAndroidActivity(
                ActionBuilders.AndroidActivity.Builder().setPackageName(packageName).setClassName(BedtimeActivity::class.java.name).build()
            ).build()
        ).build()
        fun txt(t: String, size: Float, color: Int, bold: Boolean = false) = LayoutElementBuilders.Text.Builder().setText(t)
            .setFontStyle(LayoutElementBuilders.FontStyle.Builder().setSize(psp(size)).setColor(argb(color))
                .setWeight(if (bold) LayoutElementBuilders.FONT_WEIGHT_BOLD else LayoutElementBuilders.FONT_WEIGHT_NORMAL).build()).build()
        val button = LayoutElementBuilders.Box.Builder()
            .setWidth(pdp(104f)).setHeight(pdp(104f))
            .setModifiers(ModifiersBuilders.Modifiers.Builder().setClickable(launch)
                .setBackground(ModifiersBuilders.Background.Builder().setColor(argb(0xFF8BA4EE.toInt()))
                    .setCorner(ModifiersBuilders.Corner.Builder().setRadius(pdp(52f)).build()).build()).build())
            .addContent(LayoutElementBuilders.Column.Builder()
                .addContent(LayoutElementBuilders.Image.Builder().setResourceId("moon").setWidth(pdp(30f)).setHeight(pdp(30f))
                    .setColorFilter(LayoutElementBuilders.ColorFilter.Builder().setTint(argb(0xFF0E1220.toInt())).build()).build())
                .addContent(txt(T("Ins Bett"), 15f, 0xFF0E1220.toInt(), true)).build())
            .build()
        val col = LayoutElementBuilders.Column.Builder()
            .setHorizontalAlignment(LayoutElementBuilders.HORIZONTAL_ALIGN_CENTER)
            .addContent(txt(T("Schlaf"), 13f, 0xFF9AA3B8.toInt()))
            .addContent(txt(if (next != null) T("Wecker um %s", next) else T("Kein Wecker aktiv"), 14f, 0xFFE8EAF2.toInt()))
            .addContent(LayoutElementBuilders.Spacer.Builder().setHeight(pdp(8f)).build())
            .addContent(button)
            .addContent(LayoutElementBuilders.Spacer.Builder().setHeight(pdp(8f)).build())
            .addContent(txt(T("„Nicht stören“ auf Watch & Handy"), 11f, 0xFF9AA3B8.toInt()))
            .build()
        val root = LayoutElementBuilders.Box.Builder().setWidth(expand()).setHeight(expand())
            .setVerticalAlignment(LayoutElementBuilders.VERTICAL_ALIGN_CENTER)
            .setHorizontalAlignment(LayoutElementBuilders.HORIZONTAL_ALIGN_CENTER)
            .addContent(col).build()
        val tile = TileBuilders.Tile.Builder().setResourcesVersion(resVersion).setFreshnessIntervalMillis(15 * 60_000L)
            .setTileTimeline(TimelineBuilders.Timeline.fromLayoutElement(root)).build()
        return Futures.immediateFuture(tile)
    }

    override fun onTileResourcesRequest(req: RequestBuilders.ResourcesRequest): ListenableFuture<ResourceBuilders.Resources> =
        Futures.immediateFuture(ResourceBuilders.Resources.Builder().setVersion(resVersion)
            .addIdToImageMapping("moon", ResourceBuilders.ImageResource.Builder().setAndroidResourceByResId(
                ResourceBuilders.AndroidImageResourceByResId.Builder().setResourceId(R.drawable.ic_moon).build()).build())
            .build())
}

/** Komplikation T("Ins Bett") fürs Zifferblatt. */
class BedComplicationService : SuspendingComplicationDataSourceService() {
    private fun tap(): PendingIntent = PendingIntent.getActivity(this, 0,
        Intent().setComponent(ComponentName(this, BedtimeActivity::class.java)).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK),
        PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT)

    private fun build(type: ComplicationType): ComplicationData? {
        val icon = Icon.createWithResource(this, R.drawable.ic_moon)
        val desc = PlainComplicationText.Builder(T("Ins Bett")).build()
        return when (type) {
            ComplicationType.SHORT_TEXT -> ShortTextComplicationData.Builder(PlainComplicationText.Builder(T("Bett")).build(), desc)
                .setMonochromaticImage(MonochromaticImage.Builder(icon).build()).setTapAction(tap()).build()
            ComplicationType.SMALL_IMAGE -> SmallImageComplicationData.Builder(SmallImage.Builder(icon, SmallImageType.ICON).build(), desc).setTapAction(tap()).build()
            ComplicationType.MONOCHROMATIC_IMAGE -> MonochromaticImageComplicationData.Builder(MonochromaticImage.Builder(icon).build(), desc).setTapAction(tap()).build()
            else -> null
        }
    }

    override suspend fun onComplicationRequest(request: ComplicationRequest): ComplicationData? = build(request.complicationType)
    override fun getPreviewData(type: ComplicationType): ComplicationData? = build(type)
}

@Suppress("unused") private val unusedFill = Modifier.fillMaxWidth()
