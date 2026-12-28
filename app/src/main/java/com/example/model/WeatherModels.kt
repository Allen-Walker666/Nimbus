package com.example.model

import androidx.annotation.DrawableRes
import com.example.R
import kotlinx.serialization.KSerializer
import kotlinx.serialization.Serializable
import kotlinx.serialization.descriptors.PrimitiveKind
import kotlinx.serialization.descriptors.PrimitiveSerialDescriptor
import kotlinx.serialization.descriptors.SerialDescriptor
import kotlinx.serialization.encoding.Decoder
import kotlinx.serialization.encoding.Encoder
import kotlin.math.roundToInt

@Serializable
data class CityLocation(
    val id: String,
    val name: String,
    val region: String = "",
    val country: String = "",
    val latitude: Double,
    val longitude: Double,
    val isCurrentLocation: Boolean = false,
) {
    val locationKey: String
        get() = "${(latitude * 100).roundToInt()}_${(longitude * 100).roundToInt()}"

    val displaySubtitle: String
        get() = listOf(region, country).filter { it.isNotBlank() }.joinToString(", ")

    companion object {
        val MOSCOW = CityLocation(
            id = "moscow_default",
            name = "Москва",
            region = "Москва",
            country = "Россия",
            latitude = 55.7558,
            longitude = 37.6173,
        )
        val SAINT_PETERSBURG = CityLocation(
            id = "spb_default",
            name = "Санкт-Петербург",
            region = "Санкт-Петербург",
            country = "Россия",
            latitude = 59.9343,
            longitude = 30.3351,
        )
        val KAZAN = CityLocation(
            id = "kazan_default",
            name = "Казань",
            region = "Татарстан",
            country = "Россия",
            latitude = 55.7961,
            longitude = 49.1064,
        )
        val SOCHI = CityLocation(
            id = "sochi_default",
            name = "Сочи",
            region = "Краснодарский край",
            country = "Россия",
            latitude = 43.5855,
            longitude = 39.7231,
        )
    }
}

@Serializable
enum class WeatherCondition(
    val titleRu: String,
    @DrawableRes val iconRes: Int,
) {
    CLEAR_DAY("Ясно", R.drawable.ic_w_clear_day),
    CLEAR_NIGHT("Ясно", R.drawable.ic_w_clear_night),
    PARTLY_CLOUDY_DAY("Малооблачно", R.drawable.ic_w_partly_cloudy_day),
    PARTLY_CLOUDY_NIGHT("Малооблачно", R.drawable.ic_w_partly_cloudy_night),
    CLOUDY("Облачно", R.drawable.ic_w_cloudy),
    OVERCAST("Пасмурно", R.drawable.ic_w_overcast),
    FOG("Туман", R.drawable.ic_w_fog),
    DRIZZLE("Морось", R.drawable.ic_w_rain),
    RAIN("Дождь", R.drawable.ic_w_rain),
    HEAVY_RAIN("Ливень", R.drawable.ic_w_heavy_rain),
    SNOW("Снег", R.drawable.ic_w_snow),
    SLEET("Дождь со снегом", R.drawable.ic_w_sleet),
    THUNDERSTORM("Гроза", R.drawable.ic_w_thunder);

    val isPrecipitation: Boolean
        get() = this == DRIZZLE ||
            this == RAIN ||
            this == HEAVY_RAIN ||
            this == SNOW ||
            this == SLEET ||
            this == THUNDERSTORM

    companion object {
        fun fromWmoCode(code: Int, isDay: Boolean): WeatherCondition = when (code) {
            0 -> if (isDay) CLEAR_DAY else CLEAR_NIGHT
            1, 2 -> if (isDay) PARTLY_CLOUDY_DAY else PARTLY_CLOUDY_NIGHT
            3 -> OVERCAST
            45, 48 -> FOG
            51, 53, 55, 56, 57 -> DRIZZLE
            61, 63, 80 -> RAIN
            65, 81, 82 -> HEAVY_RAIN
            66, 67 -> SLEET
            71, 73, 75, 77, 85, 86 -> SNOW
            95, 96, 99 -> THUNDERSTORM
            else -> if (isDay) PARTLY_CLOUDY_DAY else PARTLY_CLOUDY_NIGHT
        }

        fun fromYandexCondition(condition: String, isDay: Boolean): WeatherCondition =
            when (condition.lowercase()) {
                "clear" -> if (isDay) CLEAR_DAY else CLEAR_NIGHT
                "partly-cloudy" -> if (isDay) PARTLY_CLOUDY_DAY else PARTLY_CLOUDY_NIGHT
                "cloudy" -> CLOUDY
                "overcast" -> OVERCAST
                "light-rain", "drizzle" -> DRIZZLE
                "rain", "moderate-rain" -> RAIN
                "heavy-rain", "continuous-heavy-rain", "showers" -> HEAVY_RAIN
                "wet-snow", "hail" -> SLEET
                "light-snow", "snow", "snow-showers" -> SNOW
                "thunderstorm", "thunderstorm-with-rain", "thunderstorm-with-hail" -> THUNDERSTORM
                else -> if (isDay) PARTLY_CLOUDY_DAY else PARTLY_CLOUDY_NIGHT
            }
    }
}

