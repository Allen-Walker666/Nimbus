package com.example.ui.components

import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.rotate
import com.example.model.WeatherCondition
import kotlin.math.PI
import kotlin.math.sin
import kotlin.random.Random

private data class ParticleSeed(
    val xFrac: Float,
    val yOffset: Float,
    val speed: Float,
    val size: Float,
    val alpha: Float,
)

/**
 * Lightweight Jetpack Compose Canvas atmospheric background animation layer
 * matching the active weather condition. Can be disabled in settings to save battery.
 */
@Composable
fun WeatherAnimationOverlay(
    condition: WeatherCondition,
    enabled: Boolean,
    modifier: Modifier = Modifier,
) {
    if (!enabled) return

    val transition = rememberInfiniteTransition(label = "app_weather_overlay")
    val continuous by transition.animateFloat(
        initialValue = 0f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(tween(8000, easing = LinearEasing)),
        label = "continuous_clock",
    )
    val breath by transition.animateFloat(
        initialValue = 0f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(
            tween(4200, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Reverse,
        ),
        label = "ambient_breath",
    )
    val fastClock by transition.animateFloat(
        initialValue = 0f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(tween(1400, easing = LinearEasing)),
        label = "fast_clock",
    )

    val rainSeeds = remember {
        val rng = Random(42)
        List(56) {
            ParticleSeed(
                xFrac = rng.nextFloat(),
                yOffset = rng.nextFloat(),
                speed = 0.8f + rng.nextFloat() * 0.9f,
                size = 18f + rng.nextFloat() * 26f,
                alpha = 0.16f + rng.nextFloat() * 0.28f,
            )
        }
    }
    val snowSeeds = remember {
        val rng = Random(99)
        List(38) {
            ParticleSeed(
                xFrac = rng.nextFloat(),
                yOffset = rng.nextFloat(),
                speed = 0.6f + rng.nextFloat() * 0.8f,
                size = 2.5f + rng.nextFloat() * 5.0f,
                alpha = 0.22f + rng.nextFloat() * 0.45f,
            )
        }
    }
    val starSeeds = remember {
        val rng = Random(7)
        List(44) {
            ParticleSeed(
                xFrac = rng.nextFloat(),
                yOffset = rng.nextFloat() * 0.68f,
                speed = 0.5f + rng.nextFloat() * 2.5f,
                size = 1.4f + rng.nextFloat() * 2.4f,
                alpha = 0.25f + rng.nextFloat() * 0.6f,
            )
        }
    }

    Canvas(modifier = modifier.fillMaxSize()) {
        val w = size.width
        val h = size.height

        when (condition) {
            WeatherCondition.CLEAR_DAY -> {
                val origin = Offset(w * 0.86f, h * 0.06f)
                val pulseRadius = w * (0.62f + breath * 0.08f)
                drawCircle(
                    brush = Brush.radialGradient(
                        colors = listOf(
                            Color(0x44FFE082),
                            Color(0x18FFCA28),
                            Color.Transparent,
                        ),
                        center = origin,
                        radius = pulseRadius,
                    ),
                    radius = pulseRadius,
                    center = origin,
                )
                rotate(degrees = continuous * 36f, pivot = origin) {
                    for (i in 0 until 7) {
                        val angleRad = (i * 22.0 + 110.0) * PI / 180.0
                        val end = Offset(
                            origin.x + (kotlin.math.cos(angleRad) * w * 0.95f).toFloat(),
                            origin.y + (kotlin.math.sin(angleRad) * w * 0.95f).toFloat(),
                        )
                        drawLine(
                            brush = Brush.linearGradient(
                                colors = listOf(Color(0x28FFF3A1), Color.Transparent),
                                start = origin,
                                end = end,
                            ),
                            start = origin,
                            end = end,
                            strokeWidth = 34f,
                            cap = StrokeCap.Round,
                        )
                    }
                }
            }

            WeatherCondition.CLEAR_NIGHT -> {
                starSeeds.forEach { star ->
                    val twinkle = (0.5f + 0.5f * sin(continuous * 2f * PI * star.speed + star.yOffset * 10f)).toFloat()
                    drawCircle(
                        color = Color.White.copy(alpha = (star.alpha * twinkle).coerceIn(0.08f, 0.85f)),
                        radius = star.size,
                        center = Offset(star.xFrac * w, star.yOffset * h),
                    )
                }
                // Rare shooting star across upper sky
                if (continuous in 0.72f..0.82f) {
                    val t = (continuous - 0.72f) / 0.10f
                    val startX = w * (0.15f + t * 0.65f)
                    val startY = h * (0.08f + t * 0.22f)
                    drawLine(
                        brush = Brush.linearGradient(
                            colors = listOf(Color.Transparent, Color.White.copy(alpha = 0.75f * (1f - t))),
                            start = Offset(startX - 95f, startY - 34f),
                            end = Offset(startX, startY),
                        ),
                        start = Offset(startX - 95f, startY - 34f),
                        end = Offset(startX, startY),
                        strokeWidth = 2.6f,
                        cap = StrokeCap.Round,
                    )
                }
            }

            WeatherCondition.PARTLY_CLOUDY_DAY,
            WeatherCondition.PARTLY_CLOUDY_NIGHT,
            WeatherCondition.CLOUDY,
            WeatherCondition.OVERCAST -> {
                val cloudAlpha = when (condition) {
                    WeatherCondition.OVERCAST -> 0.13f
                    WeatherCondition.CLOUDY -> 0.11f
                    else -> 0.08f
                }
                if (condition == WeatherCondition.PARTLY_CLOUDY_DAY) {
                    drawCircle(
                        brush = Brush.radialGradient(
                            colors = listOf(Color(0x28FFE082), Color.Transparent),
                            center = Offset(w * 0.84f, h * 0.08f),
                            radius = w * 0.45f,
                        ),
                        radius = w * 0.45f,
                        center = Offset(w * 0.84f, h * 0.08f),
                    )
                }
                val clouds = listOf(
                    Triple(0.14f, 0.34f, 0.2f),
                    Triple(0.32f, 0.46f, 0.65f),
                    Triple(0.56f, 0.38f, 0.4f),
                )
                clouds.forEach { (yFrac, rFrac, offset) ->
                    val phase = (continuous + offset) % 1f
                    val cx = -w * 0.3f + phase * w * 1.6f
                    val cy = h * yFrac
                    val r = w * rFrac
                    drawCircle(
                        brush = Brush.radialGradient(
                            colors = listOf(Color.White.copy(alpha = cloudAlpha), Color.Transparent),
                            center = Offset(cx, cy),
                            radius = r,
                        ),
                        radius = r,
                        center = Offset(cx, cy),
                    )
                }
            }

            WeatherCondition.DRIZZLE,
            WeatherCondition.RAIN,
            WeatherCondition.HEAVY_RAIN,
            WeatherCondition.THUNDERSTORM -> {
                val count = when (condition) {
                    WeatherCondition.HEAVY_RAIN, WeatherCondition.THUNDERSTORM -> rainSeeds.size
                    WeatherCondition.RAIN -> 36
                    else -> 20
                }
                val slant = if (condition == WeatherCondition.HEAVY_RAIN) 18f else 11f
                for (i in 0 until count) {
                    val drop = rainSeeds[i]
                    val phase = (fastClock * drop.speed + drop.yOffset) % 1f
                    val x = drop.xFrac * w - phase * 65f
                    val y = -40f + phase * (h + 80f)
                    drawLine(
                        color = Color(0xFFB3E5FC).copy(alpha = drop.alpha),
                        start = Offset(x, y),
                        end = Offset(x - slant, y + drop.size),
                        strokeWidth = if (condition == WeatherCondition.HEAVY_RAIN) 2.2f else 1.5f,
                        cap = StrokeCap.Round,
                    )
                }
                // Soft background lightning flash during thunderstorm
                if (condition == WeatherCondition.THUNDERSTORM) {
                    val flash = when {
                        continuous in 0.14f..0.158f -> 0.24f
                        continuous in 0.165f..0.18f -> 0.16f
                        continuous in 0.68f..0.695f -> 0.20f
                        else -> 0f
                    }
                    if (flash > 0f) {
                        drawRect(color = Color(0xFFE0E7FF).copy(alpha = flash))
                    }
                }
            }

            WeatherCondition.SNOW, WeatherCondition.SLEET -> {
                snowSeeds.forEach { flake ->
                    val phase = (continuous * flake.speed + flake.yOffset) % 1f
                    val sway = sin(phase * 4f * PI + flake.xFrac * 10f).toFloat() * 20f
                    val x = flake.xFrac * w + sway
                    val y = -20f + phase * (h + 40f)
                    drawCircle(
                        color = Color.White.copy(alpha = flake.alpha),
                        radius = flake.size,
                        center = Offset(x, y),
                    )
                }
                if (condition == WeatherCondition.SLEET) {
                    for (i in 0 until 18) {
                        val drop = rainSeeds[i]
                        val phase = (fastClock * drop.speed + drop.yOffset) % 1f
                        val x = drop.xFrac * w - phase * 45f
                        val y = -30f + phase * (h + 60f)
                        drawLine(
                            color = Color(0xFFBAE6FD).copy(alpha = drop.alpha * 0.85f),
                            start = Offset(x, y),
                            end = Offset(x - 10f, y + drop.size * 0.8f),
                            strokeWidth = 1.4f,
                            cap = StrokeCap.Round,
                        )
                    }
                }
            }

            WeatherCondition.FOG -> {
                val fogBands = listOf(0.46f to 0.0f, 0.64f to 0.45f, 0.82f to 0.2f)
                fogBands.forEach { (yFrac, phaseOff) ->
                    val drift = sin((continuous + phaseOff) * 2f * PI).toFloat() * (w * 0.08f)
                    drawRect(
                        brush = Brush.verticalGradient(
                            colors = listOf(
                                Color.Transparent,
                                Color(0xFFE2E8F0).copy(alpha = 0.14f + breath * 0.04f),
                                Color.Transparent,
                            ),
                            startY = h * (yFrac - 0.12f),
                            endY = h * (yFrac + 0.12f),
                        ),
                        topLeft = Offset(-w * 0.1f + drift, h * (yFrac - 0.12f)),
                        size = androidx.compose.ui.geometry.Size(w * 1.2f, h * 0.24f),
                    )
                }
            }
        }
    }
}
