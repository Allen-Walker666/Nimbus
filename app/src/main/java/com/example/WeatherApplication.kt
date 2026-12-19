package com.example

import android.app.Application
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import androidx.core.content.ContextCompat
import com.example.data.local.WeatherPreferencesDataStore
import com.example.data.remote.NetworkModule
import com.example.data.repository.LocationHelper
import com.example.data.repository.WeatherRepository
import com.example.widget.WeatherWidget4x4
import com.example.worker.WeatherAlertManager
import com.example.worker.WidgetUpdateScheduler
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch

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

    val weatherAlertManager: WeatherAlertManager by lazy {
        WeatherAlertManager(appContext, dataStore)
    }

    val updateManager: com.nimbus.weather.updater.UpdateManager by lazy {
        com.nimbus.weather.updater.UpdateManager(appContext, dataStore)
    }
}

class WeatherApplication : Application() {
    lateinit var container: AppContainer
        private set

    private val appScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    private val timeTickReceiver = object : BroadcastReceiver() {
        override fun onReceive(context: Context, intent: Intent) {
            val action = intent.action ?: return
            if (action == Intent.ACTION_TIME_TICK ||
                action == Intent.ACTION_TIME_CHANGED ||
                action == Intent.ACTION_TIMEZONE_CHANGED
            ) {
                appScope.launch {
                    WeatherWidget4x4.updateClockForAll4x4Widgets(applicationContext)
                }
            }
        }
    }

    override fun onCreate() {
        super.onCreate()
        container = AppContainer(this)
        container.weatherAlertManager.ensureNotificationChannel()
        val filter = IntentFilter().apply {
            addAction(Intent.ACTION_TIME_TICK)
            addAction(Intent.ACTION_TIME_CHANGED)
            addAction(Intent.ACTION_TIMEZONE_CHANGED)
        }
        ContextCompat.registerReceiver(
            this,
            timeTickReceiver,
            filter,
            ContextCompat.RECEIVER_NOT_EXPORTED,
        )
    }
}

val Context.appContainer: AppContainer
    get() = (applicationContext as WeatherApplication).container
