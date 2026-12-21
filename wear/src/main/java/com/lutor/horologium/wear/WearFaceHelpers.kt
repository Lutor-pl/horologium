/*
 * Horologium – Wecker für Handy und Watch
 * © 2026 Lutor. Alle Rechte vorbehalten.
 */
package com.lutor.horologium.wear

import android.app.Activity
import android.os.Bundle
import android.speech.tts.TextToSpeech
import android.speech.tts.UtteranceProgressListener
import androidx.wear.watchface.complications.data.ComplicationData
import androidx.wear.watchface.complications.data.ComplicationType
import androidx.wear.watchface.complications.data.PlainComplicationText
import androidx.wear.watchface.complications.data.ShortTextComplicationData
import androidx.wear.watchface.complications.datasource.ComplicationRequest
import androidx.wear.watchface.complications.datasource.SuspendingComplicationDataSourceService
import com.lutor.horologium.shared.Scheduler
import com.lutor.horologium.shared.Store
import com.lutor.horologium.shared.T
import java.time.LocalTime

/**
 * Unsichtbare Aktivität, die vom Zifferblatt beim Antippen gestartet wird:
 * spricht einen Satz mit der Sprachausgabe der Uhr und verschwindet wieder.
 */
abstract class SpeakActivity : Activity() {
    private var tts: TextToSpeech? = null
    abstract fun sentence(): String

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        tts = TextToSpeech(this) { st ->
            val t = tts ?: return@TextToSpeech
            if (st != TextToSpeech.SUCCESS) { finish(); return@TextToSpeech }
            t.language = java.util.Locale.getDefault()
            t.setOnUtteranceProgressListener(object : UtteranceProgressListener() {
                override fun onStart(id: String?) {}
                override fun onDone(id: String?) { runOnUiThread { finish() } }
                @Deprecated("Deprecated in Java") override fun onError(id: String?) { runOnUiThread { finish() } }
            })
            t.speak(sentence(), TextToSpeech.QUEUE_FLUSH, null, "horo")
        }
        // Sicherheit: nach 8 Sekunden in jedem Fall schließen
        window.decorView.postDelayed({ if (!isFinishing) finish() }, 8_000)
    }

    override fun onDestroy() { runCatching { tts?.stop(); tts?.shutdown() }; super.onDestroy() }
}

/** Stunden angetippt: Uhrzeit ansagen. */
class SpeakTimeActivity : SpeakActivity() {
    override fun sentence(): String {
        val n = LocalTime.now()
        return if (n.minute == 0) T("Es ist %d Uhr.", n.hour) else T("Es ist %1\$d Uhr %2\$d.", n.hour, n.minute)
    }
}

/** Minuten angetippt: der Running Gag. */
class SpeakGagActivity : SpeakActivity() {
    override fun sentence() = "Fuck you!"
}

/** Komplikation „Nächster Wecker“ für Zifferblätter: „Wecker 06:30“ bzw. „Wecker aus“. */
class NextAlarmComplication : SuspendingComplicationDataSourceService() {
    override fun getPreviewData(type: ComplicationType): ComplicationData? =
        if (type != ComplicationType.SHORT_TEXT) null else short("06:30")

    override suspend fun onComplicationRequest(request: ComplicationRequest): ComplicationData? {
        if (request.complicationType != ComplicationType.SHORT_TEXT) return null
        val next = Scheduler.nextAlarm(Store.get(this).alarmsAll.value)
        return short(next?.second?.toLocalTime()?.let { "%02d:%02d".format(it.hour, it.minute) } ?: T("aus"))
    }

    private fun short(time: String) = ShortTextComplicationData.Builder(
        PlainComplicationText.Builder(time).build(), PlainComplicationText.Builder(T("Nächster Wecker") + " " + time).build(),
    ).setTitle(PlainComplicationText.Builder(T("Wecker")).build())
        .setTapAction(android.app.PendingIntent.getActivity(this, 0, android.content.Intent(this, WearMainActivity::class.java), android.app.PendingIntent.FLAG_IMMUTABLE))
        .build()
}

/** Zifferblatt-Feld „Nächster Wecker“ neu laden (nach jeder Änderung der Wecker). */
fun refreshNextAlarmComplication(ctx: android.content.Context) = runCatching {
    androidx.wear.watchface.complications.datasource.ComplicationDataSourceUpdateRequester
        .create(ctx, android.content.ComponentName(ctx, NextAlarmComplication::class.java)).requestUpdateAll()
}
