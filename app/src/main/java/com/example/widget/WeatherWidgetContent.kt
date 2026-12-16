package com.example.widget

import android.appwidget.AppWidgetManager
import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.util.TypedValue
import android.widget.RemoteViews
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.glance.ColorFilter
import androidx.glance.GlanceModifier
import androidx.glance.Image
import androidx.glance.ImageProvider
import androidx.glance.LocalContext
import androidx.glance.action.actionParametersOf
import androidx.glance.action.clickable
import androidx.glance.appwidget.AndroidRemoteViews
import androidx.glance.appwidget.action.actionRunCallback
import androidx.glance.appwidget.action.actionStartActivity
import androidx.glance.background
import androidx.glance.layout.Alignment
import androidx.glance.layout.Box
import androidx.glance.layout.Column
import androidx.glance.layout.ContentScale
import androidx.glance.layout.Row
import androidx.glance.layout.fillMaxSize
import androidx.glance.layout.fillMaxWidth
import androidx.glance.layout.height
import androidx.glance.layout.padding
import androidx.glance.layout.size
import androidx.glance.layout.width
import androidx.glance.text.FontWeight
import androidx.glance.text.Text
import androidx.glance.text.TextAlign
import androidx.glance.text.TextStyle
import androidx.glance.unit.ColorProvider
import com.example.MainActivity
import com.example.R
import com.example.model.DailyForecastItem
import com.example.model.HourlyForecastItem
import com.example.model.WeatherCondition
import com.example.model.WeatherForecast
import com.example.model.WeatherFormatter
import com.example.model.WidgetConfig
import com.example.ui.config.WidgetConfigActivity
import java.time.Instant
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.util.Locale

/**
 * Compact two-column Glance widget layout matching WidgetLivePreview and fitting
 * cleanly inside Xiaomi HyperOS 4 / Android 17 4x2 and 4x4 grids without bottom clipping.
 * Strictly avoids LocalSize checks, weight Spacers, and > 7 direct children per container.
 */
@Composable
fun WeatherWidgetRoot(
    config: WidgetConfig,
    forecast: WeatherForecast?,
    backgroundBitmap: Bitmap?,
    is4x4: Boolean,
) {
    val context = LocalContext.current
    val condition = forecast?.current?.condition ?: WeatherCondition.PARTLY_CLOUDY_DAY
    val colors = WidgetAppearanceResolver.resolveColors(config, condition)
    val scale = config.fontScalePercent.coerceIn(85, 115) / 100f

    val openMainIntent = Intent(context, MainActivity::class.java).apply {
        flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
    }

    // Root Box: 2 layers (1 = background Bitmap Image, 2 = main Column)
    Box(
        modifier = GlanceModifier
            .fillMaxSize()
            .clickable(actionStartActivity(openMainIntent)),
    ) {
        if (backgroundBitmap != null) {
            Image(
                provider = ImageProvider(backgroundBitmap),
                contentDescription = null,
                contentScale = ContentScale.FillBounds,
                modifier = GlanceModifier.fillMaxSize(),
            )
        }

        // Main Column: max 5 direct child blocks
        Column(
            modifier = GlanceModifier
                .fillMaxSize()
                .padding(horizontal = 10.dp, vertical = 8.dp),
        ) {
            // Block 1: HeaderRow
            HeaderRow(
                context = context,
                config = config,
                forecast = forecast,
                colors = colors,
                scale = scale,
            )

            // Block 2 (4x4 only, strictly gated by WidgetConfig flag): ClockColumn
            if (is4x4 && config.showClockAndDate) {
                ClockColumn(
                    context = context,
                    colors = colors,
                    scale = scale,
                )
            }

            // Block 3: Two-column CurrentWeatherRow (current weather | divider | metrics)
            CurrentWeatherRow(
                config = config,
                forecast = forecast,
                colors = colors,
                scale = scale,
            )

            // Block 4: HourlySection (5 or 6 slots, strictly gated by WidgetConfig flag)
            if (config.showHourlyForecast && forecast != null && forecast.hourly.isNotEmpty()) {
                HourlySection(
                    items = forecast.hourly.take(config.hourlyCount.coerceIn(5, 6)),
                    colors = colors,
                    scale = scale,
                )
            }

            // Block 5 (4x4 only, 5 or 7 rows, strictly gated by WidgetConfig flag): DailySection
            if (is4x4 && config.showWeeklyForecast && forecast != null && forecast.daily.isNotEmpty()) {
                DailySection(
                    items = forecast.daily.take(config.weeklyCount.coerceIn(5, 7)),
                    colors = colors,
                    scale = scale,
                )
            }
        }
    }
}

