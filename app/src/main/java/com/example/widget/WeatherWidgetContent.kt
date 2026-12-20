package com.example.widget

import android.appwidget.AppWidgetManager
import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.widget.RemoteViews
import androidx.compose.runtime.Composable
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.glance.ColorFilter
import androidx.glance.GlanceModifier
import androidx.glance.Image
import androidx.glance.ImageProvider
import androidx.glance.LocalContext
import androidx.glance.action.actionParametersOf
import androidx.glance.action.actionStartActivity
import androidx.glance.action.clickable
import androidx.glance.appwidget.AndroidRemoteViews
import androidx.glance.appwidget.CircularProgressIndicator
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
import com.example.model.WeatherIconPack
import com.example.model.WidgetConfig
import com.example.ui.config.WidgetConfigActivity
import com.example.ui.icons.WeatherIconManager
import java.time.Instant
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.util.Locale

/**
 * Compact Yandex-inspired two-column Glance widget layout matching WidgetLivePreview.
 * Strictly follows WidgetConfig flags with no LocalSize checks, no weight Spacers,
 * native Glance Text clock + day/night row, separated click targets, and <= 6 direct children per container.
 */
@Composable
fun WeatherWidgetRoot(
    config: WidgetConfig,
    forecast: WeatherForecast?,
    backgroundBitmap: Bitmap?,
    is4x4: Boolean,
    nowMillis: Long = System.currentTimeMillis(),
    isRefreshing: Boolean = false,
) {
    val context = LocalContext.current
    val condition = forecast?.current?.condition ?: WeatherCondition.PARTLY_CLOUDY_DAY
    val colors = WidgetAppearanceResolver.resolveColors(config, condition)
    val scale = config.fontScalePercent.coerceIn(90, 130) / 100f

    // Root Box and background Image have NO clickable modifier so child click targets are never intercepted
    Box(
        modifier = GlanceModifier.fillMaxSize(),
    ) {
        if (backgroundBitmap != null) {
            Image(
                provider = ImageProvider(backgroundBitmap),
                contentDescription = null,
                contentScale = ContentScale.FillBounds,
                modifier = GlanceModifier.fillMaxSize(),
            )
        }

        // Main Column: strictly <= 5 direct children
        Column(
            modifier = GlanceModifier
                .fillMaxSize()
                .padding(horizontal = 12.dp, vertical = 8.dp),
        ) {
            // Child 1: Header (city/time -> MainActivity, gear -> Config, refresh -> RefreshWidgetAction)
            HeaderRow(
                context = context,
                config = config,
                forecast = forecast,
                colors = colors,
                scale = scale,
                isRefreshing = isRefreshing,
            )

            // Child 2 (4x4 only): Native Glance clock (HH:mm) + Russian date (E, d MMM) -> system Clock app
            if (is4x4 && config.showClockAndDate) {
                ClockRow(
                    colors = colors,
                    scale = scale,
                    nowMillis = nowMillis,
                )
            }

            // Child 3: Two-column weather fact -> MainActivity
            CurrentWeatherRow(
                context = context,
                config = config,
                forecast = forecast,
                colors = colors,
                scale = scale,
            )

            // Child 4: Hourly forecast (5 or 6 slots) -> MainActivity
            if (config.showHourlyForecast && forecast != null && forecast.hourly.isNotEmpty()) {
                HourlySection(
                    context = context,
                    items = forecast.hourly.take(config.hourlyCount.coerceIn(5, 6)),
                    iconPack = config.iconPack,
                    enableAnimation = config.enableWidgetAnimation,
                    colors = colors,
                    scale = scale,
                )
            }

            // Child 5 (4x4 only): Weekly forecast (5 or 7 columns) -> MainActivity
            if (is4x4 && config.showWeeklyForecast && forecast != null && forecast.daily.isNotEmpty()) {
                DailySection(
                    context = context,
                    items = forecast.daily.take(config.weeklyCount.coerceIn(5, 7)),
                    iconPack = config.iconPack,
                    enableAnimation = config.enableWidgetAnimation,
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
    isRefreshing: Boolean,
) {
    val primaryProvider = ColorProvider(colors.primaryText)
    val secondaryProvider = ColorProvider(colors.secondaryText)

    val timeLabel = forecast?.let {
        val fmt = DateTimeFormatter.ofPattern("HH:mm", Locale.forLanguageTag("ru-RU"))
        Instant.ofEpochMilli(it.fetchedAtMillis).atZone(ZoneId.systemDefault()).format(fmt)
    } ?: "--:--"

    val headerText = if (config.showCityAndTime) {
        buildString {
            append(config.location.name)
            append(", ")
            append(timeLabel)
            if (isRefreshing) {
                append(" · обновление…")
            } else if (forecast?.isCached == true) {
                append(" (кэш)")
            }
        }
    } else {
        ""
    }

    // HeaderRow: max 3 direct children with separate click zones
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
                fontSize = (12f * scale).sp,
                fontWeight = FontWeight.Medium,
            ),
            maxLines = 1,
            modifier = GlanceModifier
                .defaultWeight()
                .clickable(actionStartActivity<MainActivity>()),
        )

        if (config.showSettingsButton) {
            val configIntent = Intent(context, WidgetConfigActivity::class.java).apply {
                putExtra(AppWidgetManager.EXTRA_APPWIDGET_ID, config.appWidgetId)
                flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
            }
            Box(
                modifier = GlanceModifier
                    .padding(horizontal = 4.dp, vertical = 2.dp)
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
                    .padding(start = 4.dp, top = 2.dp, bottom = 2.dp)
                    .clickable(
                        actionRunCallback<RefreshWidgetAction>(
                            actionParametersOf(RefreshWidgetAction.KEY_WIDGET_ID to config.appWidgetId)
                        )
                    ),
                contentAlignment = Alignment.Center,
            ) {
                if (isRefreshing && config.enableWidgetAnimation) {
                    CircularProgressIndicator(
                        color = primaryProvider,
                        modifier = GlanceModifier.size(16.dp),
                    )
                } else {
                    Image(
                        provider = ImageProvider(R.drawable.ic_widget_refresh),
                        contentDescription = context.getString(R.string.action_refresh),
                        colorFilter = ColorFilter.tint(
                            if (isRefreshing) secondaryProvider else primaryProvider
                        ),
                        modifier = GlanceModifier.size(18.dp),
                    )
                }
            }
        }
    }
}

@Composable
private fun ClockRow(
    colors: ResolvedWidgetColors,
    scale: Float,
    nowMillis: Long,
) {
    val ruLocale = Locale.forLanguageTag("ru-RU")
    val zonedNow = Instant.ofEpochMilli(nowMillis).atZone(ZoneId.systemDefault())
    val timeText = zonedNow.format(DateTimeFormatter.ofPattern("HH:mm", ruLocale))
    val dateText = zonedNow.format(DateTimeFormatter.ofPattern("E, d MMM", ruLocale))
        .replaceFirstChar { it.titlecase(ruLocale) }
        .trimEnd('.')

    Row(
        modifier = GlanceModifier
            .fillMaxWidth()
            .padding(bottom = 2.dp)
            .clickable(actionRunCallback<OpenClockAction>()),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(
            text = timeText,
            maxLines = 1,
            style = TextStyle(
                color = ColorProvider(colors.primaryText),
                fontSize = (30f * scale).sp,
                fontWeight = FontWeight.Bold,
            ),
        )
        Spacer(modifier = GlanceModifier.width(8.dp))
        Text(
            text = dateText,
            maxLines = 1,
            style = TextStyle(
                color = ColorProvider(colors.secondaryText),
                fontSize = (13f * scale).sp,
            ),
        )
    }
}

@Composable
private fun CurrentWeatherRow(
    context: Context,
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
                .padding(vertical = 6.dp)
                .clickable(actionStartActivity<MainActivity>()),
            verticalAlignment = Alignment.CenterVertically,
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Text(
                text = "Нажмите ↻ для загрузки (${config.location.name})",
                style = TextStyle(color = primaryProvider, fontSize = (12f * scale).sp),
                maxLines = 1,
            )
        }
        return
    }

    val cur = forecast.current
    val hasMetrics = config.showFeelsLike || config.showWind || config.showHumidity || config.showPressure

    // Strict side-by-side two-column Row (max 3 direct children)
    Row(
        modifier = GlanceModifier
            .fillMaxWidth()
            .padding(vertical = 2.dp)
            .clickable(actionStartActivity<MainActivity>()),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        // Left column: icon (34dp) + current temp (34sp Bold) and day/night line (11sp)
        Column(
            modifier = if (hasMetrics) {
                GlanceModifier.defaultWeight().padding(end = 6.dp)
            } else {
                GlanceModifier.fillMaxWidth()
            },
            horizontalAlignment = Alignment.Start,
        ) {
            Row(
                modifier = GlanceModifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                WidgetWeatherIcon(
                    context = context,
                    condition = cur.condition,
                    iconPack = config.iconPack,
                    enableAnimation = config.enableWidgetAnimation,
                    iconSize = 38.dp,
                )
                Text(
                    text = WeatherFormatter.formatSignedTemp(cur.temperatureC),
                    style = TextStyle(
                        color = primaryProvider,
                        fontSize = (34f * scale).sp,
                        fontWeight = FontWeight.Bold,
                    ),
                    maxLines = 1,
                    modifier = GlanceModifier.padding(start = 6.dp),
                )
            }
            if (config.showDayNightTemp) {
                Text(
                    text = "Днём ${WeatherFormatter.formatSignedTemp(cur.dayTempC)} · Ночью ${WeatherFormatter.formatSignedTemp(cur.nightTempC)}",
                    maxLines = 1,
                    style = TextStyle(
                        color = secondaryProvider,
                        fontSize = (11f * scale).sp,
                    ),
                    modifier = GlanceModifier
                        .fillMaxWidth()
                        .padding(top = 1.dp),
                )
            }
        }

        if (hasMetrics) {
            Box(
                modifier = GlanceModifier
                    .width(1.dp)
                    .height(48.dp)
                    .background(dividerProvider),
            ) {}

            // Right column: compact readable metrics with minimal vertical gap (12sp * scale)
            Column(
                modifier = GlanceModifier
                    .defaultWeight()
                    .padding(start = 8.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                val metricSize = (12f * scale).sp
                if (config.showFeelsLike) {
                    Text(
                        text = "Ощущается ${WeatherFormatter.formatSignedTemp(cur.feelsLikeC)}",
                        style = TextStyle(color = primaryProvider, fontSize = metricSize),
                        maxLines = 1,
                        modifier = GlanceModifier.fillMaxWidth(),
                    )
                }
                if (config.showWind) {
                    Text(
                        text = "Ветер ${cur.windSpeedMs} м/с, ${cur.windDirectionRu}",
                        style = TextStyle(color = primaryProvider, fontSize = metricSize),
                        maxLines = 1,
                        modifier = GlanceModifier.fillMaxWidth(),
                    )
                }
                if (config.showHumidity) {
                    Text(
                        text = "Влажность ${cur.humidityPercent}%",
                        style = TextStyle(color = primaryProvider, fontSize = metricSize),
                        maxLines = 1,
                        modifier = GlanceModifier.fillMaxWidth(),
                    )
                }
                if (config.showPressure) {
                    Text(
                        text = "${cur.pressureMmHg} мм рт. ст.",
                        style = TextStyle(color = primaryProvider, fontSize = metricSize),
                        maxLines = 1,
                        modifier = GlanceModifier.fillMaxWidth(),
                    )
                }
            }
        }
    }
}

