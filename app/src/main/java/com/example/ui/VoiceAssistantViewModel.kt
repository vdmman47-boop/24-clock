package com.example.ui

import android.app.Application
import android.content.Intent
import android.net.Uri
import android.util.Log
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.ai.AiAudioPlayer
import com.example.ai.AiChatMessage
import com.example.ai.AiResponseState
import com.example.ai.AiVoicePackState
import com.example.ai.AiVoicePersona
import com.example.ai.GeminiAssistantService
import com.example.ai.SmartAssistantUiState
import com.example.model.AlarmItem
import com.example.model.WorldZone
import com.example.voice.PersianTimeSpeaker
import com.example.voice.VoiceAssistantListener
import com.example.voice.VoiceAssistantUiState
import com.example.voice.VoiceClipKey
import com.example.voice.VoiceProfileRepository
import com.example.voice.VoiceQueryIntent
import com.example.voice.VoiceQueryRouter
import com.example.voice.VoiceRecorderHelper
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.TimeoutCancellationException
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.util.UUID

class VoiceAssistantViewModel(application: Application) : AndroidViewModel(application) {
    private val appContext = application.applicationContext
    private val repository = VoiceProfileRepository(appContext)
    private val recorder = VoiceRecorderHelper(appContext)
    private val speaker = PersianTimeSpeaker(appContext)
    private val geminiService = GeminiAssistantService()
    private val aiAudioPlayer = AiAudioPlayer(appContext)

    private var activeChatJob: Job? = null
    private var activeTtsJob: Job? = null
    private var activeDownloadJob: Job? = null

    private val _events = MutableSharedFlow<String>(extraBufferCapacity = 4)
    val events: SharedFlow<String> = _events.asSharedFlow()

    private val _voiceDialogRequests = MutableSharedFlow<Intent>(extraBufferCapacity = 2)
    val voiceDialogRequests: SharedFlow<Intent> = _voiceDialogRequests.asSharedFlow()

    private val _smartState = MutableStateFlow(
        SmartAssistantUiState(
            smartAiEnabled = repository.isSmartAiEnabled(),
            autoSpeakReplies = repository.isAutoSpeakAiReplies(),
            selectedPersona = repository.getSelectedAiPersona()
        )
    )
    val smartState: StateFlow<SmartAssistantUiState> = _smartState.asStateFlow()

    private var currentZones: List<WorldZone> = emptyList()
    private var currentAlarms: List<AlarmItem> = emptyList()

    fun updateZones(zones: List<WorldZone>) {
        currentZones = zones
    }

    fun updateAlarms(alarms: List<AlarmItem>) {
        currentAlarms = alarms
    }

    private val listener = VoiceAssistantListener(
        context = appContext,
        preferOfflineProvider = { !_smartState.value.smartAiEnabled },
        smartQueriesEnabledProvider = { _uiState.value.smartQueriesEnabled },
        onListeningChanged = { listening ->
            val smartOn = _smartState.value.smartAiEnabled
            _uiState.update { state ->
                state.copy(
                    isListening = listening,
                    statusText = when {
                        !state.assistantEnabled -> "دستیار صوتی غیرفعال است"
                        listening && state.wakeWordEnabled ->
                            if (smartOn) "در حال گوش دادن… بگویید «ساعت»، «تاریخ» یا «بازار»"
                            else "در حال گوش دادن آفلاین… بگویید «ساعت»، «تاریخ» یا «بازار»"
                        listening ->
                            if (smartOn) "گوش می‌دهم… هر سؤالی به فارسی بپرسید"
                            else "گوش می‌دهم… بپرسید «ساعت چنده؟» یا «بازار لندن بازه؟»"
                        state.isSpeakingTime -> state.lastSpokenSentence.ifBlank { "در حال پاسخ…" }
                        else ->
                            if (smartOn) "آماده برای صدا زدن دستیار هوشمند"
                            else "آماده برای صدا زدن دستیار (آفلاین)"
                    }
                )
            }
        },
        onTranscript = { text ->
            _uiState.update { it.copy(lastHeardText = text) }
        },
        onTimeRequested = { heard ->
            _uiState.update { it.copy(lastHeardText = heard) }
            handleVoiceQuery(heard)
        },
        onErrorMessage = { msg ->
            _uiState.update { it.copy(statusText = msg) }
            _events.tryEmit(msg)
        },
        onContinuousModeStopped = {
            repository.setWakeWordEnabled(false)
            _uiState.update { it.copy(wakeWordEnabled = false, isListening = false) }
        },
        onFallbackToSystemDialog = { intent ->
            _voiceDialogRequests.tryEmit(intent)
        }
    )

