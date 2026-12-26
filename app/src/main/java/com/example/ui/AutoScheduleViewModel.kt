package com.example.ui

import android.app.Application
import android.content.SharedPreferences
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import androidx.work.WorkInfo
import androidx.work.WorkManager
import com.example.model.AnimationStyle
import com.example.model.VideoFormat
import com.example.model.VideoLanguage
import com.example.schedule.AutoRunRecord
import com.example.schedule.AutoScheduleConfig
import com.example.schedule.AutoScheduleStore
import com.example.schedule.AutoScriptSource
import com.example.schedule.AutoVideoScheduler
import com.example.schedule.AutoVideoWorker
import com.example.schedule.AutoVoiceMode
import com.example.schedule.findNextScheduledSlot
import com.example.schedule.formatNextRunLabel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

data class AutoScheduleUiState(
    val config: AutoScheduleConfig = AutoScheduleConfig(),
    val history: List<AutoRunRecord> = emptyList(),
    val isRunningNow: Boolean = false,
    val runningProgressPct: Int = 0,
    val runningStatusText: String? = null
) {
    val nextRunSummary: String
        get() {
            if (!config.masterEnabled) return "Turn on to schedule 4 daily videos"
            val next = findNextScheduledSlot(config)
                ?: return "Enable at least one time slot"
            return "Next: ${formatNextRunLabel(next.second)} (${next.first.periodLabel()})"
        }

    val enabledSlotCount: Int
        get() = config.slots.count { it.enabled }
}

class AutoScheduleViewModel(application: Application) : AndroidViewModel(application) {

    private val appContext = application.applicationContext
    private val _uiState = MutableStateFlow(
        AutoScheduleUiState(
            config = AutoScheduleStore.loadConfig(appContext),
            history = AutoScheduleStore.loadHistory(appContext)
        )
    )
    val uiState: StateFlow<AutoScheduleUiState> = _uiState.asStateFlow()

    private val prefListener = SharedPreferences.OnSharedPreferenceChangeListener { _, _ ->
        _uiState.update { state ->
            state.copy(
                config = AutoScheduleStore.loadConfig(appContext),
                history = AutoScheduleStore.loadHistory(appContext)
            )
        }
    }

    init {
        AutoScheduleStore.registerChangeListener(appContext, prefListener)
        observeActiveWork()
    }

    private fun observeActiveWork() {
        viewModelScope.launch {
            WorkManager.getInstance(appContext)
                .getWorkInfosByTagFlow(AutoVideoScheduler.WORK_TAG_AUTO)
                .collect { infos ->
                    val active = infos.firstOrNull { it.state == WorkInfo.State.RUNNING }
                    if (active != null) {
                        val pct = active.progress.getInt(AutoVideoWorker.KEY_PROGRESS_PCT, 0)
                        val label = active.progress.getString(AutoVideoWorker.KEY_PROGRESS_LABEL)
                        _uiState.update {
                            it.copy(
                                isRunningNow = true,
                                runningProgressPct = pct,
                                runningStatusText = label ?: "Generating video for Gallery…"
                            )
                        }
                    } else {
                        _uiState.update {
                            it.copy(
                                isRunningNow = false,
                                runningProgressPct = 0,
                                runningStatusText = null
                            )
                        }
                    }
                }
        }
    }

    override fun onCleared() {
        AutoScheduleStore.unregisterChangeListener(appContext, prefListener)
        super.onCleared()
    }

    private fun updateAndPersist(transform: (AutoScheduleConfig) -> AutoScheduleConfig) {
        val next = transform(_uiState.value.config)
        AutoScheduleStore.saveConfig(appContext, next)
        AutoVideoScheduler.syncSchedules(appContext, next)
        _uiState.update { it.copy(config = next) }
    }

    fun setMasterEnabled(enabled: Boolean) {
        updateAndPersist { it.copy(masterEnabled = enabled) }
    }

    fun toggleSlot(slotId: String, enabled: Boolean) {
        updateAndPersist { cfg ->
            cfg.copy(
                slots = cfg.slots.map { if (it.id == slotId) it.copy(enabled = enabled) else it }
            )
        }
    }

    fun updateSlotTime(slotId: String, hour: Int, minute: Int) {
        updateAndPersist { cfg ->
            cfg.copy(
                slots = cfg.slots.map {
                    if (it.id == slotId) {
                        it.copy(hour = hour.coerceIn(0, 23), minute = minute.coerceIn(0, 59))
                    } else {
                        it
                    }
                }
            )
        }
    }

    fun selectCategory(fixedCategory: String?) {
        updateAndPersist { it.copy(fixedCategory = fixedCategory) }
    }

    fun selectDuration(seconds: Int) {
        updateAndPersist { it.copy(durationSeconds = seconds) }
    }

    fun selectLanguage(language: VideoLanguage) {
        updateAndPersist { it.copy(language = language) }
    }

    fun selectStyle(style: AnimationStyle) {
        updateAndPersist { it.copy(style = style) }
    }

    fun selectVideoFormat(format: VideoFormat) {
        updateAndPersist { it.copy(videoFormat = format) }
    }

    fun selectVoiceMode(mode: AutoVoiceMode) {
        updateAndPersist { it.copy(voiceMode = mode) }
    }

    fun selectScriptSource(source: AutoScriptSource) {
        updateAndPersist { it.copy(scriptSource = source) }
    }

    fun setDailyVarietyMode(enabled: Boolean) {
        updateAndPersist { it.copy(dailyVarietyMode = enabled) }
    }

    fun runNow() {
        if (_uiState.value.isRunningNow) return
        _uiState.update {
            it.copy(
                isRunningNow = true,
                runningProgressPct = 2,
                runningStatusText = "Starting auto video job…"
            )
        }
        AutoVideoScheduler.runNow(appContext)
    }

    fun clearHistory() {
        AutoScheduleStore.clearHistory(appContext)
        _uiState.update { it.copy(history = emptyList()) }
    }
}
