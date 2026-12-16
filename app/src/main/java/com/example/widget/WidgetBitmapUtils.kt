package com.example.widget

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.BitmapShader
import android.graphics.Canvas
import android.graphics.LinearGradient
import android.graphics.Paint
import android.graphics.RectF
import android.graphics.Shader
import android.os.Build
import android.view.WindowManager
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance
import com.example.model.WeatherCondition
import com.example.model.WidgetBackgroundMode
import com.example.model.WidgetConfig
import com.example.model.WidgetTextColorMode
import java.io.File
import kotlin.math.max
import kotlin.math.roundToInt

data class ResolvedWidgetColors(
    val primaryText: Color,
    val secondaryText: Color,
    val dividerColor: Color,
    val cardBaseColor: Color,
    val gradientTopArgb: Int,
    val gradientBottomArgb: Int,
)

object WidgetAppearanceResolver {

    fun dynamicWeatherGradientArgb(condition: WeatherCondition): Pair<Int, Int> = when (condition) {
        WeatherCondition.CLEAR_DAY -> 0xFF1A6BE6.toInt() to 0xFF53A8FB.toInt()
        WeatherCondition.CLEAR_NIGHT -> 0xFF0E1B38.toInt() to 0xFF203664.toInt()
        WeatherCondition.PARTLY_CLOUDY_DAY -> 0xFF2B67AA.toInt() to 0xFF6BA2D9.toInt()
        WeatherCondition.PARTLY_CLOUDY_NIGHT -> 0xFF1A2847.toInt() to 0xFF344A73.toInt()
        WeatherCondition.CLOUDY, WeatherCondition.FOG -> 0xFF475569.toInt() to 0xFF6B7C93.toInt()
        WeatherCondition.DRIZZLE, WeatherCondition.RAIN, WeatherCondition.SLEET ->
            0xFF2B4366.toInt() to 0xFF4B698F.toInt()
        WeatherCondition.SNOW -> 0xFF4B6D91.toInt() to 0xFF83A7CA.toInt()
        WeatherCondition.THUNDERSTORM -> 0xFF1F233D.toInt() to 0xFF3E3B66.toInt()
    }

    fun resolveColors(
        config: WidgetConfig,
        condition: WeatherCondition,
    ): ResolvedWidgetColors {
        val alphaFactor = (config.bgOpacityPercent.coerceIn(0, 100) / 100f)
        val (gradTop, gradBottom) = dynamicWeatherGradientArgb(condition)

        val baseBgColor = when (config.backgroundMode) {
            WidgetBackgroundMode.DARK -> Color(0xFF1C1C1E)
            WidgetBackgroundMode.LIGHT -> Color(0xFFF5F5F7)
            WidgetBackgroundMode.DYNAMIC_WEATHER -> Color(gradTop)
            WidgetBackgroundMode.CUSTOM_COLOR -> Color(config.customBgColorArgb)
            WidgetBackgroundMode.IMAGE -> Color(0xFF1C1C1E)
        }

        val cardBgWithAlpha = baseBgColor.copy(alpha = alphaFactor)

        val primaryText = when (config.textColorMode) {
            WidgetTextColorMode.WHITE -> Color.White
            WidgetTextColorMode.BLACK -> Color(0xFF141416)
            WidgetTextColorMode.CUSTOM -> Color(config.customTextColorArgb)
            WidgetTextColorMode.AUTO -> {
                when (config.backgroundMode) {
                    WidgetBackgroundMode.LIGHT ->
                        if (config.bgOpacityPercent >= 40) Color(0xFF141416) else Color.White
                    WidgetBackgroundMode.CUSTOM_COLOR ->
                        if (config.bgOpacityPercent >= 45 && baseBgColor.luminance() > 0.55f) {
                            Color(0xFF141416)
                        } else {
                            Color.White
                        }
                    WidgetBackgroundMode.DARK,
                    WidgetBackgroundMode.DYNAMIC_WEATHER,
                    WidgetBackgroundMode.IMAGE -> Color.White
                }
            }
        }

        val secondaryText = primaryText.copy(alpha = 0.76f)
        val dividerColor = primaryText.copy(alpha = 0.22f)

        return ResolvedWidgetColors(
            primaryText = primaryText,
            secondaryText = secondaryText,
            dividerColor = dividerColor,
            cardBaseColor = cardBgWithAlpha,
            gradientTopArgb = gradTop,
            gradientBottomArgb = gradBottom,
        )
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
        maxHeightDp: Int = 240,
        config: Bitmap.Config = Bitmap.Config.RGB_565,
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

    /**
     * Pre-renders background bitmap (Dynamic weather gradient or user gallery photo)
     * with exact opacity and rounded corners before provideContent so RemoteViews memory stays tiny.
     */
    fun prepareWidgetBackgroundBitmap(
        context: Context,
        config: WidgetConfig,
        condition: WeatherCondition,
        is4x4: Boolean,
    ): Bitmap? {
        val opacityAlpha = ((config.bgOpacityPercent.coerceIn(0, 100) / 100f) * 255f).roundToInt()
        if (opacityAlpha <= 0) return null

        val density = context.resources.displayMetrics.density
        val radiusPx = config.cornerRadiusDp * density * 0.6f

        return when (config.backgroundMode) {
            WidgetBackgroundMode.DYNAMIC_WEATHER -> {
                val (topColor, bottomColor) = WidgetAppearanceResolver.dynamicWeatherGradientArgb(condition)
                val w = 240
                val h = if (is4x4) 240 else 130
                val out = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888)
                val canvas = Canvas(out)
                val paint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                    shader = LinearGradient(
                        0f, 0f, w.toFloat(), h.toFloat(),
                        topColor, bottomColor,
                        Shader.TileMode.CLAMP,
                    )
                    alpha = opacityAlpha
                }
                val r = (config.cornerRadiusDp / 28f) * 24f
                canvas.drawRoundRect(RectF(0f, 0f, w.toFloat(), h.toFloat()), r, r, paint)
                out
            }

            WidgetBackgroundMode.IMAGE -> {
                val path = config.customImagePath ?: return null
                val file = File(path)
                val decoded = decodeDownsampledWidgetBitmap(
                    context = context,
                    sourceFile = file,
                    distinctImageCount = 1,
                    maxWidthDp = 320,
                    maxHeightDp = if (is4x4) 320 else 180,
                    config = Bitmap.Config.ARGB_8888,
                ) ?: return null

                if (opacityAlpha >= 255 && config.cornerRadiusDp == 0) {
                    return decoded
                }

                val out = Bitmap.createBitmap(decoded.width, decoded.height, Bitmap.Config.ARGB_8888)
                val canvas = Canvas(out)
                val paint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                    shader = BitmapShader(decoded, Shader.TileMode.CLAMP, Shader.TileMode.CLAMP)
                    alpha = opacityAlpha
                }
                val corner = (radiusPx * (decoded.width.toFloat() / (320f * density))).coerceAtLeast(0f)
                canvas.drawRoundRect(
                    RectF(0f, 0f, decoded.width.toFloat(), decoded.height.toFloat()),
                    corner,
                    corner,
                    paint,
                )
                decoded.recycle()
                out
            }

            else -> null
        }
    }
}