    private val _uiState = MutableStateFlow(loadInitialState())
    val uiState: StateFlow<VoiceAssistantUiState> = _uiState.asStateFlow()

    private fun loadInitialState(): VoiceAssistantUiState {
        val assistantOn = repository.isAssistantEnabled()
        val profiles = repository.loadProfiles()
        val activeId = repository.getActiveProfileId()
        return VoiceAssistantUiState(
            assistantEnabled = assistantOn,
            smartQueriesEnabled = repository.isSmartQueriesEnabled(),
            profiles = profiles,
            activeProfileId = activeId,
            recordedKeys = repository.recordedKeys(activeId),
            wakeWordEnabled = assistantOn && repository.isWakeWordEnabled(),
            speakOnHourEnabled = repository.isSpeakOnHourEnabled(),
            assistantVolume = repository.getAssistantVolume(),
            speechServiceAvailable = listener.isAvailable(),
            statusText = when {
                !assistantOn -> "دستیار صوتی غیرفعال است"
                listener.isAvailable() -> "آماده برای صدا زدن دستیار (آفلاین)"
                else -> "سرویس تشخیص گفتار یافت نشد؛ دکمه‌های پاسخ همچنان فعال‌اند"
            }
        )
    }

    fun selectProfile(profileId: String) {
        stopAllAudio()
        repository.setActiveProfileId(profileId)
        _uiState.update {
            it.copy(
                activeProfileId = profileId,
                recordedKeys = repository.recordedKeys(profileId),
                recordingKey = null,
                playingKey = null
            )
        }
    }

    fun createProfile(name: String) {
        val created = repository.createProfile(name) ?: return
        stopAllAudio()
        _uiState.update {
            it.copy(
                profiles = repository.loadProfiles(),
                activeProfileId = created.id,
                recordedKeys = emptySet()
            )
        }
        _events.tryEmit("پروفایل صدای «${created.name}» ساخته شد.")
    }

    fun renameProfile(profileId: String, newName: String) {
        if (repository.renameProfile(profileId, newName)) {
            _uiState.update { it.copy(profiles = repository.loadProfiles()) }
            _events.tryEmit("نام پروفایل به‌روزرسانی شد.")
        }
    }

    fun deleteProfile(profileId: String) {
        if (repository.deleteProfile(profileId)) {
            stopAllAudio()
            val activeId = repository.getActiveProfileId()
            _uiState.update {
                it.copy(
                    profiles = repository.loadProfiles(),
                    activeProfileId = activeId,
                    recordedKeys = repository.recordedKeys(activeId)
                )
            }
            _events.tryEmit("پروفایل حذف شد.")
        } else {
            _events.tryEmit("حداقل یک پروفایل صدا باید باقی بماند.")
        }
    }

    fun startRecordingClip(key: VoiceClipKey) {
        listener.pauseTemporarily()
        speaker.stop()
        val profileId = _uiState.value.activeProfileId
        val target = repository.clipFile(profileId, key)
        val result = recorder.startRecording(target)
        if (result.isSuccess) {
            _uiState.update {
                it.copy(
                    recordingKey = key,
                    playingKey = null,
                    isSpeakingTime = false,
                    statusText = "در حال ضبط «${key.labelFa}»… پس از پایان روی توقف بزنید"
                )
            }
        } else {
            _uiState.update { it.copy(recordingKey = null, statusText = "خطا در دسترسی به میکروفون.") }
            _events.tryEmit("خطا در شروع ضبط صدا.")
            listener.resumeIfContinuous()
        }
    }

