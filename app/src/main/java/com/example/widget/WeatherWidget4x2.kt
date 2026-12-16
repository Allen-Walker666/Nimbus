package com.example.widget

import android.appwidget.AppWidgetManager
import android.content.Context
import android.widget.RemoteViews
import androidx.compose.ui.unit.DpSize
import androidx.compose.ui.unit.dp
import androidx.datastore.preferences.core.Preferences
import androidx.glance.GlanceId
import androidx.glance.appwidget.GlanceAppWidget
import androidx.glance.appwidget.GlanceAppWidgetManager
import androidx.glance.appwidget.GlanceAppWidgetReceiver
import androidx.glance.appwidget.SizeMode
import androidx.glance.appwidget.provideContent
import androidx.glance.currentState
import androidx.glance.state.GlanceStateDefinition
import androidx.glance.state.PreferencesGlanceStateDefinition
import com.example.appContainer
import com.example.data.local.ImageCompressionHelper
import com.example.model.WeatherCondition
import com.example.model.WidgetSizeType
import com.example.worker.WeatherSyncWorker
import kotlinx.coroutines.withTimeoutOrNull

class WeatherWidget4x2Receiver : GlanceAppWidgetReceiver() {
    override val glanceAppWidget: GlanceAppWidget = WeatherWidget4x2()
}

class WeatherWidget4x2 : GlanceAppWidget() {
    override val stateDefinition: GlanceStateDefinition<*> = PreferencesGlanceStateDefinition

    override val sizeMode: SizeMode = SizeMode.Responsive(
        setOf(
            DpSize(220.dp, 110.dp),
            DpSize(280.dp, 130.dp),
            DpSize(340.dp, 160.dp),
        )
    )

    override suspend fun provideGlance(context: Context, id: GlanceId) {
        val container = context.appContainer
        val appWidgetId = GlanceAppWidgetManager(context).getAppWidgetId(id)
        val config = container.dataStore.getWidgetConfig(appWidgetId, WidgetSizeType.SIZE_4X2)
        var forecast = container.dataStore.getCachedWeather(config.location.locationKey)
        if (forecast == null) {
            forecast = withTimeoutOrNull(4_500L) {
                container.weatherRepository.getWeatherWithFallback(config.location, appWidgetId).forecast
            }
        }
        val condition = forecast?.current?.condition ?: WeatherCondition.PARTLY_CLOUDY_DAY
        val bgBitmap = WidgetBitmapUtils.prepareWidgetBackgroundBitmap(
            context = context,
            config = config,
            condition = condition,
            is4x4 = false,
        )

        provideContent {
            // Observe revision so updateAppWidgetState triggers recomposition cleanly
            currentState<Preferences>()[WeatherSyncWorker.KEY_WIDGET_REVISION]
            WeatherWidgetRoot(
                config = config,
                forecast = forecast,
                backgroundBitmap = bgBitmap,
                is4x4 = false,
            )
        }
    }

    override suspend fun onDelete(context: Context, glanceId: GlanceId) {
        super.onDelete(context, glanceId)
        val appWidgetId = runCatching {
            GlanceAppWidgetManager(context).getAppWidgetId(glanceId)
        }.getOrDefault(-1)
        if (appWidgetId > 0) {
            context.appContainer.dataStore.deleteWidgetConfig(appWidgetId)
            ImageCompressionHelper.deleteWidgetBackground(context, appWidgetId)
        }
    }

    override fun onCompositionError(
        context: Context,
        glanceId: GlanceId,
        appWidgetId: Int,
        throwable: Throwable,
    ) {
        val fallback = RemoteViews(context.packageName, android.R.layout.simple_list_item_1).apply {
            setTextViewText(android.R.id.text1, "Nimbus: ошибка виджета")
        }
        AppWidgetManager.getInstance(context).updateAppWidget(appWidgetId, fallback)
    }
}
