// SPDX-License-Identifier: GPL-3.0-only
@file:OptIn(androidx.compose.material3.ExperimentalMaterial3Api::class)

package com.saki.linkdeck.ui.screen.personalize

import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.annotation.StringRes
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
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.FilterChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Slider
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.dropUnlessResumed
import androidx.lifecycle.viewmodel.compose.viewModel
import com.materialkolor.PaletteStyle
import com.saki.linkdeck.core.theme.BackgroundHost
import com.saki.linkdeck.core.theme.BackgroundSpec
import com.saki.linkdeck.core.theme.BgPalette
import com.saki.linkdeck.core.theme.BuiltInSchemes
import com.saki.linkdeck.core.theme.ColorSource
import com.saki.linkdeck.core.theme.ColorSpecVersion
import com.saki.linkdeck.core.theme.DarkMode
import com.saki.linkdeck.core.theme.DeviceCapability
import com.saki.linkdeck.core.theme.FontScaleStep
import com.saki.linkdeck.core.theme.GlassLevel
import com.saki.linkdeck.core.theme.GlassLevelResolver
import com.saki.linkdeck.core.theme.GlassMode
import com.saki.linkdeck.core.theme.ThemeState
import com.saki.linkdeck.core.ui.R
import com.saki.linkdeck.data.theme.ThemeModule
import com.saki.linkdeck.ui.navigation3.LocalNavigator
import com.saki.linkdeck.ui.viewmodel.BackgroundType
import com.saki.linkdeck.ui.viewmodel.PersonalizeViewModel

/**
 * 个性化页（docs/ADR-theme-background.md §6）。
 *
 * M1 统一用 Material3 组件实现；Miuix 专属外壳推迟。
 */
