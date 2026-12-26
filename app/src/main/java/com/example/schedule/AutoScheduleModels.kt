package com.example.schedule

import com.example.model.AnimationStyle
import com.example.model.VideoFormat
import com.example.model.VideoLanguage
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale

data class ScheduleSlot(
    val id: String,
    val hour: Int,
    val minute: Int,
    val enabled: Boolean = true
) {
    val requestCode: Int
        get() = when (id) {
            "slot_06" -> 600
            "slot_12" -> 1200
            "slot_18" -> 1800
            "slot_00" -> 2400
            else -> id.hashCode() and 0x7FFF
        }

    fun formattedTime(): String = formatSlotTime(hour, minute)

    fun periodLabel(): String = when (hour) {
        in 5..11 -> "Morning"
        in 12..16 -> "Midday"
        in 17..20 -> "Evening"
        else -> "Midnight"
    }
}

enum class AutoVoiceMode(val label: String) {
    FRIENDLY_BOY("Boy"),
    FRIENDLY_GIRL("Girl"),
    ALTERNATE("Boy & Girl")
}

enum class AutoScriptSource(val label: String) {
    GEMINI_WITH_FALLBACK("Gemini AI"),
    FAST_TEMPLATE("Template")
}

data class AutoScheduleConfig(
    val masterEnabled: Boolean = false,
    val slots: List<ScheduleSlot> = defaultScheduleSlots(),
    val fixedCategory: String? = null, // null = rotate through all 16 categories
    val durationSeconds: Int = 30,
    val language: VideoLanguage = VideoLanguage.SINHALA,
    val style: AnimationStyle = AnimationStyle.CARTOON_2D,
    val videoFormat: VideoFormat = VideoFormat.YT_SHORTS,
    val voiceMode: AutoVoiceMode = AutoVoiceMode.ALTERNATE,
    val scriptSource: AutoScriptSource = AutoScriptSource.GEMINI_WITH_FALLBACK,
    val dailyVarietyMode: Boolean = true,
    val rotationIndex: Int = 0
)

data class AutoRunRecord(
    val id: String,
    val timestampMillis: Long,
    val slotLabel: String,
    val topic: String,
    val category: String,
    val formatLabel: String,
    val voiceLabel: String,
    val usedAi: Boolean,
    val success: Boolean,
    val savedLocation: String?,
    val savedUri: String?,
    val lookLabel: String? = null,
    val errorMessage: String? = null
)

fun defaultScheduleSlots(): List<ScheduleSlot> = listOf(
    ScheduleSlot(id = "slot_06", hour = 6, minute = 0, enabled = true),
    ScheduleSlot(id = "slot_12", hour = 12, minute = 0, enabled = true),
    ScheduleSlot(id = "slot_18", hour = 18, minute = 0, enabled = true),
    ScheduleSlot(id = "slot_00", hour = 0, minute = 0, enabled = true)
)

fun formatSlotTime(hour: Int, minute: Int): String {
    val safeH = hour.coerceIn(0, 23)
    val safeM = minute.coerceIn(0, 59)
    val period = if (safeH < 12) "AM" else "PM"
    val displayH = when {
        safeH == 0 -> 12
        safeH > 12 -> safeH - 12
        else -> safeH
    }
    return "$displayH:${safeM.toString().padStart(2, '0')} $period"
}

/**
 * Returns the next wall-clock timestamp (strictly in the future relative to [nowMillis])
 * matching [hour]:[minute] in the device's local timezone.
 */
fun computeNextTriggerMillis(
    hour: Int,
    minute: Int,
    nowMillis: Long = System.currentTimeMillis()
): Long {
    val cal = Calendar.getInstance().apply {
        timeInMillis = nowMillis
        set(Calendar.HOUR_OF_DAY, hour.coerceIn(0, 23))
        set(Calendar.MINUTE, minute.coerceIn(0, 59))
        set(Calendar.SECOND, 0)
        set(Calendar.MILLISECOND, 0)
    }
    if (cal.timeInMillis <= nowMillis + 1_000L) {
        cal.add(Calendar.DAY_OF_YEAR, 1)
    }
    return cal.timeInMillis
}

fun findNextScheduledSlot(
    config: AutoScheduleConfig,
    nowMillis: Long = System.currentTimeMillis()
): Pair<ScheduleSlot, Long>? {
    if (!config.masterEnabled) return null
    return config.slots
        .filter { it.enabled }
        .map { slot -> slot to computeNextTriggerMillis(slot.hour, slot.minute, nowMillis) }
        .minByOrNull { it.second }
}

fun formatNextRunLabel(
    triggerMillis: Long,
    nowMillis: Long = System.currentTimeMillis()
): String {
    val nowCal = Calendar.getInstance().apply { timeInMillis = nowMillis }
    val targetCal = Calendar.getInstance().apply { timeInMillis = triggerMillis }
    val isToday = nowCal.get(Calendar.YEAR) == targetCal.get(Calendar.YEAR) &&
        nowCal.get(Calendar.DAY_OF_YEAR) == targetCal.get(Calendar.DAY_OF_YEAR)
    val tomorrowCal = (nowCal.clone() as Calendar).apply { add(Calendar.DAY_OF_YEAR, 1) }
    val isTomorrow = tomorrowCal.get(Calendar.YEAR) == targetCal.get(Calendar.YEAR) &&
        tomorrowCal.get(Calendar.DAY_OF_YEAR) == targetCal.get(Calendar.DAY_OF_YEAR)

    val timeText = formatSlotTime(
        targetCal.get(Calendar.HOUR_OF_DAY),
        targetCal.get(Calendar.MINUTE)
    )
    return when {
        isToday -> "Today, $timeText"
        isTomorrow -> "Tomorrow, $timeText"
        else -> {
            val dayFmt = SimpleDateFormat("EEE, MMM d", Locale.US)
            "${dayFmt.format(Date(triggerMillis))}, $timeText"
        }
    }
}

fun formatHistoryTimestamp(timestampMillis: Long): String {
    val fmt = SimpleDateFormat("MMM d • h:mm a", Locale.US)
    return fmt.format(Date(timestampMillis))
}
