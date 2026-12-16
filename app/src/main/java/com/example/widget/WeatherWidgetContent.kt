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
import androidx.glance.layout.Spacer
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
 * Pure Glance widget layout tree strictly obeying <= 8 direct children per Column/Row
 * so Android RemoteViews and Xiaomi HyperOS 4 never truncate children into "...".
 * Uses pre-rendered Canvas Bitmap background (no .background/.cornerRadius on Glance containers).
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
    val scale = config.fontScalePercent / 100f

    val openMainIntent = Intent(context, MainActivity::class.java).apply {
        flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
    }

    // Root Box: strictly 2 layers (1 = background Image, 2 = main Column)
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
                .padding(horizontal = 12.dp, vertical = 8.dp),
        ) {
            // Block 1: HeaderRow
            HeaderRow(
                context = context,
                config = config,
                forecast = forecast,
                colors = colors,
                scale = scale,
            )

            // Block 2 (4x4 only): ClockColumn
            if (is4x4 && config.showClockAndDate) {
                ClockColumn(
                    context = context,
                    colors = colors,
                    scale = scale,
                )
            }

            // Block 3: CurrentWeatherRow
            CurrentWeatherRow(
                config = config,
                forecast = forecast,
                colors = colors,
                scale = scale,
                compact = !is4x4,
            )

            // Block 4: HourlySection (divider + HourlyRow)
            if (config.showHourlyForecast && forecast != null && forecast.hourly.isNotEmpty()) {
                HourlySection(
                    items = forecast.hourly.take(config.hourlyCount.coerceIn(5, 6)),
                    colors = colors,
                    scale = scale,
                    is4x4 = is4x4,
                )
            }

            // Block 5 (4x4 only): DailySection (divider + DailyColumn)
            if (is4x4 && config.showWeeklyForecast && forecast != null && forecast.daily.isNotEmpty()) {
                DailySection(
                    items = forecast.daily.take(config.weeklyCount.coerceIn(5, 7)),
                    colors = colors,
                    scale = scale,
                    dense = config.weeklyCount >= 7 && config.showClockAndDate && config.showHourlyForecast,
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

    val headerText = buildString {
        append(timeLabel)
        append(", ")
        append(config.location.name)
        if (forecast?.isCached == true) {
            append(" (кэш)")
        }
    }

    // HeaderRow: max 3 direct children
    Row(
        modifier = GlanceModifier.fillMaxWidth().padding(bottom = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        if (config.showCityAndTime) {
            Text(
                text = headerText,
                style = TextStyle(
                    color = secondaryProvider,
                    fontSize = (12f * scale).sp,
                    fontWeight = FontWeight.Medium,
                ),
                maxLines = 1,
                modifier = GlanceModifier.defaultWeight(),
            )
        } else {
            Spacer(modifier = GlanceModifier.defaultWeight())
        }

        if (config.showSettingsButton) {
            val configIntent = Intent(context, WidgetConfigActivity::class.java).apply {
                putExtra(AppWidgetManager.EXTRA_APPWIDGET_ID, config.appWidgetId)
                flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
            }
            Box(
                modifier = GlanceModifier
                    .padding(4.dp)
                    .clickable(actionStartActivity(configIntent)),
                contentAlignment = Alignment.Center,
            ) {
                Image(
                    provider = ImageProvider(R.drawable.ic_widget_settings),
                    contentDescription = context.getString(R.string.action_settings),
                    colorFilter = ColorFilter.tint(primaryProvider),
                    modifier = GlanceModifier.size(18.dp),
                )
            }
        }

        if (config.showRefreshButton) {
            Box(
                modifier = GlanceModifier
                    .padding(4.dp)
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
                    modifier = GlanceModifier.size(18.dp),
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
        setTextViewTextSize(R.id.widget_clock_time, TypedValue.COMPLEX_UNIT_SP, 34f * scale)
        setTextViewTextSize(R.id.widget_clock_date, TypedValue.COMPLEX_UNIT_SP, 12f * scale)
    }
    Column(
        modifier = GlanceModifier.fillMaxWidth().padding(bottom = 4.dp),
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
    compact: Boolean,
) {
    val primaryProvider = ColorProvider(colors.primaryText)
    val secondaryProvider = ColorProvider(colors.secondaryText)
    val dividerProvider = ColorProvider(colors.dividerColor)

    if (forecast == null) {
        Row(
            modifier = GlanceModifier.fillMaxWidth().padding(vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Text(
                text = "Нажмите ↻ для загрузки (${config.location.name})",
                style = TextStyle(color = primaryProvider, fontSize = (13f * scale).sp),
            )
        }
        return
    }

    val cur = forecast.current
    val hasMetrics = config.showFeelsLike || config.showWind || config.showHumidity || config.showPressure

    // CurrentWeatherRow: max 3 direct children (Left column, divider Box, Right column)
    Row(
        modifier = GlanceModifier.fillMaxWidth().padding(vertical = 2.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        // Left column: 2 direct children
        Column(
            modifier = if (hasMetrics) GlanceModifier.defaultWeight() else GlanceModifier.fillMaxWidth(),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Image(
                    provider = ImageProvider(cur.condition.iconRes),
                    contentDescription = cur.condition.titleRu,
                    modifier = GlanceModifier.size(if (compact) 36.dp else 42.dp),
                )
                Text(
                    text = WeatherFormatter.formatSignedTemp(cur.temperatureC),
                    style = TextStyle(
                        color = primaryProvider,
                        fontSize = ((if (compact) 28f else 34f) * scale).sp,
                        fontWeight = FontWeight.Bold,
                    ),
                    modifier = GlanceModifier.padding(start = 6.dp),
                )
            }
            if (config.showDayNightTemp) {
                Text(
                    text = "Днём ${WeatherFormatter.formatSignedTemp(cur.dayTempC)}  Ночью ${WeatherFormatter.formatSignedTemp(cur.nightTempC)}",
                    style = TextStyle(
                        color = secondaryProvider,
                        fontSize = (10.5f * scale).sp,
                    ),
                    maxLines = 1,
                )
            }
        }

        if (hasMetrics) {
            Box(
                modifier = GlanceModifier
                    .padding(horizontal = 8.dp)
                    .width(1.dp)
                    .height(if (compact) 44.dp else 52.dp)
                    .background(dividerProvider),
            ) {}

            // Right column: max 4 direct Text children
            Column(
                modifier = GlanceModifier.defaultWeight(),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                val metricSize = (11f * scale).sp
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
    is4x4: Boolean,
) {
    val primaryProvider = ColorProvider(colors.primaryText)
    val secondaryProvider = ColorProvider(colors.secondaryText)
    val dividerProvider = ColorProvider(colors.dividerColor)

    // HourlySection: 2 direct children (divider Box + HourlyRow)
    Column(
        modifier = GlanceModifier
            .fillMaxWidth()
            .padding(top = if (is4x4) 6.dp else 4.dp),
    ) {
        Box(
            modifier = GlanceModifier
                .fillMaxWidth()
                .height(1.dp)
                .background(dividerProvider),
        ) {}

        // HourlyRow: 5 or 6 direct Column children
        Row(
            modifier = GlanceModifier.fillMaxWidth().padding(top = 5.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            for (item in items) {
                // Slot Column: 3 direct children (no Spacers)
                Column(
                    modifier = GlanceModifier.defaultWeight(),
                    horizontalAlignment = Alignment.CenterHorizontally,
                ) {
                    Text(
                        text = item.hourLabel,
                        style = TextStyle(
                            color = secondaryProvider,
                            fontSize = (10f * scale).sp,
                            textAlign = TextAlign.Center,
                        ),
                        maxLines = 1,
                    )
                    Image(
                        provider = ImageProvider(item.condition.iconRes),
                        contentDescription = item.condition.titleRu,
                        modifier = GlanceModifier
                            .padding(vertical = 2.dp)
                            .size(20.dp),
                    )
                    Text(
                        text = WeatherFormatter.formatSignedTemp(item.temperatureC),
                        style = TextStyle(
                            color = primaryProvider,
                            fontSize = (11.5f * scale).sp,
                            fontWeight = FontWeight.Medium,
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
    dense: Boolean,
) {
    val primaryProvider = ColorProvider(colors.primaryText)
    val secondaryProvider = ColorProvider(colors.secondaryText)
    val dividerProvider = ColorProvider(colors.dividerColor)

    // DailySection: 2 direct children (divider Box + DailyColumn)
    Column(
        modifier = GlanceModifier
            .fillMaxWidth()
            .padding(top = 6.dp),
    ) {
        Box(
            modifier = GlanceModifier
                .fillMaxWidth()
                .height(1.dp)
                .background(dividerProvider),
        ) {}

        // DailyColumn: 5 or 7 Row children (strictly <= 7)
        Column(modifier = GlanceModifier.fillMaxWidth().padding(top = 4.dp)) {
            for (day in items) {
                // Each Row: max 5 direct children
                Row(
                    modifier = GlanceModifier
                        .fillMaxWidth()
                        .padding(vertical = if (dense) 1.dp else 2.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(
                        text = day.dayOfWeekShort,
                        style = TextStyle(
                            color = primaryProvider,
                            fontSize = ((if (dense) 10.5f else 11.5f) * scale).sp,
                            fontWeight = FontWeight.Medium,
                        ),
                        maxLines = 1,
                        modifier = GlanceModifier.width(56.dp),
                    )
                    Image(
                        provider = ImageProvider(day.condition.iconRes),
                        contentDescription = day.condition.titleRu,
                        modifier = GlanceModifier.size(if (dense) 15.dp else 17.dp),
                    )
                    Text(
                        text = if (day.precipitationProbability > 0) "${day.precipitationProbability}%" else "",
                        style = TextStyle(
                            color = secondaryProvider,
                            fontSize = ((if (dense) 9.5f else 10.5f) * scale).sp,
                        ),
                        maxLines = 1,
                        modifier = GlanceModifier.padding(start = 6.dp).defaultWeight(),
                    )
                    Text(
                        text = "${WeatherFormatter.formatSignedTemp(day.tempNightC)} / ${WeatherFormatter.formatSignedTemp(day.tempDayC)}",
                        style = TextStyle(
                            color = primaryProvider,
                            fontSize = ((if (dense) 11f else 12f) * scale).sp,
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
