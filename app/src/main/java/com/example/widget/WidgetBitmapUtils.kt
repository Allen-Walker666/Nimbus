package com.example.widget

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.BitmapShader
import android.graphics.Canvas
import android.graphics.LinearGradient
import android.graphics.Matrix
import android.graphics.Paint
import android.graphics.RectF
import android.graphics.Shader
import android.os.Build
import android.view.WindowManager
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.graphics.toArgb
import com.example.model.AppAppearanceSettings
import com.example.model.BackgroundPreset
import com.example.model.WeatherCondition
import com.example.model.WidgetBackgroundMode
import com.example.model.WidgetConfig
import com.example.model.WidgetTextColorMode
import java.io.File
import java.time.LocalTime
import kotlin.math.max
import kotlin.math.roundToInt

data class ResolvedWidgetColors(
    val primaryText: Color,
    val secondaryText: Color,
    val dividerColor: Color,
    val cardBaseColor: Color,
    val gradientTopArgb: Int,
    val gradientBottomArgb: Int,
    val isGradientBackground: Boolean = false,
    val scrimOverlayAlpha: Float = 0f,
)

object WidgetAppearanceResolver {

    fun dynamicWeatherGradientArgb(
        condition: WeatherCondition,
        hourOfDay: Int = LocalTime.now().hour,
    ): Pair<Int, Int> {
        val isDawn = hourOfDay in 5..7
        val isSunset = hourOfDay in 18..20
        return when (condition) {
            WeatherCondition.CLEAR_DAY -> when {
                isDawn -> 0xFF283666L.toInt() to 0xFFB8633CL.toInt()
                isSunset -> 0xFF341A52L.toInt() to 0xFFB04A2EL.toInt()
                else -> 0xFF0E4499.toInt() to 0xFF2568B5.toInt()
            }
            WeatherCondition.CLEAR_NIGHT -> 0xFF080F24.toInt() to 0xFF152447.toInt()
            WeatherCondition.PARTLY_CLOUDY_DAY -> when {
                isDawn -> 0xFF2B3F66L.toInt() to 0xFF7D5A52L.toInt()
                isSunset -> 0xFF382852L.toInt() to 0xFF8C4E3BL.toInt()
                else -> 0xFF1B4778.toInt() to 0xFF3B6A9C.toInt()
            }
            WeatherCondition.PARTLY_CLOUDY_NIGHT -> 0xFF111D36.toInt() to 0xFF243759.toInt()
            WeatherCondition.CLOUDY, WeatherCondition.FOG -> 0xFF2A3544.toInt() to 0xFF425163.toInt()
            WeatherCondition.OVERCAST -> 0xFF1E2936.toInt() to 0xFF364556.toInt()
            WeatherCondition.DRIZZLE, WeatherCondition.RAIN, WeatherCondition.SLEET ->
                0xFF182A45.toInt() to 0xFF2E4969.toInt()
            WeatherCondition.HEAVY_RAIN -> 0xFF121F33.toInt() to 0xFF243854.toInt()
            WeatherCondition.SNOW -> 0xFF28415C.toInt() to 0xFF4B6B8A.toInt()
            WeatherCondition.THUNDERSTORM -> 0xFF14152E.toInt() to 0xFF2A264F.toInt()
        }
    }

    fun resolvePresetGradient(
        preset: BackgroundPreset,
        condition: WeatherCondition,
        customBgColorArgb: Long,
        hourOfDay: Int = LocalTime.now().hour,
    ): Pair<Int, Int> = when (preset) {
        BackgroundPreset.DYNAMIC_WEATHER -> dynamicWeatherGradientArgb(condition, hourOfDay)
        BackgroundPreset.CUSTOM_COLOR -> {
            val solid = Color(customBgColorArgb).toArgb()
            solid to solid
        }
        BackgroundPreset.CUSTOM_IMAGE -> {
            val fallback = Color(0xFF1C1C1EL).toArgb()
            fallback to fallback
        }
        else -> preset.topColorArgb.toInt() to preset.bottomColorArgb.toInt()
    }

