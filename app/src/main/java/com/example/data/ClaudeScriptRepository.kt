package com.example.data

import android.util.Log
import com.example.BuildConfig
import com.example.model.AiProvider
import com.example.model.AnimationStyle
import com.example.model.GeneratedVideoScript
import com.example.model.HookAngle
import com.example.model.StoryboardScene
import com.example.model.VideoFormat
import com.example.model.VideoLanguage
import com.example.model.VoiceoverProfile
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.withContext
import okhttp3.Call
import okhttp3.Callback
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import okhttp3.Response
import org.json.JSONArray
import org.json.JSONObject
import java.io.IOException
import java.util.concurrent.TimeUnit
import kotlin.coroutines.resume
import kotlin.coroutines.resumeWithException
import kotlin.math.max

private const val TAG = "ClaudeScriptRepository"
private const val ANTHROPIC_URL = "https://api.anthropic.com/v1/messages"
private const val ANTHROPIC_VERSION = "2023-06-01"
private const val CLAUDE_MODEL = "claude-sonnet-4-20250514"
private const val PLACEHOLDER_KEY = "MY_ANTHROPIC_API_KEY"

class ClaudeScriptRepository(
    private val client: OkHttpClient = OkHttpClient.Builder()
        .connectTimeout(20, TimeUnit.SECONDS)
        .readTimeout(60, TimeUnit.SECONDS)
        .writeTimeout(20, TimeUnit.SECONDS)
        .build()
) {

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
    ): GeneratedVideoScript = withContext(Dispatchers.IO) {
        val apiKey = BuildConfig.ANTHROPIC_API_KEY.trim()
        if (apiKey.isEmpty() || apiKey == PLACEHOLDER_KEY) {
            throw IllegalStateException(
                "Claude AI needs ANTHROPIC_API_KEY. Add it in the AI Studio Secrets panel and rebuild."
            )
        }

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
            - Return ONLY raw valid JSON (no markdown code fences, no commentary) with this exact shape:
              {"title":"...","scenes":[{"sceneNumber":1,"narration":"...","visualDirection":"...","emotion":"happy"}]}
              Allowed emotion values: "happy", "curious", "surprised", "excited", "thoughtful".
        """.trimIndent()

        onProgress("Sending script request to Claude AI…")

        val bodyJson = JSONObject().apply {
            put("model", CLAUDE_MODEL)
            put("max_tokens", 8192)
            put("messages", JSONArray().apply {
                put(JSONObject().apply {
                    put("role", "user")
                    put("content", prompt)
                })
            })
        }

        val request = Request.Builder()
            .url(ANTHROPIC_URL)
            .addHeader("x-api-key", apiKey)
            .addHeader("anthropic-version", ANTHROPIC_VERSION)
            .addHeader("content-type", "application/json")
            .post(bodyJson.toString().toRequestBody("application/json; charset=utf-8".toMediaType()))
            .build()

        val (isSuccessful, httpCode, rawBody) = executeCancellable(request)
        if (!isSuccessful) {
            val errMsg = runCatching {
                JSONObject(rawBody).optJSONObject("error")?.optString("message")
            }.getOrNull()?.takeIf { it.isNotBlank() }
                ?: "Claude API error (HTTP $httpCode)."
            Log.e(TAG, "Claude API request failed: HTTP $httpCode - $errMsg")
            throw IllegalStateException(errMsg)
        }

        onProgress("Parsing Claude storyboard scenes…")
        val responseJson = JSONObject(rawBody)
        if (responseJson.optString("stop_reason") == "max_tokens") {
            throw IllegalStateException("Claude response was cut off because the script was too long. Try a shorter duration.")
        }
        val contentArray = responseJson.optJSONArray("content")
            ?: throw IllegalStateException("Claude returned an empty response.")
        val textContent = buildString {
            for (i in 0 until contentArray.length()) {
                val item = contentArray.optJSONObject(i)
                if (item?.optString("type") == "text") {
                    append(item.optString("text"))
                }
            }
        }.trim()

        if (textContent.isEmpty()) {
            throw IllegalStateException("Claude returned no script text.")
        }

        val cleanedJson = extractJsonObject(textContent)
        val root = runCatching { JSONObject(cleanedJson) }.getOrElse {
            throw IllegalStateException("Claude returned invalid script JSON. Please try again.")
        }
        val title = root.optString("title").trim().ifBlank { topic }
        val scenesArray = root.optJSONArray("scenes")
            ?: throw IllegalStateException("Claude returned an unexpected storyboard format. Please try again.")
        val rawObjects = (0 until scenesArray.length()).mapNotNull { idx ->
            scenesArray.optJSONObject(idx)?.takeIf { it.optString("narration").isNotBlank() }
        }
        if (rawObjects.isEmpty()) {
            throw IllegalStateException("Claude returned no storyboard scenes.")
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

        GeneratedVideoScript(
            title = title,
            scenes = parsedScenes,
            isAiGenerated = true,
            provider = AiProvider.CLAUDE
        )
    }

    private suspend fun executeCancellable(request: Request): Triple<Boolean, Int, String> =
        suspendCancellableCoroutine { cont ->
            val call = client.newCall(request)
            cont.invokeOnCancellation { call.cancel() }
            call.enqueue(object : Callback {
                override fun onFailure(call: Call, e: IOException) {
                    if (cont.isActive) cont.resumeWithException(e)
                }

                override fun onResponse(call: Call, response: Response) {
                    response.use { res ->
                        val body = runCatching { res.body?.string().orEmpty() }.getOrDefault("")
                        if (cont.isActive) {
                            cont.resume(Triple(res.isSuccessful, res.code, body))
                        }
                    }
                }
            })
        }

    private fun extractJsonObject(raw: String): String {
        val trimmed = raw.trim()
        if (trimmed.startsWith("{") && trimmed.endsWith("}")) return trimmed
        val start = trimmed.indexOf('{')
        val end = trimmed.lastIndexOf('}')
        if (start >= 0 && end > start) {
            return trimmed.substring(start, end + 1)
        }
        return trimmed
    }
}
