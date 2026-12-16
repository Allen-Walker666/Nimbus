package com.example

import android.app.Application
import android.content.Context
import com.example.data.local.WeatherPreferencesDataStore
import com.example.data.remote.NetworkModule
import com.example.data.repository.LocationHelper
import com.example.data.repository.WeatherRepository
import com.example.worker.WidgetUpdateScheduler

class AppContainer(context: Context) {
    private val appContext = context.applicationContext

    val dataStore: WeatherPreferencesDataStore by lazy {
        WeatherPreferencesDataStore(appContext)
    }

    val weatherRepository: WeatherRepository by lazy {
        WeatherRepository(
            dataStore = dataStore,
            geocodingApi = NetworkModule.openMeteoGeocodingApi,
            openMeteoApi = NetworkModule.openMeteoForecastApi,
            yandexApi = NetworkModule.yandexWeatherApi,
        )
    }

    val locationHelper: LocationHelper by lazy {
        LocationHelper(appContext)
    }

    val updateScheduler: WidgetUpdateScheduler by lazy {
        WidgetUpdateScheduler(appContext, dataStore)
    }

    val updateManager: com.nimbus.weather.updater.UpdateManager by lazy {
        com.nimbus.weather.updater.UpdateManager(appContext, dataStore)
    }
}

class WeatherApplication : Application() {
    lateinit var container: AppContainer
        private set

    override fun onCreate() {
        super.onCreate()
        container = AppContainer(this)
    }
}

val Context.appContainer: AppContainer
    get() = (applicationContext as WeatherApplication).container
