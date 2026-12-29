package com.zenkit.files.domain

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class AppearanceSettingsTest {
    @Test
    fun themeModeResolvesSystemOverride() {
        assertTrue(ThemeMode.SYSTEM.isDark(systemDark = true))
        assertFalse(ThemeMode.SYSTEM.isDark(systemDark = false))
        assertFalse(ThemeMode.LIGHT.isDark(systemDark = true))
        assertTrue(ThemeMode.DARK.isDark(systemDark = false))
    }

    @Test
    fun settingsApplyThemeMode() {
        assertTrue(AppearanceSettings(themeMode = ThemeMode.DARK).isDark(systemDark = false))
        assertFalse(AppearanceSettings(themeMode = ThemeMode.LIGHT).isDark(systemDark = true))
        assertTrue(AppearanceSettings().isDark(systemDark = true))
    }

    @Test
    fun parsesStoredValuesAndFallsBack() {
        val custom = AppearanceSettings.fromStored("DARK", "EXTRA_LARGE")
        assertEquals(ThemeMode.DARK, custom.themeMode)
        assertEquals(FontScaleOption.EXTRA_LARGE, custom.fontScale)
        assertEquals(1.3f, custom.fontScale.scale)

        val fallback = AppearanceSettings.fromStored(null, "bogus")
        assertEquals(AppearanceSettings.Default, fallback)
        assertEquals(ThemeMode.SYSTEM, AppearanceSettings.fromStored("", "").themeMode)
    }

    @Test
    fun fontScaleOrdering() {
        val scales = FontScaleOption.entries.map { it.scale }
        assertEquals(scales.sorted(), scales)
        assertEquals(1.0f, FontScaleOption.STANDARD.scale)
        assertTrue(FontScaleOption.SMALL.scale < FontScaleOption.STANDARD.scale)
    }
}
