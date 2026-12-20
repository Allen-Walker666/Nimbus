package com.example.ui.main

import android.appwidget.AppWidgetManager
import android.content.ComponentName
import android.content.Context
import android.os.PowerManager
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import android.net.Uri
import com.example.AppContainer
import com.example.data.local.ImageCompressionHelper
import com.example.model.AppAppearanceSettings
import com.example.model.BackgroundPreset
import com.example.model.CityLocation
import com.example.model.WeatherAlertSettings
import com.example.model.WeatherForecast
import com.example.model.WidgetConfig
import com.example.model.WidgetSizeType
import com.example.model.WidgetUpdateLogEntry
import com.example.widget.WeatherWidget4x2Receiver
import com.example.widget.WeatherWidget4x4Receiver
import com.nimbus.weather.updater.DownloadState
import com.nimbus.weather.updater.UpdateCheckResult
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

data class ActiveHomeWidgetInfo(
    val appWidgetId: Int,
    val sizeType: WidgetSizeType,
    val config: WidgetConfig,
)

data class MainUiState(
    val activeCity: CityLocation = CityLocation.MOSCOW,
    val favoriteCities: List<CityLocation> = emptyList(),
    val forecast: WeatherForecast? = null,
    val isLoading: Boolean = false,
    val errorMessage: String? = null,
    val searchQuery: String = "",
    val searchResults: List<CityLocation> = emptyList(),
    val isSearching: Boolean = false,
    val isDetectingLocation: Boolean = false,
    val yandexApiKey: String = "",
    val yandexTestResult: String? = null,
    val isTestingYandexKey: Boolean = false,
    val globalRefreshMinutes: Int = 60,
    val updateLogs: List<WidgetUpdateLogEntry> = emptyList(),
    val activeWidgets: List<ActiveHomeWidgetInfo> = emptyList(),
    val isBatteryOptimizationIgnored: Boolean = false,
    val workManagerStatus: String = "Проверка…",
    val availableUpdate: UpdateCheckResult.UpdateAvailable? = null,
    val showUpdateDialog: Boolean = false,
    val isCheckingUpdate: Boolean = false,
    val updateStatusMessage: String? = null,
    val downloadState: DownloadState = DownloadState.Idle,
    val alertSettings: WeatherAlertSettings = WeatherAlertSettings(),
    val alertStatusMessage: String? = null,
    val appAppearance: AppAppearanceSettings = AppAppearanceSettings(),
)

