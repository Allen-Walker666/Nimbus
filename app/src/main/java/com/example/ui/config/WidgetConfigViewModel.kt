package com.example.ui.config

import android.appwidget.AppWidgetManager
import android.content.Context
import android.net.Uri
import androidx.glance.appwidget.GlanceAppWidgetManager
import androidx.glance.appwidget.state.updateAppWidgetState
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.example.AppContainer
import com.example.data.local.ImageCompressionHelper
import com.example.model.CityLocation
import com.example.model.WeatherForecast
import com.example.model.WidgetBackgroundMode
import com.example.model.WidgetConfig
import com.example.model.WidgetSizeType
import com.example.model.WidgetTextColorMode
import com.example.widget.WeatherWidget4x2
import com.example.widget.WeatherWidget4x2Receiver
import com.example.widget.WeatherWidget4x4
import com.example.widget.WeatherWidget4x4Receiver
import com.example.worker.WeatherSyncWorker
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withTimeoutOrNull

data class WidgetConfigUiState(
    val config: WidgetConfig,
    val forecast: WeatherForecast? = null,
    val favoriteCities: List<CityLocation> = emptyList(),
    val searchQuery: String = "",
    val searchResults: List<CityLocation> = emptyList(),
    val isSearching: Boolean = false,
    val isLoadingWeather: Boolean = false,
    val isDetectingLocation: Boolean = false,
    val isSaving: Boolean = false,
    val hasYandexKey: Boolean = false,
    val statusMessage: String? = null,
)