@Composable
fun PersonalizeScreen(viewModel: PersonalizeViewModel = viewModel()) {
    val navigator = LocalNavigator.current
    val state by viewModel.state.collectAsState()
    val palette by ThemeModule.palette.collectAsState()
    val capability by viewModel.capability.collectAsState()
    var showResetDialog by remember { mutableStateOf(false) }

    val picker = rememberLauncherForActivityResult(ActivityResultContracts.PickVisualMedia()) { uri: Uri? ->
        if (uri != null) viewModel.importImage(uri)
    }

    Column(modifier = Modifier.fillMaxSize().statusBarsPadding()) {
        Row(
            modifier = Modifier.fillMaxWidth().padding(horizontal = 8.dp, vertical = 4.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            TextButton(onClick = dropUnlessResumed { navigator.pop() }) {
                Text(stringResource(R.string.personalize_back))
            }
            Text(
                text = stringResource(R.string.personalize_title),
                style = MaterialTheme.typography.titleLarge,
                modifier = Modifier.padding(start = 8.dp),
            )
        }

        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(horizontal = 16.dp, vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            item { SectionTitle(R.string.personalize_preview) }
            item { PreviewCard(state = state, palette = palette, capability = capability) }

            item { SectionTitle(R.string.personalize_section_background) }
            item {
                val labels = listOf(
                    stringResource(R.string.personalize_bg_solid),
                    stringResource(R.string.personalize_bg_gradient),
                    stringResource(R.string.personalize_bg_image),
                )
                val current = when (state.background) {
                    is BackgroundSpec.Solid -> 0
                    is BackgroundSpec.Gradient -> 1
                    is BackgroundSpec.Image -> 2
                }
                ChipRow(
                    labels = labels,
                    selectedIndex = current,
                    onSelect = { viewModel.selectBackgroundType(BackgroundType.entries[it]) },
                )
            }
            item {
                val solid = state.background as? BackgroundSpec.Solid
                if (solid != null) {
                    SwatchRow(
                        colors = BuiltInSchemes.ALL.map { it.seed },
                        selected = solid.color,
                        onSelect = { viewModel.setSolidColor(it) },
                    )
                }
            }
            item {
                val gradient = state.background as? BackgroundSpec.Gradient
                if (gradient != null) {
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Text(
                            text = stringResource(R.string.personalize_gradient_preset),
                            style = MaterialTheme.typography.bodyMedium,
                        )
                        Row(
                            modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                        ) {
                            BackgroundSpec.PRESETS.forEach { preset ->
                                Box(
                                    modifier = Modifier
                                        .width(72.dp)
                                        .height(40.dp)
                                        .clip(RoundedCornerShape(8.dp))
                                        .background(Brush.linearGradient(preset.colors))
                                        .clickable { viewModel.setGradientPreset(preset) },
                                )
                            }
                        }
                        LabeledSlider(
                            labelRes = R.string.personalize_gradient_angle,
                            value = gradient.angleDeg,
                            range = 0f..360f,
                            valueText = gradient.angleDeg.toInt().toString() + "°",
                            onChange = { viewModel.setGradientAngle(it) },
                        )
                    }
                }
            }
            item {
                val image = state.background as? BackgroundSpec.Image
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    TextButton(
                        onClick = {
                            picker.launch(
                                PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
                            )
                        },
                    ) {
                        Text(stringResource(R.string.personalize_bg_pick))
                    }
                    if (image == null) {
                        Text(
                            text = stringResource(R.string.personalize_bg_no_image),
                            style = MaterialTheme.typography.bodySmall,
                        )
                    } else {
                        Text(
                            text = stringResource(R.string.personalize_adjust),
                            style = MaterialTheme.typography.bodyMedium,
                        )
                        LabeledSlider(
                            labelRes = R.string.personalize_blur,
                            value = image.blurRadius.value,
                            range = 0f..40f,
                            valueText = image.blurRadius.value.toInt().toString() + "dp",
                            onChange = { viewModel.setImageBlur(it.dp) },
                        )
                        LabeledSlider(
                            labelRes = R.string.personalize_dim,
                            value = image.dim,
                            range = 0f..1f,
                            valueText = (image.dim * 100).toInt().toString() + "%",
                            onChange = { viewModel.setImageDim(it) },
                        )
                        LabeledSlider(
                            labelRes = R.string.personalize_brightness,
                            value = image.brightness,
                            range = -0.5f..0.5f,
                            valueText = (image.brightness * 100).toInt().toString() + "%",
                            onChange = { viewModel.setImageBrightness(it) },
                        )
                        LabeledSlider(
                            labelRes = R.string.personalize_saturation,
                            value = image.saturation,
                            range = -0.5f..0.5f,
                            valueText = (image.saturation * 100).toInt().toString() + "%",
                            onChange = { viewModel.setImageSaturation(it) },
                        )
                        LabeledSlider(
                            labelRes = R.string.personalize_scale,
                            value = image.scale,
                            range = 1f..3f,
                            valueText = (image.scale * 100).toInt().toString() + "%",
                            onChange = { viewModel.setImageScale(it) },
                        )
                    }
                }
            }

            item { SectionTitle(R.string.personalize_glass) }
            item {
                SwitchRow(
                    labelRes = R.string.personalize_glass_auto,
                    checked = state.glass.mode == GlassMode.AUTO,
                    onCheckedChange = { viewModel.setGlassAuto(it) },
                )
            }
            item {
                if (state.glass.mode == GlassMode.AUTO) {
                    val autoLevel = GlassLevelResolver.autoLevel(capability)
                    Text(
                        text = stringResource(
                            R.string.personalize_glass_auto_hint,
                            stringResource(levelLabelRes(autoLevel)),
                        ),
                        style = MaterialTheme.typography.bodySmall,
                    )
                }
            }
            item {
                val labels = listOf(
                    stringResource(R.string.personalize_glass_high),
                    stringResource(R.string.personalize_glass_medium),
                    stringResource(R.string.personalize_glass_low),
                    stringResource(R.string.personalize_glass_off),
                )
                ChipRow(
                    labels = labels,
                    selectedIndex = state.glass.manualLevel.ordinal,
                    onSelect = { viewModel.setGlassLevel(GlassLevel.entries[it]) },
                )
            }

            item { SectionTitle(R.string.personalize_color) }
            item {
                val labels = listOf(
                    stringResource(R.string.personalize_color_system),
                    stringResource(R.string.personalize_color_background),
                    stringResource(R.string.personalize_color_custom),
                    stringResource(R.string.personalize_color_builtin),
                )
                val selected = when (state.color) {
                    ColorSource.SystemMonet -> 0
                    ColorSource.FromBackground -> 1
                    is ColorSource.Custom -> 2
                    is ColorSource.BuiltIn -> 3
                }
                ChipRow(
                    labels = labels,
                    selectedIndex = selected,
                    onSelect = { index ->
                        viewModel.setColorSource(
                            when (index) {
                                0 -> ColorSource.SystemMonet
                                1 -> ColorSource.FromBackground
                                2 -> ColorSource.Custom(BuiltInSchemes.DEFAULT_SEED)
                                else -> ColorSource.BuiltIn(BuiltInSchemes.DEFAULT_ID)
                            }
                        )
                    },
                )
            }
            item {
                val custom = state.color as? ColorSource.Custom
                val builtin = state.color as? ColorSource.BuiltIn
                if (custom != null) {
                    SwatchRow(
                        colors = BuiltInSchemes.ALL.map { it.seed },
                        selected = custom.seed,
                        onSelect = { viewModel.setCustomSeed(it) },
                    )
                } else if (builtin != null) {
                    ChipRow(
                        labels = BuiltInSchemes.ALL.map { it.id },
                        selectedIndex = BuiltInSchemes.ALL
                            .indexOfFirst { it.id == builtin.schemeId }
                            .coerceAtLeast(0),
                        onSelect = {
                            viewModel.setColorSource(
                                ColorSource.BuiltIn(BuiltInSchemes.ALL[it].id)
                            )
                        },
                    )
                }
            }
            item {
                Text(
                    text = stringResource(R.string.personalize_color_scheme),
                    style = MaterialTheme.typography.bodyMedium,
                )
                val styles = PaletteStyle.entries
                ChipRow(
                    labels = styles.map { it.name },
                    selectedIndex = styles
                        .indexOfFirst { it.name.equals(state.colorSchemeId, ignoreCase = true) }
                        .coerceAtLeast(0),
                    onSelect = { viewModel.setColorSchemeId(styles[it].name) },
                )
            }
            item {
                Text(
                    text = stringResource(R.string.personalize_color_spec),
                    style = MaterialTheme.typography.bodyMedium,
                )
                val specs = ColorSpecVersion.entries
                ChipRow(
                    labels = specs.map { it.name },
                    selectedIndex = specs.indexOf(state.colorSpec).coerceAtLeast(0),
                    onSelect = { viewModel.setColorSpec(specs[it]) },
                )
            }

            item { SectionTitle(R.string.personalize_dark) }
            item {
                val modes = DarkMode.entries
                val labels = listOf(
                    stringResource(R.string.personalize_dark_follow),
                    stringResource(R.string.personalize_dark_light),
                    stringResource(R.string.personalize_dark_dark),
                    stringResource(R.string.personalize_dark_amoled),
                )
                ChipRow(
                    labels = labels,
                    selectedIndex = modes.indexOf(state.darkMode).coerceAtLeast(0),
                    onSelect = { viewModel.setDarkMode(modes[it]) },
                )
            }

            item { SectionTitle(R.string.personalize_font) }
            item {
                Text(
                    text = stringResource(R.string.personalize_font_scale),
                    style = MaterialTheme.typography.bodyMedium,
                )
                val steps = FontScaleStep.entries
                val labels = listOf(
                    stringResource(R.string.personalize_font_small),
                    stringResource(R.string.personalize_font_default),
                    stringResource(R.string.personalize_font_large),
                    stringResource(R.string.personalize_font_xlarge),
                )
                ChipRow(
                    labels = labels,
                    selectedIndex = steps.indexOf(state.fontScale).coerceAtLeast(0),
                    onSelect = { viewModel.setFontScale(steps[it]) },
                )
            }

            item { SectionTitle(R.string.personalize_shape) }
            item {
                LabeledSlider(
                    labelRes = R.string.personalize_corner_scale,
                    value = state.shape.cornerScale,
                    range = 0.5f..2f,
                    valueText = (state.shape.cornerScale * 100).toInt().toString() + "%",
                    onChange = { viewModel.setCornerScale(it) },
                )
            }
            item {
                SwitchRow(
                    labelRes = R.string.personalize_border,
                    checked = state.shape.borderEnabled,
                    onCheckedChange = { viewModel.setBorderEnabled(it) },
                )
            }
            item {
                SwitchRow(
                    labelRes = R.string.personalize_shadow,
                    checked = state.shape.shadowEnabled,
                    onCheckedChange = { viewModel.setShadowEnabled(it) },
                )
            }

            item { SectionTitle(R.string.personalize_other) }
            item {
                SwitchRow(
                    labelRes = R.string.personalize_auto_mask,
                    checked = state.autoMask,
                    onCheckedChange = { viewModel.setAutoMask(it) },
                )
            }
            item {
                TextButton(onClick = { showResetDialog = true }) {
                    Text(stringResource(R.string.personalize_reset))
                }
            }
            item { Spacer(modifier = Modifier.height(24.dp)) }
        }
    }

    if (showResetDialog) {
        AlertDialog(
            onDismissRequest = { showResetDialog = false },
            title = { Text(stringResource(R.string.personalize_reset)) },
            text = { Text(stringResource(R.string.personalize_reset_confirm)) },
            confirmButton = {
                TextButton(
                    onClick = {
                        showResetDialog = false
                        viewModel.resetToDefault()
                    },
                ) {
                    Text(stringResource(R.string.personalize_reset_yes))
                }
            },
            dismissButton = {
                TextButton(onClick = { showResetDialog = false }) {
                    Text(stringResource(R.string.personalize_cancel))
                }
            },
        )
    }
}

