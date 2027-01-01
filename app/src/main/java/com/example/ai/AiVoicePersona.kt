package com.example.ai

enum class AiVoicePersona(
    val voiceName: String,
    val displayNameFa: String,
    val descriptionFa: String,
    val profileDisplayName: String
) {
    SARA("Kore", "سارا", "گرم، شفاف و طبیعی (زنانه)", "سارا (هوشمند)"),
    ARASH("Puck", "آرش", "روان، صمیمی و پرانرژی (مردانه)", "آرش (هوشمند)"),
    RAHA("Aoede", "رها", "آرام، لطیف و دلنشین (زنانه)", "رها (هوشمند)"),
    KAVEH("Charon", "کاوه", "رسمی، مطمئن و واضح (مردانه)", "کاوه (هوشمند)");

    companion object {
        fun fromVoiceName(name: String?): AiVoicePersona =
            entries.firstOrNull { it.voiceName.equals(name, ignoreCase = true) } ?: SARA
    }
}

data class AiChatMessage(
    val id: String,
    val isUser: Boolean,
    val text: String,
    val timestampMillis: Long = System.currentTimeMillis()
)

sealed interface AiResponseState {
    data object Idle : AiResponseState
    data object Thinking : AiResponseState
    data class Streaming(val partialText: String) : AiResponseState
    data class Speaking(val text: String) : AiResponseState
    data class Error(val message: String) : AiResponseState
}

data class AiVoicePackState(
    val isDownloading: Boolean = false,
    val completedCount: Int = 0,
    val totalCount: Int = 0,
    val currentLabelFa: String = "",
    val lastError: String? = null
)

data class SmartAssistantUiState(
    val smartAiEnabled: Boolean = true,
    val autoSpeakReplies: Boolean = true,
    val selectedPersona: AiVoicePersona = AiVoicePersona.SARA,
    val messages: List<AiChatMessage> = emptyList(),
    val responseState: AiResponseState = AiResponseState.Idle,
    val isSynthesizingSpeech: Boolean = false,
    val speakingMessageId: String? = null,
    val voicePackState: AiVoicePackState = AiVoicePackState()
)
