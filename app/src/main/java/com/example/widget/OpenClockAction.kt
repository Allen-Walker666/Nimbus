package com.example.widget

import android.content.Context
import android.content.Intent
import android.provider.AlarmClock
import androidx.glance.GlanceId
import androidx.glance.action.ActionParameters
import androidx.glance.appwidget.action.ActionCallback

/**
 * Safely opens the system Clock / Alarms app from a Glance widget on HyperOS 4 / Android 17.
 */
class OpenClockAction : ActionCallback {
    override suspend fun onAction(
        context: Context,
        glanceId: GlanceId,
        parameters: ActionParameters,
    ) {
        val pm = context.packageManager

        val showAlarmsIntent = Intent(AlarmClock.ACTION_SHOW_ALARMS).apply {
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        val alarmLaunched = runCatching {
            if (showAlarmsIntent.resolveActivity(pm) != null) {
                context.startActivity(showAlarmsIntent)
                true
            } else {
                false
            }
        }.getOrDefault(false)
        if (alarmLaunched) return

        val clockPackages = listOf(
            "com.android.deskclock",
            "com.google.android.deskclock",
            "com.sec.android.app.clockpackage",
        )
        for (pkg in clockPackages) {
            val launchIntent = runCatching {
                pm.getLaunchIntentForPackage(pkg)
            }.getOrNull()
            if (launchIntent != null) {
                launchIntent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                val started = runCatching {
                    context.startActivity(launchIntent)
                    true
                }.getOrDefault(false)
                if (started) return
            }
        }
    }
}
