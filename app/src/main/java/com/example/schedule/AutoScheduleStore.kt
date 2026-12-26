package com.example.schedule

import android.content.Context
import android.content.SharedPreferences
import com.example.model.AnimationStyle
import com.example.model.VideoFormat
import com.example.model.VideoLanguage
import org.json.JSONArray
import org.json.JSONObject

object AutoScheduleStore {

    private const val PREFS_NAME = "trend_factory_auto_schedule"
    private const val KEY_CONFIG = "schedule_config_json"
    private const val KEY_HISTORY = "schedule_history_json"
    private const val MAX_HISTORY = 20

    private fun prefs(context: Context): SharedPreferences =
        context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)

    fun loadConfig(context: Context): AutoScheduleConfig {
        val raw = prefs(context).getString(KEY_CONFIG, null) ?: return AutoScheduleConfig()
        return runCatching {
            val obj = JSONObject(raw)
            val slotsArray = obj.optJSONArray("slots")
            val slots = if (slotsArray != null && slotsArray.length() > 0) {
                (0 until slotsArray.length()).mapNotNull { idx ->
                    val s = slotsArray.optJSONObject(idx) ?: return@mapNotNull null
                    ScheduleSlot(
                        id = s.optString("id", "slot_$idx"),
                        hour = s.optInt("hour", 6).coerceIn(0, 23),
                        minute = s.optInt("minute", 0).coerceIn(0, 59),
                        enabled = s.optBoolean("enabled", true)
                    )
                }.ifEmpty { defaultScheduleSlots() }
            } else {
                defaultScheduleSlots()
            }

            AutoScheduleConfig(
                masterEnabled = obj.optBoolean("masterEnabled", false),
                slots = slots,
                fixedCategory = obj.optString("fixedCategory", "").takeIf { it.isNotBlank() },
                durationSeconds = obj.optInt("durationSeconds", 30).coerceIn(30, 300),
                language = enumOrDefault(obj.optString("language"), VideoLanguage.SINHALA),
                style = enumOrDefault(obj.optString("style"), AnimationStyle.CARTOON_2D),
                videoFormat = enumOrDefault(obj.optString("videoFormat"), VideoFormat.YT_SHORTS),
                voiceMode = enumOrDefault(obj.optString("voiceMode"), AutoVoiceMode.ALTERNATE),
                scriptSource = enumOrDefault(
                    obj.optString("scriptSource"),
                    AutoScriptSource.GEMINI_WITH_FALLBACK
                ),
                dailyVarietyMode = obj.optBoolean("dailyVarietyMode", true),
                rotationIndex = obj.optInt("rotationIndex", 0).coerceAtLeast(0)
            )
        }.getOrDefault(AutoScheduleConfig())
    }

    fun saveConfig(context: Context, config: AutoScheduleConfig) {
        val slotsJson = JSONArray().apply {
            config.slots.forEach { slot ->
                put(
                    JSONObject().apply {
                        put("id", slot.id)
                        put("hour", slot.hour)
                        put("minute", slot.minute)
                        put("enabled", slot.enabled)
                    }
                )
            }
        }
        val obj = JSONObject().apply {
            put("masterEnabled", config.masterEnabled)
            put("slots", slotsJson)
            put("fixedCategory", config.fixedCategory.orEmpty())
            put("durationSeconds", config.durationSeconds)
            put("language", config.language.name)
            put("style", config.style.name)
            put("videoFormat", config.videoFormat.name)
            put("voiceMode", config.voiceMode.name)
            put("scriptSource", config.scriptSource.name)
            put("dailyVarietyMode", config.dailyVarietyMode)
            put("rotationIndex", config.rotationIndex)
        }
        prefs(context).edit().putString(KEY_CONFIG, obj.toString()).apply()
    }

    fun incrementAndGetRotationIndex(context: Context): Int {
        val current = loadConfig(context)
        val used = current.rotationIndex
        saveConfig(context, current.copy(rotationIndex = used + 1))
        return used
    }

    fun loadHistory(context: Context): List<AutoRunRecord> {
        val raw = prefs(context).getString(KEY_HISTORY, null) ?: return emptyList()
        return runCatching {
            val arr = JSONArray(raw)
            (0 until arr.length()).mapNotNull { idx ->
                val obj = arr.optJSONObject(idx) ?: return@mapNotNull null
                AutoRunRecord(
                    id = obj.optString("id", "run_$idx"),
                    timestampMillis = obj.optLong("timestampMillis", 0L),
                    slotLabel = obj.optString("slotLabel", "Scheduled"),
                    topic = obj.optString("topic", "Daily Trend Video"),
                    category = obj.optString("category", "Trending News"),
                    formatLabel = obj.optString("formatLabel", "YT Shorts"),
                    voiceLabel = obj.optString("voiceLabel", "Boy"),
                    usedAi = obj.optBoolean("usedAi", false),
                    success = obj.optBoolean("success", false),
                    savedLocation = obj.optString("savedLocation", "").takeIf { it.isNotBlank() },
                    savedUri = obj.optString("savedUri", "").takeIf { it.isNotBlank() },
                    lookLabel = obj.optString("lookLabel", "").takeIf { it.isNotBlank() },
                    errorMessage = obj.optString("errorMessage", "").takeIf { it.isNotBlank() }
                )
            }
        }.getOrDefault(emptyList())
    }

    fun appendHistory(context: Context, record: AutoRunRecord) {
        val updated = (listOf(record) + loadHistory(context)).take(MAX_HISTORY)
        val arr = JSONArray().apply {
            updated.forEach { rec ->
                put(
                    JSONObject().apply {
                        put("id", rec.id)
                        put("timestampMillis", rec.timestampMillis)
                        put("slotLabel", rec.slotLabel)
                        put("topic", rec.topic)
                        put("category", rec.category)
                        put("formatLabel", rec.formatLabel)
                        put("voiceLabel", rec.voiceLabel)
                        put("usedAi", rec.usedAi)
                        put("success", rec.success)
                        put("savedLocation", rec.savedLocation.orEmpty())
                        put("savedUri", rec.savedUri.orEmpty())
                        put("lookLabel", rec.lookLabel.orEmpty())
                        put("errorMessage", rec.errorMessage.orEmpty())
                    }
                )
            }
        }
        prefs(context).edit().putString(KEY_HISTORY, arr.toString()).apply()
    }

    fun clearHistory(context: Context) {
        prefs(context).edit().remove(KEY_HISTORY).apply()
    }

    fun registerChangeListener(
        context: Context,
        listener: SharedPreferences.OnSharedPreferenceChangeListener
    ) {
        prefs(context).registerOnSharedPreferenceChangeListener(listener)
    }

    fun unregisterChangeListener(
        context: Context,
        listener: SharedPreferences.OnSharedPreferenceChangeListener
    ) {
        prefs(context).unregisterOnSharedPreferenceChangeListener(listener)
    }

    private inline fun <reified T : Enum<T>> enumOrDefault(name: String?, default: T): T {
        if (name.isNullOrBlank()) return default
        return enumValues<T>().firstOrNull { it.name == name } ?: default
    }
}
