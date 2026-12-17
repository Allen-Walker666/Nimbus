package com.example.worker

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import com.example.appContainer
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch

class WidgetAlarmReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        val action = intent.action ?: return
        val pendingResult = goAsync()
        val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
        scope.launch {
            try {
                val scheduler = context.appContainer.updateScheduler
                when (action) {
                    Intent.ACTION_BOOT_COMPLETED,
                    Intent.ACTION_MY_PACKAGE_REPLACED -> {
                        scheduler.rescheduleAll()
                        scheduler.triggerImmediateUpdate()
                    }
                    WidgetUpdateScheduler.ACTION_WIDGET_ALARM_SYNC -> {
                        scheduler.triggerImmediateUpdate()
                        scheduler.rescheduleAll()
                    }
                    WidgetUpdateScheduler.ACTION_WIDGET_CLOCK_TICK -> {
                        com.example.widget.WeatherWidget4x4.updateClockForAll4x4Widgets(context)
                        scheduler.scheduleClockTickIfNeeded()
                    }
                }
            } finally {
                pendingResult.finish()
            }
        }
    }
}
