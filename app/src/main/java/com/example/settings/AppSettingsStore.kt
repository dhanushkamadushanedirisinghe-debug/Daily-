package com.example.settings

import android.content.Context
import android.content.res.Configuration
import java.util.Locale

object AppSettingsStore {
    private const val PREFS_NAME = "trend_factory_app_settings"
    private const val KEY_UI_LANGUAGE = "ui_language"
    private const val KEY_BG_THEME = "app_background_theme"
    private const val KEY_AUTO_VIDEO_THEME = "auto_video_theme"
    private const val KEY_AUTO_NOUNS = "auto_video_nouns"
    private const val KEY_CUSTOM_NOUNS = "custom_video_nouns"

    fun load(context: Context): AppSettingsState {
        val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        val lang = AppUiLanguage.fromCode(prefs.getString(KEY_UI_LANGUAGE, null))
        val theme = AppBackgroundTheme.fromName(prefs.getString(KEY_BG_THEME, null))
        val autoTheme = prefs.getBoolean(KEY_AUTO_VIDEO_THEME, true)
        val autoNouns = prefs.getBoolean(KEY_AUTO_NOUNS, true)
        return AppSettingsState(
            uiLanguage = lang,
            backgroundTheme = theme,
            autoVideoTheme = autoTheme,
            autoNouns = autoNouns
        )
    }

    fun saveLanguage(context: Context, language: AppUiLanguage) {
        context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            .edit()
            .putString(KEY_UI_LANGUAGE, language.code)
            .apply()
    }

    fun saveBackgroundTheme(context: Context, theme: AppBackgroundTheme) {
        context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            .edit()
            .putString(KEY_BG_THEME, theme.name)
            .apply()
    }

    fun saveAutoVideoTheme(context: Context, enabled: Boolean) {
        context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            .edit()
            .putBoolean(KEY_AUTO_VIDEO_THEME, enabled)
            .apply()
    }

    fun saveAutoNouns(context: Context, enabled: Boolean) {
        context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            .edit()
            .putBoolean(KEY_AUTO_NOUNS, enabled)
            .apply()
    }

    fun loadCustomNouns(context: Context): List<String> {
        val raw = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            .getString(KEY_CUSTOM_NOUNS, null)
        return com.example.model.VideoNouns.deserialize(raw)
    }

    fun saveCustomNouns(context: Context, nouns: List<String>) {
        context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            .edit()
            .putString(KEY_CUSTOM_NOUNS, com.example.model.VideoNouns.serialize(nouns))
            .apply()
    }

    /**
     * Wraps a base Context with the user's saved English or Sinhala locale so every
     * Android string resource resolves seamlessly across Activities and Compose UI.
     */
    fun wrapContext(base: Context): Context {
        val lang = load(base).uiLanguage
        val locale = Locale.forLanguageTag(lang.code)
        Locale.setDefault(locale)
        val config = Configuration(base.resources.configuration)
        config.setLocale(locale)
        config.setLayoutDirection(locale)
        return base.createConfigurationContext(config)
    }
}
