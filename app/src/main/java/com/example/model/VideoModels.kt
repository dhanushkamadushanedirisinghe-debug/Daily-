package com.example.model

import androidx.compose.ui.graphics.Color
import java.io.File
import kotlin.math.max

enum class StudioTab {
    CREATE, PREVIEW, SCRIPT, AUTO, TRENDS
}

enum class AiProvider(val label: String, val shortLabel: String, val badge: String) {
    GEMINI("Gemini AI", "Gemini", "GEMINI"),
    CLAUDE("Claude AI", "Claude", "CLAUDE")
}

enum class ScriptSubTab {
    VOICEOVER, STORYBOARD
}

enum class VideoLanguage(val label: String, val promptLabel: String) {
    SINHALA("Sinhala", "Sinhala (සිංහල)"),
    ENGLISH("English", "English"),
    MIXED("Mixed", "Mixed Sinhala and English (Singlish/bilingual)")
}

enum class AnimationStyle(val label: String, val shortLabel: String) {
    CARTOON_2D("2D Cartoon", "2D"),
    CARTOON_3D("3D Cartoon", "3D"),
    COMIC("Comic Animation", "Comic")
}

enum class VoiceoverProfile(
    val label: String,
    val shortLabel: String,
    val tonePrompt: String
) {
    FRIENDLY_BOY(
        label = "Friendly Boy",
        shortLabel = "Boy",
        tonePrompt = "an upbeat, warm, friendly young male host voiceover"
    ),
    FRIENDLY_GIRL(
        label = "Friendly Girl",
        shortLabel = "Girl",
        tonePrompt = "a bright, warm, friendly young female host voiceover"
    )
}

enum class VideoFormat(
    val label: String,
    val shortLabel: String,
    val ratioLabel: String,
    val aspectRatio: Float,
    val exportWidth: Int,
    val exportHeight: Int,
    val isLandscape: Boolean = false
) {
    YT_SHORTS(
        label = "YouTube Shorts",
        shortLabel = "YT Shorts",
        ratioLabel = "9:16",
        aspectRatio = 9f / 16f,
        exportWidth = 576,
        exportHeight = 1024
    ),
    TIKTOK(
        label = "TikTok",
        shortLabel = "TikTok",
        ratioLabel = "9:16",
        aspectRatio = 9f / 16f,
        exportWidth = 576,
        exportHeight = 1024
    ),
    FB_FEED(
        label = "Facebook Feed",
        shortLabel = "FB Feed",
        ratioLabel = "4:5",
        aspectRatio = 4f / 5f,
        exportWidth = 640,
        exportHeight = 800
    ),
    FB_SQUARE(
        label = "Facebook Square",
        shortLabel = "FB 1:1",
        ratioLabel = "1:1",
        aspectRatio = 1f,
        exportWidth = 768,
        exportHeight = 768
    ),
    LONG_VIDEO(
        label = "Long Video",
        shortLabel = "Long 16:9",
        ratioLabel = "16:9",
        aspectRatio = 16f / 9f,
        exportWidth = 1024,
        exportHeight = 576,
        isLandscape = true
    )
}

data class CharacterPalette(
    val name: String,
    val leadColor: Long,
    val coHostColor: Long,
    val bgTop: Long,
    val bgBottom: Long,
    val accent: Long
) {
    val leadComposeColor: Color get() = Color(leadColor)
    val coHostComposeColor: Color get() = Color(coHostColor)
    val accentComposeColor: Color get() = Color(accent)
}

