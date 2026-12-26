package com.example.custom

import android.content.Context
import android.media.MediaCodec
import android.media.MediaCodecInfo
import android.media.MediaExtractor
import android.media.MediaFormat
import android.media.MediaMetadataRetriever
import android.media.MediaMuxer
import android.net.Uri
import android.provider.OpenableColumns
import android.util.Log
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.withContext
import java.io.File
import java.nio.ByteBuffer
import kotlin.coroutines.coroutineContext

private const val TAG = "AudioTrackMuxer"

data class CustomVoiceoverInfo(
    val cachedFile: File,
    val displayName: String,
    val durationMs: Long
)

data class MuxResult(
    val outputFile: File,
    val audioMuxed: Boolean,
    val note: String? = null
)

object AudioTrackMuxer {

    private const val AAC_MIME = MediaFormat.MIMETYPE_AUDIO_AAC
    private const val TARGET_SAMPLE_RATE = 44100
    private const val TARGET_CHANNELS = 2
    private const val TARGET_BITRATE = 128_000
    private const val TIMEOUT_US = 10_000L

    fun copyAndInspectAudio(context: Context, uri: Uri): CustomVoiceoverInfo {
        val resolver = context.contentResolver
        val displayName = queryDisplayName(context, uri) ?: "custom_voiceover.audio"
        val dir = File(context.cacheDir, "custom_voice").apply { mkdirs() }
        // Clean older cached voice files so cache stays tidy
        dir.listFiles()?.forEach { old -> runCatching { old.delete() } }

        val safeExt = displayName.substringAfterLast('.', "audio").take(8).filter { it.isLetterOrDigit() }.ifEmpty { "audio" }
        val target = File(dir, "voice_${System.currentTimeMillis()}.$safeExt")
        try {
            val copied = resolver.openInputStream(uri)?.use { input ->
                target.outputStream().use { output -> input.copyTo(output) }
            } ?: throw IllegalStateException("Could not read selected audio file.")
            check(copied > 0L) { "Selected audio file is empty." }
        } catch (e: Exception) {
            runCatching { target.delete() }
            throw e
        }

        val durationMs = runCatching {
            val retriever = MediaMetadataRetriever()
            try {
                retriever.setDataSource(target.absolutePath)
                retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_DURATION)?.toLongOrNull() ?: 0L
            } finally {
                runCatching { retriever.release() }
            }
        }.getOrDefault(0L)

