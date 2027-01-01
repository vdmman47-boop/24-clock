package com.example.voice

import android.content.Context
import com.example.ai.AiVoicePersona
import org.json.JSONArray
import org.json.JSONObject
import java.io.File
import java.io.InputStream
import java.io.OutputStream
import java.util.UUID
import java.util.zip.ZipEntry
import java.util.zip.ZipInputStream
import java.util.zip.ZipOutputStream

/**
 * Local storage for multiple named person voice profiles and their recorded Persian time clips.
 * Zero network calls, zero accounts — all recordings stay privately inside app internal storage.
 */
class VoiceProfileRepository(private val context: Context) {
    private val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
    private val rootDir = File(context.filesDir, VOICE_DIR_NAME).apply { mkdirs() }

    fun loadProfiles(): List<VoiceProfile> {
        val raw = prefs.getString(KEY_PROFILES_JSON, null)
        val parsed = if (raw.isNullOrBlank()) emptyList() else parseProfilesJson(raw)
        if (parsed.isEmpty()) {
            val defaultProfile = VoiceProfile(
                id = DEFAULT_PROFILE_ID,
                name = "خودم",
                createdAtMillis = System.currentTimeMillis()
            )
            saveProfiles(listOf(defaultProfile))
            setActiveProfileId(defaultProfile.id)
            return listOf(defaultProfile)
        }
        return parsed
    }

    fun getActiveProfileId(): String {
        val profiles = loadProfiles()
        val savedId = prefs.getString(KEY_ACTIVE_PROFILE_ID, null)
        return if (savedId != null && profiles.any { it.id == savedId }) {
            savedId
        } else {
            val fallback = profiles.first().id
            setActiveProfileId(fallback)
            fallback
        }
    }

    fun setActiveProfileId(profileId: String) {
        prefs.edit().putString(KEY_ACTIVE_PROFILE_ID, profileId).commit()
    }

    fun getActiveProfile(): VoiceProfile {
        val profiles = loadProfiles()
        val activeId = getActiveProfileId()
        return profiles.firstOrNull { it.id == activeId } ?: profiles.first()
    }

    fun createProfile(rawName: String): VoiceProfile? {
        val name = rawName.trim()
        if (name.isEmpty()) return null
        val profiles = loadProfiles()
        val newProfile = VoiceProfile(
            id = "vp_${UUID.randomUUID().toString().take(8)}",
            name = name.take(24),
            createdAtMillis = System.currentTimeMillis()
        )
        profileDir(newProfile.id).mkdirs()
        saveProfiles(profiles + newProfile)
        setActiveProfileId(newProfile.id)
        return newProfile
    }

    fun renameProfile(profileId: String, rawName: String): Boolean {
        val name = rawName.trim().take(24)
        if (name.isEmpty()) return false
        val profiles = loadProfiles()
        if (profiles.none { it.id == profileId }) return false
        val updated = profiles.map { if (it.id == profileId) it.copy(name = name) else it }
        saveProfiles(updated)
        return true
    }

    fun deleteProfile(profileId: String): Boolean {
        val profiles = loadProfiles()
        if (profiles.size <= 1) return false
        val remaining = profiles.filterNot { it.id == profileId }
        if (remaining.size == profiles.size) return false
        runCatching { profileDir(profileId).deleteRecursively() }
        saveProfiles(remaining)
        if (getActiveProfileId() == profileId) {
            setActiveProfileId(remaining.first().id)
        }
        return true
    }

    fun isAssistantEnabled(): Boolean = prefs.getBoolean(KEY_ASSISTANT_ENABLED, true)

    fun setAssistantEnabled(enabled: Boolean) {
        prefs.edit().putBoolean(KEY_ASSISTANT_ENABLED, enabled).commit()
    }

    fun isSmartQueriesEnabled(): Boolean = prefs.getBoolean(KEY_SMART_QUERIES_ENABLED, true)

    fun setSmartQueriesEnabled(enabled: Boolean) {
        prefs.edit().putBoolean(KEY_SMART_QUERIES_ENABLED, enabled).commit()
    }

    fun isWakeWordEnabled(): Boolean = prefs.getBoolean(KEY_WAKE_WORD_ENABLED, false)

    fun setWakeWordEnabled(enabled: Boolean) {
        prefs.edit().putBoolean(KEY_WAKE_WORD_ENABLED, enabled).commit()
    }

    fun isSpeakOnHourEnabled(): Boolean = prefs.getBoolean(KEY_SPEAK_ON_HOUR, false)

    fun setSpeakOnHourEnabled(enabled: Boolean) {
        prefs.edit().putBoolean(KEY_SPEAK_ON_HOUR, enabled).commit()
    }

    fun getAssistantVolume(): Float = prefs.getFloat(KEY_ASSISTANT_VOLUME, 1.0f).coerceIn(0.1f, 1.0f)

    fun setAssistantVolume(volume: Float) {
        prefs.edit().putFloat(KEY_ASSISTANT_VOLUME, volume.coerceIn(0.1f, 1.0f)).commit()
    }

