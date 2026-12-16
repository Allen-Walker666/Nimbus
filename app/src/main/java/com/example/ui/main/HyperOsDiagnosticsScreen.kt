package com.example.ui.main

import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.provider.Settings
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
import com.example.model.WidgetUpdateLogEntry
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
    modifier: Modifier = Modifier,
) {
    val context = LocalContext.current
    var apiKeyDraft by remember(state.yandexApiKey) { mutableStateOf(state.yandexApiKey) }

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