    fun stopRecordingClip(save: Boolean = true) {
        val currentKey = _uiState.value.recordingKey ?: return
        val saved = recorder.stopRecording(save = save).getOrDefault(false)
        val profileId = _uiState.value.activeProfileId
        _uiState.update {
            it.copy(
                recordingKey = null,
                recordedKeys = repository.recordedKeys(profileId),
                statusText = if (saved) "صدای «${currentKey.labelFa}» ذخیره شد." else "ضبط لغو شد."
            )
        }
        if (saved) {
            _events.tryEmit("صدای «${currentKey.labelFa}» با موفقیت ذخیره شد.")
        }
        listener.resumeIfContinuous()
    }

    fun playClip(key: VoiceClipKey) {
        val state = _uiState.value
        if (state.recordingKey != null) return
        if (state.playingKey == key) {
            recorder.stopPlayback()
            _uiState.update { it.copy(playingKey = null) }
            listener.resumeIfContinuous()
            return
        }
        listener.pauseTemporarily()
        speaker.stop()
        val file = repository.existingClipFile(state.activeProfileId, key) ?: return
        _uiState.update { it.copy(playingKey = key, isSpeakingTime = false) }
        val started = recorder.playFile(file) {
            _uiState.update { it.copy(playingKey = null) }
            listener.resumeIfContinuous()
        }
        if (!started) {
            _uiState.update { it.copy(playingKey = null) }
            listener.resumeIfContinuous()
        }
    }

    fun deleteClip(key: VoiceClipKey) {
        val profileId = _uiState.value.activeProfileId
        if (_uiState.value.playingKey == key) {
            recorder.stopPlayback()
        }
        repository.deleteClip(profileId, key)
        _uiState.update {
            it.copy(
                playingKey = if (it.playingKey == key) null else it.playingKey,
                recordedKeys = repository.recordedKeys(profileId)
            )
        }
        _events.tryEmit("فایل صوتی «${key.labelFa}» حذف شد.")
    }

    fun handleVoiceQuery(transcript: String) {
        if (!_uiState.value.assistantEnabled) {
            _events.tryEmit("دستیار صوتی غیرفعال است؛ ابتدا آن را روشن کنید.")
            return
        }
        if (_smartState.value.smartAiEnabled) {
            askSmartAssistant(transcript)
            return
        }
        when (VoiceQueryRouter.classify(transcript, _uiState.value.smartQueriesEnabled)) {
            VoiceQueryIntent.DATE -> speakDateNow()
            VoiceQueryIntent.MARKET -> speakMarketStatusNow(transcript)
            else -> speakCurrentTimeNow()
        }
    }

    // ---- Smart Gemini AI & Neural Persian TTS ----

    fun setSmartAiEnabled(enabled: Boolean) {
        repository.setSmartAiEnabled(enabled)
        if (!enabled) {
            activeChatJob?.cancel()
            activeTtsJob?.cancel()
            aiAudioPlayer.stop()
        }
        _smartState.update {
            it.copy(
                smartAiEnabled = enabled,
                responseState = if (enabled) it.responseState else AiResponseState.Idle,
                isSynthesizingSpeech = false,
                speakingMessageId = null
            )
        }
        _events.tryEmit(
            if (enabled) "حالت هوشمند Gemini فعال شد."
            else "حالت هوشمند خاموش شد؛ دستیار روی حالت آفلاین است."
        )
    }

    fun setAutoSpeakAiReplies(enabled: Boolean) {
        repository.setAutoSpeakAiReplies(enabled)
        _smartState.update { it.copy(autoSpeakReplies = enabled) }
    }

