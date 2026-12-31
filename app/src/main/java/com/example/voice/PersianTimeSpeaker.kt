package com.example.voice

import android.content.Context
import android.media.AudioAttributes
import android.media.MediaPlayer
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.speech.tts.TextToSpeech
import android.speech.tts.UtteranceProgressListener
import java.util.Calendar
import java.util.Locale
import java.util.UUID

/**
 * Announces the current time in natural spoken Persian using the selected person's recorded voice clips.
 * Any unrecorded word automatically falls back to Android's Persian TextToSpeech so it always speaks cleanly.
 */
class PersianTimeSpeaker(private val context: Context) {
    private val appContext = context.applicationContext
    private val repository = VoiceProfileRepository(appContext)
    private val mainHandler = Handler(Looper.getMainLooper())

    private var tts: TextToSpeech? = null
    private var ttsReady = false
    private var activePlayer: MediaPlayer? = null
    private var playbackSessionId = 0

    init {
        initTtsIfNeeded()
    }

    private fun initTtsIfNeeded() {
        if (tts != null) return
        runCatching {
            tts = TextToSpeech(appContext) { status ->
                if (status == TextToSpeech.SUCCESS) {
                    val engine = tts ?: return@TextToSpeech
                    val faIr = Locale("fa", "IR")
                    val res = engine.setLanguage(faIr)
                    if (res == TextToSpeech.LANG_MISSING_DATA || res == TextToSpeech.LANG_NOT_SUPPORTED) {
                        engine.setLanguage(Locale("fa"))
                    }
                    engine.setAudioAttributes(
                        AudioAttributes.Builder()
                            .setUsage(AudioAttributes.USAGE_ASSISTANCE_ACCESSIBILITY)
                            .setContentType(AudioAttributes.CONTENT_TYPE_SPEECH)
                            .build()
                    )
                    ttsReady = true
                }
            }
        }
    }

    fun speakCurrentTime(
        profileId: String = repository.getActiveProfileId(),
        nowMillis: Long = System.currentTimeMillis(),
        onStart: ((String) -> Unit)? = null,
        onComplete: (() -> Unit)? = null
    ): String {
        val cal = Calendar.getInstance().apply { timeInMillis = nowMillis }
        val hour24 = cal.get(Calendar.HOUR_OF_DAY)
        val minute = cal.get(Calendar.MINUTE)
        return speakTime(
            profileId = profileId,
            hour24 = hour24,
            minute = minute,
            onStart = onStart,
            onComplete = onComplete
        )
    }

    fun speakTime(
        profileId: String,
        hour24: Int,
        minute: Int,
        onStart: ((String) -> Unit)? = null,
        onComplete: (() -> Unit)? = null
    ): String {
        stop()
        val sessionId = ++playbackSessionId
        val tokens = buildTokens(hour24, minute)
        val sentence = formatPersianSentence(hour24, minute)
        onStart?.invoke(sentence)

        val recorded = repository.recordedKeys(profileId)
        // If zero clips recorded for this profile, speak the entire sentence fluidly via Persian TTS
        if (recorded.isEmpty()) {
            speakTts(sentence, sessionId) {
                if (playbackSessionId == sessionId) {
                    mainHandler.post { onComplete?.invoke() }
                }
            }
            return sentence
        }

        // Play sequential recorded voice clips with seamless TTS fallback for any missing token
        playTokenSequence(profileId, tokens, index = 0, sessionId = sessionId, onComplete = onComplete)
        return sentence
    }

    /**
     * Announces an alarm wake-up greeting ("صبح بخیر") followed by the current time
     * in the selected person's recorded voice (with automatic Persian TTS fallback).
     */
    fun speakWakeAlarm(
        profileId: String = repository.getActiveProfileId(),
        nowMillis: Long = System.currentTimeMillis(),
        onStart: ((String) -> Unit)? = null,
        onComplete: (() -> Unit)? = null
    ): String {
        val cal = Calendar.getInstance().apply { timeInMillis = nowMillis }
        val hour24 = cal.get(Calendar.HOUR_OF_DAY)
        val minute = cal.get(Calendar.MINUTE)
        stop()
        val sessionId = ++playbackSessionId
        val tokens = buildWakeAlarmTokens(hour24, minute)
        val sentence = formatWakeAlarmSentence(hour24, minute)
        onStart?.invoke(sentence)

        val recorded = repository.recordedKeys(profileId)
        if (recorded.isEmpty()) {
            speakTts(sentence, sessionId) {
                if (playbackSessionId == sessionId) {
                    mainHandler.post { onComplete?.invoke() }
                }
            }
            return sentence
        }

        playTokenSequence(profileId, tokens, index = 0, sessionId = sessionId, onComplete = onComplete)
        return sentence
    }

    fun speakText(
        sentence: String,
        onStart: ((String) -> Unit)? = null,
        onComplete: (() -> Unit)? = null
    ) {
        stop()
        val sessionId = ++playbackSessionId
        onStart?.invoke(sentence)
        speakTts(sentence, sessionId) {
            if (playbackSessionId == sessionId) {
                mainHandler.post { onComplete?.invoke() }
            }
        }
    }

