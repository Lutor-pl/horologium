/*
 * Horologium – Wecker für Handy und Watch
 * © 2026 Lutor. Alle Rechte vorbehalten.
 */
package com.lutor.horologium.mobile

import android.content.Context
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Text
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.health.connect.client.HealthConnectClient
import androidx.health.connect.client.PermissionController
import androidx.health.connect.client.permission.HealthPermission
import androidx.health.connect.client.records.SleepSessionRecord
import androidx.health.connect.client.request.ReadRecordsRequest
import androidx.health.connect.client.time.TimeRangeFilter
import com.lutor.horologium.shared.Night
import com.lutor.horologium.shared.Store
import com.lutor.horologium.shared.T
import java.time.Instant
import java.time.temporal.ChronoUnit

/**
 * Schlaf aus Health Connect: Die Pixel Watch schreibt ihre Schlafmessung über die Google-Health-/Fitbit-App
 * dorthin. Horologium liest die Schlafphasen der letzten 14 Tage und zeigt sie auf der Schlaf-Seite.
 */
object HealthSleep {
    val PERMS = setOf(HealthPermission.getReadPermission(SleepSessionRecord::class))

    fun available(ctx: Context) = HealthConnectClient.getSdkStatus(ctx) == HealthConnectClient.SDK_AVAILABLE

    fun permissionContract() = PermissionController.createRequestPermissionResultContract()

    suspend fun granted(ctx: Context): Boolean = runCatching {
        HealthConnectClient.getOrCreate(ctx).permissionController.getGrantedPermissions().containsAll(PERMS)
    }.getOrDefault(false)

    /** Liest die Nächte und übernimmt sie in den Speicher. Gibt die Anzahl gefundener Nächte zurück. */
    suspend fun sync(ctx: Context): Int {
        if (!available(ctx) || !granted(ctx)) return 0
        return runCatching {
            val now = Instant.now()
            val res = HealthConnectClient.getOrCreate(ctx).readRecords(
                ReadRecordsRequest(SleepSessionRecord::class, TimeRangeFilter.between(now.minus(14, ChronoUnit.DAYS), now)))
            // Nur Schlaf ab 2 Std. (Nickerchen auslassen); Wachphasen innerhalb der Nacht zählen nicht mit
            val nights = res.records.mapNotNull { r ->
                val awake = r.stages.filter { it.stage == SleepSessionRecord.STAGE_TYPE_AWAKE || it.stage == SleepSessionRecord.STAGE_TYPE_OUT_OF_BED }
                    .sumOf { it.endTime.toEpochMilli() - it.startTime.toEpochMilli() }
                val bed = r.startTime.toEpochMilli(); val up = r.endTime.toEpochMilli()
                if (up - bed < 2 * 3_600_000L) null else Night(bed, up - awake)
            }
            Store.get(ctx).importNights(nights)
            nights.size
        }.getOrDefault(0)
    }
}

/** Erklärseite, die Health Connect beim Erteilen der Berechtigung anzeigt. */
class HealthPrivacyActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContent {
            HoroTheme {
                Column(Modifier.fillMaxSize().background(hc.bg).padding(28.dp)) {
                    Text(T("Schlafdaten in Horologium"), color = hc.fg, fontSize = 24.sp, fontFamily = AppFont)
                    Text(T("Horologium liest aus Health Connect nur deine Schlafzeiten der letzten 14 Tage, um sie auf der Schlaf-Seite anzuzeigen. Die Daten bleiben auf deinen Geräten (Handy und Uhr) und werden nicht ins Internet übertragen."),
                        color = hc.mut, fontSize = 16.sp, fontFamily = AppFont, modifier = Modifier.padding(top = 14.dp))
                }
            }
        }
    }
}