    fun selectAiPersona(persona: AiVoicePersona) {
        repository.setSelectedAiPersona(persona)
        _smartState.update { it.copy(selectedPersona = persona) }
    }

    fun clearAiChat() {
        activeChatJob?.cancel()
        stopAiSpeech()
        _smartState.update {
            it.copy(
                messages = emptyList(),
                responseState = AiResponseState.Idle
            )
        }
    }

    fun askSmartAssistant(rawQuestion: String) {
        val question = rawQuestion.trim()
        if (question.isEmpty()) return
        if (!_uiState.value.assistantEnabled) {
            _events.tryEmit("دستیار صوتی غیرفعال است؛ ابتدا آن را روشن کنید.")
            return
        }
        if (!_smartState.value.smartAiEnabled) {
            handleVoiceQuery(question)
            return
        }

        stopAiSpeech()
        speaker.stop()
        recorder.stopPlayback()
        listener.pauseTemporarily()
        activeChatJob?.cancel()

        val priorHistory = _smartState.value.messages
        val userMsg = AiChatMessage(
            id = "u_${UUID.randomUUID()}",
            isUser = true,
            text = question
        )
        _smartState.update {
            it.copy(
                messages = priorHistory + userMsg,
                responseState = AiResponseState.Thinking
            )
        }
        _uiState.update { it.copy(statusText = "در حال فکر کردن…") }

        val contextualPrompt = geminiService.buildLiveContextPrompt(
            userMessage = question,
            epochMillis = System.currentTimeMillis(),
            zones = currentZones,
            alarms = currentAlarms
        )

        activeChatJob = viewModelScope.launch {
            try {
                val fullReply = geminiService.streamReply(
                    history = priorHistory,
                    contextualPrompt = contextualPrompt,
                    onPartialText = { partial ->
                        _smartState.update { state ->
                            state.copy(responseState = AiResponseState.Streaming(partial))
                        }
                    }
                )
                if (fullReply.isBlank()) {
                    val emptyMsg = "پاسخ خالی دریافت شد. لطفاً دوباره امتحان کنید."
                    _smartState.update { it.copy(responseState = AiResponseState.Error(emptyMsg)) }
                    _uiState.update { it.copy(statusText = emptyMsg) }
                    return@launch
                }

                val aiMsg = AiChatMessage(
                    id = "m_${UUID.randomUUID()}",
                    isUser = false,
                    text = fullReply
                )
                _smartState.update {
                    it.copy(
                        messages = it.messages + aiMsg,
                        responseState = AiResponseState.Idle
                    )
                }
                _uiState.update {
                    it.copy(
                        lastSpokenSentence = fullReply,
                        statusText = fullReply
                    )
                }

                if (_smartState.value.autoSpeakReplies) {
                    speakAiMessage(aiMsg.id, fullReply)
                } else {
                    if (_uiState.value.assistantEnabled) listener.resumeIfContinuous()
                }
            } catch (e: TimeoutCancellationException) {
                Log.e(TAG_VOICE_VM, "Gemini chat timed out", e)
                val errText = "پاسخ‌دهی زمان‌بر شد. اتصال اینترنت را بررسی کرده و دوباره تلاش کنید."
                _smartState.update { it.copy(responseState = AiResponseState.Error(errText)) }
                _uiState.update { it.copy(statusText = errText) }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.e(TAG_VOICE_VM, "Gemini chat failed", e)
                val errText = e.localizedMessage?.takeIf { it.isNotBlank() }
                    ?: "خطا در ارتباط با هوش مصنوعی."
                _smartState.update { it.copy(responseState = AiResponseState.Error(errText)) }
                _uiState.update { it.copy(statusText = errText) }
            }
        }
    }

    fun previewAiPersona(persona: AiVoicePersona) {
        selectAiPersona(persona)
        val greeting = "سلام! من ${persona.displayNameFa} هستم، دستیار هوشمند ساعت ۲۴. در چه موردی کمکتان کنم؟"
        speakAiMessage(messageId = "preview_${persona.voiceName}", text = greeting)
    }

