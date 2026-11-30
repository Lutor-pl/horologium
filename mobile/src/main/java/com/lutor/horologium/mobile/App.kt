/*
 * Horologium – Wecker für Handy und Watch
 * © 2026 Lutor. Alle Rechte vorbehalten.
 */
package com.lutor.horologium.mobile

import android.app.Application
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
        Notif.ensure(this)
        Store.get(this)
        TimerLogic.restore(this)
        Scheduler.rescheduleAll(this)
        SleepManager.scheduleReminder(this)
        SyncManager.push(this)
    }
}
