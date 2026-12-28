package com.example.ui.components

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.layout.Layout
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.compose.AsyncImage
import com.example.R
import com.example.model.BackgroundPreset
import com.example.model.CityLocation
import com.example.model.CurrentWeather
import com.example.model.DailyForecastItem
import com.example.model.HourlyForecastItem
import com.example.model.WeatherCondition
import com.example.model.WeatherForecast
import com.example.model.WeatherFormatter
import com.example.model.WeatherIconPack
import com.example.model.WidgetConfig
import com.example.model.WidgetSizeType
import com.example.widget.WidgetAppearanceResolver
import java.io.File
import java.time.Instant
import java.time.LocalTime
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.util.Locale

@Composable
fun WidgetLivePreview(
    config: WidgetConfig,
    forecast: WeatherForecast?,
    modifier: Modifier = Modifier,
) {
    val effectiveForecast = remember(forecast, config.location) {
        forecast ?: previewFallbackForecast(config.location)
    }
    val condition = effectiveForecast.current.condition
    val colors = remember(config, condition) {
        WidgetAppearanceResolver.resolveColors(config, condition)
    }
    val scale = config.fontScalePercent.coerceIn(90, 130) / 100f
    val is4x4 = config.sizeType == WidgetSizeType.SIZE_4X4
    val cornerShape = RoundedCornerShape(config.cornerRadiusDp.dp)
    val opacityAlpha = (config.bgOpacityPercent.coerceIn(0, 100) / 100f)

    // Simulated colorful Xiaomi HyperOS desktop wallpaper behind preview so opacity 0..100% is clearly visible
    Box(
        modifier = modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(20.dp))
            .background(
                Brush.linearGradient(
                    colors = listOf(
                        Color(0xFF1D4ED8),
                        Color(0xFF7C3AED),
                        Color(0xFFEC4899),
                        Color(0xFFF59E0B),
                    )
                )
            )
            .padding(horizontal = 12.dp, vertical = 12.dp),
        contentAlignment = Alignment.Center,
    ) {
        Layout(
            content = {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(cornerShape)
                        .border(
                            width = 0.75.dp,
                            color = Color.White.copy(alpha = 0.25f),
                            shape = cornerShape,
                        ),
                ) {
            // Background Layer
            val effectivePreset = config.effectiveBackgroundPreset()
            when {
                effectivePreset == BackgroundPreset.CUSTOM_IMAGE -> {
                    val file = config.customImagePath?.let { File(it) }
                    if (file != null && file.exists()) {
                        AsyncImage(
                            model = file,
                            contentDescription = "Фон виджета",
                            contentScale = ContentScale.Crop,
                            modifier = Modifier
                                .matchParentSize()
                                .alpha(opacityAlpha),
                        )
                    } else {
                        Box(
                            modifier = Modifier
                                .matchParentSize()
                                .background(colors.cardBaseColor),
                        )
                    }
                }

                colors.isGradientBackground -> {
                    Box(
                        modifier = Modifier
                            .matchParentSize()
                            .alpha(opacityAlpha)
                            .background(
                                Brush.linearGradient(
                                    colors = listOf(
                                        Color(colors.gradientTopArgb),
                                        Color(colors.gradientBottomArgb),
                                    )
                                )
                            )
                    )
                }

                else -> {
                    Box(
                        modifier = Modifier
                            .matchParentSize()
                            .background(colors.cardBaseColor),
                    )
                }
            }

            if (colors.scrimOverlayAlpha > 0f) {
                Box(
                    modifier = Modifier
                        .matchParentSize()
                        .background(Color(0xFF0A1224).copy(alpha = colors.scrimOverlayAlpha * opacityAlpha)),
                )
            }

            // Content Layer
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(start = 12.dp, end = 12.dp, top = 10.dp, bottom = 12.dp),
            ) {
                // Top Bar
                PreviewTopBar(
                    config = config,
                    forecast = effectiveForecast,
                    primaryColor = colors.primaryText,
                    secondaryColor = colors.secondaryText,
                    scale = scale,
                )

                if (is4x4 && config.showClockAndDate) {
                    Spacer(modifier = Modifier.height(4.dp))
                    PreviewClockBlock(
                        primaryColor = colors.primaryText,
                        secondaryColor = colors.secondaryText,
                        scale = scale,
                    )
                }

                Spacer(modifier = Modifier.height(6.dp))

                // Center Block
                PreviewCenterWeatherBlock(
                    config = config,
                    current = effectiveForecast.current,
                    iconPack = config.iconPack,
                    primaryColor = colors.primaryText,
                    secondaryColor = colors.secondaryText,
                    dividerColor = colors.dividerColor,
                    scale = scale,
                )

                if (config.showHourlyForecast && effectiveForecast.hourly.isNotEmpty()) {
                    Spacer(modifier = Modifier.height(6.dp))
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(1.dp)
                            .background(colors.dividerColor),
                    )
                    Spacer(modifier = Modifier.height(6.dp))
                    PreviewHourlyRow(
                        items = effectiveForecast.hourly.take(config.hourlyCount.coerceIn(5, 6)),
                        iconPack = config.iconPack,
                        primaryColor = colors.primaryText,
                        secondaryColor = colors.secondaryText,
                        scale = scale,
                    )
                }

                if (is4x4 && config.showWeeklyForecast && effectiveForecast.daily.isNotEmpty()) {
                    Spacer(modifier = Modifier.height(6.dp))
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(1.dp)
                            .background(colors.dividerColor),
                    )
                    Spacer(modifier = Modifier.height(6.dp))
                    PreviewWeeklyList(
                        items = effectiveForecast.daily.take(config.weeklyCount.coerceIn(5, 7)),
                        iconPack = config.iconPack,
                        primaryColor = colors.primaryText,
                        secondaryColor = colors.secondaryText,
                        scale = scale,
                    )
                    Spacer(modifier = Modifier.height(2.dp))
                }
            }
        }
            },
        ) { measurables, constraints ->
            val placeable = measurables.first().measure(
                Constraints(
                    minWidth = constraints.maxWidth,
                    maxWidth = constraints.maxWidth,
                    minHeight = 0,
                    maxHeight = Constraints.Infinity,
                )
            )
            val hasBound = constraints.hasBoundedHeight && constraints.maxHeight > 0
            val fitScale = if (hasBound && placeable.height > constraints.maxHeight) {
                constraints.maxHeight.toFloat() / placeable.height.toFloat()
            } else {
                1f
            }
            val layoutWidth = constraints.maxWidth
            val layoutHeight = if (hasBound) {
                minOf(placeable.height, constraints.maxHeight)
            } else {
                placeable.height
            }
            layout(layoutWidth, layoutHeight) {
                val x = (layoutWidth - placeable.width) / 2
                val y = (layoutHeight - placeable.height) / 2
                placeable.placeWithLayer(x, y) {
                    scaleX = fitScale
                    scaleY = fitScale
                }
            }
        }
    }
}