    fun speakAiMessage(messageId: String, text: String) {
        if (_smartState.value.speakingMessageId == messageId) {
            stopAiSpeech()
            return
        }
        stopAiSpeech()
        speaker.stop()
        recorder.stopPlayback()
        listener.pauseTemporarily()

        val persona = _smartState.value.selectedPersona
        _smartState.update {
            it.copy(
                isSynthesizingSpeech = true,
                speakingMessageId = messageId,
                responseState = AiResponseState.Speaking(text)
            )
        }
        _uiState.update { it.copy(isSpeakingTime = true) }

        activeTtsJob = viewModelScope.launch {
            try {
                val audio = geminiService.synthesizePersianSpeech(
                    textToSpeak = text,
                    persona = persona,
                    isSingleClipWord = false
                )
                _smartState.update { it.copy(isSynthesizingSpeech = false) }
                aiAudioPlayer.playBytes(
                    audioBytes = audio.bytes,
                    extension = audio.extension,
                    volume = _uiState.value.assistantVolume,
                    onComplete = {
                        _smartState.update {
                            it.copy(
                                isSynthesizingSpeech = false,
                                speakingMessageId = null,
                                responseState = if (it.responseState is AiResponseState.Speaking) AiResponseState.Idle else it.responseState
                            )
                        }
                        _uiState.update { it.copy(isSpeakingTime = false) }
                        if (_uiState.value.assistantEnabled) listener.resumeIfContinuous()
                    },
                    onError = { err ->
                        Log.e(TAG_VOICE_VM, "AI audio playback failed", err)
                        fallbackSpeakWithSystemTts(text, err.localizedMessage ?: "خطا در پخش صوتی.")
                    }
                )
            } catch (e: TimeoutCancellationException) {
                Log.e(TAG_VOICE_VM, "Gemini TTS timed out", e)
                fallbackSpeakWithSystemTts(text, "تولید صدای هوشمند زمان‌بر شد؛ از صدای فارسی گوشی استفاده شد.")
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.e(TAG_VOICE_VM, "Gemini TTS failed", e)
                fallbackSpeakWithSystemTts(text, e.localizedMessage ?: "تولید صدای هوشمند ناموفق بود.")
            }
        }
    }

    private fun fallbackSpeakWithSystemTts(text: String, note: String) {
        _smartState.update {
            it.copy(
                isSynthesizingSpeech = false,
                speakingMessageId = null,
                responseState = AiResponseState.Error(note)
            )
        }
        _events.tryEmit(note)
        speaker.speakText(
            sentence = GeminiAssistantService.cleanForSpeech(text),
            onComplete = {
                _uiState.update { it.copy(isSpeakingTime = false) }
                if (_uiState.value.assistantEnabled) listener.resumeIfContinuous()
            }
        )
    }

    fun stopAiSpeech() {
        activeTtsJob?.cancel()
        activeTtsJob = null
        aiAudioPlayer.stop()
        _smartState.update {
            it.copy(
                isSynthesizingSpeech = false,
                speakingMessageId = null,
                responseState = if (it.responseState is AiResponseState.Speaking) AiResponseState.Idle else it.responseState
            )
        }
        _uiState.update { it.copy(isSpeakingTime = false) }
    }

