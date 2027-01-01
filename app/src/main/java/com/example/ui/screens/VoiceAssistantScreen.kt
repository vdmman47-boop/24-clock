package com.example.ui.screens

import android.content.Intent
import android.net.Uri
import android.os.Build
import android.provider.Settings
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.DeleteOutline
import androidx.compose.material.icons.outlined.Edit
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.AttachMoney
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.Bolt
import androidx.compose.material.icons.rounded.CalendarToday
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.CloudOff
import androidx.compose.material.icons.rounded.FileDownload
import androidx.compose.material.icons.rounded.FileUpload
import androidx.compose.material.icons.rounded.GraphicEq
import androidx.compose.material.icons.rounded.Hearing
import androidx.compose.material.icons.rounded.Mic
import androidx.compose.material.icons.rounded.MicOff
import androidx.compose.material.icons.rounded.NotificationsActive
import androidx.compose.material.icons.rounded.NotificationsOff
import androidx.compose.material.icons.rounded.Person
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.RecordVoiceOver
import androidx.compose.material.icons.rounded.Schedule
import androidx.compose.material.icons.rounded.Stop
import androidx.compose.material.icons.rounded.VolumeUp
import androidx.compose.material.icons.rounded.Widgets
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Slider
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.ai.AiVoicePersona
import com.example.ai.SmartAssistantUiState
import com.example.model.HourlyChimeStyle
import com.example.util.PersianCalendarUtil
import com.example.voice.VoiceAssistantUiState
import com.example.voice.VoiceClipCategory
import com.example.voice.VoiceClipKey
import com.example.voice.VoiceProfile
import java.util.TimeZone

private sealed interface ClipFilter {
    data object EssentialPack : ClipFilter
    data object All : ClipFilter
    data class ByCategory(val category: VoiceClipCategory) : ClipFilter
}

