package com.example.model

import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale
import kotlin.random.Random

enum class BackdropTheme(val label: String, val shortLabel: String) {
    COSMIC_GLOW("Cosmic Glow", "Glow"),
    CITY_SUNSET("City Skyline", "Skyline"),
    STUDIO_WAVES("Sound Waves", "Waves"),
    NEON_GRID("Neon Horizon", "Grid"),
    AURORA_RIBBONS("Aurora Sky", "Aurora"),
    COMIC_BURST("Comic Burst", "Comic"),
    STAR_PARTICLES("Starlight Sky", "Stars"),
    SPOTLIGHT_STAGE("Stage Lights", "Lights"),
    BOKEH_LIGHTS("Golden Bokeh", "Bokeh"),
    GRADIENT_PRISM("Prism Beams", "Prism")
}

enum class StageLayout(val label: String, val shortLabel: String) {
    DUAL_HOSTS("Dual Hosts", "Duo"),
    SOLO_SPOTLIGHT("Spotlight Host", "Spotlight"),
    STAGE_PODIUM("Elevated Stage", "Stage")
}

enum class CategoryMotif(val label: String) {
    BROADCAST_RADAR("News Pulse"),
    MUSIC_EQ("Music Beats"),
    FUN_SHAPES("Fun Spark"),
    HEARTS("Warm Hearts"),
    RISING_CHEVRONS("Rise Up"),
    STEAM_RIBBONS("Warm Steam"),
    CLOUDS_COMPASS("Sky Clouds"),
    KINETIC_ARCS("Sports Energy"),
    CIRCUIT_NODES("Tech Grid"),
    ATOM_ORBITS("Science Orbits"),
    PAW_LEAVES("Nature Wild"),
    SPARK_STARS("Fact Stars"),
    MYSTIC_MIST("Mystic Moon"),
    SUNBEAMS("Morning Rays")
}

enum class HookAngle(val label: String, val promptDirective: String) {
    CURIOSITY_HOOK(
        "Curiosity Hook",
        "Open with an intriguing question that sparks curiosity and reveal the surprising payoff by the end."
    ),
    THREE_SECRETS(
        "3 Quick Facts",
        "Structure the video as 3 punchy, memorable takeaways that keep viewers watching to #3."
    ),
    PLOT_TWIST(
        "Hidden Twist",
        "Build tension quickly and deliver a clever, memorable twist near the final scene."
    ),
    STORY_TELLING(
        "Mini Story",
        "Tell it like a warm, vivid mini-story with relatable everyday moments and a feel-good ending."
    ),
    QUIZ_CHALLENGE(
        "Quick Quiz",
        "Start with a fun 'Can you guess?' challenge, pause briefly with a hint, and reveal the answer."
    ),
    FRIENDLY_DEBATE(
        "Two Perspectives",
        "Contrast two fun points of view like a lively chat between the boy and girl hosts."
    )
}

data class DailyVisualRecipe(
    val dateKey: String,
    val displayDate: String,
    val slotSeed: Int,
    val paletteIndex: Int,
    val style: AnimationStyle,
    val backdropTheme: BackdropTheme,
    val stageLayout: StageLayout,
    val voiceoverProfile: VoiceoverProfile,
    val hookAngle: HookAngle
)

object DailyVariationEngine {

    fun todayDateKey(nowMillis: Long = System.currentTimeMillis()): String =
        SimpleDateFormat("yyyy-MM-dd", Locale.US).format(Date(nowMillis))

    fun todayDisplayDate(nowMillis: Long = System.currentTimeMillis()): String =
        SimpleDateFormat("MMM d", Locale.US).format(Date(nowMillis)).uppercase(Locale.US)

