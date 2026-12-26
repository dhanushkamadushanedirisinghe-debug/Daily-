package com.example.custom

import com.example.model.AnimationStyle
import com.example.model.BackdropTheme
import com.example.model.StoryboardScene
import com.example.model.VideoFormat
import com.example.model.VoiceoverProfile

enum class ParsedScriptFormat(val label: String) {
    PLAIN_TEXT("Script Text"),
    JAVASCRIPT("JavaScript (.js)"),
    JSON("JSON"),
    SRT("SRT Subtitles")
}

data class ParsedCustomScript(
    val format: ParsedScriptFormat,
    val title: String?,
    val category: String?,
    val scenes: List<StoryboardScene>,
    val nouns: List<String> = emptyList()
)

object CustomScriptParser {

    val SAMPLE_JS_TEMPLATE: String = """
// Custom Trend Factory Video Script (.js)
export default {
  title: "3 Amazing Daily Life Habits",
  category: "Motivation",
  scenes: [
    {
      narration: "Start your morning with ten quiet minutes before touching your phone.",
      visual: "Warm sunrise glow with energetic host greeting",
      emotion: "happy"
    },
    {
      narration: "Write down just one main goal that makes today feel like a win.",
      visual: "Spotlight focus as host highlights key point",
      emotion: "excited"
    },
    {
      narration: "Celebrate small progress every night and stay consistent.",
      visual: "Upbeat finale with glowing stage backdrop",
      emotion: "happy"
    }
  ]
};
""".trimIndent()

    /**
     * Safely parses plain text, SRT subtitles, JSON, or JavaScript data literals
     * (without executing any code or WebView JS).
     */
    fun parse(
        rawInput: String,
        durationSeconds: Int,
        style: AnimationStyle,
        defaultSpeaker: VoiceoverProfile
    ): ParsedCustomScript {
        val trimmed = rawInput.trim()
        if (trimmed.isEmpty()) {
            return ParsedCustomScript(
                format = ParsedScriptFormat.PLAIN_TEXT,
                title = null,
                category = null,
                scenes = emptyList()
            )
        }

        // 1. SRT subtitles check
        if (trimmed.contains("-->") && SRT_TIMESTAMP_REGEX.containsMatchIn(trimmed)) {
            val lines = parseSrtLines(trimmed)
            return ParsedCustomScript(
                format = ParsedScriptFormat.SRT,
                title = null,
                category = null,
                scenes = buildTimedScenes(lines, durationSeconds, style, defaultSpeaker)
            )
        }

        // 2. JavaScript or JSON literal check
        val looksLikeJs = trimmed.startsWith("export ") ||
            trimmed.startsWith("const ") ||
            trimmed.startsWith("let ") ||
            trimmed.startsWith("var ") ||
            trimmed.contains("module.exports") ||
            trimmed.startsWith("//") ||
            trimmed.startsWith("/*")
        val jsonCandidate = extractJsonPayload(trimmed)
        if (jsonCandidate != null) {
            val parsed = runCatching {
                parseJsonPayload(
                    jsonStr = jsonCandidate,
                    detectedFormat = if (looksLikeJs) ParsedScriptFormat.JAVASCRIPT else ParsedScriptFormat.JSON,
                    durationSeconds = durationSeconds,
                    style = style,
                    defaultSpeaker = defaultSpeaker
                )
            }.getOrNull()
            if (parsed != null && parsed.scenes.isNotEmpty()) {
                return parsed
            }
        }

        // 3. Fallback: plain text narration lines
        val plainLines = trimmed
            .replace(Regex("(?m)^\\s*//.*$"), "")
            .split(Regex("\\r?\\n+"))
            .map { it.trim().removeSurrounding("\"").removeSurrounding("'").trimEnd(',') }
            .filter { it.isNotBlank() && it !in setOf("[", "]", "{", "}", "};", "];") }

        return ParsedCustomScript(
            format = if (looksLikeJs) ParsedScriptFormat.JAVASCRIPT else ParsedScriptFormat.PLAIN_TEXT,
            title = null,
            category = null,
            scenes = buildTimedScenes(
                rawEntries = plainLines.map { Triple(it, defaultVisualFor(style), "happy") },
                durationSeconds = durationSeconds,
                style = style,
                defaultSpeaker = defaultSpeaker
            )
        )
    }

