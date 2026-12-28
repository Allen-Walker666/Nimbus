package com.example.ui.icons

import android.content.Context
import android.graphics.Bitmap
import android.graphics.Canvas
import androidx.annotation.DrawableRes
import androidx.core.content.ContextCompat
import com.example.R
import com.example.model.WeatherCondition
import com.example.model.WeatherIconPack

/**
 * Resolves static Meteocons (128x128 PNG in drawable-nodpi) and built-in vector weather drawables
 * across the 3 supported WeatherIconPack styles, and renders 128x128 bitmaps for notifications.
 */
object WeatherIconManager {

    @DrawableRes
    fun staticDrawableRes(
        condition: WeatherCondition,
        pack: WeatherIconPack,
    ): Int = when (pack) {
        WeatherIconPack.METEOCONS_FILL -> meteoconsFillRes(condition)
        WeatherIconPack.METEOCONS_LINE -> meteoconsLineRes(condition)
        WeatherIconPack.BUILTIN_VECTOR -> condition.iconRes
    }

    @DrawableRes
    private fun meteoconsFillRes(condition: WeatherCondition): Int = when (condition) {
        WeatherCondition.CLEAR_DAY -> R.drawable.ic_mc_fill_clear_day
        WeatherCondition.CLEAR_NIGHT -> R.drawable.ic_mc_fill_clear_night
        WeatherCondition.PARTLY_CLOUDY_DAY -> R.drawable.ic_mc_fill_partly_cloudy_day
        WeatherCondition.PARTLY_CLOUDY_NIGHT -> R.drawable.ic_mc_fill_partly_cloudy_night
        WeatherCondition.CLOUDY -> R.drawable.ic_mc_fill_cloudy
        WeatherCondition.OVERCAST -> R.drawable.ic_mc_fill_overcast
        WeatherCondition.FOG -> R.drawable.ic_mc_fill_fog
        WeatherCondition.DRIZZLE -> R.drawable.ic_mc_fill_drizzle
        WeatherCondition.RAIN -> R.drawable.ic_mc_fill_rain
        WeatherCondition.HEAVY_RAIN -> R.drawable.ic_mc_fill_heavy_rain
        WeatherCondition.SNOW -> R.drawable.ic_mc_fill_snow
        WeatherCondition.SLEET -> R.drawable.ic_mc_fill_sleet
        WeatherCondition.THUNDERSTORM -> R.drawable.ic_mc_fill_thunder
    }

    @DrawableRes
    private fun meteoconsLineRes(condition: WeatherCondition): Int = when (condition) {
        WeatherCondition.CLEAR_DAY -> R.drawable.ic_mc_line_clear_day
        WeatherCondition.CLEAR_NIGHT -> R.drawable.ic_mc_line_clear_night
        WeatherCondition.PARTLY_CLOUDY_DAY -> R.drawable.ic_mc_line_partly_cloudy_day
        WeatherCondition.PARTLY_CLOUDY_NIGHT -> R.drawable.ic_mc_line_partly_cloudy_night
        WeatherCondition.CLOUDY -> R.drawable.ic_mc_line_cloudy
        WeatherCondition.OVERCAST -> R.drawable.ic_mc_line_overcast
        WeatherCondition.FOG -> R.drawable.ic_mc_line_fog
        WeatherCondition.DRIZZLE -> R.drawable.ic_mc_line_drizzle
        WeatherCondition.RAIN -> R.drawable.ic_mc_line_rain
        WeatherCondition.HEAVY_RAIN -> R.drawable.ic_mc_line_heavy_rain
        WeatherCondition.SNOW -> R.drawable.ic_mc_line_snow
        WeatherCondition.SLEET -> R.drawable.ic_mc_line_sleet
        WeatherCondition.THUNDERSTORM -> R.drawable.ic_mc_line_thunder
    }

    fun renderIconBitmap(
        context: Context,
        condition: WeatherCondition,
        pack: WeatherIconPack,
        sizePx: Int = 128,
    ): Bitmap? {
        val resId = staticDrawableRes(condition, pack)
        val drawable = ContextCompat.getDrawable(context, resId)?.mutate() ?: return null
        val safeSize = sizePx.coerceIn(48, 256)
        val bitmap = Bitmap.createBitmap(safeSize, safeSize, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(bitmap)
        drawable.setBounds(0, 0, safeSize, safeSize)
        drawable.draw(canvas)
        return bitmap
    }
}
