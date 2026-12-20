package com.example.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.ColorLens
import androidx.compose.material.icons.filled.Image
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Slider
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.compose.AsyncImage
import com.example.model.BackgroundPreset
import com.example.model.WeatherCondition
import com.example.model.WeatherIconPack
import com.example.widget.WidgetAppearanceResolver
import java.io.File
import kotlin.math.roundToInt

val EXTENDED_COLOR_SWATCHES = listOf(
    0xFF000000L, 0xFF1C1C1EL, 0xFF0F172AL, 0xFF1E293BL,
    0xFF1E3A5FL, 0xFF0C4A6EL, 0xFF065F46L, 0xFF14532DL,
    0xFF312E81L, 0xFF4C1D95L, 0xFF701A75L, 0xFF881337L,
    0xFF7C2D12L, 0xFF78350FL, 0xFF334155L, 0xFFF5F5F7L,
    0xFFE0F2FEL, 0xFFFEF3C7L,
)

private val SAMPLE_PREVIEW_CONDITIONS = listOf(
    WeatherCondition.CLEAR_DAY,
    WeatherCondition.PARTLY_CLOUDY_DAY,
    WeatherCondition.RAIN,
    WeatherCondition.SNOW,
    WeatherCondition.THUNDERSTORM,
)

/**
 * Reusable icon pack picker displaying live sample previews (clear, cloudy, rain, snow, storm)
 * right inside every pack card.
 */
@Composable
fun IconPackSelectorSection(
    selectedPack: WeatherIconPack,
    onSelectPack: (WeatherIconPack) -> Unit,
    modifier: Modifier = Modifier,
) {
    Column(
        modifier = modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        Text(
            text = "Набор иконок погоды",
            style = MaterialTheme.typography.titleMedium,
        )
        WeatherIconPack.entries.forEach { pack ->
            val selected = pack == selectedPack
            Surface(
                shape = RoundedCornerShape(14.dp),
                color = if (selected) {
                    MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.55f)
                } else {
                    MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f)
                },
                modifier = Modifier
                    .fillMaxWidth()
                    .border(
                        width = if (selected) 1.5.dp else 0.75.dp,
                        color = if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outline.copy(alpha = 0.35f),
                        shape = RoundedCornerShape(14.dp),
                    )
                    .clip(RoundedCornerShape(14.dp))
                    .clickable { onSelectPack(pack) }
                    .testTag("icon_pack_${pack.name.lowercase()}"),
            ) {
                Column(
                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        RadioButton(
                            selected = selected,
                            onClick = { onSelectPack(pack) },
                        )
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = pack.labelRu,
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = if (selected) FontWeight.Bold else FontWeight.SemiBold,
                            )
                            Text(
                                text = pack.subtitleRu,
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                    }
                    // Dark translucent strip so white/outline/bright icons are all clearly readable in preview
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(10.dp))
                            .background(Color(0xFF1E293B))
                            .padding(horizontal = 10.dp, vertical = 7.dp),
                        horizontalArrangement = Arrangement.SpaceEvenly,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        SAMPLE_PREVIEW_CONDITIONS.forEach { cond ->
                            WeatherIconView(
                                condition = cond,
                                iconPack = pack,
                                modifier = Modifier.size(28.dp),
                                contentDescription = cond.titleRu,
                            )
                        }
                    }
                }
            }
        }
    }
}

/**
 * Categorized visual gallery of BackgroundPresets with live color/gradient preview cards,
 * extended custom color palette, opacity slider, and gallery photo picker.
 */