class WidgetConfigViewModel(
    private val appContext: Context,
    private val container: AppContainer,
    private val appWidgetId: Int,
) : ViewModel() {

    private val detectedSizeType: WidgetSizeType = detectWidgetSizeType(appContext, appWidgetId)

    private val _uiState = MutableStateFlow(
        WidgetConfigUiState(
            config = WidgetConfig(
                appWidgetId = appWidgetId,
                sizeType = detectedSizeType,
                hourlyCount = if (detectedSizeType == WidgetSizeType.SIZE_4X4) 6 else 5,
            )
        )
    )
    val uiState: StateFlow<WidgetConfigUiState> = _uiState.asStateFlow()

    private var searchJob: Job? = null
    private var weatherJob: Job? = null

    init {
        viewModelScope.launch {
            val loadedConfig = container.dataStore.getWidgetConfig(appWidgetId, detectedSizeType)
                .copy(sizeType = detectedSizeType)
            val yandexKey = container.dataStore.getYandexApiKey()
            val cached = container.dataStore.getCachedWeather(loadedConfig.location.locationKey)
            _uiState.update {
                it.copy(
                    config = loadedConfig,
                    forecast = cached,
                    hasYandexKey = yandexKey.isNotBlank(),
                )
            }
            if (cached == null) {
                refreshForecastForLocation(loadedConfig.location)
            }
        }
        viewModelScope.launch {
            container.dataStore.favoriteCitiesFlow.collect { favs ->
                _uiState.update { it.copy(favoriteCities = favs) }
            }
        }
    }

    fun updateSearchQuery(query: String) {
        _uiState.update { it.copy(searchQuery = query) }
        searchJob?.cancel()
        if (query.trim().length < 2) {
            _uiState.update { it.copy(searchResults = emptyList(), isSearching = false) }
            return
        }
        searchJob = viewModelScope.launch {
            delay(350)
            _uiState.update { it.copy(isSearching = true) }
            val result = container.weatherRepository.searchCities(query)
            _uiState.update { state ->
                state.copy(
                    isSearching = false,
                    searchResults = result.getOrDefault(emptyList()),
                    statusMessage = result.exceptionOrNull()?.localizedMessage,
                )
            }
        }
    }

    fun selectLocation(city: CityLocation) {
        _uiState.update {
            it.copy(
                config = it.config.copy(location = city),
                searchQuery = "",
                searchResults = emptyList(),
                statusMessage = null,
            )
        }
        viewModelScope.launch {
            container.dataStore.addFavoriteCity(city)
            refreshForecastForLocation(city)
        }
    }

    fun removeFavorite(city: CityLocation) {
        viewModelScope.launch {
            container.dataStore.removeFavoriteCity(city.locationKey)
        }
    }

    fun detectCurrentLocation() {
        viewModelScope.launch {
            _uiState.update { it.copy(isDetectingLocation = true, statusMessage = null) }
            val res = container.locationHelper.detectCurrentCity()
            res.onSuccess { city ->
                _uiState.update {
                    it.copy(
                        isDetectingLocation = false,
                        config = it.config.copy(location = city),
                        statusMessage = "Определено: ${city.name}",
                    )
                }
                container.dataStore.addFavoriteCity(city)
                refreshForecastForLocation(city)
            }.onFailure { err ->
                _uiState.update {
                    it.copy(
                        isDetectingLocation = false,
                        statusMessage = err.localizedMessage ?: "Не удалось определить местоположение",
                    )
                }
            }
        }
    }

    fun refreshForecastForLocation(location: CityLocation = _uiState.value.config.location) {
        weatherJob?.cancel()
        weatherJob = viewModelScope.launch {
            _uiState.update { it.copy(isLoadingWeather = true) }
            val cached = container.dataStore.getCachedWeather(location.locationKey)
            if (cached != null) {
                _uiState.update { it.copy(forecast = cached) }
            }
            val result = container.weatherRepository.getWeatherWithFallback(location, appWidgetId)
            _uiState.update {
                it.copy(
                    isLoadingWeather = false,
                    forecast = result.forecast ?: it.forecast,
                    statusMessage = if (result.usedCache) {
                        "Нет сети — показаны сохранённые данные"
                    } else {
                        result.errorMessage
                    },
                )
            }
        }
    }

    fun updateConfig(transform: (WidgetConfig) -> WidgetConfig) {
        _uiState.update { it.copy(config = transform(it.config)) }
    }

    fun onPhotoPicked(uri: Uri) {
        viewModelScope.launch {
            _uiState.update { it.copy(statusMessage = "Сжатие изображения (max 720px)…") }
            val aspect = if (detectedSizeType == WidgetSizeType.SIZE_4X4) 1.0f else 2.0f
            val res = ImageCompressionHelper.compressAndSaveWidgetBackground(
                context = appContext,
                appWidgetId = appWidgetId,
                sourceUri = uri,
                aspectRatio = aspect,
            )
            res.onSuccess { savedPath ->
                _uiState.update {
                    it.copy(
                        config = it.config.copy(
                            backgroundMode = WidgetBackgroundMode.IMAGE,
                            backgroundPreset = com.example.model.BackgroundPreset.CUSTOM_IMAGE,
                            customImagePath = savedPath,
                        ),
                        statusMessage = "Фон сжат и сохранён",
                    )
                }
            }.onFailure { err ->
                _uiState.update {
                    it.copy(statusMessage = "Ошибка изображения: ${err.localizedMessage}")
                }
            }
        }
    }

    fun saveAndApply(onComplete: () -> Unit) {
        if (_uiState.value.isSaving) return
        searchJob?.cancel()
        weatherJob?.cancel()
        viewModelScope.launch {
            _uiState.update { it.copy(isSaving = true) }
            val configToSave = _uiState.value.config

            // 1. Strictly sequentially save widget config & active city to DataStore
            container.dataStore.saveWidgetConfig(configToSave)
            container.dataStore.setActiveCity(configToSave.location)

            // 2. Refresh/ensure weather forecast in DataStore cache for the chosen city
            withTimeoutOrNull(8_000L) {
                container.weatherRepository.getWeatherWithFallback(configToSave.location, appWidgetId)
            }

            // 3. Push immediate Glance update strictly ONLY for the current appWidgetId
            val glanceManager = GlanceAppWidgetManager(appContext)
            if (detectedSizeType == WidgetSizeType.SIZE_4X4) {
                val widget = WeatherWidget4x4()
                val glanceId = glanceManager.getGlanceIds(WeatherWidget4x4::class.java)
                    .firstOrNull { glanceManager.getAppWidgetId(it) == appWidgetId }
                if (glanceId != null) {
                    updateAppWidgetState(appContext, glanceId) { prefs ->
                        val prev = prefs[WeatherSyncWorker.KEY_WIDGET_REVISION] ?: 0L
                        prefs[WeatherSyncWorker.KEY_WIDGET_REVISION] = maxOf(prev + 1L, System.currentTimeMillis())
                    }
                    widget.update(appContext, glanceId)
                }
            } else {
                val widget = WeatherWidget4x2()
                val glanceId = glanceManager.getGlanceIds(WeatherWidget4x2::class.java)
                    .firstOrNull { glanceManager.getAppWidgetId(it) == appWidgetId }
                if (glanceId != null) {
                    updateAppWidgetState(appContext, glanceId) { prefs ->
                        val prev = prefs[WeatherSyncWorker.KEY_WIDGET_REVISION] ?: 0L
                        prefs[WeatherSyncWorker.KEY_WIDGET_REVISION] = maxOf(prev + 1L, System.currentTimeMillis())
                    }
                    widget.update(appContext, glanceId)
                }
            }

            // 4. Reschedule periodic sync & close screen
            container.updateScheduler.rescheduleAll()
            _uiState.update { it.copy(isSaving = false) }
            onComplete()
        }
    }

    fun clearMessage() {
        _uiState.update { it.copy(statusMessage = null) }
    }

    companion object {
        fun detectWidgetSizeType(context: Context, appWidgetId: Int): WidgetSizeType {
            val info = AppWidgetManager.getInstance(context).getAppWidgetInfo(appWidgetId)
            val providerName = info?.provider?.className.orEmpty()
            return if (providerName == WeatherWidget4x4Receiver::class.java.name ||
                providerName.endsWith("WeatherWidget4x4Receiver")
            ) {
                WidgetSizeType.SIZE_4X4
            } else if (providerName == WeatherWidget4x2Receiver::class.java.name ||
                providerName.endsWith("WeatherWidget4x2Receiver")
            ) {
                WidgetSizeType.SIZE_4X2
            } else {
                WidgetSizeType.SIZE_4X2
            }
        }
    }

    class Factory(
        private val context: Context,
        private val container: AppContainer,
        private val appWidgetId: Int,
    ) : ViewModelProvider.Factory {
        @Suppress("UNCHECKED_CAST")
        override fun <T : ViewModel> create(modelClass: Class<T>): T {
            return WidgetConfigViewModel(context.applicationContext, container, appWidgetId) as T
        }
    }
}
