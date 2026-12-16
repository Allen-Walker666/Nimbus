package com.example.ui.main

import android.appwidget.AppWidgetManager
import android.content.ComponentName
import android.content.Intent
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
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
import androidx.compose.material.icons.automirrored.filled.AddToHomeScreen
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.Widgets
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import com.example.model.WidgetConfig
import com.example.model.WidgetSizeType
import com.example.ui.components.WidgetLivePreview
import com.example.ui.config.WidgetConfigActivity
import com.example.widget.WeatherWidget4x2Receiver
import com.example.widget.WeatherWidget4x4Receiver

@Composable
fun WidgetsTabScreen(
    state: MainUiState,
    onRefreshAllWidgets: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val context = LocalContext.current
    val appWidgetManager = AppWidgetManager.getInstance(context)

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
            item {
                Card(
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                    shape = RoundedCornerShape(20.dp),
                ) {
                    Column(
                        modifier = Modifier.padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        Text(
                            text = "Добавить виджет на рабочий стол",
                            style = MaterialTheme.typography.titleMedium,
                        )
                        Text(
                            text = "Выберите размер 4×2 (погода + часы по часам) или 4×4 (крупные часы + недельный прогноз). Для каждого виджета сохраняются отдельные настройки.",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                        ) {
                            Button(
                                onClick = {
                                    if (appWidgetManager.isRequestPinAppWidgetSupported) {
                                        appWidgetManager.requestPinAppWidget(
                                            ComponentName(context, WeatherWidget4x2Receiver::class.java),
                                            null,
                                            null,
                                        )
                                    }
                                },
                                modifier = Modifier
                                    .weight(1f)
                                    .height(48.dp)
                                    .testTag("pin_widget_4x2_button"),
                            ) {
                                Icon(Icons.AutoMirrored.Filled.AddToHomeScreen, contentDescription = null, modifier = Modifier.size(18.dp))
                                Spacer(modifier = Modifier.width(6.dp))
                                Text("Виджет 4×2")
                            }
                            Button(
                                onClick = {
                                    if (appWidgetManager.isRequestPinAppWidgetSupported) {
                                        appWidgetManager.requestPinAppWidget(
                                            ComponentName(context, WeatherWidget4x4Receiver::class.java),
                                            null,
                                            null,
                                        )
                                    }
                                },
                                modifier = Modifier
                                    .weight(1f)
                                    .height(48.dp)
                                    .testTag("pin_widget_4x4_button"),
                            ) {
                                Icon(Icons.AutoMirrored.Filled.AddToHomeScreen, contentDescription = null, modifier = Modifier.size(18.dp))
                                Spacer(modifier = Modifier.width(6.dp))
                                Text("Виджет 4×4")
                            }
                        }
                    }
                }
            }

            if (state.activeWidgets.isEmpty()) {
                item {
                    Card(
                        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                        shape = RoundedCornerShape(20.dp),
                    ) {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(20.dp),
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(10.dp),
                        ) {
                            Icon(
                                imageVector = Icons.Default.Widgets,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.size(36.dp),
                            )
                            Text(
                                text = "На рабочем столе пока нет активных виджетов",
                                style = MaterialTheme.typography.titleMedium,
                            )
                            Text(
                                text = "Нажмите кнопку выше или добавьте «Ясно Погода» через меню виджетов HyperOS / Android.",
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                            Spacer(modifier = Modifier.height(4.dp))
                            WidgetLivePreview(
                                config = WidgetConfig(
                                    appWidgetId = -1,
                                    sizeType = WidgetSizeType.SIZE_4X2,
                                    location = state.activeCity,
                                ),
                                forecast = state.forecast,
                            )
                        }
                    }
                }
            } else {
                item {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text(
                            text = "Активные виджеты (${state.activeWidgets.size})",
                            style = MaterialTheme.typography.titleMedium,
                        )
                        OutlinedButton(onClick = onRefreshAllWidgets) {
                            Icon(Icons.Default.Refresh, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(modifier = Modifier.width(6.dp))
                            Text("Обновить все")
                        }
                    }
                }

                items(state.activeWidgets, key = { it.appWidgetId }) { item ->
                    Card(
                        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                        shape = RoundedCornerShape(20.dp),
                    ) {
                        Column(
                            modifier = Modifier.padding(14.dp),
                            verticalArrangement = Arrangement.spacedBy(10.dp),
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween,
                            ) {
                                Column {
                                    val sizeLabel = if (item.sizeType == WidgetSizeType.SIZE_4X4) "4×4" else "4×2"
                                    Text(
                                        text = "Виджет $sizeLabel • #${item.appWidgetId}",
                                        style = MaterialTheme.typography.titleMedium,
                                    )
                                    Text(
                                        text = "${item.config.location.name} • Фон: ${item.config.backgroundMode.labelRu}",
                                        style = MaterialTheme.typography.bodyMedium,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    )
                                }
                                Button(
                                    onClick = {
                                        val intent = Intent(context, WidgetConfigActivity::class.java).apply {
                                            putExtra(AppWidgetManager.EXTRA_APPWIDGET_ID, item.appWidgetId)
                                        }
                                        context.startActivity(intent)
                                    },
                                    modifier = Modifier.height(44.dp),
                                ) {
                                    Icon(Icons.Default.Settings, contentDescription = null, modifier = Modifier.size(16.dp))
                                    Spacer(modifier = Modifier.width(6.dp))
                                    Text("Настроить")
                                }
                            }

                            WidgetLivePreview(
                                config = item.config,
                                forecast = state.forecast,
                            )
                        }
                    }
                }
            }
        }
    }
}