@Composable
fun BackgroundPresetGallery(
    selectedPreset: BackgroundPreset,
    currentCondition: WeatherCondition,
    customColorArgb: Long,
    customImagePath: String?,
    opacityPercent: Int,
    onSelectPreset: (BackgroundPreset) -> Unit,
    onCustomColorChange: (Long) -> Unit,
    onOpacityChange: (Int) -> Unit,
    onPickPhoto: () -> Unit,
    modifier: Modifier = Modifier,
    showOpacitySlider: Boolean = true,
) {
    val grouped = listOf(
        "Авто" to listOf(BackgroundPreset.DYNAMIC_WEATHER),
        "Классические тёмные" to listOf(
            BackgroundPreset.GRAPHITE,
            BackgroundPreset.DEEP_NIGHT,
            BackgroundPreset.OLED_BLACK,
            BackgroundPreset.SLATE_BLUE,
        ),
        "Светлые и стеклянные" to listOf(
            BackgroundPreset.MATTE_WHITE,
            BackgroundPreset.LIGHT_FOG,
            BackgroundPreset.ICE_GLASS,
            BackgroundPreset.WARM_SAND,
        ),
        "Градиенты" to listOf(
            BackgroundPreset.AURORA,
            BackgroundPreset.SUNSET,
            BackgroundPreset.OCEAN,
            BackgroundPreset.PINE_FOREST,
            BackgroundPreset.PURPLE_NEON,
            BackgroundPreset.CORAL_DAWN,
            BackgroundPreset.ARCTIC,
        ),
        "Свой вариант" to listOf(
            BackgroundPreset.CUSTOM_COLOR,
            BackgroundPreset.CUSTOM_IMAGE,
        ),
    )

    Column(
        modifier = modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        grouped.forEach { (categoryTitle, presets) ->
            Text(
                text = categoryTitle,
                style = MaterialTheme.typography.labelLarge,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                presets.forEach { preset ->
                    PresetPreviewCard(
                        preset = preset,
                        selected = selectedPreset == preset,
                        currentCondition = currentCondition,
                        customColorArgb = customColorArgb,
                        customImagePath = customImagePath,
                        onClick = {
                            if (preset == BackgroundPreset.CUSTOM_IMAGE && customImagePath == null) {
                                onPickPhoto()
                            } else {
                                onSelectPreset(preset)
                            }
                        },
                    )
                }
            }
        }

        if (selectedPreset == BackgroundPreset.CUSTOM_COLOR) {
            Spacer(modifier = Modifier.height(2.dp))
            Text("Палитра цветов", style = MaterialTheme.typography.bodyMedium)
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                EXTENDED_COLOR_SWATCHES.forEach { argb ->
                    val isSelected = customColorArgb == argb
                    Box(
                        modifier = Modifier
                            .minimumTouchBox()
                            .clip(CircleShape)
                            .background(Color(argb))
                            .border(
                                width = if (isSelected) 3.dp else 1.dp,
                                color = if (isSelected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outline,
                                shape = CircleShape,
                            )
                            .clickable { onCustomColorChange(argb) },
                        contentAlignment = Alignment.Center,
                    ) {
                        if (isSelected) {
                            Icon(
                                imageVector = Icons.Default.Check,
                                contentDescription = null,
                                tint = if (argb == 0xFFF5F5F7L || argb == 0xFFE0F2FEL || argb == 0xFFFEF3C7L) {
                                    Color(0xFF141416)
                                } else {
                                    Color.White
                                },
                                modifier = Modifier.size(16.dp),
                            )
                        }
                    }
                }
            }
        }

        if (selectedPreset == BackgroundPreset.CUSTOM_IMAGE) {
            OutlinedButton(
                onClick = onPickPhoto,
                contentPadding = PaddingValues(horizontal = 14.dp, vertical = 10.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .defaultMinSize(minHeight = 48.dp)
                    .testTag("pick_gallery_photo_button"),
            ) {
                Icon(Icons.Default.Image, contentDescription = null, modifier = Modifier.size(18.dp))
                Spacer(modifier = Modifier.width(8.dp))
                Text(
                    text = if (customImagePath != null) "Заменить картинку из галереи (до 720px)" else "Выбрать картинку из галереи (до 720px)",
                    maxLines = 2,
                    softWrap = true,
                    overflow = TextOverflow.Visible,
                    textAlign = TextAlign.Center,
                )
            }
        }

        if (showOpacitySlider) {
            Spacer(modifier = Modifier.height(2.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                Text("Прозрачность фона", style = MaterialTheme.typography.titleMedium)
                Text(
                    text = "$opacityPercent%",
                    style = MaterialTheme.typography.titleMedium,
                    color = MaterialTheme.colorScheme.primary,
                )
            }
            Slider(
                value = opacityPercent.toFloat(),
                onValueChange = { v -> onOpacityChange(v.roundToInt()) },
                valueRange = 0f..100f,
                modifier = Modifier.testTag("bg_opacity_slider"),
            )
        }
    }
}

private fun Modifier.minimumTouchBox(): Modifier = this.size(40.dp)

@Composable
private fun PresetPreviewCard(
    preset: BackgroundPreset,
    selected: Boolean,
    currentCondition: WeatherCondition,
    customColorArgb: Long,
    customImagePath: String?,
    onClick: () -> Unit,
) {
    val (topArgb, bottomArgb) = WidgetAppearanceResolver.resolvePresetGradient(
        preset = preset,
        condition = currentCondition,
        customBgColorArgb = customColorArgb,
    )
    val labelColor = if (preset.isLight) Color(0xFF141416) else Color.White
    val shape = RoundedCornerShape(14.dp)

    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        modifier = Modifier
            .width(104.dp)
            .clip(shape)
            .clickable(onClick = onClick)
            .testTag("bg_preset_${preset.name.lowercase()}"),
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(60.dp)
                .clip(shape)
                .background(
                    Brush.linearGradient(
                        colors = listOf(Color(topArgb), Color(bottomArgb)),
                    )
                )
                .border(
                    width = if (selected) 2.5.dp else 1.dp,
                    color = if (selected) MaterialTheme.colorScheme.primary else Color.White.copy(alpha = 0.25f),
                    shape = shape,
                ),
            contentAlignment = Alignment.Center,
        ) {
            if (preset == BackgroundPreset.CUSTOM_IMAGE && customImagePath != null) {
                val file = File(customImagePath)
                if (file.exists()) {
                    AsyncImage(
                        model = file,
                        contentDescription = preset.labelRu,
                        contentScale = ContentScale.Crop,
                        modifier = Modifier.fillMaxSize(),
                    )
                }
            }
            when (preset) {
                BackgroundPreset.DYNAMIC_WEATHER -> Icon(
                    imageVector = Icons.Default.AutoAwesome,
                    contentDescription = null,
                    tint = Color.White,
                    modifier = Modifier.size(22.dp),
                )
                BackgroundPreset.CUSTOM_COLOR -> Icon(
                    imageVector = Icons.Default.ColorLens,
                    contentDescription = null,
                    tint = Color.White,
                    modifier = Modifier.size(22.dp),
                )
                BackgroundPreset.CUSTOM_IMAGE -> if (customImagePath == null) {
                    Icon(
                        imageVector = Icons.Default.Image,
                        contentDescription = null,
                        tint = Color.White,
                        modifier = Modifier.size(22.dp),
                    )
                }
                else -> Unit
            }
            if (selected) {
                Box(
                    modifier = Modifier
                        .align(Alignment.TopEnd)
                        .padding(4.dp)
                        .size(20.dp)
                        .clip(CircleShape)
                        .background(MaterialTheme.colorScheme.primary),
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(
                        imageVector = Icons.Default.Check,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.onPrimary,
                        modifier = Modifier.size(13.dp),
                    )
                }
            }
            if (preset == BackgroundPreset.DYNAMIC_WEATHER) {
                Text(
                    text = "Авто",
                    color = labelColor.copy(alpha = 0.9f),
                    fontSize = 9.sp,
                    fontWeight = FontWeight.Medium,
                    modifier = Modifier
                        .align(Alignment.BottomCenter)
                        .padding(bottom = 3.dp),
                )
            }
        }
        Spacer(modifier = Modifier.height(4.dp))
        Text(
            text = preset.labelRu,
            style = MaterialTheme.typography.labelSmall,
            fontWeight = if (selected) FontWeight.Bold else FontWeight.Normal,
            color = if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurface,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            textAlign = TextAlign.Center,
        )
    }
}
