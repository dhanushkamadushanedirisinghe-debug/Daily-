package com.example.settings

import androidx.compose.ui.graphics.Color

enum class AppUiLanguage(
    val code: String,
    val nativeLabel: String,
    val englishLabel: String
) {
    ENGLISH("en", "English", "English"),
    SINHALA("si", "සිංහල", "Sinhala");

    companion object {
        fun fromCode(code: String?): AppUiLanguage =
            entries.find { it.code.equals(code, ignoreCase = true) } ?: ENGLISH
    }
}

enum class AppBackgroundTheme(
    val isLight: Boolean,
    val swatchTop: Color,
    val swatchBottom: Color,
    val accentSwatch: Color
) {
    MIDNIGHT_STUDIO(
        isLight = false,
        swatchTop = Color(0xFF142240),
        swatchBottom = Color(0xFF0A1120),
        accentSwatch = Color(0xFF799BFF)
    ),
    OBSIDIAN_OLED(
        isLight = false,
        swatchTop = Color(0xFF141418),
        swatchBottom = Color(0xFF050507),
        accentSwatch = Color(0xFF60A5FA)
    ),
    SUNSET_PLUM(
        isLight = false,
        swatchTop = Color(0xFF2D1942),
        swatchBottom = Color(0xFF120A1E),
        accentSwatch = Color(0xFFF48FB1)
    ),
    EMERALD_FOREST(
        isLight = false,
        swatchTop = Color(0xFF0E2F2C),
        swatchBottom = Color(0xFF061616),
        accentSwatch = Color(0xFF64DFC8)
    ),
    ROYAL_CRIMSON(
        isLight = false,
        swatchTop = Color(0xFF381622),
        swatchBottom = Color(0xFF14080D),
        accentSwatch = Color(0xFFFF8A80)
    ),
    SOFT_DAYLIGHT(
        isLight = true,
        swatchTop = Color(0xFFF4F7FD),
        swatchBottom = Color(0xFFE3ECFB),
        accentSwatch = Color(0xFF2E5BFF)
    );

    companion object {
        fun fromName(name: String?): AppBackgroundTheme =
            entries.find { it.name.equals(name, ignoreCase = true) } ?: MIDNIGHT_STUDIO
    }
}

data class AppSettingsState(
    val uiLanguage: AppUiLanguage = AppUiLanguage.ENGLISH,
    val backgroundTheme: AppBackgroundTheme = AppBackgroundTheme.MIDNIGHT_STUDIO,
    val autoVideoTheme: Boolean = true,
    val autoNouns: Boolean = true
)