    fun resolveColors(
        config: WidgetConfig,
        condition: WeatherCondition,
        hourOfDay: Int = LocalTime.now().hour,
    ): ResolvedWidgetColors {
        val alphaFactor = (config.bgOpacityPercent.coerceIn(0, 100) / 100f)
        val preset = config.effectiveBackgroundPreset()
        val (gradTop, gradBottom) = resolvePresetGradient(
            preset = preset,
            condition = condition,
            customBgColorArgb = config.customBgColorArgb,
            hourOfDay = hourOfDay,
        )

        val baseBgColor = Color(gradTop)
        val cardBgWithAlpha = baseBgColor.copy(alpha = alphaFactor)

        val isLightPreset = preset.isLight ||
            (preset == BackgroundPreset.CUSTOM_COLOR && baseBgColor.luminance() > 0.55f)

        val primaryText = when (config.textColorMode) {
            WidgetTextColorMode.WHITE -> Color.White
            WidgetTextColorMode.BLACK -> Color(0xFF141416)
            WidgetTextColorMode.CUSTOM -> Color(config.customTextColorArgb)
            WidgetTextColorMode.AUTO -> {
                if (isLightPreset && config.bgOpacityPercent >= 42) {
                    Color(0xFF141416)
                } else {
                    Color.White
                }
            }
        }

        val secondaryText = primaryText.copy(alpha = 0.78f)
        val dividerColor = primaryText.copy(alpha = 0.24f)

        val isDynamic = preset == BackgroundPreset.DYNAMIC_WEATHER
        val scrimAlpha = if (isDynamic && config.textColorMode != WidgetTextColorMode.BLACK) {
            0.30f
        } else {
            0f
        }

        return ResolvedWidgetColors(
            primaryText = primaryText,
            secondaryText = secondaryText,
            dividerColor = dividerColor,
            cardBaseColor = cardBgWithAlpha,
            gradientTopArgb = gradTop,
            gradientBottomArgb = gradBottom,
            isGradientBackground = preset != BackgroundPreset.CUSTOM_COLOR &&
                preset != BackgroundPreset.CUSTOM_IMAGE &&
                gradTop != gradBottom,
            scrimOverlayAlpha = scrimAlpha,
        )
    }

    fun resolveAppBackgroundColors(
        settings: AppAppearanceSettings,
        condition: WeatherCondition,
        hourOfDay: Int = LocalTime.now().hour,
    ): ResolvedWidgetColors {
        val pseudoConfig = WidgetConfig(
            appWidgetId = 0,
            backgroundMode = settings.backgroundPreset.mode,
            backgroundPreset = settings.backgroundPreset,
            customBgColorArgb = settings.customBgColorArgb,
            bgOpacityPercent = settings.bgOpacityPercent,
            textColorMode = WidgetTextColorMode.AUTO,
            customImagePath = settings.customImagePath,
        )
        return resolveColors(pseudoConfig, condition, hourOfDay)
    }
}

object WidgetBackgroundRenderer {

    /**
     * Renders widget background (solid color, preset gradient, dynamic weather gradient, or user gallery photo)
     * into a rounded-rect ARGB_8888 Bitmap with exact opacity (0..255) so HyperOS 4 launcher
     * cannot strip background color, alpha, or corner radius.
     */
    fun renderBackground(
        context: Context,
        config: WidgetConfig,
        condition: WeatherCondition = WeatherCondition.PARTLY_CLOUDY_DAY,
        widthPx: Int = 320,
        heightPx: Int = 320,
    ): Bitmap? {
        val alphaInt = ((config.bgOpacityPercent.coerceIn(0, 100) / 100f) * 255f).roundToInt()
        if (alphaInt <= 0) return null

        val safeW = widthPx.coerceIn(64, 512)
        val safeH = heightPx.coerceIn(64, 512)
        val radiusPx = (config.cornerRadiusDp.coerceIn(0, 28) * (safeW / 320f))
        val rect = RectF(0f, 0f, safeW.toFloat(), safeH.toFloat())

        val out = Bitmap.createBitmap(safeW, safeH, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(out)
        val paint = Paint(Paint.ANTI_ALIAS_FLAG)
        val preset = config.effectiveBackgroundPreset()

        if (preset == BackgroundPreset.CUSTOM_IMAGE || config.backgroundMode == WidgetBackgroundMode.IMAGE) {
            val path = config.customImagePath
            val source = path?.let { File(it) }
                ?.takeIf { it.exists() }
                ?.let { file ->
                    WidgetBitmapUtils.decodeDownsampledWidgetBitmap(
                        context = context,
                        sourceFile = file,
                        distinctImageCount = 1,
                        maxWidthDp = safeW,
                        maxHeightDp = safeH,
                        config = Bitmap.Config.ARGB_8888,
                    )
                }

            if (source != null) {
                val shader = BitmapShader(source, Shader.TileMode.CLAMP, Shader.TileMode.CLAMP)
                val matrix = Matrix()
                val scale = max(
                    safeW.toFloat() / source.width.toFloat(),
                    safeH.toFloat() / source.height.toFloat(),
                )
                val dx = (safeW - source.width * scale) / 2f
                val dy = (safeH - source.height * scale) / 2f
                matrix.setScale(scale, scale)
                matrix.postTranslate(dx, dy)
                shader.setLocalMatrix(matrix)

                paint.shader = shader
                paint.alpha = alphaInt
                canvas.drawRoundRect(rect, radiusPx, radiusPx, paint)
                source.recycle()
            } else {
                paint.color = Color(0xFF1C1C1E).toArgb()
                paint.alpha = alphaInt
                canvas.drawRoundRect(rect, radiusPx, radiusPx, paint)
            }
            return out
        }

        val (topColor, bottomColor) = WidgetAppearanceResolver.resolvePresetGradient(
            preset = preset,
            condition = condition,
            customBgColorArgb = config.customBgColorArgb,
        )
        if (topColor != bottomColor) {
            paint.shader = LinearGradient(
                0f, 0f, safeW.toFloat(), safeH.toFloat(),
                topColor, bottomColor,
                Shader.TileMode.CLAMP,
            )
        } else {
            paint.color = topColor
        }
        paint.alpha = alphaInt
        canvas.drawRoundRect(rect, radiusPx, radiusPx, paint)

        // Add subtle dark veil under white text for dynamic weather backgrounds so contrast stays sharp
        if (preset == BackgroundPreset.DYNAMIC_WEATHER && config.textColorMode != WidgetTextColorMode.BLACK) {
            val scrimPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                shader = null
                color = 0xFF0A1224.toInt()
                alpha = (alphaInt * 0.30f).roundToInt().coerceIn(0, 95)
            }
            canvas.drawRoundRect(rect, radiusPx, radiusPx, scrimPaint)
        }

        return out
    }
}