@Serializable
data class CurrentWeather(
    val temperatureC: Int,
    val feelsLikeC: Int,
    val dayTempC: Int,
    val nightTempC: Int,
    val humidityPercent: Int,
    val pressureMmHg: Int,
    val windSpeedMs: Int,
    val windDirectionRu: String,
    val condition: WeatherCondition,
    val isDay: Boolean,
)

@Serializable
data class HourlyForecastItem(
    val epochMillis: Long,
    val hourLabel: String,
    val temperatureC: Int,
    val precipitationProbability: Int,
    val condition: WeatherCondition,
)

@Serializable
data class DailyForecastItem(
    val dateIso: String,
    val dayOfWeekShort: String,
    val dateShort: String,
    val tempDayC: Int,
    val tempNightC: Int,
    val precipitationProbability: Int,
    val condition: WeatherCondition,
)

@Serializable
data class WeatherForecast(
    val location: CityLocation,
    val current: CurrentWeather,
    val hourly: List<HourlyForecastItem>,
    val daily: List<DailyForecastItem>,
    val fetchedAtMillis: Long,
    val sourceName: String,
    val httpStatus: Int,
    val isCached: Boolean = false,
)

@Serializable
enum class WidgetSizeType {
    SIZE_4X2,
    SIZE_4X4,
}

object WeatherIconPackSerializer : KSerializer<WeatherIconPack> {
    override val descriptor: SerialDescriptor =
        PrimitiveSerialDescriptor("WeatherIconPack", PrimitiveKind.STRING)

    override fun serialize(encoder: Encoder, value: WeatherIconPack) {
        encoder.encodeString(value.name)
    }

    override fun deserialize(decoder: Decoder): WeatherIconPack {
        return when (decoder.decodeString().uppercase()) {
            "METEOCONS_FILL", "VOLUMETRIC", "ANIMATED", "BOLD", "CLASSIC" -> WeatherIconPack.METEOCONS_FILL
            "METEOCONS_LINE", "LINE" -> WeatherIconPack.METEOCONS_LINE
            "BUILTIN_VECTOR" -> WeatherIconPack.BUILTIN_VECTOR
            else -> WeatherIconPack.METEOCONS_FILL
        }
    }
}

@Serializable(with = WeatherIconPackSerializer::class)
enum class WeatherIconPack(
    val labelRu: String,
    val subtitleRu: String,
) {
    METEOCONS_FILL("Объёмные цветные (Meteocons Fill)", "Готовые растровые иконки 128×128 (MIT)"),
    METEOCONS_LINE("Контурные (Meteocons Line)", "Тонкие цветные контуры 128×128 (MIT)"),
    BUILTIN_VECTOR("Встроенные векторные", "Локальные векторные иконки без загрузки"),
}

@Serializable
enum class WidgetBackgroundMode(val labelRu: String) {
    DARK("Тёмный"),
    LIGHT("Светлый"),
    DYNAMIC_WEATHER("По погоде"),
    CUSTOM_COLOR("Свой цвет"),
    IMAGE("Картинка"),
}

