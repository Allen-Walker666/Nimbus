package com.example.ui.main

import android.Manifest
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.provider.Settings
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.BatteryChargingFull
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.DeleteSweep
import androidx.compose.material.icons.filled.ErrorOutline
import androidx.compose.material.icons.filled.Key
import androidx.compose.material.icons.filled.NotificationsActive
import androidx.compose.material.icons.filled.Palette
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.RocketLaunch
import androidx.compose.material.icons.filled.Schedule
import androidx.compose.material.icons.filled.WarningAmber
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import com.example.model.AppAppearanceSettings
import com.example.model.BackgroundPreset
import com.example.model.WeatherAlertSettings
import com.example.model.WeatherCondition
import com.example.model.WidgetUpdateLogEntry
import com.example.ui.components.BackgroundPresetGallery
import com.example.ui.components.IconPackSelectorSection
import com.example.ui.theme.ErrorRed
import com.example.ui.theme.SuccessGreen
import com.example.ui.theme.WarningAmber
import java.time.Instant
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.util.Locale

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun HyperOsDiagnosticsScreen(
    state: MainUiState,
    onSaveYandexKey: (String) -> Unit,
    onTestYandexKey: (String) -> Unit,
    onSetGlobalRefreshMinutes: (Int) -> Unit,
    onRefreshAllWidgets: () -> Unit,
    onRefreshStatus: () -> Unit,
    onClearLogs: () -> Unit,
    onUpdateAlertSettings: ((WeatherAlertSettings) -> WeatherAlertSettings) -> Unit,
    onSendTestNotification: () -> Unit,
    onUpdateAppAppearance: ((AppAppearanceSettings) -> AppAppearanceSettings) -> Unit,
    onPickAppBackgroundPhoto: (Uri) -> Unit,
    modifier: Modifier = Modifier,
) {
    val context = LocalContext.current
    var apiKeyDraft by remember(state.yandexApiKey) { mutableStateOf(state.yandexApiKey) }
    var hasNotifPermission by remember { mutableStateOf(checkNotificationPermission(context)) }
    var pendingTestAfterGrant by remember { mutableStateOf(false) }

    val notificationPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission(),
    ) { granted ->
        hasNotifPermission = granted || checkNotificationPermission(context)
        if (granted) {
            onUpdateAlertSettings { it.copy(alertsEnabled = true) }
            if (pendingTestAfterGrant) {
                pendingTestAfterGrant = false
                onSendTestNotification()
            }
        } else {
            pendingTestAfterGrant = false
        }
    }

    val appPhotoPickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia(),
    ) { uri ->
        if (uri != null) {
            onPickAppBackgroundPhoto(uri)
        }
    }

    Box(
        modifier = modifier.fillMaxSize(),
        contentAlignment = Alignment.TopCenter,
    ) {
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .widthIn(max = 680.dp),
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            // Section 1: HyperOS 4 / Xiaomi Background Optimization
            item {
                Card(
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                    shape = RoundedCornerShape(20.dp),
                ) {
                    Column(
                        modifier = Modifier.padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(
                                imageVector = if (state.isBatteryOptimizationIgnored) {
                                    Icons.Default.CheckCircle
                                } else {
                                    Icons.Default.WarningAmber
                                },
                                contentDescription = null,
                                tint = if (state.isBatteryOptimizationIgnored) SuccessGreen else WarningAmber,
                            )
                            Spacer(modifier = Modifier.width(8.dp))
                            Text(
                                text = "Диагностика Xiaomi / HyperOS 4",
                                style = MaterialTheme.typography.titleMedium,
                            )
                        }

                        Text(
                            text = if (state.isBatteryOptimizationIgnored) {
                                "Энергосбережение: ограничения сняты (приложение может обновлять виджеты в фоне)."
                            } else {
                                "Энергосбережение активно: HyperOS может останавливать фоновые обновления виджетов."
                            },
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )

                        Button(
                            onClick = {
                                requestIgnoreBatteryOptimizations(context)
                                onRefreshStatus()
                            },
                            contentPadding = PaddingValues(horizontal = 14.dp, vertical = 10.dp),
                            modifier = Modifier
                                .fillMaxWidth()
                                .defaultMinSize(minHeight = 48.dp)
                                .testTag("diag_battery_opt_button"),
                        ) {
                            Icon(Icons.Default.BatteryChargingFull, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(modifier = Modifier.width(8.dp))
                            Text(
                                text = "Отключить оптимизацию батареи",
                                maxLines = 2,
                                softWrap = true,
                                overflow = TextOverflow.Visible,
                                textAlign = TextAlign.Center,
                            )
                        }

                        OutlinedButton(
                            onClick = { openXiaomiAutoStartSettings(context) },
                            contentPadding = PaddingValues(horizontal = 14.dp, vertical = 10.dp),
                            modifier = Modifier
                                .fillMaxWidth()
                                .defaultMinSize(minHeight = 48.dp)
                                .testTag("diag_autostart_button"),
                        ) {
                            Icon(Icons.Default.RocketLaunch, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(modifier = Modifier.width(8.dp))
                            Text(
                                text = "Автозапуск в фоне (MIUI / HyperOS)",
                                maxLines = 2,
                                softWrap = true,
                                overflow = TextOverflow.Visible,
                                textAlign = TextAlign.Center,
                            )
                        }
                    }
                }
            }

            // Section 2: WorkManager + AlarmManager Schedule
            item {
                Card(
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                    shape = RoundedCornerShape(20.dp),
                ) {
                    Column(
                        modifier = Modifier.padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(
                                imageVector = Icons.Default.Schedule,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.primary,
                            )
                            Spacer(modifier = Modifier.width(8.dp))
                            Text(
                                text = "Планировщик обновлений",
                                style = MaterialTheme.typography.titleMedium,
                            )
                        }
                        Text(
                            text = "WorkManager: ${state.workManagerStatus}\nAlarmManager: setAndAllowWhileIdle активен при включённом интервале",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )

                        Text(
                            text = "Интервал по умолчанию",
                            style = MaterialTheme.typography.labelMedium,
                        )
                        val intervals = listOf(15 to "15 мин", 30 to "30 мин", 60 to "1 час", 120 to "2 часа", 0 to "Вручную")
                        FlowRow(
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalArrangement = Arrangement.spacedBy(6.dp),
                        ) {
                            intervals.forEach { (mins, label) ->
                                FilterChip(
                                    selected = state.globalRefreshMinutes == mins,
                                    onClick = { onSetGlobalRefreshMinutes(mins) },
                                    label = { Text(label) },
                                )
                            }
                        }

                        OutlinedButton(
                            onClick = onRefreshAllWidgets,
                            contentPadding = PaddingValues(horizontal = 14.dp, vertical = 10.dp),
                            modifier = Modifier
                                .fillMaxWidth()
                                .defaultMinSize(minHeight = 48.dp)
                                .testTag("diag_refresh_all_button"),
                        ) {
                            Icon(Icons.Default.Refresh, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(modifier = Modifier.width(8.dp))
                            Text(
                                text = "Принудительно обновить все виджеты",
                                maxLines = 2,
                                softWrap = true,
                                overflow = TextOverflow.Visible,
                                textAlign = TextAlign.Center,
                            )
                        }
                    }
                }
            }

            // Section 2.5: Weather Change Alert Notifications
            item {
                val alerts = state.alertSettings
                Card(
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                    shape = RoundedCornerShape(20.dp),
                ) {
                    Column(
                        modifier = Modifier.padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(
                                imageVector = Icons.Default.NotificationsActive,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.primary,
                            )
                            Spacer(modifier = Modifier.width(8.dp))
                            Text(
                                text = "Уведомления о погоде",
                                style = MaterialTheme.typography.titleMedium,
                            )
                        }

                        AlertToggleRow(
                            title = "Уведомления о смене погоды",
                            checked = alerts.alertsEnabled,
                            testTag = "alerts_master_switch",
                            onCheckedChange = { checked ->
                                if (checked && Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU && !hasNotifPermission) {
                                    notificationPermissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
                                } else {
                                    onUpdateAlertSettings { it.copy(alertsEnabled = checked) }
                                }
                            },
                        )

                        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU && !hasNotifPermission) {
                            Text(
                                text = "Для доставки на Android 13–17 требуется разрешение на уведомления.",
                                style = MaterialTheme.typography.bodySmall,
                                color = WarningAmber,
                            )
                        }

                        if (alerts.alertsEnabled) {
                            HorizontalDivider(thickness = 0.5.dp)

                            AlertToggleRow(
                                title = "Потепление / похолодание",
                                checked = alerts.tempChangeEnabled,
                                testTag = "alerts_temp_switch",
                                onCheckedChange = { checked ->
                                    onUpdateAlertSettings { it.copy(tempChangeEnabled = checked) }
                                },
                            )

                            if (alerts.tempChangeEnabled) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                                ) {
                                    Text(
                                        text = "Порог:",
                                        style = MaterialTheme.typography.bodyMedium,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    )
                                    listOf(3, 5, 7).forEach { threshold ->
                                        FilterChip(
                                            selected = alerts.tempThresholdC == threshold,
                                            onClick = {
                                                onUpdateAlertSettings { it.copy(tempThresholdC = threshold) }
                                            },
                                            label = { Text("$threshold°") },
                                            modifier = Modifier.testTag("alerts_threshold_$threshold"),
                                        )
                                    }
                                }
                            }

                            AlertToggleRow(
                                title = "Осадки: дождь и снег",
                                checked = alerts.precipitationEnabled,
                                testTag = "alerts_precip_switch",
                                onCheckedChange = { checked ->
                                    onUpdateAlertSettings { it.copy(precipitationEnabled = checked) }
                                },
                            )

                            AlertToggleRow(
                                title = "Тихие часы 23:00–07:00",
                                checked = alerts.quietHoursEnabled,
                                testTag = "alerts_quiet_hours_switch",
                                onCheckedChange = { checked ->
                                    onUpdateAlertSettings { it.copy(quietHoursEnabled = checked) }
                                },
                            )

                            AlertToggleRow(
                                title = "Яркое уведомление (звук + вибрация + всплывающее окно)",
                                checked = alerts.highPriorityAlert,
                                testTag = "alerts_high_priority_switch",
                                onCheckedChange = { checked ->
                                    onUpdateAlertSettings { it.copy(highPriorityAlert = checked) }
                                },
                            )
                        }

                        OutlinedButton(
                            onClick = {
                                hasNotifPermission = checkNotificationPermission(context)
                                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU && !hasNotifPermission) {
                                    pendingTestAfterGrant = true
                                    notificationPermissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
                                } else {
                                    onSendTestNotification()
                                }
                            },
                            contentPadding = PaddingValues(horizontal = 14.dp, vertical = 10.dp),
                            modifier = Modifier
                                .fillMaxWidth()
                                .defaultMinSize(minHeight = 48.dp)
                                .testTag("alerts_test_button"),
                        ) {
                            Icon(Icons.Default.NotificationsActive, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(modifier = Modifier.width(8.dp))
                            Text(
                                text = "Тестовое уведомление",
                                maxLines = 2,
                                softWrap = true,
                                overflow = TextOverflow.Visible,
                                textAlign = TextAlign.Center,
                            )
                        }

                        state.alertStatusMessage?.let { msg ->
                            Text(
                                text = msg,
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.primary,
                            )
                        }
                    }
                }
            }

            // Section 2.75: App Appearance (Icon Packs with previews, Background Gallery, Weather Animation)
            item {
                val appAppearance = state.appAppearance
                val currentCondition = state.forecast?.current?.condition ?: WeatherCondition.PARTLY_CLOUDY_DAY
                Card(
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                    shape = RoundedCornerShape(20.dp),
                ) {
                    Column(
                        modifier = Modifier.padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(12.dp),
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(
                                imageVector = Icons.Default.Palette,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.primary,
                            )
                            Spacer(modifier = Modifier.width(8.dp))
                            Text(
                                text = "Оформление приложения",
                                style = MaterialTheme.typography.titleMedium,
                            )
                        }

                        AlertToggleRow(
                            title = "Живая анимация погоды на экране",
                            checked = appAppearance.enableAppWeatherAnimation,
                            testTag = "app_weather_anim_switch",
                            onCheckedChange = { checked ->
                                onUpdateAppAppearance { it.copy(enableAppWeatherAnimation = checked) }
                            },
                        )

                        HorizontalDivider(thickness = 0.5.dp)

                        IconPackSelectorSection(
                            selectedPack = appAppearance.iconPack,
                            onSelectPack = { pack ->
                                onUpdateAppAppearance { it.copy(iconPack = pack) }
                            },
                        )

                        HorizontalDivider(thickness = 0.5.dp)

                        Text(
                            text = "Фон главного экрана приложения",
                            style = MaterialTheme.typography.titleMedium,
                        )
                        BackgroundPresetGallery(
                            selectedPreset = appAppearance.backgroundPreset,
                            currentCondition = currentCondition,
                            customColorArgb = appAppearance.customBgColorArgb,
                            customImagePath = appAppearance.customImagePath,
                            opacityPercent = appAppearance.bgOpacityPercent,
                            onSelectPreset = { preset ->
                                onUpdateAppAppearance { it.copy(backgroundPreset = preset) }
                            },
                            onCustomColorChange = { argb ->
                                onUpdateAppAppearance {
                                    it.copy(
                                        backgroundPreset = BackgroundPreset.CUSTOM_COLOR,
                                        customBgColorArgb = argb,
                                    )
                                }
                            },
                            onOpacityChange = { opacity ->
                                onUpdateAppAppearance { it.copy(bgOpacityPercent = opacity) }
                            },
                            onPickPhoto = {
                                appPhotoPickerLauncher.launch(
                                    PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
                                )
                            },
                            showOpacitySlider = true,
                        )
                    }
                }
            }

            // Section 3: Optional Yandex Weather API Key
            item {
                Card(
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                    shape = RoundedCornerShape(20.dp),
                ) {
                    Column(
                        modifier = Modifier.padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(
                                imageVector = Icons.Default.Key,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.primary,
                            )
                            Spacer(modifier = Modifier.width(8.dp))
                            Text(
                                text = "Источник данных: Яндекс.Погода API",
                                style = MaterialTheme.typography.titleMedium,
                            )
                        }
                        Text(
                            text = "По умолчанию используется бесплатный Open-Meteo без ключа. Если ввести X-Yandex-Weather-Key, приложение будет запрашивать Яндекс.Погоду с автоматическим резервным переходом на Open-Meteo при ошибке.",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )

                        OutlinedTextField(
                            value = apiKeyDraft,
                            onValueChange = { apiKeyDraft = it },
                            label = { Text("X-Yandex-Weather-Key (необязательно)") },
                            singleLine = true,
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("yandex_api_key_input"),
                        )

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Button(
                                onClick = { onSaveYandexKey(apiKeyDraft) },
                                contentPadding = PaddingValues(horizontal = 14.dp, vertical = 10.dp),
                                modifier = Modifier
                                    .weight(1f)
                                    .defaultMinSize(minHeight = 48.dp)
                                    .testTag("save_yandex_key_button"),
                            ) {
                                Text(
                                    text = "Сохранить",
                                    maxLines = 2,
                                    softWrap = true,
                                    overflow = TextOverflow.Visible,
                                    textAlign = TextAlign.Center,
                                )
                            }
                            OutlinedButton(
                                onClick = { onTestYandexKey(apiKeyDraft) },
                                enabled = !state.isTestingYandexKey,
                                contentPadding = PaddingValues(horizontal = 14.dp, vertical = 10.dp),
                                modifier = Modifier
                                    .weight(1f)
                                    .defaultMinSize(minHeight = 48.dp)
                                    .testTag("test_yandex_key_button"),
                            ) {
                                if (state.isTestingYandexKey) {
                                    CircularProgressIndicator(modifier = Modifier.size(16.dp), strokeWidth = 2.dp)
                                } else {
                                    Text(
                                        text = "Проверить ключ",
                                        maxLines = 2,
                                        softWrap = true,
                                        overflow = TextOverflow.Visible,
                                        textAlign = TextAlign.Center,
                                    )
                                }
                            }
                        }

                        state.yandexTestResult?.let { msg ->
                            Text(
                                text = msg,
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.primary,
                            )
                        }
                    }
                }
            }

            // Section 4: Update Logs
            item {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(
                        text = "Лог последних обновлений (${state.updateLogs.size})",
                        style = MaterialTheme.typography.titleMedium,
                    )
                    if (state.updateLogs.isNotEmpty()) {
                        IconButton(onClick = onClearLogs) {
                            Icon(Icons.Default.DeleteSweep, contentDescription = "Очистить лог")
                        }
                    }
                }
            }

            if (state.updateLogs.isEmpty()) {
                item {
                    Card(
                        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                        shape = RoundedCornerShape(16.dp),
                    ) {
                        Text(
                            text = "История обновлений пока пуста.",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.padding(16.dp),
                        )
                    }
                }
            } else {
                items(state.updateLogs) { entry ->
                    UpdateLogCard(entry = entry)
                }
            }
        }
    }
}

