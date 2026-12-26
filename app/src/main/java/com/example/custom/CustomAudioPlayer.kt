package com.example.custom

import android.media.MediaPlayer
import android.util.Log
import java.io.File

private const val TAG = "CustomAudioPlayer"

class CustomAudioPlayer(
    private val onStateChanged: (isPlaying: Boolean) -> Unit
) {
    private var mediaPlayer: MediaPlayer? = null
    private var currentPath: String? = null

    fun play(file: File, seekMs: Int = 0) {
        if (!file.exists()) {
            onStateChanged(false)
            return
        }
        runCatching {
            if (currentPath == file.absolutePath && mediaPlayer != null) {
                val player = mediaPlayer!!
                if (seekMs >= 0 && seekMs < player.duration) {
                    player.seekTo(seekMs)
                }
                if (!player.isPlaying) {
                    player.start()
                    onStateChanged(true)
                }
                return
            }
            stop()
            val player = MediaPlayer().apply {
                setDataSource(file.absolutePath)
                setOnCompletionListener {
                    onStateChanged(false)
                }
                setOnErrorListener { _, _, _ ->
                    stop()
                    true
                }
                prepare()
                if (seekMs in 1 until duration) {
                    seekTo(seekMs)
                }
                start()
            }
            mediaPlayer = player
            currentPath = file.absolutePath
            onStateChanged(true)
        }.onFailure { err ->
            Log.w(TAG, "Could not play custom audio file", err)
            stop()
        }
    }

    fun pause() {
        runCatching {
            val player = mediaPlayer
            if (player != null && player.isPlaying) {
                player.pause()
            }
        }
        onStateChanged(false)
    }

    fun seekTo(ms: Int) {
        runCatching {
            val player = mediaPlayer ?: return
            player.seekTo(ms.coerceIn(0, player.duration.coerceAtLeast(1)))
        }
    }

    fun stop() {
        runCatching {
            mediaPlayer?.stop()
        }
        runCatching {
            mediaPlayer?.release()
        }
        mediaPlayer = null
        currentPath = null
        onStateChanged(false)
    }
}