    /**
     * Generates a fresh, varied visual + storytelling recipe for a given calendar day and slot index
     * so every daily run (6 AM, 12 PM, 6 PM, 12 AM) looks and feels different automatically.
     */
    fun recipeFor(
        nowMillis: Long = System.currentTimeMillis(),
        slotSeed: Int = 0,
        paletteCount: Int = StudioPalettes.size
    ): DailyVisualRecipe {
        val cal = Calendar.getInstance().apply { timeInMillis = nowMillis }
        val daySeed = cal.get(Calendar.YEAR) * 1000 + cal.get(Calendar.DAY_OF_YEAR)
        val combined = (daySeed * 31 + slotSeed * 17).let { if (it < 0) -it else it }

        val paletteIndex = combined % paletteCount.coerceAtLeast(1)
        val style = AnimationStyle.entries[(combined / 2 + slotSeed) % AnimationStyle.entries.size]
        val backdrop = BackdropTheme.entries[(daySeed + slotSeed) % BackdropTheme.entries.size]
        val layout = StageLayout.entries[(daySeed / 2 + slotSeed) % StageLayout.entries.size]
        val voice = VoiceoverProfile.entries[(daySeed + slotSeed) % VoiceoverProfile.entries.size]
        val angle = HookAngle.entries[(daySeed * 3 + slotSeed) % HookAngle.entries.size]

        return DailyVisualRecipe(
            dateKey = todayDateKey(nowMillis),
            displayDate = todayDisplayDate(nowMillis),
            slotSeed = slotSeed,
            paletteIndex = paletteIndex,
            style = style,
            backdropTheme = backdrop,
            stageLayout = layout,
            voiceoverProfile = voice,
            hookAngle = angle
        )
    }

    /**
     * Generates a daily-updating visual recipe tailored specifically to the video's category
     * so each category gets its own fitting mood while still rotating colors, backdrops, and
     * layouts every new day.
     */
    fun recipeForCategory(
        category: String,
        nowMillis: Long = System.currentTimeMillis(),
        slotSeed: Int = 0,
        paletteCount: Int = StudioPalettes.size
    ): DailyVisualRecipe {
        val catHash = category.lowercase(Locale.US).trim().hashCode().let { if (it < 0) -it else it }
        val cal = Calendar.getInstance().apply { timeInMillis = nowMillis }
        val daySeed = cal.get(Calendar.YEAR) * 1000 + cal.get(Calendar.DAY_OF_YEAR)
        val combined = (daySeed * 19 + catHash * 7 + slotSeed * 13).let { if (it < 0) -it else it }

        val paletteIndex = when (category.lowercase(Locale.US).trim()) {
            "trending news" -> listOf(11, 7, 4, 0)
            "dance trend" -> listOf(10, 2, 3, 15)
            "comedy" -> listOf(5, 0, 9, 12)
            "funny moments" -> listOf(5, 3, 9, 1)
            "love story" -> listOf(3, 9, 7, 10)
            "motivation" -> listOf(15, 0, 5, 13)
            "relationship" -> listOf(2, 9, 3, 14)
            "food" -> listOf(5, 13, 9, 0)
            "travel" -> listOf(4, 14, 1, 6)
            "sports" -> listOf(12, 11, 7, 5)
            "technology" -> listOf(8, 4, 11, 12)
            "science" -> listOf(14, 8, 1, 10)
            "animals" -> listOf(6, 12, 13, 1)
            "amazing facts" -> listOf(0, 8, 15, 2)
            "mysteries" -> listOf(10, 8, 2, 7)
            "everyday life" -> listOf(1, 9, 13, 14)
            else -> (0 until paletteCount.coerceAtLeast(1)).toList()
        }.let { options ->
            options[(daySeed + slotSeed) % options.size] % paletteCount.coerceAtLeast(1)
        }

        val preferredBackdrops = when (category.lowercase(Locale.US).trim()) {
            "trending news" -> listOf(BackdropTheme.NEON_GRID, BackdropTheme.GRADIENT_PRISM, BackdropTheme.COSMIC_GLOW)
            "dance trend" -> listOf(BackdropTheme.SPOTLIGHT_STAGE, BackdropTheme.STUDIO_WAVES, BackdropTheme.GRADIENT_PRISM)
            "comedy", "funny moments" -> listOf(BackdropTheme.COMIC_BURST, BackdropTheme.BOKEH_LIGHTS, BackdropTheme.COSMIC_GLOW)
            "love story", "relationship" -> listOf(BackdropTheme.BOKEH_LIGHTS, BackdropTheme.AURORA_RIBBONS, BackdropTheme.CITY_SUNSET)
            "motivation" -> listOf(BackdropTheme.CITY_SUNSET, BackdropTheme.SPOTLIGHT_STAGE, BackdropTheme.STAR_PARTICLES)
            "food" -> listOf(BackdropTheme.BOKEH_LIGHTS, BackdropTheme.CITY_SUNSET, BackdropTheme.COSMIC_GLOW)
            "travel" -> listOf(BackdropTheme.AURORA_RIBBONS, BackdropTheme.CITY_SUNSET, BackdropTheme.STAR_PARTICLES)
            "sports" -> listOf(BackdropTheme.SPOTLIGHT_STAGE, BackdropTheme.NEON_GRID, BackdropTheme.COMIC_BURST)
            "technology" -> listOf(BackdropTheme.NEON_GRID, BackdropTheme.GRADIENT_PRISM, BackdropTheme.STAR_PARTICLES)
            "science" -> listOf(BackdropTheme.STAR_PARTICLES, BackdropTheme.AURORA_RIBBONS, BackdropTheme.NEON_GRID)
            "animals" -> listOf(BackdropTheme.AURORA_RIBBONS, BackdropTheme.BOKEH_LIGHTS, BackdropTheme.COSMIC_GLOW)
            "amazing facts" -> listOf(BackdropTheme.STAR_PARTICLES, BackdropTheme.GRADIENT_PRISM, BackdropTheme.COMIC_BURST)
            "mysteries" -> listOf(BackdropTheme.STAR_PARTICLES, BackdropTheme.AURORA_RIBBONS, BackdropTheme.CITY_SUNSET)
            else -> BackdropTheme.entries
        }
        val backdrop = preferredBackdrops[(daySeed + slotSeed) % preferredBackdrops.size]
        val style = AnimationStyle.entries[combined % AnimationStyle.entries.size]
        val layout = StageLayout.entries[(daySeed + catHash + slotSeed) % StageLayout.entries.size]
        val voice = VoiceoverProfile.entries[(daySeed + slotSeed) % VoiceoverProfile.entries.size]
        val angle = HookAngle.entries[(daySeed * 3 + catHash + slotSeed) % HookAngle.entries.size]

        return DailyVisualRecipe(
            dateKey = todayDateKey(nowMillis),
            displayDate = todayDisplayDate(nowMillis),
            slotSeed = slotSeed,
            paletteIndex = paletteIndex,
            style = style,
            backdropTheme = backdrop,
            stageLayout = layout,
            voiceoverProfile = voice,
            hookAngle = angle
        )
    }