@Composable
private fun HeaderRow(
    context: Context,
    config: WidgetConfig,
    forecast: WeatherForecast?,
    colors: ResolvedWidgetColors,
    scale: Float,
) {
    val primaryProvider = ColorProvider(colors.primaryText)
    val secondaryProvider = ColorProvider(colors.secondaryText)

    val timeLabel = forecast?.let {
        val fmt = DateTimeFormatter.ofPattern("HH:mm", Locale.forLanguageTag("ru-RU"))
        Instant.ofEpochMilli(it.fetchedAtMillis).atZone(ZoneId.systemDefault()).format(fmt)
    } ?: "--:--"

    val headerText = if (config.showCityAndTime) {
        buildString {
            append(timeLabel)
            append(", ")
            append(config.location.name)
            if (forecast?.isCached == true) {
                append(" (кэш)")
            }
        }
    } else {
        ""
    }

    // HeaderRow: max 3 direct children (no weight Spacer)
    Row(
        modifier = GlanceModifier
            .fillMaxWidth()
            .padding(bottom = 2.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(
            text = headerText,
            style = TextStyle(
                color = secondaryProvider,
                fontSize = (10f * scale).sp,
                fontWeight = FontWeight.Medium,
            ),
            maxLines = 1,
            modifier = GlanceModifier.defaultWeight(),
        )

        if (config.showSettingsButton) {
            val configIntent = Intent(context, WidgetConfigActivity::class.java).apply {
                putExtra(AppWidgetManager.EXTRA_APPWIDGET_ID, config.appWidgetId)
                flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
            }
            Box(
                modifier = GlanceModifier
                    .padding(horizontal = 3.dp, vertical = 2.dp)
                    .clickable(actionStartActivity(configIntent)),
                contentAlignment = Alignment.Center,
            ) {
                Image(
                    provider = ImageProvider(R.drawable.ic_widget_settings),
                    contentDescription = context.getString(R.string.action_settings),
                    colorFilter = ColorFilter.tint(primaryProvider),
                    modifier = GlanceModifier.size(15.dp),
                )
            }
        }

        if (config.showRefreshButton) {
            Box(
                modifier = GlanceModifier
                    .padding(start = 3.dp, top = 2.dp, bottom = 2.dp)
                    .clickable(
                        actionRunCallback<RefreshWidgetAction>(
                            actionParametersOf(RefreshWidgetAction.KEY_WIDGET_ID to config.appWidgetId)
                        )
                    ),
                contentAlignment = Alignment.Center,
            ) {
                Image(
                    provider = ImageProvider(R.drawable.ic_widget_refresh),
                    contentDescription = context.getString(R.string.action_refresh),
                    colorFilter = ColorFilter.tint(primaryProvider),
                    modifier = GlanceModifier.size(15.dp),
                )
            }
        }
    }
}

@Composable
private fun ClockColumn(
    context: Context,
    colors: ResolvedWidgetColors,
    scale: Float,
) {
    val remoteViews = RemoteViews(context.packageName, R.layout.widget_clock_block).apply {
        setTextColor(R.id.widget_clock_time, colors.primaryText.toArgb())
        setTextColor(R.id.widget_clock_date, colors.secondaryText.toArgb())
        setTextViewTextSize(R.id.widget_clock_time, TypedValue.COMPLEX_UNIT_SP, 24f * scale)
        setTextViewTextSize(R.id.widget_clock_date, TypedValue.COMPLEX_UNIT_SP, 10f * scale)
    }
    Column(
        modifier = GlanceModifier
            .fillMaxWidth()
            .padding(vertical = 2.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        AndroidRemoteViews(
            remoteViews = remoteViews,
            modifier = GlanceModifier.fillMaxWidth(),
        )
    }
}

@Composable
private fun CurrentWeatherRow(
    config: WidgetConfig,
    forecast: WeatherForecast?,
    colors: ResolvedWidgetColors,
    scale: Float,
) {
    val primaryProvider = ColorProvider(colors.primaryText)
    val secondaryProvider = ColorProvider(colors.secondaryText)
    val dividerProvider = ColorProvider(colors.dividerColor)

    if (forecast == null) {
        Row(
            modifier = GlanceModifier
                .fillMaxWidth()
                .padding(vertical = 6.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Text(
                text = "Нажмите ↻ для загрузки (${config.location.name})",
                style = TextStyle(color = primaryProvider, fontSize = (11f * scale).sp),
                maxLines = 1,
            )
        }
        return
    }

    val cur = forecast.current
    val hasMetrics = config.showFeelsLike || config.showWind || config.showHumidity || config.showPressure

    // CurrentWeatherRow: max 3 direct children (Left Column, Divider Box, Right Column)
    Row(
        modifier = GlanceModifier
            .fillMaxWidth()
            .padding(vertical = 2.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        // Left Column: 2 direct children (icon+temp Row, optional day/night Text)
        Column(
            modifier = if (hasMetrics) {
                GlanceModifier.defaultWeight().padding(end = 4.dp)
            } else {
                GlanceModifier.fillMaxWidth()
            },
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Image(
                    provider = ImageProvider(cur.condition.iconRes),
                    contentDescription = cur.condition.titleRu,
                    modifier = GlanceModifier.size(26.dp),
                )
                Text(
                    text = WeatherFormatter.formatSignedTemp(cur.temperatureC),
                    style = TextStyle(
                        color = primaryProvider,
                        fontSize = (26f * scale).sp,
                        fontWeight = FontWeight.Bold,
                    ),
                    maxLines = 1,
                    modifier = GlanceModifier.padding(start = 5.dp),
                )
            }
            if (config.showDayNightTemp) {
                Text(
                    text = "Днём ${WeatherFormatter.formatSignedTemp(cur.dayTempC)} Ночью ${WeatherFormatter.formatSignedTemp(cur.nightTempC)}",
                    style = TextStyle(
                        color = secondaryProvider,
                        fontSize = (9f * scale).sp,
                        textAlign = TextAlign.Center,
                    ),
                    maxLines = 1,
                )
            }
        }

        if (hasMetrics) {
            Box(
                modifier = GlanceModifier
                    .width(1.dp)
                    .height(44.dp)
                    .background(dividerProvider),
            ) {}

            // Right Column: max 4 direct Text children
            Column(
                modifier = GlanceModifier
                    .defaultWeight()
                    .padding(start = 8.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                val metricSize = (9f * scale).sp
                if (config.showFeelsLike) {
                    Text(
                        text = "Ощущается как: ${WeatherFormatter.formatSignedTemp(cur.feelsLikeC)}",
                        style = TextStyle(color = primaryProvider, fontSize = metricSize),
                        maxLines = 1,
                    )
                }
                if (config.showWind) {
                    Text(
                        text = "Ветер: ${cur.windSpeedMs} м/с, ${cur.windDirectionRu}",
                        style = TextStyle(color = primaryProvider, fontSize = metricSize),
                        maxLines = 1,
                    )
                }
                if (config.showHumidity) {
                    Text(
                        text = "Влажность: ${cur.humidityPercent}%",
                        style = TextStyle(color = primaryProvider, fontSize = metricSize),
                        maxLines = 1,
                    )
                }
                if (config.showPressure) {
                    Text(
                        text = "Давление: ${cur.pressureMmHg} мм рт. ст.",
                        style = TextStyle(color = primaryProvider, fontSize = metricSize),
                        maxLines = 1,
                    )
                }
            }
        }
    }
}

@Composable
private fun HourlySection(
    items: List<HourlyForecastItem>,
    colors: ResolvedWidgetColors,
    scale: Float,
) {
    val primaryProvider = ColorProvider(colors.primaryText)
    val secondaryProvider = ColorProvider(colors.secondaryText)
    val dividerProvider = ColorProvider(colors.dividerColor)

    // HourlySection: 2 direct children (divider Box + HourlyRow)
    Column(
        modifier = GlanceModifier
            .fillMaxWidth()
            .padding(top = 4.dp),
    ) {
        Box(
            modifier = GlanceModifier
                .fillMaxWidth()
                .height(1.dp)
                .background(dividerProvider),
        ) {}

        // HourlyRow: 5 or 6 slot Columns (<= 6 children)
        Row(
            modifier = GlanceModifier
                .fillMaxWidth()
                .padding(top = 3.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            for (item in items) {
                // Each slot Column: 3 direct children
                Column(
                    modifier = GlanceModifier.defaultWeight(),
                    horizontalAlignment = Alignment.CenterHorizontally,
                ) {
                    Text(
                        text = item.hourLabel,
                        style = TextStyle(
                            color = secondaryProvider,
                            fontSize = (9f * scale).sp,
                            textAlign = TextAlign.Center,
                        ),
                        maxLines = 1,
                    )
                    Image(
                        provider = ImageProvider(item.condition.iconRes),
                        contentDescription = item.condition.titleRu,
                        modifier = GlanceModifier
                            .padding(vertical = 1.dp)
                            .size(15.dp),
                    )
                    Text(
                        text = WeatherFormatter.formatSignedTemp(item.temperatureC),
                        style = TextStyle(
                            color = primaryProvider,
                            fontSize = (10f * scale).sp,
                            fontWeight = FontWeight.Bold,
                            textAlign = TextAlign.Center,
                        ),
                        maxLines = 1,
                    )
                }
            }
        }
    }
}

@Composable
private fun DailySection(
    items: List<DailyForecastItem>,
    colors: ResolvedWidgetColors,
    scale: Float,
) {
    val primaryProvider = ColorProvider(colors.primaryText)
    val secondaryProvider = ColorProvider(colors.secondaryText)
    val dividerProvider = ColorProvider(colors.dividerColor)

    // DailySection: 2 direct children (divider Box + DailyColumn)
    Column(
        modifier = GlanceModifier
            .fillMaxWidth()
            .padding(top = 4.dp),
    ) {
        Box(
            modifier = GlanceModifier
                .fillMaxWidth()
                .height(1.dp)
                .background(dividerProvider),
        ) {}

        // DailyColumn: 5 or 7 Row children (strictly <= 7)
        Column(
            modifier = GlanceModifier
                .fillMaxWidth()
                .padding(top = 3.dp),
        ) {
            for (day in items) {
                // Each Row: 4 direct children
                Row(
                    modifier = GlanceModifier
                        .fillMaxWidth()
                        .padding(vertical = 1.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(
                        text = day.dayOfWeekShort,
                        style = TextStyle(
                            color = primaryProvider,
                            fontSize = (9f * scale).sp,
                            fontWeight = FontWeight.Medium,
                        ),
                        maxLines = 1,
                        modifier = GlanceModifier.defaultWeight(),
                    )
                    Image(
                        provider = ImageProvider(day.condition.iconRes),
                        contentDescription = day.condition.titleRu,
                        modifier = GlanceModifier.size(13.dp),
                    )
                    Text(
                        text = if (day.precipitationProbability > 0) "${day.precipitationProbability}%" else "",
                        style = TextStyle(
                            color = secondaryProvider,
                            fontSize = (9f * scale).sp,
                            textAlign = TextAlign.Center,
                        ),
                        maxLines = 1,
                        modifier = GlanceModifier
                            .padding(horizontal = 4.dp)
                            .width(34.dp),
                    )
                    Text(
                        text = "${WeatherFormatter.formatSignedTemp(day.tempNightC)} / ${WeatherFormatter.formatSignedTemp(day.tempDayC)}",
                        style = TextStyle(
                            color = primaryProvider,
                            fontSize = (9f * scale).sp,
                            fontWeight = FontWeight.Medium,
                            textAlign = TextAlign.End,
                        ),
                        maxLines = 1,
                    )
                }
            }
        }
    }
}
