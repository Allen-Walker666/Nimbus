package com.example

import com.example.model.WeatherCondition
import com.example.model.WeatherFormatter
import com.example.model.WidgetBackgroundMode
import com.example.model.WidgetConfig
import com.example.model.WidgetTextColorMode
import com.example.widget.WidgetAppearanceResolver
import androidx.compose.ui.graphics.Color
import org.junit.Assert.assertEquals
import org.junit.Test

class ExampleUnitTest {

    @Test
    fun hpaToMmHg_convertsAccurately() {
        assertEquals(760, WeatherFormatter.hpaToMmHg(1013.25))
        assertEquals(733, WeatherFormatter.hpaToMmHg(977.25))
    }

    @Test
    fun windDegrees_convertsToRussianCompass() {
        assertEquals("С", WeatherFormatter.degreesToCompassRu(0.0))
        assertEquals("СВ", WeatherFormatter.degreesToCompassRu(45.0))
        assertEquals("В", WeatherFormatter.degreesToCompassRu(90.0))
        assertEquals("ЮВ", WeatherFormatter.degreesToCompassRu(135.0))
        assertEquals("Ю", WeatherFormatter.degreesToCompassRu(180.0))
        assertEquals("ЮЗ", WeatherFormatter.degreesToCompassRu(225.0))
        assertEquals("З", WeatherFormatter.degreesToCompassRu(270.0))
        assertEquals("СЗ", WeatherFormatter.degreesToCompassRu(315.0))
        assertEquals("С", WeatherFormatter.degreesToCompassRu(359.0))
    }

    @Test
    fun signedTemp_formatsWithPlusMinusZero() {
        assertEquals("+4°", WeatherFormatter.formatSignedTemp(4))
        assertEquals("0°", WeatherFormatter.formatSignedTemp(0))
        assertEquals("-12°", WeatherFormatter.formatSignedTemp(-12))
    }

    @Test
    fun wmoAndYandexConditions_mapCorrectly() {
        assertEquals(WeatherCondition.CLEAR_DAY, WeatherCondition.fromWmoCode(0, true))
        assertEquals(WeatherCondition.CLEAR_NIGHT, WeatherCondition.fromWmoCode(0, false))
        assertEquals(WeatherCondition.THUNDERSTORM, WeatherCondition.fromWmoCode(95, true))
        assertEquals(WeatherCondition.RAIN, WeatherCondition.fromYandexCondition("moderate-rain", true))
        assertEquals(WeatherCondition.SNOW, WeatherCondition.fromYandexCondition("light-snow", false))
    }

    @Test
    fun widgetAppearanceResolver_handlesAutoTextAndOpacity() {
        val lightConfig = WidgetConfig(
            appWidgetId = 1,
            backgroundMode = WidgetBackgroundMode.LIGHT,
            bgOpacityPercent = 90,
            textColorMode = WidgetTextColorMode.AUTO,
        )
        val lightColors = WidgetAppearanceResolver.resolveColors(lightConfig, WeatherCondition.CLEAR_DAY)
        assertEquals(Color(0xFF141416), lightColors.primaryText)

        val transparentLightConfig = lightConfig.copy(bgOpacityPercent = 15)
        val transparentColors = WidgetAppearanceResolver.resolveColors(transparentLightConfig, WeatherCondition.CLEAR_DAY)
        assertEquals(Color.White, transparentColors.primaryText)
    }

    @Test
    fun updateManager_comparesSemanticVersionsAccurately() {
        assertEquals("1.0.1", com.nimbus.weather.updater.UpdateManager.normalizeVersion("v1.0.1"))
        assertEquals("2.1.0", com.nimbus.weather.updater.UpdateManager.normalizeVersion("V2.1.0-beta1"))
        assertEquals(true, com.nimbus.weather.updater.UpdateManager.isNewerVersion("v1.0.1", "1.0.0"))
        assertEquals(true, com.nimbus.weather.updater.UpdateManager.isNewerVersion("1.1.0", "1.0.9"))
        assertEquals(false, com.nimbus.weather.updater.UpdateManager.isNewerVersion("v1.0.0", "1.0.0"))
        assertEquals(false, com.nimbus.weather.updater.UpdateManager.isNewerVersion("0.9.9", "1.0.0"))
    }

    @Test
    fun updateManager_parsesRussianChangelogBullets() {
        val raw = """
            ### Что нового в v1.0.12
            - chore: обновление [skip ci]
            - feat: добавлены наборы иконок погоды
            * fix(widget): исправлен отступ заголовка
            - **Full Changelog**: https://github.com/Allen-Walker666/Nimbus/compare/v1.0.11...v1.0.12
            - compare/v1.0.11...v1.0.12
        """.trimIndent()
        val bullets = com.nimbus.weather.updater.UpdateManager.parseChangelogBullets(raw)
        assertEquals(
            listOf(
                "Добавлены наборы иконок погоды",
                "Исправлен отступ заголовка",
            ),
            bullets,
        )
    }

    @Test
    fun weatherIconPack_migratesLegacyValues() {
        val json = kotlinx.serialization.json.Json { ignoreUnknownKeys = true }
        assertEquals(
            com.example.model.WeatherIconPack.METEOCONS_FILL,
            json.decodeFromString(com.example.model.WeatherIconPack.serializer(), "\"VOLUMETRIC\""),
        )
        assertEquals(
            com.example.model.WeatherIconPack.METEOCONS_FILL,
            json.decodeFromString(com.example.model.WeatherIconPack.serializer(), "\"ANIMATED\""),
        )
        assertEquals(
            com.example.model.WeatherIconPack.METEOCONS_LINE,
            json.decodeFromString(com.example.model.WeatherIconPack.serializer(), "\"LINE\""),
        )
        assertEquals(
            com.example.model.WeatherIconPack.BUILTIN_VECTOR,
            json.decodeFromString(com.example.model.WeatherIconPack.serializer(), "\"BUILTIN_VECTOR\""),
        )
    }

    @Test
    fun dynamicWeather_appliesDarkContrastScrim() {
        val dynamicConfig = WidgetConfig(
            appWidgetId = 7,
            backgroundMode = WidgetBackgroundMode.DYNAMIC_WEATHER,
            bgOpacityPercent = 85,
            textColorMode = WidgetTextColorMode.AUTO,
        )
        val resolved = WidgetAppearanceResolver.resolveColors(dynamicConfig, WeatherCondition.FOG, hourOfDay = 13)
        assertEquals(Color.White, resolved.primaryText)
        assertEquals(0.30f, resolved.scrimOverlayAlpha, 0.001f)
    }
}
