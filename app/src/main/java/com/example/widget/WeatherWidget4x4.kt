package com.example.widget

import android.appwidget.AppWidgetManager
import android.content.Context
import android.widget.RemoteViews
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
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
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeoutOrNull

class WeatherWidget4x4Receiver : GlanceAppWidgetReceiver() {
    override val glanceAppWidget: GlanceAppWidget = WeatherWidget4x4()
}

class WeatherWidget4x4 : GlanceAppWidget() {
    override val stateDefinition: GlanceStateDefinition<*> = PreferencesGlanceStateDefinition

    override val sizeMode: SizeMode = SizeMode.Single

    override suspend fun provideGlance(context: Context, id: GlanceId) {
        val container = context.appContainer
        val appWidgetId = GlanceAppWidgetManager(context).getAppWidgetId(id)
        val initialConfig = container.dataStore.getWidgetConfig(appWidgetId, WidgetSizeType.SIZE_4X4)
        var initialForecast = container.dataStore.getCachedWeather(initialConfig.location.locationKey)
        if (initialForecast == null) {
            initialForecast = withTimeoutOrNull(8_000L) {
                container.weatherRepository.getWeatherWithFallback(initialConfig.location, appWidgetId).forecast
            }
        }
        val initialCondition = initialForecast?.current?.condition ?: WeatherCondition.PARTLY_CLOUDY_DAY
        val initialBg = WidgetBackgroundRenderer.renderBackground(
            context = context,
            config = initialConfig,
            condition = initialCondition,
            widthPx = 320,
            heightPx = 320,
        )

        provideContent {
            val revision = currentState<Preferences>()[WeatherSyncWorker.KEY_WIDGET_REVISION] ?: 0L
            var loadedRevision by remember { mutableLongStateOf(revision) }
            var renderedState by remember {
                mutableStateOf(Triple(initialConfig, initialForecast, initialBg))
            }

            LaunchedEffect(revision) {
                if (revision != loadedRevision) {
                    val freshConfig = container.dataStore.getWidgetConfig(appWidgetId, WidgetSizeType.SIZE_4X4)
                    var freshForecast = container.dataStore.getCachedWeather(freshConfig.location.locationKey)
                    if (freshForecast == null) {
                        freshForecast = withTimeoutOrNull(8_000L) {
                            container.weatherRepository.getWeatherWithFallback(freshConfig.location, appWidgetId).forecast
                        }
                    }
                    val freshCondition = freshForecast?.current?.condition ?: WeatherCondition.PARTLY_CLOUDY_DAY
                    val freshBg = withContext(Dispatchers.Default) {
                        WidgetBackgroundRenderer.renderBackground(
                            context = context,
                            config = freshConfig,
                            condition = freshCondition,
                            widthPx = 320,
                            heightPx = 320,
                        )
                    }
                    renderedState = Triple(freshConfig, freshForecast, freshBg)
                    loadedRevision = revision
                }
            }

            val (cfg, fc, bg) = renderedState
            WeatherWidgetRoot(
                config = cfg,
                forecast = fc,
                backgroundBitmap = bg,
                is4x4 = true,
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
            setTextViewText(android.R.id.text1, "Nimbus: ошибка виджета 4×4")
        }
        AppWidgetManager.getInstance(context).updateAppWidget(appWidgetId, fallback)
    }
}
