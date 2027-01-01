package com.example.voice

data class VoiceProfile(
    val id: String,
    val name: String,
    val createdAtMillis: Long
)

enum class VoiceClipCategory(val titleFa: String) {
    PHRASE("عبارت‌های اصلی"),
    PERIOD("زمان روز"),
    HOUR_UNIT("اعداد ۱ تا ۱۹ (ساعت و دقیقه)"),
    TENS("دهگان دقیقه")
}

/**
 * Compact 35-clip Persian phrase bank that can pronounce ANY hour and minute (00:00..23:59)
 * plus a personal alarm wake greeting ("صبح بخیر") using a person's recorded voice,
 * with automatic TTS fallback for unrecorded words.
 */
enum class VoiceClipKey(
    val labelFa: String,
    val spokenFa: String,
    val category: VoiceClipCategory,
    val isEssential: Boolean = false
) {
    // Core phrases
    INTRO("الان ساعت", "الان ساعت", VoiceClipCategory.PHRASE, isEssential = true),
    AND("و", "و", VoiceClipCategory.PHRASE, isEssential = true),
    MINUTE("دقیقه", "دقیقه", VoiceClipCategory.PHRASE, isEssential = true),
    EXACT("دقیق", "دقیق", VoiceClipCategory.PHRASE, isEssential = true),
    QUARTER("یک ربع", "یک ربع", VoiceClipCategory.PHRASE, isEssential = true),
    HALF("نیم", "نیم", VoiceClipCategory.PHRASE, isEssential = true),
    WAKE_GREETING("صبح بخیر", "صبح بخیر", VoiceClipCategory.PHRASE, isEssential = false),

    // Day periods
    PERIOD_MORNING("صبح", "صبح", VoiceClipCategory.PERIOD, isEssential = true),
    PERIOD_NOON("ظهر", "ظهر", VoiceClipCategory.PERIOD, isEssential = true),
    PERIOD_AFTERNOON("بعدازظهر", "بعدازظهر", VoiceClipCategory.PERIOD, isEssential = true),
    PERIOD_EVENING("عصر", "عصر", VoiceClipCategory.PERIOD, isEssential = true),
    PERIOD_NIGHT("شب", "شب", VoiceClipCategory.PERIOD, isEssential = true),

    // 1..19 (reused for both 12-hour hours and minutes)
    N_1("یک", "یک", VoiceClipCategory.HOUR_UNIT),
    N_2("دو", "دو", VoiceClipCategory.HOUR_UNIT),
    N_3("سه", "سه", VoiceClipCategory.HOUR_UNIT),
    N_4("چهار", "چهار", VoiceClipCategory.HOUR_UNIT),
    N_5("پنج", "پنج", VoiceClipCategory.HOUR_UNIT),
    N_6("شش", "شش", VoiceClipCategory.HOUR_UNIT),
    N_7("هفت", "هفت", VoiceClipCategory.HOUR_UNIT),
    N_8("هشت", "هشت", VoiceClipCategory.HOUR_UNIT),
    N_9("نه", "نه", VoiceClipCategory.HOUR_UNIT),
    N_10("ده", "ده", VoiceClipCategory.HOUR_UNIT),
    N_11("یازده", "یازده", VoiceClipCategory.HOUR_UNIT),
    N_12("دوازده", "دوازده", VoiceClipCategory.HOUR_UNIT),
    N_13("سیزده", "سیزده", VoiceClipCategory.HOUR_UNIT),
    N_14("چهارده", "چهارده", VoiceClipCategory.HOUR_UNIT),
    N_15("پانزده", "پانزده", VoiceClipCategory.HOUR_UNIT),
    N_16("شانزده", "شانزده", VoiceClipCategory.HOUR_UNIT),
    N_17("هفده", "هفده", VoiceClipCategory.HOUR_UNIT),
    N_18("هجده", "هجده", VoiceClipCategory.HOUR_UNIT),
    N_19("نوزده", "نوزده", VoiceClipCategory.HOUR_UNIT),

    // Tens
    T_20("بیست", "بیست", VoiceClipCategory.TENS),
    T_30("سی", "سی", VoiceClipCategory.TENS),
    T_40("چهل", "چهل", VoiceClipCategory.TENS),
    T_50("پنجاه", "پنجاه", VoiceClipCategory.TENS);

    val fileName: String get() = "${name.lowercase()}.m4a"
    val wavFileName: String get() = "${name.lowercase()}.wav"

    companion object {
        fun fromNumber(n: Int): VoiceClipKey? = when (n) {
            1 -> N_1
            2 -> N_2
            3 -> N_3
            4 -> N_4
            5 -> N_5
            6 -> N_6
            7 -> N_7
            8 -> N_8
            9 -> N_9
            10 -> N_10
            11 -> N_11
            12 -> N_12
            13 -> N_13
            14 -> N_14
            15 -> N_15
            16 -> N_16
            17 -> N_17
            18 -> N_18
            19 -> N_19
            20 -> T_20
            30 -> T_30
            40 -> T_40
            50 -> T_50
            else -> null
        }
    }
}

data class VoiceAssistantUiState(
    val assistantEnabled: Boolean = true,
    val smartQueriesEnabled: Boolean = true,
    val profiles: List<VoiceProfile> = emptyList(),
    val activeProfileId: String = VoiceProfileRepository.DEFAULT_PROFILE_ID,
    val recordedKeys: Set<VoiceClipKey> = emptySet(),
    val recordingKey: VoiceClipKey? = null,
    val playingKey: VoiceClipKey? = null,
    val isSpeakingTime: Boolean = false,
    val isListening: Boolean = false,
    val wakeWordEnabled: Boolean = false,
    val speakOnHourEnabled: Boolean = false,
    val assistantVolume: Float = 1.0f,
    val lastHeardText: String = "",
    val lastSpokenSentence: String = "",
    val statusText: String = "آماده برای صدا زدن دستیار",
    val speechServiceAvailable: Boolean = true
)