    fun downloadAiVoicePack(essentialOnly: Boolean) {
        if (_smartState.value.voicePackState.isDownloading) return
        val persona = _smartState.value.selectedPersona
        val keys = GeminiAssistantService.buildClipDownloadList(essentialOnly)
        val profile = repository.getOrCreateAiProfile(persona)
        selectProfile(profile.id)

        _smartState.update {
            it.copy(
                voicePackState = AiVoicePackState(
                    isDownloading = true,
                    completedCount = 0,
                    totalCount = keys.size,
                    currentLabelFa = keys.firstOrNull()?.labelFa.orEmpty(),
                    lastError = null
                )
            )
        }

        activeDownloadJob = viewModelScope.launch {
            var completed = 0
            try {
                for (key in keys) {
                    _smartState.update {
                        it.copy(
                            voicePackState = it.voicePackState.copy(
                                completedCount = completed,
                                currentLabelFa = key.labelFa
                            )
                        )
                    }
                    val audio = geminiService.synthesizePersianSpeech(
                        textToSpeak = key.spokenFa,
                        persona = persona,
                        isSingleClipWord = true
                    )
                    withContext(Dispatchers.IO) {
                        val outFile = repository.wavClipFile(profile.id, key)
                        outFile.writeBytes(audio.bytes)
                    }
                    completed++
                    _uiState.update {
                        it.copy(
                            profiles = repository.loadProfiles(),
                            activeProfileId = profile.id,
                            recordedKeys = repository.recordedKeys(profile.id)
                        )
                    }
                }
                _smartState.update {
                    it.copy(
                        voicePackState = AiVoicePackState(
                            isDownloading = false,
                            completedCount = completed,
                            totalCount = keys.size,
                            currentLabelFa = "تکمیل شد",
                            lastError = null
                        )
                    )
                }
                _events.tryEmit("بسته صدای «${persona.displayNameFa}» دانلود و ذخیره شد ($completed کلمه).")
            } catch (e: CancellationException) {
                _smartState.update {
                    it.copy(
                        voicePackState = AiVoicePackState(
                            isDownloading = false,
                            completedCount = completed,
                            totalCount = keys.size,
                            currentLabelFa = "متوقف شد"
                        )
                    )
                }
                throw e
            } catch (e: Exception) {
                Log.e(TAG_VOICE_VM, "Voice pack download failed at $completed/${keys.size}", e)
                val errMsg = e.localizedMessage?.takeIf { it.isNotBlank() }
                    ?: "خطا در دانلود صداهای فارسی."
                _smartState.update {
                    it.copy(
                        voicePackState = AiVoicePackState(
                            isDownloading = false,
                            completedCount = completed,
                            totalCount = keys.size,
                            currentLabelFa = "",
                            lastError = errMsg
                        )
                    )
                }
                _events.tryEmit(errMsg)
            }
        }
    }

    fun cancelVoicePackDownload() {
        activeDownloadJob?.cancel()
        activeDownloadJob = null
    }

    fun speakDateNow() {
        if (!_uiState.value.assistantEnabled) return
        val sentence = VoiceQueryRouter.buildDateAnswer()
        speakSentence(sentence)
    }

    fun speakMarketStatusNow(query: String = "بازار") {
        if (!_uiState.value.assistantEnabled) return
        val sentence = VoiceQueryRouter.buildMarketAnswer(query, zones = currentZones)
        speakSentence(sentence)
    }

    private fun speakSentence(sentence: String) {
        if (_uiState.value.recordingKey != null) {
            stopRecordingClip(save = false)
        }
        recorder.stopPlayback()
        listener.pauseTemporarily()
        speaker.speakText(
            sentence = sentence,
            onStart = { text ->
                _uiState.update {
                    it.copy(
                        isSpeakingTime = true,
                        playingKey = null,
                        lastSpokenSentence = text,
                        statusText = text
                    )
                }
            },
            onComplete = {
                _uiState.update {
                    it.copy(
                        isSpeakingTime = false,
                        statusText = if (it.assistantEnabled && it.wakeWordEnabled) {
                            "در حال گوش دادن آفلاین… بگویید «ساعت»، «تاریخ» یا «بازار»"
                        } else if (it.assistantEnabled) {
                            "آماده برای صدا زدن دستیار (آفلاین)"
                        } else {
                            "دستیار صوتی غیرفعال است"
                        }
                    )
                }
                if (_uiState.value.assistantEnabled) listener.resumeIfContinuous()
            }
        )
    }