@Serializable
enum class BackgroundPreset(
    val labelRu: String,
    val categoryRu: String,
    val mode: WidgetBackgroundMode,
    val topColorArgb: Long,
    val bottomColorArgb: Long,
    val isLight: Boolean = false,
) {
    // Dynamic
    DYNAMIC_WEATHER("По погоде", "Авто", WidgetBackgroundMode.DYNAMIC_WEATHER, 0xFF1A6BE6L, 0xFF53A8FBL),

    // Dark classics
    GRAPHITE("Графит", "Тёмные", WidgetBackgroundMode.DARK, 0xFF1C1C1EL, 0xFF2C2C2EL),
    DEEP_NIGHT("Глубокая ночь", "Тёмные", WidgetBackgroundMode.CUSTOM_COLOR, 0xFF0A1128L, 0xFF1B2A4AL),
    OLED_BLACK("OLED Чёрный", "Тёмные", WidgetBackgroundMode.CUSTOM_COLOR, 0xFF000000L, 0xFF08080AL),
    SLATE_BLUE("Сланцевый синий", "Тёмные", WidgetBackgroundMode.CUSTOM_COLOR, 0xFF1E293BL, 0xFF334155L),

    // Light & glass
    MATTE_WHITE("Белый матовый", "Светлые", WidgetBackgroundMode.LIGHT, 0xFFF5F5F7L, 0xFFE5E7EBL, isLight = true),
    LIGHT_FOG("Светлый туман", "Светлые", WidgetBackgroundMode.CUSTOM_COLOR, 0xFFE2E8F0L, 0xFFCBD5E1L, isLight = true),
    ICE_GLASS("Ледяное стекло", "Светлые", WidgetBackgroundMode.CUSTOM_COLOR, 0xFFD9F0FFL, 0xFFB8E1FFL, isLight = true),
    WARM_SAND("Тёплый песок", "Светлые", WidgetBackgroundMode.CUSTOM_COLOR, 0xFFF5E6D3L, 0xFFE8CEB0L, isLight = true),

    // Gradients
    AURORA("Северное сияние", "Градиенты", WidgetBackgroundMode.CUSTOM_COLOR, 0xFF0F2027L, 0xFF2C7A7BL),
    SUNSET("Закат", "Градиенты", WidgetBackgroundMode.CUSTOM_COLOR, 0xFF4C1D95L, 0xFFEC4899L),
    OCEAN("Океан", "Градиенты", WidgetBackgroundMode.CUSTOM_COLOR, 0xFF0C4A6EL, 0xFF0284C7L),
    PINE_FOREST("Хвойный лес", "Градиенты", WidgetBackgroundMode.CUSTOM_COLOR, 0xFF064E3BL, 0xFF047857L),
    PURPLE_NEON("Фиолетовый неон", "Градиенты", WidgetBackgroundMode.CUSTOM_COLOR, 0xFF2E1065L, 0xFF7C3AEDL),
    CORAL_DAWN("Коралловый рассвет", "Градиенты", WidgetBackgroundMode.CUSTOM_COLOR, 0xFF9A3412L, 0xFFFB7185L),
    ARCTIC("Арктика", "Градиенты", WidgetBackgroundMode.CUSTOM_COLOR, 0xFF1E3A8AL, 0xFF38BDF8L),

    // Custom
    CUSTOM_COLOR("Свой цвет", "Своё", WidgetBackgroundMode.CUSTOM_COLOR, 0xFF1E3A5FL, 0xFF1E3A5FL),
    CUSTOM_IMAGE("Своя картинка", "Своё", WidgetBackgroundMode.IMAGE, 0xFF1C1C1EL, 0xFF1C1C1EL);

    val isGradient: Boolean
        get() = topColorArgb != bottomColorArgb &&
            this != CUSTOM_COLOR &&
            this != CUSTOM_IMAGE
}

@Serializable
data class AppAppearanceSettings(
    val iconPack: WeatherIconPack = WeatherIconPack.METEOCONS_FILL,
    val backgroundPreset: BackgroundPreset = BackgroundPreset.DYNAMIC_WEATHER,
    val customBgColorArgb: Long = 0xFF1E3A5FL,
    val bgOpacityPercent: Int = 92,
    val customImagePath: String? = null,
    val enableAppWeatherAnimation: Boolean = true,
)

@Serializable
enum class WidgetTextColorMode(val labelRu: String) {
    AUTO("Авто"),
    WHITE("Белый"),
    BLACK("Чёрный"),
    CUSTOM("Свой цвет"),
}