@Composable
private fun PreviewTopBar(
    config: WidgetConfig,
    forecast: WeatherForecast,
    primaryColor: Color,
    secondaryColor: Color,
    scale: Float,
) {
    val ruLocale = Locale.forLanguageTag("ru-RU")
    val timeText = Instant.ofEpochMilli(forecast.fetchedAtMillis)
        .atZone(ZoneId.systemDefault())
        .format(DateTimeFormatter.ofPattern("HH:mm", ruLocale))

    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        if (config.showCityAndTime) {
            Text(
                text = "${config.location.name}, $timeText",
                color = secondaryColor,
                fontSize = (12f * scale).sp,
                fontWeight = FontWeight.Medium,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f),
            )
        } else {
            Spacer(modifier = Modifier.weight(1f))
        }

        if (config.showSettingsButton) {
            Icon(
                painter = painterResource(R.drawable.ic_widget_settings),
                contentDescription = "Настройки",
                tint = primaryColor,
                modifier = Modifier
                    .padding(horizontal = 4.dp)
                    .size(18.dp),
            )
        }
        if (config.showRefreshButton) {
            Icon(
                painter = painterResource(R.drawable.ic_widget_refresh),
                contentDescription = "Обновить",
                tint = primaryColor,
                modifier = Modifier
                    .padding(start = 4.dp)
                    .size(18.dp),
            )
        }
    }
}

