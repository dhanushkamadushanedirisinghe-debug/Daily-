package com.example.data

import android.util.Log
import com.example.model.AiProvider
import com.example.model.AnimationStyle
import com.example.model.GeneratedVideoScript
import com.example.model.HookAngle
import com.example.model.StoryboardScene
import com.example.model.VideoFormat
import com.example.model.VideoLanguage
import com.example.model.VoiceoverProfile
import com.google.firebase.Firebase
import com.google.firebase.ai.GenerativeModel
import com.google.firebase.ai.ai
import com.google.firebase.ai.type.QuotaExceededException
import com.google.firebase.ai.type.RequestTimeoutException
import com.google.firebase.ai.type.Schema
import com.google.firebase.ai.type.ServerException
import com.google.firebase.ai.type.ThinkingLevel
import com.google.firebase.ai.type.generationConfig
import com.google.firebase.ai.type.thinkingConfig
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.TimeoutCancellationException
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.withTimeout
import org.json.JSONObject
import kotlin.math.max

private const val TAG = "AiScriptRepository"
private const val PRIMARY_TIMEOUT_MS = 25_000L
private const val FALLBACK_TIMEOUT_MS = 35_000L

private val TRANSIENT_HTTP_STATUS_REGEX = Regex("\\b(?:429|503|504)\\b")
private val NON_TRANSIENT_HTTP_STATUS_REGEX = Regex("\\b(?:400|401|403)\\b")
private val TRANSIENT_SERVER_ERROR_PHRASES = listOf(
    "unavailable",
    "overloaded",
    "high demand",
    "resource exhausted",
    "resource_exhausted",
    "quota",
    "rate limit",
    "too many requests",
    "deadline exceeded",
)

class AiScriptRepository {

    private val videoScriptSchema = Schema.obj(
        properties = mapOf(
            "title" to Schema.string(description = "Catchy short-video headline matching the requested language"),
            "scenes" to Schema.array(
                description = "Ordered storyboard scenes covering the full duration",
                items = Schema.obj(
                    properties = mapOf(
                        "sceneNumber" to Schema.integer(description = "1-based scene number"),
                        "narration" to Schema.string(description = "Exact spoken voiceover line for this scene"),
                        "visualDirection" to Schema.string(description = "Short animation direction describing character action and props"),
                        "emotion" to Schema.enumeration(
                            values = listOf("happy", "curious", "surprised", "excited", "thoughtful"),
                            description = "Dominant host character expression"
                        )
                    )
                )
            )
        )
    )

    private fun buildConfig(level: ThinkingLevel) = generationConfig {
        responseMimeType = "application/json"
        responseSchema = videoScriptSchema
        maxOutputTokens = 8192
        thinkingConfig = thinkingConfig {
            thinkingLevel = level
        }
    }

    private val primaryModel: GenerativeModel by lazy {
        Firebase.ai.generativeModel(
            modelName = "gemini-4-hydrogen",
            generationConfig = buildConfig(ThinkingLevel.LOW)
        )
    }

    private val fallbackModel: GenerativeModel by lazy {
        Firebase.ai.generativeModel(
            modelName = "gemini-3.5-flash-lite",
            generationConfig = buildConfig(ThinkingLevel.MINIMAL)
        )
    }

    private fun isTransientAiFailure(e: Exception): Boolean {
        if (e is RequestTimeoutException || e is QuotaExceededException) {
            return true
        }
        if (e is ServerException) {
            val message = e.message.orEmpty().lowercase()
            if ("app check" in message || NON_TRANSIENT_HTTP_STATUS_REGEX.containsMatchIn(message)) {
                return false
            }
            return TRANSIENT_HTTP_STATUS_REGEX.containsMatchIn(message) ||
                TRANSIENT_SERVER_ERROR_PHRASES.any { phrase -> phrase in message }
        }
        return false
    }

    private suspend fun <T> runWithFallback(
        block: suspend (GenerativeModel) -> T
    ): T {
        try {
            return withTimeout(PRIMARY_TIMEOUT_MS) { block(primaryModel) }
        } catch (e: TimeoutCancellationException) {
            currentCoroutineContext().ensureActive()
            Log.w(TAG, "Primary model timed out after ${PRIMARY_TIMEOUT_MS}ms; falling back", e)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            if (!isTransientAiFailure(e)) {
                throw e
            }
            Log.w(TAG, "Primary model hit transient error; falling back", e)
        }
        return withTimeout(FALLBACK_TIMEOUT_MS) { block(fallbackModel) }
    }

