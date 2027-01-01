package com.example

import android.speech.RecognizerIntent
import android.speech.SpeechRecognizer
import com.example.voice.VoiceAssistantListener
import com.example.voice.VoiceQueryIntent
import com.example.voice.VoiceQueryRouter
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner

@RunWith(RobolectricTestRunner::class)
class SpeechRecognitionTest {

    @Test
    fun buildRecognizerIntent_onlineMode_doesNotForceOffline() {
        val intent = VoiceAssistantListener.buildRecognizerIntent(preferOffline = false)
        assertEquals(RecognizerIntent.ACTION_RECOGNIZE_SPEECH, intent.action)
        assertEquals("fa-IR", intent.getStringExtra(RecognizerIntent.EXTRA_LANGUAGE))
        assertEquals("fa-IR", intent.getStringExtra(RecognizerIntent.EXTRA_LANGUAGE_PREFERENCE))
        assertTrue(intent.getBooleanExtra(RecognizerIntent.EXTRA_PARTIAL_RESULTS, false))
        assertEquals(3, intent.getIntExtra(RecognizerIntent.EXTRA_MAX_RESULTS, 0))
        assertFalse(intent.hasExtra(RecognizerIntent.EXTRA_PREFER_OFFLINE))
        assertEquals(1800L, intent.getLongExtra(RecognizerIntent.EXTRA_SPEECH_INPUT_COMPLETE_SILENCE_LENGTH_MILLIS, 0L))
    }

    @Test
    fun buildRecognizerIntent_offlineMode_setsPreferOffline() {
        val intent = VoiceAssistantListener.buildRecognizerIntent(preferOffline = true)
        assertTrue(intent.getBooleanExtra(RecognizerIntent.EXTRA_PREFER_OFFLINE, false))
        assertEquals("fa-IR", intent.getStringExtra(RecognizerIntent.EXTRA_LANGUAGE))
    }

    @Test
    fun errorClassification_retriesOnlineAndFallsBackProperly() {
        // Offline failures that should trigger online retry
        assertTrue(VoiceAssistantListener.shouldRetryOnlineAfterOfflineError(SpeechRecognizer.ERROR_NO_MATCH))
        assertTrue(VoiceAssistantListener.shouldRetryOnlineAfterOfflineError(SpeechRecognizer.ERROR_CLIENT))
        assertTrue(VoiceAssistantListener.shouldRetryOnlineAfterOfflineError(12)) // ERROR_LANGUAGE_NOT_SUPPORTED
        assertTrue(VoiceAssistantListener.shouldRetryOnlineAfterOfflineError(13)) // ERROR_LANGUAGE_UNAVAILABLE
        assertFalse(VoiceAssistantListener.shouldRetryOnlineAfterOfflineError(SpeechRecognizer.ERROR_INSUFFICIENT_PERMISSIONS))

        // Fatal errors that should stop continuous wake-word loop
        assertTrue(VoiceAssistantListener.isFatalError(SpeechRecognizer.ERROR_INSUFFICIENT_PERMISSIONS))
        assertTrue(VoiceAssistantListener.isFatalError(12))
        assertTrue(VoiceAssistantListener.isFatalError(13))
        assertFalse(VoiceAssistantListener.isFatalError(SpeechRecognizer.ERROR_NO_MATCH))

        // Headless errors that should fall back to Android system voice dialog
        assertTrue(VoiceAssistantListener.shouldFallbackToSystemDialog(SpeechRecognizer.ERROR_CLIENT))
        assertTrue(VoiceAssistantListener.shouldFallbackToSystemDialog(11)) // ERROR_SERVER_DISCONNECTED
        assertTrue(VoiceAssistantListener.shouldFallbackToSystemDialog(12))
        assertTrue(VoiceAssistantListener.shouldFallbackToSystemDialog(13))
        assertFalse(VoiceAssistantListener.shouldFallbackToSystemDialog(SpeechRecognizer.ERROR_NO_MATCH))

        // Recreate poisoned recognizer after sticky errors
        assertTrue(VoiceAssistantListener.shouldRecreateAfterError(SpeechRecognizer.ERROR_RECOGNIZER_BUSY))
        assertTrue(VoiceAssistantListener.shouldRecreateAfterError(SpeechRecognizer.ERROR_CLIENT))
        assertTrue(VoiceAssistantListener.shouldRecreateAfterError(SpeechRecognizer.ERROR_AUDIO))
        assertFalse(VoiceAssistantListener.shouldRecreateAfterError(SpeechRecognizer.ERROR_NO_MATCH))
    }

    @Test
    fun describeError_returnsClearPersianMessagesForAllCodes() {
        val codes = listOf(1, 2, 3, 4, 5, 6, 7, 8, 9, 10, 11, 12, 13, 14)
        codes.forEach { code ->
            val msg = VoiceAssistantListener.describeError(code)
            assertTrue("Error $code should return non-blank Persian message", msg.isNotBlank())
        }
        assertTrue(VoiceAssistantListener.describeError(12).contains("فارسی"))
        assertTrue(VoiceAssistantListener.describeError(13).contains("فارسی"))
        assertTrue(VoiceAssistantListener.describeError(9).contains("میکروفون"))
        assertTrue(VoiceAssistantListener.describeError(2).contains("اینترنت"))
    }

    @Test
    fun normalizePersian_stripsDiacriticsAndTatweelAndMatchesTrigger() {
        val noisy = "  سَاعَتـِ\u200C  چَنْده؟  "
        assertEquals("ساعت چنده؟", VoiceQueryRouter.normalizePersian(noisy))
        assertEquals(VoiceQueryIntent.TIME, VoiceQueryRouter.classify(noisy))
    }
}
