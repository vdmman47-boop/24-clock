package com.example.ui

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import android.net.Uri
import androidx.lifecycle.viewModelScope
import com.example.model.WorldZone
import com.example.voice.PersianTimeSpeaker
import com.example.voice.VoiceAssistantListener
import com.example.voice.VoiceAssistantUiState
import com.example.voice.VoiceClipKey
import com.example.voice.VoiceProfileRepository
import com.example.voice.VoiceQueryIntent
import com.example.voice.VoiceQueryRouter
import com.example.voice.VoiceRecorderHelper
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

class VoiceAssistantViewModel(application: Application) : AndroidViewModel(application) {
    private val appContext = application.applicationContext
    private val repository = VoiceProfileRepository(appContext)
    private val recorder = VoiceRecorderHelper(appContext)
    private val speaker = PersianTimeSpeaker(appContext)

    private val _events = MutableSharedFlow<String>(extraBufferCapacity = 4)
    val events: SharedFlow<String> = _events.asSharedFlow()

    private var currentZones: List<WorldZone> = emptyList()

    fun updateZones(zones: List<WorldZone>) {
        currentZones = zones
    }

    private val listener = VoiceAssistantListener(
        context = appContext,
        onListeningChanged = { listening ->
            _uiState.update { state ->
                state.copy(
                    isListening = listening,
                    statusText = when {
                        !state.assistantEnabled -> "دستیار صوتی غیرفعال است"
                        listening && state.wakeWordEnabled -> "در حال گوش دادن آفلاین… بگویید «ساعت»، «تاریخ» یا «بازار»"
                        listening -> "گوش می‌دهم… بپرسید «ساعت چنده؟» یا «بازار لندن بازه؟»"
                        state.isSpeakingTime -> state.lastSpokenSentence.ifBlank { "در حال پاسخ…" }
                        else -> "آماده برای صدا زدن دستیار (آفلاین)"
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
        val file = repository.clipFile(state.activeProfileId, key)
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
        when (VoiceQueryRouter.classify(transcript, _uiState.value.smartQueriesEnabled)) {
            VoiceQueryIntent.DATE -> speakDateNow()
            VoiceQueryIntent.MARKET -> speakMarketStatusNow(transcript)
            else -> speakCurrentTimeNow()
        }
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
        speaker.stop()
        recorder.stopPlayback()
        if (state.isListening && !state.wakeWordEnabled) {
            listener.stop()
            return
        }
        listener.startSingleShot()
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
        recorder.release()
        speaker.stop()
        listener.stop()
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
                statusText = "برای ضبط صدا و گوش دادن، مجوز میکروفون لازم است."
            )
        }
        _events.tryEmit("مجوز میکروفون داده نشد.")
    }

    override fun onCleared() {
        super.onCleared()
        recorder.release()
        speaker.release()
        listener.release()
    }
}
