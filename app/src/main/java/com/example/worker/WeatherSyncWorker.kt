package com.example.worker

import android.content.Context
import androidx.datastore.preferences.core.longPreferencesKey
import androidx.glance.appwidget.GlanceAppWidgetManager
import androidx.glance.appwidget.state.updateAppWidgetState
import androidx.work.CoroutineWorker
import androidx.work.WorkerParameters
import com.example.appContainer
import com.example.model.WidgetSizeType
import com.example.widget.WeatherWidget4x2
import com.example.widget.WeatherWidget4x4

class WeatherSyncWorker(
    appContext: Context,
    params: WorkerParameters,
) : CoroutineWorker(appContext, params) {

    override suspend fun doWork(): Result {
        val container = applicationContext.appContainer
        val dataStore = container.dataStore
        val repo = container.weatherRepository
        val targetWidgetId = inputData.getInt(KEY_WIDGET_ID, -1)

        val glanceManager = GlanceAppWidgetManager(applicationContext)
        val ids4x2 = glanceManager.getGlanceIds(WeatherWidget4x2::class.java)
        val ids4x4 = glanceManager.getGlanceIds(WeatherWidget4x4::class.java)

        val widget4x2 = WeatherWidget4x2()
        val widget4x4 = WeatherWidget4x4()

        var anySuccess = false
        val evaluatedLocationKeys = mutableSetOf<String>()

        for (glanceId in ids4x2) {
            val appWidgetId = glanceManager.getAppWidgetId(glanceId)
            if (targetWidgetId > 0 && appWidgetId != targetWidgetId) continue
            val config = dataStore.getWidgetConfig(appWidgetId, WidgetSizeType.SIZE_4X2)
            val result = repo.getWeatherWithFallback(config.location, appWidgetId)
            val forecast = result.forecast
            if (forecast != null) {
                anySuccess = true
                if (!result.usedCache && evaluatedLocationKeys.add(forecast.location.locationKey)) {
                    container.weatherAlertManager.evaluateAndNotify(forecast)
                }
            }
            updateAppWidgetState(applicationContext, glanceId) { prefs ->
                prefs[KEY_WIDGET_REVISION] = System.currentTimeMillis()
                prefs[KEY_IS_REFRESHING] = false
            }
            widget4x2.update(applicationContext, glanceId)
        }

        for (glanceId in ids4x4) {
            val appWidgetId = glanceManager.getAppWidgetId(glanceId)
            if (targetWidgetId > 0 && appWidgetId != targetWidgetId) continue
            val config = dataStore.getWidgetConfig(appWidgetId, WidgetSizeType.SIZE_4X4)
            val result = repo.getWeatherWithFallback(config.location, appWidgetId)
            val forecast = result.forecast
            if (forecast != null) {
                anySuccess = true
                if (!result.usedCache && evaluatedLocationKeys.add(forecast.location.locationKey)) {
                    container.weatherAlertManager.evaluateAndNotify(forecast)
                }
            }
            updateAppWidgetState(applicationContext, glanceId) { prefs ->
                prefs[KEY_WIDGET_REVISION] = System.currentTimeMillis()
                prefs[KEY_IS_REFRESHING] = false
            }
            widget4x4.update(applicationContext, glanceId)
        }

        // Also refresh the main app active city if no widgets or if triggered globally
        if (targetWidgetId <= 0) {
            val activeCity = dataStore.getAllWidgetConfigs().firstOrNull()?.location
            if (activeCity == null) {
                val res = repo.getWeatherWithFallback(
                    location = com.example.model.CityLocation.MOSCOW,
                    widgetId = 0,
                )
                val forecast = res.forecast
                if (forecast != null && !res.usedCache && evaluatedLocationKeys.add(forecast.location.locationKey)) {
                    container.weatherAlertManager.evaluateAndNotify(forecast)
                }
            }
            // Re-arm AlarmManager fallback
            val minInterval = dataStore.getAllWidgetConfigs()
                .map { it.refreshIntervalMinutes }
                .filter { it > 0 }
                .minOrNull() ?: dataStore.getGlobalRefreshMinutes()
            if (minInterval > 0) {
                container.updateScheduler.scheduleAlarmFallback(minInterval.coerceAtLeast(15).toLong())
            }
        }

        return if (anySuccess || (ids4x2.isEmpty() && ids4x4.isEmpty())) {
            Result.success()
        } else {
            Result.retry()
        }
    }

    companion object {
        const val KEY_WIDGET_ID = "target_widget_id"
        val KEY_WIDGET_REVISION = longPreferencesKey("widget_revision_ts")
        val KEY_CLOCK_TICK = longPreferencesKey("widget_clock_tick_ts")
        val KEY_IS_REFRESHING = androidx.datastore.preferences.core.booleanPreferencesKey("widget_is_refreshing")
    }
}