    /**
     * Picks animated visual background motifs ("nouns") from both topic keywords and video category.
     */
    fun motifForCategoryAndTopic(
        category: String,
        topic: String,
        customNouns: List<String> = emptyList()
    ): CategoryMotif {
        val text = buildString {
            if (customNouns.isNotEmpty()) {
                append(customNouns.joinToString(" "))
                append(' ')
            }
            append(topic)
        }.lowercase(Locale.US)
        when {
            listOf("love", "heart", "romance", "rain", "friend", "wedding", "ආදර", "මිතු").any { text.contains(it) } ->
                return CategoryMotif.HEARTS
            listOf("ai", "robot", "tech", "phone", "computer", "app", "future", "cyber", "තාක්ෂ").any { text.contains(it) } ->
                return CategoryMotif.CIRCUIT_NODES
            listOf("space", "planet", "star", "science", "brain", "atom", "lightning", "sky", "විද්‍යා", "අභ්‍යව").any { text.contains(it) } ->
                return CategoryMotif.ATOM_ORBITS
            listOf("football", "cricket", "sport", "match", "race", "win", "champion", "goal", "ක්‍රීඩා").any { text.contains(it) } ->
                return CategoryMotif.KINETIC_ARCS
            listOf("music", "dance", "song", "beat", "concert", "party", "නැටු", "සංගී").any { text.contains(it) } ->
                return CategoryMotif.MUSIC_EQ
            listOf("food", "cook", "recipe", "tea", "coffee", "spice", "snack", "cake", "කෑම", "ආහාර").any { text.contains(it) } ->
                return CategoryMotif.STEAM_RIBBONS
            listOf("travel", "beach", "mountain", "sunrise", "trip", "city", "island", "සංචාර").any { text.contains(it) } ->
                return CategoryMotif.CLOUDS_COMPASS
            listOf("cat", "dog", "animal", "bird", "forest", "nature", "ocean", "lion", "සත්").any { text.contains(it) } ->
                return CategoryMotif.PAW_LEAVES
            listOf("mystery", "ancient", "secret", "ghost", "unsolved", "moon", "night", "රහස්").any { text.contains(it) } ->
                return CategoryMotif.MYSTIC_MIST
            listOf("news", "world", "breaking", "event", "update", "global", "පුවත්").any { text.contains(it) } ->
                return CategoryMotif.BROADCAST_RADAR
            listOf("money", "success", "habit", "goal", "dream", "focus", "never give up", "සාර්ථක").any { text.contains(it) } ->
                return CategoryMotif.RISING_CHEVRONS
            listOf("funny", "joke", "laugh", "mistake", "comedy", "meme", "විහිළු").any { text.contains(it) } ->
                return CategoryMotif.FUN_SHAPES
        }

        return when (category.lowercase(Locale.US).trim()) {
            "trending news" -> CategoryMotif.BROADCAST_RADAR
            "dance trend" -> CategoryMotif.MUSIC_EQ
            "comedy", "funny moments" -> CategoryMotif.FUN_SHAPES
            "love story", "relationship" -> CategoryMotif.HEARTS
            "motivation" -> CategoryMotif.RISING_CHEVRONS
            "food" -> CategoryMotif.STEAM_RIBBONS
            "travel" -> CategoryMotif.CLOUDS_COMPASS
            "sports" -> CategoryMotif.KINETIC_ARCS
            "technology" -> CategoryMotif.CIRCUIT_NODES
            "science" -> CategoryMotif.ATOM_ORBITS
            "animals" -> CategoryMotif.PAW_LEAVES
            "amazing facts" -> CategoryMotif.SPARK_STARS
            "mysteries" -> CategoryMotif.MYSTIC_MIST
            else -> CategoryMotif.SUNBEAMS
        }
    }

