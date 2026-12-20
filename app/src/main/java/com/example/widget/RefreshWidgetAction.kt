package com.example.widget

import android.content.Context
import androidx.glance.GlanceId
import androidx.glance.action.ActionParameters
import androidx.glance.appwidget.GlanceAppWidgetManager
import androidx.glance.appwidget.action.ActionCallback
import androidx.glance.appwidget.state.updateAppWidgetState
import com.example.appContainer
import com.example.worker.WeatherSyncWorker

class RefreshWidgetAction : ActionCallback {
    override suspend fun onAction(
        context: Context,
        glanceId: GlanceId,
        parameters: ActionParameters,
    ) {
        val paramId = parameters[KEY_WIDGET_ID]
        val appWidgetId = paramId ?: runCatching {
            GlanceAppWidgetManager(context).getAppWidgetId(glanceId)
        }.getOrDefault(-1)

        runCatching {
            updateAppWidgetState(context, glanceId) { prefs ->
                prefs[WeatherSyncWorker.KEY_IS_REFRESHING] = true
            }
            val info = if (appWidgetId > 0) {
                android.appwidget.AppWidgetManager.getInstance(context).getAppWidgetInfo(appWidgetId)
            } else null
            val is4x4 = info?.provider?.className?.endsWith("WeatherWidget4x4Receiver") == true
            if (is4x4) {
                WeatherWidget4x4().update(context, glanceId)
            } else {
                WeatherWidget4x2().update(context, glanceId)
            }
        }

        context.appContainer.updateScheduler.triggerImmediateUpdate(
            appWidgetId = if (appWidgetId > 0) appWidgetId else null
        )
    }

    companion object {
        val KEY_WIDGET_ID = ActionParameters.Key<Int>("widget_id")
    }
}
