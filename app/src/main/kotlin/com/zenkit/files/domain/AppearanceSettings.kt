package com.zenkit.files.domain

/** 主题模式：跟随系统 / 浅色 / 深色。 */
enum class ThemeMode {
    SYSTEM,
    LIGHT,
    DARK;

    fun isDark(systemDark: Boolean): Boolean = when (this) {
        SYSTEM -> systemDark
        LIGHT -> false
        DARK -> true
    }

    companion object {
        fun fromStored(raw: String?): ThemeMode = entries.firstOrNull { it.name == raw } ?: SYSTEM
    }
}

/** 界面字号档位，相对系统字体缩放再叠加倍率。 */
enum class FontScaleOption(val scale: Float) {
    SMALL(0.9f),
    STANDARD(1.0f),
    LARGE(1.15f),
    EXTRA_LARGE(1.3f),
    ;

    companion object {
        fun fromStored(raw: String?): FontScaleOption = entries.firstOrNull { it.name == raw } ?: STANDARD
    }
}

data class AppearanceSettings(
    val themeMode: ThemeMode = ThemeMode.SYSTEM,
    val fontScale: FontScaleOption = FontScaleOption.STANDARD,
) {
    fun isDark(systemDark: Boolean): Boolean = themeMode.isDark(systemDark)

    companion object {
        val Default = AppearanceSettings()

        /** 从持久化的名称解析；空值或无法识别的值回退到默认设置。 */
        fun fromStored(themeRaw: String?, fontRaw: String?): AppearanceSettings = AppearanceSettings(
            themeMode = ThemeMode.fromStored(themeRaw),
            fontScale = FontScaleOption.fromStored(fontRaw),
        )
    }
}