val StudioPalettes = listOf(
    CharacterPalette(
        name = "Golden Studio",
        leadColor = 0xFFFFBD69,
        coHostColor = 0xFFFF7777,
        bgTop = 0xFF263D65,
        bgBottom = 0xFF10172B,
        accent = 0xFF799BFF
    ),
    CharacterPalette(
        name = "Mint Breeze",
        leadColor = 0xFF8BD5CA,
        coHostColor = 0xFF799BFF,
        bgTop = 0xFF163B4D,
        bgBottom = 0xFF0D1829,
        accent = 0xFFFFBD69
    ),
    CharacterPalette(
        name = "Lavender Pop",
        leadColor = 0xFFA5B4FC,
        coHostColor = 0xFFF5A3C7,
        bgTop = 0xFF2D265A,
        bgBottom = 0xFF10132A,
        accent = 0xFF8BD5CA
    ),
    CharacterPalette(
        name = "Coral Spark",
        leadColor = 0xFFF5A3C7,
        coHostColor = 0xFFFFBD69,
        bgTop = 0xFF422243,
        bgBottom = 0xFF131326,
        accent = 0xFFFF7777
    ),
    CharacterPalette(
        name = "Ocean Pulse",
        leadColor = 0xFF56CFE1,
        coHostColor = 0xFF80FFDB,
        bgTop = 0xFF0B3C5D,
        bgBottom = 0xFF071626,
        accent = 0xFF64DFDF
    ),
    CharacterPalette(
        name = "Sunset Mango",
        leadColor = 0xFFFFB703,
        coHostColor = 0xFFFB8500,
        bgTop = 0xFF4A2511,
        bgBottom = 0xFF19121B,
        accent = 0xFFFFD166
    ),
    CharacterPalette(
        name = "Emerald Night",
        leadColor = 0xFF52B788,
        coHostColor = 0xFFB7E4C7,
        bgTop = 0xFF1B4332,
        bgBottom = 0xFF0A1914,
        accent = 0xFF74C69D
    ),
    CharacterPalette(
        name = "Ruby Cinema",
        leadColor = 0xFFFF6B6B,
        coHostColor = 0xFFFFE66D,
        bgTop = 0xFF4C1628,
        bgBottom = 0xFF140B14,
        accent = 0xFFFF8FA3
    ),
    CharacterPalette(
        name = "Electric Indigo",
        leadColor = 0xFF72EFDD,
        coHostColor = 0xFFB8C0FF,
        bgTop = 0xFF1E1B4B,
        bgBottom = 0xFF090A1F,
        accent = 0xFF6366F1
    ),
    CharacterPalette(
        name = "Peach Glow",
        leadColor = 0xFFFFB5A7,
        coHostColor = 0xFFFCD5CE,
        bgTop = 0xFF562C2C,
        bgBottom = 0xFF1C1018,
        accent = 0xFFF28482
    ),
    CharacterPalette(
        name = "Berry Twilight",
        leadColor = 0xFFF72585,
        coHostColor = 0xFF4CC9F0,
        bgTop = 0xFF3A0CA3,
        bgBottom = 0xFF10002B,
        accent = 0xFFB5179E
    ),
    CharacterPalette(
        name = "Cobalt Storm",
        leadColor = 0xFF38BDF8,
        coHostColor = 0xFFFBBF24,
        bgTop = 0xFF0F2942,
        bgBottom = 0xFF06111F,
        accent = 0xFF0EA5E9
    ),
    CharacterPalette(
        name = "Neon Lime",
        leadColor = 0xFFA3E635,
        coHostColor = 0xFF34D399,
        bgTop = 0xFF14352A,
        bgBottom = 0xFF071512,
        accent = 0xFFBEF264
    ),
    CharacterPalette(
        name = "Warm Espresso",
        leadColor = 0xFFF4A261,
        coHostColor = 0xFFE9C46A,
        bgTop = 0xFF3E2723,
        bgBottom = 0xFF160E0D,
        accent = 0xFFE76F51
    ),
    CharacterPalette(
        name = "Arctic Sky",
        leadColor = 0xFF90E0EF,
        coHostColor = 0xFFCAF0F8,
        bgTop = 0xFF134074,
        bgBottom = 0xFF0B2545,
        accent = 0xFF48CAE4
    ),
    CharacterPalette(
        name = "Saffron Dusk",
        leadColor = 0xFFFF9F1C,
        coHostColor = 0xFFFFBF69,
        bgTop = 0xFF3D1E4D,
        bgBottom = 0xFF120C21,
        accent = 0xFF2EC4B6
    )
)

data class StoryboardScene(
    val sceneNumber: Int,
    val narration: String,
    val visualDirection: String,
    val emotion: String = "happy",
    val startSeconds: Int = 0,
    val endSeconds: Int = 10,
    val speaker: VoiceoverProfile = VoiceoverProfile.FRIENDLY_BOY
)

