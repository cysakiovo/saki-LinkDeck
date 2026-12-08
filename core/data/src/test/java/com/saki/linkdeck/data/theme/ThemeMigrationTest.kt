// SPDX-License-Identifier: GPL-3.0-only
package com.saki.linkdeck.data.theme

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.PreferenceDataStoreFactory
import androidx.datastore.preferences.core.Preferences
import com.saki.linkdeck.core.theme.BackgroundSpec
import com.saki.linkdeck.core.theme.ColorSource
import com.saki.linkdeck.core.theme.ColorSpecVersion
import com.saki.linkdeck.core.theme.DarkMode
import com.saki.linkdeck.core.theme.GlassLevel
import com.saki.linkdeck.core.theme.GlassMode
import com.saki.linkdeck.core.theme.GlassSetting
import com.saki.linkdeck.core.theme.ImageSource
import com.saki.linkdeck.core.theme.LegacyThemeMapping
import com.saki.linkdeck.core.theme.LegacyThemeValues
import com.saki.linkdeck.core.theme.ThemeState
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.runTest
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import java.io.File
import java.util.concurrent.atomic.AtomicReference

/**
 * v0 → v1 迁移与背景设置往返的单测（docs/ADR-theme-background.md §2.4）。
 *
 * 旧键读取通过 [DataStoreThemeRepository] 的 legacyReader 注入，不依赖 Context / SharedPreferences。
 */
class ThemeMigrationTest {

    @get:Rule
    val temporaryFolder = TemporaryFolder()

    private val scopes = mutableListOf<CoroutineScope>()

    private fun create(legacy: AtomicReference<LegacyThemeValues>): DataStoreThemeRepository {
        val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
        scopes += scope
        val file = File(temporaryFolder.newFolder(), "theme.preferences_pb")
        val dataStore: DataStore<Preferences> = PreferenceDataStoreFactory.create(scope = scope) { file }
        return DataStoreThemeRepository(dataStore) { legacy.get() }
    }

    private fun legacyOf(values: LegacyThemeValues) = AtomicReference(values)

    @After
    fun tearDown() {
        scopes.forEach { it.cancel() }
        scopes.clear()
    }

    @Test
    fun migratesLegacyMonetDarkWithBlurDisabled() = runTest {
        val repository = create(
            legacyOf(
                LegacyThemeValues(
                    colorModeValue = LegacyThemeMapping.MODE_MONET_DARK,
                    keyColor = 0,
                    colorStyle = "Vibrant",
                    colorSpec = "SPEC_2025",
                    enableBlur = false,
                )
            )
        )

        assertTrue(repository.ensureMigrated())

        val state = repository.state.first()
        assertEquals(ThemeState.SCHEMA_VERSION, state.schemaVersion)
        assertEquals(DarkMode.DARK, state.darkMode)
        assertEquals(ColorSource.SystemMonet, state.color)
        assertEquals("Vibrant", state.colorSchemeId)
        assertEquals(ColorSpecVersion.SPEC_2025, state.colorSpec)
        assertEquals(GlassSetting(GlassMode.MANUAL, GlassLevel.OFF), state.glass)
        assertEquals(BackgroundSpec.Solid(BackgroundSpec.DEFAULT_SOLID), state.background)
    }

    @Test
    fun legacyChangesAfterMigrationAreIgnored() = runTest {
        val legacy = legacyOf(
            LegacyThemeValues(
                colorModeValue = LegacyThemeMapping.MODE_MONET_DARK,
                colorStyle = "Vibrant",
                colorSpec = "SPEC_2025",
                enableBlur = false,
            )
        )
        val repository = create(legacy)
        assertTrue(repository.ensureMigrated())

        legacy.set(
            LegacyThemeValues(
                colorModeValue = LegacyThemeMapping.MODE_LIGHT,
                keyColor = 0xFFF44336.toInt(),
                colorStyle = "Content",
                colorSpec = "Default",
                enableBlur = true,
            )
        )
        assertTrue(repository.ensureMigrated())

        val state = repository.state.first()
        assertEquals(DarkMode.DARK, state.darkMode)
        assertEquals(ColorSource.SystemMonet, state.color)
        assertEquals("Vibrant", state.colorSchemeId)
        assertEquals(ColorSpecVersion.SPEC_2025, state.colorSpec)
        assertEquals(GlassSetting(GlassMode.MANUAL, GlassLevel.OFF), state.glass)
    }