    /**
     * Serializes the current video storyboard into a clean, re-importable JavaScript (.js) file.
     */
    fun exportAsJavaScript(
        title: String,
        category: String,
        durationSeconds: Int,
        style: AnimationStyle,
        backdrop: BackdropTheme,
        format: VideoFormat,
        scenes: List<StoryboardScene>,
        nouns: List<String> = emptyList()
    ): String {
        val safeTitle = title.ifBlank { "Custom Video" }
        return buildString {
            appendLine("// Exported from Trend Factory Custom Video Studio")
            appendLine("export default {")
            appendLine("  \"title\": ${jsonString(safeTitle)},")
            appendLine("  \"category\": ${jsonString(category)},")
            appendLine("  \"durationSeconds\": $durationSeconds,")
            appendLine("  \"style\": ${jsonString(style.name)},")
            appendLine("  \"backdrop\": ${jsonString(backdrop.name)},")
            appendLine("  \"format\": ${jsonString(format.name)},")
            if (nouns.isNotEmpty()) {
                appendLine("  \"nouns\": [${nouns.joinToString(", ") { jsonString(it) }}],")
            }
            append("  \"scenes\": [")
            if (scenes.isNotEmpty()) {
                appendLine()
                scenes.forEachIndexed { idx, scene ->
                    appendLine("    {")
                    appendLine("      \"sceneNumber\": ${scene.sceneNumber},")
                    appendLine("      \"narration\": ${jsonString(scene.narration)},")
                    appendLine("      \"visual\": ${jsonString(scene.visualDirection)},")
                    appendLine("      \"emotion\": ${jsonString(scene.emotion)},")
                    appendLine("      \"speaker\": ${jsonString(scene.speaker.name)},")
                    appendLine("      \"startSeconds\": ${scene.startSeconds},")
                    appendLine("      \"endSeconds\": ${scene.endSeconds}")
                    append("    }")
                    if (idx < scenes.lastIndex) append(",")
                    appendLine()
                }
                append("  ")
            }
            appendLine("]")
            appendLine("};")
        }
    }

    private fun parseJsonPayload(
        jsonStr: String,
        detectedFormat: ParsedScriptFormat,
        durationSeconds: Int,
        style: AnimationStyle,
        defaultSpeaker: VoiceoverProfile
    ): ParsedCustomScript? {
        val value = SimpleJsonParser(jsonStr).parseValue()
        return when (value) {
            is Map<*, *> -> {
                val title = (value["title"] as? String)?.takeIf { it.isNotBlank() }
                val category = (value["category"] as? String)?.takeIf { it.isNotBlank() }
                val rawNouns = (value["nouns"] ?: value["elements"] ?: value["keywords"]) as? List<*>
                val nouns = rawNouns
                    ?.mapNotNull { (it as? String)?.trim()?.takeIf { s -> s.isNotEmpty() } }
                    ?.let { com.example.model.VideoNouns.merge(emptyList(), it) }
                    ?: emptyList()
                val arr = (value["scenes"] ?: value["lines"]) as? List<*> ?: return null
                val entries = extractSceneEntries(arr, style)
                ParsedCustomScript(
                    format = detectedFormat,
                    title = title,
                    category = category,
                    scenes = buildTimedScenes(entries, durationSeconds, style, defaultSpeaker),
                    nouns = nouns
                )
            }
            is List<*> -> {
                val entries = extractSceneEntries(value, style)
                ParsedCustomScript(
                    format = detectedFormat,
                    title = null,
                    category = null,
                    scenes = buildTimedScenes(entries, durationSeconds, style, defaultSpeaker)
                )
            }
            else -> null
        }
    }

    private fun extractSceneEntries(
        arr: List<*>,
        style: AnimationStyle
    ): List<Triple<String, String, String>> {
        val list = mutableListOf<Triple<String, String, String>>()
        for (item in arr) {
            when (item) {
                is String -> {
                    val text = item.trim()
                    if (text.isNotEmpty()) {
                        list.add(Triple(text, defaultVisualFor(style), "happy"))
                    }
                }
                is Map<*, *> -> {
                    val narration = listOf("narration", "text", "line")
                        .firstNotNullOfOrNull { key -> (item[key] as? String)?.trim()?.takeIf { it.isNotEmpty() } }
                    if (narration != null) {
                        val visual = listOf("visual", "visualDirection")
                            .firstNotNullOfOrNull { key -> (item[key] as? String)?.trim()?.takeIf { it.isNotEmpty() } }
                            ?: defaultVisualFor(style)
                        val emotion = (item["emotion"] as? String)?.trim()?.takeIf { it.isNotEmpty() } ?: "happy"
                        list.add(Triple(narration, visual, emotion))
                    }
                }
            }
        }
        return list
    }