@Serializable
data class WidgetConfig(
    val appWidgetId: Int,
    val sizeType: WidgetSizeType = WidgetSizeType.SIZE_4X2,
    val location: CityLocation = CityLocation.MOSCOW,
    val refreshIntervalMinutes: Int = 60, // 15, 30, 60, 120, 0 = manual only
    // Visibility toggles
    val showCityAndTime: Boolean = true,
    val showRefreshButton: Boolean = true,
    val showSettingsButton: Boolean = true,
    val showClockAndDate: Boolean = true, // 4x4
    val showDayNightTemp: Boolean = true,
    val showFeelsLike: Boolean = true,
    val showWind: Boolean = true,
    val showHumidity: Boolean = true,
    val showPressure: Boolean = true,
    val showHourlyForecast: Boolean = true,
    val hourlyCount: Int = 5, // 5 or 6
    val showWeeklyForecast: Boolean = true, // 4x4
    val weeklyCount: Int = 5, // 5 or 7
    // Appearance
    val backgroundMode: WidgetBackgroundMode = WidgetBackgroundMode.DARK,
    val backgroundPreset: BackgroundPreset? = null,
    val customBgColorArgb: Long = 0xFF1E3A5FL,
    val bgOpacityPercent: Int = 88, // 0..100
    val cornerRadiusDp: Int = 20, // 0..28
    val textColorMode: WidgetTextColorMode = WidgetTextColorMode.AUTO,
    val customTextColorArgb: Long = 0xFFFFFFFFL,
    val fontScalePercent: Int = 115, // 90, 100, 115, 130
    val customImagePath: String? = null,
    val iconPack: WeatherIconPack = WeatherIconPack.METEOCONS_FILL,
) {
    fun effectiveBackgroundPreset(): BackgroundPreset = backgroundPreset ?: when (backgroundMode) {
        WidgetBackgroundMode.DARK -> BackgroundPreset.GRAPHITE
        WidgetBackgroundMode.LIGHT -> BackgroundPreset.MATTE_WHITE
        WidgetBackgroundMode.DYNAMIC_WEATHER -> BackgroundPreset.DYNAMIC_WEATHER
        WidgetBackgroundMode.CUSTOM_COLOR -> BackgroundPreset.CUSTOM_COLOR
        WidgetBackgroundMode.IMAGE -> BackgroundPreset.CUSTOM_IMAGE
    }
}

@Serializable
data class WidgetUpdateLogEntry(
    val timestampMillis: Long,
    val widgetId: Int,
    val cityName: String,
    val source: String,
    val httpStatus: Int,
    val success: Boolean,
    val errorMessage: String? = null,
)

@Serializable
data class WeatherAlertSettings(
    val alertsEnabled: Boolean = true,
    val tempChangeEnabled: Boolean = true,
    val tempThresholdC: Int = 5, // 3, 5, 7
    val precipitationEnabled: Boolean = true,
    val quietHoursEnabled: Boolean = true, // 23:00 - 07:00
    val highPriorityAlert: Boolean = false, // IMPORTANCE_HIGH sound + vibration + heads-up
)

@Serializable
data class WeatherAlertState(
    val lastAlertType: String = "",
    val lastAlertTimestampMillis: Long = 0L,
    val lastObservedTempC: Int? = null,
    val lastObservedCondition: WeatherCondition? = null,
    val lastObservedAtMillis: Long = 0L,
    val lastObservedLocationKey: String = "",
)

object WeatherFormatter {
    private val compassPoints = arrayOf("С", "СВ", "В", "ЮВ", "Ю", "ЮЗ", "З", "СЗ")

    fun formatSignedTemp(tempC: Int): String = when {
        tempC > 0 -> "+$tempC°"
        else -> "$tempC°"
    }

    fun hpaToMmHg(hpa: Double): Int = (hpa * 0.750062).roundToInt()

    fun degreesToCompassRu(degrees: Double): String {
        val normalized = ((degrees % 360.0) + 360.0) % 360.0
        val index = ((normalized + 22.5) / 45.0).toInt() % 8
        return compassPoints[index]
    }

    fun yandexWindDirToRu(dir: String?): String = when (dir?.lowercase()) {
        "n" -> "С"
        "ne" -> "СВ"
        "e" -> "В"
        "se" -> "ЮВ"
        "s" -> "Ю"
        "sw" -> "ЮЗ"
        "w" -> "З"
        "nw" -> "СЗ"
        "c" -> "Штиль"
        else -> "СЗ"
    }
}
