package com.example.data

import android.content.Context
import android.content.SharedPreferences
import android.util.Log
import com.example.model.DailyVariationEngine
import com.example.model.VideoCategories
import com.example.model.VideoLanguage
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.withContext
import okhttp3.Call
import okhttp3.Callback
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.Response
import org.json.JSONArray
import org.json.JSONObject
import org.xmlpull.v1.XmlPullParser
import org.xmlpull.v1.XmlPullParserFactory
import java.io.IOException
import java.io.StringReader
import java.util.concurrent.TimeUnit
import kotlin.coroutines.resume
import kotlin.coroutines.resumeWithException

private const val TAG = "DailyTrendsRepository"

data class DailyTrendTopic(
    val title: String,
    val source: String,
    val category: String,
    val isLive: Boolean
)

class DailyTrendsRepository(
    private val client: OkHttpClient = OkHttpClient.Builder()
        .connectTimeout(12, TimeUnit.SECONDS)
        .readTimeout(15, TimeUnit.SECONDS)
        .build()
) {

    private val prefsName = "trend_factory_daily_trends"
    private val keyDate = "trends_date_key"
    private val keyLang = "trends_lang_key"
    private val keyItems = "trends_items_json"
    private val keyUsedTopics = "used_topics_json"
    private val maxUsedHistory = 40

    private fun prefs(context: Context): SharedPreferences =
        context.applicationContext.getSharedPreferences(prefsName, Context.MODE_PRIVATE)

    fun loadCachedTrends(context: Context, language: VideoLanguage): List<DailyTrendTopic> {
        val sp = prefs(context)
        val cachedDate = sp.getString(keyDate, null)
        val cachedLang = sp.getString(keyLang, null)
        if (cachedDate != DailyVariationEngine.todayDateKey() || cachedLang != language.name) {
            return emptyList()
        }
        val raw = sp.getString(keyItems, null) ?: return emptyList()
        return parseCachedJson(raw)
    }

    suspend fun getTodayTrends(
        context: Context,
        language: VideoLanguage,
        forceRefresh: Boolean = false
    ): List<DailyTrendTopic> = withContext(Dispatchers.IO) {
        val today = DailyVariationEngine.todayDateKey()
        if (!forceRefresh) {
            val cached = loadCachedTrends(context, language)
            if (cached.isNotEmpty()) return@withContext cached
        }

        val live = runCatching { fetchGoogleNewsRss(language) }
            .onFailure { err -> Log.w(TAG, "Live daily trends fetch failed; using curated fallback", err) }
            .getOrNull()
            .orEmpty()

        if (live.isNotEmpty()) {
            saveCachedTrends(context, today, language, live)
            return@withContext live
        }

        // Fallback: return existing cache even if from yesterday, or day-rotated curated ideas
        val staleRaw = prefs(context).getString(keyItems, null)
        val stale = if (!staleRaw.isNullOrBlank()) parseCachedJson(staleRaw) else emptyList()
        if (stale.isNotEmpty()) return@withContext stale

        buildDailyCuratedFallback()
    }

    /**
     * Picks the next unused daily topic (prefers today's live trends first, then rotates
     * across unused curated ideas so scheduled videos never repeat the same topic).
     */
    suspend fun pickFreshUnusedTopic(
        context: Context,
        language: VideoLanguage,
        fixedCategory: String?,
        rotationIndex: Int
    ): DailyTrendTopic = withContext(Dispatchers.IO) {
        val usedSet = loadUsedTopics(context).map { it.lowercase() }.toSet()

        if (fixedCategory.isNullOrBlank()) {
            val todayTrends = getTodayTrends(context, language, forceRefresh = false)
            val freshLive = todayTrends.firstOrNull { it.isLive && it.title.lowercase() !in usedSet }
            if (freshLive != null) {
                markTopicUsed(context, freshLive.title)
                return@withContext freshLive
            }
        }

        val pool = if (!fixedCategory.isNullOrBlank()) {
            val cat = VideoCategories.find { it.name == fixedCategory } ?: VideoCategories.first()
            cat.ideas.map { DailyTrendTopic(it, "Daily Idea", cat.name, isLive = false) }
        } else {
            VideoCategories.flatMap { cat ->
                cat.ideas.map { DailyTrendTopic(it, "Daily Idea", cat.name, isLive = false) }
            }
        }

        val unused = pool.filter { it.title.lowercase() !in usedSet }
        val chosen = if (unused.isNotEmpty()) {
            unused[rotationIndex % unused.size]
        } else {
            pool[rotationIndex % pool.size]
        }
        markTopicUsed(context, chosen.title)
        chosen
    }

    fun markTopicUsed(context: Context, topic: String) {
        val clean = topic.trim()
        if (clean.isEmpty()) return
        val current = loadUsedTopics(context).filterNot { it.equals(clean, ignoreCase = true) }
        val updated = (listOf(clean) + current).take(maxUsedHistory)
        val arr = JSONArray().apply { updated.forEach { put(it) } }
        prefs(context).edit().putString(keyUsedTopics, arr.toString()).apply()
    }

    private fun loadUsedTopics(context: Context): List<String> {
        val raw = prefs(context).getString(keyUsedTopics, null) ?: return emptyList()
        return runCatching {
            val arr = JSONArray(raw)
            (0 until arr.length()).mapNotNull { arr.optString(it).takeIf { s -> s.isNotBlank() } }
        }.getOrDefault(emptyList())
    }

    private fun saveCachedTrends(
        context: Context,
        dateKey: String,
        language: VideoLanguage,
        items: List<DailyTrendTopic>
    ) {
        val arr = JSONArray().apply {
            items.forEach { item ->
                put(
                    JSONObject().apply {
                        put("title", item.title)
                        put("source", item.source)
                        put("category", item.category)
                        put("isLive", item.isLive)
                    }
                )
            }
        }
        prefs(context).edit()
            .putString(keyDate, dateKey)
            .putString(keyLang, language.name)
            .putString(keyItems, arr.toString())
            .apply()
    }

    private fun parseCachedJson(raw: String): List<DailyTrendTopic> = runCatching {
        val arr = JSONArray(raw)
        (0 until arr.length()).mapNotNull { idx ->
            val obj = arr.optJSONObject(idx) ?: return@mapNotNull null
            val title = obj.optString("title").trim()
            if (title.isEmpty()) return@mapNotNull null
            DailyTrendTopic(
                title = title,
                source = obj.optString("source", "Daily Trend"),
                category = obj.optString("category", "Trending News"),
                isLive = obj.optBoolean("isLive", false)
            )
        }
    }.getOrDefault(emptyList())

    private fun buildDailyCuratedFallback(): List<DailyTrendTopic> {
        val recipe = DailyVariationEngine.recipeFor()
        val startIdx = recipe.slotSeed % VideoCategories.size
        return (0 until 8).map { offset ->
            val cat = VideoCategories[(startIdx + offset * 2) % VideoCategories.size]
            val idea = cat.ideas[(offset + recipe.paletteIndex) % cat.ideas.size]
            DailyTrendTopic(
                title = idea,
                source = "Daily Pick",
                category = cat.name,
                isLive = false
            )
        }
    }

    private suspend fun fetchGoogleNewsRss(language: VideoLanguage): List<DailyTrendTopic> {
        val rssUrl = when (language) {
            VideoLanguage.SINHALA -> "https://news.google.com/rss?hl=en-LK&gl=LK&ceid=LK:en"
            VideoLanguage.MIXED -> "https://news.google.com/rss?hl=en-LK&gl=LK&ceid=LK:en"
            VideoLanguage.ENGLISH -> "https://news.google.com/rss?hl=en-US&gl=US&ceid=US:en"
        }
        val request = Request.Builder()
            .url(rssUrl)
            .header("User-Agent", "Mozilla/5.0 TrendFactory/1.0")
            .get()
            .build()

        val xml = executeCancellable(request)
        if (xml.isBlank()) return emptyList()
        return parseRssItems(xml).take(12)
    }

    private suspend fun executeCancellable(request: Request): String =
        suspendCancellableCoroutine { cont ->
            val call = client.newCall(request)
            cont.invokeOnCancellation { call.cancel() }
            call.enqueue(object : Callback {
                override fun onFailure(call: Call, e: IOException) {
                    if (cont.isActive) cont.resumeWithException(e)
                }

                override fun onResponse(call: Call, response: Response) {
                    response.use { res ->
                        if (!res.isSuccessful) {
                            if (cont.isActive) cont.resume("")
                            return
                        }
                        val body = runCatching { res.body?.string().orEmpty() }.getOrDefault("")
                        if (cont.isActive) cont.resume(body)
                    }
                }
            })
        }

    private fun parseRssItems(xml: String): List<DailyTrendTopic> {
        val results = mutableListOf<DailyTrendTopic>()
        runCatching {
            val factory = XmlPullParserFactory.newInstance()
            val parser = factory.newPullParser()
            parser.setInput(StringReader(xml))

            var inItem = false
            var currentTag = ""
            var title = ""
            var source = "Google News"

            var eventType = parser.eventType
            while (eventType != XmlPullParser.END_DOCUMENT && results.size < 16) {
                when (eventType) {
                    XmlPullParser.START_TAG -> {
                        val name = parser.name
                        if (name.equals("item", ignoreCase = true)) {
                            inItem = true
                            title = ""
                            source = "Google News"
                        } else if (inItem) {
                            currentTag = name
                        }
                    }

                    XmlPullParser.TEXT -> {
                        if (inItem) {
                            val text = parser.text?.trim().orEmpty()
                            if (text.isNotEmpty()) {
                                when {
                                    currentTag.equals("title", ignoreCase = true) -> title += text
                                    currentTag.equals("source", ignoreCase = true) -> source = text
                                }
                            }
                        }
                    }

                    XmlPullParser.END_TAG -> {
                        if (parser.name.equals("item", ignoreCase = true) && inItem) {
                            inItem = false
                            val cleanedTitle = title.substringBeforeLast(" - ").trim()
                                .ifBlank { title.trim() }
                            if (cleanedTitle.length in 10..120) {
                                results.add(
                                    DailyTrendTopic(
                                        title = cleanedTitle,
                                        source = source.ifBlank { "Google News" },
                                        category = guessCategoryForHeadline(cleanedTitle),
                                        isLive = true
                                    )
                                )
                            }
                        }
                        currentTag = ""
                    }
                }
                eventType = parser.next()
            }
        }.onFailure { err ->
            Log.w(TAG, "Error parsing RSS feed", err)
        }
        return results.distinctBy { it.title.lowercase() }
    }

    private fun guessCategoryForHeadline(headline: String): String {
        val h = headline.lowercase()
        return when {
            listOf("ai", "tech", "phone", "app", "robot", "google", "apple", "chip").any { it in h } -> "Technology"
            listOf("match", "cup", "cricket", "football", "goal", "win", "coach", "olympic").any { it in h } -> "Sports"
            listOf("space", "nasa", "planet", "brain", "study", "discover", "science").any { it in h } -> "Science"
            listOf("food", "recipe", "restaurant", "coffee", "chef").any { it in h } -> "Food"
            listOf("travel", "flight", "beach", "hotel", "tourism").any { it in h } -> "Travel"
            listOf("animal", "dog", "cat", "whale", "wildlife").any { it in h } -> "Animals"
            listOf("mystery", "ancient", "unsolved", "hidden").any { it in h } -> "Mysteries"
            else -> "Trending News"
        }
    }
}
