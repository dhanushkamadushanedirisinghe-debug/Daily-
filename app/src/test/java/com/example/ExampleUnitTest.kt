package com.example

import com.example.custom.CustomScriptParser
import com.example.custom.ParsedScriptFormat
import com.example.model.AnimationStyle
import com.example.model.BackdropTheme
import com.example.model.CategoryMotif
import com.example.model.DailyVariationEngine
import com.example.model.DurationOptions
import com.example.model.ScriptFormatter
import com.example.model.StageLayout
import com.example.model.StudioPalettes
import com.example.model.VideoFormat
import com.example.model.VideoLanguage
import com.example.model.VideoNouns
import com.example.model.VoiceoverProfile
import com.example.settings.AppBackgroundTheme
import com.example.settings.AppUiLanguage
import com.example.model.formatDurationLabel
import com.example.schedule.AutoScheduleConfig
import com.example.schedule.computeNextTriggerMillis
import com.example.schedule.defaultScheduleSlots
import com.example.schedule.findNextScheduledSlot
import com.example.schedule.formatSlotTime
import java.util.Calendar
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class ExampleUnitTest {

  @Test
  fun durationLabelsMatchRequestedOptions() {
    assertEquals(listOf(30, 60, 90, 120, 300), DurationOptions)
    assertEquals("30s", formatDurationLabel(30))
    assertEquals("60s", formatDurationLabel(60))
    assertEquals("90s", formatDurationLabel(90))
    assertEquals("2m", formatDurationLabel(120))
    assertEquals("5m", formatDurationLabel(300))
  }

  @Test
  fun videoFormatsHaveEncoderFriendlyEvenDimensions() {
    VideoFormat.entries.forEach { format ->
      assertTrue("${format.name} width must be divisible by 16", format.exportWidth % 16 == 0)
      assertTrue("${format.name} height must be divisible by 16", format.exportHeight % 16 == 0)
    }
  }

  @Test
  fun templateScriptSupportsLanguagesVoicesAndDurations() {
    val script = ScriptFormatter.buildTemplateScript(
      topic = "Future AI",
      durationSeconds = 300,
      language = VideoLanguage.SINHALA,
      style = AnimationStyle.CARTOON_3D,
      voiceoverProfile = VoiceoverProfile.FRIENDLY_GIRL
    )
    assertEquals(15, script.scenes.size)
    assertTrue(script.scenes.all { it.speaker == VoiceoverProfile.FRIENDLY_GIRL })
    assertEquals(0, script.scenes.first().startSeconds)
    assertEquals(300, script.scenes.last().endSeconds)
  }

  @Test
  fun rebuildScenesPreservesSelectedSpeaker() {
    val rebuilt = ScriptFormatter.rebuildScenesFromPlainText(
      rawScript = "Line one\nLine two\nLine three",
      durationSeconds = 60,
      existingScenes = emptyList(),
      style = AnimationStyle.COMIC,
      defaultSpeaker = VoiceoverProfile.FRIENDLY_GIRL
    )
    assertEquals(3, rebuilt.size)
    assertTrue(rebuilt.all { it.speaker == VoiceoverProfile.FRIENDLY_GIRL })
    assertEquals(listOf(1, 2, 3), rebuilt.map { it.sceneNumber })
  }

  @Test
  fun srtTimestampsDoNotOverlapEvenForDenseScripts() {
    val denseLines = (1..12).joinToString("\n") { "Line $it" }
    val srt = ScriptFormatter.buildSrt(denseLines, durationSeconds = 5)
    val stampRegex = Regex("(\\d{2}):(\\d{2}):(\\d{2}),(\\d{3}) --> (\\d{2}):(\\d{2}):(\\d{2}),(\\d{3})")
    val matches = stampRegex.findAll(srt).toList()
    assertEquals(12, matches.size)

    var prevEndMs = -1L
    for (m in matches) {
      val startMs = toMs(m.groupValues[1], m.groupValues[2], m.groupValues[3], m.groupValues[4])
      val endMs = toMs(m.groupValues[5], m.groupValues[6], m.groupValues[7], m.groupValues[8])
      assertTrue("endMs must be after startMs ($startMs -> $endMs)", endMs > startMs)
      assertTrue("timestamps must not overlap (prev=$prevEndMs, nextStart=$startMs)", startMs >= prevEndMs)
      prevEndMs = endMs
    }
  }

  @Test
  fun defaultAutoSlotsAre6Am12Pm6Pm12Am() {
    val labels = defaultScheduleSlots().map { it.formattedTime() }
    assertEquals(listOf("6:00 AM", "12:00 PM", "6:00 PM", "12:00 AM"), labels)
    assertEquals("12:00 AM", formatSlotTime(0, 0))
    assertEquals("12:00 PM", formatSlotTime(12, 0))
  }

  @Test
  fun computeNextTriggerPicksFutureOccurrenceAndFindsNearestSlot() {
    val base = Calendar.getInstance().apply {
      set(2026, Calendar.DECEMBER, 26, 7, 15, 0)
      set(Calendar.MILLISECOND, 0)
    }.timeInMillis

    val sixAmNext = computeNextTriggerMillis(6, 0, base)
    val sixAmCal = Calendar.getInstance().apply { timeInMillis = sixAmNext }
    assertEquals(27, sixAmCal.get(Calendar.DAY_OF_MONTH))

    assertNull(findNextScheduledSlot(AutoScheduleConfig(masterEnabled = false), base))
    val activeConfig = AutoScheduleConfig(masterEnabled = true)
    val nearest = findNextScheduledSlot(activeConfig, base)
    assertEquals("12:00 PM", nearest?.first?.formattedTime())
  }

  @Test
  fun dailyVariationEngineCreatesDistinctRecipesAndExpandedPalettes() {
    assertEquals(16, StudioPalettes.size)

    val dayOne = Calendar.getInstance().apply {
      set(2026, Calendar.DECEMBER, 26, 6, 0, 0)
      set(Calendar.MILLISECOND, 0)
    }.timeInMillis
    val dayTwo = dayOne + 86_400_000L

    val slotRecipes = (0..3).map { slot ->
      DailyVariationEngine.recipeFor(nowMillis = dayOne, slotSeed = slot)
    }
    assertEquals(4, slotRecipes.map { Triple(it.paletteIndex, it.backdropTheme, it.stageLayout) }.toSet().size)

    val nextDayRecipe = DailyVariationEngine.recipeFor(nowMillis = dayTwo, slotSeed = 0)
    assertNotEquals(slotRecipes.first(), nextDayRecipe)

    val current = slotRecipes.first()
    val shuffled = DailyVariationEngine.shuffleDifferentFrom(
      currentPaletteIndex = current.paletteIndex,
      currentStyle = current.style,
      currentBackdrop = current.backdropTheme,
      currentLayout = current.stageLayout,
      currentAngle = current.hookAngle
    )
    assertNotEquals(current.paletteIndex, shuffled.paletteIndex)
    assertNotEquals(current.style, shuffled.style)
    assertNotEquals(current.backdropTheme, shuffled.backdropTheme)
    assertNotEquals(current.stageLayout, shuffled.stageLayout)
    assertNotEquals(current.hookAngle, shuffled.hookAngle)
  }

  @Test
  fun appSettingsLanguagesAndBackgroundThemesAreComplete() {
    assertEquals(AppUiLanguage.ENGLISH, AppUiLanguage.fromCode("en"))
    assertEquals(AppUiLanguage.SINHALA, AppUiLanguage.fromCode("si"))
    assertEquals(AppUiLanguage.ENGLISH, AppUiLanguage.fromCode("unknown"))

    assertEquals(6, AppBackgroundTheme.entries.size)
    assertTrue(AppBackgroundTheme.SOFT_DAYLIGHT.isLight)
    assertTrue(AppBackgroundTheme.entries.count { !it.isLight } == 5)
    assertEquals(AppBackgroundTheme.MIDNIGHT_STUDIO, AppBackgroundTheme.fromName("missing"))

    assertEquals(10, BackdropTheme.entries.size)
  }

  @Test
  fun sceneThemeAutoRotatesDeterministicallyAcrossScenes() {
    val s0 = DailyVariationEngine.themeForScene(
      basePaletteIndex = 0,
      baseStyle = AnimationStyle.CARTOON_2D,
      baseBackdrop = BackdropTheme.COSMIC_GLOW,
      baseLayout = StageLayout.DUAL_HOSTS,
      sceneIndex = 0
    )
    val s1 = DailyVariationEngine.themeForScene(
      basePaletteIndex = 0,
      baseStyle = AnimationStyle.CARTOON_2D,
      baseBackdrop = BackdropTheme.COSMIC_GLOW,
      baseLayout = StageLayout.DUAL_HOSTS,
      sceneIndex = 1
    )
    val s2 = DailyVariationEngine.themeForScene(
      basePaletteIndex = 0,
      baseStyle = AnimationStyle.CARTOON_2D,
      baseBackdrop = BackdropTheme.COSMIC_GLOW,
      baseLayout = StageLayout.DUAL_HOSTS,
      sceneIndex = 2
    )
    assertEquals(0, s0.paletteIndex)
    assertEquals(BackdropTheme.COSMIC_GLOW, s0.backdropTheme)
    assertNotEquals(s0.paletteIndex, s1.paletteIndex)
    assertNotEquals(s0.backdropTheme, s1.backdropTheme)
    assertNotEquals(s0.stageLayout, s1.stageLayout)
    assertNotEquals(s1.paletteIndex, s2.paletteIndex)
    assertNotEquals(s1.backdropTheme, s2.backdropTheme)
  }

  @Test
  fun categoryMotifsAndDailyRecipesAdaptToCategoryAndTopicNouns() {
    assertEquals(CategoryMotif.HEARTS, DailyVariationEngine.motifForCategoryAndTopic("Love Story", "Two friends"))
    assertEquals(CategoryMotif.KINETIC_ARCS, DailyVariationEngine.motifForCategoryAndTopic("Trending News", "Epic cricket final"))
    assertEquals(CategoryMotif.CIRCUIT_NODES, DailyVariationEngine.motifForCategoryAndTopic("Everyday Life", "AI robot helper"))
    assertEquals(CategoryMotif.ATOM_ORBITS, DailyVariationEngine.motifForCategoryAndTopic("Science", "Why is the sky blue?"))
    assertEquals(CategoryMotif.STEAM_RIBBONS, DailyVariationEngine.motifForCategoryAndTopic("Food", "Best spice recipe"))

    val day1 = Calendar.getInstance().apply {
      set(2026, Calendar.DECEMBER, 26, 6, 0, 0)
      set(Calendar.MILLISECOND, 0)
    }.timeInMillis
    val day2 = day1 + 86_400_000L

    val techDay1 = DailyVariationEngine.recipeForCategory("Technology", day1)
    val loveDay1 = DailyVariationEngine.recipeForCategory("Love Story", day1)
    val techDay2 = DailyVariationEngine.recipeForCategory("Technology", day2)

    assertNotEquals(techDay1.paletteIndex, loveDay1.paletteIndex)
    assertNotEquals(techDay1, techDay2)
  }

  @Test
  fun customScriptParserHandlesJsJsonSrtPlainTextAndRoundTrip() {
    val jsParsed = CustomScriptParser.parse(
      rawInput = CustomScriptParser.SAMPLE_JS_TEMPLATE,
      durationSeconds = 60,
      style = AnimationStyle.CARTOON_2D,
      defaultSpeaker = VoiceoverProfile.FRIENDLY_BOY
    )
    assertEquals(ParsedScriptFormat.JAVASCRIPT, jsParsed.format)
    assertEquals("3 Amazing Daily Life Habits", jsParsed.title)
    assertEquals("Motivation", jsParsed.category)
    assertEquals(3, jsParsed.scenes.size)

    val jsonParsed = CustomScriptParser.parse(
      rawInput = """[{"narration": "First scene", "emotion": "excited"}, {"narration": "Second scene"}]""",
      durationSeconds = 30,
      style = AnimationStyle.COMIC,
      defaultSpeaker = VoiceoverProfile.FRIENDLY_GIRL
    )
    assertEquals(ParsedScriptFormat.JSON, jsonParsed.format)
    assertEquals(2, jsonParsed.scenes.size)
    assertEquals("excited", jsonParsed.scenes.first().emotion)

    val srtParsed = CustomScriptParser.parse(
      rawInput = "1\n00:00:00,000 --> 00:00:04,000\nHello world\n\n2\n00:00:04,000 --> 00:00:08,000\nNext line",
      durationSeconds = 30,
      style = AnimationStyle.CARTOON_3D,
      defaultSpeaker = VoiceoverProfile.FRIENDLY_BOY
    )
    assertEquals(ParsedScriptFormat.SRT, srtParsed.format)
    assertEquals(listOf("Hello world", "Next line"), srtParsed.scenes.map { it.narration })

    val exportedJs = CustomScriptParser.exportAsJavaScript(
      title = "Round Trip Video",
      category = "Technology",
      durationSeconds = 60,
      style = AnimationStyle.CARTOON_3D,
      backdrop = BackdropTheme.NEON_GRID,
      format = VideoFormat.YT_SHORTS,
      scenes = jsParsed.scenes
    )
    val reParsed = CustomScriptParser.parse(
      rawInput = exportedJs,
      durationSeconds = 60,
      style = AnimationStyle.CARTOON_3D,
      defaultSpeaker = VoiceoverProfile.FRIENDLY_GIRL
    )
    assertEquals(ParsedScriptFormat.JAVASCRIPT, reParsed.format)
    assertEquals("Round Trip Video", reParsed.title)
    assertEquals(3, reParsed.scenes.size)

    val trickyJs = CustomScriptParser.parse(
      rawInput = """
        const script = {
          title: 'Daily Tip: 6:00 AM',
          scenes: [
            { narration: 'Visit https://example.com for more tips: stay focused!', emotion: 'happy', },
          ],
        };
      """.trimIndent(),
      durationSeconds = 30,
      style = AnimationStyle.CARTOON_2D,
      defaultSpeaker = VoiceoverProfile.FRIENDLY_BOY
    )
    assertEquals(ParsedScriptFormat.JAVASCRIPT, trickyJs.format)
    assertEquals("Daily Tip: 6:00 AM", trickyJs.title)
    assertEquals("Visit https://example.com for more tips: stay focused!", trickyJs.scenes.first().narration)
  }

  @Test
  fun customNounsParseMergeMotifAndJsRoundTrip() {
    val parsed = VideoNouns.parseEntries("  AI Robot, rain;  Coffee\n\n  ")
    assertEquals(listOf("AI Robot", "rain", "Coffee"), parsed)

    val merged = VideoNouns.merge(listOf("Coffee", "Heart"), listOf("coffee", "Rocket", "Rain"))
    assertEquals(listOf("Coffee", "Heart", "Rocket", "Rain"), merged)
    assertEquals(merged, VideoNouns.deserialize(VideoNouns.serialize(merged)))
    assertEquals(listOf("Coffee", "Rocket", "Rain"), VideoNouns.remove(merged, "heart"))

    assertEquals(
      CategoryMotif.CIRCUIT_NODES,
      DailyVariationEngine.motifForCategoryAndTopic(
        category = "Everyday Life",
        topic = "Simple morning routine",
        customNouns = listOf("AI Robot")
      )
    )

    val exportedJs = CustomScriptParser.exportAsJavaScript(
      title = "Nouns Test",
      category = "Technology",
      durationSeconds = 30,
      style = AnimationStyle.CARTOON_2D,
      backdrop = BackdropTheme.NEON_GRID,
      format = VideoFormat.YT_SHORTS,
      scenes = CustomScriptParser.parse("Hello scene", 30, AnimationStyle.CARTOON_2D, VoiceoverProfile.FRIENDLY_BOY).scenes,
      nouns = listOf("AI Robot", "Rain")
    )
    val reParsed = CustomScriptParser.parse(
      rawInput = exportedJs,
      durationSeconds = 30,
      style = AnimationStyle.CARTOON_2D,
      defaultSpeaker = VoiceoverProfile.FRIENDLY_BOY
    )
    assertEquals(listOf("AI Robot", "Rain"), reParsed.nouns)

    val auto1 = VideoNouns.autoGenerate(
      category = "Technology",
      topic = "How the best robot helps with daily focus in 2026",
      maxCount = 5,
      seed = 0
    )
    val auto2 = VideoNouns.autoGenerate(
      category = "Technology",
      topic = "How the best robot helps with daily focus in 2026",
      maxCount = 5,
      seed = 2
    )
    assertEquals(5, auto1.size)
    assertTrue(auto1.any { it.equals("Robot", ignoreCase = true) })
    assertTrue(auto1.none { it.equals("the", ignoreCase = true) || it.equals("2026") })
    assertNotEquals(auto1, auto2)
  }

  private fun toMs(h: String, m: String, s: String, ms: String): Long =
    h.toLong() * 3_600_000L + m.toLong() * 60_000L + s.toLong() * 1000L + ms.toLong()
}