class MainViewModel(
    private val appContext: Context,
    private val container: AppContainer,
) : ViewModel() {

    private val _uiState = MutableStateFlow(MainUiState())
    val uiState: StateFlow<MainUiState> = _uiState.asStateFlow()

    private var searchJob: Job? = null

    init {
        viewModelScope.launch {
            container.dataStore.activeCityFlow.collect { city ->
                val prevCity = _uiState.value.activeCity
                _uiState.update { it.copy(activeCity = city) }
                if (_uiState.value.forecast == null || prevCity.locationKey != city.locationKey) {
                    loadWeatherForCity(city)
                }
            }
        }
        viewModelScope.launch {
            container.dataStore.favoriteCitiesFlow.collect { favs ->
                _uiState.update { it.copy(favoriteCities = favs) }
            }
        }
        viewModelScope.launch {
            container.dataStore.yandexApiKeyFlow.collect { key ->
                _uiState.update { it.copy(yandexApiKey = key) }
            }
        }
        viewModelScope.launch {
            container.dataStore.globalRefreshMinutesFlow.collect { mins ->
                _uiState.update { it.copy(globalRefreshMinutes = mins) }
            }
        }
        viewModelScope.launch {
            container.dataStore.updateLogsFlow.collect { logs ->
                _uiState.update { it.copy(updateLogs = logs) }
            }
        }
        viewModelScope.launch {
            container.dataStore.allWidgetConfigsFlow.collect {
                refreshActiveWidgetsList()
            }
        }
        viewModelScope.launch {
            container.dataStore.weatherAlertSettingsFlow.collect { settings ->
                _uiState.update { it.copy(alertSettings = settings) }
            }
        }
        viewModelScope.launch {
            container.dataStore.appAppearanceFlow.collect { appearance ->
                _uiState.update { it.copy(appAppearance = appearance) }
            }
        }
        viewModelScope.launch {
            container.updateScheduler.rescheduleAll()
            refreshDiagnosticsStatus()
            checkUpdatesSilently()
        }
    }

    fun loadWeatherForCity(city: CityLocation = _uiState.value.activeCity) {
        viewModelScope.launch {
            _uiState.update { it.copy(isLoading = true, errorMessage = null) }
            val cached = container.dataStore.getCachedWeather(city.locationKey)
            if (cached != null && _uiState.value.forecast == null) {
                _uiState.update { it.copy(forecast = cached) }
            }
            val result = container.weatherRepository.getWeatherWithFallback(city, widgetId = 0)
            _uiState.update {
                it.copy(
                    isLoading = false,
                    forecast = result.forecast ?: cached ?: it.forecast,
                    errorMessage = if (result.forecast == null) result.errorMessage else if (result.usedCache) "Нет сети — показаны кэшированные данные" else result.errorMessage,
                )
            }
            refreshDiagnosticsStatus()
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
            _uiState.update {
                it.copy(
                    isSearching = false,
                    searchResults = result.getOrDefault(emptyList()),
                )
            }
        }
    }

    fun selectCity(city: CityLocation) {
        viewModelScope.launch {
            _uiState.update { it.copy(searchQuery = "", searchResults = emptyList()) }
            container.dataStore.setActiveCity(city)
            loadWeatherForCity(city)
        }
    }

    fun removeFavorite(city: CityLocation) {
        viewModelScope.launch {
            container.dataStore.removeFavoriteCity(city.locationKey)
        }
    }

    fun detectCurrentLocation() {
        viewModelScope.launch {
            _uiState.update { it.copy(isDetectingLocation = true, errorMessage = null) }
            val res = container.locationHelper.detectCurrentCity()
            res.onSuccess { city ->
                _uiState.update { it.copy(isDetectingLocation = false) }
                container.dataStore.setActiveCity(city)
                loadWeatherForCity(city)
            }.onFailure { err ->
                _uiState.update {
                    it.copy(
                        isDetectingLocation = false,
                        errorMessage = err.localizedMessage ?: "Не удалось определить координаты",
                    )
                }
            }
        }
    }

    fun saveYandexApiKey(key: String) {
        viewModelScope.launch {
            container.dataStore.setYandexApiKey(key)
            _uiState.update {
                it.copy(
                    yandexTestResult = if (key.isBlank()) {
                        "Ключ очищен — используется Open-Meteo"
                    } else {
                        "Ключ сохранён"
                    }
                )
            }
        }
    }

    fun testYandexApiKey(key: String) {
        viewModelScope.launch {
            _uiState.update { it.copy(isTestingYandexKey = true, yandexTestResult = null) }
            container.dataStore.setYandexApiKey(key)
            val res = container.weatherRepository.testYandexApiKey(key, _uiState.value.activeCity)
            _uiState.update {
                it.copy(
                    isTestingYandexKey = false,
                    yandexTestResult = res.getOrElse { err ->
                        "Ошибка: ${err.localizedMessage}. Будет использован резервный Open-Meteo."
                    },
                )
            }
        }
    }

    fun setGlobalRefreshMinutes(minutes: Int) {
        viewModelScope.launch {
            container.dataStore.setGlobalRefreshMinutes(minutes)
            container.updateScheduler.rescheduleAll()
            refreshDiagnosticsStatus()
        }
    }

    fun triggerRefreshAllWidgets() {
        container.updateScheduler.triggerImmediateUpdate(null)
        viewModelScope.launch {
            delay(1500)
            refreshDiagnosticsStatus()
        }
    }

    fun clearLogs() {
        viewModelScope.launch {
            container.dataStore.clearUpdateLogs()
        }
    }

    fun updateAlertSettings(transform: (WeatherAlertSettings) -> WeatherAlertSettings) {
        val updated = transform(_uiState.value.alertSettings)
        _uiState.update { it.copy(alertSettings = updated, alertStatusMessage = null) }
        viewModelScope.launch {
            container.dataStore.saveWeatherAlertSettings(updated)
        }
    }

    fun sendTestAlertNotification() {
        viewModelScope.launch {
            val sent = container.weatherAlertManager.sendTestNotification()
            _uiState.update {
                it.copy(
                    alertStatusMessage = if (sent) {
                        "Тестовое уведомление отправлено"
                    } else {
                        "Нет разрешения на уведомления — включите его в настройках системы"
                    }
                )
            }
        }
    }

    fun updateAppAppearance(transform: (AppAppearanceSettings) -> AppAppearanceSettings) {
        val updated = transform(_uiState.value.appAppearance)
        _uiState.update { it.copy(appAppearance = updated) }
        viewModelScope.launch {
            container.dataStore.saveAppAppearance(updated)
        }
    }

    fun onAppBackgroundPhotoPicked(uri: Uri) {
        viewModelScope.launch {
            val res = ImageCompressionHelper.compressAndSaveAppBackground(appContext, uri)
            res.onSuccess { savedPath ->
                updateAppAppearance {
                    it.copy(
                        backgroundPreset = BackgroundPreset.CUSTOM_IMAGE,
                        customImagePath = savedPath,
                    )
                }
            }.onFailure { err ->
                _uiState.update {
                    it.copy(errorMessage = "Ошибка загрузки фона: ${err.localizedMessage}")
                }
            }
        }
    }

    private fun checkUpdatesSilently() {
        viewModelScope.launch {
            when (val res = container.updateManager.checkForUpdate(force = false)) {
                is UpdateCheckResult.UpdateAvailable -> {
                    _uiState.update {
                        it.copy(
                            availableUpdate = res,
                            showUpdateDialog = true,
                            downloadState = DownloadState.Idle,
                        )
                    }
                }
                else -> Unit
            }
        }
    }

    fun checkForUpdatesNow() {
        viewModelScope.launch {
            _uiState.update { it.copy(isCheckingUpdate = true, updateStatusMessage = null) }
            when (val res = container.updateManager.checkForUpdate(force = true)) {
                is UpdateCheckResult.UpdateAvailable -> {
                    _uiState.update {
                        it.copy(
                            isCheckingUpdate = false,
                            availableUpdate = res,
                            showUpdateDialog = true,
                            downloadState = DownloadState.Idle,
                        )
                    }
                }
                UpdateCheckResult.UpToDate -> {
                    _uiState.update {
                        it.copy(
                            isCheckingUpdate = false,
                            updateStatusMessage = "Установлена актуальная версия",
                        )
                    }
                }
                UpdateCheckResult.SkippedThrottle -> {
                    _uiState.update { it.copy(isCheckingUpdate = false) }
                }
                is UpdateCheckResult.Error -> {
                    _uiState.update {
                        it.copy(
                            isCheckingUpdate = false,
                            updateStatusMessage = res.message,
                        )
                    }
                }
            }
        }
    }

    fun startUpdateDownload() {
        val asset = _uiState.value.availableUpdate?.apkAsset ?: return
        viewModelScope.launch {
            container.updateManager.downloadApk(asset).collect { state ->
                _uiState.update { it.copy(downloadState = state) }
                if (state is DownloadState.ReadyToInstall) {
                    container.updateManager.installApk(state.apkFile)
                }
            }
        }
    }

    fun installReadyApk() {
        val ready = _uiState.value.downloadState as? DownloadState.ReadyToInstall ?: return
        container.updateManager.installApk(ready.apkFile)
    }

    fun dismissUpdateDialog() {
        _uiState.update { it.copy(showUpdateDialog = false) }
    }

    fun clearUpdateStatusMessage() {
        _uiState.update { it.copy(updateStatusMessage = null) }
    }

    fun refreshDiagnosticsStatus() {
        viewModelScope.launch {
            val pm = appContext.getSystemService(Context.POWER_SERVICE) as? PowerManager
            val ignoring = pm?.isIgnoringBatteryOptimizations(appContext.packageName) ?: false
            val wmStatus = container.updateScheduler.getPeriodicWorkStatusSummary()
            _uiState.update {
                it.copy(
                    isBatteryOptimizationIgnored = ignoring,
                    workManagerStatus = wmStatus,
                )
            }
            refreshActiveWidgetsList()
        }
    }

    private suspend fun refreshActiveWidgetsList() {
        val mgr = AppWidgetManager.getInstance(appContext)
        val ids4x2 = runCatching {
            mgr.getAppWidgetIds(ComponentName(appContext, WeatherWidget4x2Receiver::class.java)).toList()
        }.getOrDefault(emptyList())
        val ids4x4 = runCatching {
            mgr.getAppWidgetIds(ComponentName(appContext, WeatherWidget4x4Receiver::class.java)).toList()
        }.getOrDefault(emptyList())

        val list = mutableListOf<ActiveHomeWidgetInfo>()
        for (id in ids4x2) {
            val cfg = container.dataStore.getWidgetConfig(id, WidgetSizeType.SIZE_4X2)
            list.add(ActiveHomeWidgetInfo(id, WidgetSizeType.SIZE_4X2, cfg))
        }
        for (id in ids4x4) {
            val cfg = container.dataStore.getWidgetConfig(id, WidgetSizeType.SIZE_4X4)
            list.add(ActiveHomeWidgetInfo(id, WidgetSizeType.SIZE_4X4, cfg))
        }
        _uiState.update { it.copy(activeWidgets = list) }
    }

    class Factory(
        private val context: Context,
        private val container: AppContainer,
    ) : ViewModelProvider.Factory {
        @Suppress("UNCHECKED_CAST")
        override fun <T : ViewModel> create(modelClass: Class<T>): T {
            return MainViewModel(context.applicationContext, container) as T
        }
    }
}
