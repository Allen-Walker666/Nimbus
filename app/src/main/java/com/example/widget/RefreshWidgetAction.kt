package com.example.widget

import android.content.Context
import androidx.glance.GlanceId
import androidx.glance.action.ActionParameters
import androidx.glance.appwidget.GlanceAppWidgetManager
import androidx.glance.appwidget.action.ActionCallback
import com.example.appContainer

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

        context.appContainer.updateScheduler.triggerImmediateUpdate(
            appWidgetId = if (appWidgetId > 0) appWidgetId else null
        )
    }

    companion object {
        val KEY_WIDGET_ID = ActionParameters.Key<Int>("widget_id")
    }
}