    @Test
    fun nonMonetWithKeyColorBecomesCustomSeed() = runTest {
        val repository = create(
            legacyOf(
                LegacyThemeValues(
                    colorModeValue = LegacyThemeMapping.MODE_DARK,
                    keyColor = 0xFF2196F3.toInt(),
                    enableBlur = true,
                )
            )
        )

        assertTrue(repository.ensureMigrated())

        val state = repository.state.first()
        assertEquals(DarkMode.DARK, state.darkMode)
        assertEquals(ColorSource.Custom(Color(0xFF2196F3)), state.color)
        assertEquals(GlassSetting(), state.glass)
    }

    @Test
    fun nonMonetWithoutKeyColorFallsBackToSystemMonet() = runTest {
        val repository = create(
            legacyOf(
                LegacyThemeValues(
                    colorModeValue = LegacyThemeMapping.MODE_LIGHT,
                    keyColor = 0,
                )
            )
        )

        assertTrue(repository.ensureMigrated())

        val state = repository.state.first()
        assertEquals(DarkMode.LIGHT, state.darkMode)
        assertEquals(ColorSource.SystemMonet, state.color)
    }

    @Test
    fun updateBeforeMigrationUsesLegacyAsBase() = runTest {
        val repository = create(
            legacyOf(
                LegacyThemeValues(
                    colorModeValue = LegacyThemeMapping.MODE_DARK,
                    keyColor = 0xFF4CAF50.toInt(),
                )
            )
        )

        repository.update { copy(darkMode = DarkMode.AMOLED) }

        val state = repository.state.first()
        assertEquals(DarkMode.AMOLED, state.darkMode)
        assertEquals(ColorSource.Custom(Color(0xFF4CAF50)), state.color)
    }

    @Test
    fun resetToDefaultRestoresDefaults() = runTest {
        val repository = create(
            legacyOf(
                LegacyThemeValues(
                    colorModeValue = LegacyThemeMapping.MODE_DARK,
                    keyColor = 0xFF2196F3.toInt(),
                    enableBlur = false,
                )
            )
        )
        assertTrue(repository.ensureMigrated())
        repository.update { copy(glass = GlassSetting(GlassMode.MANUAL, GlassLevel.HIGH)) }

        repository.resetToDefault()

        assertEquals(ThemeState(), repository.state.first())
    }

    @Test
    fun imageBackgroundRoundTripsAndOtherTypesKeepTheirSettings() = runTest {
        val repository = create(legacyOf(LegacyThemeValues()))
        assertTrue(repository.ensureMigrated())
        assertNull(repository.readStoredBackgrounds()?.image)

        val gradient = BackgroundSpec.Gradient(
            colors = listOf(Color(0xFF1B2A49), Color(0xFF3A6073)),
            angleDeg = 90f,
        )
        val image = BackgroundSpec.Image(
            source = ImageSource.LocalFile("a.jpg"),
            blurRadius = 12.dp,
            dim = 0.4f,
            brightness = 0.1f,
            saturation = -0.2f,
            scale = 2f,
            focusX = 0.25f,
            focusY = 0.75f,
        )

        repository.update { copy(background = gradient) }
        assertEquals(gradient, repository.state.first().background)

        repository.update { copy(background = image) }
        assertEquals(image, repository.state.first().background)

        val solid = BackgroundSpec.Solid(Color(0xFF00FF00))
        repository.update { copy(background = solid) }
        assertEquals(solid, repository.state.first().background)

        val stored = repository.readStoredBackgrounds()
        assertTrue(stored != null)
        assertEquals(solid, stored!!.solid)
        assertEquals(gradient, stored.gradient)
        assertEquals(image, stored.image)
    }
}
