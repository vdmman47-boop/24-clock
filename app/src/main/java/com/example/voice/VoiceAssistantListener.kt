package com.example.voice

import android.content.Context
import android.content.Intent
import android.os.Build
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.speech.RecognitionListener
import android.speech.RecognizerIntent
import android.speech.SpeechRecognizer

/**
 * Android SpeechRecognizer listener tuned for Persian (`fa-IR`) voice queries.
 *
 * Key reliability fixes:
 * - Never forces `EXTRA_PREFER_OFFLINE` in Smart AI (online) mode or on devices without an
 *   on-device recognizer (most Android devices lack an offline `fa-IR` model).
 * - Automatically retries once online when an offline attempt fails with language/no-match/client errors.
 * - Destroys and recreates poisoned SpeechRecognizer instances instead of calling cancel()+startListening()
 *   back-to-back (which triggers ERROR_RECOGNIZER_BUSY / ERROR_CLIENT races).
 * - Recovers captured partial transcripts when `onResults` returns empty or `ERROR_NO_MATCH` fires in single-shot mode.
 * - Guards against stale callbacks using a session ID and caps continuous retries on fatal/repeated errors.
 * - Supports fallback to the system voice input dialog (`ACTION_RECOGNIZE_SPEECH`) in single-shot mode.
 */