    fun speakCurrentTimeNow() {
        val state = _uiState.value
        if (!state.assistantEnabled) {
            _events.tryEmit("دستیار صوتی غیرفعال است.")
            return
        }
        if (state.recordingKey != null) {
            stopRecordingClip(save = false)
        }
        recorder.stopPlayback()
        listener.pauseTemporarily()
        val sentence = speaker.speakCurrentTime(
            profileId = state.activeProfileId,
            onStart = { text ->
                _uiState.update {
                    it.copy(
                        isSpeakingTime = true,
                        playingKey = null,
                        lastSpokenSentence = text,
                        statusText = text
                    )
                }
            },
            onComplete = {
                _uiState.update {
                    it.copy(
                        isSpeakingTime = false,
                        statusText = if (it.assistantEnabled && it.wakeWordEnabled) {
                            "در حال گوش دادن آفلاین… بگویید «ساعت»، «تاریخ» یا «بازار»"
                        } else if (it.assistantEnabled) {
                            "آماده برای صدا زدن دستیار (آفلاین)"
                        } else {
                            "دستیار صوتی غیرفعال است"
                        }
                    )
                }
                if (_uiState.value.assistantEnabled) listener.resumeIfContinuous()
            }
        )
        _uiState.update { it.copy(lastSpokenSentence = sentence) }
    }

    fun triggerSingleVoiceListen() {
        val state = _uiState.value
        if (!state.assistantEnabled) {
            _events.tryEmit("دستیار صوتی غیرفعال است؛ از تب دستیار آن را فعال کنید.")
            return
        }
        if (state.recordingKey != null) {
            stopRecordingClip(save = false)
        }
        stopAiSpeech()
        speaker.stop()
        recorder.stopPlayback()
        if (state.isListening && !state.wakeWordEnabled) {
            listener.stop()
            return
        }
        listener.startSingleShot()
    }

    fun handleSystemVoiceResult(matches: List<String>) {
        val best = matches.firstOrNull { it.isNotBlank() }?.trim().orEmpty()
        if (best.isEmpty()) {
            _uiState.update { it.copy(statusText = "صدایی شنیده نشد؛ لطفاً دوباره امتحان کنید.") }
            return
        }
        _uiState.update { it.copy(lastHeardText = best) }
        handleVoiceQuery(best)
    }

    fun onSystemVoiceDialogUnavailable() {
        val msg = "سرویس تشخیص گفتار فارسی روی گوشی یافت نشد؛ می‌توانید سؤال را تایپ کنید یا برنامه Google را فعال نمایید."
        _uiState.update { it.copy(statusText = msg, isListening = false) }
        _events.tryEmit(msg)
    }

    fun setAssistantEnabled(enabled: Boolean) {
        repository.setAssistantEnabled(enabled)
        if (!enabled) {
            stopAllAudio()
            repository.setWakeWordEnabled(false)
            _uiState.update {
                it.copy(
                    assistantEnabled = false,
                    wakeWordEnabled = false,
                    isListening = false,
                    isSpeakingTime = false,
                    statusText = "دستیار صوتی غیرفعال است"
                )
            }
            _events.tryEmit("دستیار صوتی غیرفعال شد.")
        } else {
            _uiState.update {
                it.copy(
                    assistantEnabled = true,
                    statusText = "آماده برای صدا زدن دستیار (آفلاین)"
                )
            }
            _events.tryEmit("دستیار صوتی فعال شد (بدون نیاز به اینترنت).")
        }
    }

    fun setSmartQueriesEnabled(enabled: Boolean) {
        repository.setSmartQueriesEnabled(enabled)
        _uiState.update { it.copy(smartQueriesEnabled = enabled) }
        _events.tryEmit(
            if (enabled) "پاسخ صوتی به تاریخ و بازارهای مالی فعال شد."
            else "پاسخ صوتی به تاریخ و بازار غیرفعال شد."
        )
    }

