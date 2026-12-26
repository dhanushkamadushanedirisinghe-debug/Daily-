package com.example.render

import android.graphics.Canvas
import android.graphics.Color
import android.graphics.LinearGradient
import android.graphics.Paint
import android.graphics.RadialGradient
import android.graphics.RectF
import android.graphics.Shader
import android.graphics.Typeface
import android.text.Layout
import android.text.StaticLayout
import android.text.TextPaint
import com.example.model.AnimationStyle
import com.example.model.BackdropTheme
import com.example.model.CharacterPalette
import com.example.model.DailyVariationEngine
import com.example.model.StageLayout
import com.example.model.StoryboardScene
import com.example.model.StudioPalettes
import com.example.model.VideoFormat
import com.example.model.VoiceoverProfile
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.sin

object SceneRenderer {

    private data class LayoutMetrics(
        val designW: Float,
        val designH: Float,
        val badgeTop: Float,
        val titleTop: Float,
        val titleMaxW: Int,
        val titleSize: Float,
        val titleMaxLines: Int,
        val boyX: Float,
        val girlX: Float,
        val charBaseY: Float,
        val charScale: Float,
        val floorY: Float,
        val floorHalfW: Float,
        val barTop: Float,
        val footerBaseline: Float
    )

    private fun metricsFor(format: VideoFormat): LayoutMetrics = when (format) {
        VideoFormat.YT_SHORTS, VideoFormat.TIKTOK -> LayoutMetrics(
            designW = 540f, designH = 960f,
            badgeTop = 46f, titleTop = 120f, titleMaxW = 456, titleSize = 32f, titleMaxLines = 3,
            boyX = 166f, girlX = 374f, charBaseY = 580f, charScale = 1.08f,
            floorY = 762f, floorHalfW = 224f,
            barTop = 888f, footerBaseline = 926f
        )

        VideoFormat.FB_FEED -> LayoutMetrics(
            designW = 640f, designH = 800f,
            badgeTop = 34f, titleTop = 94f, titleMaxW = 548, titleSize = 31f, titleMaxLines = 2,
            boyX = 200f, girlX = 440f, charBaseY = 448f, charScale = 1.06f,
            floorY = 638f, floorHalfW = 242f,
            barTop = 738f, footerBaseline = 772f
        )

        VideoFormat.FB_SQUARE -> LayoutMetrics(
            designW = 720f, designH = 720f,
            badgeTop = 28f, titleTop = 84f, titleMaxW = 620, titleSize = 30f, titleMaxLines = 2,
            boyX = 232f, girlX = 488f, charBaseY = 396f, charScale = 1.0f,
            floorY = 576f, floorHalfW = 252f,
            barTop = 664f, footerBaseline = 696f
        )

        VideoFormat.LONG_VIDEO -> LayoutMetrics(
            designW = 960f, designH = 540f,
            badgeTop = 24f, titleTop = 74f, titleMaxW = 820, titleSize = 30f, titleMaxLines = 2,
            boyX = 290f, girlX = 670f, charBaseY = 282f, charScale = 0.88f,
            floorY = 446f, floorHalfW = 320f,
            barTop = 496f, footerBaseline = 524f
        )
    }

    fun drawScene(
        canvas: Canvas,
        width: Int,
        height: Int,
        timeSeconds: Float,
        totalDurationSeconds: Int,
        title: String,
        category: String,
        style: AnimationStyle,
        palette: CharacterPalette,
        scenes: List<StoryboardScene>,
        isPlaying: Boolean,
        activeVoiceover: VoiceoverProfile = VoiceoverProfile.FRIENDLY_BOY,
        videoFormat: VideoFormat = VideoFormat.YT_SHORTS,
        backdropTheme: BackdropTheme = BackdropTheme.COSMIC_GLOW,
        stageLayout: StageLayout = StageLayout.DUAL_HOSTS,
        autoThemeChange: Boolean = false,
        customNouns: List<String> = emptyList()
    ) {
        if (width <= 0 || height <= 0) return

        val m = metricsFor(videoFormat)

        canvas.save()
        val scale = minOf(width / m.designW, height / m.designH)
        val offsetX = (width - m.designW * scale) / 2f
        val offsetY = (height - m.designH * scale) / 2f
        canvas.translate(offsetX, offsetY)
        canvas.scale(scale, scale)

        val safeDuration = totalDurationSeconds.coerceAtLeast(1)
        val activeSceneIndex = resolveActiveSceneIndex(scenes, timeSeconds, safeDuration)
        val activeScene = scenes.getOrNull(activeSceneIndex)
        val emotion = activeScene?.emotion ?: "happy"

        val sceneTheme = if (autoThemeChange && scenes.size > 1) {
            val basePaletteIndex = StudioPalettes.indexOfFirst { it.name == palette.name }.takeIf { it >= 0 } ?: 0
            DailyVariationEngine.themeForScene(
                basePaletteIndex = basePaletteIndex,
                baseStyle = style,
                baseBackdrop = backdropTheme,
                baseLayout = stageLayout,
                sceneIndex = activeSceneIndex,
                paletteCount = StudioPalettes.size
            )
        } else {
            null
        }
        val activePalette = if (sceneTheme != null) StudioPalettes[sceneTheme.paletteIndex] else palette
        val activeStyle = sceneTheme?.style ?: style
        val activeBackdrop = sceneTheme?.backdropTheme ?: backdropTheme
        val activeLayout = sceneTheme?.stageLayout ?: stageLayout

        // 1. Background gradient
        val bgPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            shader = LinearGradient(
                0f, 0f, 0f, m.designH,
                activePalette.bgTop.toInt(),
                activePalette.bgBottom.toInt(),
                Shader.TileMode.CLAMP
            )
        }
        canvas.drawRect(0f, 0f, m.designW, m.designH, bgPaint)

