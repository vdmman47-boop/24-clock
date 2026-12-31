package com.example.voice

import android.content.Context
import android.media.AudioAttributes
import android.media.MediaPlayer
import android.media.MediaRecorder
import android.os.Build
import java.io.File

/**
 * Handles real microphone recording (AAC/M4A) and playback preview for each person's voice clips.
 * API 24–37 safe with strict resource cleanup.
 */
class VoiceRecorderHelper(private val context: Context) {
    private var recorder: MediaRecorder? = null
    private var activeTempFile: File? = null
    private var activeTargetFile: File? = null
    private var player: MediaPlayer? = null

    fun startRecording(targetFile: File): Result<Unit> = runCatching {
        stopRecording(save = false)
        stopPlayback()
        targetFile.parentFile?.mkdirs()
        val tempFile = File(targetFile.parentFile, "${targetFile.name}.tmp")
        if (tempFile.exists()) tempFile.delete()

        val mr = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            MediaRecorder(context)
        } else {
            @Suppress("DEPRECATION")
            MediaRecorder()
        }

        mr.apply {
            setAudioSource(MediaRecorder.AudioSource.MIC)
            setOutputFormat(MediaRecorder.OutputFormat.MPEG_4)
            setAudioEncoder(MediaRecorder.AudioEncoder.AAC)
            setAudioEncodingBitRate(96_000)
            setAudioSamplingRate(44_100)
            setAudioChannels(1)
            setOutputFile(tempFile.absolutePath)
            prepare()
            start()
        }
        recorder = mr
        activeTempFile = tempFile
        activeTargetFile = targetFile
    }.onFailure {
        releaseRecorder()
        activeTempFile?.delete()
        activeTempFile = null
        activeTargetFile = null
    }

    fun stopRecording(save: Boolean): Result<Boolean> {
        val mr = recorder ?: return Result.success(false)
        val temp = activeTempFile
        val target = activeTargetFile
        recorder = null
        activeTempFile = null
        activeTargetFile = null

        return runCatching {
            mr.stop()
            mr.release()
            if (save && temp != null && target != null && temp.exists() && temp.length() > 200L) {
                if (target.exists()) target.delete()
                temp.renameTo(target)
            } else {
                temp?.delete()
                false
            }
        }.recover {
            runCatching { mr.release() }
            runCatching { temp?.delete() }
            false
        }
    }

    fun playFile(file: File, onComplete: () -> Unit): Boolean {
        stopPlayback()
        if (!file.exists() || file.length() <= 200L) {
            onComplete()
            return false
        }
        return runCatching {
            val mp = MediaPlayer().apply {
                setAudioAttributes(
                    AudioAttributes.Builder()
                        .setUsage(AudioAttributes.USAGE_ASSISTANCE_ACCESSIBILITY)
                        .setContentType(AudioAttributes.CONTENT_TYPE_SPEECH)
                        .build()
                )
                setDataSource(file.absolutePath)
                setOnCompletionListener {
                    stopPlayback()
                    onComplete()
                }
                setOnErrorListener { _, _, _ ->
                    stopPlayback()
                    onComplete()
                    true
                }
                prepare()
                start()
            }
            player = mp
            true
        }.getOrElse {
            stopPlayback()
            onComplete()
            false
        }
    }

    fun stopPlayback() {
        val mp = player
        player = null
        if (mp != null) {
            runCatching { if (mp.isPlaying) mp.stop() }
            runCatching { mp.release() }
        }
    }

    fun release() {
        stopRecording(save = false)
        stopPlayback()
    }

    private fun releaseRecorder() {
        val mr = recorder
        recorder = null
        if (mr != null) {
            runCatching { mr.reset() }
            runCatching { mr.release() }
        }
    }
}
