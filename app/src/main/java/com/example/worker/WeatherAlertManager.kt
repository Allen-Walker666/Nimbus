package com.example.worker

import android.Manifest
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat
import com.example.MainActivity
import com.example.R
import com.example.data.local.WeatherPreferencesDataStore
import com.example.model.WeatherAlertState
import com.example.model.WeatherCondition
import com.example.model.WeatherForecast
import com.example.model.WeatherFormatter
import java.time.Instant
import java.time.ZoneId
import kotlin.math.abs
import kotlin.math.max
import kotlin.math.roundToInt

/**
 * Local weather change alert manager evaluating fresh forecasts against the previous DataStore snapshot.
 * Runs after background syncs with zero extra network calls, 3-hour per-type cooldown, and optional quiet hours.
 */
class WeatherAlertManager(
    private val context: Context,
    private val dataStore: WeatherPreferencesDataStore,
) {
    fun ensureNotificationChannel() {
        val manager = context.getSystemService(Context.NOTIFICATION_SERVICE) as? NotificationManager ?: return
        if (manager.getNotificationChannel(CHANNEL_ID) != null) return
        val channel = NotificationChannel(
            CHANNEL_ID,
            CHANNEL_NAME,
            NotificationManager.IMPORTANCE_DEFAULT,
        ).apply {
            description = "Уведомления о резком изменении температуры и приближающихся осадках"
        }
        manager.createNotificationChannel(channel)
    }

    fun hasNotificationPermission(): Boolean {
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            ContextCompat.checkSelfPermission(
                context,
                Manifest.permission.POST_NOTIFICATIONS,
            ) == PackageManager.PERMISSION_GRANTED
        } else {
            NotificationManagerCompat.from(context).areNotificationsEnabled()
        }
    }

    suspend fun evaluateAndNotify(forecast: WeatherForecast) {
        ensureNotificationChannel()
        val settings = dataStore.getWeatherAlertSettings()
        val prev = dataStore.getWeatherAlertState()
        val nowMillis = System.currentTimeMillis()

        val updatedBaseline = prev.copy(
            lastObservedTempC = forecast.current.temperatureC,
            lastObservedCondition = forecast.current.condition,
            lastObservedAtMillis = nowMillis,
            lastObservedLocationKey = forecast.location.locationKey,
        )

        if (!settings.alertsEnabled || !hasNotificationPermission()) {
            dataStore.saveWeatherAlertState(updatedBaseline)
            return
        }

        if (settings.quietHoursEnabled && isQuietHours(nowMillis)) {
            dataStore.saveWeatherAlertState(updatedBaseline)
            return
        }

        val candidate = buildAlertCandidate(
            forecast = forecast,
            prev = prev,
            tempChangeEnabled = settings.tempChangeEnabled,
            thresholdC = settings.tempThresholdC.coerceIn(3, 10),
            precipitationEnabled = settings.precipitationEnabled,
            nowMillis = nowMillis,
        )

        if (candidate != null && canSendAlert(prev, candidate.type, nowMillis)) {
            val sent = postNotification(
                notificationId = candidate.notificationId,
                title = candidate.title,
                body = candidate.body,
            )
            if (sent) {
                dataStore.saveWeatherAlertState(
                    updatedBaseline.copy(
                        lastAlertType = candidate.type,
                        lastAlertTimestampMillis = nowMillis,
                    )
                )
                return
            }
        }

        dataStore.saveWeatherAlertState(updatedBaseline)
    }

    fun sendTestNotification(): Boolean {
        ensureNotificationChannel()
        if (!hasNotificationPermission()) return false
        return postNotification(
            notificationId = NOTIFICATION_ID_TEST,
            title = "Nimbus — тест уведомлений",
            body = "Уведомления о резкой смене погоды и осадках работают корректно.",
        )
    }

    private fun buildAlertCandidate(
        forecast: WeatherForecast,
        prev: WeatherAlertState,
        tempChangeEnabled: Boolean,
        thresholdC: Int,
        precipitationEnabled: Boolean,
        nowMillis: Long,
    ): AlertCandidate? {
        val city = forecast.location.name
        val cur = forecast.current

        // 1. Upcoming precipitation (next 1–3 hours when currently dry)
        if (precipitationEnabled && !cur.condition.isPrecipitation) {
            val upcomingSlots = forecast.hourly
                .filter { it.epochMillis >= nowMillis - 15 * 60_000L && it.epochMillis <= nowMillis + 3.5 * 3_600_000.0 }
                .ifEmpty { forecast.hourly.take(3) }
                .take(3)

            val hit = upcomingSlots.firstOrNull {
                it.condition.isPrecipitation && it.precipitationProbability >= PRECIP_PROB_THRESHOLD
            }
            if (hit != null) {
                val hoursAhead = max(1, ((hit.epochMillis - nowMillis) / 3_600_000.0).roundToInt())
                val precipLabel = precipNameRu(hit.condition)
                val body = if (hoursAhead <= 1) {
                    "Через ~1 час ожидается $precipLabel (${hit.precipitationProbability}%)"
                } else {
                    "Через ~$hoursAhead ч ожидается $precipLabel (${hit.precipitationProbability}%)"
                }
                return AlertCandidate(
                    type = TYPE_PRECIPITATION,
                    notificationId = NOTIFICATION_ID_PRECIP,
                    title = "$city: скоро осадки",
                    body = body,
                )
            }
        }

        // 2. Sharp temperature drop or rise (vs last observation, next 6h, or tomorrow's daytime temp)
        if (tempChangeEnabled) {
            val currentTemp = cur.temperatureC

            // 2a. Next 6 hours extreme swing
            val next6h = forecast.hourly.take(6)
            if (next6h.isNotEmpty()) {
                val minNext = next6h.minByOrNull { it.temperatureC }
                val maxNext = next6h.maxByOrNull { it.temperatureC }
                val drop6h = minNext?.let { currentTemp - it.temperatureC } ?: 0
                val rise6h = maxNext?.let { it.temperatureC - currentTemp } ?: 0

                if (drop6h >= thresholdC && drop6h >= rise6h && minNext != null) {
                    return AlertCandidate(
                        type = TYPE_TEMP_DROP,
                        notificationId = NOTIFICATION_ID_TEMP,
                        title = "$city: резкое похолодание",
                        body = "С ${WeatherFormatter.formatSignedTemp(currentTemp)} до ${WeatherFormatter.formatSignedTemp(minNext.temperatureC)} за ближайшие часы",
                    )
                }
                if (rise6h >= thresholdC && maxNext != null) {
                    return AlertCandidate(
                        type = TYPE_TEMP_RISE,
                        notificationId = NOTIFICATION_ID_TEMP,
                        title = "$city: ожидается потепление",
                        body = "С ${WeatherFormatter.formatSignedTemp(currentTemp)} до ${WeatherFormatter.formatSignedTemp(maxNext.temperatureC)} за ближайшие часы",
                    )
                }
            }

            // 2b. Delta vs last observed snapshot for the same city
            val prevTemp = prev.lastObservedTempC
            val sameCity = prev.lastObservedLocationKey == forecast.location.locationKey
            val recentEnough = (nowMillis - prev.lastObservedAtMillis) in 1L..MAX_PREV_OBSERVATION_AGE_MS
            if (sameCity && recentEnough && prevTemp != null && abs(currentTemp - prevTemp) >= thresholdC) {
                return if (currentTemp < prevTemp) {
                    AlertCandidate(
                        type = TYPE_TEMP_DROP,
                        notificationId = NOTIFICATION_ID_TEMP,
                        title = "$city: похолодало",
                        body = "Температура опустилась с ${WeatherFormatter.formatSignedTemp(prevTemp)} до ${WeatherFormatter.formatSignedTemp(currentTemp)}",
                    )
                } else {
                    AlertCandidate(
                        type = TYPE_TEMP_RISE,
                        notificationId = NOTIFICATION_ID_TEMP,
                        title = "$city: потеплело",
                        body = "Температура поднялась с ${WeatherFormatter.formatSignedTemp(prevTemp)} до ${WeatherFormatter.formatSignedTemp(currentTemp)}",
                    )
                }
            }

            // 2c. Tomorrow's daytime temperature jump vs today
            val tomorrow = forecast.daily.getOrNull(1)
            if (tomorrow != null) {
                val deltaDay = tomorrow.tempDayC - cur.dayTempC
                if (abs(deltaDay) >= thresholdC) {
                    return if (deltaDay < 0) {
                        AlertCandidate(
                            type = TYPE_TEMP_DROP,
                            notificationId = NOTIFICATION_ID_TEMP,
                            title = "$city: завтра похолодание",
                            body = "Днём ${WeatherFormatter.formatSignedTemp(tomorrow.tempDayC)} вместо сегодняшних ${WeatherFormatter.formatSignedTemp(cur.dayTempC)}",
                        )
                    } else {
                        AlertCandidate(
                            type = TYPE_TEMP_RISE,
                            notificationId = NOTIFICATION_ID_TEMP,
                            title = "$city: завтра потепление",
                            body = "Днём до ${WeatherFormatter.formatSignedTemp(tomorrow.tempDayC)} вместо сегодняшних ${WeatherFormatter.formatSignedTemp(cur.dayTempC)}",
                        )
                    }
                }
            }
        }

        return null
    }

    private fun canSendAlert(prev: WeatherAlertState, type: String, nowMillis: Long): Boolean {
        if (prev.lastAlertType != type) return true
        return (nowMillis - prev.lastAlertTimestampMillis) >= COOLDOWN_MILLIS
    }

    private fun isQuietHours(nowMillis: Long): Boolean {
        val hour = Instant.ofEpochMilli(nowMillis).atZone(ZoneId.systemDefault()).hour
        return hour >= 23 || hour < 7
    }

    private fun precipNameRu(condition: WeatherCondition): String = when (condition) {
        WeatherCondition.DRIZZLE -> "морось"
        WeatherCondition.RAIN -> "дождь"
        WeatherCondition.HEAVY_RAIN -> "ливень"
        WeatherCondition.SNOW -> "снег"
        WeatherCondition.SLEET -> "мокрый снег"
        WeatherCondition.THUNDERSTORM -> "гроза"
        else -> "осадки"
    }

    private fun postNotification(
        notificationId: Int,
        title: String,
        body: String,
    ): Boolean {
        val intent = Intent(context, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
        }
        val contentIntent = PendingIntent.getActivity(
            context,
            notificationId,
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )

        val notification = NotificationCompat.Builder(context, CHANNEL_ID)
            .setSmallIcon(R.drawable.ic_notif_weather)
            .setContentTitle(title)
            .setContentText(body)
            .setStyle(NotificationCompat.BigTextStyle().bigText(body))
            .setPriority(NotificationCompat.PRIORITY_DEFAULT)
            .setAutoCancel(true)
            .setContentIntent(contentIntent)
            .build()

        return runCatching {
            NotificationManagerCompat.from(context).notify(notificationId, notification)
            true
        }.getOrDefault(false)
    }

    private data class AlertCandidate(
        val type: String,
        val notificationId: Int,
        val title: String,
        val body: String,
    )

    companion object {
        const val CHANNEL_ID = "weather_alerts"
        private const val CHANNEL_NAME = "Изменения погоды"
        private const val TYPE_TEMP_DROP = "TEMP_DROP"
        private const val TYPE_TEMP_RISE = "TEMP_RISE"
        private const val TYPE_PRECIPITATION = "PRECIPITATION"
        private const val PRECIP_PROB_THRESHOLD = 40
        private const val COOLDOWN_MILLIS = 3 * 60 * 60 * 1000L
        private const val MAX_PREV_OBSERVATION_AGE_MS = 24 * 60 * 60 * 1000L
        private const val NOTIFICATION_ID_TEMP = 7101
        private const val NOTIFICATION_ID_PRECIP = 7102
        private const val NOTIFICATION_ID_TEST = 7199
    }
}
