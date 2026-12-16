package com.example.ui.config

import android.Manifest
import android.appwidget.AppWidgetManager
import android.content.Intent
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.Image
import androidx.compose.material.icons.filled.KeyboardArrowDown
import androidx.compose.material.icons.filled.KeyboardArrowUp
import androidx.compose.material.icons.filled.LocationOn
import androidx.compose.material.icons.filled.MyLocation
import androidx.compose.material.icons.filled.Palette
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Tune
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Slider
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Tab
import androidx.compose.material3.TabRow
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.example.appContainer
import com.example.model.WidgetBackgroundMode
import com.example.model.WidgetSizeType
import com.example.model.WidgetTextColorMode
import com.example.ui.components.WidgetLivePreview
import com.example.ui.theme.YasnoPogodaTheme
import kotlin.math.roundToInt

class WidgetConfigActivity : ComponentActivity() {

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()

        val appWidgetId = intent?.extras?.getInt(
            AppWidgetManager.EXTRA_APPWIDGET_ID,
            AppWidgetManager.INVALID_APPWIDGET_ID,
        ) ?: AppWidgetManager.INVALID_APPWIDGET_ID

        setResult(RESULT_CANCELED)

        if (appWidgetId == AppWidgetManager.INVALID_APPWIDGET_ID) {
            finish()
            return
        }