@Composable
private fun SectionTitle(@StringRes labelRes: Int) {
    Text(
        text = stringResource(labelRes),
        style = MaterialTheme.typography.titleMedium,
        color = MaterialTheme.colorScheme.primary,
        modifier = Modifier.padding(top = 8.dp),
    )
}

@Composable
private fun ChipRow(labels: List<String>, selectedIndex: Int, onSelect: (Int) -> Unit) {
    Row(
        modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        labels.forEachIndexed { index, label ->
            FilterChip(
                selected = index == selectedIndex,
                onClick = { onSelect(index) },
                label = { Text(label) },
            )
        }
    }
}

@Composable
private fun SwatchRow(colors: List<Color>, selected: Color, onSelect: (Color) -> Unit) {
    Row(
        modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
        horizontalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        colors.forEach { color ->
            Box(
                modifier = Modifier
                    .size(36.dp)
                    .clip(CircleShape)
                    .background(color)
                    .border(
                        width = if (color == selected) 3.dp else 1.dp,
                        color = MaterialTheme.colorScheme.outline,
                        shape = CircleShape,
                    )
                    .clickable { onSelect(color) },
            )
        }
    }
}

@Composable
private fun LabeledSlider(
    @StringRes labelRes: Int,
    value: Float,
    range: ClosedFloatingPointRange<Float>,
    valueText: String,
    onChange: (Float) -> Unit,
) {
    Column(modifier = Modifier.fillMaxWidth()) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(text = stringResource(labelRes), style = MaterialTheme.typography.bodyMedium)
            Text(text = valueText, style = MaterialTheme.typography.bodySmall)
        }
        Slider(value = value, onValueChange = onChange, valueRange = range)
    }
}

