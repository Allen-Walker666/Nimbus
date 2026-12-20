package com.example

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Tune
import androidx.compose.material.icons.filled.WbSunny
import androidx.compose.material.icons.filled.Widgets
import androidx.compose.material3.Icon
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.example.ui.main.HyperOsDiagnosticsScreen
import com.example.ui.main.MainViewModel
import com.example.ui.main.WeatherHomeScreen
import com.example.ui.main.WidgetsTabScreen
import com.example.ui.theme.YasnoPogodaTheme

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            YasnoPogodaTheme {
                val vm: MainViewModel = viewModel(
                    factory = MainViewModel.Factory(this, appContainer)
                )
                MainAppShell(viewModel = vm)
            }
        }
    }
}

@Composable
private fun MainAppShell(viewModel: MainViewModel) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    var selectedTab by rememberSaveable { mutableIntStateOf(0) }

    if (selectedTab != 0) {
        BackHandler {
            selectedTab = 0
        }
    }

    Scaffold(
        modifier = Modifier.fillMaxSize(),
        bottomBar = {
            NavigationBar {
                NavigationBarItem(
                    selected = selectedTab == 0,
                    onClick = { selectedTab = 0 },
                    icon = { Icon(Icons.Default.WbSunny, contentDescription = "Погода") },
                    label = { Text("Погода") },
                    modifier = Modifier.testTag("nav_weather"),
                )
                NavigationBarItem(
                    selected = selectedTab == 1,
                    onClick = {
                        selectedTab = 1
                        viewModel.refreshDiagnosticsStatus()
                    },
                    icon = { Icon(Icons.Default.Widgets, contentDescription = "Виджеты") },
                    label = { Text("Виджеты") },
                    modifier = Modifier.testTag("nav_widgets"),
                )
                NavigationBarItem(
                    selected = selectedTab == 2,
                    onClick = {
                        selectedTab = 2
                        viewModel.refreshDiagnosticsStatus()
                    },
                    icon = { Icon(Icons.Default.Tune, contentDescription = "HyperOS 4") },
                    label = { Text("HyperOS 4") },
                    modifier = Modifier.testTag("nav_diagnostics"),
                )
            }
        },
    ) { innerPadding ->
        when (selectedTab) {
            0 -> WeatherHomeScreen(
                state = state,
                onRefresh = { viewModel.loadWeatherForCity() },
                onSearchQueryChange = viewModel::updateSearchQuery,
                onSelectCity = viewModel::selectCity,
                onRemoveFavorite = viewModel::removeFavorite,
                onDetectLocation = viewModel::detectCurrentLocation,
                onOpenHyperOsDiagnostics = {
                    viewModel.refreshDiagnosticsStatus()
                    selectedTab = 2
                },
                onCheckUpdates = viewModel::checkForUpdatesNow,
                onStartUpdateDownload = viewModel::startUpdateDownload,
                onInstallReadyApk = viewModel::installReadyApk,
                onDismissUpdateDialog = viewModel::dismissUpdateDialog,
                onClearUpdateStatusMessage = viewModel::clearUpdateStatusMessage,
                modifier = Modifier.padding(innerPadding),
            )

            1 -> WidgetsTabScreen(
                state = state,
                onRefreshAllWidgets = viewModel::triggerRefreshAllWidgets,
                modifier = Modifier.padding(innerPadding),
            )

            2 -> HyperOsDiagnosticsScreen(
                state = state,
                onSaveYandexKey = viewModel::saveYandexApiKey,
                onTestYandexKey = viewModel::testYandexApiKey,
                onSetGlobalRefreshMinutes = viewModel::setGlobalRefreshMinutes,
                onRefreshAllWidgets = viewModel::triggerRefreshAllWidgets,
                onRefreshStatus = viewModel::refreshDiagnosticsStatus,
                onClearLogs = viewModel::clearLogs,
                onUpdateAlertSettings = viewModel::updateAlertSettings,
                onSendTestNotification = viewModel::sendTestAlertNotification,
                onUpdateAppAppearance = viewModel::updateAppAppearance,
                onPickAppBackgroundPhoto = viewModel::onAppBackgroundPhotoPicked,
                modifier = Modifier.padding(innerPadding),
            )
        }
    }
}
