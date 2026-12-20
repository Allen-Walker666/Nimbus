package com.example.ui.main

import android.Manifest
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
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
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.BatterySaver
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.CloudOff
import androidx.compose.material.icons.filled.Compress
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.KeyboardArrowDown
import androidx.compose.material.icons.filled.LocationOn
import androidx.compose.material.icons.filled.MyLocation
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.SystemUpdate
import androidx.compose.material.icons.filled.Thermostat
import androidx.compose.material.icons.filled.WaterDrop
import androidx.compose.material.icons.filled.Air
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.compose.AsyncImage
import com.example.BuildConfig
import com.example.model.BackgroundPreset
import com.example.model.WeatherCondition
import com.example.model.WeatherForecast
import com.example.model.WeatherFormatter
import com.example.model.WeatherIconPack
import com.example.ui.components.WeatherAnimationOverlay
import com.example.ui.components.WeatherIconView
import com.example.widget.WidgetAppearanceResolver
import com.nimbus.weather.updater.DownloadState
import com.nimbus.weather.updater.UpdateManager
import java.io.File
import java.time.Instant
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.util.Locale

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun WeatherHomeScreen(
    state: MainUiState,
    onRefresh: () -> Unit,
    onSearchQueryChange: (String) -> Unit,
    onSelectCity: (com.example.model.CityLocation) -> Unit,
    onRemoveFavorite: (com.example.model.CityLocation) -> Unit,
    onDetectLocation: () -> Unit,
    onOpenHyperOsDiagnostics: () -> Unit,
    onCheckUpdates: () -> Unit,
    onStartUpdateDownload: () -> Unit,
    onInstallReadyApk: () -> Unit,
    onDismissUpdateDialog: () -> Unit,
    onClearUpdateStatusMessage: () -> Unit,
    modifier: Modifier = Modifier,
) {
    var showCitySheet by remember { mutableStateOf(false) }

    val locationPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestMultiplePermissions(),
    ) { grants ->
        if (grants.values.any { it }) {
            onDetectLocation()
        }
    }

    val currentCondition = state.forecast?.current?.condition ?: WeatherCondition.PARTLY_CLOUDY_DAY
    val appAppearance = state.appAppearance
    val bgColors = remember(appAppearance, currentCondition) {
        WidgetAppearanceResolver.resolveAppBackgroundColors(appAppearance, currentCondition)
    }
    val bgAlpha = (appAppearance.bgOpacityPercent.coerceIn(0, 100) / 100f)

    Box(
        modifier = modifier.fillMaxSize(),
        contentAlignment = Alignment.TopCenter,
    ) {
        // Selected app background layer (dynamic time-of-day, preset gradient, custom color, or 720px photo)
        when {
            appAppearance.backgroundPreset == BackgroundPreset.CUSTOM_IMAGE && appAppearance.customImagePath != null -> {
                val bgFile = remember(appAppearance.customImagePath) { File(appAppearance.customImagePath) }
                if (bgFile.exists()) {
                    AsyncImage(
                        model = bgFile,
                        contentDescription = null,
                        contentScale = ContentScale.Crop,
                        modifier = Modifier
                            .fillMaxSize()
                            .alpha(bgAlpha),
                    )
                } else {
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .background(bgColors.cardBaseColor),
                    )
                }
            }
            bgColors.isGradientBackground -> {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .alpha(bgAlpha)
                        .background(
                            Brush.linearGradient(
                                colors = listOf(
                                    Color(bgColors.gradientTopArgb),
                                    Color(bgColors.gradientBottomArgb),
                                )
                            )
                        )
                )
            }
            else -> {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .background(bgColors.cardBaseColor),
                )
            }
        }

        // Lightweight animated weather Canvas layer (toggleable in settings)
        WeatherAnimationOverlay(
            condition = currentCondition,
            enabled = appAppearance.enableAppWeatherAnimation,
            modifier = Modifier.fillMaxSize(),
        )

        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .widthIn(max = 680.dp),
            contentPadding = PaddingValues(horizontal = 16.dp, vertical = 12.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            // Top bar: City picker + Refresh
            item {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Surface(
                        onClick = { showCitySheet = true },
                        shape = RoundedCornerShape(50),
                        color = MaterialTheme.colorScheme.surface,
                        tonalElevation = 2.dp,
                        modifier = Modifier
                            .weight(1f)
                            .height(48.dp)
                            .testTag("home_city_picker_button"),
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxSize()
                                .padding(horizontal = 14.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Icon(
                                imageVector = Icons.Default.LocationOn,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.size(20.dp),
                            )
                            Spacer(modifier = Modifier.width(8.dp))
                            AnimatedContent(
                                targetState = state.activeCity.name,
                                transitionSpec = { fadeIn() togetherWith fadeOut() },
                                label = "city_name_transition",
                                modifier = Modifier.weight(1f),
                            ) { cityName ->
                                Text(
                                    text = cityName,
                                    style = MaterialTheme.typography.titleMedium,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                )
                            }
                            Icon(
                                imageVector = Icons.Default.KeyboardArrowDown,
                                contentDescription = "Выбрать город",
                            )
                        }
                    }

                    Spacer(modifier = Modifier.width(10.dp))

                    Surface(
                        onClick = onRefresh,
                        shape = CircleShape,
                        color = MaterialTheme.colorScheme.surface,
                        tonalElevation = 2.dp,
                        modifier = Modifier
                            .size(48.dp)
                            .testTag("home_refresh_button"),
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            if (state.isLoading) {
                                CircularProgressIndicator(
                                    modifier = Modifier.size(20.dp),
                                    strokeWidth = 2.2.dp,
                                )
                            } else {
                                Icon(
                                    imageVector = Icons.Default.Refresh,
                                    contentDescription = "Обновить погоду",
                                )
                            }
                        }
                    }
                }
            }

            // HyperOS / Xiaomi background survival button (prominent on main screen as required)
            item {
                Surface(
                    onClick = onOpenHyperOsDiagnostics,
                    shape = RoundedCornerShape(16.dp),
                    color = if (state.isBatteryOptimizationIgnored) {
                        MaterialTheme.colorScheme.surface
                    } else {
                        MaterialTheme.colorScheme.primaryContainer
                    },
                    tonalElevation = 2.dp,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("home_hyperos_setup_button"),
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 14.dp, vertical = 12.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Icon(
                            imageVector = Icons.Default.BatterySaver,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(22.dp),
                        )
                        Spacer(modifier = Modifier.width(12.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "Настройка работы в фоне (HyperOS / Xiaomi)",
                                style = MaterialTheme.typography.titleMedium.copy(fontSize = 14.sp),
                            )
                            Text(
                                text = if (state.isBatteryOptimizationIgnored) {
                                    "Оптимизация батареи отключена • Логи и диагностика"
                                } else {
                                    "Нажмите, чтобы виджеты не засыпали на HyperOS 4"
                                },
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                    }
                }
            }

            // Offline / Error banner
            state.errorMessage?.let { msg ->
                item {
                    Surface(
                        color = MaterialTheme.colorScheme.errorContainer,
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Row(
                            modifier = Modifier.padding(12.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Icon(
                                imageVector = Icons.Default.CloudOff,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.onErrorContainer,
                            )
                            Spacer(modifier = Modifier.width(10.dp))
                            Text(
                                text = msg,
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onErrorContainer,
                            )
                        }
                    }
                }
            }

            val forecast = state.forecast
            if (forecast == null) {
                item {
                    Card(
                        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                        shape = RoundedCornerShape(24.dp),
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(32.dp),
                            horizontalAlignment = Alignment.CenterHorizontally,
                        ) {
                            if (state.isLoading) {
                                CircularProgressIndicator()
                                Spacer(modifier = Modifier.height(12.dp))
                                Text("Загружаем прогноз для ${state.activeCity.name}…")
                            } else {
                                Text("Нет данных о погоде", style = MaterialTheme.typography.titleMedium)
                                Spacer(modifier = Modifier.height(10.dp))
                                Button(onClick = onRefresh) {
                                    Text("Повторить загрузку")
                                }
                            }
                        }
                    }
                }
            } else {
                // Hero Weather Card with smooth AnimatedContent transition
                item {
                    AnimatedContent(
                        targetState = Triple(
                            forecast.location.locationKey,
                            forecast.current.temperatureC,
                            forecast.current.condition,
                        ),
                        transitionSpec = { fadeIn() togetherWith fadeOut() },
                        label = "hero_weather_transition",
                    ) { _ ->
                        HeroWeatherCard(
                            forecast = forecast,
                            iconPack = appAppearance.iconPack,
                        )
                    }
                }

                // Hourly forecast
                if (forecast.hourly.isNotEmpty()) {
                    item {
                        Text(
                            text = "Почасовой прогноз",
                            style = MaterialTheme.typography.titleMedium,
                        )
                        Spacer(modifier = Modifier.height(8.dp))
                        LazyRow(
                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                        ) {
                            items(forecast.hourly.take(16)) { slot ->
                                Card(
                                    colors = CardDefaults.cardColors(
                                        containerColor = MaterialTheme.colorScheme.surface,
                                    ),
                                    shape = RoundedCornerShape(18.dp),
                                ) {
                                    Column(
                                        modifier = Modifier.padding(horizontal = 14.dp, vertical = 12.dp),
                                        horizontalAlignment = Alignment.CenterHorizontally,
                                    ) {
                                        Text(
                                            text = slot.hourLabel,
                                            style = MaterialTheme.typography.labelMedium,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        )
                                        Spacer(modifier = Modifier.height(6.dp))
                                        WeatherIconView(
                                            condition = slot.condition,
                                            iconPack = appAppearance.iconPack,
                                            contentDescription = slot.condition.titleRu,
                                            modifier = Modifier.size(30.dp),
                                        )
                                        Spacer(modifier = Modifier.height(6.dp))
                                        Text(
                                            text = WeatherFormatter.formatSignedTemp(slot.temperatureC),
                                            style = MaterialTheme.typography.titleMedium,
                                        )
                                        if (slot.precipitationProbability > 0) {
                                            Spacer(modifier = Modifier.height(2.dp))
                                            Text(
                                                text = "${slot.precipitationProbability}%",
                                                style = MaterialTheme.typography.labelSmall,
                                                color = MaterialTheme.colorScheme.primary,
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }
                }

                // Metrics grid (2x2)
                item {
                    val cur = forecast.current
                    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                        ) {
                            MetricTile(
                                icon = Icons.Default.Thermostat,
                                label = "Ощущается",
                                value = WeatherFormatter.formatSignedTemp(cur.feelsLikeC),
                                modifier = Modifier.weight(1f),
                            )
                            MetricTile(
                                icon = Icons.Default.Air,
                                label = "Ветер",
                                value = "${cur.windSpeedMs} м/с, ${cur.windDirectionRu}",
                                modifier = Modifier.weight(1f),
                            )
                        }
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                        ) {
                            MetricTile(
                                icon = Icons.Default.WaterDrop,
                                label = "Влажность",
                                value = "${cur.humidityPercent}%",
                                modifier = Modifier.weight(1f),
                            )
                            MetricTile(
                                icon = Icons.Default.Compress,
                                label = "Давление",
                                value = "${cur.pressureMmHg} мм рт. ст.",
                                modifier = Modifier.weight(1f),
                            )
                        }
                    }
                }

                // 7-day forecast
                if (forecast.daily.isNotEmpty()) {
                    item {
                        Text(
                            text = "Прогноз на 7 дней",
                            style = MaterialTheme.typography.titleMedium,
                        )
                        Spacer(modifier = Modifier.height(8.dp))
                        Card(
                            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                            shape = RoundedCornerShape(22.dp),
                        ) {
                            Column(modifier = Modifier.padding(vertical = 8.dp)) {
                                forecast.daily.forEachIndexed { idx, day ->
                                    Row(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .padding(horizontal = 16.dp, vertical = 10.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                    ) {
                                        Column(modifier = Modifier.width(84.dp)) {
                                            Text(
                                                text = day.dayOfWeekShort,
                                                style = MaterialTheme.typography.titleMedium.copy(fontSize = 14.sp),
                                            )
                                            Text(
                                                text = day.dateShort,
                                                style = MaterialTheme.typography.bodyMedium,
                                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                            )
                                        }
                                        WeatherIconView(
                                            condition = day.condition,
                                            iconPack = appAppearance.iconPack,
                                            contentDescription = day.condition.titleRu,
                                            modifier = Modifier.size(28.dp),
                                        )
                                        Spacer(modifier = Modifier.width(8.dp))
                                        Text(
                                            text = if (day.precipitationProbability > 0) "${day.precipitationProbability}%" else "",
                                            style = MaterialTheme.typography.labelSmall,
                                            color = MaterialTheme.colorScheme.primary,
                                            modifier = Modifier.width(38.dp),
                                        )
                                        Spacer(modifier = Modifier.weight(1f))
                                        Text(
                                            text = WeatherFormatter.formatSignedTemp(day.tempNightC),
                                            style = MaterialTheme.typography.bodyLarge,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        )
                                        Spacer(modifier = Modifier.width(12.dp))
                                        Text(
                                            text = WeatherFormatter.formatSignedTemp(day.tempDayC),
                                            style = MaterialTheme.typography.titleMedium,
                                        )
                                    }
                                    if (idx < forecast.daily.lastIndex) {
                                        HorizontalDivider(
                                            modifier = Modifier.padding(horizontal = 16.dp),
                                            thickness = 0.5.dp,
                                            color = MaterialTheme.colorScheme.outline.copy(alpha = 0.35f),
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }

            // App Version & GitHub Releases Auto-Updater Card
            item {
                Card(
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                    shape = RoundedCornerShape(18.dp),
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 14.dp, vertical = 12.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Icon(
                                imageVector = Icons.Default.SystemUpdate,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.size(22.dp),
                            )
                            Spacer(modifier = Modifier.width(10.dp))
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = "Nimbus v${BuildConfig.VERSION_NAME}",
                                    style = MaterialTheme.typography.titleMedium.copy(fontSize = 14.sp),
                                    modifier = Modifier.testTag("app_version_text"),
                                )
                                Text(
                                    text = state.updateStatusMessage ?: "Автообновление через GitHub Releases",
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            }
                        }
                        OutlinedButton(
                            onClick = {
                                onClearUpdateStatusMessage()
                                onCheckUpdates()
                            },
                            enabled = !state.isCheckingUpdate,
                            contentPadding = PaddingValues(horizontal = 14.dp, vertical = 10.dp),
                            modifier = Modifier
                                .fillMaxWidth()
                                .defaultMinSize(minHeight = 48.dp)
                                .testTag("check_updates_button"),
                        ) {
                            if (state.isCheckingUpdate) {
                                CircularProgressIndicator(
                                    modifier = Modifier.size(16.dp),
                                    strokeWidth = 2.dp,
                                )
                                Spacer(modifier = Modifier.width(8.dp))
                                Text(
                                    text = "Проверка обновлений…",
                                    maxLines = 2,
                                    softWrap = true,
                                    overflow = TextOverflow.Visible,
                                    textAlign = TextAlign.Center,
                                )
                            } else {
                                Text(
                                    text = "Проверить обновления",
                                    maxLines = 2,
                                    softWrap = true,
                                    overflow = TextOverflow.Visible,
                                    textAlign = TextAlign.Center,
                                )
                            }
                        }
                    }
                }
            }
        }
    }

    val available = state.availableUpdate
    if (state.showUpdateDialog && available != null) {
        val dlState = state.downloadState
        val isDownloading = dlState is DownloadState.Downloading
        val isReady = dlState is DownloadState.ReadyToInstall

        AlertDialog(
            onDismissRequest = {
                if (!isDownloading) onDismissUpdateDialog()
            },
            title = {
                Text("Доступно обновление v${available.latestVersion}")
            },
            text = {
                Column(
                    modifier = Modifier.fillMaxWidth(),
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    Text(
                        text = "Текущая версия: v${BuildConfig.VERSION_NAME}",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    val bullets = remember(available.release.body) {
                        UpdateManager.parseChangelogBullets(available.release.body).ifEmpty {
                            listOf("Улучшения стабильности виджетов и исправление ошибок")
                        }
                    }
                    Surface(
                        color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.55f),
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(190.dp),
                    ) {
                        Column(
                            modifier = Modifier
                                .verticalScroll(rememberScrollState())
                                .padding(horizontal = 14.dp, vertical = 12.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            bullets.forEach { bullet ->
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    verticalAlignment = Alignment.Top,
                                ) {
                                    Text(
                                        text = "•",
                                        style = MaterialTheme.typography.bodyLarge.copy(
                                            fontSize = 15.sp,
                                            fontWeight = FontWeight.Bold,
                                        ),
                                        color = MaterialTheme.colorScheme.primary,
                                        modifier = Modifier.padding(end = 8.dp),
                                    )
                                    Text(
                                        text = bullet,
                                        style = MaterialTheme.typography.bodyLarge.copy(
                                            fontSize = 15.sp,
                                            lineHeight = 20.sp,
                                        ),
                                        modifier = Modifier.weight(1f),
                                    )
                                }
                            }
                        }
                    }

                    when (dlState) {
                        is DownloadState.Downloading -> {
                            LinearProgressIndicator(
                                progress = { dlState.progressPercent / 100f },
                                modifier = Modifier.fillMaxWidth(),
                            )
                            Text(
                                text = String.format(
                                    Locale.US,
                                    "Скачивание: %d%% (%.1f / %.1f МБ)",
                                    dlState.progressPercent,
                                    dlState.downloadedMb,
                                    dlState.totalMb,
                                ),
                                style = MaterialTheme.typography.labelMedium,
                            )
                        }
                        is DownloadState.ReadyToInstall -> {
                            Text(
                                text = "Файл загружен и готов к установке.",
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.primary,
                            )
                        }
                        is DownloadState.Error -> {
                            Text(
                                text = dlState.message,
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.error,
                            )
                        }
                        DownloadState.Idle -> Unit
                    }
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        if (isReady) onInstallReadyApk() else onStartUpdateDownload()
                    },
                    enabled = !isDownloading,
                    modifier = Modifier.testTag("confirm_update_button"),
                ) {
                    Text(if (isReady) "Установить" else "Скачать и установить")
                }
            },
            dismissButton = {
                TextButton(
                    onClick = onDismissUpdateDialog,
                    enabled = !isDownloading,
                    modifier = Modifier.testTag("dismiss_update_button"),
                ) {
                    Text("Позже")
                }
            },
        )
    }

    if (showCitySheet) {
        val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
        ModalBottomSheet(
            onDismissRequest = { showCitySheet = false },
            sheetState = sheetState,
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp)
                    .padding(bottom = 24.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                Text("Выбор города", style = MaterialTheme.typography.titleLarge)

                OutlinedTextField(
                    value = state.searchQuery,
                    onValueChange = onSearchQueryChange,
                    label = { Text("Поиск города (на русском)") },
                    leadingIcon = { Icon(Icons.Default.Search, contentDescription = null) },
                    trailingIcon = {
                        if (state.isSearching) {
                            CircularProgressIndicator(modifier = Modifier.size(18.dp), strokeWidth = 2.dp)
                        } else if (state.searchQuery.isNotEmpty()) {
                            IconButton(onClick = { onSearchQueryChange("") }) {
                                Icon(Icons.Default.Close, contentDescription = "Очистить")
                            }
                        }
                    },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth(),
                )

                OutlinedButton(
                    onClick = {
                        locationPermissionLauncher.launch(
                            arrayOf(
                                Manifest.permission.ACCESS_COARSE_LOCATION,
                                Manifest.permission.ACCESS_FINE_LOCATION,
                            )
                        )
                        showCitySheet = false
                    },
                    contentPadding = PaddingValues(horizontal = 14.dp, vertical = 10.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .defaultMinSize(minHeight = 48.dp),
                ) {
                    Icon(Icons.Default.MyLocation, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(
                        text = "Определить по GPS / сети",
                        maxLines = 2,
                        softWrap = true,
                        overflow = TextOverflow.Visible,
                        textAlign = TextAlign.Center,
                    )
                }

                if (state.searchResults.isNotEmpty()) {
                    Text("Найденные города", style = MaterialTheme.typography.labelMedium)
                    state.searchResults.take(5).forEach { city ->
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(12.dp))
                                .clickable {
                                    onSelectCity(city)
                                    showCitySheet = false
                                }
                                .padding(horizontal = 10.dp, vertical = 10.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(city.name, fontWeight = FontWeight.SemiBold)
                                if (city.displaySubtitle.isNotBlank()) {
                                    Text(
                                        text = city.displaySubtitle,
                                        style = MaterialTheme.typography.bodyMedium,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    )
                                }
                            }
                        }
                    }
                } else {
                    Text("Избранные города", style = MaterialTheme.typography.labelMedium)
                    state.favoriteCities.forEach { city ->
                        val isSelected = city.locationKey == state.activeCity.locationKey
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(12.dp))
                                .background(
                                    if (isSelected) MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.55f)
                                    else Color.Transparent
                                )
                                .clickable {
                                    onSelectCity(city)
                                    showCitySheet = false
                                }
                                .padding(horizontal = 10.dp, vertical = 10.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = city.name,
                                    fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Medium,
                                )
                                if (city.displaySubtitle.isNotBlank()) {
                                    Text(
                                        text = city.displaySubtitle,
                                        style = MaterialTheme.typography.bodyMedium,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    )
                                }
                            }
                            if (state.favoriteCities.size > 1) {
                                IconButton(
                                    onClick = { onRemoveFavorite(city) },
                                    modifier = Modifier.size(36.dp),
                                ) {
                                    Icon(
                                        imageVector = Icons.Default.DeleteOutline,
                                        contentDescription = "Удалить",
                                        modifier = Modifier.size(18.dp),
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun HeroWeatherCard(
    forecast: WeatherForecast,
    iconPack: WeatherIconPack,
) {
    val cur = forecast.current
    val (topColor, bottomColor) = WidgetAppearanceResolver.dynamicWeatherGradientArgb(cur.condition)
    val timeText = Instant.ofEpochMilli(forecast.fetchedAtMillis)
        .atZone(ZoneId.systemDefault())
        .format(DateTimeFormatter.ofPattern("HH:mm", Locale.forLanguageTag("ru-RU")))

    Box(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(26.dp))
            .background(
                Brush.linearGradient(
                    colors = listOf(Color(topColor), Color(bottomColor)),
                )
            )
            .padding(20.dp),
    ) {
        Column(modifier = Modifier.fillMaxWidth()) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Surface(
                    color = Color.White.copy(alpha = 0.18f),
                    shape = RoundedCornerShape(50),
                ) {
                    Text(
                        text = if (forecast.isCached) {
                            "Кэш • $timeText"
                        } else {
                            "${forecast.sourceName} • $timeText"
                        },
                        color = Color.White,
                        style = MaterialTheme.typography.labelSmall,
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
                    )
                }
                Text(
                    text = "Днём ${WeatherFormatter.formatSignedTemp(cur.dayTempC)} / Ночью ${WeatherFormatter.formatSignedTemp(cur.nightTempC)}",
                    color = Color.White.copy(alpha = 0.9f),
                    style = MaterialTheme.typography.labelMedium,
                )
            }

            Spacer(modifier = Modifier.height(14.dp))

            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                Column {
                    Text(
                        text = WeatherFormatter.formatSignedTemp(cur.temperatureC),
                        color = Color.White,
                        style = MaterialTheme.typography.displayLarge,
                    )
                    Text(
                        text = cur.condition.titleRu,
                        color = Color.White,
                        style = MaterialTheme.typography.titleLarge,
                    )
                    Text(
                        text = "Ощущается как ${WeatherFormatter.formatSignedTemp(cur.feelsLikeC)}",
                        color = Color.White.copy(alpha = 0.85f),
                        style = MaterialTheme.typography.bodyMedium,
                    )
                }
                WeatherIconView(
                    condition = cur.condition,
                    iconPack = iconPack,
                    contentDescription = cur.condition.titleRu,
                    modifier = Modifier.size(88.dp),
                )
            }
        }
    }
}

@Composable
private fun MetricTile(
    icon: ImageVector,
    label: String,
    value: String,
    modifier: Modifier = Modifier,
) {
    Card(
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        shape = RoundedCornerShape(18.dp),
        modifier = modifier,
    ) {
        Row(
            modifier = Modifier.padding(14.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Box(
                modifier = Modifier
                    .size(38.dp)
                    .clip(CircleShape)
                    .background(MaterialTheme.colorScheme.primaryContainer),
                contentAlignment = Alignment.Center,
            ) {
                Icon(
                    imageVector = icon,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.size(20.dp),
                )
            }
            Spacer(modifier = Modifier.width(10.dp))
            Column {
                Text(
                    text = label,
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                Text(
                    text = value,
                    style = MaterialTheme.typography.titleMedium.copy(fontSize = 14.sp),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }
    }
}
