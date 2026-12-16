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
import androidx.glance.LocalSize
import androidx.glance.action.actionParametersOf
import androidx.glance.action.clickable
import androidx.glance.appwidget.AndroidRemoteViews
import androidx.glance.appwidget.action.actionRunCallback
import androidx.glance.appwidget.action.actionStartActivity
import androidx.glance.appwidget.cornerRadius
import androidx.glance.background
import androidx.glance.layout.Alignment
import androidx.glance.layout.Box
import androidx.glance.layout.Column
import androidx.glance.layout.ContentScale
import androidx.glance.layout.Row
import androidx.glance.layout.Spacer
import androidx.glance.layout.fillMaxHeight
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
import com.example.model.WidgetBackgroundMode
import com.example.model.WidgetConfig
import com.example.ui.config.WidgetConfigActivity
import java.time.Instant
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.util.Locale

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
    val size = LocalSize.current

    val openMainIntent = Intent(context, MainActivity::class.java).apply {
        flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
    }

    val useBitmapBg = (config.backgroundMode == WidgetBackgroundMode.IMAGE ||
        config.backgroundMode == WidgetBackgroundMode.DYNAMIC_WEATHER) && backgroundBitmap != null

    val rootModifier = if (useBitmapBg) {
        GlanceModifier
            .fillMaxSize()
            .cornerRadius(config.cornerRadiusDp.dp)
            .clickable(actionStartActivity(openMainIntent))
    } else {
        GlanceModifier
            .fillMaxSize()
            .background(ColorProvider(colors.cardBaseColor))
            .cornerRadius(config.cornerRadiusDp.dp)
            .clickable(actionStartActivity(openMainIntent))
    }

    Box(modifier = rootModifier) {
        if (backgroundBitmap != null && (config.backgroundMode == WidgetBackgroundMode.IMAGE ||
                config.backgroundMode == WidgetBackgroundMode.DYNAMIC_WEATHER)
        ) {
            Image(
                provider = ImageProvider(backgroundBitmap),
                contentDescription = null,
                contentScale = ContentScale.Crop,
                modifier = GlanceModifier
                    .fillMaxSize()
                    .cornerRadius(config.cornerRadiusDp.dp),
            )
        }

        Column(
            modifier = GlanceModifier
                .fillMaxSize()
                .padding(horizontal = 12.dp, vertical = 10.dp),
        ) {
            WidgetTopBar(
                context = context,
                config = config,
                forecast = forecast,
                colors = colors,
                scale = scale,
            )

            if (is4x4 && config.showClockAndDate) {
                Spacer(modifier = GlanceModifier.height(4.dp))
                WidgetClockRemoteBlock(
                    context = context,
                    colors = colors,
                    scale = scale,
                )
            }

            Spacer(modifier = GlanceModifier.height(4.dp))

            WidgetCenterWeatherBlock(
                config = config,
                forecast = forecast,
                colors = colors,
                scale = scale,
                compact = !is4x4 && size.height < 140.dp,
            )

            if (config.showHourlyForecast && forecast != null && forecast.hourly.isNotEmpty()) {
                Spacer(modifier = GlanceModifier.height(if (is4x4) 8.dp else 6.dp))
                Box(
                    modifier = GlanceModifier
                        .fillMaxWidth()
                        .height(1.dp)
                        .background(ColorProvider(colors.dividerColor)),
                ) {}
                Spacer(modifier = GlanceModifier.height(6.dp))
                WidgetHourlyRow(
                    items = forecast.hourly.take(config.hourlyCount.coerceIn(5, 6)),
                    colors = colors,
                    scale = scale,
                )
            }

            if (is4x4 && config.showWeeklyForecast && forecast != null && forecast.daily.isNotEmpty()) {
                Spacer(modifier = GlanceModifier.height(8.dp))
                Box(
                    modifier = GlanceModifier
                        .fillMaxWidth()
                        .height(1.dp)
                        .background(ColorProvider(colors.dividerColor)),
                ) {}
                Spacer(modifier = GlanceModifier.height(6.dp))
                WidgetWeeklyList(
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
private fun WidgetTopBar(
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

    Row(
        modifier = GlanceModifier.fillMaxWidth(),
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
private fun WidgetClockRemoteBlock(
    context: Context,
    colors: ResolvedWidgetColors,
    scale: Float,
) {
    val remoteViews = RemoteViews(context.packageName, R.layout.widget_clock_block).apply {
        setTextColor(R.id.widget_clock_time, colors.primaryText.toArgb())
        setTextColor(R.id.widget_clock_date, colors.secondaryText.toArgb())
        setTextViewTextSize(R.id.widget_clock_time, TypedValue.COMPLEX_UNIT_SP, 36f * scale)
        setTextViewTextSize(R.id.widget_clock_date, TypedValue.COMPLEX_UNIT_SP, 12.5f * scale)
    }
    AndroidRemoteViews(
        remoteViews = remoteViews,
        modifier = GlanceModifier.fillMaxWidth(),
    )
}

@Composable
private fun WidgetCenterWeatherBlock(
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
                text = "Нажмите ↻ для загрузки прогноза (${config.location.name})",
                style = TextStyle(color = primaryProvider, fontSize = (13f * scale).sp),
            )
        }
        return
    }

    val cur = forecast.current
    val hasMetrics = config.showFeelsLike || config.showWind || config.showHumidity || config.showPressure

    Row(
        modifier = GlanceModifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        // Left column: Weather icon + temp + day/night
        Column(
            modifier = if (hasMetrics) GlanceModifier.defaultWeight() else GlanceModifier.fillMaxWidth(),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Image(
                    provider = ImageProvider(cur.condition.iconRes),
                    contentDescription = cur.condition.titleRu,
                    modifier = GlanceModifier.size(if (compact) 36.dp else 44.dp),
                )
                Spacer(modifier = GlanceModifier.width(6.dp))
                Text(
                    text = WeatherFormatter.formatSignedTemp(cur.temperatureC),
                    style = TextStyle(
                        color = primaryProvider,
                        fontSize = ((if (compact) 30f else 36f) * scale).sp,
                        fontWeight = FontWeight.Bold,
                    ),
                )
            }
            if (config.showDayNightTemp) {
                Text(
                    text = "Днём ${WeatherFormatter.formatSignedTemp(cur.dayTempC)}  Ночью ${WeatherFormatter.formatSignedTemp(cur.nightTempC)}",
                    style = TextStyle(
                        color = secondaryProvider,
                        fontSize = (11f * scale).sp,
                    ),
                    maxLines = 1,
                )
            }
        }

        if (hasMetrics) {
            Spacer(modifier = GlanceModifier.width(8.dp))
            Box(
                modifier = GlanceModifier
                    .width(1.dp)
                    .height(if (compact) 44.dp else 54.dp)
                    .background(dividerProvider),
            ) {}
            Spacer(modifier = GlanceModifier.width(10.dp))

            // Right column: Enabled metrics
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
private fun WidgetHourlyRow(
    items: List<HourlyForecastItem>,
    colors: ResolvedWidgetColors,
    scale: Float,
) {
    val primaryProvider = ColorProvider(colors.primaryText)
    val secondaryProvider = ColorProvider(colors.secondaryText)

    Row(
        modifier = GlanceModifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        for (item in items) {
            Column(
                modifier = GlanceModifier.defaultWeight(),
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                Text(
                    text = item.hourLabel,
                    style = TextStyle(
                        color = secondaryProvider,
                        fontSize = (10.5f * scale).sp,
                        textAlign = TextAlign.Center,
                    ),
                    maxLines = 1,
                )
                Spacer(modifier = GlanceModifier.height(2.dp))
                Image(
                    provider = ImageProvider(item.condition.iconRes),
                    contentDescription = item.condition.titleRu,
                    modifier = GlanceModifier.size(20.dp),
                )
                Spacer(modifier = GlanceModifier.height(2.dp))
                Text(
                    text = WeatherFormatter.formatSignedTemp(item.temperatureC),
                    style = TextStyle(
                        color = primaryProvider,
                        fontSize = (12f * scale).sp,
                        fontWeight = FontWeight.Medium,
                        textAlign = TextAlign.Center,
                    ),
                    maxLines = 1,
                )
            }
        }
    }
}

@Composable
private fun WidgetWeeklyList(
    items: List<DailyForecastItem>,
    colors: ResolvedWidgetColors,
    scale: Float,
    dense: Boolean,
) {
    val primaryProvider = ColorProvider(colors.primaryText)
    val secondaryProvider = ColorProvider(colors.secondaryText)

    Column(modifier = GlanceModifier.fillMaxWidth()) {
        for (day in items) {
            Row(
                modifier = GlanceModifier
                    .fillMaxWidth()
                    .padding(vertical = if (dense) 1.dp else 2.5.dp),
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
                    modifier = GlanceModifier.width(58.dp),
                )
                Image(
                    provider = ImageProvider(day.condition.iconRes),
                    contentDescription = day.condition.titleRu,
                    modifier = GlanceModifier.size(if (dense) 16.dp else 18.dp),
                )
                Spacer(modifier = GlanceModifier.width(6.dp))
                if (day.precipitationProbability > 0) {
                    Image(
                        provider = ImageProvider(R.drawable.ic_widget_drop),
                        contentDescription = null,
                        modifier = GlanceModifier.size(10.dp),
                    )
                    Spacer(modifier = GlanceModifier.width(2.dp))
                    Text(
                        text = "${day.precipitationProbability}%",
                        style = TextStyle(
                            color = secondaryProvider,
                            fontSize = ((if (dense) 10f else 10.5f) * scale).sp,
                        ),
                        maxLines = 1,
                    )
                }
                Spacer(modifier = GlanceModifier.defaultWeight())
                Text(
                    text = "${WeatherFormatter.formatSignedTemp(day.tempNightC)} / ${WeatherFormatter.formatSignedTemp(day.tempDayC)}",
                    style = TextStyle(
                        color = primaryProvider,
                        fontSize = ((if (dense) 11f else 12f) * scale).sp,
                        fontWeight = FontWeight.Medium,
                    ),
                    maxLines = 1,
                )
            }
        }
    }
}
