package com.example.ui.components

import androidx.compose.foundation.Image
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.painterResource
import com.example.model.WeatherCondition
import com.example.model.WeatherIconPack
import com.example.ui.icons.WeatherIconManager

/**
 * Unified Compose weather icon renderer backed by crisp Meteocons 128x128 PNGs
 * and built-in vector fallbacks, with no colorFilter applied.
 */
@Composable
fun WeatherIconView(
    condition: WeatherCondition,
    iconPack: WeatherIconPack,
    modifier: Modifier = Modifier,
    contentDescription: String? = condition.titleRu,
) {
    Image(
        painter = painterResource(WeatherIconManager.staticDrawableRes(condition, iconPack)),
        contentDescription = contentDescription,
        contentScale = ContentScale.Fit,
        modifier = modifier,
    )
}