@Composable
private fun HourlySection(
    context: Context,
    items: List<HourlyForecastItem>,
    iconPack: WeatherIconPack,
    enableAnimation: Boolean,
    colors: ResolvedWidgetColors,
    scale: Float,
) {
    val primaryProvider = ColorProvider(colors.primaryText)
    val secondaryProvider = ColorProvider(colors.secondaryText)
    val dividerProvider = ColorProvider(colors.dividerColor)

    Column(
        modifier = GlanceModifier
            .fillMaxWidth()
            .padding(top = 4.dp)
            .clickable(actionStartActivity<MainActivity>()),
    ) {
        Box(
            modifier = GlanceModifier
                .fillMaxWidth()
                .height(1.dp)
                .background(dividerProvider),
        ) {}

        // 5 or 6 equal-weight slots (<= 6 children)
        Row(
            modifier = GlanceModifier
                .fillMaxWidth()
                .padding(top = 4.dp),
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
                            fontSize = (11f * scale).sp,
                            textAlign = TextAlign.Center,
                        ),
                        maxLines = 1,
                    )
                    WidgetWeatherIcon(
                        context = context,
                        condition = item.condition,
                        iconPack = iconPack,
                        enableAnimation = enableAnimation,
                        iconSize = 22.dp,
                        modifier = GlanceModifier.padding(vertical = 2.dp),
                    )
                    Text(
                        text = WeatherFormatter.formatSignedTemp(item.temperatureC),
                        style = TextStyle(
                            color = primaryProvider,
                            fontSize = (12f * scale).sp,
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
    context: Context,
    items: List<DailyForecastItem>,
    iconPack: WeatherIconPack,
    enableAnimation: Boolean,
    colors: ResolvedWidgetColors,
    scale: Float,
) {
    val primaryProvider = ColorProvider(colors.primaryText)
    val secondaryProvider = ColorProvider(colors.secondaryText)
    val dividerProvider = ColorProvider(colors.dividerColor)

    Column(
        modifier = GlanceModifier
            .fillMaxWidth()
            .padding(top = 4.dp)
            .clickable(actionStartActivity<MainActivity>()),
    ) {
        Box(
            modifier = GlanceModifier
                .fillMaxWidth()
                .height(1.dp)
                .background(dividerProvider),
        ) {}

        // 5 or 7 equal-weight columns (strictly <= 7 children)
        Row(
            modifier = GlanceModifier
                .fillMaxWidth()
                .padding(top = 4.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            for (day in items) {
                Column(
                    modifier = GlanceModifier.defaultWeight(),
                    horizontalAlignment = Alignment.CenterHorizontally,
                ) {
                    Text(
                        text = day.dayOfWeekShort,
                        style = TextStyle(
                            color = secondaryProvider,
                            fontSize = (10.5f * scale).sp,
                            textAlign = TextAlign.Center,
                        ),
                        maxLines = 1,
                    )
                    WidgetWeatherIcon(
                        context = context,
                        condition = day.condition,
                        iconPack = iconPack,
                        enableAnimation = enableAnimation,
                        iconSize = 20.dp,
                        modifier = GlanceModifier.padding(vertical = 2.dp),
                    )
                    Text(
                        text = "${WeatherFormatter.formatSignedTemp(day.tempDayC)}/${WeatherFormatter.formatSignedTemp(day.tempNightC)}",
                        style = TextStyle(
                            color = primaryProvider,
                            fontSize = (10.5f * scale).sp,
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

/**
 * Renders either a lightweight AnimatedVectorDrawable (via AndroidRemoteViews) when widget animation
 * is enabled, or the static colored VectorDrawable for the chosen WeatherIconPack with zero colorFilter.
 */
@Composable
private fun WidgetWeatherIcon(
    context: Context,
    condition: WeatherCondition,
    iconPack: WeatherIconPack,
    enableAnimation: Boolean,
    iconSize: Dp,
    modifier: GlanceModifier = GlanceModifier,
) {
    if (enableAnimation) {
        val rv = RemoteViews(context.packageName, R.layout.widget_avd_icon).apply {
            setImageViewResource(R.id.avd_icon_view, WeatherIconManager.animatedDrawableRes(condition))
            setContentDescription(R.id.avd_icon_view, condition.titleRu)
        }
        AndroidRemoteViews(
            remoteViews = rv,
            modifier = modifier.size(iconSize),
        )
    } else {
        Image(
            provider = ImageProvider(WeatherIconManager.staticDrawableRes(condition, iconPack)),
            contentDescription = condition.titleRu,
            modifier = modifier.size(iconSize),
        )
    }
}
