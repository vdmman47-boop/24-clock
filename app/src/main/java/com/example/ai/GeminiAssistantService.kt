package com.example.ai

import android.util.Log
import com.example.model.AlarmItem
import com.example.model.WorldZone
import com.example.util.ForexMarketUtil
import com.example.util.PersianCalendarUtil
import com.example.voice.VoiceClipKey
import com.google.firebase.Firebase
import com.google.firebase.ai.GenerativeModel
import com.google.firebase.ai.ai
import com.google.firebase.ai.type.Content
import com.google.firebase.ai.type.InlineDataPart
import com.google.firebase.ai.type.PublicPreviewAPI
import com.google.firebase.ai.type.QuotaExceededException
import com.google.firebase.ai.type.RequestTimeoutException
import com.google.firebase.ai.type.ResponseModality
import com.google.firebase.ai.type.ServerException
import com.google.firebase.ai.type.SpeechConfig
import com.google.firebase.ai.type.ThinkingLevel
import com.google.firebase.ai.type.Voice
import com.google.firebase.ai.type.content
import com.google.firebase.ai.type.generationConfig
import com.google.firebase.ai.type.thinkingConfig
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.TimeoutCancellationException
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.withTimeout
import java.io.ByteArrayOutputStream
import java.util.TimeZone

private const val TAG = "GeminiAssistant"
private const val PRIMARY_MODEL = "gemini-4-hydrogen"
private const val FALLBACK_MODEL = "gemini-3.5-flash-lite"
private const val TTS_MODEL = "gemini-3.1-flash-tts-preview"
private const val PRIMARY_TIMEOUT_MS = 25_000L
private const val FALLBACK_TIMEOUT_MS = 35_000L
private const val TTS_TIMEOUT_MS = 25_000L

private val TRANSIENT_HTTP_STATUS_REGEX = Regex("\\b(?:429|503|504)\\b")
private val NON_TRANSIENT_HTTP_STATUS_REGEX = Regex("\\b(?:400|401|403)\\b")
private val TRANSIENT_SERVER_ERROR_PHRASES = listOf(
    "unavailable",
    "overloaded",
    "high demand",
    "resource exhausted",
    "resource_exhausted",
    "quota",
    "rate limit",
    "too many requests",
    "deadline exceeded",
)

data class SynthesizedAudio(
    val bytes: ByteArray,
    val extension: String,
    val mimeType: String
)

/**
 * Powered by Firebase AI Logic (`Firebase.ai`) — zero API keys required.
 * Provides:
 *  1) Smart streaming Persian Q&A aware of live phone time, Persian calendar, world clocks,
 *     forex/stock markets, and active alarms (with automatic transient failover).
 *  2) Natural Persian neural TTS speech generation via `gemini-3.1-flash-tts-preview`, both
 *     for live answers and for downloading reusable Persian voice clips locally.
 */
class GeminiAssistantService {
    private val sharedSystemInstruction: Content = content {
        text(
            """
            تو دستیار صوتی هوشمند اپلیکیشن ایرانی «ساعت ۲۴» هستی.
            همیشه به زبان فارسی طبیعی، صمیمی، محترمانه، کوتاه و روان پاسخ بده.
            از علامت‌های مارک‌داون مثل ستاره (*)، هشتگ (#) یا بولت‌لیست طولانی استفاده نکن تا متن برای خواندن صوتی کاملاً طبیعی باشد.
            برای سؤال‌های مربوط به ساعت، تاریخ شمسی، ساعت‌های جهانی، وضعیت بازارهای مالی و زنگ‌ها از اطلاعات زنده داخل پیام کاربر استفاده کن.
            اگر سؤال عمومی بود (برنامه‌ریزی، انگیزه، ترجمه، محاسبه، توضیح کوتاه علمی یا روزمره) دقیق و کاربردی در ۱ تا ۴ جمله جواب بده.
            """.trimIndent()
        )
    }

    private fun createChatModel(modelName: String, level: ThinkingLevel): GenerativeModel =
        Firebase.ai.generativeModel(
            modelName = modelName,
            systemInstruction = sharedSystemInstruction,
            generationConfig = generationConfig {
                thinkingConfig = thinkingConfig {
                    thinkingLevel = level
                }
            }
        )

    private val primaryChatModel by lazy {
        createChatModel(PRIMARY_MODEL, ThinkingLevel.LOW)
    }

    private val fallbackChatModel by lazy {
        createChatModel(FALLBACK_MODEL, ThinkingLevel.MINIMAL)
    }

    private val ttsModels = mutableMapOf<AiVoicePersona, GenerativeModel>()

    @OptIn(PublicPreviewAPI::class)
    private fun ttsModelFor(persona: AiVoicePersona): GenerativeModel =
        ttsModels.getOrPut(persona) {
            Firebase.ai.generativeModel(
                modelName = TTS_MODEL,
                generationConfig = generationConfig {
                    responseModalities = listOf(ResponseModality.AUDIO)
                    speechConfig = SpeechConfig(
                        voice = Voice(persona.voiceName),
                        languageCode = "fa-IR"
                    )
                }
            )
        }