    private fun playTokenSequence(
        profileId: String,
        tokens: List<VoiceClipKey>,
        index: Int,
        sessionId: Int,
        onComplete: (() -> Unit)?
    ) {
        if (sessionId != playbackSessionId) return
        if (index >= tokens.size) {
            mainHandler.post { onComplete?.invoke() }
            return
        }

        val token = tokens[index]
        val next: () -> Unit = {
            if (sessionId == playbackSessionId) {
                mainHandler.postDelayed(
                    { playTokenSequence(profileId, tokens, index + 1, sessionId, onComplete) },
                    INTER_CLIP_GAP_MS
                )
            }
        }

        if (repository.hasClip(profileId, token)) {
            val file = repository.clipFile(profileId, token)
            val vol = repository.getAssistantVolume()
            val started = runCatching {
                val mp = MediaPlayer().apply {
                    setAudioAttributes(
                        AudioAttributes.Builder()
                            .setUsage(AudioAttributes.USAGE_ASSISTANCE_ACCESSIBILITY)
                            .setContentType(AudioAttributes.CONTENT_TYPE_SPEECH)
                            .build()
                    )
                    setVolume(vol, vol)
                    setDataSource(file.absolutePath)
                    setOnCompletionListener {
                        releaseActivePlayer()
                        next()
                    }
                    setOnErrorListener { _, _, _ ->
                        releaseActivePlayer()
                        speakTts(token.spokenFa, sessionId, next)
                        true
                    }
                    prepare()
                    start()
                }
                activePlayer = mp
                true
            }.getOrDefault(false)

            if (!started) {
                speakTts(token.spokenFa, sessionId, next)
            }
        } else {
            speakTts(token.spokenFa, sessionId, next)
        }
    }

    private fun speakTts(text: String, sessionId: Int, onDone: () -> Unit) {
        if (sessionId != playbackSessionId) return
        initTtsIfNeeded()
        val engine = tts
        if (engine == null || !ttsReady) {
            // Do not hang the sequence when TTS voice data is unavailable
            mainHandler.postDelayed(onDone, 220L)
            return
        }
        val utteranceId = "saat24_${UUID.randomUUID()}"
        engine.setOnUtteranceProgressListener(object : UtteranceProgressListener() {
            override fun onStart(id: String?) {}
            override fun onDone(id: String?) {
                if (id == utteranceId) mainHandler.post(onDone)
            }

            @Deprecated("Deprecated in Java")
            override fun onError(id: String?) {
                if (id == utteranceId) mainHandler.post(onDone)
            }

            override fun onError(id: String?, errorCode: Int) {
                if (id == utteranceId) mainHandler.post(onDone)
            }
        })
        val params = Bundle().apply {
            putFloat(TextToSpeech.Engine.KEY_PARAM_VOLUME, repository.getAssistantVolume())
        }
        runCatching {
            engine.speak(text, TextToSpeech.QUEUE_FLUSH, params, utteranceId)
        }.onFailure {
            mainHandler.post(onDone)
        }
    }

    fun stop() {
        playbackSessionId++
        releaseActivePlayer()
        runCatching { tts?.stop() }
    }

    fun release() {
        stop()
        runCatching { tts?.shutdown() }
        tts = null
        ttsReady = false
    }

    private fun releaseActivePlayer() {
        val mp = activePlayer
        activePlayer = null
        if (mp != null) {
            runCatching { if (mp.isPlaying) mp.stop() }
            runCatching { mp.release() }
        }
    }

    companion object {
        private const val INTER_CLIP_GAP_MS = 45L

        /**
         * Pure, unit-testable decomposition of any local time into ordered Persian voice tokens.
         */
        fun buildTokens(hour24: Int, minute: Int): List<VoiceClipKey> {
            val h = ((hour24 % 24) + 24) % 24
            val m = minute.coerceIn(0, 59)
            val hour12 = when {
                h == 0 -> 12
                h > 12 -> h - 12
                else -> h
            }
            val period = periodForHour(h)

            return buildList {
                add(VoiceClipKey.INTRO)
                VoiceClipKey.fromNumber(hour12)?.let(::add)

                when (m) {
                    0 -> add(VoiceClipKey.EXACT)
                    15 -> {
                        add(VoiceClipKey.AND)
                        add(VoiceClipKey.QUARTER)
                    }
                    30 -> {
                        add(VoiceClipKey.AND)
                        add(VoiceClipKey.HALF)
                    }
                    in 1..19 -> {
                        add(VoiceClipKey.AND)
                        VoiceClipKey.fromNumber(m)?.let(::add)
                        add(VoiceClipKey.MINUTE)
                    }
                    else -> {
                        val tens = (m / 10) * 10
                        val unit = m % 10
                        add(VoiceClipKey.AND)
                        VoiceClipKey.fromNumber(tens)?.let(::add)
                        if (unit > 0) {
                            add(VoiceClipKey.AND)
                            VoiceClipKey.fromNumber(unit)?.let(::add)
                        }
                        add(VoiceClipKey.MINUTE)
                    }
                }

                add(period)
            }
        }

        fun periodForHour(hour24: Int): VoiceClipKey {
            val h = ((hour24 % 24) + 24) % 24
            return when (h) {
                in 5..11 -> VoiceClipKey.PERIOD_MORNING
                in 12..13 -> VoiceClipKey.PERIOD_NOON
                in 14..16 -> VoiceClipKey.PERIOD_AFTERNOON
                in 17..19 -> VoiceClipKey.PERIOD_EVENING
                else -> VoiceClipKey.PERIOD_NIGHT
            }
        }

        fun buildWakeAlarmTokens(hour24: Int, minute: Int): List<VoiceClipKey> =
            listOf(VoiceClipKey.WAKE_GREETING) + buildTokens(hour24, minute)

        fun formatWakeAlarmSentence(hour24: Int, minute: Int): String =
            buildWakeAlarmTokens(hour24, minute).joinToString(" ") { it.spokenFa }

        fun formatPersianSentence(hour24: Int, minute: Int): String =
            buildTokens(hour24, minute).joinToString(" ") { it.spokenFa }
    }
}