@Composable
fun VoiceAssistantScreen(
    uiState: VoiceAssistantUiState,
    smartState: SmartAssistantUiState,
    epochMillis: Long,
    usePersianDigits: Boolean,
    hourlyChimeEnabled: Boolean,
    hourlyChimeStyle: HourlyChimeStyle,
    hourlyChimeVolume: Float,
    hourlyChimeExactAllowed: Boolean,
    onToggleHourlyChime: () -> Unit,
    onSelectHourlyChimeStyle: (HourlyChimeStyle) -> Unit,
    onHourlyChimeVolumeChange: (Float) -> Unit,
    onPreviewHourlyChime: () -> Unit,
    onAssistantVolumeChange: (Float) -> Unit,
    onPinVoiceWidgetClick: () -> Unit,
    onRequestExactAlarmRefresh: () -> Unit,
    onToggleAssistantEnabled: (Boolean) -> Unit,
    onToggleSmartQueries: (Boolean) -> Unit,
    onToggleSmartAi: (Boolean) -> Unit,
    onToggleAutoSpeakAi: (Boolean) -> Unit,
    onSelectAiPersona: (AiVoicePersona) -> Unit,
    onPreviewAiPersona: (AiVoicePersona) -> Unit,
    onAskSmartAssistant: (String) -> Unit,
    onSpeakAiMessage: (String, String) -> Unit,
    onStopAiSpeech: () -> Unit,
    onClearAiChat: () -> Unit,
    onDownloadAiVoicePack: (Boolean) -> Unit,
    onCancelVoicePackDownload: () -> Unit,
    onSpeakCurrentTime: () -> Unit,
    onSpeakDate: () -> Unit,
    onSpeakMarketStatus: () -> Unit,
    onStartVoiceQuery: () -> Unit,
    onToggleWakeWord: (Boolean) -> Unit,
    onToggleSpeakOnHour: (Boolean) -> Unit,
    onSelectProfile: (String) -> Unit,
    onCreateProfile: (String) -> Unit,
    onRenameProfile: (String, String) -> Unit,
    onDeleteProfile: (String) -> Unit,
    onExportProfile: () -> Unit,
    onImportProfile: () -> Unit,
    onStartRecording: (VoiceClipKey) -> Unit,
    onStopRecording: (Boolean) -> Unit,
    onPlayClip: (VoiceClipKey) -> Unit,
    onDeleteClip: (VoiceClipKey) -> Unit,
    onEnsureMicPermission: (onGranted: () -> Unit) -> Unit,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    var showCreateDialog by remember { mutableStateOf(false) }
    var editingProfile by remember { mutableStateOf<VoiceProfile?>(null) }
    var activeFilter by remember { mutableStateOf<ClipFilter>(ClipFilter.EssentialPack) }

    val activeProfile = uiState.profiles.firstOrNull { it.id == uiState.activeProfileId }
        ?: uiState.profiles.firstOrNull()
    val allClips = VoiceClipKey.entries
    val essentialClips = remember { VoiceClipKey.entries.filter { it.isEssential } }
    val totalClips = allClips.size
    val recordedCount = uiState.recordedKeys.size
    val essentialRecordedCount = uiState.recordedKeys.count { it.isEssential }
    val progress = if (totalClips > 0) recordedCount.toFloat() / totalClips else 0f
    val recordedStr = PersianCalendarUtil.localizeDigits(recordedCount.toString(), usePersianDigits)
    val totalStr = PersianCalendarUtil.localizeDigits(totalClips.toString(), usePersianDigits)
    val essRecordedStr = PersianCalendarUtil.localizeDigits(essentialRecordedCount.toString(), usePersianDigits)
    val essTotalStr = PersianCalendarUtil.localizeDigits(essentialClips.size.toString(), usePersianDigits)

    val pulseTransition = rememberInfiniteTransition(label = "voice_pulse")
    val pulseScale by pulseTransition.animateFloat(
        initialValue = 1f,
        targetValue = 1.14f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 760, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Reverse
        ),
        label = "pulse_scale"
    )
    val orbColor by animateColorAsState(
        targetValue = when {
            !uiState.assistantEnabled -> MaterialTheme.colorScheme.surfaceContainerHighest
            uiState.recordingKey != null -> MaterialTheme.colorScheme.error
            uiState.isListening -> MaterialTheme.colorScheme.primary
            uiState.isSpeakingTime -> Color(0xFF10B981)
            else -> MaterialTheme.colorScheme.primaryContainer
        },
        label = "orb_color"
    )

    Column(
        modifier = modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 16.dp, vertical = 14.dp)
            .widthIn(max = 640.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        // Screen Header with Offline Badge
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = "دستیار صوتی ساعت ۲۴",
                    style = MaterialTheme.typography.headlineSmall.copy(fontWeight = FontWeight.Bold),
                    color = MaterialTheme.colorScheme.onBackground
                )
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    val isSmartOnline = smartState.smartAiEnabled && uiState.assistantEnabled
                    Icon(
                        imageVector = if (isSmartOnline) Icons.Rounded.AutoAwesome else Icons.Rounded.CloudOff,
                        contentDescription = null,
                        tint = if (isSmartOnline) MaterialTheme.colorScheme.primary else Color(0xFF10B981),
                        modifier = Modifier.size(15.dp)
                    )
                    Text(
                        text = if (isSmartOnline) {
                            "هوشمند آنلاین (Gemini) + حالت آفلاین"
                        } else {
                            "۱۰۰٪ آفلاین و بدون نیاز به اینترنت"
                        },
                        style = MaterialTheme.typography.labelMedium,
                        color = if (isSmartOnline) MaterialTheme.colorScheme.primary else Color(0xFF10B981)
                    )
                }
            }
            Icon(
                imageVector = Icons.Rounded.RecordVoiceOver,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.primary,
                modifier = Modifier.size(28.dp)
            )
        }

        // Master ON/OFF switch for Voice Assistant
        Card(
            shape = RoundedCornerShape(20.dp),
            colors = CardDefaults.cardColors(
                containerColor = if (uiState.assistantEnabled) {
                    MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.48f)
                } else {
                    MaterialTheme.colorScheme.surfaceContainerHigh
                }
            ),
            modifier = Modifier.fillMaxWidth()
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 12.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = if (uiState.assistantEnabled) "دستیار صوتی فعال است" else "دستیار صوتی خاموش است",
                        style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold)
                    )
                    Text(
                        text = "با خاموش کردن، میکروفون، گوش‌به‌زنگ و اعلام صوتی سر ساعت متوقف می‌شوند.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                Spacer(modifier = Modifier.width(8.dp))
                Switch(
                    checked = uiState.assistantEnabled,
                    onCheckedChange = onToggleAssistantEnabled,
                    modifier = Modifier.testTag("assistant_enabled_switch")
                )
            }
        }

        // Smart Gemini AI Chat & Downloadable Persian Neural Voice Packs
        SmartAssistantSection(
            smartState = smartState,
            assistantEnabled = uiState.assistantEnabled,
            usePersianDigits = usePersianDigits,
            onToggleSmartAi = onToggleSmartAi,
            onToggleAutoSpeakAi = onToggleAutoSpeakAi,
            onSelectAiPersona = onSelectAiPersona,
            onPreviewAiPersona = onPreviewAiPersona,
            onAskSmartAssistant = onAskSmartAssistant,
            onSpeakAiMessage = onSpeakAiMessage,
            onStopAiSpeech = onStopAiSpeech,
            onClearAiChat = onClearAiChat,
            onDownloadAiVoicePack = onDownloadAiVoicePack,
            onCancelVoicePackDownload = onCancelVoicePackDownload,
            onStartVoiceQuery = onStartVoiceQuery,
            onEnsureMicPermission = onEnsureMicPermission
        )

        // Hero Voice Orb Card
        Card(
            shape = RoundedCornerShape(26.dp),
            colors = CardDefaults.cardColors(
                containerColor = MaterialTheme.colorScheme.surfaceContainerHigh
            ),
            modifier = Modifier
                .fillMaxWidth()
                .alpha(if (uiState.assistantEnabled) 1f else 0.7f)
        ) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(
                        Brush.verticalGradient(
                            colors = listOf(
                                MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.28f),
                                Color.Transparent
                            )
                        )
                    )
                    .padding(20.dp)
            ) {
                Column(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    val isActiveAnim = uiState.assistantEnabled &&
                        (uiState.isListening || uiState.isSpeakingTime || uiState.recordingKey != null)
                    Box(
                        contentAlignment = Alignment.Center,
                        modifier = Modifier.size(116.dp)
                    ) {
                        if (isActiveAnim) {
                            Box(
                                modifier = Modifier
                                    .size(112.dp)
                                    .scale(pulseScale)
                                    .clip(CircleShape)
                                    .background(orbColor.copy(alpha = 0.24f))
                            )
                        }
                        Surface(
                            shape = CircleShape,
                            color = orbColor,
                            shadowElevation = if (uiState.assistantEnabled) 6.dp else 1.dp,
                            modifier = Modifier
                                .size(86.dp)
                                .clip(CircleShape)
                                .clickable(enabled = uiState.assistantEnabled) {
                                    if (uiState.recordingKey != null) {
                                        onStopRecording(true)
                                    } else {
                                        onEnsureMicPermission { onStartVoiceQuery() }
                                    }
                                }
                                .testTag("voice_hero_mic_button")
                        ) {
                            Box(contentAlignment = Alignment.Center) {
                                Icon(
                                    imageVector = when {
                                        !uiState.assistantEnabled -> Icons.Rounded.MicOff
                                        uiState.recordingKey != null -> Icons.Rounded.Stop
                                        uiState.isSpeakingTime -> Icons.Rounded.GraphicEq
                                        uiState.isListening -> Icons.Rounded.Hearing
                                        else -> Icons.Rounded.Mic
                                    },
                                    contentDescription = if (uiState.assistantEnabled) "صدا زدن دستیار" else "دستیار غیرفعال است",
                                    tint = when {
                                        !uiState.assistantEnabled -> MaterialTheme.colorScheme.onSurfaceVariant
                                        isActiveAnim -> Color.White
                                        else -> MaterialTheme.colorScheme.onPrimaryContainer
                                    },
                                    modifier = Modifier.size(38.dp)
                                )
                            }
                        }
                    }

                    Text(
                        text = uiState.statusText,
                        style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.SemiBold),
                        color = MaterialTheme.colorScheme.onSurface,
                        textAlign = TextAlign.Center
                    )

                    if (uiState.lastHeardText.isNotBlank()) {
                        Surface(
                            shape = RoundedCornerShape(14.dp),
                            color = MaterialTheme.colorScheme.surfaceContainerLowest
                        ) {
                            Text(
                                text = "شنیده شده: «${uiState.lastHeardText}»",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp)
                            )
                        }
                    }

                    // Primary voice ask button
                    Button(
                        onClick = { onEnsureMicPermission { onStartVoiceQuery() } },
                        enabled = uiState.assistantEnabled,
                        shape = RoundedCornerShape(16.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(48.dp)
                            .testTag("voice_ask_time_button")
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Mic,
                            contentDescription = null,
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(
                            text = if (uiState.isListening && !uiState.wakeWordEnabled) {
                                "در حال شنیدن…"
                            } else {
                                "بپرس: ساعت، تاریخ یا وضعیت بازار"
                            },
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }

                    // Quick 1-tap offline test buttons: Time / Date / Markets
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        FilledTonalButton(
                            onClick = onSpeakCurrentTime,
                            enabled = uiState.assistantEnabled,
                            shape = RoundedCornerShape(14.dp),
                            modifier = Modifier
                                .weight(1f)
                                .height(48.dp)
                                .testTag("voice_speak_now_button")
                        ) {
                            Icon(Icons.Rounded.VolumeUp, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(modifier = Modifier.width(4.dp))
                            Text("ساعت", maxLines = 1)
                        }
                        FilledTonalButton(
                            onClick = onSpeakDate,
                            enabled = uiState.assistantEnabled && uiState.smartQueriesEnabled,
                            shape = RoundedCornerShape(14.dp),
                            modifier = Modifier
                                .weight(1f)
                                .height(48.dp)
                                .testTag("voice_speak_date_button")
                        ) {
                            Icon(Icons.Rounded.CalendarToday, contentDescription = null, modifier = Modifier.size(15.dp))
                            Spacer(modifier = Modifier.width(4.dp))
                            Text("تاریخ", maxLines = 1)
                        }
                        FilledTonalButton(
                            onClick = onSpeakMarketStatus,
                            enabled = uiState.assistantEnabled && uiState.smartQueriesEnabled,
                            shape = RoundedCornerShape(14.dp),
                            modifier = Modifier
                                .weight(1f)
                                .height(48.dp)
                                .testTag("voice_speak_market_button")
                        ) {
                            Icon(Icons.Rounded.AttachMoney, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(modifier = Modifier.width(4.dp))
                            Text("بازار", maxLines = 1)
                        }
                    }

                    // Smart date & market query toggle
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(14.dp))
                            .background(MaterialTheme.colorScheme.surfaceContainer)
                            .padding(horizontal = 14.dp, vertical = 8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "پاسخ صوتی تاریخ و بازار مالی",
                                style = MaterialTheme.typography.titleSmall
                            )
                            Text(
                                text = "مثلاً «امروز چندمه؟» یا «بازار لندن بازه؟» (کاملاً آفلاین)",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        Spacer(modifier = Modifier.width(8.dp))
                        Switch(
                            checked = uiState.smartQueriesEnabled,
                            enabled = uiState.assistantEnabled,
                            onCheckedChange = onToggleSmartQueries,
                            modifier = Modifier.testTag("switch_smart_queries")
                        )
                    }

                    // Wake-word toggle
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(14.dp))
                            .background(MaterialTheme.colorScheme.surfaceContainer)
                            .padding(horizontal = 14.dp, vertical = 8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "گوش‌به‌زنگ خودکار (صدا کردن)",
                                style = MaterialTheme.typography.titleSmall
                            )
                            Text(
                                text = "با گفتن «ساعت»، «تاریخ» یا «بازار» بدون لمس جواب می‌دهد",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        Spacer(modifier = Modifier.width(8.dp))
                        Switch(
                            checked = uiState.wakeWordEnabled,
                            enabled = uiState.assistantEnabled,
                            onCheckedChange = { enable ->
                                if (enable) {
                                    onEnsureMicPermission { onToggleWakeWord(true) }
                                } else {
                                    onToggleWakeWord(false)
                                }
                            },
                            modifier = Modifier.testTag("switch_wake_word")
                        )
                    }

                    // Independent Voice Assistant Volume Slider
                    val assistantVolPct = PersianCalendarUtil.localizeDigits(
                        "${(uiState.assistantVolume * 100).toInt()}٪",
                        usePersianDigits
                    )
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(14.dp))
                            .background(MaterialTheme.colorScheme.surfaceContainer)
                            .padding(horizontal = 14.dp, vertical = 10.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.VolumeUp,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.primary,
                                    modifier = Modifier.size(18.dp)
                                )
                                Text(
                                    text = "بلندی صدای دستیار صوتی",
                                    style = MaterialTheme.typography.titleSmall
                                )
                            }
                            Text(
                                text = assistantVolPct,
                                style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold),
                                color = MaterialTheme.colorScheme.primary
                            )
                        }
                        Slider(
                            value = uiState.assistantVolume,
                            onValueChange = onAssistantVolumeChange,
                            valueRange = 0.1f..1.0f,
                            enabled = uiState.assistantEnabled,
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("assistant_volume_slider")
                        )
                    }

                    // 1-tap compact Mic Home Screen Widget shortcut
                    OutlinedButton(
                        onClick = onPinVoiceWidgetClick,
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(48.dp)
                            .testTag("voice_pin_widget_button")
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Widgets,
                            contentDescription = null,
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("افزودن ویجت میکروفون به صفحه اصلی")
                    }
                }
            }
        }

        // Exact phone-synced hourly beep & sound style picker card
        Card(
            shape = RoundedCornerShape(22.dp),
            colors = CardDefaults.cardColors(
                containerColor = MaterialTheme.colorScheme.surfaceContainerHigh
            ),
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(
                modifier = Modifier.padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier.weight(1f)
                    ) {
                        Icon(
                            imageVector = if (hourlyChimeEnabled) {
                                Icons.Rounded.NotificationsActive
                            } else {
                                Icons.Rounded.NotificationsOff
                            },
                            contentDescription = null,
                            tint = if (hourlyChimeEnabled) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.size(22.dp)
                        )
                        Spacer(modifier = Modifier.width(10.dp))
                        Column {
                            Text(
                                text = "بیپ دقیق سر ساعت (همگام با گوشی)",
                                style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold)
                            )
                            val syncText = if (hourlyChimeExactAllowed) {
                                "دقت بالا فعال • دقیقاً راس :00:00"
                            } else {
                                "برای دقت ثانیه‌ای در پس‌زمینه، مجوز آلارم دقیق را فعال کنید"
                            }
                            Text(
                                text = syncText,
                                style = MaterialTheme.typography.bodySmall,
                                color = if (hourlyChimeExactAllowed) Color(0xFF10B981) else MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                    Spacer(modifier = Modifier.width(8.dp))
                    Switch(
                        checked = hourlyChimeEnabled,
                        onCheckedChange = { onToggleHourlyChime() },
                        modifier = Modifier.testTag("voice_screen_hourly_chime_switch")
                    )
                }

                // Sound style chips (Seiko / Wood Chime / Wall Clock) with live offline preview
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text(
                        text = "نوع صدای بیپ سر ساعت (لمس برای شنیدن نمونه)",
                        style = MaterialTheme.typography.labelLarge,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        HourlyChimeStyle.entries.forEach { style ->
                            FilterChip(
                                selected = hourlyChimeStyle == style,
                                onClick = { onSelectHourlyChimeStyle(style) },
                                label = { Text(style.labelFa) },
                                modifier = Modifier
                                    .height(48.dp)
                                    .testTag("voice_chime_style_${style.key}")
                            )
                        }
                    }
                    Text(
                        text = hourlyChimeStyle.subtitleFa,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )

                    // Independent Hourly Chime Volume Slider + Preview Button
                    val chimeVolPct = PersianCalendarUtil.localizeDigits(
                        "${(hourlyChimeVolume * 100).toInt()}٪",
                        usePersianDigits
                    )
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(14.dp))
                            .background(MaterialTheme.colorScheme.surfaceContainer)
                            .padding(horizontal = 12.dp, vertical = 8.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.VolumeUp,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.primary,
                                    modifier = Modifier.size(18.dp)
                                )
                                Text(
                                    text = "بلندی صدای بیپ سر ساعت",
                                    style = MaterialTheme.typography.titleSmall
                                )
                            }
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Text(
                                    text = chimeVolPct,
                                    style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold),
                                    color = MaterialTheme.colorScheme.primary
                                )
                                IconButton(
                                    onClick = onPreviewHourlyChime,
                                    modifier = Modifier.testTag("preview_chime_volume_button")
                                ) {
                                    Icon(
                                        imageVector = Icons.Rounded.PlayArrow,
                                        contentDescription = "پخش نمونه بیپ",
                                        tint = MaterialTheme.colorScheme.primary
                                    )
                                }
                            }
                        }
                        Slider(
                            value = hourlyChimeVolume,
                            onValueChange = onHourlyChimeVolumeChange,
                            onValueChangeFinished = onPreviewHourlyChime,
                            valueRange = 0.05f..1.0f,
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("hourly_chime_volume_slider")
                        )
                    }
                }

                if (!hourlyChimeExactAllowed && Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                    OutlinedButton(
                        onClick = {
                            runCatching {
                                val intent = Intent(Settings.ACTION_REQUEST_SCHEDULE_EXACT_ALARM).apply {
                                    data = Uri.parse("package:${context.packageName}")
                                }
                                context.startActivity(intent)
                            }
                            onRequestExactAlarmRefresh()
                        },
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(48.dp)
                            .testTag("grant_exact_alarm_button")
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Schedule,
                            contentDescription = null,
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("فعال‌سازی زمان‌بندی دقیق گوشی")
                    }
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "اعلام صوتی زمان همراه بیپ سر ساعت",
                            style = MaterialTheme.typography.titleSmall
                        )
                        Text(
                            text = "پس از بیپ، زمان با صدای «${activeProfile?.name ?: "خودم"}» گفته می‌شود",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    Spacer(modifier = Modifier.width(8.dp))
                    Switch(
                        checked = uiState.speakOnHourEnabled,
                        enabled = uiState.assistantEnabled,
                        onCheckedChange = onToggleSpeakOnHour,
                        modifier = Modifier.testTag("switch_speak_on_hour")
                    )
                }
            }
        }

        // Voice Profiles + Offline Backup/Restore Card
        Card(
            shape = RoundedCornerShape(22.dp),
            colors = CardDefaults.cardColors(
                containerColor = MaterialTheme.colorScheme.surfaceContainerHigh
            ),
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(
                modifier = Modifier.padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(
                            imageVector = Icons.Rounded.Person,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.primary
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(
                            text = "پروفایل صدای اشخاص",
                            style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold)
                        )
                    }
                    if (activeProfile != null) {
                        Row {
                            IconButton(
                                onClick = { editingProfile = activeProfile },
                                modifier = Modifier.testTag("edit_voice_profile_button")
                            ) {
                                Icon(
                                    imageVector = Icons.Outlined.Edit,
                                    contentDescription = "ویرایش نام شخص",
                                    modifier = Modifier.size(20.dp)
                                )
                            }
                            if (uiState.profiles.size > 1) {
                                IconButton(
                                    onClick = { onDeleteProfile(activeProfile.id) },
                                    modifier = Modifier.testTag("delete_voice_profile_button")
                                ) {
                                    Icon(
                                        imageVector = Icons.Outlined.DeleteOutline,
                                        contentDescription = "حذف پروفایل شخص",
                                        tint = MaterialTheme.colorScheme.error,
                                        modifier = Modifier.size(20.dp)
                                    )
                                }
                            }
                        }
                    }
                }

                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    uiState.profiles.forEach { profile ->
                        val selected = profile.id == uiState.activeProfileId
                        FilterChip(
                            selected = selected,
                            onClick = { onSelectProfile(profile.id) },
                            label = {
                                Text(
                                    text = profile.name,
                                    fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium
                                )
                            },
                            leadingIcon = if (selected) {
                                {
                                    Icon(
                                        imageVector = Icons.Rounded.CheckCircle,
                                        contentDescription = null,
                                        modifier = Modifier.size(16.dp)
                                    )
                                }
                            } else null,
                            modifier = Modifier
                                .height(48.dp)
                                .testTag("voice_profile_chip_${profile.id}")
                        )
                    }

                    OutlinedButton(
                        onClick = { showCreateDialog = true },
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier
                            .height(48.dp)
                            .testTag("add_voice_profile_button")
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Add,
                            contentDescription = null,
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(modifier = Modifier.width(4.dp))
                        Text("شخص جدید")
                    }
                }

                // Export / Import Profile (.zip, zero permissions, 100% offline)
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    OutlinedButton(
                        onClick = onExportProfile,
                        enabled = recordedCount > 0,
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier
                            .weight(1f)
                            .height(48.dp)
                            .testTag("export_voice_profile_button")
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.FileUpload,
                            contentDescription = null,
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("خروجی بکاپ", maxLines = 1)
                    }
                    OutlinedButton(
                        onClick = onImportProfile,
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier
                            .weight(1f)
                            .height(48.dp)
                            .testTag("import_voice_profile_button")
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.FileDownload,
                            contentDescription = null,
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("ورودی بکاپ", maxLines = 1)
                    }
                }

                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Text(
                            text = "پیشرفت ضبط صدای «${activeProfile?.name ?: "خودم"}»",
                            style = MaterialTheme.typography.labelLarge
                        )
                        Text(
                            text = "$recordedStr از $totalStr کلمه (سریع: $essRecordedStr/$essTotalStr)",
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.primary
                        )
                    }
                    LinearProgressIndicator(
                        progress = { progress },
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(8.dp)
                            .clip(RoundedCornerShape(4.dp))
                    )
                    Text(
                        text = "با «بسته سریع» در کمتر از ۱ دقیقه صدای اصلی را ضبط کنید. هر کلمه‌ای که ضبط نشود به‌صورت خودکار با صدای فارسی گوشی کامل می‌شود.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        }

        // Filter Chips: Essential Quick Pack first!
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            FilterChip(
                selected = activeFilter == ClipFilter.EssentialPack,
                onClick = { activeFilter = ClipFilter.EssentialPack },
                leadingIcon = {
                    Icon(
                        imageVector = Icons.Rounded.Bolt,
                        contentDescription = null,
                        modifier = Modifier.size(16.dp)
                    )
                },
                label = { Text("بسته سریع ($essTotalStr)") },
                modifier = Modifier
                    .height(48.dp)
                    .testTag("filter_essential_pack")
            )
            FilterChip(
                selected = activeFilter == ClipFilter.All,
                onClick = { activeFilter = ClipFilter.All },
                label = { Text("همه ($totalStr)") },
                modifier = Modifier.height(48.dp)
            )
            VoiceClipCategory.entries.forEach { cat ->
                FilterChip(
                    selected = activeFilter == ClipFilter.ByCategory(cat),
                    onClick = { activeFilter = ClipFilter.ByCategory(cat) },
                    label = { Text(cat.titleFa) },
                    modifier = Modifier.height(48.dp)
                )
            }
        }

        // Voice Clip Recorder List
        when (val filter = activeFilter) {
            ClipFilter.EssentialPack -> {
                Card(
                    shape = RoundedCornerShape(22.dp),
                    colors = CardDefaults.cardColors(
                        containerColor = MaterialTheme.colorScheme.surfaceContainerLow
                    ),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        modifier = Modifier.padding(14.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Text(
                            text = "بسته سریع ضبط صدا ($essRecordedStr از $essTotalStr)",
                            style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                            color = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.padding(horizontal = 4.dp)
                        )
                        essentialClips.forEach { key ->
                            VoiceClipRow(
                                clipKey = key,
                                isRecorded = key in uiState.recordedKeys,
                                isRecording = uiState.recordingKey == key,
                                isPlaying = uiState.playingKey == key,
                                anyRecording = uiState.recordingKey != null,
                                onRecord = { onEnsureMicPermission { onStartRecording(key) } },
                                onStopRecord = { onStopRecording(true) },
                                onPlay = { onPlayClip(key) },
                                onDelete = { onDeleteClip(key) }
                            )
                        }
                    }
                }
            }

            ClipFilter.All -> {
                VoiceClipCategory.entries.forEach { category ->
                    VoiceCategoryCard(
                        category = category,
                        uiState = uiState,
                        onEnsureMicPermission = onEnsureMicPermission,
                        onStartRecording = onStartRecording,
                        onStopRecording = onStopRecording,
                        onPlayClip = onPlayClip,
                        onDeleteClip = onDeleteClip
                    )
                }
            }

            is ClipFilter.ByCategory -> {
                VoiceCategoryCard(
                    category = filter.category,
                    uiState = uiState,
                    onEnsureMicPermission = onEnsureMicPermission,
                    onStartRecording = onStartRecording,
                    onStopRecording = onStopRecording,
                    onPlayClip = onPlayClip,
                    onDeleteClip = onDeleteClip
                )
            }
        }

        Text(
            text = "ساعت زنده گوشی: ${PersianCalendarUtil.formatTime(epochMillis, timeZone = TimeZone.getDefault(), includeSeconds = true, usePersianDigits = usePersianDigits)} • ساعت ۲۴ (Vahidrum v1.2.2)",
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.7f),
            modifier = Modifier.padding(bottom = 12.dp)
        )
    }

    if (showCreateDialog) {
        ProfileNameDialog(
            title = "افزودن شخص جدید",
            initialName = "",
            confirmLabel = "ساخت پروفایل",
            onDismiss = { showCreateDialog = false },
            onConfirm = { name ->
                onCreateProfile(name)
                showCreateDialog = false
            }
        )
    }

    editingProfile?.let { profile ->
        ProfileNameDialog(
            title = "تغییر نام پروفایل",
            initialName = profile.name,
            confirmLabel = "ذخیره",
            onDismiss = { editingProfile = null },
            onConfirm = { name ->
                onRenameProfile(profile.id, name)
                editingProfile = null
            }
        )
    }
}