    fun isSmartAiEnabled(): Boolean = prefs.getBoolean(KEY_SMART_AI_ENABLED, true)

    fun setSmartAiEnabled(enabled: Boolean) {
        prefs.edit().putBoolean(KEY_SMART_AI_ENABLED, enabled).commit()
    }

    fun isAutoSpeakAiReplies(): Boolean = prefs.getBoolean(KEY_AUTO_SPEAK_AI, true)

    fun setAutoSpeakAiReplies(enabled: Boolean) {
        prefs.edit().putBoolean(KEY_AUTO_SPEAK_AI, enabled).commit()
    }

    fun getSelectedAiPersona(): AiVoicePersona =
        AiVoicePersona.fromVoiceName(prefs.getString(KEY_AI_VOICE_PERSONA, AiVoicePersona.SARA.voiceName))

    fun setSelectedAiPersona(persona: AiVoicePersona) {
        prefs.edit().putString(KEY_AI_VOICE_PERSONA, persona.voiceName).commit()
    }

    fun getOrCreateAiProfile(persona: AiVoicePersona): VoiceProfile {
        val targetId = "ai_${persona.voiceName.lowercase()}"
        val profiles = loadProfiles()
        val existing = profiles.firstOrNull { it.id == targetId }
        if (existing != null) {
            profileDir(existing.id).mkdirs()
            setActiveProfileId(existing.id)
            return existing
        }
        val created = VoiceProfile(
            id = targetId,
            name = persona.profileDisplayName,
            createdAtMillis = System.currentTimeMillis()
        )
        profileDir(created.id).mkdirs()
        saveProfiles(profiles + created)
        setActiveProfileId(created.id)
        return created
    }

    /**
     * Exports a voice profile's metadata + all recorded .m4a clips to a local .zip stream (100% offline).
     * Returns the number of audio clips exported.
     */
    fun exportProfileToZip(profileId: String, outputStream: OutputStream): Result<Int> = runCatching {
        val profile = loadProfiles().firstOrNull { it.id == profileId }
            ?: error("پروفایل پیدا نشد")
        var clipCount = 0
        ZipOutputStream(outputStream.buffered()).use { zos ->
            val metaBytes = JSONObject()
                .put("version", 1)
                .put("name", profile.name)
                .put("created", profile.createdAtMillis)
                .toString()
                .toByteArray(Charsets.UTF_8)
            zos.putNextEntry(ZipEntry(ZIP_META_ENTRY))
            zos.write(metaBytes)
            zos.closeEntry()

            VoiceClipKey.entries.forEach { key ->
                val f = existingClipFile(profile.id, key)
                if (f != null) {
                    zos.putNextEntry(ZipEntry(f.name))
                    f.inputStream().use { it.copyTo(zos) }
                    zos.closeEntry()
                    clipCount++
                }
            }
            zos.finish()
        }
        clipCount
    }

    /**
     * Imports a voice profile backup .zip into a brand-new local profile.
     * Strictly whitelists entry names (Zip-Slip safe) and enforces per-file size limits.
     */
    fun importProfileFromZip(inputStream: InputStream): Result<VoiceProfile> = runCatching {
        val allowedClipNames = buildSet {
            VoiceClipKey.entries.forEach {
                add(it.fileName)
                add(it.wavFileName)
            }
        }
        var importedName: String? = null
        val tempDir = File(context.cacheDir, "vp_import_${UUID.randomUUID().toString().take(8)}").apply { mkdirs() }
        var copiedClips = 0

        try {
            ZipInputStream(inputStream.buffered()).use { zis ->
                var entry = zis.nextEntry
                while (entry != null) {
                    val entryName = entry.name.substringAfterLast('/').substringAfterLast('\\')
                    if (!entry.isDirectory) {
                        when {
                            entryName == ZIP_META_ENTRY -> {
                                val bytes = readBounded(zis, MAX_META_BYTES)
                                val obj = JSONObject(String(bytes, Charsets.UTF_8))
                                importedName = obj.optString("name").trim().take(24).ifEmpty { null }
                            }
                            allowedClipNames.contains(entryName) -> {
                                val outFile = File(tempDir, entryName)
                                val bytes = readBounded(zis, MAX_CLIP_BYTES)
                                if (bytes.size > MIN_VALID_AUDIO_BYTES) {
                                    outFile.writeBytes(bytes)
                                    copiedClips++
                                }
                            }
                        }
                    }
                    zis.closeEntry()
                    entry = zis.nextEntry
                }
            }

            if (copiedClips == 0) {
                error("فایل صوتی معتبری در بکاپ پیدا نشد.")
            }

            val profileName = importedName ?: "صدای بازیابی‌شده"
            val newProfile = createProfile(profileName) ?: error("ساخت پروفایل ناموفق بود.")
            val targetDir = profileDir(newProfile.id).apply { mkdirs() }
            tempDir.listFiles()?.forEach { file ->
                if (allowedClipNames.contains(file.name)) {
                    file.copyTo(File(targetDir, file.name), overwrite = true)
                }
            }
            newProfile
        } finally {
            runCatching { tempDir.deleteRecursively() }
        }
    }