@Composable
private fun UpdateLogCard(entry: WidgetUpdateLogEntry) {
    val fmt = DateTimeFormatter.ofPattern("dd.MM HH:mm:ss", Locale.forLanguageTag("ru-RU"))
    val timeStr = Instant.ofEpochMilli(entry.timestampMillis)
        .atZone(ZoneId.systemDefault())
        .format(fmt)
    val targetLabel = if (entry.widgetId > 0) "Виджет #${entry.widgetId}" else "Приложение"

    Surface(
        color = MaterialTheme.colorScheme.surface,
        shape = RoundedCornerShape(14.dp),
        tonalElevation = 1.dp,
        modifier = Modifier.fillMaxWidth(),
    ) {
        Column(modifier = Modifier.padding(12.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Icon(
                    imageVector = if (entry.success) Icons.Default.CheckCircle else Icons.Default.ErrorOutline,
                    contentDescription = null,
                    tint = if (entry.success) SuccessGreen else ErrorRed,
                    modifier = Modifier.size(16.dp),
                )
                Spacer(modifier = Modifier.width(6.dp))
                Text(
                    text = "$timeStr • $targetLabel • ${entry.cityName}",
                    style = MaterialTheme.typography.labelSmall,
                    fontWeight = FontWeight.SemiBold,
                    modifier = Modifier.weight(1f),
                )
                val statusLabel = if (entry.httpStatus > 0) "HTTP ${entry.httpStatus}" else "Сбой"
                Text(
                    text = statusLabel,
                    style = MaterialTheme.typography.labelSmall,
                    color = if (entry.success) SuccessGreen else ErrorRed,
                )
            }
            Spacer(modifier = Modifier.height(4.dp))
            Text(
                text = "Источник: ${entry.source}",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            if (!entry.errorMessage.isNullOrBlank()) {
                HorizontalDivider(modifier = Modifier.padding(vertical = 4.dp), thickness = 0.5.dp)
                Text(
                    text = entry.errorMessage,
                    style = MaterialTheme.typography.bodyMedium,
                    color = ErrorRed,
                )
            }
        }
    }
}

private fun requestIgnoreBatteryOptimizations(context: Context) {
    val direct = Intent(Settings.ACTION_REQUEST_IGNORE_BATTERY_OPTIMIZATIONS).apply {
        data = Uri.parse("package:${context.packageName}")
        flags = Intent.FLAG_ACTIVITY_NEW_TASK
    }
    try {
        context.startActivity(direct)
    } catch (_: Throwable) {
        val listIntent = Intent(Settings.ACTION_IGNORE_BATTERY_OPTIMIZATION_SETTINGS).apply {
            flags = Intent.FLAG_ACTIVITY_NEW_TASK
        }
        runCatching { context.startActivity(listIntent) }.onFailure {
            openAppDetailsSettings(context)
        }
    }
}

private fun openXiaomiAutoStartSettings(context: Context) {
    val candidates = listOf(
        Intent("miui.intent.action.OP_AUTO_START").apply {
            addCategory(Intent.CATEGORY_DEFAULT)
            flags = Intent.FLAG_ACTIVITY_NEW_TASK
        },
        Intent().apply {
            component = ComponentName(
                "com.miui.securitycenter",
                "com.miui.permcenter.autostart.AutoStartManagementActivity",
            )
            flags = Intent.FLAG_ACTIVITY_NEW_TASK
        },
        Intent().apply {
            component = ComponentName(
                "com.miui.securitycenter",
                "com.miui.powercenter.PowerSettings",
            )
            flags = Intent.FLAG_ACTIVITY_NEW_TASK
        },
    )

    for (intent in candidates) {
        try {
            context.startActivity(intent)
            return
        } catch (_: Throwable) {
            // Try next HyperOS/MIUI intent or fallback
        }
    }
    openAppDetailsSettings(context)
}

private fun openAppDetailsSettings(context: Context) {
    val fallback = Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS).apply {
        data = Uri.fromParts("package", context.packageName, null)
        flags = Intent.FLAG_ACTIVITY_NEW_TASK
    }
    runCatching { context.startActivity(fallback) }
}

@Composable
private fun AlertToggleRow(
    title: String,
    checked: Boolean,
    testTag: String,
    onCheckedChange: (Boolean) -> Unit,
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .defaultMinSize(minHeight = 48.dp)
            .clickable { onCheckedChange(!checked) }
            .padding(vertical = 2.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(
            text = title,
            style = MaterialTheme.typography.bodyLarge,
            modifier = Modifier.weight(1f),
        )
        Switch(
            checked = checked,
            onCheckedChange = onCheckedChange,
            modifier = Modifier.testTag(testTag),
        )
    }
}

private fun checkNotificationPermission(context: Context): Boolean {
    return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
        ContextCompat.checkSelfPermission(
            context,
            Manifest.permission.POST_NOTIFICATIONS,
        ) == PackageManager.PERMISSION_GRANTED
    } else {
        true
    }
}
