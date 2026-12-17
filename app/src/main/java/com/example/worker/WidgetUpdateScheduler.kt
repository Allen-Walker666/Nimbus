package com.example.worker

import android.app.AlarmManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import androidx.work.Constraints
import androidx.work.ExistingPeriodicWorkPolicy
import androidx.work.ExistingWorkPolicy
import androidx.work.NetworkType
import androidx.work.OneTimeWorkRequestBuilder
import androidx.work.OutOfQuotaPolicy
import androidx.work.PeriodicWorkRequestBuilder
import androidx.work.WorkInfo
import androidx.work.WorkManager
import androidx.work.workDataOf
import com.example.data.local.WeatherPreferencesDataStore
import kotlinx.coroutines.flow.first
import java.util.concurrent.TimeUnit

class WidgetUpdateScheduler(
    private val context: Context,
    private val dataStore: WeatherPreferencesDataStore,
) {
    private val workManager: WorkManager
        get() = WorkManager.getInstance(context)

    suspend fun rescheduleAll() {
        val configs = dataStore.getAllWidgetConfigs()
        val activeIntervals = configs
            .map { it.refreshIntervalMinutes }
            .filter { it > 0 }
        val globalInterval = dataStore.getGlobalRefreshMinutes()
        val effectiveIntervalMinutes = when {
            activeIntervals.isNotEmpty() -> activeIntervals.min()
            globalInterval > 0 -> globalInterval
            else -> 0
        }

        if (effectiveIntervalMinutes <= 0) {
            cancelPeriodicUpdates()
        } else {
            val clampedMinutes = effectiveIntervalMinutes.coerceAtLeast(15).toLong()
            val constraints = Constraints.Builder()
                .setRequiredNetworkType(NetworkType.CONNECTED)
                .build()

            val periodicRequest = PeriodicWorkRequestBuilder<WeatherSyncWorker>(
                clampedMinutes,
                TimeUnit.MINUTES,
            )
                .setConstraints(constraints)
                .addTag(TAG_PERIODIC_SYNC)
                .build()

            workManager.enqueueUniquePeriodicWork(
                UNIQUE_PERIODIC_WORK,
                ExistingPeriodicWorkPolicy.UPDATE,
                periodicRequest,
            )

            scheduleAlarmFallback(clampedMinutes)
        }

        scheduleClockTickIfNeeded()
    }

    suspend fun scheduleClockTickIfNeeded() {
        val hasClockWidget = dataStore.getAllWidgetConfigs().any {
            it.sizeType == com.example.model.WidgetSizeType.SIZE_4X4 && it.showClockAndDate
        }
        val alarmManager = context.getSystemService(Context.ALARM_SERVICE) as? AlarmManager ?: return
        val pendingIntent = buildClockAlarmPendingIntent()
        if (!hasClockWidget) {
            alarmManager.cancel(pendingIntent)
            return
        }
        val now = System.currentTimeMillis()
        val nextMinuteMillis = ((now / 60_000L) + 1L) * 60_000L + 500L
        // Non-wakeup AlarmManager.RTC avoids waking device while keeping visible clock synced on minute boundaries
        alarmManager.set(
            AlarmManager.RTC,
            nextMinuteMillis,
            pendingIntent,
        )
    }

    fun scheduleAlarmFallback(intervalMinutes: Long) {
        if (intervalMinutes <= 0L) {
            cancelAlarmFallback()
            return
        }
        val alarmManager = context.getSystemService(Context.ALARM_SERVICE) as? AlarmManager ?: return
        val triggerAt = System.currentTimeMillis() + intervalMinutes * 60_000L
        val pendingIntent = buildAlarmPendingIntent()
        // setAndAllowWhileIdle wakes in Doze/HyperOS idle without requiring restricted exact alarm permission
        alarmManager.setAndAllowWhileIdle(
            AlarmManager.RTC_WAKEUP,
            triggerAt,
            pendingIntent,
        )
    }

    fun cancelPeriodicUpdates() {
        workManager.cancelUniqueWork(UNIQUE_PERIODIC_WORK)
        cancelAlarmFallback()
    }

    private fun cancelAlarmFallback() {
        val alarmManager = context.getSystemService(Context.ALARM_SERVICE) as? AlarmManager ?: return
        alarmManager.cancel(buildAlarmPendingIntent())
    }

    fun triggerImmediateUpdate(appWidgetId: Int? = null) {
        val input = if (appWidgetId != null && appWidgetId > 0) {
            workDataOf(WeatherSyncWorker.KEY_WIDGET_ID to appWidgetId)
        } else {
            workDataOf()
        }
        val request = OneTimeWorkRequestBuilder<WeatherSyncWorker>()
            .setInputData(input)
            .setExpedited(OutOfQuotaPolicy.RUN_AS_NON_EXPEDITED_WORK_REQUEST)
            .build()
        workManager.enqueueUniqueWork(
            "weather_immediate_${appWidgetId ?: "all"}",
            ExistingWorkPolicy.REPLACE,
            request,
        )
    }

    suspend fun getPeriodicWorkStatusSummary(): String {
        val infos = runCatching {
            workManager.getWorkInfosForUniqueWork(UNIQUE_PERIODIC_WORK).get()
        }.getOrDefault(emptyList())
        val info = infos.firstOrNull() ?: return "Не запланировано"
        return when (info.state) {
            WorkInfo.State.ENQUEUED -> "Активно (ожидает интервал)"
            WorkInfo.State.RUNNING -> "Выполняется сейчас"
            WorkInfo.State.BLOCKED -> "Ожидает сеть"
            WorkInfo.State.SUCCEEDED -> "Выполнено"
            WorkInfo.State.FAILED -> "Ошибка"
            WorkInfo.State.CANCELLED -> "Отключено"
        }
    }

    private fun buildAlarmPendingIntent(): PendingIntent {
        val intent = Intent(context, WidgetAlarmReceiver::class.java).apply {
            action = ACTION_WIDGET_ALARM_SYNC
        }
        return PendingIntent.getBroadcast(
            context,
            ALARM_REQUEST_CODE,
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )
    }

    private fun buildClockAlarmPendingIntent(): PendingIntent {
        val intent = Intent(context, WidgetAlarmReceiver::class.java).apply {
            action = ACTION_WIDGET_CLOCK_TICK
        }
        return PendingIntent.getBroadcast(
            context,
            CLOCK_ALARM_REQUEST_CODE,
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )
    }

    companion object {
        const val UNIQUE_PERIODIC_WORK = "yasno_weather_periodic_sync"
        const val TAG_PERIODIC_SYNC = "tag_weather_periodic_sync"
        const val ACTION_WIDGET_ALARM_SYNC = "com.example.action.WIDGET_ALARM_SYNC"
        const val ACTION_WIDGET_CLOCK_TICK = "com.example.action.WIDGET_CLOCK_TICK"
        private const val ALARM_REQUEST_CODE = 4201
        private const val CLOCK_ALARM_REQUEST_CODE = 4202
    }
}