data class GeneratedVideoScript(
    val title: String,
    val scenes: List<StoryboardScene>,
    val isAiGenerated: Boolean,
    val provider: AiProvider? = null
)

data class CategoryInfo(
    val name: String,
    val ideas: List<String>
)

val VideoCategories = listOf(
    CategoryInfo(
        "Trending News",
        listOf(
            "A surprising world event",
            "A new discovery changing the world",
            "A breaking science milestone everyone is talking about"
        )
    ),
    CategoryInfo(
        "Dance Trend",
        listOf(
            "Two friends learn a viral dance",
            "The funniest dance challenge",
            "Wait for the unexpected dance move at the end"
        )
    ),
    CategoryInfo(
        "Comedy",
        listOf(
            "A message sent to the wrong person",
            "The funniest school mistake",
            "When you pretend to understand the instructions"
        )
    ),
    CategoryInfo(
        "Funny Moments",
        listOf(
            "The cat's secret mission",
            "A small mistake becomes a big problem",
            "Trying to look confident during an awkward moment"
        )
    ),
    CategoryInfo(
        "Love Story",
        listOf(
            "A mysterious meeting in the rain",
            "A love story without words",
            "The note tucked inside a borrowed book"
        )
    ),
    CategoryInfo(
        "Motivation",
        listOf(
            "One small habit changes everything",
            "Never give up",
            "Start before you feel ready"
        )
    ),
    CategoryInfo(
        "Relationship",
        listOf(
            "The meaning of true friendship",
            "Three signs of a good friend",
            "Why honest listening beats loud advice"
        )
    ),
    CategoryInfo(
        "Food",
        listOf(
            "Amazing food around the world",
            "A delicious homemade snack",
            "The secret spice trick street chefs use"
        )
    ),
    CategoryInfo(
        "Travel",
        listOf(
            "A beautiful hidden destination",
            "An affordable travel adventure",
            "Sunrise viewpoints worth waking up early for"
        )
    ),
    CategoryInfo(
        "Sports",
        listOf(
            "An unbelievable final moment",
            "An amazing sports achievement",
            "How underdogs pull off historic comebacks"
        )
    ),
    CategoryInfo(
        "Technology",
        listOf(
            "How AI changes our lives",
            "Future technology",
            "Three smartphone tricks most people overlook"
        )
    ),
    CategoryInfo(
        "Science",
        listOf(
            "Why is the sky blue?",
            "Amazing facts about the brain",
            "How lightning heats the air hotter than the sun"
        )
    ),
    CategoryInfo(
        "Animals",
        listOf(
            "The amazing abilities of octopuses",
            "The secret world of animals",
            "Why crows remember human faces"
        )
    ),
    CategoryInfo(
        "Amazing Facts",
        listOf(
            "Three facts you never knew",
            "The hidden science of everyday things",
            "Short facts that sound fake until you check"
        )
    ),
    CategoryInfo(
        "Mysteries",
        listOf(
            "An unsolved historical mystery",
            "A mysterious ancient place",
            "Strange ocean signals scientists still study"
        )
    ),
    CategoryInfo(
        "Everyday Life",
        listOf(
            "A morning habit that changes your day",
            "Small mistakes we make every day",
            "Simple desk upgrades that boost your focus"
        )
    )
)

val DurationOptions = listOf(30, 60, 90, 120, 300)

fun formatDurationLabel(seconds: Int): String = when (seconds) {
    120 -> "2m"
    300 -> "5m"
    else -> if (seconds >= 120 && seconds % 60 == 0) "${seconds / 60}m" else "${seconds}s"
}

sealed interface AiGenerationState {
    data object Idle : AiGenerationState
    data object Loading : AiGenerationState
    data class Streaming(val statusText: String) : AiGenerationState
    data class Error(val message: String) : AiGenerationState
}

sealed interface ExportState {
    data object Idle : ExportState
    data class Exporting(val progress: Float, val percent: Int) : ExportState
    data class Completed(
        val file: File,
        val savedUri: android.net.Uri? = null,
        val savedLocation: String? = null
    ) : ExportState
    data class Error(val message: String) : ExportState
    data object Cancelled : ExportState
}

object ScriptFormatter {

