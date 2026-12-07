package com.volt.batterywidget

import android.app.Application
import com.volt.batterywidget.work.VoltWorkScheduler

class VoltApplication : Application() {
    override fun onCreate() {
        super.onCreate()
        VoltWorkScheduler.ensurePeriodicRefresh(this)
    }
}
