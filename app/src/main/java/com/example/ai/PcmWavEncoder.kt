package com.example.ai

import java.nio.ByteBuffer
import java.nio.ByteOrder

/**
 * Wraps raw little-endian 16-bit PCM audio returned by Gemini TTS into a standard RIFF/WAV
 * container playable on all Android API levels (24–37+) and all CPU architectures.
 */
object PcmWavEncoder {
    private val RATE_REGEX = Regex("""rate\s*=\s*(\d+)""", RegexOption.IGNORE_CASE)

    fun parseSampleRate(mimeType: String, defaultRate: Int = 24_000): Int {
        val match = RATE_REGEX.find(mimeType)?.groupValues?.getOrNull(1)?.toIntOrNull()
        return if (match != null && match in 8_000..96_000) match else defaultRate
    }

    fun isAlreadyContainerFormat(mimeType: String, bytes: ByteArray): Boolean {
        val lower = mimeType.lowercase()
        if (lower.contains("wav") || lower.contains("mpeg") || lower.contains("mp3") ||
            lower.contains("ogg") || lower.contains("mp4") || lower.contains("aac") ||
            lower.contains("flac")
        ) {
            return true
        }
        // Check RIFF/WAVE magic header
        if (bytes.size >= 12 &&
            bytes[0] == 'R'.code.toByte() &&
            bytes[1] == 'I'.code.toByte() &&
            bytes[2] == 'F'.code.toByte() &&
            bytes[3] == 'F'.code.toByte() &&
            bytes[8] == 'W'.code.toByte() &&
            bytes[9] == 'A'.code.toByte() &&
            bytes[10] == 'V'.code.toByte() &&
            bytes[11] == 'E'.code.toByte()
        ) {
            return true
        }
        return false
    }

    fun ensurePlayableAudio(rawBytes: ByteArray, mimeType: String): Pair<ByteArray, String> {
        if (isAlreadyContainerFormat(mimeType, rawBytes)) {
            val ext = when {
                mimeType.contains("mpeg", true) || mimeType.contains("mp3", true) -> "mp3"
                mimeType.contains("ogg", true) -> "ogg"
                mimeType.contains("mp4", true) || mimeType.contains("aac", true) -> "m4a"
                else -> "wav"
            }
            return rawBytes to ext
        }
        val sampleRate = parseSampleRate(mimeType)
        return wrapPcm16MonoToWav(rawBytes, sampleRate) to "wav"
    }

    fun wrapPcm16MonoToWav(
        pcmBytes: ByteArray,
        sampleRate: Int = 24_000,
        channels: Int = 1,
        bitsPerSample: Int = 16
    ): ByteArray {
        val byteRate = sampleRate * channels * bitsPerSample / 8
        val blockAlign = (channels * bitsPerSample / 8).toShort()
        val dataSize = pcmBytes.size
        val totalSize = 36 + dataSize

        val buffer = ByteBuffer.allocate(44 + dataSize).order(ByteOrder.LITTLE_ENDIAN)
        // RIFF header
        buffer.put("RIFF".toByteArray(Charsets.US_ASCII))
        buffer.putInt(totalSize)
        buffer.put("WAVE".toByteArray(Charsets.US_ASCII))
        // fmt sub-chunk
        buffer.put("fmt ".toByteArray(Charsets.US_ASCII))
        buffer.putInt(16) // PCM chunk size
        buffer.putShort(1.toShort()) // AudioFormat = 1 (PCM)
        buffer.putShort(channels.toShort())
        buffer.putInt(sampleRate)
        buffer.putInt(byteRate)
        buffer.putShort(blockAlign)
        buffer.putShort(bitsPerSample.toShort())
        // data sub-chunk
        buffer.put("data".toByteArray(Charsets.US_ASCII))
        buffer.putInt(dataSize)
        buffer.put(pcmBytes)
        return buffer.array()
    }
}
