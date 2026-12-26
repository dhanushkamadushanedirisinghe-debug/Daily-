package com.example.ui

import android.content.Context
import android.net.Uri
import android.util.Log
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.audio.VoiceoverSpeaker
import com.example.custom.AudioTrackMuxer
import com.example.custom.CustomAudioPlayer
import com.example.custom.CustomScriptParser
import com.example.data.AiScriptRepository
import com.example.data.ClaudeScriptRepository
import com.example.data.DailyTrendTopic
import com.example.data.DailyTrendsRepository
import com.example.model.AiGenerationState
import com.example.model.AiProvider
import com.example.model.AnimationStyle
import com.example.model.BackdropTheme
import com.example.model.CharacterPalette
import com.example.model.DailyVariationEngine
import com.example.model.ExportState
import com.example.model.HookAngle
import com.example.model.ScriptFormatter
import com.example.model.ScriptSubTab
import com.example.model.StageLayout
import com.example.model.StoryboardScene
import com.example.model.StudioPalettes
import com.example.model.StudioTab
import com.example.model.VideoCategories
import com.example.model.VideoFormat
import com.example.model.VideoLanguage
import com.example.model.VideoNouns
import com.example.model.VoiceoverProfile
import com.example.render.VideoExporter
import com.example.settings.AppSettingsStore
import com.example.util.ExportShareHelper
import android.widget.Toast
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Job
import kotlinx.coroutines.TimeoutCancellationException
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File
import kotlin.random.Random

private const val TAG = "TrendFactoryViewModel"

data class StudioUiState(
    val activeTab: StudioTab = StudioTab.CREATE,
    val scriptSubTab: ScriptSubTab = ScriptSubTab.VOICEOVER,
    val selectedCategory: String = VideoCategories.first().name,
    val durationSeconds: Int = 30,
    val language: VideoLanguage = VideoLanguage.SINHALA,
    val topic: String = "",
    val animationStyle: AnimationStyle = AnimationStyle.CARTOON_2D,
    val videoFormat: VideoFormat = VideoFormat.YT_SHORTS,
    val voiceoverProfile: VoiceoverProfile = VoiceoverProfile.FRIENDLY_BOY,
    val speakingProfile: VoiceoverProfile? = null,
    val speakingSceneNumber: Int? = null,
    val voiceStatusMessage: String? = null,
    val customVoiceoverFile: File? = null,
    val customVoiceoverName: String? = null,
    val customVoiceoverDurationMs: Long = 0L,
    val isPlayingCustomAudio: Boolean = false,
    val paletteIndex: Int = 0,
    val backdropTheme: BackdropTheme = BackdropTheme.COSMIC_GLOW,
    val stageLayout: StageLayout = StageLayout.DUAL_HOSTS,
    val hookAngle: HookAngle = HookAngle.CURIOSITY_HOOK,
    val autoVideoTheme: Boolean = true,
    val autoNouns: Boolean = true,
    val customNouns: List<String> = emptyList(),
    val todayDateBadge: String = DailyVariationEngine.todayDisplayDate(),
    val dailyTrends: List<DailyTrendTopic> = emptyList(),
    val isLoadingTrends: Boolean = false,
    val scriptText: String = "",
    val scenes: List<StoryboardScene> = emptyList(),
    val isAiScript: Boolean = false,
    val aiProvider: AiProvider = AiProvider.GEMINI,
    val lastAiProvider: AiProvider? = null,
    val isPlaying: Boolean = false,
    val playbackSeconds: Float = 0f,
    val statusMessage: String = "Ready to animate",
    val searchQuery: String = "",
    val aiState: AiGenerationState = AiGenerationState.Idle,
    val exportState: ExportState = ExportState.Idle
) {
    val palette: CharacterPalette get() = StudioPalettes[paletteIndex % StudioPalettes.size]
}