    /**
     * Strips JS comments outside quoted strings and locates the outermost object/array literal.
     */
    private fun extractJsonPayload(raw: String): String? {
        val cleaned = stripCommentsOutsideStrings(raw)
        val firstObj = cleaned.indexOf('{')
        val firstArr = cleaned.indexOf('[')
        val startIdx = when {
            firstObj >= 0 && firstArr >= 0 -> minOf(firstObj, firstArr)
            firstObj >= 0 -> firstObj
            firstArr >= 0 -> firstArr
            else -> return null
        }
        val opener = cleaned[startIdx]
        val closer = if (opener == '{') '}' else ']'
        val endIdx = cleaned.lastIndexOf(closer)
        if (endIdx <= startIdx) return null
        return cleaned.substring(startIdx, endIdx + 1)
    }

    private fun stripCommentsOutsideStrings(input: String): String {
        val out = StringBuilder(input.length)
        var i = 0
        var quote: Char? = null
        while (i < input.length) {
            val c = input[i]
            if (quote != null) {
                out.append(c)
                if (c == '\\' && i + 1 < input.length) {
                    out.append(input[i + 1])
                    i += 2
                    continue
                }
                if (c == quote) {
                    quote = null
                }
                i++
                continue
            }
            if (c == '"' || c == '\'') {
                quote = c
                out.append(c)
                i++
            } else if (c == '/' && i + 1 < input.length && input[i + 1] == '/') {
                i += 2
                while (i < input.length && input[i] != '\n') i++
            } else if (c == '/' && i + 1 < input.length && input[i + 1] == '*') {
                i += 2
                while (i + 1 < input.length && !(input[i] == '*' && input[i + 1] == '/')) i++
                i += 2
            } else {
                out.append(c)
                i++
            }
        }
        return out.toString()
    }

    /**
     * Minimal recursive-descent parser supporting standard JSON plus JS-literal ergonomics:
     * unquoted identifier keys, single-quoted strings, and trailing commas.
     * Never executes code.
     */
    private class SimpleJsonParser(private val src: String) {
        private var pos = 0

        fun parseValue(): Any? {
            skipWhitespace()
            if (pos >= src.length) error("Unexpected end of input")
            return when (src[pos]) {
                '{' -> parseObject()
                '[' -> parseArray()
                '"', '\'' -> parseString(src[pos])
                't' -> expectLiteral("true", true)
                'f' -> expectLiteral("false", false)
                'n' -> expectLiteral("null", null)
                else -> parseNumber()
            }
        }

        private fun parseObject(): Map<String, Any?> {
            expect('{')
            val map = linkedMapOf<String, Any?>()
            skipWhitespace()
            if (peek() == '}') {
                pos++
                return map
            }
            while (pos < src.length) {
                skipWhitespace()
                if (peek() == '}') {
                    pos++
                    return map
                }
                val key = when (peek()) {
                    '"', '\'' -> parseString(src[pos])
                    else -> parseIdentifier()
                }
                skipWhitespace()
                expect(':')
                val value = parseValue()
                map[key] = value
                skipWhitespace()
                when (peek()) {
                    ',' -> pos++
                    '}' -> {
                        pos++
                        return map
                    }
                    else -> error("Expected ',' or '}' at index $pos")
                }
            }
            error("Unterminated object")
        }

        private fun parseArray(): List<Any?> {
            expect('[')
            val list = mutableListOf<Any?>()
            skipWhitespace()
            if (peek() == ']') {
                pos++
                return list
            }
            while (pos < src.length) {
                skipWhitespace()
                if (peek() == ']') {
                    pos++
                    return list
                }
                list.add(parseValue())
                skipWhitespace()
                when (peek()) {
                    ',' -> pos++
                    ']' -> {
                        pos++
                        return list
                    }
                    else -> error("Expected ',' or ']' at index $pos")
                }
            }
            error("Unterminated array")
        }

        private fun parseString(quote: Char): String {
            expect(quote)
            val sb = StringBuilder()
            while (pos < src.length) {
                val c = src[pos++]
                if (c == quote) return sb.toString()
                if (c == '\\' && pos < src.length) {
                    val esc = src[pos++]
                    when (esc) {
                        '"', '\'', '\\', '/' -> sb.append(esc)
                        'b' -> sb.append('\b')
                        'f' -> sb.append('\u000C')
                        'n' -> sb.append('\n')
                        'r' -> sb.append('\r')
                        't' -> sb.append('\t')
                        'u' -> {
                            if (pos + 4 <= src.length) {
                                val hex = src.substring(pos, pos + 4)
                                val code = hex.toIntOrNull(16)
                                if (code != null) {
                                    sb.append(code.toChar())
                                    pos += 4
                                } else {
                                    sb.append("\\u")
                                }
                            } else {
                                sb.append("\\u")
                            }
                        }
                        else -> sb.append(esc)
                    }
                } else {
                    sb.append(c)
                }
            }
            error("Unterminated string")
        }

