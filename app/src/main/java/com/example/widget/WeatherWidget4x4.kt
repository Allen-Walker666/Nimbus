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
import androidx.glance.appwidget.state.updateAppWidgetState
import androidx.glance.currentState
import androidx.glance.state.GlanceStateDefinition
import androidx.glance.state.PreferencesGlanceStateDefinition
import com.example.appContainer
import com.example.data.local.ImageCompressionHelper
import com.example.model.WeatherCondition
import com.example.model.WidgetSizeType
import com.example.worker.WeatherSyncWorker
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeoutOrNull

class WeatherWidget4x4Receiver : GlanceAppWidgetReceiver() {
    override val glanceAppWidget: GlanceAppWidget = WeatherWidget4x4()

    override fun onEnabled(context: Context) {
        super.onEnabled(context)
        CoroutineScope(SupervisorJob() + Dispatchers.IO).launch {
            context.appContainer.updateScheduler.scheduleClockTickIfNeeded()
        }
    }

    override fun onUpdate(
        context: Context,
        appWidgetManager: AppWidgetManager,
        appWidgetIds: IntArray,
    ) {
        super.onUpdate(context, appWidgetManager, appWidgetIds)
        CoroutineScope(SupervisorJob() + Dispatchers.IO).launch {
            context.appContainer.updateScheduler.scheduleClockTickIfNeeded()
        }
    }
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
            val prefs = currentState<Preferences>()
            val revision = prefs[WeatherSyncWorker.KEY_WIDGET_REVISION] ?: 0L
            val clockTick = prefs[WeatherSyncWorker.KEY_CLOCK_TICK] ?: 0L
            val isRefreshing = prefs[WeatherSyncWorker.KEY_IS_REFRESHING] ?: false
            val liveConfig by container.dataStore
                .widgetConfigFlow(appWidgetId, WidgetSizeType.SIZE_4X4)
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
                            heightPx = 320,
                        )
                    }
                    renderedForecast = freshForecast
                    renderedBg = freshBg
                    loadedConfig = liveConfig
                    loadedRevision = revision
                }
            }

            val nowMillis = if (clockTick >= 0L) System.currentTimeMillis() else System.currentTimeMillis()
            WeatherWidgetRoot(
                config = liveConfig,
                forecast = renderedForecast,
                backgroundBitmap = renderedBg,
                is4x4 = true,
                nowMillis = nowMillis,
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
        context.appContainer.updateScheduler.scheduleClockTickIfNeeded()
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

    companion object {
        suspend fun updateClockForAll4x4Widgets(context: Context) {
            val container = context.appContainer
            val manager = GlanceAppWidgetManager(context)
            val glanceIds = runCatching {
                manager.getGlanceIds(WeatherWidget4x4::class.java)
            }.getOrDefault(emptyList())
            if (glanceIds.isEmpty()) return

            val widget = WeatherWidget4x4()
            val now = System.currentTimeMillis()
            for (glanceId in glanceIds) {
                val appWidgetId = manager.getAppWidgetId(glanceId)
                val config = container.dataStore.getWidgetConfig(appWidgetId, WidgetSizeType.SIZE_4X4)
                if (!config.showClockAndDate) continue
                updateAppWidgetState(context, glanceId) { prefs ->
                    val prev = prefs[WeatherSyncWorker.KEY_CLOCK_TICK] ?: 0L
                    prefs[WeatherSyncWorker.KEY_CLOCK_TICK] = maxOf(prev + 1L, now)
                }
                widget.update(context, glanceId)
            }
        }
    }
}
