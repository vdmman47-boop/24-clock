package com.example

import android.content.Context
import androidx.test.core.app.ApplicationProvider
import com.example.ai.AiVoicePersona
import com.example.ai.GeminiAssistantService
import com.example.ai.PcmWavEncoder
import com.example.voice.VoiceClipKey
import com.example.voice.VoiceProfileRepository
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import java.io.ByteArrayInputStream
import java.io.ByteArrayOutputStream
import java.nio.ByteBuffer
import java.nio.ByteOrder

@RunWith(RobolectricTestRunner::class)
class SmartAssistantTest {

    @Test
    fun pcmWavEncoder_parsesSampleRateFromMime() {
        assertEquals(24_000, PcmWavEncoder.parseSampleRate("audio/L16;codec=pcm;rate=24000"))
        assertEquals(16_000, PcmWavEncoder.parseSampleRate("audio/pcm; rate=16000"))
        assertEquals(24_000, PcmWavEncoder.parseSampleRate("audio/pcm"))
        assertEquals(24_000, PcmWavEncoder.parseSampleRate("audio/pcm;rate=999999"))
    }

    @Test
    fun pcmWavEncoder_wrapsPcm16MonoToValidWav() {
        val pcm = ByteArray(1000) { (it % 127).toByte() }
        val wav = PcmWavEncoder.wrapPcm16MonoToWav(pcm, sampleRate = 24_000)

        assertEquals(44 + pcm.size, wav.size)
        assertEquals("RIFF", String(wav, 0, 4, Charsets.US_ASCII))
        assertEquals("WAVE", String(wav, 8, 4, Charsets.US_ASCII))
        assertEquals("fmt ", String(wav, 12, 4, Charsets.US_ASCII))
        assertEquals("data", String(wav, 36, 4, Charsets.US_ASCII))

        val buf = ByteBuffer.wrap(wav).order(ByteOrder.LITTLE_ENDIAN)
        assertEquals(36 + pcm.size, buf.getInt(4))
        assertEquals(24_000, buf.getInt(24))
        assertEquals(pcm.size, buf.getInt(40))
    }

    @Test
    fun pcmWavEncoder_detectsExistingContainers() {
        val wav = PcmWavEncoder.wrapPcm16MonoToWav(ByteArray(200), 24_000)
        assertTrue(PcmWavEncoder.isAlreadyContainerFormat("application/octet-stream", wav))
        assertTrue(PcmWavEncoder.isAlreadyContainerFormat("audio/mpeg", ByteArray(10)))
        assertTrue(PcmWavEncoder.isAlreadyContainerFormat("audio/ogg", ByteArray(10)))
        assertFalse(PcmWavEncoder.isAlreadyContainerFormat("audio/L16;codec=pcm;rate=24000", ByteArray(64)))

        val (outBytes, ext) = PcmWavEncoder.ensurePlayableAudio(ByteArray(64), "audio/L16;codec=pcm;rate=24000")
        assertEquals("wav", ext)
        assertEquals(44 + 64, outBytes.size)
    }

    @Test
    fun geminiService_cleansMarkdownForSpeechAndBuildsDownloadLists() {
        val dirty = "### **ساعت** _الان_ `۱۰:۳۰` > صبح بخیر!"
        assertEquals("ساعت الان ۱۰:۳۰ صبح بخیر!", GeminiAssistantService.cleanForSpeech(dirty))

        val essentialList = GeminiAssistantService.buildClipDownloadList(essentialOnly = true)
        assertEquals(12, essentialList.size)
        assertTrue(VoiceClipKey.WAKE_GREETING in essentialList)
        assertTrue(VoiceClipKey.INTRO in essentialList)

        val fullList = GeminiAssistantService.buildClipDownloadList(essentialOnly = false)
        assertEquals(35, fullList.size)
    }

    @Test
    fun voiceProfileRepository_persistsAiPrefsAndHandlesWavClipsAndZipRoundTrip() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val repo = VoiceProfileRepository(context)

        // Default & update preferences
        assertTrue(repo.isSmartAiEnabled())
        assertTrue(repo.isAutoSpeakAiReplies())
        assertEquals(AiVoicePersona.SARA, repo.getSelectedAiPersona())

        repo.setSmartAiEnabled(false)
        repo.setAutoSpeakAiReplies(false)
        repo.setSelectedAiPersona(AiVoicePersona.KAVEH)

        assertFalse(repo.isSmartAiEnabled())
        assertFalse(repo.isAutoSpeakAiReplies())
        assertEquals(AiVoicePersona.KAVEH, repo.getSelectedAiPersona())

        // AI profile creation is idempotent
        val p1 = repo.getOrCreateAiProfile(AiVoicePersona.ARASH)
        val p2 = repo.getOrCreateAiProfile(AiVoicePersona.ARASH)
        assertEquals(p1.id, p2.id)
        assertEquals(AiVoicePersona.ARASH.profileDisplayName, p1.name)

        // Write a valid-sized WAV clip and verify detection
        val wavData = PcmWavEncoder.wrapPcm16MonoToWav(ByteArray(400) { 1 }, 24_000)
        val wavFile = repo.wavClipFile(p1.id, VoiceClipKey.INTRO)
        wavFile.writeBytes(wavData)

        assertTrue(repo.hasClip(p1.id, VoiceClipKey.INTRO))
        assertEquals(wavFile.name, repo.existingClipFile(p1.id, VoiceClipKey.INTRO)?.name)
        assertTrue(VoiceClipKey.INTRO in repo.recordedKeys(p1.id))

        // If user records an .m4a clip for the same key, .m4a takes priority
        val m4aFile = repo.clipFile(p1.id, VoiceClipKey.INTRO)
        m4aFile.writeBytes(ByteArray(400) { 2 })
        assertEquals(m4aFile.name, repo.existingClipFile(p1.id, VoiceClipKey.INTRO)?.name)

        // Write a second WAV-only clip for zip export/import verification
        val wakeWav = repo.wavClipFile(p1.id, VoiceClipKey.WAKE_GREETING)
        wakeWav.writeBytes(wavData)

        val zipOut = ByteArrayOutputStream()
        val exportResult = repo.exportProfileToZip(p1.id, zipOut)
        assertTrue(exportResult.isSuccess)
        assertEquals(2, exportResult.getOrNull())

        val importResult = repo.importProfileFromZip(ByteArrayInputStream(zipOut.toByteArray()))
        assertTrue(importResult.isSuccess)
        val imported = importResult.getOrNull()
        assertNotNull(imported)
        assertTrue(repo.hasClip(imported!!.id, VoiceClipKey.INTRO))
        assertTrue(repo.hasClip(imported.id, VoiceClipKey.WAKE_GREETING))
        assertTrue(repo.existingClipFile(imported.id, VoiceClipKey.WAKE_GREETING)!!.name.endsWith(".wav"))

        // Clean delete removes both .m4a and .wav
        repo.deleteClip(p1.id, VoiceClipKey.INTRO)
        assertFalse(repo.hasClip(p1.id, VoiceClipKey.INTRO))
    }
}
