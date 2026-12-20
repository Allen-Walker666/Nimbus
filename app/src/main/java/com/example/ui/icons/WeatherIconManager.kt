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
 * Resolves static and animated weather drawable resources across all WeatherIconPack styles,
 * and renders crisp 128x128 bitmaps for notification large icons.
 */
object WeatherIconManager {

    @DrawableRes
    fun staticDrawableRes(
        condition: WeatherCondition,
        pack: WeatherIconPack,
    ): Int = when (pack) {
        WeatherIconPack.VOLUMETRIC, WeatherIconPack.ANIMATED -> condition.iconRes
        WeatherIconPack.LINE -> lineDrawableRes(condition)
        WeatherIconPack.BOLD -> boldDrawableRes(condition)
        WeatherIconPack.CLASSIC -> classicDrawableRes(condition)
    }

    @DrawableRes
    fun animatedDrawableRes(condition: WeatherCondition): Int = when (condition) {
        WeatherCondition.CLEAR_DAY -> R.drawable.avd_w_clear_day
        WeatherCondition.CLEAR_NIGHT -> R.drawable.avd_w_clear_night
        WeatherCondition.PARTLY_CLOUDY_DAY -> R.drawable.avd_w_partly_cloudy_day
        WeatherCondition.PARTLY_CLOUDY_NIGHT -> R.drawable.avd_w_partly_cloudy_night
        WeatherCondition.CLOUDY -> R.drawable.avd_w_cloudy
        WeatherCondition.OVERCAST -> R.drawable.avd_w_overcast
        WeatherCondition.FOG -> R.drawable.avd_w_fog
        WeatherCondition.DRIZZLE, WeatherCondition.RAIN -> R.drawable.avd_w_rain
        WeatherCondition.HEAVY_RAIN -> R.drawable.avd_w_heavy_rain
        WeatherCondition.SNOW -> R.drawable.avd_w_snow
        WeatherCondition.SLEET -> R.drawable.avd_w_sleet
        WeatherCondition.THUNDERSTORM -> R.drawable.avd_w_thunder
    }

    @DrawableRes
    private fun lineDrawableRes(condition: WeatherCondition): Int = when (condition) {
        WeatherCondition.CLEAR_DAY -> R.drawable.ic_wl_clear_day
        WeatherCondition.CLEAR_NIGHT -> R.drawable.ic_wl_clear_night
        WeatherCondition.PARTLY_CLOUDY_DAY -> R.drawable.ic_wl_partly_cloudy_day
        WeatherCondition.PARTLY_CLOUDY_NIGHT -> R.drawable.ic_wl_partly_cloudy_night
        WeatherCondition.CLOUDY -> R.drawable.ic_wl_cloudy
        WeatherCondition.OVERCAST -> R.drawable.ic_wl_overcast
        WeatherCondition.FOG -> R.drawable.ic_wl_fog
        WeatherCondition.DRIZZLE, WeatherCondition.RAIN -> R.drawable.ic_wl_rain
        WeatherCondition.HEAVY_RAIN -> R.drawable.ic_wl_heavy_rain
        WeatherCondition.SNOW -> R.drawable.ic_wl_snow
        WeatherCondition.SLEET -> R.drawable.ic_wl_sleet
        WeatherCondition.THUNDERSTORM -> R.drawable.ic_wl_thunder
    }

    @DrawableRes
    private fun boldDrawableRes(condition: WeatherCondition): Int = when (condition) {
        WeatherCondition.CLEAR_DAY -> R.drawable.ic_wb_clear_day
        WeatherCondition.CLEAR_NIGHT -> R.drawable.ic_wb_clear_night
        WeatherCondition.PARTLY_CLOUDY_DAY -> R.drawable.ic_wb_partly_cloudy_day
        WeatherCondition.PARTLY_CLOUDY_NIGHT -> R.drawable.ic_wb_partly_cloudy_night
        WeatherCondition.CLOUDY -> R.drawable.ic_wb_cloudy
        WeatherCondition.OVERCAST -> R.drawable.ic_wb_overcast
        WeatherCondition.FOG -> R.drawable.ic_wb_fog
        WeatherCondition.DRIZZLE, WeatherCondition.RAIN -> R.drawable.ic_wb_rain
        WeatherCondition.HEAVY_RAIN -> R.drawable.ic_wb_heavy_rain
        WeatherCondition.SNOW -> R.drawable.ic_wb_snow
        WeatherCondition.SLEET -> R.drawable.ic_wb_sleet
        WeatherCondition.THUNDERSTORM -> R.drawable.ic_wb_thunder
    }

    @DrawableRes
    private fun classicDrawableRes(condition: WeatherCondition): Int = when (condition) {
        WeatherCondition.CLEAR_DAY -> R.drawable.ic_wc_clear_day
        WeatherCondition.CLEAR_NIGHT -> R.drawable.ic_wc_clear_night
        WeatherCondition.PARTLY_CLOUDY_DAY -> R.drawable.ic_wc_partly_cloudy_day
        WeatherCondition.PARTLY_CLOUDY_NIGHT -> R.drawable.ic_wc_partly_cloudy_night
        WeatherCondition.CLOUDY -> R.drawable.ic_wc_cloudy
        WeatherCondition.OVERCAST -> R.drawable.ic_wc_overcast
        WeatherCondition.FOG -> R.drawable.ic_wc_fog
        WeatherCondition.DRIZZLE, WeatherCondition.RAIN -> R.drawable.ic_wc_rain
        WeatherCondition.HEAVY_RAIN -> R.drawable.ic_wc_heavy_rain
        WeatherCondition.SNOW -> R.drawable.ic_wc_snow
        WeatherCondition.SLEET -> R.drawable.ic_wc_sleet
        WeatherCondition.THUNDERSTORM -> R.drawable.ic_wc_thunder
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