        // Daily varied visual backdrop theme
        when (activeBackdrop) {
            BackdropTheme.COSMIC_GLOW -> when (activeStyle) {
                AnimationStyle.CARTOON_2D -> draw2DBackdrop(canvas, m, timeSeconds, activePalette)
                AnimationStyle.CARTOON_3D -> draw3DBackdrop(canvas, m, timeSeconds, activePalette)
                AnimationStyle.COMIC -> drawComicBackdrop(canvas, m, timeSeconds, activePalette)
            }
            BackdropTheme.CITY_SUNSET -> drawCitySkylineBackdrop(canvas, m, timeSeconds, activePalette)
            BackdropTheme.STUDIO_WAVES -> drawWavesBackdrop(canvas, m, timeSeconds, activePalette)
            BackdropTheme.NEON_GRID -> drawNeonGridBackdrop(canvas, m, timeSeconds, activePalette)
            BackdropTheme.AURORA_RIBBONS -> drawAuroraBackdrop(canvas, m, timeSeconds, activePalette)
            BackdropTheme.COMIC_BURST -> drawComicBackdrop(canvas, m, timeSeconds, activePalette)
            BackdropTheme.STAR_PARTICLES -> drawStarParticlesBackdrop(canvas, m, timeSeconds, activePalette)
            BackdropTheme.SPOTLIGHT_STAGE -> drawSpotlightStageBackdrop(canvas, m, timeSeconds, activePalette)
            BackdropTheme.BOKEH_LIGHTS -> drawBokehBackdrop(canvas, m, timeSeconds, activePalette)
            BackdropTheme.GRADIENT_PRISM -> drawPrismBackdrop(canvas, m, timeSeconds, activePalette)
        }

        // Daily category + topic-noun visual motif overlay (hearts, orbits, circuits, music bars, etc.)
        val displayTitle = title.ifBlank { "Daily Trend Video" }
        val activeMotif = DailyVariationEngine.motifForCategoryAndTopic(
            category = category,
            topic = displayTitle,
            customNouns = customNouns
        )
        CategoryMotifRenderer.drawMotif(
            canvas = canvas,
            designW = m.designW,
            designH = m.designH,
            floorY = m.floorY,
            timeSeconds = timeSeconds,
            motif = activeMotif,
            palette = activePalette
        )
        if (customNouns.isNotEmpty()) {
            CategoryMotifRenderer.drawCustomNounChips(
                canvas = canvas,
                designW = m.designW,
                designH = m.designH,
                titleTop = m.titleTop,
                floorY = m.floorY,
                timeSeconds = timeSeconds,
                nouns = customNouns,
                palette = activePalette
            )
        }

        // 2. Top Category + Platform Format Badge
        drawCategoryBadge(canvas, m, category, activeStyle, videoFormat, activePalette)

        // 3. Wrapped Title (StaticLayout for native Sinhala & English shaping)
        drawWrappedText(
            canvas = canvas,
            text = displayTitle,
            centerX = m.designW / 2f,
            topY = m.titleTop,
            maxWidth = m.titleMaxW,
            textSize = m.titleSize,
            color = Color.WHITE,
            bold = true,
            shadow = true,
            maxLines = m.titleMaxLines
        )

        // 4. Stage & Cartoon Host Character(s) based on active layout
        val tMs = timeSeconds * 1000f
        drawStageFloor(canvas, m, activeStyle, activeLayout, activePalette)

        val boyIsActive = activeVoiceover == VoiceoverProfile.FRIENDLY_BOY
        val girlIsActive = activeVoiceover == VoiceoverProfile.FRIENDLY_GIRL

        when (activeLayout) {
            StageLayout.DUAL_HOSTS -> {
                drawCharacter(
                    canvas = canvas,
                    cx = m.boyX,
                    baseY = m.charBaseY,
                    charScale = m.charScale,
                    floorY = m.floorY,
                    timeMs = tMs,
                    bodyColor = activePalette.leadColor.toInt(),
                    phaseOffset = 1.75f,
                    emotion = emotion,
                    style = activeStyle,
                    isTalking = boyIsActive && isPlaying,
                    isHighlighted = boyIsActive,
                    isGirl = false,
                    facingRight = true
                )
                drawCharacter(
                    canvas = canvas,
                    cx = m.girlX,
                    baseY = m.charBaseY,
                    charScale = m.charScale,
                    floorY = m.floorY,
                    timeMs = tMs,
                    bodyColor = activePalette.coHostColor.toInt(),
                    phaseOffset = 3.65f,
                    emotion = emotion,
                    style = activeStyle,
                    isTalking = girlIsActive && isPlaying,
                    isHighlighted = girlIsActive,
                    isGirl = true,
                    facingRight = false
                )
            }

            StageLayout.SOLO_SPOTLIGHT -> {
                val soloColor = if (girlIsActive) activePalette.coHostColor.toInt() else activePalette.leadColor.toInt()
                val beamPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                    shader = RadialGradient(
                        m.designW / 2f, m.charBaseY + 60f, m.floorHalfW * 1.15f,
                        Color.argb(
                            88,
                            Color.red(soloColor),
                            Color.green(soloColor),
                            Color.blue(soloColor)
                        ),
                        Color.TRANSPARENT,
                        Shader.TileMode.CLAMP
                    )
                }
                canvas.drawCircle(m.designW / 2f, m.charBaseY + 60f, m.floorHalfW * 1.15f, beamPaint)

                drawCharacter(
                    canvas = canvas,
                    cx = m.designW / 2f,
                    baseY = m.charBaseY - 12f,
                    charScale = m.charScale * 1.24f,
                    floorY = m.floorY + 6f,
                    timeMs = tMs,
                    bodyColor = soloColor,
                    phaseOffset = if (girlIsActive) 2.4f else 1.1f,
                    emotion = emotion,
                    style = activeStyle,
                    isTalking = isPlaying,
                    isHighlighted = true,
                    isGirl = girlIsActive,
                    facingRight = !girlIsActive
                )
            }

