package com.volt.batterywidget.ui.widget

import android.appwidget.AppWidgetManager
import android.content.Context
import androidx.glance.appwidget.GlanceAppWidget
import androidx.glance.appwidget.GlanceAppWidgetReceiver
import com.volt.batterywidget.work.BatteryRefreshCoordinator
import com.volt.batterywidget.work.VoltWorkScheduler
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch

class VoltWidgetReceiver : GlanceAppWidgetReceiver() {

    override val glanceAppWidget: GlanceAppWidget = VoltGlanceWidget()

    override fun onEnabled(context: Context) {
        super.onEnabled(context)
        VoltWorkScheduler.ensurePeriodicRefresh(context)
    }

    override fun onUpdate(
        context: Context,
        appWidgetManager: AppWidgetManager,
        appWidgetIds: IntArray
    ) {
        super.onUpdate(context, appWidgetManager, appWidgetIds)
        VoltWorkScheduler.ensurePeriodicRefresh(context)
        val pendingResult = goAsync()
        CoroutineScope(SupervisorJob() + Dispatchers.IO).launch {
            try {
                BatteryRefreshCoordinator.refreshNow(context, showRefreshingIndicator = false)
            } finally {
                pendingResult.finish()
            }
        }
    }
}