    fun buildLiveContextPrompt(
        userMessage: String,
        epochMillis: Long,
        zones: List<WorldZone>,
        alarms: List<AlarmItem>
    ): String {
        val localTz = TimeZone.getDefault()
        val localTime = PersianCalendarUtil.formatTime(epochMillis, localTz, includeSeconds = true, usePersianDigits = false)
        val persianDate = PersianCalendarUtil.toPersianDate(epochMillis, localTz).formatLong(usePersianDigits = false)
        val zonesSummary = if (zones.isEmpty()) {
            "هیچ منطقه جهانی فعالی ثبت نشده."
        } else {
            zones.filter { it.isVisible }.joinToString(" | ") { z ->
                val t = PersianCalendarUtil.formatTime(epochMillis, TimeZone.getTimeZone(z.timeZoneId), includeSeconds = false, usePersianDigits = false)
                "${z.cityNameFa}: $t"
            }.ifBlank { "همه مناطق پنهان هستند." }
        }
        val marketStatus = ForexMarketUtil.getStatus(epochMillis, zones = zones).summaryText
        val enabledAlarms = alarms.filter { it.enabled }
            .sortedWith(compareBy({ it.hour }, { it.minute }))
            .take(5)
            .joinToString("، ") { a ->
                val hh = a.hour.toString().padStart(2, '0')
                val mm = a.minute.toString().padStart(2, '0')
                val lbl = if (a.label.isNotBlank()) " (${a.label})" else ""
                "$hh:$mm$lbl"
            }.ifBlank { "هیچ زنگ فعالی وجود ندارد." }

        return """
            [اطلاعات زنده دستگاه کاربر]
            زمان محلی گوشی: $localTime
            تاریخ شمسی: $persianDate
            ساعت شهرهای انتخاب‌شده: $zonesSummary
            وضعیت بازارهای مالی: $marketStatus
            زنگ‌های فعال: $enabledAlarms

            [درخواست کاربر]
            $userMessage
        """.trimIndent()
    }

    private fun isTransientAiFailure(e: Exception): Boolean {
        if (e is RequestTimeoutException || e is QuotaExceededException) {
            return true
        }
        if (e is ServerException) {
            val message = e.message.orEmpty().lowercase()
            if ("app check" in message || NON_TRANSIENT_HTTP_STATUS_REGEX.containsMatchIn(message)) {
                return false
            }
            return TRANSIENT_HTTP_STATUS_REGEX.containsMatchIn(message) ||
                TRANSIENT_SERVER_ERROR_PHRASES.any { phrase -> phrase in message }
        }
        return false
    }

    private suspend fun <T> runWithFallback(
        block: suspend (GenerativeModel) -> T
    ): T {
        try {
            return withTimeout(PRIMARY_TIMEOUT_MS) { block(primaryChatModel) }
        } catch (e: TimeoutCancellationException) {
            currentCoroutineContext().ensureActive()
            Log.w(TAG, "Primary model timed out after ${PRIMARY_TIMEOUT_MS}ms; falling back to $FALLBACK_MODEL", e)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            if (!isTransientAiFailure(e)) {
                throw e
            }
            Log.w(TAG, "Primary model hit transient failure; falling back to $FALLBACK_MODEL", e)
        }
        return withTimeout(FALLBACK_TIMEOUT_MS) { block(fallbackChatModel) }
    }

    suspend fun streamReply(
        history: List<AiChatMessage>,
        contextualPrompt: String,
        onPartialText: (String) -> Unit
    ): String {
        val sdkHistory = history.takeLast(8).map { msg ->
            content(if (msg.isUser) "user" else "model") {
                text(msg.text)
            }
        }
        return runWithFallback { model ->
            val chat = model.startChat(history = sdkHistory)
            val buffer = StringBuilder()
            chat.sendMessageStream(contextualPrompt).collect { chunk ->
                val delta = chunk.text
                if (!delta.isNullOrEmpty()) {
                    buffer.append(delta)
                    onPartialText(buffer.toString())
                }
            }
            buffer.toString().trim()
        }
    }

    /**
     * Synthesizes natural Persian speech via `gemini-3.1-flash-tts-preview` and wraps raw PCM
     * into a universally playable WAV byte array.
     */
    suspend fun synthesizePersianSpeech(
        textToSpeak: String,
        persona: AiVoicePersona,
        isSingleClipWord: Boolean = false
    ): SynthesizedAudio {
        val cleaned = cleanForSpeech(textToSpeak)
        require(cleaned.isNotBlank()) { "متنی برای تبدیل به گفتار وجود ندارد." }

        val instruction = if (isSingleClipWord) {
            "فقط این عبارت کوتاه فارسی را کاملاً واضح، طبیعی و با لهجه معیار تهرانی بگو و هیچ چیز اضافه‌ای نگو: $cleaned"
        } else {
            "متن زیر را با لحن طبیعی، گرم و واضح فارسی بخوان: $cleaned"
        }

        val response = withTimeout(TTS_TIMEOUT_MS) {
            ttsModelFor(persona).generateContent(instruction)
        }

        val audioStream = ByteArrayOutputStream()
        var detectedMime = "audio/L16;codec=pcm;rate=24000"
        response.candidates.forEach { candidate ->
            candidate.content.parts.forEach { part ->
                if (part is InlineDataPart && part.inlineData.isNotEmpty()) {
                    if (part.mimeType.isNotBlank()) {
                        detectedMime = part.mimeType
                    }
                    audioStream.write(part.inlineData)
                }
            }
        }

        val rawBytes = audioStream.toByteArray()
        if (rawBytes.isEmpty()) {
            error("مدل صوتی پاسخی برنگرداند. لطفاً دوباره تلاش کنید.")
        }

        val (playableBytes, ext) = PcmWavEncoder.ensurePlayableAudio(rawBytes, detectedMime)
        return SynthesizedAudio(
            bytes = playableBytes,
            extension = ext,
            mimeType = detectedMime
        )
    }

    companion object {
        fun cleanForSpeech(text: String): String =
            text.replace(Regex("[*_`#~>]+"), " ")
                .replace(Regex("\\s+"), " ")
                .trim()

        fun buildClipDownloadList(essentialOnly: Boolean): List<VoiceClipKey> =
            if (essentialOnly) VoiceClipKey.entries.filter { it.isEssential } + VoiceClipKey.WAKE_GREETING
            else VoiceClipKey.entries
    }
}
