package com.zenkit.files.data

import android.content.Context
import com.zenkit.files.domain.AppearanceSettings

interface AppearanceStore {
    fun load(): AppearanceSettings
    fun save(settings: AppearanceSettings)
}

class SharedPreferencesAppearanceStore(context: Context) : AppearanceStore {
    private val prefs = context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)

    override fun load(): AppearanceSettings = AppearanceSettings.fromStored(
        themeRaw = prefs.getString(KEY_THEME, null),
        fontRaw = prefs.getString(KEY_FONT_SCALE, null),
    )

    override fun save(settings: AppearanceSettings) {
        prefs.edit()
            .putString(KEY_THEME, settings.themeMode.name)
            .putString(KEY_FONT_SCALE, settings.fontScale.name)
            .apply()
    }

    private companion object {
        const val PREFS_NAME = "appearance"
        const val KEY_THEME = "theme_mode"
        const val KEY_FONT_SCALE = "font_scale"
    }
}
