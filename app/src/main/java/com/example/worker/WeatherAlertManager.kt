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
import com.example.model.WeatherIconPack
import com.example.ui.icons.WeatherIconManager
import java.time.Instant
import java.time.ZoneId
import kotlin.math.abs
import kotlin.math.max
import kotlin.math.roundToInt

/**
 * Local weather change alert manager evaluating fresh forecasts against the previous DataStore snapshot.
 * Supports large colored icons from the active WeatherIconPack, event-specific accent colors,
 * optional IMPORTANCE_HIGH heads-up + sound + short double-vibration channel, 3-hour cooldown,
 * and optional quiet hours.
 */
class WeatherAlertManager(
    private val context: Context,
    private val dataStore: WeatherPreferencesDataStore,
) {
    fun ensureNotificationChannel() {
        val manager = context.getSystemService(Context.NOTIFICATION_SERVICE) as? NotificationManager ?: return
        if (manager.getNotificationChannel(CHANNEL_ID) == null) {
            val defaultChannel = NotificationChannel(
                CHANNEL_ID,
                CHANNEL_NAME,
                NotificationManager.IMPORTANCE_DEFAULT,
            ).apply {
                description = "Уведомления о резком изменении температуры и приближающихся осадках"
            }
            manager.createNotificationChannel(defaultChannel)
        }
        if (manager.getNotificationChannel(CHANNEL_ID_HIGH) == null) {
            val highChannel = NotificationChannel(
                CHANNEL_ID_HIGH,
                CHANNEL_NAME_HIGH,
                NotificationManager.IMPORTANCE_HIGH,
            ).apply {
                description = "Яркие уведомления со звуком, вибрацией и всплывающим окном"
                enableVibration(true)
                vibrationPattern = VIBRATION_PATTERN
                enableLights(true)
                lightColor = COLOR_RAIN
            }
            manager.createNotificationChannel(highChannel)
        }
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
        val appAppearance = dataStore.getAppAppearance()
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
                summaryText = candidate.summaryText,
                expandedText = candidate.expandedText,
                condition = candidate.condition,
                accentColor = candidate.accentColor,
                iconPack = appAppearance.iconPack,
                highPriority = settings.highPriorityAlert,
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

    suspend fun sendTestNotification(): Boolean {
        ensureNotificationChannel()
        if (!hasNotificationPermission()) return false
        val settings = dataStore.getWeatherAlertSettings()
        val appearance = dataStore.getAppAppearance()
        return postNotification(
            notificationId = NOTIFICATION_ID_TEST,
            title = "Nimbus — тест уведомлений",
            summaryText = "Ожидается дождь через ~1 ч (75%)",
            expandedText = "Сейчас +14° → ожидается +9°.\nЧерез ~1 час прогнозируется дождь с вероятностью 75%.\nРежим канала: ${if (settings.highPriorityAlert) "яркий (звук + вибрация + всплывающее окно)" else "обычный"}.",
            condition = WeatherCondition.RAIN,
            accentColor = COLOR_RAIN,
            iconPack = appearance.iconPack,
            highPriority = settings.highPriorityAlert,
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
                val accent = when (hit.condition) {
                    WeatherCondition.THUNDERSTORM -> COLOR_THUNDER
                    WeatherCondition.SNOW, WeatherCondition.SLEET -> COLOR_SNOW
                    else -> COLOR_RAIN
                }
                val whenText = if (hoursAhead <= 1) "через ~1 час" else "через ~$hoursAhead ч"
                val summary = "${precipLabel.replaceFirstChar { it.uppercase() }} $whenText (${hit.precipitationProbability}%)"
                val expanded = buildString {
                    append("Сейчас ${WeatherFormatter.formatSignedTemp(cur.temperatureC)} → к ${hit.hourLabel} ожидается ${WeatherFormatter.formatSignedTemp(hit.temperatureC)}.\n")
                    append("Прогнозируется $precipLabel $whenText.\n")
                    append("Вероятность осадков: ${hit.precipitationProbability}%.")
                }
                return AlertCandidate(
                    type = TYPE_PRECIPITATION,
                    notificationId = NOTIFICATION_ID_PRECIP,
                    title = "$city: скоро $precipLabel",
                    summaryText = summary,
                    expandedText = expanded,
                    condition = hit.condition,
                    accentColor = accent,
                )
            }
        }

        // 2. Sharp temperature drop or rise (next 6h, vs last observation, or tomorrow's daytime temp)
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
                    val hoursAhead = max(1, ((minNext.epochMillis - nowMillis) / 3_600_000.0).roundToInt())
                    return AlertCandidate(
                        type = TYPE_TEMP_DROP,
                        notificationId = NOTIFICATION_ID_TEMP,
                        title = "$city: резкое похолодание",
                        summaryText = "${WeatherFormatter.formatSignedTemp(currentTemp)} → ${WeatherFormatter.formatSignedTemp(minNext.temperatureC)} за $hoursAhead ч",
                        expandedText = "Сейчас ${WeatherFormatter.formatSignedTemp(currentTemp)} → ожидается ${WeatherFormatter.formatSignedTemp(minNext.temperatureC)} (через ~$hoursAhead ч, в ${minNext.hourLabel}).\nВероятность осадков: ${minNext.precipitationProbability}%.",
                        condition = minNext.condition,
                        accentColor = COLOR_COOLING,
                    )
                }
                if (rise6h >= thresholdC && maxNext != null) {
                    val hoursAhead = max(1, ((maxNext.epochMillis - nowMillis) / 3_600_000.0).roundToInt())
                    return AlertCandidate(
                        type = TYPE_TEMP_RISE,
                        notificationId = NOTIFICATION_ID_TEMP,
                        title = "$city: резкое потепление",
                        summaryText = "${WeatherFormatter.formatSignedTemp(currentTemp)} → ${WeatherFormatter.formatSignedTemp(maxNext.temperatureC)} за $hoursAhead ч",
                        expandedText = "Сейчас ${WeatherFormatter.formatSignedTemp(currentTemp)} → ожидается ${WeatherFormatter.formatSignedTemp(maxNext.temperatureC)} (через ~$hoursAhead ч, в ${maxNext.hourLabel}).\nВероятность осадков: ${maxNext.precipitationProbability}%.",
                        condition = maxNext.condition,
                        accentColor = COLOR_WARMING,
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
                        summaryText = "${WeatherFormatter.formatSignedTemp(prevTemp)} → ${WeatherFormatter.formatSignedTemp(currentTemp)}",
                        expandedText = "С предыдущего замера температура опустилась с ${WeatherFormatter.formatSignedTemp(prevTemp)} до ${WeatherFormatter.formatSignedTemp(currentTemp)}.\nОщущается как ${WeatherFormatter.formatSignedTemp(cur.feelsLikeC)}.",
                        condition = cur.condition,
                        accentColor = COLOR_COOLING,
                    )
                } else {
                    AlertCandidate(
                        type = TYPE_TEMP_RISE,
                        notificationId = NOTIFICATION_ID_TEMP,
                        title = "$city: потеплело",
                        summaryText = "${WeatherFormatter.formatSignedTemp(prevTemp)} → ${WeatherFormatter.formatSignedTemp(currentTemp)}",
                        expandedText = "С предыдущего замера температура поднялась с ${WeatherFormatter.formatSignedTemp(prevTemp)} до ${WeatherFormatter.formatSignedTemp(currentTemp)}.\nОщущается как ${WeatherFormatter.formatSignedTemp(cur.feelsLikeC)}.",
                        condition = cur.condition,
                        accentColor = COLOR_WARMING,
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
                            summaryText = "Сегодня ${WeatherFormatter.formatSignedTemp(cur.dayTempC)} → завтра ${WeatherFormatter.formatSignedTemp(tomorrow.tempDayC)}",
                            expandedText = "Днём сегодня ${WeatherFormatter.formatSignedTemp(cur.dayTempC)} → завтра ожидается ${WeatherFormatter.formatSignedTemp(tomorrow.tempDayC)} (ночью ${WeatherFormatter.formatSignedTemp(tomorrow.tempNightC)}).\nВероятность осадков завтра: ${tomorrow.precipitationProbability}%.",
                            condition = tomorrow.condition,
                            accentColor = COLOR_COOLING,
                        )
                    } else {
                        AlertCandidate(
                            type = TYPE_TEMP_RISE,
                            notificationId = NOTIFICATION_ID_TEMP,
                            title = "$city: завтра потепление",
                            summaryText = "Сегодня ${WeatherFormatter.formatSignedTemp(cur.dayTempC)} → завтра ${WeatherFormatter.formatSignedTemp(tomorrow.tempDayC)}",
                            expandedText = "Днём сегодня ${WeatherFormatter.formatSignedTemp(cur.dayTempC)} → завтра ожидается ${WeatherFormatter.formatSignedTemp(tomorrow.tempDayC)} (ночью ${WeatherFormatter.formatSignedTemp(tomorrow.tempNightC)}).\nВероятность осадков завтра: ${tomorrow.precipitationProbability}%.",
                            condition = tomorrow.condition,
                            accentColor = COLOR_WARMING,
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
        summaryText: String,
        expandedText: String,
        condition: WeatherCondition,
        accentColor: Int,
        iconPack: WeatherIconPack,
        highPriority: Boolean,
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

        val channelId = if (highPriority) CHANNEL_ID_HIGH else CHANNEL_ID
        val largeIcon = WeatherIconManager.renderIconBitmap(
            context = context,
            condition = condition,
            pack = iconPack,
            sizePx = 128,
        )

        val builder = NotificationCompat.Builder(context, channelId)
            .setSmallIcon(R.drawable.ic_notif_weather)
            .setColor(accentColor)
            .setContentTitle(title)
            .setContentText(summaryText)
            .setStyle(NotificationCompat.BigTextStyle().bigText(expandedText))
            .setPriority(
                if (highPriority) NotificationCompat.PRIORITY_HIGH else NotificationCompat.PRIORITY_DEFAULT
            )
            .setAutoCancel(true)
            .setContentIntent(contentIntent)

        if (largeIcon != null) {
            builder.setLargeIcon(largeIcon)
        }
        if (highPriority) {
            builder.setVibrate(VIBRATION_PATTERN)
            builder.setDefaults(NotificationCompat.DEFAULT_SOUND or NotificationCompat.DEFAULT_LIGHTS)
        }

        return runCatching {
            NotificationManagerCompat.from(context).notify(notificationId, builder.build())
            true
        }.getOrDefault(false)
    }

    private data class AlertCandidate(
        val type: String,
        val notificationId: Int,
        val title: String,
        val summaryText: String,
        val expandedText: String,
        val condition: WeatherCondition,
        val accentColor: Int,
    )

    companion object {
        const val CHANNEL_ID = "weather_alerts"
        const val CHANNEL_ID_HIGH = "weather_alerts_high"
        private const val CHANNEL_NAME = "Изменения погоды"
        private const val CHANNEL_NAME_HIGH = "Важные изменения погоды (яркие)"
        private const val TYPE_TEMP_DROP = "TEMP_DROP"
        private const val TYPE_TEMP_RISE = "TEMP_RISE"
        private const val TYPE_PRECIPITATION = "PRECIPITATION"
        private const val PRECIP_PROB_THRESHOLD = 40
        private const val COOLDOWN_MILLIS = 3 * 60 * 60 * 1000L
        private const val MAX_PREV_OBSERVATION_AGE_MS = 24 * 60 * 60 * 1000L
        private const val NOTIFICATION_ID_TEMP = 7101
        private const val NOTIFICATION_ID_PRECIP = 7102
        private const val NOTIFICATION_ID_TEST = 7199
        private val VIBRATION_PATTERN = longArrayOf(0L, 120L, 80L, 120L)

        // Event-specific notification accent colors
        const val COLOR_RAIN = 0xFF2196F3.toInt()
        const val COLOR_SNOW = 0xFF4FC3F7.toInt()
        const val COLOR_WARMING = 0xFFFF9800.toInt()
        const val COLOR_COOLING = 0xFF00BFA5.toInt()
        const val COLOR_THUNDER = 0xFF7C4DFF.toInt()
    }
}
