// SPDX-License-Identifier: GPL-3.0-only
package com.saki.linkdeck.ui.viewmodel

import android.net.Uri
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.Dp
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.saki.linkdeck.core.theme.BackgroundSpec
import com.saki.linkdeck.core.theme.ColorSource
import com.saki.linkdeck.core.theme.ColorSpecVersion
import com.saki.linkdeck.core.theme.DarkMode
import com.saki.linkdeck.core.theme.DeviceCapability
import com.saki.linkdeck.core.theme.FontScaleStep
import com.saki.linkdeck.core.theme.GlassLevel
import com.saki.linkdeck.core.theme.GlassMode
import com.saki.linkdeck.core.theme.ThemeState
import com.saki.linkdeck.data.theme.ThemeModule
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

enum class BackgroundType { SOLID, GRADIENT, IMAGE }

/**
 * 个性化页状态（docs/ADR-theme-background.md §6）。
 *
 * 读取走 ThemeModule.repository.state，所有写操作走 repository.update {}，
 * 因此 DataStore 是唯一真源，旧设置页通过 LegacyThemeSync 双向同步。
 */
class PersonalizeViewModel : ViewModel() {

    private val repository = ThemeModule.repository
    private val imageStore = ThemeModule.imageStore

    val state: StateFlow<ThemeState> = repository.state.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000),
        initialValue = ThemeState(),
    )

    val capability: StateFlow<DeviceCapability> = ThemeModule.capability

    private fun edit(transform: ThemeState.() -> ThemeState) {
        viewModelScope.launch { runCatching { repository.update(transform) } }
    }

    private fun editImage(transform: BackgroundSpec.Image.() -> BackgroundSpec.Image) = edit {
        val current = background as? BackgroundSpec.Image ?: return@edit this
        copy(background = current.transform())
    }

    /** 切换背景类型时保留另一类型上次设置（§6）。图片类型没有图时不切换。 */
    fun selectBackgroundType(type: BackgroundType) {
        viewModelScope.launch {
            runCatching {
                val stored = repository.readStoredBackgrounds()
                val next: BackgroundSpec = when (type) {
                    BackgroundType.SOLID ->
                        stored?.solid ?: BackgroundSpec.Solid(BackgroundSpec.DEFAULT_SOLID)
                    BackgroundType.GRADIENT -> stored?.gradient ?: BackgroundSpec.PRESETS.first()
                    BackgroundType.IMAGE -> stored?.image ?: return@launch
                }
                repository.update { copy(background = next) }
            }
        }
    }

    fun setSolidColor(color: Color) = edit { copy(background = BackgroundSpec.Solid(color)) }

    fun setGradientPreset(preset: BackgroundSpec.Gradient) = edit {
        val angle = (background as? BackgroundSpec.Gradient)?.angleDeg ?: preset.angleDeg
        copy(background = preset.copy(angleDeg = angle))
    }

    fun setGradientAngle(angleDeg: Float) = edit {
        val current = background as? BackgroundSpec.Gradient ?: BackgroundSpec.PRESETS.first()
        copy(background = current.copy(angleDeg = angleDeg.coerceIn(0f, 360f)))
    }

    fun importImage(uri: Uri) {
        viewModelScope.launch {
            runCatching {
                val previous = repository.state.first().background as? BackgroundSpec.Image
                val imported = imageStore.importFromUri(uri)
                repository.update { copy(background = BackgroundSpec.Image(source = imported)) }
                if (previous != null && previous.source != imported) {
                    runCatching { imageStore.delete(previous.source) }
                }
            }
        }
    }

    fun setImageBlur(radius: Dp) = editImage { copy(blurRadius = radius) }

    fun setImageDim(dim: Float) = editImage { copy(dim = dim.coerceIn(0f, 1f)) }

    fun setImageBrightness(value: Float) = editImage { copy(brightness = value.coerceIn(-0.5f, 0.5f)) }

    fun setImageSaturation(value: Float) = editImage { copy(saturation = value.coerceIn(-0.5f, 0.5f)) }

    fun setImageScale(value: Float) = editImage { copy(scale = value.coerceIn(1f, 3f)) }

    fun setGlassAuto(auto: Boolean) = edit {
        copy(glass = glass.copy(mode = if (auto) GlassMode.AUTO else GlassMode.MANUAL))
    }

    fun setGlassLevel(level: GlassLevel) = edit {
        copy(glass = glass.copy(mode = GlassMode.MANUAL, manualLevel = level))
    }

    fun setColorSource(source: ColorSource) = edit { copy(color = source) }

    fun setCustomSeed(color: Color) = edit { copy(color = ColorSource.Custom(color)) }

    fun setColorSchemeId(id: String) = edit { copy(colorSchemeId = id) }

    fun setColorSpec(spec: ColorSpecVersion) = edit { copy(colorSpec = spec) }

    fun setDarkMode(mode: DarkMode) = edit { copy(darkMode = mode) }

    fun setFontScale(step: FontScaleStep) = edit { copy(fontScale = step) }

    fun setCornerScale(scale: Float) = edit {
        copy(shape = shape.copy(cornerScale = scale.coerceIn(0.5f, 2f)))
    }

    fun setBorderEnabled(enabled: Boolean) = edit { copy(shape = shape.copy(borderEnabled = enabled)) }

    fun setShadowEnabled(enabled: Boolean) = edit { copy(shape = shape.copy(shadowEnabled = enabled)) }

    fun setAutoMask(enabled: Boolean) = edit { copy(autoMask = enabled) }

    fun resetToDefault() {
        viewModelScope.launch { runCatching { repository.resetToDefault() } }
    }
}