    fun buildTemplateScript(
        topic: String,
        durationSeconds: Int,
        language: VideoLanguage,
        style: AnimationStyle,
        voiceoverProfile: VoiceoverProfile = VoiceoverProfile.FRIENDLY_BOY,
        hookAngle: HookAngle = HookAngle.CURIOSITY_HOOK
    ): GeneratedVideoScript {
        val safeTopic = topic.ifBlank {
            if (language == VideoLanguage.ENGLISH) "an amazing new story"
            else "අලුත් පුදුම කතාවක්"
        }
        val count = when {
            durationSeconds <= 30 -> 3
            durationSeconds <= 60 -> 6
            durationSeconds <= 90 -> 8
            durationSeconds <= 120 -> 10
            else -> 15
        }
        val lines = mutableListOf<String>()

        when (language) {
            VideoLanguage.ENGLISH -> {
                val opener = when (hookAngle) {
                    HookAngle.THREE_SECRETS -> "3 fast things you should know about $safeTopic!"
                    HookAngle.PLOT_TWIST -> "Wait until you hear the twist behind $safeTopic!"
                    HookAngle.STORY_TELLING -> "Let me tell you a quick story about $safeTopic."
                    HookAngle.QUIZ_CHALLENGE -> "Quick quiz! What makes $safeTopic so surprising?"
                    HookAngle.FRIENDLY_DEBATE -> "Most people see $safeTopic one way — let's look closer!"
                    HookAngle.CURIOSITY_HOOK -> "Have you ever wondered about $safeTopic?"
                }
                lines.add(opener)
                for (i in 1 until count - 1) {
                    val middleLine = when (i % 4) {
                        1 -> "Here is the detail almost everyone misses at first!"
                        2 -> "Watch how quickly everything changes when you see the full picture."
                        3 -> "That is why people are talking about this right now!"
                        else -> "Stay tuned — the best part is coming up next!"
                    }
                    lines.add(middleLine)
                }
                lines.add("What do you think? Follow for a fresh video every single day!")
            }

            VideoLanguage.MIXED -> {
                val opener = when (hookAngle) {
                    HookAngle.THREE_SECRETS -> "$safeTopic ගැන 3 quick secrets බලමුද? Let's go!"
                    HookAngle.PLOT_TWIST -> "$safeTopic ගැන hidden twist එකක් තියෙනවා — wait for it!"
                    HookAngle.STORY_TELLING -> "අද අපි $safeTopic ගැන short story එකක් කියමු!"
                    HookAngle.QUIZ_CHALLENGE -> "Quick quiz! $safeTopic ගැන ඔබ guess කරනවාද?"
                    HookAngle.FRIENDLY_DEBATE -> "$safeTopic ගැන අද fresh view එකක් බලමු!"
                    HookAngle.CURIOSITY_HOOK -> "ඔබ $safeTopic ගැන hear කරලා තියෙනවද? Let's check this out!"
                }
                lines.add(opener)
                for (i in 1 until count - 1) {
                    val middle = if (i % 2 == 1) {
                        "මෙන්න surprising twist එකක් — watch carefully!"
                    } else {
                        "Most people miss කරන key point එක තමයි මේක!"
                    }
                    lines.add(middle)
                }
                lines.add("What do you think? Daily fresh videos සඳහා follow කරන්න!")
            }

            VideoLanguage.SINHALA -> {
                val opener = when (hookAngle) {
                    HookAngle.THREE_SECRETS -> "$safeTopic ගැන වැදගත් කරුණු 3ක් අද බලමු!"
                    HookAngle.PLOT_TWIST -> "$safeTopic ගැන අද ඔබ නොහිතපු හැරවුමක් බලමු!"
                    HookAngle.STORY_TELLING -> "අද $safeTopic ගැන ලස්සන කෙටි කතාවක් බලමු."
                    HookAngle.QUIZ_CHALLENGE -> "පොඩි ප්‍රශ්නයක්! $safeTopic ගැන ඔබ දන්නවාද?"
                    HookAngle.FRIENDLY_DEBATE -> "$safeTopic ගැන දෙපැත්තක් අද අපි සොයා බලමු."
                    HookAngle.CURIOSITY_HOOK -> "ඔබ $safeTopic ගැන දැනගෙන හිටියාද?"
                }
                lines.add(opener)
                for (i in 1 until count - 1) {
                    val middle = if (i % 2 == 1) {
                        "මෙහි තියෙන පුදුමම කරුණ තමයි මේක. හොඳින් බලන්න!"
                    } else {
                        "බොහෝ දෙනෙක් මඟහරින වැදගත්ම දේ මෙන්න."
                    }
                    lines.add(middle)
                }
                lines.add("අලුත් වීඩියෝ හැමදාම බලන්න අප සමඟ එකතු වෙන්න!")
            }
        }

        val safeDuration = durationSeconds.coerceAtLeast(1)
        val emotions = listOf("curious", "surprised", "excited", "happy")
        val scenes = lines.mapIndexed { index, narration ->
            val start = (index * safeDuration) / lines.size
            val end = ((index + 1) * safeDuration) / lines.size
            val visual = when (index) {
                0 -> "${style.label}: ${voiceoverProfile.label} greets the viewer and points toward the headline card."
                lines.lastIndex -> "${style.label}: ${voiceoverProfile.label} waves enthusiastically with sparkles."
                else -> "${style.label}: ${voiceoverProfile.label} narrates scene ${index + 1} with expressive reactions."
            }
            StoryboardScene(
                sceneNumber = index + 1,
                narration = narration,
                visualDirection = visual,
                emotion = emotions[index % emotions.size],
                startSeconds = start,
                endSeconds = max(start + 1, end),
                speaker = voiceoverProfile
            )
        }

        return GeneratedVideoScript(
            title = safeTopic,
            scenes = scenes,
            isAiGenerated = false
        )
    }

