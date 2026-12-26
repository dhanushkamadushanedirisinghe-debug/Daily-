package com.example.render

import android.content.Context
import android.media.MediaCodec
import android.media.MediaCodecInfo
import android.media.MediaFormat
import android.media.MediaMuxer
import com.example.model.AnimationStyle
import com.example.model.BackdropTheme
import com.example.model.CharacterPalette
import com.example.model.StageLayout
import com.example.model.StoryboardScene
import com.example.model.VideoFormat
import com.example.model.VoiceoverProfile
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.withContext
import java.io.File
import kotlin.coroutines.coroutineContext

object VideoExporter {

    private const val MIME_TYPE = MediaFormat.MIMETYPE_VIDEO_AVC
    private const val FRAME_RATE = 20
    private const val BIT_RATE = 2_000_000
    private const val I_FRAME_INTERVAL = 2
    private const val TIMEOUT_US = 10_000L
    private const val MAX_EOS_RETRIES = 500

    suspend fun exportMp4(
        context: Context,
        title: String,
        category: String,
        durationSeconds: Int,
        style: AnimationStyle,
        palette: CharacterPalette,
        scenes: List<StoryboardScene>,
        activeVoiceover: VoiceoverProfile = VoiceoverProfile.FRIENDLY_BOY,
        videoFormat: VideoFormat = VideoFormat.YT_SHORTS,
        backdropTheme: BackdropTheme = BackdropTheme.COSMIC_GLOW,
        stageLayout: StageLayout = StageLayout.DUAL_HOSTS,
        autoThemeChange: Boolean = true,
        customNouns: List<String> = emptyList(),
        onProgress: (Float) -> Unit
    ): File = withContext(Dispatchers.Default) {
        val exportDir = File(context.cacheDir, "exports").apply { mkdirs() }
        val fileName = "trend-factory-${videoFormat.name.lowercase()}.mp4"
        val outputFile = File(exportDir, fileName)
        if (outputFile.exists()) outputFile.delete()

        val safeDuration = durationSeconds.coerceAtLeast(5)
        val videoWidth = videoFormat.exportWidth
        val videoHeight = videoFormat.exportHeight
        val frameRate = if (safeDuration > 90) 15 else FRAME_RATE
        val frameDurationUs = 1_000_000L / frameRate.toLong()
        val format = MediaFormat.createVideoFormat(MIME_TYPE, videoWidth, videoHeight).apply {
            setInteger(
                MediaFormat.KEY_COLOR_FORMAT,
                MediaCodecInfo.CodecCapabilities.COLOR_FormatSurface
            )
            setInteger(MediaFormat.KEY_BIT_RATE, BIT_RATE)
            setInteger(MediaFormat.KEY_FRAME_RATE, frameRate)
            setInteger(MediaFormat.KEY_I_FRAME_INTERVAL, I_FRAME_INTERVAL)
        }

        val codec = MediaCodec.createEncoderByType(MIME_TYPE)
        var muxer: MediaMuxer? = null
        var inputSurface: android.view.Surface? = null
        var trackIndex = -1
        var muxerStarted = false
        var muxedFrameCount = 0L
        var lastPtsUs = -1L
        var succeeded = false

        try {
            codec.configure(format, null, null, MediaCodec.CONFIGURE_FLAG_ENCODE)
            inputSurface = codec.createInputSurface()
            codec.start()

            muxer = MediaMuxer(
                outputFile.absolutePath,
                MediaMuxer.OutputFormat.MUXER_OUTPUT_MPEG_4
            )

            val bufferInfo = MediaCodec.BufferInfo()
            val totalFrames = safeDuration * frameRate

            suspend fun drainEncoder(endOfStream: Boolean) {
                if (endOfStream) {
                    codec.signalEndOfInputStream()
                }
                var eosRetries = 0
                while (true) {
                    coroutineContext.ensureActive()
                    val status = codec.dequeueOutputBuffer(bufferInfo, TIMEOUT_US)
                    when {
                        status == MediaCodec.INFO_TRY_AGAIN_LATER -> {
                            if (!endOfStream) break
                            eosRetries++
                            if (eosRetries >= MAX_EOS_RETRIES) break
                        }
                        status == MediaCodec.INFO_OUTPUT_FORMAT_CHANGED -> {
                            check(!muxerStarted) { "Muxer format changed twice." }
                            val activeMuxer = checkNotNull(muxer) { "Muxer not initialized." }
                            trackIndex = activeMuxer.addTrack(codec.outputFormat)
                            activeMuxer.start()
                            muxerStarted = true
                        }
                        status >= 0 -> {
                            eosRetries = 0
                            val encodedData = codec.getOutputBuffer(status)
                            if (encodedData != null) {
                                if ((bufferInfo.flags and MediaCodec.BUFFER_FLAG_CODEC_CONFIG) != 0) {
                                    bufferInfo.size = 0
                                }
                                val activeMuxer = muxer
                                if (bufferInfo.size > 0 && muxerStarted && activeMuxer != null) {
                                    encodedData.position(bufferInfo.offset)
                                    encodedData.limit(bufferInfo.offset + bufferInfo.size)
                                    // Enforce exact monotonic timeline timestamps so lockCanvas speed never warps playback duration
                                    val expectedPtsUs = muxedFrameCount * frameDurationUs
                                    val safePtsUs = if (expectedPtsUs > lastPtsUs) expectedPtsUs else lastPtsUs + frameDurationUs
                                    bufferInfo.presentationTimeUs = safePtsUs
                                    lastPtsUs = safePtsUs
                                    activeMuxer.writeSampleData(trackIndex, encodedData, bufferInfo)
                                    muxedFrameCount++
                                }
                            }
                            codec.releaseOutputBuffer(status, false)
                            if ((bufferInfo.flags and MediaCodec.BUFFER_FLAG_END_OF_STREAM) != 0) {
                                break
                            }
                        }
                    }
                }
            }

            val surface = checkNotNull(inputSurface) { "Encoder input surface unavailable." }
            for (frameIndex in 0 until totalFrames) {
                coroutineContext.ensureActive()
                val timeSeconds = frameIndex.toFloat() / frameRate.toFloat()

                val canvas = surface.lockCanvas(null)
                    ?: throw IllegalStateException("Could not lock video encoder surface.")
                try {
                    SceneRenderer.drawScene(
                        canvas = canvas,
                        width = videoWidth,
                        height = videoHeight,
                        timeSeconds = timeSeconds,
                        totalDurationSeconds = safeDuration,
                        title = title,
                        category = category,
                        style = style,
                        palette = palette,
                        scenes = scenes,
                        isPlaying = true,
                        activeVoiceover = activeVoiceover,
                        videoFormat = videoFormat,
                        backdropTheme = backdropTheme,
                        stageLayout = stageLayout,
                        autoThemeChange = autoThemeChange,
                        customNouns = customNouns
                    )
                } finally {
                    surface.unlockCanvasAndPost(canvas)
                }

                drainEncoder(endOfStream = false)

                if (frameIndex % 4 == 0 || frameIndex == totalFrames - 1) {
                    onProgress((frameIndex + 1).toFloat() / totalFrames.toFloat())
                }
            }

            drainEncoder(endOfStream = true)
            check(muxerStarted && muxedFrameCount > 0L) {
                "No video frames could be encoded on this device."
            }
            succeeded = true
            onProgress(1f)
            outputFile
        } finally {
            runCatching { codec.stop() }
            runCatching { codec.release() }
            runCatching { inputSurface?.release() }
            if (muxerStarted) {
                runCatching { muxer?.stop() }.onFailure { succeeded = false }
            }
            runCatching { muxer?.release() }
            if (!succeeded || !outputFile.exists() || outputFile.length() == 0L) {
                runCatching { outputFile.delete() }
            }
        }
    }
}