@Composable
private fun SwitchRow(
    @StringRes labelRes: Int,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit,
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(text = stringResource(labelRes), style = MaterialTheme.typography.bodyMedium)
        Switch(checked = checked, onCheckedChange = onCheckedChange)
    }
}

@Composable
private fun PreviewCard(state: ThemeState, palette: BgPalette, capability: DeviceCapability) {
    val glass = GlassLevelResolver.resolve(state.glass, capability)
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .height(180.dp)
            .clip(RoundedCornerShape(16.dp)),
    ) {
        BackgroundHost(
            spec = state.background,
            palette = palette,
            modifier = Modifier.fillMaxSize(),
            imageLoader = ThemeModule.imageLoader,
            store = ThemeModule.imageStore,
            autoMask = state.autoMask,
        )
        Surface(
            modifier = Modifier.align(Alignment.BottomStart).padding(12.dp),
            color = MaterialTheme.colorScheme.surface.copy(alpha = glass.surfaceTintAlpha),
            shape = RoundedCornerShape(20.dp),
        ) {
            Text(text = "Aa", modifier = Modifier.padding(horizontal = 20.dp, vertical = 10.dp))
        }
    }
}

private fun levelLabelRes(level: GlassLevel): Int = when (level) {
    GlassLevel.HIGH -> R.string.personalize_glass_high
    GlassLevel.MEDIUM -> R.string.personalize_glass_medium
    GlassLevel.LOW -> R.string.personalize_glass_low
    GlassLevel.OFF -> R.string.personalize_glass_off
}
