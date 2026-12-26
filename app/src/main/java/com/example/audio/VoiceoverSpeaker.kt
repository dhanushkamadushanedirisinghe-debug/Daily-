package com.example.audio

import android.content.Context
import android.os.Bundle
import android.speech.tts.TextToSpeech
import android.speech.tts.UtteranceProgressListener
import android.speech.tts.Voice
import com.example.model.VideoLanguage
import com.example.model.VoiceoverProfile
import java.util.Locale
import java.util.concurrent.atomic.AtomicLong

class VoiceoverSpeaker(
    context: Context,
    private val onStateChanged: (isSpeaking: Boolean, profile: VoiceoverProfile?, sceneNumber: Int?, status: String?) -> Unit
) {
    private val appContext = context.applicationContext
    private var tts: TextToSpeech? = null
    @Volatile private var isInitialized = false
    @Volatile private var pendingSpeak: (() -> Unit)? = null
    @Volatile private var activeLangNote: String? = null
    private val activeSessionId = AtomicLong(0L)

    private fun ensureInitialized(onReady: () -> Unit) {
        if (isInitialized && tts != null) {
            onReady()
            return
        }
        pendingSpeak = onReady
        if (tts != null) return

        onStateChanged(false, null, null, "Starting voiceover engine…")
        tts = TextToSpeech(appContext) { status ->
            if (status == TextToSpeech.SUCCESS) {
                isInitialized = true
                tts?.setOnUtteranceProgressListener(object : UtteranceProgressListener() {
                    override fun onStart(utteranceId: String?) {
                        if (!isCurrentSession(utteranceId)) return
                        val (profile, sceneNum) = parseUtteranceId(utteranceId)
                        val label = profile?.label ?: "Voiceover"
                        val detail = activeLangNote
                            ?: if (sceneNum != null) "Speaking Scene $sceneNum ($label)" else "Playing $label voiceover…"
                        onStateChanged(true, profile, sceneNum, detail)
                    }

                    override fun onDone(utteranceId: String?) {
                        if (!isCurrentSession(utteranceId)) return
                        if (utteranceId?.endsWith("_LAST") == true || utteranceId?.contains("_SINGLE_") == true) {
                            activeLangNote = null
                            onStateChanged(false, null, null, "Voiceover finished")
                        }
                    }

                    override fun onStop(utteranceId: String?, interrupted: Boolean) {
                        if (!isCurrentSession(utteranceId)) return
                        activeLangNote = null
                        onStateChanged(false, null, null, null)
                    }

                    @Deprecated("Deprecated in Java")
                    override fun onError(utteranceId: String?) {
                        if (!isCurrentSession(utteranceId)) return
                        activeLangNote = null
                        onStateChanged(false, null, null, "Voiceover playback failed on this device.")
                    }

                    override fun onError(utteranceId: String?, errorCode: Int) {
                        if (!isCurrentSession(utteranceId)) return
                        activeLangNote = null
                        onStateChanged(false, null, null, "Voiceover playback error ($errorCode).")
                    }
                })
                val action = pendingSpeak
                pendingSpeak = null
                action?.invoke()
            } else {
                isInitialized = false
                pendingSpeak = null
                onStateChanged(false, null, null, "Text-to-Speech is unavailable on this device.")
            }
        }
    }

    fun speakScene(
        text: String,
        sceneNumber: Int,
        profile: VoiceoverProfile,
        language: VideoLanguage
    ) {
        val clean = text.trim()
        if (clean.isEmpty()) {
            onStateChanged(false, null, null, "Nothing to speak yet.")
            return
        }
        val sessionId = activeSessionId.incrementAndGet()
        ensureInitialized {
            if (activeSessionId.get() != sessionId) return@ensureInitialized
            val engine = tts ?: return@ensureInitialized
            engine.stop()
            val langNote = configureVoice(engine, profile, language)
            activeLangNote = langNote
            val id = "S${sessionId}_VO_${profile.name}_SINGLE_$sceneNumber"
            val result = engine.speak(clean, TextToSpeech.QUEUE_FLUSH, Bundle(), id)
            if (result == TextToSpeech.ERROR) {
                activeLangNote = null
                onStateChanged(false, null, null, "Voiceover could not start on this device.")
            } else if (langNote != null) {
                onStateChanged(true, profile, sceneNumber, langNote)
            }
        }
    }

    fun speakLines(
        lines: List<Pair<Int, String>>,
        profile: VoiceoverProfile,
        language: VideoLanguage
    ) {
        val nonEmpty = lines.mapNotNull { (num, text) ->
            val trimmed = text.trim()
            if (trimmed.isNotEmpty()) num to trimmed else null
        }
        if (nonEmpty.isEmpty()) {
            onStateChanged(false, null, null, "Add script text first to play voiceover.")
            return
        }
        val sessionId = activeSessionId.incrementAndGet()
        ensureInitialized {
            if (activeSessionId.get() != sessionId) return@ensureInitialized
            val engine = tts ?: return@ensureInitialized
            engine.stop()
            val langNote = configureVoice(engine, profile, language)
            activeLangNote = langNote
            var anyStarted = false
            nonEmpty.forEachIndexed { idx, (sceneNum, narration) ->
                val queueMode = if (idx == 0) TextToSpeech.QUEUE_FLUSH else TextToSpeech.QUEUE_ADD
                val suffix = if (idx == nonEmpty.lastIndex) "_LAST" else ""
                val id = "S${sessionId}_VO_${profile.name}_SCENE_${sceneNum}$suffix"
                val result = engine.speak(narration, queueMode, Bundle(), id)
                if (result == TextToSpeech.SUCCESS) {
                    anyStarted = true
                }
            }
            if (!anyStarted) {
                activeLangNote = null
                onStateChanged(false, null, null, "Voiceover could not start on this device.")
            } else if (langNote != null) {
                onStateChanged(true, profile, nonEmpty.first().first, langNote)
            }
        }
    }

    fun stop() {
        activeSessionId.incrementAndGet()
        pendingSpeak = null
        activeLangNote = null
        tts?.stop()
        onStateChanged(false, null, null, null)
    }

    fun release() {
        activeSessionId.incrementAndGet()
        pendingSpeak = null
        activeLangNote = null
        runCatching {
            tts?.stop()
            tts?.shutdown()
        }
        tts = null
        isInitialized = false
    }

    private fun configureVoice(
        engine: TextToSpeech,
        profile: VoiceoverProfile,
        language: VideoLanguage
    ): String? {
        val preferredLocale = when (language) {
            VideoLanguage.ENGLISH -> Locale.US
            VideoLanguage.SINHALA, VideoLanguage.MIXED -> Locale.forLanguageTag("si-LK")
        }

        var note: String? = null
        val availability = engine.isLanguageAvailable(preferredLocale)
        val activeLocale = if (
            availability == TextToSpeech.LANG_AVAILABLE ||
            availability == TextToSpeech.LANG_COUNTRY_AVAILABLE ||
            availability == TextToSpeech.LANG_COUNTRY_VAR_AVAILABLE
        ) {
            engine.language = preferredLocale
            preferredLocale
        } else {
            engine.language = Locale.US
            if (language != VideoLanguage.ENGLISH) {
                note = "Sinhala TTS pack not installed — playing with device English voice."
            }
            Locale.US
        }

        // Try selecting a matching gender-styled voice on device if available
        val candidateVoice = pickBestVoice(engine, activeLocale, profile)
        if (candidateVoice != null) {
            runCatching { engine.voice = candidateVoice }
        }

        // Tune pitch & pace distinctly for Friendly Boy vs Friendly Girl
        when (profile) {
            VoiceoverProfile.FRIENDLY_BOY -> {
                engine.setPitch(if (candidateVoice != null && isLikelyMaleVoice(candidateVoice)) 0.96f else 0.80f)
                engine.setSpeechRate(1.02f)
            }
            VoiceoverProfile.FRIENDLY_GIRL -> {
                engine.setPitch(if (candidateVoice != null && isLikelyFemaleVoice(candidateVoice)) 1.04f else 1.24f)
                engine.setSpeechRate(1.00f)
            }
        }
        return note
    }

    private fun pickBestVoice(
        engine: TextToSpeech,
        locale: Locale,
        profile: VoiceoverProfile
    ): Voice? {
        val voices = runCatching { engine.voices }.getOrNull() ?: return null
        val matchingLang = voices.filter {
            it.locale.language.equals(locale.language, ignoreCase = true) && !it.isNetworkConnectionRequired
        }.ifEmpty {
            voices.filter { it.locale.language.equals(locale.language, ignoreCase = true) }
        }
        if (matchingLang.isEmpty()) return null

        return when (profile) {
            VoiceoverProfile.FRIENDLY_BOY -> matchingLang.firstOrNull(::isLikelyMaleVoice)
                ?: matchingLang.firstOrNull()
            VoiceoverProfile.FRIENDLY_GIRL -> matchingLang.firstOrNull(::isLikelyFemaleVoice)
                ?: matchingLang.lastOrNull()
        }
    }

    private fun isLikelyMaleVoice(voice: Voice): Boolean {
        val n = voice.name.lowercase(Locale.ROOT)
        return listOf("male", "-m-", "iom", "iol", "tpd", "boy", "man", "guy").any { it in n } &&
            "female" !in n
    }

    private fun isLikelyFemaleVoice(voice: Voice): Boolean {
        val n = voice.name.lowercase(Locale.ROOT)
        return listOf("female", "-f-", "iob", "iog", "sfg", "tpc", "tpf", "girl", "woman").any { it in n }
    }

    private fun isCurrentSession(utteranceId: String?): Boolean {
        if (utteranceId.isNullOrBlank()) return false
        val sessionId = Regex("^S(\\d+)_").find(utteranceId)?.groupValues?.getOrNull(1)?.toLongOrNull()
            ?: return false
        return sessionId == activeSessionId.get()
    }

    private fun parseUtteranceId(id: String?): Pair<VoiceoverProfile?, Int?> {
        if (id.isNullOrBlank()) return null to null
        val profile = when {
            id.contains("FRIENDLY_BOY") -> VoiceoverProfile.FRIENDLY_BOY
            id.contains("FRIENDLY_GIRL") -> VoiceoverProfile.FRIENDLY_GIRL
            else -> null
        }
        val sceneNum = Regex("(\\d+)(?:_LAST)?$").find(id)?.groupValues?.getOrNull(1)?.toIntOrNull()
        return profile to sceneNum
    }
}
