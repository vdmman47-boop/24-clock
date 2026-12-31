package com.example.voice

import android.content.Context
import android.content.Intent
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.speech.RecognitionListener
import android.speech.RecognizerIntent
import android.speech.SpeechRecognizer

/**
 * On-device Android SpeechRecognizer listener tuned for Persian time voice queries
 * ("ساعت", "ساعت چنده", "الان ساعت چنده", "وقت").
 */
class VoiceAssistantListener(
    private val context: Context,
    private val onListeningChanged: (Boolean) -> Unit,
    private val onTranscript: (String) -> Unit,
    private val onTimeRequested: (String) -> Unit,
    private val onErrorMessage: (String) -> Unit
) {
    private val mainHandler = Handler(Looper.getMainLooper())
    private var recognizer: SpeechRecognizer? = null
    private var continuousMode = false
    private var isListening = false
    private var destroyed = false
    private var restartRunnable: Runnable? = null

    fun isAvailable(): Boolean = SpeechRecognizer.isRecognitionAvailable(context)

    fun startSingleShot() {
        continuousMode = false
        cancelPendingRestart()
        startListeningInternal()
    }

    fun setContinuousWakeMode(enabled: Boolean) {
        continuousMode = enabled
        cancelPendingRestart()
        if (enabled) {
            startListeningInternal()
        } else {
            stop()
        }
    }

    fun pauseTemporarily() {
        cancelPendingRestart()
        stopInternal()
    }

    fun resumeIfContinuous() {
        if (continuousMode && !destroyed) {
            scheduleRestart(delayMs = 550L)
        }
    }

    fun stop() {
        continuousMode = false
        cancelPendingRestart()
        stopInternal()
    }

    fun release() {
        destroyed = true
        continuousMode = false
        cancelPendingRestart()
        mainHandler.post {
            runCatching { recognizer?.destroy() }
            recognizer = null
            setListeningState(false)
        }
    }

    private fun startListeningInternal() {
        mainHandler.post {
            if (destroyed) return@post
            if (!isAvailable()) {
                setListeningState(false)
                onErrorMessage("سرویس تشخیص گفتار در گوشی فعال نیست.")
                return@post
            }
            if (recognizer == null) {
                recognizer = createRecognizer()
            }
            val intent = Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH).apply {
                putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL, RecognizerIntent.LANGUAGE_MODEL_FREE_FORM)
                putExtra(RecognizerIntent.EXTRA_LANGUAGE, "fa-IR")
                putExtra(RecognizerIntent.EXTRA_LANGUAGE_PREFERENCE, "fa-IR")
                putExtra(RecognizerIntent.EXTRA_PREFER_OFFLINE, true)
                putExtra(RecognizerIntent.EXTRA_PARTIAL_RESULTS, true)
                putExtra(RecognizerIntent.EXTRA_MAX_RESULTS, 3)
            }
            runCatching {
                recognizer?.cancel()
                recognizer?.startListening(intent)
                setListeningState(true)
            }.onFailure {
                setListeningState(false)
                if (!continuousMode) {
                    onErrorMessage("خطا در شروع شنیدن صدا.")
                }
            }
        }
    }

    private fun stopInternal() {
        mainHandler.post {
            runCatching { recognizer?.stopListening() }
            runCatching { recognizer?.cancel() }
            setListeningState(false)
        }
    }

    private fun scheduleRestart(delayMs: Long) {
        cancelPendingRestart()
        val r = Runnable {
            if (continuousMode && !destroyed) {
                startListeningInternal()
            }
        }
        restartRunnable = r
        mainHandler.postDelayed(r, delayMs)
    }

    private fun cancelPendingRestart() {
        restartRunnable?.let { mainHandler.removeCallbacks(it) }
        restartRunnable = null
    }

    private fun setListeningState(active: Boolean) {
        if (isListening != active) {
            isListening = active
            onListeningChanged(active)
        }
    }

    private fun createRecognizer(): SpeechRecognizer =
        SpeechRecognizer.createSpeechRecognizer(context).apply {
            setRecognitionListener(object : RecognitionListener {
                override fun onReadyForSpeech(params: Bundle?) {
                    setListeningState(true)
                }

                override fun onBeginningOfSpeech() {}
                override fun onRmsChanged(rmsdB: Float) {}
                override fun onBufferReceived(buffer: ByteArray?) {}
                override fun onEndOfSpeech() {}

                override fun onError(error: Int) {
                    setListeningState(false)
                    if (continuousMode && !destroyed) {
                        val backoff = when (error) {
                            SpeechRecognizer.ERROR_INSUFFICIENT_PERMISSIONS -> {
                                continuousMode = false
                                onErrorMessage("مجوز میکروفون برای گوش دادن صوتی لازم است.")
                                return
                            }
                            SpeechRecognizer.ERROR_RECOGNIZER_BUSY -> 1200L
                            SpeechRecognizer.ERROR_NETWORK,
                            SpeechRecognizer.ERROR_NETWORK_TIMEOUT -> 2000L
                            else -> 650L
                        }
                        scheduleRestart(backoff)
                    } else {
                        when (error) {
                            SpeechRecognizer.ERROR_INSUFFICIENT_PERMISSIONS ->
                                onErrorMessage("لطفاً مجوز میکروفون را تایید کنید.")
                            SpeechRecognizer.ERROR_NO_MATCH,
                            SpeechRecognizer.ERROR_SPEECH_TIMEOUT ->
                                onErrorMessage("صدایی شنیده نشد؛ دوباره بگویید «ساعت چنده».")
                            else ->
                                onErrorMessage("تشخیص گفتار ناموفق بود.")
                        }
                    }
                }

                override fun onResults(results: Bundle?) {
                    setListeningState(false)
                    val matches = results?.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION).orEmpty()
                    val best = matches.firstOrNull().orEmpty()
                    if (best.isNotBlank()) {
                        onTranscript(best)
                    }
                    val triggered = matches.any { isWakeTrigger(it) } || (!continuousMode && best.isNotBlank())
                    if (triggered) {
                        // In continuous mode pause listening while speaking the time so we don't hear ourselves
                        if (continuousMode) cancelPendingRestart()
                        onTimeRequested(best)
                    } else if (continuousMode && !destroyed) {
                        scheduleRestart(500L)
                    }
                }

                override fun onPartialResults(partialResults: Bundle?) {
                    val partial = partialResults
                        ?.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION)
                        ?.firstOrNull()
                        .orEmpty()
                    if (partial.isNotBlank()) {
                        onTranscript(partial)
                    }
                }

                override fun onEvent(eventType: Int, params: Bundle?) {}
            })
        }

    companion object {
        fun isWakeTrigger(transcript: String, smartQueriesEnabled: Boolean = true): Boolean =
            VoiceQueryRouter.isAnyTrigger(transcript, smartQueriesEnabled)
    }
}
