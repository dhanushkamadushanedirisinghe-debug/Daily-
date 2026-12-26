package com.example.model

import java.util.Locale

/**
 * Helper utilities for user-defined video nouns / visual elements that shape
 * both animated canvas visuals and AI-generated scripts.
 */
object VideoNouns {
    const val MAX_NOUNS = 12
    const val MAX_NOUN_LENGTH = 28

    fun parseEntries(raw: String): List<String> {
        if (raw.isBlank()) return emptyList()
        return raw.split(Regex("[,;\\n\\r]+"))
            .map { token ->
                token.trim()
                    .replace(Regex("\\s+"), " ")
                    .take(MAX_NOUN_LENGTH)
                    .trim()
            }
            .filter { it.isNotEmpty() }
    }

    fun merge(existing: List<String>, incoming: List<String>): List<String> {
        val result = mutableListOf<String>()
        val seen = mutableSetOf<String>()
        (existing + incoming).forEach { raw ->
            val clean = raw.trim().replace(Regex("\\s+"), " ").take(MAX_NOUN_LENGTH).trim()
            if (clean.isEmpty()) return@forEach
            val key = clean.lowercase(Locale.ROOT)
            if (seen.add(key) && result.size < MAX_NOUNS) {
                result.add(clean)
            }
        }
        return result
    }

    fun remove(existing: List<String>, target: String): List<String> {
        val key = target.trim().lowercase(Locale.ROOT)
        return existing.filterNot { it.trim().lowercase(Locale.ROOT) == key }
    }

    fun serialize(nouns: List<String>): String =
        merge(emptyList(), nouns).joinToString(separator = "\n")

    fun deserialize(raw: String?): List<String> {
        if (raw.isNullOrBlank()) return emptyList()
        return merge(emptyList(), raw.split('\n'))
    }

    fun suggestionsForCategory(category: String): List<String> {
        return when (category.lowercase(Locale.US).trim()) {
            "trending news" -> listOf("Breaking", "Globe", "Live Mic", "Headline", "Camera", "City")
            "dance trend" -> listOf("Music", "Neon Lights", "Beat", "Stage", "Party", "Rhythm")
            "comedy", "funny moments" -> listOf("Laugh", "Confetti", "Cat", "Coffee", "Surprise", "Joke")
            "love story", "relationship" -> listOf("Hearts", "Rain", "Sunset", "Rose", "Coffee", "Letter")
            "motivation" -> listOf("Sunrise", "Goal", "Trophy", "Mountain", "Focus", "Crown")
            "food" -> listOf("Coffee", "Cake", "Spice", "Kitchen", "Street Food", "Tea")
            "travel" -> listOf("Beach", "Mountain", "Airplane", "Island", "Compass", "Sunset")
            "sports" -> listOf("Cricket", "Football", "Trophy", "Stadium", "Speed", "Champion")
            "technology" -> listOf("AI Robot", "Phone", "Laptop", "Chip", "Future", "Cyber")
            "science" -> listOf("Space", "Planet", "Atom", "Rocket", "Brain", "Lightning")
            "animals" -> listOf("Cat", "Dog", "Bird", "Forest", "Ocean", "Lion")
            "amazing facts" -> listOf("Star", "Globe", "Brain", "Diamond", "Clock", "Discovery")
            "mysteries" -> listOf("Moon", "Secret", "Shadow", "Ancient", "Key", "Forest")
            "everyday life" -> listOf("Morning", "Coffee", "Rain", "City", "Friends", "Music")
            else -> listOf("Star", "Music", "Coffee", "Rocket", "Hearts", "City")
        }
    }

    private val STOP_WORDS = setOf(
        "the", "and", "for", "with", "how", "why", "what", "when", "where", "who",
        "this", "that", "these", "those", "from", "into", "onto", "your", "about",
        "you", "are", "was", "were", "will", "can", "could", "would", "should",
        "has", "have", "had", "not", "but", "all", "one", "two", "three", "best",
        "top", "new", "day", "daily", "video", "short", "shorts", "tips", "ways",
        "story", "facts", "make", "just", "very", "more", "most", "some", "here",
        "there", "over", "under", "after", "before", "really", "actually", "never",
        "ever", "every", "thing", "things", "like", "know", "need", "want"
    )

    /**
     * Automatically derives 4–5 relevant video nouns from the active topic and category.
     * Works for both English and Sinhala topics and rotates suggestions cleanly using [seed].
     */
    fun autoGenerate(
        category: String,
        topic: String,
        maxCount: Int = 5,
        seed: Int = 0
    ): List<String> {
        val targetCount = maxCount.coerceIn(1, MAX_NOUNS)
        val extracted = topic
            .split(Regex("[\\s,;:!?()\\[\\]{}\"'/\\\\|—–\\-_.]+"))
            .map { it.trim() }
            .filter { token ->
                if (token.length < 3) return@filter false
                if (token.all { it.isDigit() }) return@filter false
                val lower = token.lowercase(Locale.US)
                lower !in STOP_WORDS
            }
            .map { token ->
                // Capitalize clean ASCII words; leave Sinhala/Unicode words untouched
                if (token.first().code < 128) {
                    token.replaceFirstChar { ch -> ch.titlecase(Locale.US) }
                } else {
                    token
                }
            }
            .take(3)

        val categoryPool = suggestionsForCategory(category)
        val rotatedPool = if (categoryPool.isNotEmpty()) {
            val offset = ((seed % categoryPool.size) + categoryPool.size) % categoryPool.size
            categoryPool.drop(offset) + categoryPool.take(offset)
        } else {
            emptyList()
        }

        return merge(emptyList(), extracted + rotatedPool).take(targetCount)
    }
}
