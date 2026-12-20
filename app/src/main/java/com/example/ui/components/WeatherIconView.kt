package com.example.ui.components

import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import com.example.model.WeatherCondition
import com.example.model.WeatherIconPack
import com.example.ui.icons.WeatherIconManager
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin

/**
 * Unified Compose weather icon renderer supporting all 5 WeatherIconPack styles.
 * For ANIMATED pack, renders smooth lightweight Jetpack Compose Canvas animations
 * without applying any colorFilter to weather icons.
 */
@Composable
fun WeatherIconView(
    condition: WeatherCondition,
    iconPack: WeatherIconPack,
    modifier: Modifier = Modifier,
    contentDescription: String? = condition.titleRu,
) {
    if (iconPack == WeatherIconPack.ANIMATED) {
        AnimatedCanvasWeatherIcon(
            condition = condition,
            modifier = modifier.then(
                if (contentDescription != null) {
                    Modifier.semantics { this.contentDescription = contentDescription }
                } else {
                    Modifier
                }
            ),
        )
    } else {
        Image(
            painter = painterResource(WeatherIconManager.staticDrawableRes(condition, iconPack)),
            contentDescription = contentDescription,
            modifier = modifier,
        )
    }
}

@Composable
private fun AnimatedCanvasWeatherIcon(
    condition: WeatherCondition,
    modifier: Modifier = Modifier,
) {
    val transition = rememberInfiniteTransition(label = "weather_icon_anim")
    val spin by transition.animateFloat(
        initialValue = 0f,
        targetValue = 360f,
        animationSpec = infiniteRepeatable(tween(11000, easing = LinearEasing)),
        label = "sun_spin",
    )
    val sway by transition.animateFloat(
        initialValue = -1f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(
            tween(2400, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Reverse,
        ),
        label = "cloud_sway",
    )
    val dropProgress by transition.animateFloat(
        initialValue = 0f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(tween(900, easing = LinearEasing)),
        label = "rain_drop",
    )
    val snowProgress by transition.animateFloat(
        initialValue = 0f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(tween(2400, easing = LinearEasing)),
        label = "snow_fall",
    )
    val twinkle by transition.animateFloat(
        initialValue = 0.35f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(
            tween(1500, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Reverse,
        ),
        label = "star_twinkle",
    )
    val boltCycle by transition.animateFloat(
        initialValue = 0f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(tween(2800, easing = LinearEasing)),
        label = "bolt_flash",
    )

    Canvas(modifier = modifier) {
        val w = size.width
        val h = size.height
        val s = minOf(w, h)
        when (condition) {
            WeatherCondition.CLEAR_DAY -> drawAnimatedSun(Offset(w / 2f, h / 2f), s * 0.25f, spin, s)
            WeatherCondition.CLEAR_NIGHT -> drawAnimatedMoon(Offset(w * 0.48f, h * 0.52f), s, twinkle)
            WeatherCondition.PARTLY_CLOUDY_DAY -> {
                drawAnimatedSun(Offset(w * 0.64f, h * 0.34f), s * 0.16f, spin, s * 0.68f)
                drawCloudShape(
                    offsetX = sway * s * 0.04f,
                    centerY = h * 0.58f,
                    scale = s,
                    topColor = Color(0xFFFFFFFF),
                    bottomColor = Color(0xFFCBD5E1),
                )
            }
            WeatherCondition.PARTLY_CLOUDY_NIGHT -> {
                drawAnimatedMoon(Offset(w * 0.66f, h * 0.32f), s * 0.62f, twinkle)
                drawCloudShape(
                    offsetX = sway * s * 0.04f,
                    centerY = h * 0.60f,
                    scale = s,
                    topColor = Color(0xFFE2E8F0),
                    bottomColor = Color(0xFF94A3B8),
                )
            }
            WeatherCondition.CLOUDY -> {
                drawCloudShape(
                    offsetX = sway * s * 0.05f,
                    centerY = h * 0.54f,
                    scale = s,
                    topColor = Color(0xFFFFFFFF),
                    bottomColor = Color(0xFFCBD5E1),
                )
            }
            WeatherCondition.OVERCAST -> {
                drawCloudShape(
                    offsetX = -sway * s * 0.03f,
                    centerY = h * 0.43f,
                    scale = s * 0.85f,
                    topColor = Color(0xFF94A3B8),
                    bottomColor = Color(0xFF64748B),
                )
                drawCloudShape(
                    offsetX = sway * s * 0.04f,
                    centerY = h * 0.58f,
                    scale = s * 0.92f,
                    topColor = Color(0xFFCBD5E1),
                    bottomColor = Color(0xFF64748B),
                )
            }
            WeatherCondition.FOG -> {
                drawCloudShape(
                    offsetX = sway * s * 0.03f,
                    centerY = h * 0.42f,
                    scale = s * 0.88f,
                    topColor = Color(0xFFE2E8F0),
                    bottomColor = Color(0xFF94A3B8),
                )
                val barY1 = h * 0.67f
                val barY2 = h * 0.80f
                val shift = sway * s * 0.06f
                drawRoundRect(
                    color = Color(0xCCCBD5E1),
                    topLeft = Offset(w * 0.16f + shift, barY1),
                    size = Size(w * 0.68f, s * 0.075f),
                    cornerRadius = CornerRadius(s * 0.04f),
                )
                drawRoundRect(
                    color = Color(0xAA94A3B8),
                    topLeft = Offset(w * 0.24f - shift, barY2),
                    size = Size(w * 0.52f, s * 0.075f),
                    cornerRadius = CornerRadius(s * 0.04f),
                )
            }
            WeatherCondition.DRIZZLE, WeatherCondition.RAIN -> {
                drawCloudShape(
                    offsetX = sway * s * 0.025f,
                    centerY = h * 0.45f,
                    scale = s * 0.92f,
                    topColor = Color(0xFFB0BEC5),
                    bottomColor = Color(0xFF546E7A),
                )
                drawFallingDrops(s, count = 3, progress = dropProgress, heavy = false)
            }
            WeatherCondition.HEAVY_RAIN -> {
                drawCloudShape(
                    offsetX = sway * s * 0.025f,
                    centerY = h * 0.42f,
                    scale = s * 0.92f,
                    topColor = Color(0xFF78909C),
                    bottomColor = Color(0xFF37474F),
                )
                drawFallingDrops(s, count = 4, progress = dropProgress, heavy = true)
            }
            WeatherCondition.SNOW -> {
                drawCloudShape(
                    offsetX = sway * s * 0.025f,
                    centerY = h * 0.45f,
                    scale = s * 0.92f,
                    topColor = Color(0xFFF1F5F9),
                    bottomColor = Color(0xFFCBD5E1),
                )
                drawFallingSnow(s, progress = snowProgress)
            }
            WeatherCondition.SLEET -> {
                drawCloudShape(
                    offsetX = sway * s * 0.025f,
                    centerY = h * 0.45f,
                    scale = s * 0.92f,
                    topColor = Color(0xFFB0BEC5),
                    bottomColor = Color(0xFF607D8B),
                )
                drawFallingDrops(s, count = 2, progress = dropProgress, heavy = false)
                drawFallingSnow(s, progress = snowProgress, singleCenter = true)
            }
            WeatherCondition.THUNDERSTORM -> {
                drawCloudShape(
                    offsetX = sway * s * 0.025f,
                    centerY = h * 0.43f,
                    scale = s * 0.92f,
                    topColor = Color(0xFF64748B),
                    bottomColor = Color(0xFF334155),
                )
                val flashAlpha = when {
                    boltCycle in 0.0f..0.08f -> 1f
                    boltCycle in 0.12f..0.18f -> 0.95f
                    else -> 0.55f
                }
                val bolt = Path().apply {
                    moveTo(w * 0.54f, h * 0.50f)
                    lineTo(w * 0.39f, h * 0.72f)
                    lineTo(w * 0.50f, h * 0.72f)
                    lineTo(w * 0.44f, h * 0.92f)
                    lineTo(w * 0.63f, h * 0.66f)
                    lineTo(w * 0.51f, h * 0.66f)
                    close()
                }
                drawPath(
                    path = bolt,
                    color = Color(0xFFFFD600).copy(alpha = flashAlpha),
                )
            }
        }
    }
}

private fun DrawScope.drawAnimatedSun(
    center: Offset,
    radius: Float,
    spinDeg: Float,
    scale: Float,
) {
    drawCircle(
        brush = Brush.radialGradient(
            colors = listOf(
                Color(0x66FFD54F),
                Color(0x22FF9800),
                Color.Transparent,
            ),
            center = center,
            radius = radius * 1.95f,
        ),
        radius = radius * 1.95f,
        center = center,
    )
    rotate(degrees = spinDeg, pivot = center) {
        val rayInner = radius * 1.25f
        val rayOuter = radius * 1.65f
        for (i in 0 until 8) {
            val angle = i * (PI / 4.0)
            drawLine(
                color = Color(0xFFFFB300),
                start = Offset(
                    center.x + (cos(angle) * rayInner).toFloat(),
                    center.y + (sin(angle) * rayInner).toFloat(),
                ),
                end = Offset(
                    center.x + (cos(angle) * rayOuter).toFloat(),
                    center.y + (sin(angle) * rayOuter).toFloat(),
                ),
                strokeWidth = (scale * 0.065f).coerceAtLeast(1.8f),
                cap = StrokeCap.Round,
            )
        }
    }
    drawCircle(
        brush = Brush.radialGradient(
            colors = listOf(Color(0xFFFFF3A1), Color(0xFFFFC107), Color(0xFFFF8F00)),
            center = Offset(center.x - radius * 0.25f, center.y - radius * 0.25f),
            radius = radius * 1.4f,
        ),
        radius = radius,
        center = center,
    )
}

private fun DrawScope.drawAnimatedMoon(
    center: Offset,
    scale: Float,
    twinkle: Float,
) {
    val r = scale * 0.28f
    drawCircle(
        color = Color(0x33FDE047),
        radius = r * 1.45f,
        center = center,
    )
    val crescent = Path().apply {
        addOval(
            androidx.compose.ui.geometry.Rect(
                left = center.x - r,
                top = center.y - r,
                right = center.x + r,
                bottom = center.y + r,
            )
        )
    }
    drawPath(crescent, color = Color(0xFFFDE047))
    // Shadow cutout effect using soft dark-blue crescent overlay for icon readability
    val innerR = r * 0.80f
    drawCircle(
        color = Color(0xFF1E293B).copy(alpha = 0.85f),
        radius = innerR,
        center = Offset(center.x + r * 0.42f, center.y - r * 0.22f),
    )
    // Twinkling stars
    val starColor = Color.White.copy(alpha = twinkle)
    drawCircle(starColor, radius = (scale * 0.045f).coerceAtLeast(1.5f), center = Offset(center.x + r * 0.95f, center.y - r * 0.65f))
    drawCircle(
        Color.White.copy(alpha = (1.35f - twinkle).coerceIn(0.3f, 1f)),
        radius = (scale * 0.032f).coerceAtLeast(1.2f),
        center = Offset(center.x - r * 0.95f, center.y - r * 0.8f),
    )
}

private fun DrawScope.drawCloudShape(
    offsetX: Float,
    centerY: Float,
    scale: Float,
    topColor: Color,
    bottomColor: Color,
) {
    val cx = size.width / 2f + offsetX
    val w = scale * 0.72f
    val h = scale * 0.26f
    val brush = Brush.verticalGradient(
        colors = listOf(topColor, bottomColor),
        startY = centerY - h,
        endY = centerY + h * 0.6f,
    )
    drawRoundRect(
        brush = brush,
        topLeft = Offset(cx - w / 2f, centerY - h * 0.1f),
        size = Size(w, h * 0.85f),
        cornerRadius = CornerRadius(h * 0.45f),
    )
    drawCircle(brush = brush, radius = scale * 0.17f, center = Offset(cx - w * 0.18f, centerY - h * 0.05f))
    drawCircle(brush = brush, radius = scale * 0.21f, center = Offset(cx + w * 0.06f, centerY - h * 0.28f))
    drawCircle(brush = brush, radius = scale * 0.14f, center = Offset(cx + w * 0.26f, centerY + h * 0.02f))
}

private fun DrawScope.drawFallingDrops(
    scale: Float,
    count: Int,
    progress: Float,
    heavy: Boolean,
) {
    val dropColor = if (heavy) Color(0xFF0EA5E9) else Color(0xFF38BDF8)
    val startY = size.height * 0.58f
    val travel = size.height * 0.30f
    val strokeW = (scale * (if (heavy) 0.065f else 0.055f)).coerceAtLeast(1.8f)
    for (i in 0 until count) {
        val phase = (progress + i.toFloat() / count) % 1f
        val xBase = if (count == 2) {
            if (i == 0) size.width * 0.31f else size.width * 0.69f
        } else {
            val frac = (i + 0.5f) / count
            size.width * (0.20f + frac * 0.60f)
        }
        val y = startY + phase * travel
        val x = xBase - phase * scale * 0.07f
        val len = scale * (if (heavy) 0.16f else 0.12f)
        val alpha = (1f - kotlin.math.abs(phase - 0.5f) * 1.6f).coerceIn(0.25f, 1f)
        drawLine(
            color = dropColor.copy(alpha = alpha),
            start = Offset(x, y),
            end = Offset(x - scale * 0.035f, y + len),
            strokeWidth = strokeW,
            cap = StrokeCap.Round,
        )
    }
}

private fun DrawScope.drawFallingSnow(
    scale: Float,
    progress: Float,
    singleCenter: Boolean = false,
) {
    val flakeCount = if (singleCenter) 1 else 3
    val startY = size.height * 0.60f
    val travel = size.height * 0.28f
    val r = (scale * 0.055f).coerceAtLeast(1.6f)
    for (i in 0 until flakeCount) {
        val phase = (progress + i * 0.33f) % 1f
        val baseX = if (singleCenter) {
            size.width * 0.50f
        } else {
            size.width * (0.28f + i * 0.22f)
        }
        val x = baseX + sin(phase * 2f * PI.toFloat()) * scale * 0.045f
        val y = startY + phase * travel
        val alpha = (1f - kotlin.math.abs(phase - 0.5f) * 1.6f).coerceIn(0.2f, 1f)
        drawCircle(
            color = Color(0xFFBAE6FD).copy(alpha = alpha),
            radius = r,
            center = Offset(x, y),
        )
    }
}
