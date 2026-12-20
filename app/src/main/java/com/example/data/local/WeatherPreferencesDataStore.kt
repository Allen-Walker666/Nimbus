package com.example.data.local

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.example.data.remote.NetworkModule
import com.example.model.AppAppearanceSettings
import com.example.model.CityLocation
import com.example.model.WeatherAlertSettings
import com.example.model.WeatherAlertState
import com.example.model.WeatherForecast
import com.example.model.WidgetConfig
import com.example.model.WidgetSizeType
import com.example.model.WidgetUpdateLogEntry
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import kotlinx.serialization.builtins.ListSerializer
import kotlinx.serialization.builtins.MapSerializer
import kotlinx.serialization.builtins.serializer

private val Context.weatherDataStore: DataStore<Preferences> by preferencesDataStore(
    name = "yasno_pogoda_store"
)

class WeatherPreferencesDataStore(
    private val context: Context,
) {
    private val json = NetworkModule.json

    private val keyFavorites = stringPreferencesKey("favorite_cities_json")
    private val keyActiveCity = stringPreferencesKey("active_city_json")
    private val keyYandexApiKey = stringPreferencesKey("yandex_api_key")
    private val keyGlobalRefreshMinutes = intPreferencesKey("global_refresh_minutes")
    private val keyCachedWeatherMap = stringPreferencesKey("cached_weather_map_json")
    private val keyUpdateLogs = stringPreferencesKey("widget_update_logs_json")
    private val keyLastUpdateCheck = androidx.datastore.preferences.core.longPreferencesKey("last_update_check_millis")
    private val keyWeatherAlertSettings = stringPreferencesKey("weather_alert_settings_json")
    private val keyWeatherAlertState = stringPreferencesKey("weather_alert_state_json")
    private val keyAppAppearance = stringPreferencesKey("app_appearance_settings_json")

    private fun widgetConfigKey(appWidgetId: Int) =
        stringPreferencesKey("widget_config_$appWidgetId")

    val favoriteCitiesFlow: Flow<List<CityLocation>> = context.weatherDataStore.data.map { prefs ->
        decodeFavorites(prefs[keyFavorites])
    }

    val activeCityFlow: Flow<CityLocation> = context.weatherDataStore.data.map { prefs ->
        prefs[keyActiveCity]?.let { raw ->
            runCatching { json.decodeFromString(CityLocation.serializer(), raw) }.getOrNull()
        } ?: CityLocation.MOSCOW
    }

    val yandexApiKeyFlow: Flow<String> = context.weatherDataStore.data.map { prefs ->
        prefs[keyYandexApiKey].orEmpty()
    }

    val globalRefreshMinutesFlow: Flow<Int> = context.weatherDataStore.data.map { prefs ->
        prefs[keyGlobalRefreshMinutes] ?: 60
    }

    val updateLogsFlow: Flow<List<WidgetUpdateLogEntry>> = context.weatherDataStore.data.map { prefs ->
        decodeLogs(prefs[keyUpdateLogs])
    }

    val weatherAlertSettingsFlow: Flow<WeatherAlertSettings> = context.weatherDataStore.data.map { prefs ->
        prefs[keyWeatherAlertSettings]?.let { raw ->
            runCatching { json.decodeFromString(WeatherAlertSettings.serializer(), raw) }.getOrNull()
        } ?: WeatherAlertSettings()
    }

    val appAppearanceFlow: Flow<AppAppearanceSettings> = context.weatherDataStore.data.map { prefs ->
        prefs[keyAppAppearance]?.let { raw ->
            runCatching { json.decodeFromString(AppAppearanceSettings.serializer(), raw) }.getOrNull()
        } ?: AppAppearanceSettings()
    }

    val allWidgetConfigsFlow: Flow<List<WidgetConfig>> = context.weatherDataStore.data.map { prefs ->
        prefs.asMap().entries
            .filter { it.key.name.startsWith("widget_config_") }
            .mapNotNull { entry ->
                (entry.value as? String)?.let { raw ->
                    runCatching { json.decodeFromString(WidgetConfig.serializer(), raw) }.getOrNull()
                }
            }
            .sortedBy { it.appWidgetId }
    }

    fun widgetConfigFlow(
        appWidgetId: Int,
        defaultSizeType: WidgetSizeType = WidgetSizeType.SIZE_4X2,
    ): Flow<WidgetConfig> = context.weatherDataStore.data.map { prefs ->
        prefs[widgetConfigKey(appWidgetId)]?.let { raw ->
            runCatching { json.decodeFromString(WidgetConfig.serializer(), raw) }.getOrNull()
        } ?: defaultConfig(appWidgetId, defaultSizeType, decodeActiveCity(prefs))
    }

    suspend fun getWidgetConfig(
        appWidgetId: Int,
        defaultSizeType: WidgetSizeType = WidgetSizeType.SIZE_4X2,
    ): WidgetConfig {
        val prefs = context.weatherDataStore.data.first()
        return prefs[widgetConfigKey(appWidgetId)]?.let { raw ->
            runCatching { json.decodeFromString(WidgetConfig.serializer(), raw) }.getOrNull()
        } ?: defaultConfig(appWidgetId, defaultSizeType, decodeActiveCity(prefs))
    }

    suspend fun saveWidgetConfig(config: WidgetConfig) {
        context.weatherDataStore.edit { prefs ->
            prefs[widgetConfigKey(config.appWidgetId)] =
                json.encodeToString(WidgetConfig.serializer(), config)
        }
    }

    suspend fun deleteWidgetConfig(appWidgetId: Int) {
        context.weatherDataStore.edit { prefs ->
            prefs.remove(widgetConfigKey(appWidgetId))
        }
    }

    suspend fun getAllWidgetConfigs(): List<WidgetConfig> {
        return allWidgetConfigsFlow.first()
    }

    suspend fun setActiveCity(city: CityLocation) {
        context.weatherDataStore.edit { prefs ->
            prefs[keyActiveCity] = json.encodeToString(CityLocation.serializer(), city)
            val currentFavs = decodeFavorites(prefs[keyFavorites]).toMutableList()
            if (currentFavs.none { it.locationKey == city.locationKey }) {
                currentFavs.add(0, city)
                prefs[keyFavorites] = json.encodeToString(
                    ListSerializer(CityLocation.serializer()),
                    currentFavs.take(15),
                )
            }
        }
    }

    suspend fun addFavoriteCity(city: CityLocation) {
        context.weatherDataStore.edit { prefs ->
            val current = decodeFavorites(prefs[keyFavorites]).toMutableList()
            val existingIdx = current.indexOfFirst { it.locationKey == city.locationKey }
            if (existingIdx >= 0) {
                current[existingIdx] = city
            } else {
                current.add(0, city)
            }
            prefs[keyFavorites] = json.encodeToString(
                ListSerializer(CityLocation.serializer()),
                current.take(15),
            )
        }
    }

    suspend fun removeFavoriteCity(locationKey: String) {
        context.weatherDataStore.edit { prefs ->
            val updated = decodeFavorites(prefs[keyFavorites]).filterNot { it.locationKey == locationKey }
            prefs[keyFavorites] = json.encodeToString(
                ListSerializer(CityLocation.serializer()),
                updated.ifEmpty { listOf(CityLocation.MOSCOW) },
            )
        }
    }

    suspend fun setYandexApiKey(apiKey: String) {
        context.weatherDataStore.edit { prefs ->
            prefs[keyYandexApiKey] = apiKey.trim()
        }
    }

    suspend fun getYandexApiKey(): String {
        return context.weatherDataStore.data.first()[keyYandexApiKey].orEmpty()
    }

    suspend fun setGlobalRefreshMinutes(minutes: Int) {
        context.weatherDataStore.edit { prefs ->
            prefs[keyGlobalRefreshMinutes] = minutes
        }
    }

    suspend fun getGlobalRefreshMinutes(): Int {
        return context.weatherDataStore.data.first()[keyGlobalRefreshMinutes] ?: 60
    }

    suspend fun getLastUpdateCheckMillis(): Long {
        return context.weatherDataStore.data.first()[keyLastUpdateCheck] ?: 0L
    }

    suspend fun setLastUpdateCheckMillis(timestampMillis: Long) {
        context.weatherDataStore.edit { prefs ->
            prefs[keyLastUpdateCheck] = timestampMillis
        }
    }

    suspend fun getWeatherAlertSettings(): WeatherAlertSettings {
        return weatherAlertSettingsFlow.first()
    }

    suspend fun saveWeatherAlertSettings(settings: WeatherAlertSettings) {
        context.weatherDataStore.edit { prefs ->
            prefs[keyWeatherAlertSettings] = json.encodeToString(WeatherAlertSettings.serializer(), settings)
        }
    }

    suspend fun getWeatherAlertState(): WeatherAlertState {
        val raw = context.weatherDataStore.data.first()[keyWeatherAlertState] ?: return WeatherAlertState()
        return runCatching {
            json.decodeFromString(WeatherAlertState.serializer(), raw)
        }.getOrDefault(WeatherAlertState())
    }

    suspend fun saveWeatherAlertState(state: WeatherAlertState) {
        context.weatherDataStore.edit { prefs ->
            prefs[keyWeatherAlertState] = json.encodeToString(WeatherAlertState.serializer(), state)
        }
    }

    suspend fun getAppAppearance(): AppAppearanceSettings {
        return appAppearanceFlow.first()
    }

    suspend fun saveAppAppearance(settings: AppAppearanceSettings) {
        context.weatherDataStore.edit { prefs ->
            prefs[keyAppAppearance] = json.encodeToString(AppAppearanceSettings.serializer(), settings)
        }
    }

    suspend fun saveCachedWeather(forecast: WeatherForecast) {
        context.weatherDataStore.edit { prefs ->
            val map = decodeWeatherMap(prefs[keyCachedWeatherMap]).toMutableMap()
            map[forecast.location.locationKey] = forecast.copy(isCached = false)
            // Keep up to 20 city caches
            val trimmed = if (map.size > 20) {
                map.entries.sortedByDescending { it.value.fetchedAtMillis }.take(20)
                    .associate { it.key to it.value }
            } else {
                map
            }
            prefs[keyCachedWeatherMap] = json.encodeToString(
                MapSerializer(String.serializer(), WeatherForecast.serializer()),
                trimmed,
            )
        }
    }

    suspend fun getCachedWeather(locationKey: String): WeatherForecast? {
        val prefs = context.weatherDataStore.data.first()
        return decodeWeatherMap(prefs[keyCachedWeatherMap])[locationKey]
    }

    fun cachedWeatherFlow(locationKey: String): Flow<WeatherForecast?> {
        return context.weatherDataStore.data.map { prefs ->
            decodeWeatherMap(prefs[keyCachedWeatherMap])[locationKey]
        }
    }

    suspend fun appendUpdateLog(entry: WidgetUpdateLogEntry) {
        context.weatherDataStore.edit { prefs ->
            val logs = decodeLogs(prefs[keyUpdateLogs]).toMutableList()
            logs.add(0, entry)
            prefs[keyUpdateLogs] = json.encodeToString(
                ListSerializer(WidgetUpdateLogEntry.serializer()),
                logs.take(40),
            )
        }
    }

    suspend fun clearUpdateLogs() {
        context.weatherDataStore.edit { prefs ->
            prefs.remove(keyUpdateLogs)
        }
    }

    private fun defaultConfig(
        appWidgetId: Int,
        sizeType: WidgetSizeType,
        activeCity: CityLocation,
    ): WidgetConfig = WidgetConfig(
        appWidgetId = appWidgetId,
        sizeType = sizeType,
        location = activeCity,
        hourlyCount = if (sizeType == WidgetSizeType.SIZE_4X4) 6 else 5,
    )

    private fun decodeActiveCity(prefs: Preferences): CityLocation {
        return prefs[keyActiveCity]?.let { raw ->
            runCatching { json.decodeFromString(CityLocation.serializer(), raw) }.getOrNull()
        } ?: CityLocation.MOSCOW
    }

    private fun decodeFavorites(raw: String?): List<CityLocation> {
        if (raw.isNullOrBlank()) {
            return listOf(
                CityLocation.MOSCOW,
                CityLocation.SAINT_PETERSBURG,
                CityLocation.KAZAN,
                CityLocation.SOCHI,
            )
        }
        return runCatching {
            json.decodeFromString(ListSerializer(CityLocation.serializer()), raw)
        }.getOrNull().orEmpty().ifEmpty {
            listOf(CityLocation.MOSCOW, CityLocation.SAINT_PETERSBURG)
        }
    }

    private fun decodeWeatherMap(raw: String?): Map<String, WeatherForecast> {
        if (raw.isNullOrBlank()) return emptyMap()
        return runCatching {
            json.decodeFromString(
                MapSerializer(String.serializer(), WeatherForecast.serializer()),
                raw,
            )
        }.getOrNull().orEmpty()
    }

    private fun decodeLogs(raw: String?): List<WidgetUpdateLogEntry> {
        if (raw.isNullOrBlank()) return emptyList()
        return runCatching {
            json.decodeFromString(ListSerializer(WidgetUpdateLogEntry.serializer()), raw)
        }.getOrNull().orEmpty()
    }
}