object WidgetBitmapUtils {

    fun calculateWidgetMemoryCapBytes(context: Context): Long {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
            val bounds = context.getSystemService(WindowManager::class.java)?.currentWindowMetrics?.bounds
            if (bounds != null && bounds.width() > 0 && bounds.height() > 0) {
                return 6L * bounds.width().toLong() * bounds.height().toLong()
            }
        }
        val dm = context.resources.displayMetrics
        return 6L * dm.widthPixels.toLong() * dm.heightPixels.toLong()
    }

    fun decodeDownsampledWidgetBitmap(
        context: Context,
        sourceFile: File,
        distinctImageCount: Int = 1,
        maxWidthDp: Int = 320,
        maxHeightDp: Int = 320,
        config: Bitmap.Config = Bitmap.Config.ARGB_8888,
    ): Bitmap? {
        if (!sourceFile.exists()) return null
        val density = context.resources.displayMetrics.density
        val targetWidthPx = max(1, (maxWidthDp * density).roundToInt())
        val targetHeightPx = max(1, (maxHeightDp * density).roundToInt())
        val requestedBytesPerPixel = when (config) {
            Bitmap.Config.ALPHA_8 -> 1L
            Bitmap.Config.RGB_565 -> 2L
            else -> 4L
        }
        val perImageCapBytes = calculateWidgetMemoryCapBytes(context) / max(1, distinctImageCount)
        val bounds = BitmapFactory.Options().apply {
            inJustDecodeBounds = true
            inPreferredConfig = config
        }
        BitmapFactory.decodeFile(sourceFile.absolutePath, bounds)
        if (bounds.outWidth <= 0 || bounds.outHeight <= 0) return null

        val bytesPerPixel = if (bounds.outConfig != null && bounds.outConfig != config) {
            4L
        } else {
            requestedBytesPerPixel
        }
        var sampleSize = 1
        while (
            (bounds.outWidth / (sampleSize * 2) >= targetWidthPx &&
                bounds.outHeight / (sampleSize * 2) >= targetHeightPx) ||
                (bounds.outWidth / sampleSize > targetWidthPx * 2) ||
                (bounds.outHeight / sampleSize > targetHeightPx * 2)
        ) {
            sampleSize *= 2
        }
        while (
            max(1, bounds.outWidth / sampleSize).toLong() *
                max(1, bounds.outHeight / sampleSize).toLong() *
                bytesPerPixel > perImageCapBytes
        ) {
            sampleSize *= 2
        }
        val opts = BitmapFactory.Options().apply {
            inSampleSize = sampleSize
            inPreferredConfig = config
        }
        return BitmapFactory.decodeFile(sourceFile.absolutePath, opts)
    }
}