class VoiceAssistantListener(
    private val context: Context,
    private val preferOfflineProvider: () -> Boolean = { false },
    private val smartQueriesEnabledProvider: () -> Boolean = { true },
    private val onListeningChanged: (Boolean) -> Unit,
    private val onTranscript: (String) -> Unit,
    private val onTimeRequested: (String) -> Unit,
    private val onErrorMessage: (String) -> Unit,
    private val onContinuousModeStopped: () -> Unit = {},
    private val onFallbackToSystemDialog: ((Intent) -> Unit)? = null
) {
    private val mainHandler = Handler(Looper.getMainLooper())
    private var recognizer: SpeechRecognizer? = null
    private var continuousMode = false
    private var isListening = false
    private var destroyed = false
    private var restartRunnable: Runnable? = null

    private var activeSessionId = 0
    private var sessionDeliveredResult = false
    private var lastPartialTranscript = ""
    private var usedOfflineForSession = false
    private var offlineFallbackAttempted = false
    private var consecutiveErrors = 0

    fun isAvailable(): Boolean = runCatching {
        SpeechRecognizer.isRecognitionAvailable(context)
    }.getOrDefault(false)

    private fun isOnDeviceAvailable(): Boolean =
        Build.VERSION.SDK_INT >= Build.VERSION_CODES.S &&
            runCatching { SpeechRecognizer.isOnDeviceRecognitionAvailable(context) }.getOrDefault(false)

    fun startSingleShot() {
        continuousMode = false
        offlineFallbackAttempted = false
        consecutiveErrors = 0
        cancelPendingRestart()
        startListeningInternal(recreateRecognizer = false)
    }

    fun setContinuousWakeMode(enabled: Boolean) {
        continuousMode = enabled
        offlineFallbackAttempted = false
        consecutiveErrors = 0
        cancelPendingRestart()
        if (enabled) {
            startListeningInternal(recreateRecognizer = false)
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
            scheduleRestart(delayMs = 550L, recreateRecognizer = false)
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
        activeSessionId++
        cancelPendingRestart()
        mainHandler.post {
            destroyRecognizer()
            setListeningState(false)
        }
    }

    private fun startListeningInternal(recreateRecognizer: Boolean) {
        mainHandler.post {
            if (destroyed) return@post

            val sessionId = ++activeSessionId
            sessionDeliveredResult = false
            lastPartialTranscript = ""

            if (!isAvailable()) {
                setListeningState(false)
                if (!continuousMode && onFallbackToSystemDialog != null) {
                    onFallbackToSystemDialog.invoke(buildRecognizerIntent(preferOffline = false))
                } else {
                    if (continuousMode) {
                        continuousMode = false
                        onContinuousModeStopped()
                    }
                    onErrorMessage("سرویس تشخیص گفتار در گوشی فعال نیست. برنامه Google یا سرویس صوتی را بررسی کنید.")
                }
                return@post
            }

            // Always recreate if requested or currently mid-session to avoid cancel()+startListening() binder races.
            if (recreateRecognizer || isListening || recognizer == null) {
                destroyRecognizer()
                recognizer = createRecognizer()
            }

            if (recognizer == null) {
                setListeningState(false)
                if (!continuousMode && onFallbackToSystemDialog != null) {
                    onFallbackToSystemDialog.invoke(buildRecognizerIntent(preferOffline = false))
                } else {
                    if (continuousMode) {
                        continuousMode = false
                        onContinuousModeStopped()
                    }
                    onErrorMessage("امکان راه‌اندازی تشخیص گفتار در این دستگاه وجود ندارد.")
                }
                return@post
            }

            val wantsOffline = preferOfflineProvider() && !offlineFallbackAttempted
            val useOffline = wantsOffline && (Build.VERSION.SDK_INT < Build.VERSION_CODES.S || isOnDeviceAvailable())
            usedOfflineForSession = useOffline

            val intent = buildRecognizerIntent(preferOffline = useOffline)
            runCatching {
                recognizer?.startListening(intent)
                setListeningState(true)
            }.onFailure {
                destroyRecognizer()
                setListeningState(false)
                if (!continuousMode && onFallbackToSystemDialog != null) {
                    onFallbackToSystemDialog.invoke(buildRecognizerIntent(preferOffline = false))
                } else {
                    if (continuousMode) {
                        continuousMode = false
                        onContinuousModeStopped()
                    }
                    onErrorMessage("خطا در شروع شنیدن صدا.")
                }
            }
        }
    }

    private fun stopInternal() {
        activeSessionId++
        sessionDeliveredResult = true
        lastPartialTranscript = ""
        mainHandler.post {
            destroyRecognizer()
            setListeningState(false)
        }
    }

    private fun destroyRecognizer() {
        val current = recognizer ?: return
        recognizer = null
        runCatching { current.cancel() }
        runCatching { current.destroy() }
    }

    private fun scheduleRestart(delayMs: Long, recreateRecognizer: Boolean) {
        cancelPendingRestart()
        val r = Runnable {
            if (continuousMode && !destroyed) {
                startListeningInternal(recreateRecognizer = recreateRecognizer)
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

    private fun createRecognizer(): SpeechRecognizer? = runCatching {
        SpeechRecognizer.createSpeechRecognizer(context).apply {
            setRecognitionListener(object : RecognitionListener {
                private val boundSessionAtCallback: Int
                    get() = activeSessionId

                override fun onReadyForSpeech(params: Bundle?) {
                    if (destroyed || sessionDeliveredResult) return
                    setListeningState(true)
                }

                override fun onBeginningOfSpeech() {}
                override fun onRmsChanged(rmsdB: Float) {}
                override fun onBufferReceived(buffer: ByteArray?) {}
                override fun onEndOfSpeech() {}

                override fun onError(error: Int) {
                    if (destroyed || sessionDeliveredResult || boundSessionAtCallback != activeSessionId) {
                        return
                    }
                    setListeningState(false)

                    // Recover captured partial speech on single-shot NO_MATCH/TIMEOUT.
                    if (!continuousMode &&
                        (error == SpeechRecognizer.ERROR_NO_MATCH || error == SpeechRecognizer.ERROR_SPEECH_TIMEOUT) &&
                        lastPartialTranscript.isNotBlank()
                    ) {
                        deliverSingleShotText(lastPartialTranscript)
                        return
                    }

                    // If an offline attempt failed for language/network/client/no-match reasons, retry once online.
                    if (usedOfflineForSession && !offlineFallbackAttempted && shouldRetryOnlineAfterOfflineError(error)) {
                        offlineFallbackAttempted = true
                        if (continuousMode) {
                            scheduleRestart(delayMs = 300L, recreateRecognizer = true)
                        } else {
                            startListeningInternal(recreateRecognizer = true)
                        }
                        return
                    }

                    val fatal = isFatalError(error)
                    if (fatal || shouldRecreateAfterError(error)) {
                        destroyRecognizer()
                    }

                    if (continuousMode && !destroyed) {
                        if (fatal) {
                            continuousMode = false
                            onContinuousModeStopped()
                            onErrorMessage(describeError(error))
                            return
                        }
                        consecutiveErrors++
                        if (consecutiveErrors >= MAX_CONTINUOUS_ERRORS) {
                            continuousMode = false
                            onContinuousModeStopped()
                            onErrorMessage(describeError(error))
                            return
                        }
                        val backoff = when (error) {
                            SpeechRecognizer.ERROR_RECOGNIZER_BUSY -> 1200L
                            SpeechRecognizer.ERROR_NETWORK,
                            SpeechRecognizer.ERROR_NETWORK_TIMEOUT -> 2000L
                            ERROR_TOO_MANY_REQUESTS -> 2500L
                            SpeechRecognizer.ERROR_SERVER,
                            SpeechRecognizer.ERROR_CLIENT -> 1500L
                            else -> 700L
                        }
                        scheduleRestart(delayMs = backoff, recreateRecognizer = shouldRecreateAfterError(error))
                    } else {
                        // Offer system voice prompt dialog fallback when headless binding fails.
                        if (shouldFallbackToSystemDialog(error) && onFallbackToSystemDialog != null) {
                            onFallbackToSystemDialog.invoke(buildRecognizerIntent(preferOffline = false))
                        } else {
                            onErrorMessage(describeError(error))
                        }
                    }
                }

                override fun onResults(results: Bundle?) {
                    if (destroyed || sessionDeliveredResult || boundSessionAtCallback != activeSessionId) {
                        return
                    }
                    setListeningState(false)
                    consecutiveErrors = 0

                    val matches = results
                        ?.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION)
                        ?.map { it.trim() }
                        ?.filter { it.isNotEmpty() }
                        .orEmpty()

                    val best = matches.firstOrNull()
                        ?: lastPartialTranscript.takeIf { it.isNotBlank() }
                        ?: ""

                    if (best.isBlank()) {
                        if (continuousMode && !destroyed) {
                            scheduleRestart(delayMs = 500L, recreateRecognizer = false)
                        } else {
                            onErrorMessage("صدایی شنیده نشد؛ لطفاً دوباره امتحان کنید.")
                        }
                        return
                    }

                    onTranscript(best)
                    val smartEnabled = smartQueriesEnabledProvider()
                    val candidateList = if (matches.isNotEmpty()) matches else listOf(best)
                    val triggered = candidateList.any { isWakeTrigger(it, smartEnabled) } || !continuousMode
                    if (triggered) {
                        sessionDeliveredResult = true
                        if (continuousMode) cancelPendingRestart()
                        onTimeRequested(best)
                    } else if (continuousMode && !destroyed) {
                        scheduleRestart(delayMs = 500L, recreateRecognizer = false)
                    }
                }

                override fun onPartialResults(partialResults: Bundle?) {
                    if (destroyed || sessionDeliveredResult || boundSessionAtCallback != activeSessionId) {
                        return
                    }
                    val partial = partialResults
                        ?.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION)
                        ?.firstOrNull()
                        ?.trim()
                        .orEmpty()
                    if (partial.isNotBlank()) {
                        lastPartialTranscript = partial
                        onTranscript(partial)
                    }
                }

                override fun onEvent(eventType: Int, params: Bundle?) {}
            })
        }
    }.getOrNull()

    private fun deliverSingleShotText(raw: String) {
        val cleaned = raw.trim()
        if (cleaned.isEmpty()) return
        sessionDeliveredResult = true
        consecutiveErrors = 0
        onTranscript(cleaned)
        onTimeRequested(cleaned)
    }

    companion object {
        // API 31+ / 33+ SpeechRecognizer error constants (safe integer values on minSdk 24)
        private const val ERROR_TOO_MANY_REQUESTS = 10
        private const val ERROR_SERVER_DISCONNECTED = 11
        private const val ERROR_LANGUAGE_NOT_SUPPORTED = 12
        private const val ERROR_LANGUAGE_UNAVAILABLE = 13
        private const val ERROR_CANNOT_CHECK_SUPPORT = 14
        private const val MAX_CONTINUOUS_ERRORS = 5

        fun isWakeTrigger(transcript: String, smartQueriesEnabled: Boolean = true): Boolean =
            VoiceQueryRouter.isAnyTrigger(transcript, smartQueriesEnabled)

        fun buildRecognizerIntent(
            preferOffline: Boolean,
            languageTag: String = "fa-IR"
        ): Intent = Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH).apply {
            putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL, RecognizerIntent.LANGUAGE_MODEL_FREE_FORM)
            putExtra(RecognizerIntent.EXTRA_LANGUAGE, languageTag)
            putExtra(RecognizerIntent.EXTRA_LANGUAGE_PREFERENCE, languageTag)
            putExtra(RecognizerIntent.EXTRA_PARTIAL_RESULTS, true)
            putExtra(RecognizerIntent.EXTRA_MAX_RESULTS, 3)
            putExtra(RecognizerIntent.EXTRA_PROMPT, "بپرسید: ساعت چنده؟ یا هر سؤال فارسی دیگر")
            putExtra(RecognizerIntent.EXTRA_SPEECH_INPUT_COMPLETE_SILENCE_LENGTH_MILLIS, 1800L)
            putExtra(RecognizerIntent.EXTRA_SPEECH_INPUT_POSSIBLY_COMPLETE_SILENCE_LENGTH_MILLIS, 1200L)
            if (preferOffline) {
                putExtra(RecognizerIntent.EXTRA_PREFER_OFFLINE, true)
            }
        }

        fun shouldRetryOnlineAfterOfflineError(error: Int): Boolean = when (error) {
            SpeechRecognizer.ERROR_NO_MATCH,
            SpeechRecognizer.ERROR_NETWORK,
            SpeechRecognizer.ERROR_NETWORK_TIMEOUT,
            SpeechRecognizer.ERROR_SERVER,
            SpeechRecognizer.ERROR_CLIENT,
            ERROR_LANGUAGE_NOT_SUPPORTED,
            ERROR_LANGUAGE_UNAVAILABLE,
            ERROR_CANNOT_CHECK_SUPPORT -> true
            else -> false
        }

        fun shouldRecreateAfterError(error: Int): Boolean = when (error) {
            SpeechRecognizer.ERROR_CLIENT,
            SpeechRecognizer.ERROR_RECOGNIZER_BUSY,
            SpeechRecognizer.ERROR_AUDIO,
            SpeechRecognizer.ERROR_SERVER,
            ERROR_SERVER_DISCONNECTED,
            ERROR_LANGUAGE_NOT_SUPPORTED,
            ERROR_LANGUAGE_UNAVAILABLE,
            ERROR_CANNOT_CHECK_SUPPORT -> true
            else -> false
        }

        fun isFatalError(error: Int): Boolean = when (error) {
            SpeechRecognizer.ERROR_INSUFFICIENT_PERMISSIONS,
            ERROR_LANGUAGE_NOT_SUPPORTED,
            ERROR_LANGUAGE_UNAVAILABLE,
            ERROR_CANNOT_CHECK_SUPPORT -> true
            else -> false
        }

        fun shouldFallbackToSystemDialog(error: Int): Boolean = when (error) {
            SpeechRecognizer.ERROR_CLIENT,
            ERROR_SERVER_DISCONNECTED,
            ERROR_LANGUAGE_NOT_SUPPORTED,
            ERROR_LANGUAGE_UNAVAILABLE,
            ERROR_CANNOT_CHECK_SUPPORT -> true
            else -> false
        }

        fun describeError(error: Int): String = when (error) {
            SpeechRecognizer.ERROR_NETWORK_TIMEOUT ->
                "مهلت اتصال به سرویس تشخیص گفتار تمام شد. اینترنت را بررسی کنید."
            SpeechRecognizer.ERROR_NETWORK ->
                "برای تشخیص گفتار فارسی، اتصال اینترنت یا نصب بسته زبان فارسی لازم است."
            SpeechRecognizer.ERROR_AUDIO ->
                "خطا در دریافت صدا از میکروفون؛ برنامه دیگری ممکن است میکروفون را اشغال کرده باشد."
            SpeechRecognizer.ERROR_SERVER ->
                "خطا در سرویس تشخیص گفتار گوگل؛ چند لحظه بعد دوباره تلاش کنید."
            SpeechRecognizer.ERROR_CLIENT ->
                "سرویس تشخیص گفتار با مشکل مواجه شد؛ دوباره تلاش کنید."
            SpeechRecognizer.ERROR_SPEECH_TIMEOUT,
            SpeechRecognizer.ERROR_NO_MATCH ->
                "صدایی شنیده نشد؛ نزدیک‌تر و واضح‌تر بگویید «ساعت چنده»."
            SpeechRecognizer.ERROR_RECOGNIZER_BUSY ->
                "سرویس تشخیص گفتار مشغول است؛ لحظه‌ای صبر کنید و دوباره بزنید."
            SpeechRecognizer.ERROR_INSUFFICIENT_PERMISSIONS ->
                "لطفاً مجوز میکروفون را تایید کنید."
            ERROR_TOO_MANY_REQUESTS ->
                "تعداد درخواست‌ها زیاد شد؛ چند ثانیه صبر کنید."
            ERROR_SERVER_DISCONNECTED ->
                "ارتباط با سرویس تشخیص گفتار قطع شد؛ دوباره امتحان کنید."
            ERROR_LANGUAGE_NOT_SUPPORTED,
            ERROR_LANGUAGE_UNAVAILABLE ->
                "زبان فارسی در سرویس تشخیص گفتار گوشی در دسترس نیست. زبان فارسی را در تنظیمات صوتی گوگل اضافه کنید."
            ERROR_CANNOT_CHECK_SUPPORT ->
                "بررسی پشتیبانی زبان فارسی در گوشی ناموفق بود."
            else ->
                "تشخیص گفتار ناموفق بود (کد $error)."
        }
    }
}
