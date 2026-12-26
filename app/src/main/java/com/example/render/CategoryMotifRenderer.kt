package com.example.render

import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.Path
import android.graphics.RectF
import com.example.model.CategoryMotif
import com.example.model.CharacterPalette
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.sin

object CategoryMotifRenderer {

    fun drawMotif(
        canvas: Canvas,
        designW: Float,
        designH: Float,
        floorY: Float,
        timeSeconds: Float,
        motif: CategoryMotif,
        palette: CharacterPalette
    ) {
        val lead = palette.leadColor.toInt()
        val coHost = palette.coHostColor.toInt()
        val accent = palette.accent.toInt()

        when (motif) {
            CategoryMotif.BROADCAST_RADAR -> drawBroadcastRadar(canvas, designW, designH, timeSeconds, accent, lead)
            CategoryMotif.MUSIC_EQ -> drawMusicEqualizer(canvas, designW, floorY, timeSeconds, lead, coHost, accent)
            CategoryMotif.FUN_SHAPES -> drawFunShapes(canvas, designW, designH, timeSeconds, lead, coHost, accent)
            CategoryMotif.HEARTS -> drawFloatingHearts(canvas, designW, designH, timeSeconds, coHost, lead)
            CategoryMotif.RISING_CHEVRONS -> drawRisingChevrons(canvas, designW, designH, timeSeconds, lead, accent)
            CategoryMotif.STEAM_RIBBONS -> drawSteamRibbons(canvas, designW, floorY, timeSeconds, lead, coHost)
            CategoryMotif.CLOUDS_COMPASS -> drawCloudsAndCompass(canvas, designW, designH, timeSeconds, lead, accent)
            CategoryMotif.KINETIC_ARCS -> drawKineticArcs(canvas, designW, designH, timeSeconds, accent, lead)
            CategoryMotif.CIRCUIT_NODES -> drawCircuitNodes(canvas, designW, designH, timeSeconds, accent, lead)
            CategoryMotif.ATOM_ORBITS -> drawAtomOrbits(canvas, designW, designH, timeSeconds, accent, lead, coHost)
            CategoryMotif.PAW_LEAVES -> drawNatureLeaves(canvas, designW, designH, timeSeconds, lead, accent)
            CategoryMotif.SPARK_STARS -> drawSparkStars(canvas, designW, designH, timeSeconds, lead, coHost, accent)
            CategoryMotif.MYSTIC_MIST -> drawMysticMoon(canvas, designW, designH, timeSeconds, accent, coHost)
            CategoryMotif.SUNBEAMS -> drawSunbeams(canvas, designW, designH, timeSeconds, lead)
        }
    }

    private fun withAlpha(color: Int, alpha: Int): Int =
        Color.argb(alpha.coerceIn(0, 255), Color.red(color), Color.green(color), Color.blue(color))

