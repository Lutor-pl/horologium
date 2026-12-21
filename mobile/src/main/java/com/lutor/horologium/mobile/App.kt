/*
 * Horologium – Wecker für Handy und Watch
 * © 2026 Lutor. Alle Rechte vorbehalten.
 */
package com.lutor.horologium.mobile

import android.app.Application
import com.lutor.horologium.shared.I18n
import com.lutor.horologium.shared.Notif
import com.lutor.horologium.shared.Platform
import com.lutor.horologium.shared.Scheduler
import com.lutor.horologium.shared.SleepManager
import com.lutor.horologium.shared.Store
import com.lutor.horologium.shared.SyncManager
import com.lutor.horologium.shared.TimerLogic

class HoroApp : Application() {
    override fun onCreate() {
        super.onCreate()
        Platform.isWatch = false
        Platform.smallIcon = R.drawable.ic_stat_horologium
        I18n.init(this)
        Notif.ensure(this)
        Store.get(this)
        TimerLogic.restore(this)
        Scheduler.rescheduleAll(this)
        SleepManager.scheduleReminder(this)
        SyncManager.push(this)
        // Kartendaten schon im Hintergrund laden, damit die Weltzeit sofort flüssig erscheint.
        Thread({ runCatching { WorldData.cities(this); WorldData.land(this); WorldData.borders(this); WorldData.places(this) } }, "horo-preload")
            .apply { priority = Thread.MIN_PRIORITY }.start()
    }

    override fun onConfigurationChanged(newConfig: android.content.res.Configuration) {
        super.onConfigurationChanged(newConfig)
        I18n.refreshClock(this)
        Notif.ensure(this)   // Kanalnamen in neuer Sprache
    }
}