@Composable
private fun PreviewClockBlock(
    primaryColor: Color,
    secondaryColor: Color,
    scale: Float,
) {
    val ruLocale = Locale.forLanguageTag("ru-RU")
    val nowTime = LocalTime.now().format(DateTimeFormatter.ofPattern("HH:mm", ruLocale))
    val nowDate = java.time.LocalDate.now()
        .format(DateTimeFormatter.ofPattern("E, d MMM", ruLocale))
        .replaceFirstChar { it.titlecase(ruLocale) }
        .trimEnd('.')
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 2.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(
            text = nowTime,
            color = primaryColor,
            fontSize = (30f * scale).sp,
            fontWeight = FontWeight.Bold,
            lineHeight = (32f * scale).sp,
        )
        Spacer(modifier = Modifier.width(8.dp))
        Text(
            text = nowDate,
            color = secondaryColor,
            fontSize = (13f * scale).sp,
            maxLines = 1,
        )
    }
}

@Composable
private fun PreviewCenterWeatherBlock(
    config: WidgetConfig,
    current: CurrentWeather,
    iconPack: WeatherIconPack,
    primaryColor: Color,
    secondaryColor: Color,
    dividerColor: Color,
    scale: Float,
) {
    val hasMetrics = config.showFeelsLike || config.showWind || config.showHumidity || config.showPressure

    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(
            modifier = if (hasMetrics) Modifier.weight(1f) else Modifier.fillMaxWidth(),
            horizontalAlignment = Alignment.Start,
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                WeatherIconView(
                    condition = current.condition,
                    iconPack = iconPack,
                    contentDescription = current.condition.titleRu,
                    modifier = Modifier.size(38.dp),
                )
                Spacer(modifier = Modifier.width(6.dp))
                Text(
                    text = WeatherFormatter.formatSignedTemp(current.temperatureC),
                    color = primaryColor,
                    fontSize = (34f * scale).sp,
                    fontWeight = FontWeight.Bold,
                )
            }
            if (config.showDayNightTemp) {
                Text(
                    text = "Днём ${WeatherFormatter.formatSignedTemp(current.dayTempC)} · Ночью ${WeatherFormatter.formatSignedTemp(current.nightTempC)}",
                    color = secondaryColor,
                    fontSize = (11f * scale).sp,
                    maxLines = 1,
                )
            }
        }

        if (hasMetrics) {
            Spacer(modifier = Modifier.width(6.dp))
            Box(
                modifier = Modifier
                    .width(1.dp)
                    .height(48.dp)
                    .background(dividerColor),
            )
            Spacer(modifier = Modifier.width(8.dp))
            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(0.dp),
            ) {
                val metricSize = (12f * scale).sp
                val metricLineHeight = (14f * scale).sp
                if (config.showFeelsLike) {
                    Text(
                        text = "Ощущается ${WeatherFormatter.formatSignedTemp(current.feelsLikeC)}",
                        color = primaryColor,
                        fontSize = metricSize,
                        lineHeight = metricLineHeight,
                        maxLines = 1,
                    )
                }
                if (config.showWind) {
                    Text(
                        text = "Ветер ${current.windSpeedMs} м/с, ${current.windDirectionRu}",
                        color = primaryColor,
                        fontSize = metricSize,
                        lineHeight = metricLineHeight,
                        maxLines = 1,
                    )
                }
                if (config.showHumidity) {
                    Text(
                        text = "Влажность ${current.humidityPercent}%",
                        color = primaryColor,
                        fontSize = metricSize,
                        lineHeight = metricLineHeight,
                        maxLines = 1,
                    )
                }
                if (config.showPressure) {
                    Text(
                        text = "${current.pressureMmHg} мм рт. ст.",
                        color = primaryColor,
                        fontSize = metricSize,
                        lineHeight = metricLineHeight,
                        maxLines = 1,
                    )
                }
            }
        }
    }
}

@Composable
private fun PreviewHourlyRow(
    items: List<HourlyForecastItem>,
    iconPack: WeatherIconPack,
    primaryColor: Color,
    secondaryColor: Color,
    scale: Float,
) {
    Row(modifier = Modifier.fillMaxWidth()) {
        items.forEach { slot ->
            Column(
                modifier = Modifier.weight(1f),
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                Text(
                    text = slot.hourLabel,
                    color = secondaryColor,
                    fontSize = (11f * scale).sp,
                    lineHeight = (13f * scale).sp,
                    maxLines = 1,
                )
                Spacer(modifier = Modifier.height(2.dp))
                WeatherIconView(
                    condition = slot.condition,
                    iconPack = iconPack,
                    contentDescription = slot.condition.titleRu,
                    modifier = Modifier.size(22.dp),
                )
                Spacer(modifier = Modifier.height(2.dp))
                Text(
                    text = WeatherFormatter.formatSignedTemp(slot.temperatureC),
                    color = primaryColor,
                    fontSize = (12f * scale).sp,
                    lineHeight = (14f * scale).sp,
                    fontWeight = FontWeight.Bold,
                    maxLines = 1,
                )
            }
        }
    }
}