    /**
     * Picks a randomized look distinct from the current combination when the user taps Shuffle.
     */
    fun shuffleDifferentFrom(
        currentPaletteIndex: Int,
        currentStyle: AnimationStyle,
        currentBackdrop: BackdropTheme,
        currentLayout: StageLayout,
        currentAngle: HookAngle,
        paletteCount: Int = StudioPalettes.size
    ): DailyVisualRecipe {
        val rng = Random.Default
        val nextPalette = pickOtherIndex(currentPaletteIndex, paletteCount.coerceAtLeast(1), rng)
        val nextStyle = AnimationStyle.entries.filter { it != currentStyle }.random(rng)
        val nextBackdrop = BackdropTheme.entries.filter { it != currentBackdrop }.random(rng)
        val nextLayout = StageLayout.entries.filter { it != currentLayout }.random(rng)
        val nextAngle = HookAngle.entries.filter { it != currentAngle }.random(rng)
        val nextVoice = VoiceoverProfile.entries.random(rng)

        return DailyVisualRecipe(
            dateKey = todayDateKey(),
            displayDate = todayDisplayDate(),
            slotSeed = rng.nextInt(1, 9999),
            paletteIndex = nextPalette,
            style = nextStyle,
            backdropTheme = nextBackdrop,
            stageLayout = nextLayout,
            voiceoverProfile = nextVoice,
            hookAngle = nextAngle
        )
    }

    private fun pickOtherIndex(current: Int, size: Int, rng: Random): Int {
        if (size <= 1) return 0
        val offset = rng.nextInt(1, size)
        return (current + offset) % size
    }

    /**
     * Returns a deterministic visual theme override for each scene inside a video so
     * colors, backdrops, and stage layouts change automatically as the video plays.
     */
    fun themeForScene(
        basePaletteIndex: Int,
        baseStyle: AnimationStyle,
        baseBackdrop: BackdropTheme,
        baseLayout: StageLayout,
        sceneIndex: Int,
        paletteCount: Int = StudioPalettes.size
    ): SceneThemeOverride {
        val safeIdx = sceneIndex.coerceAtLeast(0)
        if (safeIdx == 0) {
            return SceneThemeOverride(
                paletteIndex = basePaletteIndex.coerceIn(0, (paletteCount - 1).coerceAtLeast(0)),
                style = baseStyle,
                backdropTheme = baseBackdrop,
                stageLayout = baseLayout
            )
        }
        val safePaletteCount = paletteCount.coerceAtLeast(1)
        val nextPalette = (basePaletteIndex + safeIdx * 3) % safePaletteCount
        val nextBackdrop = BackdropTheme.entries[(baseBackdrop.ordinal + safeIdx * 3) % BackdropTheme.entries.size]
        val nextStyle = AnimationStyle.entries[(baseStyle.ordinal + (safeIdx / 2)) % AnimationStyle.entries.size]
        val nextLayout = StageLayout.entries[(baseLayout.ordinal + safeIdx) % StageLayout.entries.size]
        return SceneThemeOverride(
            paletteIndex = nextPalette,
            style = nextStyle,
            backdropTheme = nextBackdrop,
            stageLayout = nextLayout
        )
    }
}

data class SceneThemeOverride(
    val paletteIndex: Int,
    val style: AnimationStyle,
    val backdropTheme: BackdropTheme,
    val stageLayout: StageLayout
)