@Composable
private fun VoiceCategoryCard(
    category: VoiceClipCategory,
    uiState: VoiceAssistantUiState,
    onEnsureMicPermission: (onGranted: () -> Unit) -> Unit,
    onStartRecording: (VoiceClipKey) -> Unit,
    onStopRecording: (Boolean) -> Unit,
    onPlayClip: (VoiceClipKey) -> Unit,
    onDeleteClip: (VoiceClipKey) -> Unit
) {
    val clips = VoiceClipKey.entries.filter { it.category == category }
    Card(
        shape = RoundedCornerShape(22.dp),
        colors = CardDefaults.cardColors(
            containerColor = MaterialTheme.colorScheme.surfaceContainerLow
        ),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(
            modifier = Modifier.padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Text(
                text = category.titleFa,
                style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                color = MaterialTheme.colorScheme.primary,
                modifier = Modifier.padding(horizontal = 4.dp)
            )
            clips.forEach { key ->
                VoiceClipRow(
                    clipKey = key,
                    isRecorded = key in uiState.recordedKeys,
                    isRecording = uiState.recordingKey == key,
                    isPlaying = uiState.playingKey == key,
                    anyRecording = uiState.recordingKey != null,
                    onRecord = { onEnsureMicPermission { onStartRecording(key) } },
                    onStopRecord = { onStopRecording(true) },
                    onPlay = { onPlayClip(key) },
                    onDelete = { onDeleteClip(key) }
                )
            }
        }
    }
}