@Composable
private fun PreviewWeeklyList(
    items: List<DailyForecastItem>,
    iconPack: WeatherIconPack,
    primaryColor: Color,
    secondaryColor: Color,
    scale: Float,
) {
    Row(modifier = Modifier.fillMaxWidth()) {
        items.forEach { day ->
            Column(
                modifier = Modifier.weight(1f),
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                Text(
                    text = day.dayOfWeekShort,
                    color = secondaryColor,
                    fontSize = (10.5f * scale).sp,
                    lineHeight = (13f * scale).sp,
                    maxLines = 1,
                    softWrap = false,
                    overflow = TextOverflow.Visible,
                )
                Spacer(modifier = Modifier.height(2.dp))
                WeatherIconView(
                    condition = day.condition,
                    iconPack = iconPack,
                    contentDescription = day.condition.titleRu,
                    modifier = Modifier.size(20.dp),
                )
                Spacer(modifier = Modifier.height(2.dp))
                Text(
                    text = "${WeatherFormatter.formatSignedTemp(day.tempDayC)}/${WeatherFormatter.formatSignedTemp(day.tempNightC)}",
                    color = primaryColor,
                    fontSize = (10.5f * scale).sp,
                    lineHeight = (13f * scale).sp,
                    fontWeight = FontWeight.Bold,
                    maxLines = 1,
                    softWrap = false,
                    overflow = TextOverflow.Visible,
                )
            }
        }
    }
}

private fun previewFallbackForecast(location: CityLocation): WeatherForecast {
    val now = System.currentTimeMillis()
    return WeatherForecast(
        location = location,
        current = CurrentWeather(
            temperatureC = 4,
            feelsLikeC = -2,
            dayTempC = 5,
            nightTempC = 0,
            humidityPercent = 69,
            pressureMmHg = 733,
            windSpeedMs = 4,
            windDirectionRu = "ЮЗ",
            condition = WeatherCondition.PARTLY_CLOUDY_DAY,
            isDay = true,
        ),
        hourly = listOf(
            HourlyForecastItem(now, "15:00", 4, 10, WeatherCondition.PARTLY_CLOUDY_DAY),
            HourlyForecastItem(now, "16:00", 5, 10, WeatherCondition.CLEAR_DAY),
            HourlyForecastItem(now, "17:00", 4, 15, WeatherCondition.PARTLY_CLOUDY_DAY),
            HourlyForecastItem(now, "18:00", 3, 20, WeatherCondition.CLOUDY),
            HourlyForecastItem(now, "19:00", 2, 35, WeatherCondition.DRIZZLE),
            HourlyForecastItem(now, "20:00", 1, 40, WeatherCondition.RAIN),
        ),
        daily = listOf(
            DailyForecastItem("2026-04-02", "Сегодня", "2 апр", 5, 0, 20, WeatherCondition.PARTLY_CLOUDY_DAY),
            DailyForecastItem("2026-04-03", "Пт", "3 апр", 7, 1, 10, WeatherCondition.CLEAR_DAY),
            DailyForecastItem("2026-04-04", "Сб", "4 апр", 6, 2, 60, WeatherCondition.RAIN),
            DailyForecastItem("2026-04-05", "Вс", "5 апр", 4, -1, 30, WeatherCondition.CLOUDY),
            DailyForecastItem("2026-04-06", "Пн", "6 апр", 8, 1, 5, WeatherCondition.CLEAR_DAY),
            DailyForecastItem("2026-04-07", "Вт", "7 апр", 9, 2, 10, WeatherCondition.PARTLY_CLOUDY_DAY),
            DailyForecastItem("2026-04-08", "Ср", "8 апр", 7, 1, 45, WeatherCondition.DRIZZLE),
        ),
        fetchedAtMillis = now,
        sourceName = "Предпросмотр",
        httpStatus = 200,
    )
}