    suspend fun generateScriptAndStoryboard(
        category: String,
        topic: String,
        durationSeconds: Int,
        language: VideoLanguage,
        style: AnimationStyle,
        voiceoverProfile: VoiceoverProfile = VoiceoverProfile.FRIENDLY_BOY,
        videoFormat: VideoFormat = VideoFormat.YT_SHORTS,
        hookAngle: HookAngle = HookAngle.CURIOSITY_HOOK,
        existingDraft: String = "",
        customNouns: List<String> = emptyList(),
        onProgress: (String) -> Unit
    ): GeneratedVideoScript {
        val targetScenes = when {
            durationSeconds <= 30 -> 4
            durationSeconds <= 60 -> 6
            durationSeconds <= 90 -> 8
            durationSeconds <= 120 -> 10
            else -> 15
        }
        val enhancementNote = if (existingDraft.isNotBlank()) {
            "\nRefine and elevate this existing draft if helpful:\n$existingDraft"
        } else {
            ""
        }
        val nounsNote = if (customNouns.isNotEmpty()) {
            "\nMust include these nouns / visual elements naturally in the narration and visualDirection: ${customNouns.joinToString(", ")}"
        } else {
            ""
        }

        val prompt = """
            Create an original, engaging $durationSeconds-second ${videoFormat.label} (${videoFormat.ratioLabel}) video voiceover script and storyboard.
            Category: $category
            Topic: $topic
            Storytelling angle: ${hookAngle.label} — ${hookAngle.promptDirective}
            Language for title and narration: ${language.promptLabel}
            Narrator voice style: ${voiceoverProfile.tonePrompt} (${voiceoverProfile.label})
            Animation style: ${style.label} (featuring a friendly boy host and friendly girl host)
            Target scene count: $targetScenes scenes.$nounsNote$enhancementNote

            Guidelines:
            - Do not invent unverifiable factual claims. Keep it creative, punchy, and accurate.
            - Tailor the spoken warmth, phrasing, and energy naturally for ${voiceoverProfile.label}.
            - Start with a scroll-stopping hook in scene 1 and end with a memorable wrap-up or call to action.
            - Keep each narration line concise so it can be comfortably read within its time slot.
            - Write visualDirection in concise English describing the hosts' gestures, props, and mood.
        """.trimIndent()

        val jsonText = runWithFallback { model ->
            onProgress("Writing scenes with Gemini AI…")
            val buffer = StringBuilder()
            var receivedContent = false
            model.generateContentStream(prompt).collect { chunk ->
                val delta = chunk.text
                if (!delta.isNullOrEmpty()) {
                    buffer.append(delta)
                    if (!receivedContent) {
                        receivedContent = true
                        onProgress("Streaming storyboard structure…")
                    }
                }
            }
            buffer.toString()
        }

        if (jsonText.isBlank()) {
            throw IllegalStateException("Gemini returned an empty response. Please try again.")
        }

        val root = JSONObject(jsonText)
        val title = root.optString("title").trim().ifBlank { topic }
        val scenesArray = root.optJSONArray("scenes")
            ?: throw IllegalStateException("Gemini returned an unexpected storyboard format. Please try again.")
        val rawObjects = (0 until scenesArray.length()).mapNotNull { idx ->
            scenesArray.optJSONObject(idx)?.takeIf { it.optString("narration").isNotBlank() }
        }
        if (rawObjects.isEmpty()) {
            throw IllegalStateException("Gemini returned no storyboard scenes. Please try again.")
        }

        val allowedEmotions = setOf("happy", "curious", "surprised", "excited", "thoughtful")
        val sceneCount = rawObjects.size
        val safeDuration = durationSeconds.coerceAtLeast(1)
        val parsedScenes = rawObjects.mapIndexed { idx, obj ->
            val start = (idx * safeDuration) / sceneCount
            val end = max(start + 1, ((idx + 1) * safeDuration) / sceneCount)
            val rawEmotion = obj.optString("emotion", "happy").trim().lowercase()
            StoryboardScene(
                sceneNumber = idx + 1,
                narration = obj.optString("narration").trim(),
                visualDirection = obj.optString("visualDirection").trim()
                    .ifBlank { "${style.label}: Expressive ${voiceoverProfile.label} cartoon reaction." },
                emotion = if (rawEmotion in allowedEmotions) rawEmotion else "happy",
                startSeconds = start,
                endSeconds = end,
                speaker = voiceoverProfile
            )
        }

        return GeneratedVideoScript(
            title = title,
            scenes = parsedScenes,
            isAiGenerated = true,
            provider = AiProvider.GEMINI
        )
    }
}