        private fun parseIdentifier(): String {
            val start = pos
            while (pos < src.length) {
                val c = src[pos]
                if (c.isLetterOrDigit() || c == '_' || c == '$') pos++ else break
            }
            if (pos == start) error("Expected key at index $pos")
            return src.substring(start, pos)
        }

        private fun parseNumber(): Number {
            val start = pos
            if (peek() == '-') pos++
            while (pos < src.length && (src[pos].isDigit() || src[pos] in ".eE+-")) {
                if ((src[pos] == '+' || src[pos] == '-') && pos > start && src[pos - 1] != 'e' && src[pos - 1] != 'E') {
                    break
                }
                pos++
            }
            val token = src.substring(start, pos)
            return token.toLongOrNull() ?: token.toDoubleOrNull() ?: error("Invalid number '$token' at $start")
        }

        private fun expectLiteral(literal: String, value: Any?): Any? {
            if (!src.startsWith(literal, pos)) error("Expected '$literal' at index $pos")
            pos += literal.length
            return value
        }

        private fun expect(ch: Char) {
            if (pos >= src.length || src[pos] != ch) error("Expected '$ch' at index $pos")
            pos++
        }

        private fun peek(): Char? = if (pos < src.length) src[pos] else null

        private fun skipWhitespace() {
            while (pos < src.length && src[pos].isWhitespace()) pos++
        }
    }

    private fun jsonString(value: String): String {
        val sb = StringBuilder(value.length + 2)
        sb.append('"')
        for (c in value) {
            when (c) {
                '"' -> sb.append("\\\"")
                '\\' -> sb.append("\\\\")
                '\b' -> sb.append("\\b")
                '\u000C' -> sb.append("\\f")
                '\n' -> sb.append("\\n")
                '\r' -> sb.append("\\r")
                '\t' -> sb.append("\\t")
                else -> {
                    if (c.code < 0x20) {
                        sb.append("\\u").append(c.code.toString(16).padStart(4, '0'))
                    } else {
                        sb.append(c)
                    }
                }
            }
        }
        sb.append('"')
        return sb.toString()
    }

    private fun parseSrtLines(raw: String): List<Triple<String, String, String>> {
        return raw.split(Regex("\\r?\\n\\r?\\n+"))
            .mapNotNull { block ->
                val cleaned = block.lines()
                    .map { it.trim() }
                    .filter { it.isNotEmpty() && !it.all(Char::isDigit) && !it.contains("-->") }
                    .joinToString(" ")
                    .trim()
                if (cleaned.isNotEmpty()) Triple(cleaned, "Subtitle-synced scene", "happy") else null
            }
    }

    private fun buildTimedScenes(
        rawEntries: List<Triple<String, String, String>>,
        durationSeconds: Int,
        style: AnimationStyle,
        defaultSpeaker: VoiceoverProfile
    ): List<StoryboardScene> {
        if (rawEntries.isEmpty()) return emptyList()
        val safeDuration = durationSeconds.coerceAtLeast(rawEntries.size)
        val seg = safeDuration.toFloat() / rawEntries.size.toFloat()
        return rawEntries.mapIndexed { idx, (narration, visual, emotion) ->
            val start = (idx * seg).toInt()
            val end = if (idx == rawEntries.lastIndex) safeDuration else ((idx + 1) * seg).toInt().coerceAtLeast(start + 1)
            StoryboardScene(
                sceneNumber = idx + 1,
                narration = narration,
                visualDirection = visual.ifBlank { defaultVisualFor(style) },
                emotion = emotion,
                startSeconds = start,
                endSeconds = end,
                speaker = defaultSpeaker
            )
        }
    }

    private fun defaultVisualFor(style: AnimationStyle): String =
        "Expressive ${style.label} host reacting to narration"

    private val SRT_TIMESTAMP_REGEX = Regex("\\d{2}:\\d{2}:\\d{2}[,.]\\d{3}\\s*-->\\s*\\d{2}:\\d{2}:\\d{2}[,.]\\d{3}")
}