    private fun drawBroadcastRadar(
        canvas: Canvas,
        w: Float,
        h: Float,
        t: Float,
        accent: Int,
        lead: Int
    ) {
        val cx = w * 0.5f
        val cy = h * 0.34f
        val paint = Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.STROKE; strokeWidth = 3f }
        for (i in 0 until 4) {
            val phase = (t * 0.48f + i * 0.25f) % 1f
            val r = 40f + phase * (minOf(w, h) * 0.56f)
            paint.color = withAlpha(if (i % 2 == 0) accent else lead, ((1f - phase) * 95f).toInt())
            canvas.drawCircle(cx, cy, r, paint)
        }
        val dot = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = withAlpha(lead, 150) }
        for (i in 0..3) {
            val angle = t * 0.8f + i * 1.57f
            canvas.drawCircle(cx + cos(angle) * 110f, cy + sin(angle) * 110f, 5f, dot)
        }
    }

    private fun drawMusicEqualizer(
        canvas: Canvas,
        w: Float,
        floorY: Float,
        t: Float,
        lead: Int,
        coHost: Int,
        accent: Int
    ) {
        val count = 14
        val barW = w / (count * 1.9f)
        val gap = (w - barW * count) / (count + 1)
        val paint = Paint(Paint.ANTI_ALIAS_FLAG)
        for (i in 0 until count) {
            val amp = (abs(sin(t * 3.1f + i * 0.72f)) * 0.72f + 0.16f) * 155f
            val x = gap + i * (barW + gap)
            val col = when (i % 3) {
                0 -> lead
                1 -> coHost
                else -> accent
            }
            paint.color = withAlpha(col, 62)
            canvas.drawRoundRect(RectF(x, floorY - amp - 18f, x + barW, floorY - 10f), 8f, 8f, paint)
        }
        // Floating musical eighth notes
        val notePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { strokeWidth = 3.2f }
        for (i in 0 until 5) {
            val nx = w * (0.12f + i * 0.19f) + sin(t + i) * 12f
            val ny = floorY - 130f - ((t * 34f + i * 75f) % 240f)
            notePaint.color = withAlpha(if (i % 2 == 0) lead else coHost, 115)
            notePaint.style = Paint.Style.FILL
            canvas.drawOval(RectF(nx - 8f, ny - 5f, nx + 8f, ny + 6f), notePaint)
            notePaint.style = Paint.Style.STROKE
            canvas.drawLine(nx + 7f, ny, nx + 7f, ny - 28f, notePaint)
            canvas.drawLine(nx + 7f, ny - 28f, nx + 20f, ny - 22f, notePaint)
        }
    }

    private fun drawFunShapes(
        canvas: Canvas,
        w: Float,
        h: Float,
        t: Float,
        lead: Int,
        coHost: Int,
        accent: Int
    ) {
        val paint = Paint(Paint.ANTI_ALIAS_FLAG)
        val colors = listOf(lead, coHost, accent)
        for (i in 0 until 14) {
            val x = ((i * 113 + 38) % w.toInt()).toFloat() + sin(t * 0.9f + i) * 14f
            val y = ((t * (18f + (i % 3) * 8f) + i * 87f) % (h * 0.92f))
            val col = colors[i % colors.size]
            paint.color = withAlpha(col, 85)
            canvas.save()
            canvas.translate(x, y)
            canvas.rotate(t * 38f * (if (i % 2 == 0) 1f else -1f) + i * 25f)
            when (i % 3) {
                0 -> {
                    paint.style = Paint.Style.FILL
                    val p = Path().apply {
                        moveTo(0f, -11f); lineTo(10f, 0f); lineTo(0f, 11f); lineTo(-10f, 0f); close()
                    }
                    canvas.drawPath(p, paint)
                }
                1 -> {
                    paint.style = Paint.Style.STROKE
                    paint.strokeWidth = 3f
                    canvas.drawArc(RectF(-10f, -10f, 10f, 10f), 0f, 220f, false, paint)
                }
                else -> {
                    paint.style = Paint.Style.FILL
                    canvas.drawCircle(0f, 0f, 6.5f, paint)
                }
            }
            canvas.restore()
        }
    }

    private fun drawFloatingHearts(
        canvas: Canvas,
        w: Float,
        h: Float,
        t: Float,
        coHost: Int,
        lead: Int
    ) {
        val paint = Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.FILL }
        for (i in 0 until 11) {
            val hx = ((i * 131 + 42) % w.toInt()).toFloat() + sin(t * 0.8f + i * 1.3f) * 16f
            val hy = h - ((t * (24f + (i % 4) * 7f) + i * 105f) % (h + 80f)) + 30f
            val s = 0.7f + (i % 4) * 0.28f
            paint.color = withAlpha(if (i % 2 == 0) coHost else lead, 68 + (i % 3) * 20)
            canvas.save()
            canvas.translate(hx, hy)
            canvas.scale(s, s)
            val path = Path().apply {
                moveTo(0f, 10f)
                cubicTo(-18f, -2f, -20f, -18f, -8f, -18f)
                cubicTo(-2f, -18f, 0f, -12f, 0f, -10f)
                cubicTo(0f, -12f, 2f, -18f, 8f, -18f)
                cubicTo(20f, -18f, 18f, -2f, 0f, 10f)
                close()
            }
            canvas.drawPath(path, paint)
            canvas.restore()
        }
    }

    private fun drawRisingChevrons(
        canvas: Canvas,
        w: Float,
        h: Float,
        t: Float,
        lead: Int,
        accent: Int
    ) {
        val paint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.STROKE
            strokeWidth = 5f
            strokeCap = Paint.Cap.ROUND
            strokeJoin = Paint.Join.ROUND
        }
        val cx = w * 0.5f
        for (i in 0 until 5) {
            val progress = (t * 0.34f + i * 0.2f) % 1f
            val y = h * 0.88f - progress * h * 0.68f
            val span = w * (0.18f + (1f - progress) * 0.18f)
            paint.color = withAlpha(if (i % 2 == 0) lead else accent, ((1f - progress) * 105f).toInt())
            val p = Path().apply {
                moveTo(cx - span, y + 26f)
                lineTo(cx, y)
                lineTo(cx + span, y + 26f)
            }
            canvas.drawPath(p, paint)
        }
    }

    private fun drawSteamRibbons(
        canvas: Canvas,
        w: Float,
        floorY: Float,
        t: Float,
        lead: Int,
        coHost: Int
    ) {
        val paint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.STROKE
            strokeWidth = 9f
            strokeCap = Paint.Cap.ROUND
        }
        for (i in 0 until 5) {
            val baseX = w * (0.16f + i * 0.17f)
            paint.color = withAlpha(if (i % 2 == 0) lead else coHost, 54)
            val path = Path().apply {
                moveTo(baseX, floorY - 20f)
                cubicTo(
                    baseX - 28f + sin(t * 1.4f + i) * 18f, floorY - 110f,
                    baseX + 28f + cos(t * 1.2f + i) * 18f, floorY - 200f,
                    baseX + sin(t * 1.1f + i) * 20f, floorY - 300f
                )
            }
            canvas.drawPath(path, paint)
        }
    }

    private fun drawCloudsAndCompass(
        canvas: Canvas,
        w: Float,
        h: Float,
        t: Float,
        lead: Int,
        accent: Int
    ) {
        val cloudPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = withAlpha(Color.WHITE, 34) }
        for (i in 0 until 4) {
            val cx = ((t * (14f + i * 4f) + i * 180f) % (w + 180f)) - 90f
            val cy = h * (0.18f + i * 0.11f)
            canvas.drawCircle(cx, cy, 26f, cloudPaint)
            canvas.drawCircle(cx + 26f, cy - 10f, 32f, cloudPaint)
            canvas.drawCircle(cx + 56f, cy, 24f, cloudPaint)
        }
        // Subtle rotating compass ring in upper background
        val rcx = w * 0.5f
        val rcy = h * 0.34f
        val ring = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.STROKE
            strokeWidth = 2.5f
            color = withAlpha(accent, 64)
        }
        canvas.drawCircle(rcx, rcy, 88f, ring)
        canvas.save()
        canvas.translate(rcx, rcy)
        canvas.rotate(t * 14f)
        val needle = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = withAlpha(lead, 66) }
        val p = Path().apply {
            moveTo(0f, -72f); lineTo(10f, 0f); lineTo(0f, 72f); lineTo(-10f, 0f); close()
        }
        canvas.drawPath(p, needle)
        canvas.restore()
    }

    private fun drawKineticArcs(
        canvas: Canvas,
        w: Float,
        h: Float,
        t: Float,
        accent: Int,
        lead: Int
    ) {
        val cx = w * 0.5f
        val cy = h * 0.44f
        val paint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.STROKE
            strokeWidth = 6f
            strokeCap = Paint.Cap.ROUND
        }
        for (i in 0 until 3) {
            val r = minOf(w, h) * (0.28f + i * 0.11f)
            paint.color = withAlpha(if (i % 2 == 0) accent else lead, 72)
            val start = (t * (65f - i * 16f) + i * 95f) % 360f
            canvas.drawArc(RectF(cx - r, cy - r, cx + r, cy + r), start, 78f, false, paint)
            canvas.drawArc(RectF(cx - r, cy - r, cx + r, cy + r), start + 180f, 78f, false, paint)
        }
    }

    private fun drawCircuitNodes(
        canvas: Canvas,
        w: Float,
        h: Float,
        t: Float,
        accent: Int,
        lead: Int
    ) {
        val linePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.STROKE
            strokeWidth = 2.4f
            color = withAlpha(accent, 66)
        }
        val dotPaint = Paint(Paint.ANTI_ALIAS_FLAG)
        val pts = listOf(
            0.14f to 0.24f, 0.34f to 0.18f, 0.66f to 0.20f, 0.86f to 0.28f,
            0.12f to 0.52f, 0.30f to 0.42f, 0.72f to 0.44f, 0.88f to 0.56f
        ).map { (fx, fy) -> (w * fx) to (h * fy) }

        val links = listOf(0 to 1, 1 to 2, 2 to 3, 0 to 5, 1 to 5, 2 to 6, 3 to 6, 4 to 5, 6 to 7)
        links.forEach { (a, b) ->
            canvas.drawLine(pts[a].first, pts[a].second, pts[b].first, pts[b].second, linePaint)
        }
        pts.forEachIndexed { idx, (px, py) ->
            val pulse = 0.5f + 0.5f * sin(t * 2.6f + idx * 0.9f)
            dotPaint.color = withAlpha(if (idx % 2 == 0) lead else accent, (85 + pulse * 120).toInt())
            canvas.drawCircle(px, py, 5f + pulse * 3.5f, dotPaint)
        }
    }

    private fun drawAtomOrbits(
        canvas: Canvas,
        w: Float,
        h: Float,
        t: Float,
        accent: Int,
        lead: Int,
        coHost: Int
    ) {
        val cx = w * 0.5f
        val cy = h * 0.38f
        val rx = minOf(w, h) * 0.34f
        val ry = rx * 0.36f
        val orbitPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.STROKE
            strokeWidth = 2.6f
        }
        val dotPaint = Paint(Paint.ANTI_ALIAS_FLAG)
        val angles = listOf(0f, 60f, -60f)
        val colors = listOf(accent, lead, coHost)
        angles.forEachIndexed { i, deg ->
            canvas.save()
            canvas.translate(cx, cy)
            canvas.rotate(deg + t * 8f)
            orbitPaint.color = withAlpha(colors[i], 72)
            canvas.drawOval(RectF(-rx, -ry, rx, ry), orbitPaint)
            val theta = t * (1.8f + i * 0.4f) + i * 2.1f
            val ex = cos(theta) * rx
            val ey = sin(theta) * ry
            dotPaint.color = withAlpha(colors[i], 190)
            canvas.drawCircle(ex, ey, 6.5f, dotPaint)
            canvas.restore()
        }
        dotPaint.color = withAlpha(lead, 90)
        canvas.drawCircle(cx, cy, 12f, dotPaint)
    }

    private fun drawNatureLeaves(
        canvas: Canvas,
        w: Float,
        h: Float,
        t: Float,
        lead: Int,
        accent: Int
    ) {
        val paint = Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.FILL }
        for (i in 0 until 10) {
            val lx = ((i * 127 + 28) % w.toInt()).toFloat() + sin(t * 0.9f + i) * 24f
            val ly = (t * (16f + (i % 3) * 6f) + i * 95f) % (h + 60f) - 30f
            paint.color = withAlpha(if (i % 2 == 0) accent else lead, 64)
            canvas.save()
            canvas.translate(lx, ly)
            canvas.rotate(sin(t + i) * 32f + i * 20f)
            val leaf = Path().apply {
                moveTo(0f, -14f)
                quadTo(13f, -2f, 0f, 14f)
                quadTo(-13f, -2f, 0f, -14f)
                close()
            }
            canvas.drawPath(leaf, paint)
            canvas.restore()
        }
    }

    private fun drawSparkStars(
        canvas: Canvas,
        w: Float,
        h: Float,
        t: Float,
        lead: Int,
        coHost: Int,
        accent: Int
    ) {
        val paint = Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.FILL }
        val colors = listOf(lead, coHost, accent)
        for (i in 0 until 10) {
            val sx = ((i * 139 + 34) % w.toInt()).toFloat()
            val sy = ((i * 179 + 46) % (h * 0.78f).toInt()).toFloat()
            val pulse = 0.55f + 0.45f * sin(t * 2.4f + i * 1.4f)
            val size = (8f + (i % 3) * 5f) * pulse
            paint.color = withAlpha(colors[i % 3], (75 + pulse * 105).toInt())
            val p = Path().apply {
                moveTo(sx, sy - size)
                lineTo(sx + size * 0.28f, sy - size * 0.28f)
                lineTo(sx + size, sy)
                lineTo(sx + size * 0.28f, sy + size * 0.28f)
                lineTo(sx, sy + size)
                lineTo(sx - size * 0.28f, sy + size * 0.28f)
                lineTo(sx - size, sy)
                lineTo(sx - size * 0.28f, sy - size * 0.28f)
                close()
            }
            canvas.drawPath(p, paint)
        }
    }

    private fun drawMysticMoon(
        canvas: Canvas,
        w: Float,
        h: Float,
        t: Float,
        accent: Int,
        coHost: Int
    ) {
        val mx = w * 0.5f
        val my = h * 0.27f + sin(t * 0.55f) * 6f
        val moonPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = withAlpha(coHost, 64) }
        canvas.drawCircle(mx, my, 58f, moonPaint)
        val ring = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.STROKE
            strokeWidth = 2.5f
            color = withAlpha(accent, 66)
        }
        canvas.drawCircle(mx, my, 78f + sin(t * 0.8f) * 6f, ring)
        canvas.drawCircle(mx, my, 108f + cos(t * 0.6f) * 8f, ring)
    }

    private fun drawSunbeams(
        canvas: Canvas,
        w: Float,
        h: Float,
        t: Float,
        lead: Int
    ) {
        val paint = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = withAlpha(lead, 24) }
        for (i in 0 until 4) {
            val offsetX = w * (0.08f + i * 0.24f) + sin(t * 0.4f + i) * 18f
            val beam = Path().apply {
                moveTo(offsetX - 28f, 0f)
                lineTo(offsetX + 28f, 0f)
                lineTo(offsetX + 130f, h)
                lineTo(offsetX + 42f, h)
                close()
            }
            canvas.drawPath(beam, paint)
        }
    }

    /**
     * Renders user-added custom nouns as subtle floating visual element chips
     * in the upper/mid backdrop layer (stays clear of host faces and bottom area).
     */
    fun drawCustomNounChips(
        canvas: Canvas,
        designW: Float,
        designH: Float,
        titleTop: Float,
        floorY: Float,
        timeSeconds: Float,
        nouns: List<String>,
        palette: CharacterPalette
    ) {
        val visible = nouns.map { it.trim() }.filter { it.isNotEmpty() }.take(6)
        if (visible.isEmpty()) return

        val lead = palette.leadColor.toInt()
        val coHost = palette.coHostColor.toInt()
        val accent = palette.accent.toInt()
        val paletteColors = intArrayOf(accent, lead, coHost)

        val textPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.WHITE
            textSize = if (designW >= 900f) 18f else 17f
            typeface = android.graphics.Typeface.create(android.graphics.Typeface.DEFAULT, android.graphics.Typeface.BOLD)
            textAlign = Paint.Align.LEFT
        }
        val bgPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.FILL }
        val strokePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.STROKE
            strokeWidth = 1.8f
        }
        val dotPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.FILL }

        val minY = (titleTop + (designH * 0.14f)).coerceAtLeast(130f)
        val maxY = (floorY - 96f).coerceAtLeast(minY + 40f)
        val spanY = (maxY - minY).coerceAtLeast(40f)
        val padH = 14f
        val chipH = 34f
        val dotR = 4.5f
        val dotGap = 9f

        val maxChipW = designW * 0.42f
        val maxTextW = (maxChipW - (padH * 2f + dotR * 2f + dotGap)).coerceAtLeast(36f)
        val ellipsizePaint = android.text.TextPaint(textPaint)

        visible.forEachIndexed { idx, noun ->
            val onLeft = idx % 2 == 0
            val rowIdx = idx / 2
            val totalRows = ((visible.size + 1) / 2).coerceAtLeast(1)
            val rowFrac = if (totalRows == 1) 0.25f else rowIdx.toFloat() / (totalRows - 1).toFloat()

            val shortLabel = android.text.TextUtils.ellipsize(
                noun,
                ellipsizePaint,
                maxTextW,
                android.text.TextUtils.TruncateAt.END
            ).toString()
            val textW = textPaint.measureText(shortLabel)
            val chipW = (padH + dotR * 2f + dotGap + textW + padH).coerceAtMost(maxChipW)

            val driftX = sin(timeSeconds * (0.9f + idx * 0.13f) + idx * 1.4f) * 8f
            val driftY = cos(timeSeconds * (1.1f + idx * 0.11f) + idx * 0.9f) * 9f

            val baseLeft = if (onLeft) {
                20f + (rowIdx % 2) * 14f
            } else {
                designW - chipW - 20f - (rowIdx % 2) * 14f
            }
            val cx = (baseLeft + driftX).coerceIn(12f, designW - chipW - 12f)
            val cy = (minY + rowFrac * spanY * 0.72f + driftY).coerceIn(minY, maxY)

            val chipColor = paletteColors[idx % paletteColors.size]
            val pulseAlpha = (155 + (sin(timeSeconds * 1.8f + idx) * 28f).toInt()).coerceIn(115, 205)

            bgPaint.color = Color.argb(pulseAlpha, 12, 18, 36)
            strokePaint.color = withAlpha(chipColor, 205)
            dotPaint.color = withAlpha(chipColor, 245)

            val rect = RectF(cx, cy, cx + chipW, cy + chipH)
            canvas.drawRoundRect(rect, chipH / 2f, chipH / 2f, bgPaint)
            canvas.drawRoundRect(rect, chipH / 2f, chipH / 2f, strokePaint)

            val dotX = cx + padH + dotR
            val centerY = cy + chipH / 2f
            canvas.drawCircle(dotX, centerY, dotR, dotPaint)

            val fm = textPaint.fontMetrics
            val baseline = centerY - (fm.ascent + fm.descent) / 2f
            canvas.drawText(shortLabel, dotX + dotR + dotGap, baseline, textPaint)
        }
    }
}