@Composable
private fun VoiceClipRow(
    clipKey: VoiceClipKey,
    isRecorded: Boolean,
    isRecording: Boolean,
    isPlaying: Boolean,
    anyRecording: Boolean,
    onRecord: () -> Unit,
    onStopRecord: () -> Unit,
    onPlay: () -> Unit,
    onDelete: () -> Unit
) {
    Surface(
        shape = RoundedCornerShape(14.dp),
        color = when {
            isRecording -> MaterialTheme.colorScheme.errorContainer.copy(alpha = 0.65f)
            isRecorded -> MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.35f)
            else -> MaterialTheme.colorScheme.surfaceContainer
        },
        modifier = Modifier
            .fillMaxWidth()
            .border(
                width = if (isRecording) 1.5.dp else 0.5.dp,
                color = when {
                    isRecording -> MaterialTheme.colorScheme.error
                    isRecorded -> MaterialTheme.colorScheme.primary.copy(alpha = 0.45f)
                    else -> MaterialTheme.colorScheme.outlineVariant
                },
                shape = RoundedCornerShape(14.dp)
            )
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 12.dp, vertical = 6.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier.weight(1f)
            ) {
                Box(
                    modifier = Modifier
                        .size(10.dp)
                        .clip(CircleShape)
                        .background(
                            when {
                                isRecording -> MaterialTheme.colorScheme.error
                                isRecorded -> Color(0xFF10B981)
                                else -> MaterialTheme.colorScheme.outlineVariant
                            }
                        )
                )
                Spacer(modifier = Modifier.width(10.dp))
                Column {
                    Text(
                        text = clipKey.labelFa,
                        style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold)
                    )
                    Text(
                        text = when {
                            isRecording -> "در حال ضبط… این کلمه را بگویید"
                            isRecorded -> "ضبط شده"
                            else -> "آماده ضبط"
                        },
                        style = MaterialTheme.typography.labelSmall,
                        color = if (isRecorded) Color(0xFF10B981) else MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }

            Row(verticalAlignment = Alignment.CenterVertically) {
                if (isRecorded && !isRecording) {
                    IconButton(
                        onClick = onPlay,
                        modifier = Modifier.testTag("play_clip_${clipKey.name.lowercase()}")
                    ) {
                        Icon(
                            imageVector = if (isPlaying) Icons.Rounded.Stop else Icons.Rounded.PlayArrow,
                            contentDescription = if (isPlaying) "توقف پخش" else "پخش صدای ضبط شده",
                            tint = MaterialTheme.colorScheme.primary
                        )
                    }
                    IconButton(
                        onClick = onDelete,
                        modifier = Modifier.testTag("delete_clip_${clipKey.name.lowercase()}")
                    ) {
                        Icon(
                            imageVector = Icons.Outlined.DeleteOutline,
                            contentDescription = "حذف صدا",
                            tint = MaterialTheme.colorScheme.error.copy(alpha = 0.8f),
                            modifier = Modifier.size(20.dp)
                        )
                    }
                }

                if (isRecording) {
                    Button(
                        onClick = onStopRecord,
                        colors = ButtonDefaults.buttonColors(
                            containerColor = MaterialTheme.colorScheme.error,
                            contentColor = Color.White
                        ),
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier
                            .height(48.dp)
                            .testTag("stop_record_${clipKey.name.lowercase()}")
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Stop,
                            contentDescription = null,
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(modifier = Modifier.width(4.dp))
                        Text("توقف")
                    }
                } else {
                    IconButton(
                        onClick = onRecord,
                        enabled = !anyRecording,
                        modifier = Modifier.testTag("record_clip_${clipKey.name.lowercase()}")
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Mic,
                            contentDescription = "ضبط صدای ${clipKey.labelFa}",
                            tint = if (isRecorded) MaterialTheme.colorScheme.onSurfaceVariant else MaterialTheme.colorScheme.primary
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun ProfileNameDialog(
    title: String,
    initialName: String,
    confirmLabel: String,
    onDismiss: () -> Unit,
    onConfirm: (String) -> Unit
) {
    var name by remember(initialName) { mutableStateOf(initialName) }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(title, style = MaterialTheme.typography.titleLarge) },
        text = {
            OutlinedTextField(
                value = name,
                onValueChange = { if (it.length <= 24) name = it },
                label = { Text("نام شخص (مثلاً مادر، پدر، همسر)") },
                singleLine = true,
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("voice_profile_name_input")
            )
        },
        confirmButton = {
            Button(
                onClick = { onConfirm(name) },
                enabled = name.trim().isNotEmpty(),
                modifier = Modifier.testTag("voice_profile_confirm_button")
            ) {
                Text(confirmLabel)
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("انصراف")
            }
        }
    )
}