        return CustomVoiceoverInfo(
            cachedFile = target,
            displayName = displayName,
            durationMs = durationMs
        )
    }

    private fun queryDisplayName(context: Context, uri: Uri): String? {
        return runCatching {
            context.contentResolver.query(uri, arrayOf(OpenableColumns.DISPLAY_NAME), null, null, null)
                ?.use { cursor ->
                    if (cursor.moveToFirst()) cursor.getString(0) else null
                }
        }.getOrNull()
    }

    /**
     * Combines the exported H.264 MP4 video track with the user's custom audio file.
     * Uses lossless direct copy for AAC/M4A tracks, and falls back to MediaCodec AAC transcoding
     * for MP3/WAV/OGG files. Never crashes the export if an unsupported audio file is attached.
     */
    suspend fun muxAudioIntoVideo(
        context: Context,
        videoFile: File,
        audioFile: File,
        maxDurationSeconds: Int
    ): MuxResult = withContext(Dispatchers.Default) {
        if (!audioFile.exists() || audioFile.length() == 0L) {
            return@withContext MuxResult(videoFile, audioMuxed = false, note = "Custom audio file missing.")
        }
        val maxDurationUs = maxDurationSeconds.coerceAtLeast(1) * 1_000_000L
        val outDir = File(context.cacheDir, "exports").apply { mkdirs() }
        // Clean older muxed files so cache stays tidy
        outDir.listFiles { f -> f.name.startsWith("muxed_") && f.name.endsWith(".mp4") }
            ?.forEach { old -> runCatching { old.delete() } }
        val muxedFile = File(outDir, "muxed_${System.currentTimeMillis()}.mp4")

        val fastResult = runCatching {
            muxDirectIfAac(videoFile, audioFile, muxedFile, maxDurationUs)
        }.getOrNull()

        if (fastResult == true && muxedFile.exists() && muxedFile.length() > 0L) {
            return@withContext MuxResult(muxedFile, audioMuxed = true)
        }
        runCatching { muxedFile.delete() }

        // Transcode MP3 / WAV / OGG / etc. to AAC first, then mux cleanly
        val tempAac = File(outDir, "voice_aac_${System.currentTimeMillis()}.m4a")
        return@withContext try {
            transcodeToAacM4a(audioFile, tempAac, maxDurationUs)
            val ok = muxDirectIfAac(videoFile, tempAac, muxedFile, maxDurationUs)
            if (ok && muxedFile.exists() && muxedFile.length() > 0L) {
                MuxResult(muxedFile, audioMuxed = true)
            } else {
                runCatching { muxedFile.delete() }
                MuxResult(videoFile, audioMuxed = false, note = "Could not attach custom audio track.")
            }
        } catch (e: Exception) {
            Log.w(TAG, "Custom audio transcoding failed; keeping video-only MP4", e)
            runCatching { muxedFile.delete() }
            MuxResult(
                videoFile,
                audioMuxed = false,
                note = "Audio format unsupported for MP4 muxing; saved video without audio."
            )
        } finally {
            runCatching { tempAac.delete() }
        }
    }

    private suspend fun muxDirectIfAac(
        videoFile: File,
        audioFile: File,
        outFile: File,
        maxDurationUs: Long
    ): Boolean {
        val vExtractor = MediaExtractor()
        val aExtractor = MediaExtractor()
        var muxer: MediaMuxer? = null
        var started = false
        var succeeded = false
        return try {
            vExtractor.setDataSource(videoFile.absolutePath)
            val vTrack = findTrack(vExtractor, "video/") ?: return false
            vExtractor.selectTrack(vTrack)
            val vFormat = vExtractor.getTrackFormat(vTrack)

            aExtractor.setDataSource(audioFile.absolutePath)
            val aTrack = findTrack(aExtractor, "audio/") ?: return false
            val aFormat = aExtractor.getTrackFormat(aTrack)
            val aMime = aFormat.getString(MediaFormat.KEY_MIME) ?: return false
            if (aMime != AAC_MIME) return false
            aExtractor.selectTrack(aTrack)

            muxer = MediaMuxer(outFile.absolutePath, MediaMuxer.OutputFormat.MUXER_OUTPUT_MPEG_4)
            val outVideoTrack = muxer.addTrack(vFormat)
            val outAudioTrack = muxer.addTrack(aFormat)
            muxer.start()
            started = true

            val vMaxIn = if (vFormat.containsKey(MediaFormat.KEY_MAX_INPUT_SIZE)) {
                vFormat.getInteger(MediaFormat.KEY_MAX_INPUT_SIZE)
            } else 0
            val aMaxIn = if (aFormat.containsKey(MediaFormat.KEY_MAX_INPUT_SIZE)) {
                aFormat.getInteger(MediaFormat.KEY_MAX_INPUT_SIZE)
            } else 0
            val bufferSize = maxOf(512 * 1024, vMaxIn, aMaxIn)
            val buffer = ByteBuffer.allocate(bufferSize)
            val info = MediaCodec.BufferInfo()

            // Copy video samples with monotonic timestamps
            var lastVideoPts = -1L
            var videoWritten = false
            while (true) {
                coroutineContext.ensureActive()
                val size = vExtractor.readSampleData(buffer, 0)
                if (size < 0) break
                val rawPts = vExtractor.sampleTime.coerceAtLeast(0L)
                val safePts = if (rawPts > lastVideoPts) rawPts else lastVideoPts + 1L
                lastVideoPts = safePts
                info.offset = 0
                info.size = size
                info.presentationTimeUs = safePts
                info.flags = vExtractor.sampleFlags
                muxer.writeSampleData(outVideoTrack, buffer, info)
                videoWritten = true
                if (!vExtractor.advance()) break
            }

            // Copy audio samples bounded to video duration
            var lastAudioPts = -1L
            var audioWritten = false
            while (true) {
                coroutineContext.ensureActive()
                val pts = aExtractor.sampleTime
                if (pts < 0 || pts > maxDurationUs) break
                val size = aExtractor.readSampleData(buffer, 0)
                if (size < 0) break
                val safePts = if (pts > lastAudioPts) pts else lastAudioPts + 1L
                lastAudioPts = safePts
                info.offset = 0
                info.size = size
                info.presentationTimeUs = safePts
                info.flags = aExtractor.sampleFlags
                muxer.writeSampleData(outAudioTrack, buffer, info)
                audioWritten = true
                if (!aExtractor.advance()) break
            }
            succeeded = videoWritten && audioWritten
            succeeded
        } finally {
            runCatching { vExtractor.release() }
            runCatching { aExtractor.release() }
            if (started) {
                runCatching { muxer?.stop() }.onFailure { succeeded = false }
            }
            runCatching { muxer?.release() }
            if (!succeeded) {
                runCatching { outFile.delete() }
            }
        }
    }

    private suspend fun transcodeToAacM4a(
        inputAudio: File,
        outM4a: File,
        maxDurationUs: Long
    ) {
        val extractor = MediaExtractor()
        var decoder: MediaCodec? = null
        var encoder: MediaCodec? = null
        var muxer: MediaMuxer? = null
        var muxerStarted = false
        var outTrack = -1

        try {
            extractor.setDataSource(inputAudio.absolutePath)
            val audioTrack = findTrack(extractor, "audio/")
                ?: throw IllegalStateException("No audio track found in selected file.")
            val inFormat = extractor.getTrackFormat(audioTrack)
            val inMime = inFormat.getString(MediaFormat.KEY_MIME)
                ?: throw IllegalStateException("Audio MIME type missing.")
            val inSampleRate = if (inFormat.containsKey(MediaFormat.KEY_SAMPLE_RATE)) {
                inFormat.getInteger(MediaFormat.KEY_SAMPLE_RATE)
            } else TARGET_SAMPLE_RATE
            val inChannels = if (inFormat.containsKey(MediaFormat.KEY_CHANNEL_COUNT)) {
                inFormat.getInteger(MediaFormat.KEY_CHANNEL_COUNT).coerceIn(1, 2)
            } else TARGET_CHANNELS

            extractor.selectTrack(audioTrack)
            decoder = MediaCodec.createDecoderByType(inMime)
            decoder.configure(inFormat, null, null, 0)
            decoder.start()

            val encFormat = MediaFormat.createAudioFormat(AAC_MIME, inSampleRate, inChannels).apply {
                setInteger(MediaFormat.KEY_AAC_PROFILE, MediaCodecInfo.CodecProfileLevel.AACObjectLC)
                setInteger(MediaFormat.KEY_BIT_RATE, TARGET_BITRATE)
                setInteger(MediaFormat.KEY_MAX_INPUT_SIZE, 16 * 1024)
            }
            encoder = MediaCodec.createEncoderByType(AAC_MIME)
            encoder.configure(encFormat, null, null, MediaCodec.CONFIGURE_FLAG_ENCODE)
            encoder.start()

            muxer = MediaMuxer(outM4a.absolutePath, MediaMuxer.OutputFormat.MUXER_OUTPUT_MPEG_4)

            val decInfo = MediaCodec.BufferInfo()
            val encInfo = MediaCodec.BufferInfo()
            var extractorExhausted = false
            var decoderInputEos = false
            var decoderOutputEos = false
            var encoderInputEos = false
            var encoderOutputEos = false
            var pendingPcm: ByteArray? = null
            var pendingOffset = 0
            var pendingPtsUs = 0L
            var pendingEosAfterChunk = false
            var lastEncPts = -1L
            var safetySteps = 0

            while (!encoderOutputEos && safetySteps < 400_000) {
                coroutineContext.ensureActive()
                safetySteps++

                // 1. Feed compressed samples into decoder (always send explicit EOS when exhausted)
                if (!decoderInputEos) {
                    val inIdx = decoder.dequeueInputBuffer(TIMEOUT_US)
                    if (inIdx >= 0) {
                        val inBuf = decoder.getInputBuffer(inIdx)
                        if (extractorExhausted || inBuf == null) {
                            decoder.queueInputBuffer(inIdx, 0, 0, 0L, MediaCodec.BUFFER_FLAG_END_OF_STREAM)
                            decoderInputEos = true
                        } else {
                            val pts = extractor.sampleTime
                            val size = extractor.readSampleData(inBuf, 0)
                            if (size < 0 || pts > maxDurationUs) {
                                decoder.queueInputBuffer(inIdx, 0, 0, 0L, MediaCodec.BUFFER_FLAG_END_OF_STREAM)
                                decoderInputEos = true
                            } else {
                                decoder.queueInputBuffer(inIdx, 0, size, pts.coerceAtLeast(0L), 0)
                                if (!extractor.advance()) {
                                    extractorExhausted = true
                                }
                            }
                        }
                    }
                }

                // 2. Pull decoded PCM only when no pending PCM chunk is waiting for encoder space
                if (pendingPcm == null && !decoderOutputEos) {
                    val decIdx = decoder.dequeueOutputBuffer(decInfo, TIMEOUT_US)
                    if (decIdx >= 0) {
                        val isEos = (decInfo.flags and MediaCodec.BUFFER_FLAG_END_OF_STREAM) != 0
                        val pcmBuf = decoder.getOutputBuffer(decIdx)
                        if (pcmBuf != null && decInfo.size > 0) {
                            val chunk = ByteArray(decInfo.size)
                            pcmBuf.position(decInfo.offset)
                            pcmBuf.limit(decInfo.offset + decInfo.size)
                            pcmBuf.get(chunk)
                            pendingPcm = chunk
                            pendingOffset = 0
                            pendingPtsUs = decInfo.presentationTimeUs.coerceAtLeast(0L)
                            pendingEosAfterChunk = isEos
                        } else if (isEos) {
                            pendingEosAfterChunk = true
                        }
                        decoder.releaseOutputBuffer(decIdx, false)
                        if (isEos) decoderOutputEos = true
                    }
                }

                // 3. Feed pending PCM bytes (chunked safely to encoder buffer size) or EOS into encoder
                if (!encoderInputEos) {
                    val chunk = pendingPcm
                    if (chunk != null) {
                        val encInIdx = encoder.dequeueInputBuffer(TIMEOUT_US)
                        if (encInIdx >= 0) {
                            val encInBuf = encoder.getInputBuffer(encInIdx)
                            if (encInBuf != null) {
                                encInBuf.clear()
                                val remainingChunk = chunk.size - pendingOffset
                                val toCopy = minOf(remainingChunk, encInBuf.remaining())
                                encInBuf.put(chunk, pendingOffset, toCopy)
                                val chunkDone = (pendingOffset + toCopy) >= chunk.size
                                val flags = if (chunkDone && pendingEosAfterChunk) {
                                    MediaCodec.BUFFER_FLAG_END_OF_STREAM
                                } else {
                                    0
                                }
                                encoder.queueInputBuffer(encInIdx, 0, toCopy, pendingPtsUs, flags)
                                // Advance timestamp roughly for multi-chunk PCM splits (16-bit PCM estimate)
                                if (!chunkDone) {
                                    val bytesPerSec = (inSampleRate * inChannels * 2).coerceAtLeast(1)
                                    pendingPtsUs += (toCopy.toLong() * 1_000_000L) / bytesPerSec
                                    pendingOffset += toCopy
                                } else {
                                    pendingPcm = null
                                    pendingOffset = 0
                                    if (pendingEosAfterChunk) {
                                        encoderInputEos = true
                                    }
                                }
                            } else {
                                encoder.queueInputBuffer(encInIdx, 0, 0, pendingPtsUs, 0)
                            }
                        }
                    } else if (decoderOutputEos && pendingEosAfterChunk) {
                        val encInIdx = encoder.dequeueInputBuffer(TIMEOUT_US)
                        if (encInIdx >= 0) {
                            encoder.queueInputBuffer(encInIdx, 0, 0, pendingPtsUs, MediaCodec.BUFFER_FLAG_END_OF_STREAM)
                            encoderInputEos = true
                        }
                    }
                }

                // 4. Drain encoded AAC packets to M4A muxer
                val encIdx = encoder.dequeueOutputBuffer(encInfo, TIMEOUT_US)
                when {
                    encIdx == MediaCodec.INFO_OUTPUT_FORMAT_CHANGED -> {
                        if (!muxerStarted) {
                            outTrack = muxer.addTrack(encoder.outputFormat)
                            muxer.start()
                            muxerStarted = true
                        }
                    }
                    encIdx >= 0 -> {
                        val encOut = encoder.getOutputBuffer(encIdx)
                        if (encOut != null && (encInfo.flags and MediaCodec.BUFFER_FLAG_CODEC_CONFIG) == 0 && encInfo.size > 0 && muxerStarted) {
                            val safePts = if (encInfo.presentationTimeUs > lastEncPts) encInfo.presentationTimeUs else lastEncPts + 1L
                            lastEncPts = safePts
                            encInfo.presentationTimeUs = safePts
                            encOut.position(encInfo.offset)
                            encOut.limit(encInfo.offset + encInfo.size)
                            muxer.writeSampleData(outTrack, encOut, encInfo)
                        }
                        encoder.releaseOutputBuffer(encIdx, false)
                        if ((encInfo.flags and MediaCodec.BUFFER_FLAG_END_OF_STREAM) != 0) {
                            encoderOutputEos = true
                        }
                    }
                }
            }
            check(muxerStarted) { "AAC encoder did not produce output track." }
        } finally {
            runCatching { decoder?.stop() }
            runCatching { decoder?.release() }
            runCatching { encoder?.stop() }
            runCatching { encoder?.release() }
            runCatching { extractor.release() }
            if (muxerStarted) runCatching { muxer?.stop() }
            runCatching { muxer?.release() }
        }
    }

    private fun findTrack(extractor: MediaExtractor, mimePrefix: String): Int? {
        for (i in 0 until extractor.trackCount) {
            val mime = extractor.getTrackFormat(i).getString(MediaFormat.KEY_MIME) ?: continue
            if (mime.startsWith(mimePrefix)) return i
        }
        return null
    }
}
