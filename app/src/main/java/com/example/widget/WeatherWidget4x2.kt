package com.example.widget

import android.appwidget.AppWidgetManager
import android.content.Context
import android.widget.RemoteViews
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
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

class WeatherWidget4x2Receiver : GlanceAppWidgetReceiver() {
    override val glanceAppWidget: GlanceAppWidget = WeatherWidget4x2()
}

class WeatherWidget4x2 : GlanceAppWidget() {
    override val stateDefinition: GlanceStateDefinition<*> = PreferencesGlanceStateDefinition

    override val sizeMode: SizeMode = SizeMode.Single

    override suspend fun provideGlance(context: Context, id: GlanceId) {
        val container = context.appContainer
        val appWidgetId = GlanceAppWidgetManager(context).getAppWidgetId(id)
        val initialConfig = container.dataStore.getWidgetConfig(appWidgetId, WidgetSizeType.SIZE_4X2)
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
            heightPx = 180,
        )

        provideContent {
            val prefs = currentState<Preferences>()
            val revision = prefs[WeatherSyncWorker.KEY_WIDGET_REVISION] ?: 0L
            val isRefreshing = prefs[WeatherSyncWorker.KEY_IS_REFRESHING] ?: false
            val liveConfig by container.dataStore
                .widgetConfigFlow(appWidgetId, WidgetSizeType.SIZE_4X2)
                .collectAsState(initial = initialConfig)

            var loadedRevision by remember { mutableLongStateOf(revision) }
            var loadedConfig by remember { mutableStateOf(initialConfig) }
            var renderedForecast by remember { mutableStateOf(initialForecast) }
            var renderedBg by remember { mutableStateOf(initialBg) }

            LaunchedEffect(revision, liveConfig) {
                if (revision != loadedRevision || liveConfig != loadedConfig) {
                    val cityChanged = liveConfig.location.locationKey != loadedConfig.location.locationKey
                    var freshForecast = container.dataStore.getCachedWeather(liveConfig.location.locationKey)
                    if (freshForecast == null || (revision != loadedRevision && cityChanged)) {
                        freshForecast = withTimeoutOrNull(8_000L) {
                            container.weatherRepository.getWeatherWithFallback(liveConfig.location, appWidgetId).forecast
                        } ?: freshForecast
                    }
                    val freshCondition = freshForecast?.current?.condition ?: WeatherCondition.PARTLY_CLOUDY_DAY
                    val freshBg = withContext(Dispatchers.Default) {
                        WidgetBackgroundRenderer.renderBackground(
                            context = context,
                            config = liveConfig,
                            condition = freshCondition,
                            widthPx = 320,
                            heightPx = 180,
                        )
                    }
                    renderedForecast = freshForecast
                    renderedBg = freshBg
                    loadedConfig = liveConfig
                    loadedRevision = revision
                }
            }

            WeatherWidgetRoot(
                config = liveConfig,
                forecast = renderedForecast,
                backgroundBitmap = renderedBg,
                is4x4 = false,
                isRefreshing = isRefreshing,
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