class TrendFactoryViewModel(
    private val aiRepository: AiScriptRepository = AiScriptRepository(),
    private val claudeRepository: ClaudeScriptRepository = ClaudeScriptRepository(),
    private val trendsRepository: DailyTrendsRepository = DailyTrendsRepository()
) : ViewModel() {

    private val _uiState = MutableStateFlow(StudioUiState())
    val uiState: StateFlow<StudioUiState> = _uiState.asStateFlow()

    private var exportJob: Job? = null
    private var aiJob: Job? = null
    private var trendsJob: Job? = null
    private var nounSeed: Int = 0
    private var voiceoverSpeaker: VoiceoverSpeaker? = null
    private val customAudioPlayer = CustomAudioPlayer { playing ->
        _uiState.update { it.copy(isPlayingCustomAudio = playing) }
    }

    init {
        val todayRecipe = DailyVariationEngine.recipeForCategory(
            category = VideoCategories.first().name
        )
        _uiState.update {
            it.copy(
                paletteIndex = todayRecipe.paletteIndex,
                animationStyle = todayRecipe.style,
                backdropTheme = todayRecipe.backdropTheme,
                stageLayout = todayRecipe.stageLayout,
                voiceoverProfile = todayRecipe.voiceoverProfile,
                hookAngle = todayRecipe.hookAngle,
                todayDateBadge = todayRecipe.displayDate
            )
        }
        generateConceptInternal(
            switchToPreview = false,
            statusOverride = "Today's fresh look ready (${todayRecipe.displayDate})"
        )
    }

    private fun getOrCreateSpeaker(context: Context): VoiceoverSpeaker {
        return voiceoverSpeaker ?: VoiceoverSpeaker(context) { isSpeaking, profile, sceneNum, status ->
            _uiState.update { state ->
                state.copy(
                    speakingProfile = if (isSpeaking) profile else null,
                    speakingSceneNumber = if (isSpeaking) sceneNum else null,
                    voiceStatusMessage = status,
                    statusMessage = status ?: state.statusMessage
                )
            }
        }.also { voiceoverSpeaker = it }
    }

    fun selectVoiceoverProfile(profile: VoiceoverProfile) {
        _uiState.update { state ->
            val updatedScenes = state.scenes.map { it.copy(speaker = profile) }
            state.copy(
                voiceoverProfile = profile,
                scenes = updatedScenes,
                statusMessage = "${profile.label} voiceover selected"
            )
        }
    }

    fun playFullVoiceover(context: Context, profile: VoiceoverProfile, stopAnySceneOfProfile: Boolean = false) {
        val state = _uiState.value
        val alreadySpeakingThisVoice = if (stopAnySceneOfProfile) {
            state.speakingProfile == profile
        } else {
            state.speakingProfile == profile && state.speakingSceneNumber == null
        }
        if (alreadySpeakingThisVoice) {
            stopVoiceover()
            return
        }
        _uiState.update { it.copy(voiceoverProfile = profile) }
        val lines = if (state.scenes.isNotEmpty()) {
            state.scenes.map { it.sceneNumber to it.narration }
        } else {
            state.scriptText.split(Regex("\\n+"))
                .map { it.trim() }
                .filter { it.isNotEmpty() }
                .mapIndexed { idx, line -> (idx + 1) to line }
        }
        customAudioPlayer.stop()
        getOrCreateSpeaker(context.applicationContext).speakLines(lines, profile, state.language)
    }

    fun playSceneVoiceover(context: Context, scene: StoryboardScene, profile: VoiceoverProfile) {
        val state = _uiState.value
        if (state.speakingProfile == profile && state.speakingSceneNumber == scene.sceneNumber) {
            stopVoiceover()
            return
        }
        customAudioPlayer.stop()
        _uiState.update { it.copy(voiceoverProfile = profile) }
        getOrCreateSpeaker(context).speakScene(
            text = scene.narration,
            sceneNumber = scene.sceneNumber,
            profile = profile,
            language = state.language
        )
    }

    fun stopVoiceover() {
        voiceoverSpeaker?.stop()
    }

    fun stopCustomAudio() {
        customAudioPlayer.stop()
    }

    override fun onCleared() {
        exportJob?.cancel()
        exportJob = null
        aiJob?.cancel()
        aiJob = null
        voiceoverSpeaker?.release()
        voiceoverSpeaker = null
        customAudioPlayer.stop()
        super.onCleared()
    }

    fun selectTab(tab: StudioTab) {
        _uiState.update { it.copy(activeTab = tab) }
    }

    fun selectScriptSubTab(subTab: ScriptSubTab) {
        _uiState.update { it.copy(scriptSubTab = subTab) }
    }

    fun selectCategory(category: String) {
        val current = _uiState.value
        val nextNouns = if (current.autoNouns) {
            nounSeed++
            VideoNouns.autoGenerate(category, current.topic, maxCount = 5, seed = nounSeed)
        } else {
            current.customNouns
        }
        if (current.autoVideoTheme) {
            val recipe = DailyVariationEngine.recipeForCategory(
                category = category,
                paletteCount = StudioPalettes.size
            )
            val motif = DailyVariationEngine.motifForCategoryAndTopic(
                category,
                current.topic,
                nextNouns
            )
            _uiState.update {
                it.copy(
                    selectedCategory = category,
                    paletteIndex = recipe.paletteIndex,
                    animationStyle = recipe.style,
                    backdropTheme = recipe.backdropTheme,
                    stageLayout = recipe.stageLayout,
                    hookAngle = recipe.hookAngle,
                    customNouns = nextNouns,
                    statusMessage = "$category • ${recipe.backdropTheme.shortLabel} • ${motif.label}"
                )
            }
        } else {
            _uiState.update {
                it.copy(
                    selectedCategory = category,
                    customNouns = nextNouns
                )
            }
        }
    }

    fun selectDuration(seconds: Int) {
        _uiState.update { state ->
            val clampedTime = state.playbackSeconds.coerceAtMost(seconds.toFloat())
            val rebuiltScenes = if (state.scriptText.isNotBlank()) {
                ScriptFormatter.rebuildScenesFromPlainText(
                    rawScript = state.scriptText,
                    durationSeconds = seconds,
                    existingScenes = state.scenes,
                    style = state.animationStyle,
                    defaultSpeaker = state.voiceoverProfile
                )
            } else {
                state.scenes
            }
            state.copy(
                durationSeconds = seconds,
                playbackSeconds = clampedTime,
                scenes = rebuiltScenes
            )
        }
    }

    fun selectLanguage(language: VideoLanguage) {
        _uiState.update { it.copy(language = language) }
    }

    fun updateTopic(topic: String) {
        _uiState.update { it.copy(topic = topic) }
    }

    fun selectAnimationStyle(style: AnimationStyle) {
        _uiState.update { it.copy(animationStyle = style) }
    }

    fun selectVideoFormat(format: VideoFormat) {
        _uiState.update {
            it.copy(
                videoFormat = format,
                statusMessage = "${format.label} (${format.ratioLabel}) selected"
            )
        }
    }

    fun selectAiProvider(provider: AiProvider) {
        if (_uiState.value.aiProvider != provider) {
            aiJob?.cancel()
            aiJob = null
        }
        _uiState.update {
            it.copy(
                aiProvider = provider,
                aiState = AiGenerationState.Idle,
                statusMessage = "${provider.label} selected"
            )
        }
    }

    fun cyclePalette() {
        _uiState.update { it.copy(paletteIndex = (it.paletteIndex + 1) % StudioPalettes.size) }
    }

    fun selectPalette(index: Int) {
        _uiState.update { it.copy(paletteIndex = index.coerceIn(0, StudioPalettes.lastIndex)) }
    }

    fun selectBackdropTheme(theme: BackdropTheme) {
        _uiState.update {
            it.copy(
                backdropTheme = theme,
                statusMessage = "${theme.label} backdrop selected"
            )
        }
    }

    fun selectStageLayout(layout: StageLayout) {
        _uiState.update {
            it.copy(
                stageLayout = layout,
                statusMessage = "${layout.label} layout selected"
            )
        }
    }

    fun setAutoVideoTheme(enabled: Boolean) {
        _uiState.update {
            it.copy(
                autoVideoTheme = enabled,
                statusMessage = if (enabled) "Auto video themes enabled" else "Auto video themes paused"
            )
        }
    }

    fun loadSavedNouns(context: Context) {
        val appContext = context.applicationContext
        val settings = AppSettingsStore.load(appContext)
        val saved = AppSettingsStore.loadCustomNouns(appContext)
        val resolvedNouns = if (saved.isEmpty() && settings.autoNouns) {
            nounSeed++
            val generated = VideoNouns.autoGenerate(
                category = _uiState.value.selectedCategory,
                topic = _uiState.value.topic,
                maxCount = 5,
                seed = nounSeed
            )
            AppSettingsStore.saveCustomNouns(appContext, generated)
            generated
        } else {
            saved
        }
        _uiState.update {
            it.copy(
                autoNouns = settings.autoNouns,
                customNouns = resolvedNouns
            )
        }
    }

    fun setAutoNouns(context: Context, enabled: Boolean) {
        val appContext = context.applicationContext
        AppSettingsStore.saveAutoNouns(appContext, enabled)
        val current = _uiState.value
        val nextNouns = if (enabled && current.customNouns.isEmpty()) {
            nounSeed++
            val generated = VideoNouns.autoGenerate(
                category = current.selectedCategory,
                topic = current.topic,
                maxCount = 5,
                seed = nounSeed
            )
            AppSettingsStore.saveCustomNouns(appContext, generated)
            generated
        } else {
            current.customNouns
        }
        _uiState.update {
            it.copy(
                autoNouns = enabled,
                customNouns = nextNouns,
                statusMessage = if (enabled) "Auto nouns enabled" else "Auto nouns paused"
            )
        }
    }

    fun autoFillNouns(context: Context, categoryOverride: String? = null, topicOverride: String? = null) {
        val appContext = context.applicationContext
        val current = _uiState.value
        val cat = categoryOverride ?: current.selectedCategory
        val top = topicOverride ?: current.topic
        nounSeed++
        val generated = VideoNouns.autoGenerate(
            category = cat,
            topic = top,
            maxCount = 5,
            seed = nounSeed
        )
        AppSettingsStore.saveCustomNouns(appContext, generated)
        val motif = DailyVariationEngine.motifForCategoryAndTopic(cat, top, generated)
        _uiState.update {
            it.copy(
                customNouns = generated,
                statusMessage = "Auto nouns updated (${generated.size}) • ${motif.label}"
            )
        }
    }

    fun addCustomNouns(context: Context, raw: String) {
        val incoming = VideoNouns.parseEntries(raw)
        if (incoming.isEmpty()) return
        val updated = VideoNouns.merge(_uiState.value.customNouns, incoming)
        AppSettingsStore.saveCustomNouns(context.applicationContext, updated)
        val motif = DailyVariationEngine.motifForCategoryAndTopic(
            _uiState.value.selectedCategory,
            _uiState.value.topic,
            updated
        )
        _uiState.update {
            it.copy(
                customNouns = updated,
                statusMessage = "Added nouns (${updated.size}/${VideoNouns.MAX_NOUNS}) • ${motif.label}"
            )
        }
    }

    fun removeCustomNoun(context: Context, noun: String) {
        val updated = VideoNouns.remove(_uiState.value.customNouns, noun)
        AppSettingsStore.saveCustomNouns(context.applicationContext, updated)
        _uiState.update {
            it.copy(
                customNouns = updated,
                statusMessage = if (updated.isEmpty()) "All custom nouns cleared" else "Updated nouns (${updated.size}/${VideoNouns.MAX_NOUNS})"
            )
        }
    }

    fun clearCustomNouns(context: Context) {
        AppSettingsStore.saveCustomNouns(context.applicationContext, emptyList())
        _uiState.update {
            it.copy(
                customNouns = emptyList(),
                statusMessage = "All custom nouns cleared"
            )
        }
    }

    fun attachCustomVoiceover(context: Context, uri: Uri) {
        val appContext = context.applicationContext
        customAudioPlayer.stop()
        viewModelScope.launch {
            runCatching {
                withContext(Dispatchers.IO) {
                    AudioTrackMuxer.copyAndInspectAudio(appContext, uri)
                }
            }.onSuccess { info ->
                _uiState.update {
                    it.copy(
                        customVoiceoverFile = info.cachedFile,
                        customVoiceoverName = info.displayName,
                        customVoiceoverDurationMs = info.durationMs,
                        statusMessage = "Custom voiceover attached: ${info.displayName}"
                    )
                }
                Toast.makeText(
                    appContext,
                    appContext.getString(com.example.R.string.custom_status_audio_attached, info.displayName),
                    Toast.LENGTH_SHORT
                ).show()
            }.onFailure { err ->
                Log.w(TAG, "Failed to attach custom audio", err)
                val msg = err.localizedMessage ?: "Could not load audio file."
                _uiState.update { it.copy(statusMessage = msg) }
                Toast.makeText(appContext, msg, Toast.LENGTH_LONG).show()
            }
        }
    }

    fun clearCustomVoiceover() {
        customAudioPlayer.stop()
        val existing = _uiState.value.customVoiceoverFile
        runCatching { existing?.delete() }
        _uiState.update {
            it.copy(
                customVoiceoverFile = null,
                customVoiceoverName = null,
                customVoiceoverDurationMs = 0L,
                isPlayingCustomAudio = false,
                statusMessage = "Custom voiceover removed"
            )
        }
    }

    fun toggleCustomAudioPreview() {
        val state = _uiState.value
        val file = state.customVoiceoverFile ?: return
        if (state.isPlayingCustomAudio) {
            customAudioPlayer.pause()
        } else {
            stopVoiceover()
            customAudioPlayer.play(file, (state.playbackSeconds * 1000f).toInt())
        }
    }

    fun applyCustomScript(
        context: Context? = null,
        customTitle: String,
        customCategory: String,
        rawScriptOrJs: String,
        durationSeconds: Int,
        format: VideoFormat,
        style: AnimationStyle,
        backdrop: BackdropTheme,
        paletteIndex: Int,
        voiceProfile: VoiceoverProfile,
        jumpToPreview: Boolean
    ) {
        stopVoiceover()
        customAudioPlayer.stop()
        val parsed = CustomScriptParser.parse(
            rawInput = rawScriptOrJs,
            durationSeconds = durationSeconds,
            style = style,
            defaultSpeaker = voiceProfile
        )
        val resolvedTitle = customTitle.trim()
            .ifBlank { parsed.title?.trim().orEmpty() }
            .ifBlank { "Custom Trend Video" }
        val resolvedCategory = parsed.category?.takeIf { cat ->
            VideoCategories.any { it.name.equals(cat, ignoreCase = true) }
        }?.let { matchName ->
            VideoCategories.first { it.name.equals(matchName, ignoreCase = true) }.name
        } ?: customCategory
        val resolvedNouns = if (parsed.nouns.isNotEmpty()) {
            val merged = VideoNouns.merge(_uiState.value.customNouns, parsed.nouns)
            if (context != null) {
                AppSettingsStore.saveCustomNouns(context.applicationContext, merged)
            }
            merged
        } else {
            _uiState.value.customNouns
        }

        val scenes = if (parsed.scenes.isNotEmpty()) {
            parsed.scenes
        } else {
            ScriptFormatter.buildTemplateScript(
                topic = resolvedTitle,
                durationSeconds = durationSeconds,
                language = _uiState.value.language,
                style = style,
                voiceoverProfile = voiceProfile,
                hookAngle = _uiState.value.hookAngle
            ).scenes
        }

        _uiState.update { state ->
            state.copy(
                topic = resolvedTitle,
                selectedCategory = resolvedCategory,
                durationSeconds = durationSeconds,
                videoFormat = format,
                animationStyle = style,
                backdropTheme = backdrop,
                paletteIndex = paletteIndex.coerceIn(0, StudioPalettes.lastIndex),
                voiceoverProfile = voiceProfile,
                customNouns = resolvedNouns,
                scenes = scenes,
                scriptText = ScriptFormatter.scenesToPlainText(scenes),
                isAiScript = false,
                playbackSeconds = 0f,
                statusMessage = "Custom video ready (${parsed.format.label} • ${scenes.size} scenes)",
                activeTab = if (jumpToPreview) StudioTab.PREVIEW else state.activeTab
            )
        }
    }

    fun exportCurrentAsJavaScript(): String {
        val state = _uiState.value
        return CustomScriptParser.exportAsJavaScript(
            title = state.topic,
            category = state.selectedCategory,
            durationSeconds = state.durationSeconds,
            style = state.animationStyle,
            backdrop = state.backdropTheme,
            format = state.videoFormat,
            scenes = state.scenes,
            nouns = state.customNouns
        )
    }

    fun shuffleDailyLook() {
        val current = _uiState.value
        val next = DailyVariationEngine.shuffleDifferentFrom(
            currentPaletteIndex = current.paletteIndex,
            currentStyle = current.animationStyle,
            currentBackdrop = current.backdropTheme,
            currentLayout = current.stageLayout,
            currentAngle = current.hookAngle,
            paletteCount = StudioPalettes.size
        )
        val nextNouns = if (current.autoNouns) {
            nounSeed++
            VideoNouns.autoGenerate(current.selectedCategory, current.topic, maxCount = 5, seed = nounSeed)
        } else {
            current.customNouns
        }
        _uiState.update {
            it.copy(
                paletteIndex = next.paletteIndex,
                animationStyle = next.style,
                backdropTheme = next.backdropTheme,
                stageLayout = next.stageLayout,
                hookAngle = next.hookAngle,
                voiceoverProfile = next.voiceoverProfile,
                customNouns = nextNouns,
                statusMessage = "New look: ${next.backdropTheme.shortLabel} • ${next.stageLayout.shortLabel} • ${next.hookAngle.label}"
            )
        }
    }

    fun refreshDailyTrends(context: Context, forceRefresh: Boolean = false) {
        if (trendsJob?.isActive == true && !forceRefresh) return
        trendsJob?.cancel()
        val appContext = context.applicationContext
        val language = _uiState.value.language
        _uiState.update { it.copy(isLoadingTrends = true) }
        trendsJob = viewModelScope.launch {
            val items = runCatching {
                trendsRepository.getTodayTrends(appContext, language, forceRefresh)
            }.getOrDefault(emptyList())
            _uiState.update {
                it.copy(
                    dailyTrends = items,
                    isLoadingTrends = false,
                    todayDateBadge = DailyVariationEngine.todayDisplayDate()
                )
            }
        }
    }

    fun useDailyTrend(context: Context, trend: DailyTrendTopic) {
        trendsRepository.markTopicUsed(context.applicationContext, trend.title)
        val current = _uiState.value
        val fresh = DailyVariationEngine.shuffleDifferentFrom(
            currentPaletteIndex = current.paletteIndex,
            currentStyle = current.animationStyle,
            currentBackdrop = current.backdropTheme,
            currentLayout = current.stageLayout,
            currentAngle = current.hookAngle,
            paletteCount = StudioPalettes.size
        )
        val nextNouns = if (current.autoNouns) {
            nounSeed++
            VideoNouns.autoGenerate(trend.category, trend.title, maxCount = 5, seed = nounSeed)
        } else {
            current.customNouns
        }
        if (current.autoNouns) {
            AppSettingsStore.saveCustomNouns(context.applicationContext, nextNouns)
        }
        _uiState.update {
            it.copy(
                selectedCategory = trend.category,
                topic = trend.title,
                paletteIndex = fresh.paletteIndex,
                animationStyle = fresh.style,
                backdropTheme = fresh.backdropTheme,
                stageLayout = fresh.stageLayout,
                hookAngle = fresh.hookAngle,
                customNouns = nextNouns,
                activeTab = StudioTab.CREATE
            )
        }
        generateConceptInternal(
            switchToPreview = false,
            statusOverride = "Live trend loaded with a fresh look!"
        )
    }

    fun updateSearchQuery(query: String) {
        _uiState.update { it.copy(searchQuery = query) }
    }

    fun updateScriptText(newText: String) {
        _uiState.update { state ->
            val updatedScenes = ScriptFormatter.rebuildScenesFromPlainText(
                rawScript = newText,
                durationSeconds = state.durationSeconds,
                existingScenes = state.scenes,
                style = state.animationStyle,
                defaultSpeaker = state.voiceoverProfile
            )
            state.copy(
                scriptText = newText,
                scenes = updatedScenes,
                isAiScript = false
            )
        }
    }

    fun pickRandomIdea() {
        val current = _uiState.value
        val categoryInfo = VideoCategories.find { it.name == current.selectedCategory }
            ?: VideoCategories.first()
        val chosen = categoryInfo.ideas[Random.nextInt(categoryInfo.ideas.size)]
        val fresh = if (current.autoVideoTheme) {
            DailyVariationEngine.shuffleDifferentFrom(
                currentPaletteIndex = current.paletteIndex,
                currentStyle = current.animationStyle,
                currentBackdrop = current.backdropTheme,
                currentLayout = current.stageLayout,
                currentAngle = current.hookAngle,
                paletteCount = StudioPalettes.size
            )
        } else null
        val nextNouns = if (current.autoNouns) {
            nounSeed++
            VideoNouns.autoGenerate(current.selectedCategory, chosen, maxCount = 5, seed = nounSeed)
        } else {
            current.customNouns
        }
        _uiState.update {
            it.copy(
                topic = chosen,
                paletteIndex = fresh?.paletteIndex ?: Random.nextInt(StudioPalettes.size),
                animationStyle = fresh?.style ?: it.animationStyle,
                backdropTheme = fresh?.backdropTheme ?: it.backdropTheme,
                stageLayout = fresh?.stageLayout ?: it.stageLayout,
                hookAngle = fresh?.hookAngle ?: it.hookAngle,
                customNouns = nextNouns
            )
        }
        generateConceptInternal(switchToPreview = false, statusOverride = "Video concept generated!")
    }

    fun useTrendTopic(categoryName: String, idea: String) {
        val current = _uiState.value
        val fresh = if (current.autoVideoTheme) {
            DailyVariationEngine.shuffleDifferentFrom(
                currentPaletteIndex = current.paletteIndex,
                currentStyle = current.animationStyle,
                currentBackdrop = current.backdropTheme,
                currentLayout = current.stageLayout,
                currentAngle = current.hookAngle,
                paletteCount = StudioPalettes.size
            )
        } else null
        val nextNouns = if (current.autoNouns) {
            nounSeed++
            VideoNouns.autoGenerate(categoryName, idea, maxCount = 5, seed = nounSeed)
        } else {
            current.customNouns
        }
        _uiState.update {
            it.copy(
                selectedCategory = categoryName,
                topic = idea,
                paletteIndex = fresh?.paletteIndex ?: it.paletteIndex,
                animationStyle = fresh?.style ?: it.animationStyle,
                backdropTheme = fresh?.backdropTheme ?: it.backdropTheme,
                stageLayout = fresh?.stageLayout ?: it.stageLayout,
                hookAngle = fresh?.hookAngle ?: it.hookAngle,
                customNouns = nextNouns,
                activeTab = StudioTab.CREATE
            )
        }
        generateConceptInternal(switchToPreview = false, statusOverride = "Topic loaded from Idea Bank!")
    }

    fun generateConcept(jumpToPreview: Boolean = true) {
        val current = _uiState.value
        if (current.autoVideoTheme) {
            val fresh = DailyVariationEngine.shuffleDifferentFrom(
                currentPaletteIndex = current.paletteIndex,
                currentStyle = current.animationStyle,
                currentBackdrop = current.backdropTheme,
                currentLayout = current.stageLayout,
                currentAngle = current.hookAngle,
                paletteCount = StudioPalettes.size
            )
            _uiState.update {
                it.copy(
                    paletteIndex = fresh.paletteIndex,
                    animationStyle = fresh.style,
                    backdropTheme = fresh.backdropTheme,
                    stageLayout = fresh.stageLayout,
                    hookAngle = fresh.hookAngle
                )
            }
        }
        generateConceptInternal(
            switchToPreview = jumpToPreview,
            statusOverride = "Video concept generated!"
        )
    }

    private fun generateConceptInternal(switchToPreview: Boolean, statusOverride: String) {
        if (_uiState.value.speakingProfile != null) {
            stopVoiceover()
        }
        val current = _uiState.value
        val categoryInfo = VideoCategories.find { it.name == current.selectedCategory }
            ?: VideoCategories.first()
        val resolvedTopic = current.topic.trim().ifBlank {
            categoryInfo.ideas[Random.nextInt(categoryInfo.ideas.size)]
        }
        val generated = ScriptFormatter.buildTemplateScript(
            topic = resolvedTopic,
            durationSeconds = current.durationSeconds,
            language = current.language,
            style = current.animationStyle,
            voiceoverProfile = current.voiceoverProfile,
            hookAngle = current.hookAngle
        )
        val nextNouns = if (current.autoNouns) {
            nounSeed++
            VideoNouns.autoGenerate(current.selectedCategory, resolvedTopic, maxCount = 5, seed = nounSeed)
        } else {
            current.customNouns
        }
        _uiState.update { state ->
            state.copy(
                topic = resolvedTopic,
                scriptText = ScriptFormatter.scenesToPlainText(generated.scenes),
                scenes = generated.scenes,
                customNouns = nextNouns,
                isAiScript = false,
                playbackSeconds = 0f,
                statusMessage = statusOverride,
                aiState = AiGenerationState.Idle,
                activeTab = if (switchToPreview) StudioTab.PREVIEW else state.activeTab
            )
        }
    }

    fun generateTemplateScriptOnly() {
        if (_uiState.value.speakingProfile != null) {
            stopVoiceover()
        }
        val current = _uiState.value
        val resolvedTopic = current.topic.trim().ifBlank { "Amazing Daily Story" }
        val generated = ScriptFormatter.buildTemplateScript(
            topic = resolvedTopic,
            durationSeconds = current.durationSeconds,
            language = current.language,
            style = current.animationStyle,
            voiceoverProfile = current.voiceoverProfile,
            hookAngle = current.hookAngle
        )
        _uiState.update {
            it.copy(
                scriptText = ScriptFormatter.scenesToPlainText(generated.scenes),
                scenes = generated.scenes,
                isAiScript = false,
                statusMessage = "Quick script updated!"
            )
        }
    }

    fun generateWithGeminiAi(enhanceExisting: Boolean = false) {
        if (aiJob?.isActive == true) return
        val current = _uiState.value
        val provider = current.aiProvider
        val categoryInfo = VideoCategories.find { it.name == current.selectedCategory }
            ?: VideoCategories.first()
        val resolvedTopic = current.topic.trim().ifBlank {
            categoryInfo.ideas.first()
        }

        val fresh = if (!enhanceExisting && current.autoVideoTheme) {
            DailyVariationEngine.shuffleDifferentFrom(
                currentPaletteIndex = current.paletteIndex,
                currentStyle = current.animationStyle,
                currentBackdrop = current.backdropTheme,
                currentLayout = current.stageLayout,
                currentAngle = current.hookAngle,
                paletteCount = StudioPalettes.size
            )
        } else null
        val activeHookAngle = fresh?.hookAngle ?: current.hookAngle
        val activeStyle = fresh?.style ?: current.animationStyle

        val activeNouns = if (!enhanceExisting && current.autoNouns) {
            nounSeed++
            VideoNouns.autoGenerate(current.selectedCategory, resolvedTopic, maxCount = 5, seed = nounSeed)
        } else {
            current.customNouns
        }

        _uiState.update {
            it.copy(
                topic = resolvedTopic,
                paletteIndex = fresh?.paletteIndex ?: it.paletteIndex,
                animationStyle = activeStyle,
                backdropTheme = fresh?.backdropTheme ?: it.backdropTheme,
                stageLayout = fresh?.stageLayout ?: it.stageLayout,
                hookAngle = activeHookAngle,
                customNouns = activeNouns,
                aiState = AiGenerationState.Loading,
                statusMessage = "${provider.label} is crafting your script & scenes…"
            )
        }

        aiJob = viewModelScope.launch {
            try {
                val result = when (provider) {
                    AiProvider.GEMINI -> aiRepository.generateScriptAndStoryboard(
                        category = current.selectedCategory,
                        topic = resolvedTopic,
                        durationSeconds = current.durationSeconds,
                        language = current.language,
                        style = activeStyle,
                        voiceoverProfile = current.voiceoverProfile,
                        videoFormat = current.videoFormat,
                        hookAngle = activeHookAngle,
                        existingDraft = if (enhanceExisting) current.scriptText else "",
                        customNouns = current.customNouns,
                        onProgress = { progressLabel ->
                            _uiState.update { state ->
                                state.copy(
                                    aiState = AiGenerationState.Streaming(progressLabel),
                                    statusMessage = progressLabel
                                )
                            }
                        }
                    )

                    AiProvider.CLAUDE -> claudeRepository.generateScriptAndStoryboard(
                        category = current.selectedCategory,
                        topic = resolvedTopic,
                        durationSeconds = current.durationSeconds,
                        language = current.language,
                        style = activeStyle,
                        voiceoverProfile = current.voiceoverProfile,
                        videoFormat = current.videoFormat,
                        hookAngle = activeHookAngle,
                        existingDraft = if (enhanceExisting) current.scriptText else "",
                        customNouns = current.customNouns,
                        onProgress = { progressLabel ->
                            _uiState.update { state ->
                                state.copy(
                                    aiState = AiGenerationState.Streaming(progressLabel),
                                    statusMessage = progressLabel
                                )
                            }
                        }
                    )
                }
                _uiState.update { state ->
                    state.copy(
                        topic = result.title,
                        scriptText = ScriptFormatter.scenesToPlainText(result.scenes),
                        scenes = result.scenes,
                        isAiScript = true,
                        lastAiProvider = provider,
                        playbackSeconds = 0f,
                        aiState = AiGenerationState.Idle,
                        statusMessage = "${provider.label} script & storyboard ready!",
                        activeTab = StudioTab.SCRIPT,
                        scriptSubTab = ScriptSubTab.STORYBOARD
                    )
                }
            } catch (e: TimeoutCancellationException) {
                Log.e(TAG, "${provider.label} script generation timed out", e)
                _uiState.update {
                    it.copy(
                        aiState = AiGenerationState.Error("${provider.label} request timed out. Please try again."),
                        statusMessage = "${provider.label} request timed out."
                    )
                }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.e(TAG, "${provider.label} generation failed", e)
                val msg = e.localizedMessage?.takeIf { it.isNotBlank() }
                    ?: "${provider.label} generation failed. Please check your connection and try again."
                _uiState.update {
                    it.copy(
                        aiState = AiGenerationState.Error(msg),
                        statusMessage = msg
                    )
                }
            }
        }
    }

    fun dismissAiError() {
        _uiState.update { it.copy(aiState = AiGenerationState.Idle) }
    }

    fun togglePlayback() {
        _uiState.update { state ->
            val nextPlay = !state.isPlaying
            val restartIfEnded = nextPlay && state.playbackSeconds >= state.durationSeconds.toFloat()
            state.copy(
                isPlaying = nextPlay,
                playbackSeconds = if (restartIfEnded) 0f else state.playbackSeconds,
                statusMessage = if (nextPlay) "Animation playing" else "Paused"
            )
        }
    }

    fun restartPlayback() {
        _uiState.update {
            it.copy(
                playbackSeconds = 0f,
                isPlaying = true,
                statusMessage = "Animation playing"
            )
        }
    }

    fun seekTo(seconds: Float) {
        _uiState.update { state ->
            state.copy(
                playbackSeconds = seconds.coerceIn(0f, state.durationSeconds.toFloat())
            )
        }
    }

    fun advanceFrame(deltaSeconds: Float) {
        _uiState.update { state ->
            if (!state.isPlaying) return@update state
            val next = state.playbackSeconds + deltaSeconds
            if (next >= state.durationSeconds.toFloat()) {
                state.copy(playbackSeconds = 0f)
            } else {
                state.copy(playbackSeconds = next)
            }
        }
    }

    fun startMp4Export(context: Context) {
        if (exportJob?.isActive == true) return
        val appContext = context.applicationContext
        val snapshot = _uiState.value

        _uiState.update {
            it.copy(
                isPlaying = false,
                exportState = ExportState.Exporting(0f, 0),
                statusMessage = "Preparing MP4 export…"
            )
        }

        exportJob = viewModelScope.launch {
            try {
                val rawVideoFile = VideoExporter.exportMp4(
                    context = appContext,
                    title = snapshot.topic.ifBlank { "Daily Trend Video" },
                    category = snapshot.selectedCategory,
                    durationSeconds = snapshot.durationSeconds,
                    style = snapshot.animationStyle,
                    palette = snapshot.palette,
                    scenes = snapshot.scenes,
                    activeVoiceover = snapshot.voiceoverProfile,
                    videoFormat = snapshot.videoFormat,
                    backdropTheme = snapshot.backdropTheme,
                    stageLayout = snapshot.stageLayout,
                    autoThemeChange = snapshot.autoVideoTheme,
                    customNouns = snapshot.customNouns,
                    onProgress = { progress ->
                        val pct = (progress * 90f).toInt().coerceIn(0, 90)
                        _uiState.update { state ->
                            state.copy(
                                exportState = ExportState.Exporting(progress * 0.9f, pct),
                                statusMessage = "Rendering MP4… $pct%"
                            )
                        }
                    }
                )
                val customAudio = snapshot.customVoiceoverFile
                val (file, audioMuxed, muxNote) = if (customAudio != null && customAudio.exists()) {
                    _uiState.update { state ->
                        state.copy(
                            exportState = ExportState.Exporting(0.94f, 94),
                            statusMessage = "Attaching custom voiceover audio…"
                        )
                    }
                    val muxRes = AudioTrackMuxer.muxAudioIntoVideo(
                        context = appContext,
                        videoFile = rawVideoFile,
                        audioFile = customAudio,
                        maxDurationSeconds = snapshot.durationSeconds
                    )
                    Triple(muxRes.outputFile, muxRes.audioMuxed, muxRes.note)
                } else {
                    Triple(rawVideoFile, false, null)
                }
                val saved = runCatching {
                    withContext(Dispatchers.IO) {
                        ExportShareHelper.saveVideoToGallery(
                            context = appContext,
                            sourceFile = file,
                            formatSlug = snapshot.videoFormat.name.lowercase()
                        )
                    }
                }.onFailure { err ->
                    Log.w(TAG, "Auto-save to Gallery failed; user can still use Save Copy", err)
                }.getOrNull()

                val statusText = when {
                    saved != null && audioMuxed -> appContext.getString(com.example.R.string.custom_status_audio_muxed)
                    saved != null && muxNote != null -> muxNote
                    saved != null -> "Downloaded to Gallery: Movies/TrendFactory"
                    else -> "MP4 ready! Tap Save Copy or Share."
                }

                if (saved != null) {
                    Toast.makeText(
                        appContext,
                        "Saved to Gallery: Movies/TrendFactory/${saved.displayName}",
                        Toast.LENGTH_LONG
                    ).show()
                }

                _uiState.update {
                    it.copy(
                        exportState = ExportState.Completed(
                            file = file,
                            savedUri = saved?.uri,
                            savedLocation = saved?.locationLabel
                        ),
                        statusMessage = statusText
                    )
                }
            } catch (e: CancellationException) {
                _uiState.update {
                    it.copy(
                        exportState = ExportState.Cancelled,
                        statusMessage = "MP4 export cancelled."
                    )
                }
                throw e
            } catch (e: Exception) {
                Log.e(TAG, "MP4 export failed", e)
                val msg = e.localizedMessage?.takeIf { it.isNotBlank() }
                    ?: "Video export failed on this device."
                _uiState.update {
                    it.copy(
                        exportState = ExportState.Error(msg),
                        statusMessage = msg
                    )
                }
            }
        }
    }

    fun cancelExport() {
        exportJob?.cancel()
        exportJob = null
    }

    fun resetExportState() {
        _uiState.update { it.copy(exportState = ExportState.Idle) }
    }

    fun buildSrtContent(): String {
        val state = _uiState.value
        return ScriptFormatter.buildSrt(state.scriptText, state.durationSeconds)
    }
}