    fun setWakeWordEnabled(enabled: Boolean) {
        if (enabled && !_uiState.value.assistantEnabled) {
            _events.tryEmit("ابتدا دستیار صوتی را فعال کنید.")
            return
        }
        repository.setWakeWordEnabled(enabled)
        _uiState.update { it.copy(wakeWordEnabled = enabled) }
        if (enabled) {
            listener.setContinuousWakeMode(true)
            _events.tryEmit("گوش‌به‌زنگ صوتی آفلاین روشن شد.")
        } else {
            listener.setContinuousWakeMode(false)
            _events.tryEmit("گوش‌به‌زنگ صوتی خاموش شد.")
        }
    }

    fun setSpeakOnHourEnabled(enabled: Boolean) {
        repository.setSpeakOnHourEnabled(enabled)
        _uiState.update { it.copy(speakOnHourEnabled = enabled) }
        _events.tryEmit(
            if (enabled) "اعلام صوتی زمان سر ساعت فعال شد."
            else "اعلام صوتی زمان سر ساعت خاموش شد."
        )
    }

    fun setAssistantVolume(volume: Float) {
        val clamped = volume.coerceIn(0.1f, 1.0f)
        repository.setAssistantVolume(clamped)
        _uiState.update { it.copy(assistantVolume = clamped) }
    }

    fun exportActiveProfile(uri: Uri) {
        val profileId = _uiState.value.activeProfileId
        viewModelScope.launch {
            val result = withContext(Dispatchers.IO) {
                appContext.contentResolver.openOutputStream(uri)?.use { out ->
                    repository.exportProfileToZip(profileId, out)
                } ?: Result.failure(IllegalStateException("باز کردن مسیر ذخیره‌سازی ناموفق بود."))
            }
            result.onSuccess { count ->
                _events.tryEmit("بکاپ آفلاین ذخیره شد ($count فایل صوتی).")
            }.onFailure { err ->
                _events.tryEmit(err.message ?: "خطا در خروجی گرفتن پروفایل.")
            }
        }
    }

    fun importProfile(uri: Uri) {
        viewModelScope.launch {
            val result = withContext(Dispatchers.IO) {
                appContext.contentResolver.openInputStream(uri)?.use { input ->
                    repository.importProfileFromZip(input)
                } ?: Result.failure(IllegalStateException("باز کردن فایل بکاپ ناموفق بود."))
            }
            result.onSuccess { imported ->
                _uiState.update {
                    it.copy(
                        profiles = repository.loadProfiles(),
                        activeProfileId = imported.id,
                        recordedKeys = repository.recordedKeys(imported.id)
                    )
                }
                _events.tryEmit("پروفایل صدای «${imported.name}» با موفقیت بازیابی شد.")
            }.onFailure { err ->
                _events.tryEmit(err.message ?: "خطا در بازیابی فایل پروفایل.")
            }
        }
    }

    fun stopAllAudio() {
        activeChatJob?.cancel()
        activeTtsJob?.cancel()
        aiAudioPlayer.stop()
        recorder.release()
        speaker.stop()
        listener.stop()
        _smartState.update {
            it.copy(
                isSynthesizingSpeech = false,
                speakingMessageId = null
            )
        }
        _uiState.update {
            it.copy(
                recordingKey = null,
                playingKey = null,
                isSpeakingTime = false,
                isListening = false
            )
        }
    }

    fun onPermissionDenied() {
        repository.setWakeWordEnabled(false)
        _uiState.update {
            it.copy(
                wakeWordEnabled = false,
                isListening = false,
                statusText = "برای گوش دادن و پرسیدن صوتی، مجوز میکروفون لازم است."
            )
        }
        _events.tryEmit("مجوز میکروفون داده نشد.")
    }

    override fun onCleared() {
        super.onCleared()
        activeChatJob?.cancel()
        activeTtsJob?.cancel()
        activeDownloadJob?.cancel()
        aiAudioPlayer.release()
        recorder.release()
        speaker.release()
        listener.release()
    }

    companion object {
        private const val TAG_VOICE_VM = "VoiceAssistantVM"
    }
}