        setContent {
            YasnoPogodaTheme {
                val vm: WidgetConfigViewModel = viewModel(
                    factory = WidgetConfigViewModel.Factory(this, appContainer, appWidgetId)
                )
                WidgetConfigScreen(
                    viewModel = vm,
                    onCancel = { finish() },
                    onSaved = {
                        val resultValue = Intent().apply {
                            putExtra(AppWidgetManager.EXTRA_APPWIDGET_ID, appWidgetId)
                        }
                        setResult(RESULT_OK, resultValue)
                        finish()
                    },
                )
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun WidgetConfigScreen(
    viewModel: WidgetConfigViewModel,
    onCancel: () -> Unit,
    onSaved: () -> Unit,
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    var selectedTab by rememberSaveable { mutableIntStateOf(0) }
    var isPreviewExpanded by rememberSaveable { mutableStateOf(false) }
    val previewHeight by animateDpAsState(
        targetValue = if (isPreviewExpanded) 270.dp else 175.dp,
        label = "preview_height",
    )

    val locationPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestMultiplePermissions(),
    ) { grants ->
        val granted = grants.values.any { it }
        if (granted) {
            viewModel.detectCurrentLocation()
        }
    }

    val photoPickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia(),
    ) { uri ->
        if (uri != null) {
            viewModel.onPhotoPicked(uri)
        }
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = {
                    val label = if (state.config.sizeType == WidgetSizeType.SIZE_4X4) "4×4" else "4×2"
                    Text(
                        text = "Конструктор виджета $label",
                        style = MaterialTheme.typography.titleLarge,
                    )
                },
                navigationIcon = {
                    IconButton(
                        onClick = onCancel,
                        modifier = Modifier.testTag("config_back_button"),
                    ) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                            contentDescription = "Назад",
                        )
                    }
                },
                actions = {
                    IconButton(
                        onClick = { isPreviewExpanded = !isPreviewExpanded },
                        modifier = Modifier.testTag("config_toggle_preview_button"),
                    ) {
                        Icon(
                            imageVector = if (isPreviewExpanded) {
                                Icons.Default.KeyboardArrowUp
                            } else {
                                Icons.Default.KeyboardArrowDown
                            },
                            contentDescription = if (isPreviewExpanded) {
                                "Свернуть превью"
                            } else {
                                "Развернуть превью"
                            },
                        )
                    }
                    IconButton(
                        onClick = { viewModel.refreshForecastForLocation() },
                        modifier = Modifier.testTag("config_refresh_preview_button"),
                    ) {
                        if (state.isLoadingWeather) {
                            CircularProgressIndicator(
                                modifier = Modifier.size(20.dp),
                                strokeWidth = 2.dp,
                            )
                        } else {
                            Icon(
                                imageVector = Icons.Default.Refresh,
                                contentDescription = "Обновить прогноз",
                            )
                        }
                    }
                },
            )
        },
        bottomBar = {
            Surface(
                tonalElevation = 4.dp,
                shadowElevation = 6.dp,
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .navigationBarsPadding()
                        .padding(horizontal = 16.dp, vertical = 12.dp),
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    OutlinedButton(
                        onClick = onCancel,
                        contentPadding = PaddingValues(horizontal = 14.dp, vertical = 10.dp),
                        modifier = Modifier
                            .weight(0.4f)
                            .defaultMinSize(minHeight = 48.dp)
                            .testTag("config_cancel_button"),
                    ) {
                        Text(
                            text = "Отмена",
                            maxLines = 2,
                            softWrap = true,
                            overflow = TextOverflow.Visible,
                            textAlign = TextAlign.Center,
                        )
                    }
                    Button(
                        onClick = { viewModel.saveAndApply(onSaved) },
                        enabled = !state.isSaving,
                        contentPadding = PaddingValues(horizontal = 14.dp, vertical = 10.dp),
                        modifier = Modifier
                            .weight(0.6f)
                            .defaultMinSize(minHeight = 48.dp)
                            .testTag("config_apply_button"),
                    ) {
                        if (state.isSaving) {
                            CircularProgressIndicator(
                                modifier = Modifier.size(18.dp),
                                strokeWidth = 2.dp,
                                color = MaterialTheme.colorScheme.onPrimary,
                            )
                            Spacer(modifier = Modifier.width(8.dp))
                        } else {
                            Icon(
                                imageVector = Icons.Default.Check,
                                contentDescription = null,
                                modifier = Modifier.size(18.dp),
                            )
                            Spacer(modifier = Modifier.width(8.dp))
                        }
                        Text(
                            text = "Применить",
                            maxLines = 2,
                            softWrap = true,
                            overflow = TextOverflow.Visible,
                            textAlign = TextAlign.Center,
                        )
                    }
                }
            }
        },
        contentWindowInsets = WindowInsets(0, 0, 0, 0),
    ) { innerPadding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
                .widthIn(max = 680.dp),
        ) {
            // Collapsible live interactive preview (175.dp default, 270.dp expanded)
            WidgetLivePreview(
                config = state.config,
                forecast = state.forecast,
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 6.dp)
                    .height(previewHeight),
            )

            state.statusMessage?.let { msg ->
                Surface(
                    color = MaterialTheme.colorScheme.secondaryContainer,
                    shape = RoundedCornerShape(10.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 4.dp),
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text(
                            text = msg,
                            style = MaterialTheme.typography.bodyMedium,
                            modifier = Modifier.weight(1f),
                        )
                        IconButton(
                            onClick = { viewModel.clearMessage() },
                            modifier = Modifier.size(28.dp),
                        ) {
                            Icon(Icons.Default.Close, contentDescription = "Закрыть", modifier = Modifier.size(16.dp))
                        }
                    }
                }
            }

            Column(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth(),
            ) {
                TabRow(
                    selectedTabIndex = selectedTab,
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Tab(
                        selected = selectedTab == 0,
                        onClick = { selectedTab = 0 },
                        text = { Text("Локация", maxLines = 1) },
                        icon = { Icon(Icons.Default.LocationOn, contentDescription = null, modifier = Modifier.size(18.dp)) },
                        modifier = Modifier.testTag("tab_location"),
                    )
                    Tab(
                        selected = selectedTab == 1,
                        onClick = { selectedTab = 1 },
                        text = { Text("Элементы", maxLines = 1) },
                        icon = { Icon(Icons.Default.Tune, contentDescription = null, modifier = Modifier.size(18.dp)) },
                        modifier = Modifier.testTag("tab_elements"),
                    )
                    Tab(
                        selected = selectedTab == 2,
                        onClick = { selectedTab = 2 },
                        text = { Text("Внешний вид", maxLines = 1) },
                        icon = { Icon(Icons.Default.Palette, contentDescription = null, modifier = Modifier.size(18.dp)) },
                        modifier = Modifier.testTag("tab_appearance"),
                    )
                }

                Box(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxWidth(),
                ) {
                    when (selectedTab) {
                        0 -> LocationAndSourceTab(
                            state = state,
                            onSearchQueryChange = viewModel::updateSearchQuery,
                            onSelectCity = viewModel::selectLocation,
                            onRemoveFavorite = viewModel::removeFavorite,
                            onDetectLocation = {
                                locationPermissionLauncher.launch(
                                    arrayOf(
                                        Manifest.permission.ACCESS_COARSE_LOCATION,
                                        Manifest.permission.ACCESS_FINE_LOCATION,
                                    )
                                )
                            },
                            onIntervalSelect = { minutes ->
                                viewModel.updateConfig { it.copy(refreshIntervalMinutes = minutes) }
                            },
                        )

                        1 -> VisibilityElementsTab(
                            state = state,
                            onUpdateConfig = viewModel::updateConfig,
                        )

                        2 -> AppearanceTab(
                            state = state,
                            onUpdateConfig = viewModel::updateConfig,
                            onPickPhoto = {
                                photoPickerLauncher.launch(
                                    PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
                                )
                            },
                        )
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun LocationAndSourceTab(
    state: WidgetConfigUiState,
    onSearchQueryChange: (String) -> Unit,
    onSelectCity: (com.example.model.CityLocation) -> Unit,
    onRemoveFavorite: (com.example.model.CityLocation) -> Unit,
    onDetectLocation: () -> Unit,
    onIntervalSelect: (Int) -> Unit,
) {
    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(start = 16.dp, top = 16.dp, end = 16.dp, bottom = 24.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        item {
            Card(
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                shape = RoundedCornerShape(16.dp),
            ) {
                Column(modifier = Modifier.padding(14.dp)) {
                    Text(
                        text = "Выбранный город: ${state.config.location.name}",
                        style = MaterialTheme.typography.titleMedium,
                    )
                    if (state.config.location.displaySubtitle.isNotBlank()) {
                        Text(
                            text = state.config.location.displaySubtitle,
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                    Spacer(modifier = Modifier.height(10.dp))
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
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("city_search_input"),
                    )
                    Spacer(modifier = Modifier.height(8.dp))
                    OutlinedButton(
                        onClick = onDetectLocation,
                        enabled = !state.isDetectingLocation,
                        contentPadding = PaddingValues(horizontal = 14.dp, vertical = 10.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .defaultMinSize(minHeight = 48.dp)
                            .testTag("gps_detect_button"),
                    ) {
                        if (state.isDetectingLocation) {
                            CircularProgressIndicator(modifier = Modifier.size(18.dp), strokeWidth = 2.dp)
                        } else {
                            Icon(Icons.Default.MyLocation, contentDescription = null, modifier = Modifier.size(18.dp))
                        }
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(
                            text = "Автоопределение по GPS / сети",
                            maxLines = 2,
                            softWrap = true,
                            overflow = TextOverflow.Visible,
                            textAlign = TextAlign.Center,
                        )
                    }
                }
            }
        }

        if (state.searchResults.isNotEmpty()) {
            item {
                Text("Результаты поиска", style = MaterialTheme.typography.titleMedium)
                Spacer(modifier = Modifier.height(6.dp))
                Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)) {
                    Column {
                        state.searchResults.forEachIndexed { idx, city ->
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clickable { onSelectCity(city) }
                                    .padding(horizontal = 14.dp, vertical = 12.dp),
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
                            if (idx < state.searchResults.lastIndex) {
                                HorizontalDivider(thickness = 0.5.dp)
                            }
                        }
                    }
                }
            }
        }

        item {
            Text("Избранные города", style = MaterialTheme.typography.titleMedium)
            Spacer(modifier = Modifier.height(6.dp))
            Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)) {
                Column {
                    state.favoriteCities.forEachIndexed { idx, city ->
                        val isSelected = city.locationKey == state.config.location.locationKey
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable { onSelectCity(city) }
                                .padding(horizontal = 14.dp, vertical = 10.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Icon(
                                imageVector = Icons.Default.LocationOn,
                                contentDescription = null,
                                tint = if (isSelected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.size(20.dp),
                            )
                            Spacer(modifier = Modifier.width(10.dp))
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = city.name,
                                    fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Medium,
                                    color = if (isSelected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurface,
                                )
                                if (city.displaySubtitle.isNotBlank()) {
                                    Text(
                                        text = city.displaySubtitle,
                                        style = MaterialTheme.typography.bodyMedium,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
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
                                        contentDescription = "Удалить из избранного",
                                        modifier = Modifier.size(18.dp),
                                    )
                                }
                            }
                        }
                        if (idx < state.favoriteCities.lastIndex) {
                            HorizontalDivider(thickness = 0.5.dp)
                        }
                    }
                }
            }
        }

        item {
            Text("Интервал автообновления", style = MaterialTheme.typography.titleMedium)
            Spacer(modifier = Modifier.height(8.dp))
            val intervals = listOf(
                15 to "15 мин",
                30 to "30 мин",
                60 to "1 час",
                120 to "2 часа",
                0 to "Только вручную",
            )
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                intervals.forEach { (mins, label) ->
                    FilterChip(
                        selected = state.config.refreshIntervalMinutes == mins,
                        onClick = { onIntervalSelect(mins) },
                        label = { Text(label) },
                    )
                }
            }
            Spacer(modifier = Modifier.height(6.dp))
            Text(
                text = if (state.hasYandexKey) {
                    "Источник: Яндекс.Погода API (резерв: Open-Meteo)"
                } else {
                    "Источник: Open-Meteo (ключ Яндекс.Погоды можно задать в настройках приложения)"
                },
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
}

@Composable
private fun VisibilityElementsTab(
    state: WidgetConfigUiState,
    onUpdateConfig: ((com.example.model.WidgetConfig) -> com.example.model.WidgetConfig) -> Unit,
) {
    val cfg = state.config
    val is4x4 = cfg.sizeType == WidgetSizeType.SIZE_4X4

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(start = 16.dp, top = 16.dp, end = 16.dp, bottom = 24.dp),
        verticalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        item {
            ToggleSettingRow("Город и время обновления", cfg.showCityAndTime) { checked ->
                onUpdateConfig { it.copy(showCityAndTime = checked) }
            }
            ToggleSettingRow("Кнопка ручного обновления", cfg.showRefreshButton) { checked ->
                onUpdateConfig { it.copy(showRefreshButton = checked) }
            }
            ToggleSettingRow("Кнопка настроек (шестерёнка)", cfg.showSettingsButton) { checked ->
                onUpdateConfig { it.copy(showSettingsButton = checked) }
            }
            if (is4x4) {
                ToggleSettingRow("Крупные часы и дата (4×4)", cfg.showClockAndDate) { checked ->
                    onUpdateConfig { it.copy(showClockAndDate = checked) }
                }
            }
            ToggleSettingRow("Температура днём / ночью", cfg.showDayNightTemp) { checked ->
                onUpdateConfig { it.copy(showDayNightTemp = checked) }
            }
            ToggleSettingRow("«Ощущается как»", cfg.showFeelsLike) { checked ->
                onUpdateConfig { it.copy(showFeelsLike = checked) }
            }
            ToggleSettingRow("Ветер (скорость и направление)", cfg.showWind) { checked ->
                onUpdateConfig { it.copy(showWind = checked) }
            }
            ToggleSettingRow("Влажность в %", cfg.showHumidity) { checked ->
                onUpdateConfig { it.copy(showHumidity = checked) }
            }
            ToggleSettingRow("Давление в мм рт. ст.", cfg.showPressure) { checked ->
                onUpdateConfig { it.copy(showPressure = checked) }
            }
            ToggleSettingRow("Почасовой прогноз", cfg.showHourlyForecast) { checked ->
                onUpdateConfig { it.copy(showHourlyForecast = checked) }
            }
            if (cfg.showHourlyForecast) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(start = 16.dp, bottom = 6.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text("Слотов:", style = MaterialTheme.typography.bodyMedium)
                    listOf(5, 6).forEach { count ->
                        FilterChip(
                            selected = cfg.hourlyCount == count,
                            onClick = { onUpdateConfig { it.copy(hourlyCount = count) } },
                            label = { Text("$count часов") },
                        )
                    }
                }
            }
            if (is4x4) {
                ToggleSettingRow("Недельный прогноз (4×4)", cfg.showWeeklyForecast) { checked ->
                    onUpdateConfig { it.copy(showWeeklyForecast = checked) }
                }
                if (cfg.showWeeklyForecast) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(start = 16.dp, bottom = 6.dp),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text("Дней:", style = MaterialTheme.typography.bodyMedium)
                        listOf(5, 7).forEach { count ->
                            FilterChip(
                                selected = cfg.weeklyCount == count,
                                onClick = { onUpdateConfig { it.copy(weeklyCount = count) } },
                                label = { Text("$count дней") },
                            )
                        }
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun AppearanceTab(
    state: WidgetConfigUiState,
    onUpdateConfig: ((com.example.model.WidgetConfig) -> com.example.model.WidgetConfig) -> Unit,
    onPickPhoto: () -> Unit,
) {
    val cfg = state.config
    val colorSwatches = listOf(
        0xFF1C1C1EL, 0xFF0F172AL, 0xFF1E3A5FL, 0xFF065F46L,
        0xFF4C1D95L, 0xFF881337L, 0xFF78350FL, 0xFF334155L,
        0xFFF5F5F7L, 0xFFE0F2FEL, 0xFFFEF3C7L, 0xFFFFFFFFL,
    )
    val textSwatches = listOf(
        0xFFFFFFFFL, 0xFFE2E8F0L, 0xFFFEF08AL, 0xFFBAE6FDL,
        0xFF141416L, 0xFF1E3A8AL, 0xFFB91C1CL, 0xFF047857L,
    )

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(start = 16.dp, top = 16.dp, end = 16.dp, bottom = 24.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        item {
            Text("Режим фона", style = MaterialTheme.typography.titleMedium)
            Spacer(modifier = Modifier.height(6.dp))
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                WidgetBackgroundMode.entries.forEach { mode ->
                    FilterChip(
                        selected = cfg.backgroundMode == mode,
                        onClick = {
                            if (mode == WidgetBackgroundMode.IMAGE && cfg.customImagePath == null) {
                                onPickPhoto()
                            } else {
                                onUpdateConfig { it.copy(backgroundMode = mode) }
                            }
                        },
                        label = { Text(mode.labelRu) },
                    )
                }
            }

            if (cfg.backgroundMode == WidgetBackgroundMode.CUSTOM_COLOR) {
                Spacer(modifier = Modifier.height(10.dp))
                Text("Палитра фона", style = MaterialTheme.typography.bodyMedium)
                Spacer(modifier = Modifier.height(6.dp))
                Row(
                    modifier = Modifier.horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    colorSwatches.forEach { argb ->
                        val selected = cfg.customBgColorArgb == argb
                        Box(
                            modifier = Modifier
                                .size(38.dp)
                                .clip(CircleShape)
                                .background(Color(argb))
                                .border(
                                    width = if (selected) 3.dp else 1.dp,
                                    color = if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outline,
                                    shape = CircleShape,
                                )
                                .clickable { onUpdateConfig { it.copy(customBgColorArgb = argb) } },
                        )
                    }
                }
            }

            if (cfg.backgroundMode == WidgetBackgroundMode.IMAGE) {
                Spacer(modifier = Modifier.height(10.dp))
                OutlinedButton(
                    onClick = onPickPhoto,
                    contentPadding = PaddingValues(horizontal = 14.dp, vertical = 10.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .defaultMinSize(minHeight = 48.dp)
                        .testTag("pick_gallery_photo_button"),
                ) {
                    Icon(Icons.Default.Image, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(
                        text = if (cfg.customImagePath != null) "Заменить картинку из галереи" else "Выбрать картинку из галереи",
                        maxLines = 2,
                        softWrap = true,
                        overflow = TextOverflow.Visible,
                        textAlign = TextAlign.Center,
                    )
                }
            }
        }

        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                Text("Прозрачность фона", style = MaterialTheme.typography.titleMedium)
                Text(
                    text = "${cfg.bgOpacityPercent}%",
                    style = MaterialTheme.typography.titleMedium,
                    color = MaterialTheme.colorScheme.primary,
                )
            }
            Slider(
                value = cfg.bgOpacityPercent.toFloat(),
                onValueChange = { v -> onUpdateConfig { it.copy(bgOpacityPercent = v.roundToInt()) } },
                valueRange = 0f..100f,
                modifier = Modifier.testTag("bg_opacity_slider"),
            )
        }

        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                Text("Скругление углов", style = MaterialTheme.typography.titleMedium)
                Text(
                    text = "${cfg.cornerRadiusDp} dp",
                    style = MaterialTheme.typography.titleMedium,
                    color = MaterialTheme.colorScheme.primary,
                )
            }
            Slider(
                value = cfg.cornerRadiusDp.toFloat(),
                onValueChange = { v -> onUpdateConfig { it.copy(cornerRadiusDp = v.roundToInt()) } },
                valueRange = 0f..28f,
                modifier = Modifier.testTag("corner_radius_slider"),
            )
        }

        item {
            Text("Цвет текста и иконок", style = MaterialTheme.typography.titleMedium)
            Spacer(modifier = Modifier.height(6.dp))
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                WidgetTextColorMode.entries.forEach { mode ->
                    FilterChip(
                        selected = cfg.textColorMode == mode,
                        onClick = { onUpdateConfig { it.copy(textColorMode = mode) } },
                        label = { Text(mode.labelRu) },
                    )
                }
            }

            if (cfg.textColorMode == WidgetTextColorMode.CUSTOM) {
                Spacer(modifier = Modifier.height(10.dp))
                Row(
                    modifier = Modifier.horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    textSwatches.forEach { argb ->
                        val selected = cfg.customTextColorArgb == argb
                        Box(
                            modifier = Modifier
                                .size(36.dp)
                                .clip(CircleShape)
                                .background(Color(argb))
                                .border(
                                    width = if (selected) 3.dp else 1.dp,
                                    color = if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outline,
                                    shape = CircleShape,
                                )
                                .clickable { onUpdateConfig { it.copy(customTextColorArgb = argb) } },
                        )
                    }
                }
            }
        }

        item {
            Text("Масштаб шрифта", style = MaterialTheme.typography.titleMedium)
            Spacer(modifier = Modifier.height(6.dp))
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                listOf(90, 100, 115, 130).forEach { pct ->
                    FilterChip(
                        selected = cfg.fontScalePercent == pct,
                        onClick = { onUpdateConfig { it.copy(fontScalePercent = pct) } },
                        label = { Text("$pct%") },
                    )
                }
            }
        }
    }
}

@Composable
private fun ToggleSettingRow(
    title: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit,
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable { onCheckedChange(!checked) }
            .padding(vertical = 6.dp),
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
        )
    }
}