    private fun readBounded(input: InputStream, maxBytes: Int): ByteArray {
        val out = java.io.ByteArrayOutputStream()
        val buf = ByteArray(4096)
        var total = 0
        while (true) {
            val read = input.read(buf)
            if (read <= 0) break
            total += read
            if (total > maxBytes) error("حجم فایل بکاپ بیش از حد مجاز است.")
            out.write(buf, 0, read)
        }
        return out.toByteArray()
    }

    fun profileDir(profileId: String): File = File(rootDir, sanitizeId(profileId))

    fun clipFile(profileId: String, key: VoiceClipKey): File {
        val dir = profileDir(profileId).apply { mkdirs() }
        return File(dir, key.fileName)
    }

    fun wavClipFile(profileId: String, key: VoiceClipKey): File {
        val dir = profileDir(profileId).apply { mkdirs() }
        return File(dir, key.wavFileName)
    }

    fun existingClipFile(profileId: String, key: VoiceClipKey): File? {
        val dir = File(rootDir, sanitizeId(profileId))
        if (!dir.exists()) return null
        val m4a = File(dir, key.fileName)
        if (m4a.exists() && m4a.length() > MIN_VALID_AUDIO_BYTES) return m4a
        val wav = File(dir, key.wavFileName)
        if (wav.exists() && wav.length() > MIN_VALID_AUDIO_BYTES) return wav
        return null
    }

    fun hasClip(profileId: String, key: VoiceClipKey): Boolean =
        existingClipFile(profileId, key) != null

    fun recordedKeys(profileId: String): Set<VoiceClipKey> {
        val dir = File(rootDir, sanitizeId(profileId))
        if (!dir.exists()) return emptySet()
        return VoiceClipKey.entries.filter { key ->
            existingClipFile(profileId, key) != null
        }.toSet()
    }

    fun deleteClip(profileId: String, key: VoiceClipKey) {
        val dir = profileDir(profileId)
        runCatching { File(dir, key.fileName).takeIf { it.exists() }?.delete() }
        runCatching { File(dir, key.wavFileName).takeIf { it.exists() }?.delete() }
    }

    private fun saveProfiles(profiles: List<VoiceProfile>) {
        prefs.edit().putString(KEY_PROFILES_JSON, encodeProfilesJson(profiles)).commit()
    }

    private fun sanitizeId(id: String): String =
        id.replace(Regex("[^a-zA-Z0-9_-]"), "_").ifBlank { DEFAULT_PROFILE_ID }

    companion object {
        const val DEFAULT_PROFILE_ID = "default_me"
        private const val PREFS_NAME = "saat24_voice_prefs"
        private const val VOICE_DIR_NAME = "voice_profiles"
        private const val KEY_PROFILES_JSON = "profiles_json"
        private const val KEY_ACTIVE_PROFILE_ID = "active_profile_id"
        private const val KEY_ASSISTANT_ENABLED = "assistant_enabled"
        private const val KEY_SMART_QUERIES_ENABLED = "smart_queries_enabled"
        private const val KEY_WAKE_WORD_ENABLED = "wake_word_enabled"
        private const val KEY_SPEAK_ON_HOUR = "speak_on_hour_enabled"
        private const val KEY_ASSISTANT_VOLUME = "assistant_volume"
        private const val KEY_SMART_AI_ENABLED = "smart_ai_enabled"
        private const val KEY_AUTO_SPEAK_AI = "auto_speak_ai_replies"
        private const val KEY_AI_VOICE_PERSONA = "ai_voice_persona"
        private const val MIN_VALID_AUDIO_BYTES = 200L
        private const val ZIP_META_ENTRY = "profile.json"
        private const val MAX_META_BYTES = 8 * 1024
        private const val MAX_CLIP_BYTES = 2 * 1024 * 1024

        fun encodeProfilesJson(profiles: List<VoiceProfile>): String {
            val arr = JSONArray()
            profiles.forEach { p ->
                arr.put(
                    JSONObject()
                        .put("id", p.id)
                        .put("name", p.name)
                        .put("created", p.createdAtMillis)
                )
            }
            return arr.toString()
        }

        fun parseProfilesJson(json: String): List<VoiceProfile> = runCatching {
            val arr = JSONArray(json)
            buildList {
                for (i in 0 until arr.length()) {
                    val obj = arr.getJSONObject(i)
                    val id = obj.optString("id").trim()
                    val name = obj.optString("name").trim()
                    if (id.isNotEmpty() && name.isNotEmpty()) {
                        add(
                            VoiceProfile(
                                id = id,
                                name = name,
                                createdAtMillis = obj.optLong("created", 0L)
                            )
                        )
                    }
                }
            }
        }.getOrDefault(emptyList())
    }
}