    fun scenesToPlainText(scenes: List<StoryboardScene>): String =
        scenes.joinToString("\n\n") { it.narration.trim() }

    fun rebuildScenesFromPlainText(
        rawScript: String,
        durationSeconds: Int,
        existingScenes: List<StoryboardScene>,
        style: AnimationStyle,
        defaultSpeaker: VoiceoverProfile = VoiceoverProfile.FRIENDLY_BOY
    ): List<StoryboardScene> {
        val lines = rawScript.split(Regex("\\n+"))
            .map { it.trim() }
            .filter { it.isNotEmpty() }
        if (lines.isEmpty()) return emptyList()

        val safeDuration = durationSeconds.coerceAtLeast(1)
        val emotions = listOf("curious", "surprised", "excited", "happy")
        return lines.mapIndexed { index, line ->
            val existing = existingScenes.getOrNull(index)
            val start = (index * safeDuration) / lines.size
            val end = ((index + 1) * safeDuration) / lines.size
            StoryboardScene(
                sceneNumber = index + 1,
                narration = line,
                visualDirection = existing?.visualDirection
                    ?: "${style.label}: Original cartoon character animation.",
                emotion = existing?.emotion ?: emotions[index % emotions.size],
                startSeconds = start,
                endSeconds = max(start + 1, end),
                speaker = existing?.speaker ?: defaultSpeaker
            )
        }
    }

    fun buildSrt(rawScript: String, durationSeconds: Int): String {
        val lines = rawScript.split(Regex("\\n+"))
            .map { it.trim() }
            .filter { it.isNotEmpty() }
        if (lines.isEmpty()) return ""

        val totalMs = durationSeconds.coerceAtLeast(1).toLong() * 1000L

        fun formatStamp(totalMillis: Long): String {
            val clamped = totalMillis.coerceAtLeast(0L)
            val h = (clamped / 3_600_000L).toString().padStart(2, '0')
            val m = ((clamped % 3_600_000L) / 60_000L).toString().padStart(2, '0')
            val s = ((clamped % 60_000L) / 1000L).toString().padStart(2, '0')
            val ms = (clamped % 1000L).toString().padStart(3, '0')
            return "$h:$m:$s,$ms"
        }

        return lines.mapIndexed { index, line ->
            val startMs = (index.toLong() * totalMs) / lines.size
            val rawEndMs = ((index + 1).toLong() * totalMs) / lines.size
            val endMs = if (rawEndMs > startMs) rawEndMs else startMs + 250L
            "${index + 1}\n${formatStamp(startMs)} --> ${formatStamp(endMs)}\n$line"
        }.joinToString("\n\n")
    }
}