            StageLayout.STAGE_PODIUM -> {
                val shift = (m.girlX - m.boyX) * 0.14f
                drawCharacter(
                    canvas = canvas,
                    cx = m.boyX + shift,
                    baseY = m.charBaseY - 26f,
                    charScale = m.charScale * 0.96f,
                    floorY = m.floorY - 20f,
                    timeMs = tMs,
                    bodyColor = activePalette.leadColor.toInt(),
                    phaseOffset = 1.4f,
                    emotion = emotion,
                    style = activeStyle,
                    isTalking = boyIsActive && isPlaying,
                    isHighlighted = boyIsActive,
                    isGirl = false,
                    facingRight = true
                )
                drawCharacter(
                    canvas = canvas,
                    cx = m.girlX - shift,
                    baseY = m.charBaseY - 26f,
                    charScale = m.charScale * 0.96f,
                    floorY = m.floorY - 20f,
                    timeMs = tMs,
                    bodyColor = activePalette.coHostColor.toInt(),
                    phaseOffset = 3.2f,
                    emotion = emotion,
                    style = activeStyle,
                    isTalking = girlIsActive && isPlaying,
                    isHighlighted = girlIsActive,
                    isGirl = true,
                    facingRight = false
                )
            }
        }

        // Smooth glow pulse right after an automatic per-scene theme switch
        if (autoThemeChange && scenes.size > 1 && activeSceneIndex > 0) {
            val sceneDuration = safeDuration.toFloat() / scenes.size.toFloat()
            val timeInScene = timeSeconds - (activeSceneIndex * sceneDuration)
            if (timeInScene in 0f..0.38f) {
                val alpha = ((1f - timeInScene / 0.38f) * 90f).toInt().coerceIn(0, 90)
                val accentInt = activePalette.accent.toInt()
                val flashPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                    color = Color.argb(alpha, Color.red(accentInt), Color.green(accentInt), Color.blue(accentInt))
                }
                canvas.drawRect(0f, 0f, m.designW, m.designH, flashPaint)
            }
        }

        // 5. Progress Bar & Branding Footer (no bottom captions)
        val progress = (timeSeconds / safeDuration.toFloat()).coerceIn(0f, 1f)
        drawFooter(canvas, m, progress, timeSeconds, safeDuration, videoFormat, activePalette)

        canvas.restore()
    }

    private fun resolveActiveSceneIndex(
        scenes: List<StoryboardScene>,
        timeSeconds: Float,
        durationSeconds: Int
    ): Int {
        if (scenes.isEmpty()) return -1
        val wrapped = timeSeconds.coerceIn(0f, durationSeconds.toFloat())
        return ((wrapped / durationSeconds.toFloat()) * scenes.size)
            .toInt()
            .coerceIn(0, scenes.lastIndex)
    }

    private fun draw2DBackdrop(canvas: Canvas, m: LayoutMetrics, t: Float, palette: CharacterPalette) {
        val dotPaint = Paint(Paint.ANTI_ALIAS_FLAG)
        val wInt = m.designW.toInt().coerceAtLeast(1)
        val hInt = m.designH.toInt().coerceAtLeast(1)
        for (i in 0 until 26) {
            val baseX = ((i * 97) % wInt).toFloat()
            val baseY = ((i * 137) % hInt).toFloat()
            val driftY = sin(t * 0.9f + i * 0.7f) * 14f
            val radius = if (i % 5 == 0) 5.5f else 3f
            dotPaint.color = if (i % 4 == 0) {
                Color.argb(
                    65,
                    Color.red(palette.accent.toInt()),
                    Color.green(palette.accent.toInt()),
                    Color.blue(palette.accent.toInt())
                )
            } else {
                Color.argb(34, 255, 255, 255)
            }
            canvas.drawCircle(baseX, baseY + driftY, radius, dotPaint)
        }

        val haloRadius = minOf(m.designW, m.designH) * 0.56f
        val haloPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            shader = RadialGradient(
                m.designW / 2f, m.designH * 0.49f, haloRadius,
                Color.argb(
                    72,
                    Color.red(palette.accent.toInt()),
                    Color.green(palette.accent.toInt()),
                    Color.blue(palette.accent.toInt())
                ),
                Color.TRANSPARENT,
                Shader.TileMode.CLAMP
            )
        }
        canvas.drawCircle(m.designW / 2f, m.designH * 0.49f, haloRadius, haloPaint)
    }

    private fun draw3DBackdrop(canvas: Canvas, m: LayoutMetrics, t: Float, palette: CharacterPalette) {
        val orbPaint = Paint(Paint.ANTI_ALIAS_FLAG)
        val mainRadius = maxOf(m.designW, m.designH) * 0.48f
        orbPaint.shader = RadialGradient(
            m.designW / 2f, m.designH * 0.44f, mainRadius,
            Color.argb(
                120,
                Color.red(palette.accent.toInt()),
                Color.green(palette.accent.toInt()),
                Color.blue(palette.accent.toInt())
            ),
            Color.TRANSPARENT,
            Shader.TileMode.CLAMP
        )
        canvas.drawCircle(m.designW / 2f, m.designH * 0.44f, mainRadius, orbPaint)

        for (i in 0 until 8) {
            val ox = 60f + ((i * 157) % (m.designW - 120f).toInt().coerceAtLeast(10))
            val oy = 90f + ((i * 179) % (m.designH - 180f).toInt().coerceAtLeast(10)) + sin(t * 0.7f + i) * 18f
            val r = 16f + (i % 3) * 13f
            val c = if (i % 2 == 0) palette.leadColor.toInt() else palette.accent.toInt()
            orbPaint.shader = RadialGradient(
                ox - r * 0.3f, oy - r * 0.3f, r,
                Color.argb(115, 255, 255, 255),
                Color.argb(18, Color.red(c), Color.green(c), Color.blue(c)),
                Shader.TileMode.CLAMP
            )
            canvas.drawCircle(ox, oy, r, orbPaint)
        }
    }

    private fun drawComicBackdrop(canvas: Canvas, m: LayoutMetrics, t: Float, palette: CharacterPalette) {
        val cx = m.designW / 2f
        val cy = m.designH * 0.5f
        val rayLen = maxOf(m.designW, m.designH) * 1.1f
        val rayPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.argb(26, 255, 255, 255)
            this.style = Paint.Style.FILL
        }
        val numRays = 14
        val angleOffset = t * 6f
        for (i in 0 until numRays) {
            val a1 = Math.toRadians((i * (360f / numRays) + angleOffset).toDouble())
            val a2 = Math.toRadians((i * (360f / numRays) + 12f + angleOffset).toDouble())
            val path = android.graphics.Path().apply {
                moveTo(cx, cy)
                lineTo(cx + cos(a1).toFloat() * rayLen, cy + sin(a1).toFloat() * rayLen)
                lineTo(cx + cos(a2).toFloat() * rayLen, cy + sin(a2).toFloat() * rayLen)
                close()
            }
            canvas.drawPath(path, rayPaint)
        }

        val dotPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.argb(
                42,
                Color.red(palette.leadColor.toInt()),
                Color.green(palette.leadColor.toInt()),
                Color.blue(palette.leadColor.toInt())
            )
        }
        val band = m.designH * 0.18f
        var y = 20f
        while (y < m.designH) {
            if (y < band || y > m.designH - band) {
                var x = 18f
                while (x < m.designW) {
                    canvas.drawCircle(x, y, 3.2f, dotPaint)
                    x += 28f
                }
            }
            y += 28f
        }

        val framePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = palette.leadColor.toInt()
            this.style = Paint.Style.STROKE
            strokeWidth = 6f
        }
        canvas.drawRoundRect(RectF(12f, 12f, m.designW - 12f, m.designH - 12f), 20f, 20f, framePaint)
    }

    private fun drawCitySkylineBackdrop(canvas: Canvas, m: LayoutMetrics, t: Float, palette: CharacterPalette) {
        val sunRadius = minOf(m.designW, m.designH) * 0.28f
        val sunCx = m.designW * 0.5f
        val sunCy = m.floorY - sunRadius * 0.55f + sin(t * 0.5f) * 6f
        val sunPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            shader = RadialGradient(
                sunCx, sunCy, sunRadius,
                Color.argb(185, Color.red(palette.leadColor.toInt()), Color.green(palette.leadColor.toInt()), Color.blue(palette.leadColor.toInt())),
                Color.argb(15, Color.red(palette.accent.toInt()), Color.green(palette.accent.toInt()), Color.blue(palette.accent.toInt())),
                Shader.TileMode.CLAMP
            )
        }
        canvas.drawCircle(sunCx, sunCy, sunRadius, sunPaint)

        // Silhouette skyline towers
        val towerPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.argb(120, 8, 14, 30)
        }
        val windowPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.argb(95, Color.red(palette.leadColor.toInt()), Color.green(palette.leadColor.toInt()), Color.blue(palette.leadColor.toInt()))
        }
        val count = 11
        val bw = m.designW / count
        for (i in 0 until count) {
            val h = 75f + ((i * 53) % 140)
            val left = i * bw + 3f
            val top = m.floorY - h + 30f
            val right = (i + 1) * bw - 3f
            canvas.drawRoundRect(RectF(left, top, right, m.designH), 4f, 4f, towerPaint)
            if (i % 2 == 0 && h > 110f) {
                var wy = top + 16f
                while (wy < m.floorY - 12f) {
                    canvas.drawRect(left + 8f, wy, left + 16f, wy + 7f, windowPaint)
                    canvas.drawRect(right - 16f, wy, right - 8f, wy + 7f, windowPaint)
                    wy += 22f
                }
            }
        }
    }

    private fun drawWavesBackdrop(canvas: Canvas, m: LayoutMetrics, t: Float, palette: CharacterPalette) {
        val accent = palette.accent.toInt()
        val lead = palette.leadColor.toInt()
        val colors = listOf(
            Color.argb(45, Color.red(accent), Color.green(accent), Color.blue(accent)),
            Color.argb(58, Color.red(lead), Color.green(lead), Color.blue(lead)),
            Color.argb(38, 255, 255, 255)
        )
        colors.forEachIndexed { idx, col ->
            val path = android.graphics.Path()
            val baseY = m.designH * (0.44f + idx * 0.14f)
            val amp = 26f + idx * 10f
            val freq = 0.011f + idx * 0.003f
            val speed = t * (1.2f + idx * 0.45f)
            path.moveTo(0f, m.designH)
            var x = 0f
            while (x <= m.designW + 20f) {
                val y = baseY + sin(x * freq + speed) * amp
                path.lineTo(x, y)
                x += 20f
            }
            path.lineTo(m.designW, m.designH)
            path.close()
            canvas.drawPath(path, Paint(Paint.ANTI_ALIAS_FLAG).apply { color = col })
        }
    }

    private fun drawNeonGridBackdrop(canvas: Canvas, m: LayoutMetrics, t: Float, palette: CharacterPalette) {
        val horizonY = m.floorY - 90f
        val linePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.argb(
                75,
                Color.red(palette.accent.toInt()),
                Color.green(palette.accent.toInt()),
                Color.blue(palette.accent.toInt())
            )
            this.style = Paint.Style.STROKE
            strokeWidth = 2f
        }
        // Horizontal perspective lines moving smoothly toward viewer
        val phase = (t * 0.6f) % 1f
        for (i in 0..8) {
            val p = ((i + phase) / 9f)
            val y = horizonY + (p * p) * (m.designH - horizonY)
            canvas.drawLine(0f, y, m.designW, y, linePaint)
        }
        // Radiating vertical perspective lines
        val cx = m.designW / 2f
        for (i in -5..5) {
            val bottomX = cx + i * (m.designW * 0.17f)
            canvas.drawLine(cx, horizonY, bottomX, m.designH, linePaint)
        }
        // Horizon glow bar
        val glowPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = palette.leadColor.toInt()
            strokeWidth = 3f
            alpha = 150
        }
        canvas.drawLine(0f, horizonY, m.designW, horizonY, glowPaint)
    }

    private fun drawAuroraBackdrop(canvas: Canvas, m: LayoutMetrics, t: Float, palette: CharacterPalette) {
        val ribbons = listOf(
            palette.accent.toInt() to 0.24f,
            palette.coHostColor.toInt() to 0.38f,
            palette.leadColor.toInt() to 0.52f
        )
        ribbons.forEachIndexed { idx, (col, frac) ->
            val path = android.graphics.Path()
            val yBase = m.designH * frac
            val strokeP = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = Color.argb(64, Color.red(col), Color.green(col), Color.blue(col))
                this.style = Paint.Style.STROKE
                strokeWidth = 72f
                strokeCap = Paint.Cap.ROUND
            }
            path.moveTo(-40f, yBase + sin(t * 0.7f + idx) * 28f)
            path.cubicTo(
                m.designW * 0.33f, yBase - 65f + cos(t * 0.5f + idx) * 32f,
                m.designW * 0.66f, yBase + 65f + sin(t * 0.6f + idx) * 30f,
                m.designW + 40f, yBase + cos(t * 0.7f + idx) * 22f
            )
            canvas.drawPath(path, strokeP)
        }
    }

    private fun drawStarParticlesBackdrop(canvas: Canvas, m: LayoutMetrics, t: Float, palette: CharacterPalette) {
        val starPaint = Paint(Paint.ANTI_ALIAS_FLAG)
        val lead = palette.leadColor.toInt()
        val accent = palette.accent.toInt()
        for (i in 0 until 44) {
            val sx = ((i * 173 + 31) % m.designW.toInt()).toFloat()
            val sy = (((i * 257 + 79) % (m.designH * 0.85f).toInt()).toFloat())
            val twinkle = (sin(t * (1.8f + (i % 5) * 0.45f) + i * 1.1f) * 0.5f + 0.5f)
            val radius = 1.4f + (i % 4) * 0.9f * (0.65f + twinkle * 0.5f)
            val baseCol = when (i % 3) {
                0 -> Color.WHITE
                1 -> lead
                else -> accent
            }
            starPaint.color = Color.argb(
                (70 + twinkle * 175).toInt().coerceIn(0, 255),
                Color.red(baseCol),
                Color.green(baseCol),
                Color.blue(baseCol)
            )
            canvas.drawCircle(sx, sy, radius, starPaint)
        }

        // Periodic drifting shooting star
        val cycle = (t * 0.28f) % 1f
        if (cycle < 0.45f) {
            val p = cycle / 0.45f
            val headX = m.designW * (0.1f + p * 0.95f)
            val headY = m.designH * (0.10f + p * 0.24f)
            val streakPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                shader = LinearGradient(
                    headX - 95f, headY - 26f, headX, headY,
                    Color.TRANSPARENT,
                    Color.argb(210, 255, 255, 255),
                    Shader.TileMode.CLAMP
                )
                strokeWidth = 3.2f
                strokeCap = Paint.Cap.ROUND
            }
            canvas.drawLine(headX - 95f, headY - 26f, headX, headY, streakPaint)
        }
    }

    private fun drawSpotlightStageBackdrop(canvas: Canvas, m: LayoutMetrics, t: Float, palette: CharacterPalette) {
        val leftColor = palette.accent.toInt()
        val rightColor = palette.leadColor.toInt()
        val swayA = sin(t * 0.85f) * m.designW * 0.14f
        val swayB = cos(t * 0.72f) * m.designW * 0.14f

        val coneA = android.graphics.Path().apply {
            moveTo(m.designW * 0.12f, -20f)
            lineTo(m.designW * 0.36f + swayA, m.floorY + 30f)
            lineTo(m.designW * 0.02f + swayA, m.floorY + 30f)
            close()
        }
        canvas.drawPath(coneA, Paint(Paint.ANTI_ALIAS_FLAG).apply {
            shader = LinearGradient(
                m.designW * 0.12f, 0f, m.designW * 0.19f + swayA, m.floorY,
                Color.argb(95, Color.red(leftColor), Color.green(leftColor), Color.blue(leftColor)),
                Color.TRANSPARENT,
                Shader.TileMode.CLAMP
            )
        })

        val coneB = android.graphics.Path().apply {
            moveTo(m.designW * 0.88f, -20f)
            lineTo(m.designW * 0.98f + swayB, m.floorY + 30f)
            lineTo(m.designW * 0.64f + swayB, m.floorY + 30f)
            close()
        }
        canvas.drawPath(coneB, Paint(Paint.ANTI_ALIAS_FLAG).apply {
            shader = LinearGradient(
                m.designW * 0.88f, 0f, m.designW * 0.81f + swayB, m.floorY,
                Color.argb(95, Color.red(rightColor), Color.green(rightColor), Color.blue(rightColor)),
                Color.TRANSPARENT,
                Shader.TileMode.CLAMP
            )
        })

        // Soft glowing top truss lights
        val bulbPaint = Paint(Paint.ANTI_ALIAS_FLAG)
        for (i in 0..4) {
            val bx = m.designW * (0.14f + i * 0.18f)
            val glowCol = if (i % 2 == 0) leftColor else rightColor
            bulbPaint.color = Color.argb(145, Color.red(glowCol), Color.green(glowCol), Color.blue(glowCol))
            canvas.drawCircle(bx, 22f, 10f, bulbPaint)
            bulbPaint.color = Color.argb(230, 255, 255, 255)
            canvas.drawCircle(bx, 22f, 4f, bulbPaint)
        }
    }

    private fun drawBokehBackdrop(canvas: Canvas, m: LayoutMetrics, t: Float, palette: CharacterPalette) {
        val colors = listOf(palette.leadColor.toInt(), palette.coHostColor.toInt(), palette.accent.toInt(), Color.WHITE)
        val bokehPaint = Paint(Paint.ANTI_ALIAS_FLAG)
        for (i in 0 until 16) {
            val col = colors[i % colors.size]
            val bx = ((i * 119 + 45) % m.designW.toInt()).toFloat() + sin(t * 0.5f + i) * 18f
            val baseSpeed = 16f + (i % 4) * 7f
            val by = m.designH - ((t * baseSpeed + i * 93f) % (m.designH + 140f)) + 70f
            val r = 24f + (i % 5) * 16f
            bokehPaint.shader = RadialGradient(
                bx, by, r,
                Color.argb(66, Color.red(col), Color.green(col), Color.blue(col)),
                Color.argb(8, Color.red(col), Color.green(col), Color.blue(col)),
                Shader.TileMode.CLAMP
            )
            canvas.drawCircle(bx, by, r, bokehPaint)
        }
    }

    private fun drawPrismBackdrop(canvas: Canvas, m: LayoutMetrics, t: Float, palette: CharacterPalette) {
        val colors = listOf(
            palette.accent.toInt(),
            palette.leadColor.toInt(),
            palette.coHostColor.toInt()
        )
        canvas.save()
        canvas.rotate(-22f + sin(t * 0.3f) * 5f, m.designW / 2f, m.designH / 2f)
        colors.forEachIndexed { idx, col ->
            val bandY = m.designH * (0.14f + idx * 0.28f) + cos(t * 0.65f + idx) * 24f
            val bandPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                shader = LinearGradient(
                    0f, bandY, 0f, bandY + 120f,
                    Color.TRANSPARENT,
                    Color.argb(64, Color.red(col), Color.green(col), Color.blue(col)),
                    Shader.TileMode.MIRROR
                )
            }
            canvas.drawRect(-m.designW * 0.4f, bandY, m.designW * 1.4f, bandY + 135f, bandPaint)
        }
        canvas.restore()

        val ringPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.argb(46, 255, 255, 255)
            this.style = Paint.Style.STROKE
            strokeWidth = 2.5f
        }
        val cx = m.designW / 2f
        val cy = m.designH * 0.44f
        canvas.drawCircle(cx, cy, minOf(m.designW, m.designH) * (0.31f + sin(t * 0.8f) * 0.02f), ringPaint)
        canvas.drawCircle(cx, cy, minOf(m.designW, m.designH) * (0.43f + cos(t * 0.6f) * 0.02f), ringPaint)
    }

    private fun drawStageFloor(
        canvas: Canvas,
        m: LayoutMetrics,
        style: AnimationStyle,
        stageLayout: StageLayout,
        palette: CharacterPalette
    ) {
        if (stageLayout == StageLayout.STAGE_PODIUM) {
            val podiumRect = RectF(
                m.designW / 2f - m.floorHalfW * 0.92f,
                m.floorY - 36f,
                m.designW / 2f + m.floorHalfW * 0.92f,
                m.floorY + 34f
            )
            val podiumPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                shader = LinearGradient(
                    podiumRect.left, podiumRect.top, podiumRect.left, podiumRect.bottom,
                    Color.argb(185, Color.red(palette.accent.toInt()), Color.green(palette.accent.toInt()), Color.blue(palette.accent.toInt())),
                    Color.argb(180, 10, 16, 32),
                    Shader.TileMode.CLAMP
                )
            }
            canvas.drawRoundRect(podiumRect, 20f, 20f, podiumPaint)
            val rim = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = Color.argb(140, 255, 255, 255)
                this.style = Paint.Style.STROKE
                strokeWidth = 2.5f
            }
            canvas.drawRoundRect(podiumRect, 20f, 20f, rim)
            return
        }

        val floorRect = RectF(
            m.designW / 2f - m.floorHalfW,
            m.floorY - 14f,
            m.designW / 2f + m.floorHalfW,
            m.floorY + 20f
        )
        val floorPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = if (style == AnimationStyle.COMIC) {
                Color.argb(120, 8, 12, 24)
            } else {
                Color.argb(90, 6, 10, 22)
            }
        }
        canvas.drawOval(floorRect, floorPaint)

        if (style == AnimationStyle.CARTOON_3D) {
            val rimPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = Color.argb(
                    70,
                    Color.red(palette.accent.toInt()),
                    Color.green(palette.accent.toInt()),
                    Color.blue(palette.accent.toInt())
                )
                this.style = Paint.Style.STROKE
                strokeWidth = 3f
            }
            canvas.drawOval(floorRect, rimPaint)
        }
    }

    private fun drawCategoryBadge(
        canvas: Canvas,
        m: LayoutMetrics,
        category: String,
        style: AnimationStyle,
        format: VideoFormat,
        palette: CharacterPalette
    ) {
        val label = "${category.uppercase()}  •  ${format.shortLabel.uppercase()}  •  ${style.shortLabel.uppercase()}"
        val textPaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.WHITE
            textSize = 14f
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
            letterSpacing = 0.06f
            textAlign = Paint.Align.CENTER
        }
        val maxTextW = (m.designW - 80f).coerceAtLeast(100f)
        var tw = textPaint.measureText(label)
        if (tw > maxTextW && tw > 0f) {
            textPaint.textSize = (textPaint.textSize * (maxTextW / tw)).coerceAtLeast(10f)
            tw = textPaint.measureText(label)
        }
        val pillW = (tw + 40f).coerceAtMost(m.designW - 40f)
        val left = (m.designW - pillW) / 2f
        val rect = RectF(left, m.badgeTop, left + pillW, m.badgeTop + 34f)

        val pillPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.argb(180, 12, 20, 40)
        }
        canvas.drawRoundRect(rect, 17f, 17f, pillPaint)

        val borderPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = palette.accent.toInt()
            this.style = Paint.Style.STROKE
            strokeWidth = 2f
        }
        canvas.drawRoundRect(rect, 17f, 17f, borderPaint)

        val baseline = rect.centerY() - (textPaint.descent() + textPaint.ascent()) / 2f
        canvas.drawText(label, m.designW / 2f, baseline, textPaint)
    }

    private fun drawCharacter(
        canvas: Canvas,
        cx: Float,
        baseY: Float,
        charScale: Float,
        floorY: Float,
        timeMs: Float,
        bodyColor: Int,
        phaseOffset: Float,
        emotion: String,
        style: AnimationStyle,
        isTalking: Boolean,
        isHighlighted: Boolean,
        isGirl: Boolean,
        facingRight: Boolean
    ) {
        val bounce = sin((timeMs / 190f) + phaseOffset) * (if (isHighlighted) 14f else 7f)
        val waveAngle = sin((timeMs / 160f) + phaseOffset) * (if (isHighlighted) 24f else 10f)
        val blinkCycle = ((timeMs / 1000f) + phaseOffset) % 3.6f
        val isBlinking = blinkCycle > 3.45f

        val fillPaint = Paint(Paint.ANTI_ALIAS_FLAG)
        val strokePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            this.style = Paint.Style.STROKE
            color = Color.rgb(18, 28, 48)
            strokeWidth = if (style == AnimationStyle.COMIC) 5f else 0f
            strokeCap = Paint.Cap.ROUND
        }

        // Spotlight ring under active voiceover host
        if (isHighlighted) {
            val glowRing = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = bodyColor
                this.style = Paint.Style.STROKE
                strokeWidth = 4f * charScale
                alpha = 195
            }
            val rw = 62f * charScale
            val rh = 16f * charScale
            canvas.drawOval(RectF(cx - rw, floorY - rh, cx + rw, floorY + rh), glowRing)
        }

        // Ground shadow
        val shadowScale = (1f - (bounce / 65f)).coerceIn(0.75f, 1.15f) * charScale
        fillPaint.color = Color.argb(95, 0, 0, 0)
        canvas.drawOval(
            RectF(cx - 52f * shadowScale, floorY - 10f, cx + 52f * shadowScale, floorY + 10f),
            fillPaint
        )

        canvas.save()
        canvas.translate(cx, baseY + bounce * charScale)
        canvas.scale(charScale, charScale)

        // Arms
        val skinColor = Color.rgb(255, 214, 181)
        val armPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = skinColor
            this.style = Paint.Style.STROKE
            strokeWidth = 14f
            strokeCap = Paint.Cap.ROUND
        }
        val leftWave = if (facingRight) -waveAngle else waveAngle * 0.4f
        val rightWave = if (!facingRight) waveAngle else -waveAngle * 0.4f

        canvas.drawLine(-42f, 68f, -82f, 108f + leftWave, armPaint)
        canvas.drawLine(42f, 68f, 82f, 108f + rightWave, armPaint)

        // Legs
        val legPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.rgb(24, 38, 66)
            this.style = Paint.Style.STROKE
            strokeWidth = 16f
            strokeCap = Paint.Cap.ROUND
        }
        canvas.drawLine(-20f, 160f, -24f, 188f, legPaint)
        canvas.drawLine(20f, 160f, 24f, 188f, legPaint)

        // Body torso
        val torsoRect = RectF(-48f, 32f, 48f, 164f)
        if (style == AnimationStyle.CARTOON_3D) {
            fillPaint.shader = LinearGradient(
                -48f, 32f, 48f, 164f,
                lighten(bodyColor, 0.25f),
                darken(bodyColor, 0.28f),
                Shader.TileMode.CLAMP
            )
        } else {
            fillPaint.shader = null
            fillPaint.color = bodyColor
        }
        canvas.drawRoundRect(torsoRect, 26f, 26f, fillPaint)
        fillPaint.shader = null
        if (style == AnimationStyle.COMIC) {
            canvas.drawRoundRect(torsoRect, 26f, 26f, strokePaint)
        }

        // Head
        if (style == AnimationStyle.CARTOON_3D) {
            fillPaint.shader = RadialGradient(
                -16f, -18f, 68f,
                lighten(skinColor, 0.22f),
                darken(skinColor, 0.16f),
                Shader.TileMode.CLAMP
            )
        } else {
            fillPaint.shader = null
            fillPaint.color = skinColor
        }
        canvas.drawCircle(0f, 0f, 49f, fillPaint)
        fillPaint.shader = null
        if (style == AnimationStyle.COMIC) {
            canvas.drawCircle(0f, 0f, 49f, strokePaint)
        }

        // Hair distinction: short tuft for Friendly Boy, rounded bob + ponytail + bow for Friendly Girl
        fillPaint.color = darken(bodyColor, 0.42f)
        if (isGirl) {
            canvas.drawCircle(44f, -8f, 20f, fillPaint)
            canvas.drawArc(RectF(-50f, -54f, 50f, 10f), 175f, 190f, true, fillPaint)
            val bowPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.rgb(255, 210, 105) }
            canvas.drawCircle(36f, -34f, 9f, bowPaint)
            canvas.drawCircle(22f, -30f, 8f, bowPaint)
        } else {
            canvas.drawArc(RectF(-44f, -52f, 44f, -10f), 190f, 160f, true, fillPaint)
        }

        // Cheek blush
        fillPaint.color = Color.argb(72, 255, 119, 119)
        canvas.drawOval(RectF(-35f, 3f, -19f, 13f), fillPaint)
        canvas.drawOval(RectF(19f, 3f, 35f, 13f), fillPaint)

        // Eyes
        val eyePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.rgb(21, 33, 59)
            strokeCap = Paint.Cap.ROUND
            strokeWidth = 4f
        }
        val eyeOffsetX = if (facingRight) 2f else -2f
        if (isBlinking) {
            canvas.drawLine(-23f + eyeOffsetX, -5f, -11f + eyeOffsetX, -5f, eyePaint)
            canvas.drawLine(11f + eyeOffsetX, -5f, 23f + eyeOffsetX, -5f, eyePaint)
        } else {
            val eyeRadius = if (emotion == "surprised" || emotion == "excited") 6.8f else 5.4f
            canvas.drawCircle(-17f + eyeOffsetX, -6f, eyeRadius, eyePaint)
            canvas.drawCircle(17f + eyeOffsetX, -6f, eyeRadius, eyePaint)
            val glintPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.WHITE }
            canvas.drawCircle(-19f + eyeOffsetX, -8f, 2f, glintPaint)
            canvas.drawCircle(15f + eyeOffsetX, -8f, 2f, glintPaint)
        }

        // Eyebrows
        val browPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.rgb(42, 34, 34)
            strokeWidth = 3.5f
            strokeCap = Paint.Cap.ROUND
        }
        val browRaise = if (emotion == "surprised" || emotion == "curious") -5f else 0f
        canvas.drawLine(-25f, -20f + browRaise, -9f, -21f + browRaise, browPaint)
        canvas.drawLine(9f, -21f + browRaise, 25f, -20f + browRaise, browPaint)

        // Mouth
        val mouthPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.rgb(152, 75, 75)
            strokeWidth = 4.5f
            strokeCap = Paint.Cap.ROUND
        }
        val openAmount = if (isTalking) abs(sin((timeMs / 95f) + phaseOffset)) * 10f else 0f
        if (emotion == "surprised" || openAmount > 5.5f) {
            mouthPaint.style = Paint.Style.FILL
            canvas.drawOval(RectF(-11f, 10f, 11f, 18f + openAmount * 0.7f), mouthPaint)
        } else {
            mouthPaint.style = Paint.Style.STROKE
            canvas.drawArc(RectF(-15f, 4f, 15f, 24f), 10f, 160f, false, mouthPaint)
        }

        canvas.restore()
    }

    private fun drawFooter(
        canvas: Canvas,
        m: LayoutMetrics,
        progress: Float,
        timeSeconds: Float,
        durationSeconds: Int,
        format: VideoFormat,
        palette: CharacterPalette
    ) {
        val barRect = RectF(42f, m.barTop, m.designW - 42f, m.barTop + 7f)
        val trackPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.argb(72, 255, 255, 255)
        }
        canvas.drawRoundRect(barRect, 3.5f, 3.5f, trackPaint)

        val fillRight = barRect.left + (barRect.width() * progress)
        val fillPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = palette.accent.toInt()
        }
        canvas.drawRoundRect(
            RectF(barRect.left, barRect.top, fillRight.coerceAtLeast(barRect.left + 6f), barRect.bottom),
            3.5f,
            3.5f,
            fillPaint
        )

        val footerPaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.argb(190, 210, 224, 248)
            textSize = 13f
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
            letterSpacing = 0.08f
            textAlign = Paint.Align.CENTER
        }
        canvas.drawText(
            "TREND FACTORY  •  ${format.ratioLabel}  •  ${timeSeconds.toInt().coerceAtMost(durationSeconds)}s / ${durationSeconds}s",
            m.designW / 2f,
            m.footerBaseline,
            footerPaint
        )
    }

    private fun drawWrappedText(
        canvas: Canvas,
        text: String,
        centerX: Float,
        topY: Float,
        maxWidth: Int,
        textSize: Float,
        color: Int,
        bold: Boolean,
        shadow: Boolean,
        maxLines: Int
    ) {
        if (text.isBlank() || maxWidth <= 0) return
        val tp = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
            this.color = color
            this.textSize = textSize
            typeface = Typeface.create(Typeface.DEFAULT, if (bold) Typeface.BOLD else Typeface.NORMAL)
            if (shadow) {
                setShadowLayer(8f, 0f, 3f, Color.argb(170, 0, 0, 0))
            }
        }
        val layout = StaticLayout.Builder.obtain(text, 0, text.length, tp, maxWidth)
            .setAlignment(Layout.Alignment.ALIGN_CENTER)
            .setLineSpacing(2f, 1.15f)
            .setMaxLines(maxLines)
            .setEllipsize(android.text.TextUtils.TruncateAt.END)
            .build()

        canvas.save()
        canvas.translate(centerX - maxWidth / 2f, topY)
        layout.draw(canvas)
        canvas.restore()
    }

    private fun lighten(color: Int, fraction: Float): Int {
        val r = (Color.red(color) + (255 - Color.red(color)) * fraction).toInt().coerceIn(0, 255)
        val g = (Color.green(color) + (255 - Color.green(color)) * fraction).toInt().coerceIn(0, 255)
        val b = (Color.blue(color) + (255 - Color.blue(color)) * fraction).toInt().coerceIn(0, 255)
        return Color.rgb(r, g, b)
    }

    private fun darken(color: Int, fraction: Float): Int {
        val r = (Color.red(color) * (1f - fraction)).toInt().coerceIn(0, 255)
        val g = (Color.green(color) * (1f - fraction)).toInt().coerceIn(0, 255)
        val b = (Color.blue(color) * (1f - fraction)).toInt().coerceIn(0, 255)
        return Color.rgb(r, g, b)
    }
}
