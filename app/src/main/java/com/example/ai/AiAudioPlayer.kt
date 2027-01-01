package com.example.ai

import android.content.Context
import android.media.AudioAttributes
import android.media.MediaPlayer
import android.os.Handler
import android.os.Looper
import java.io.File

/**
 * Plays synthesized Gemini TTS audio bytes (WAV/MP3/M4A) respecting the app's independent
 * assistant volume slider, with safe lifecycle cleanup.
 */
class AiAudioPlayer(context: Context) {
    private val appContext = context.applicationContext
    private val mainHandler = Handler(Looper.getMainLooper())
    private var mediaPlayer: MediaPlayer? = null
    private var tempFile: File? = null

    fun playBytes(
        audioBytes: ByteArray,
        extension: String,
        volume: Float,
        onComplete: () -> Unit,
        onError: (Throwable) -> Unit
    ) {
        stop()
        val safeVolume = volume.coerceIn(0.1f, 1.0f)
        runCatching {
            val outFile = File(appContext.cacheDir, "ai_tts_preview.${extension.ifBlank { "wav" }}")
            outFile.writeBytes(audioBytes)
            tempFile = outFile

            val mp = MediaPlayer().apply {
                setAudioAttributes(
                    AudioAttributes.Builder()
                        .setUsage(AudioAttributes.USAGE_ASSISTANCE_ACCESSIBILITY)
                        .setContentType(AudioAttributes.CONTENT_TYPE_SPEECH)
                        .build()
                )
                setVolume(safeVolume, safeVolume)
                setDataSource(outFile.absolutePath)
                setOnCompletionListener {
                    stop()
                    mainHandler.post(onComplete)
                }
                setOnErrorListener { _, what, extra ->
                    stop()
                    mainHandler.post {
                        onError(IllegalStateException("MediaPlayer error $what/$extra"))
                    }
                    true
                }
                prepare()
                start()
            }
            mediaPlayer = mp
        }.onFailure { err ->
            stop()
            mainHandler.post { onError(err) }
        }
    }

    fun stop() {
        val mp = mediaPlayer
        mediaPlayer = null
        if (mp != null) {
            runCatching { if (mp.isPlaying) mp.stop() }
            runCatching { mp.release() }
        }
        tempFile?.let { f ->
            runCatching { if (f.exists()) f.delete() }
        }
        tempFile = null
    }

    fun release() {
        stop()
    }
}
