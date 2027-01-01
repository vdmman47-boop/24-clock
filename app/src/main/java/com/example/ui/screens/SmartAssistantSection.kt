package com.example.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.Send
import androidx.compose.material.icons.outlined.DeleteSweep
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.CloudDownload
import androidx.compose.material.icons.rounded.ErrorOutline
import androidx.compose.material.icons.rounded.Mic
import androidx.compose.material.icons.rounded.RecordVoiceOver
import androidx.compose.material.icons.rounded.Stop
import androidx.compose.material.icons.rounded.VolumeUp
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilledIconButton
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.SuggestionChip
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.ai.AiChatMessage
import com.example.ai.AiResponseState
import com.example.ai.AiVoicePersona
import com.example.ai.SmartAssistantUiState
import com.example.util.PersianCalendarUtil

private val QUICK_PROMPTS = listOf(
    "برنامه امروز چیه؟",
    "وضعیت بازارهای باز",
    "ساعت در لندن و نیویورک",
    "یک جمله انگیزشی"
)

@Composable
fun SmartAssistantSection(
    smartState: SmartAssistantUiState,
    assistantEnabled: Boolean,
    usePersianDigits: Boolean,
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
    onStartVoiceQuery: () -> Unit,
    onEnsureMicPermission: (onGranted: () -> Unit) -> Unit,
    modifier: Modifier = Modifier
) {
    var inputText by rememberSaveable { mutableStateOf("") }
    val isBusyGenerating = smartState.responseState is AiResponseState.Thinking ||
        smartState.responseState is AiResponseState.Streaming
    val isPreviewPlaying = smartState.speakingMessageId == "preview_${smartState.selectedPersona.voiceName}"

    val submitMessage: () -> Unit = {
        val trimmed = inputText.trim()
        if (trimmed.isNotEmpty() && assistantEnabled && smartState.smartAiEnabled) {
            inputText = ""
            onAskSmartAssistant(trimmed)
        }
    }

    Column(
        modifier = modifier
            .fillMaxWidth()
            .alpha(if (assistantEnabled) 1f else 0.72f),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        // Smart AI Mode Card (Toggle + Auto-Speak)
        Card(
            shape = RoundedCornerShape(22.dp),
            colors = CardDefaults.cardColors(
                containerColor = if (smartState.smartAiEnabled && assistantEnabled) {
                    MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.65f)
                } else {
                    MaterialTheme.colorScheme.surfaceContainerHigh
                }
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
                            imageVector = Icons.Rounded.AutoAwesome,
                            contentDescription = null,
                            tint = if (smartState.smartAiEnabled) {
                                MaterialTheme.colorScheme.primary
                            } else {
                                MaterialTheme.colorScheme.onSurfaceVariant
                            },
                            modifier = Modifier.size(24.dp)
                        )
                        Spacer(modifier = Modifier.width(10.dp))
                        Column {
                            Text(
                                text = "حالت هوشمند فارسی (Gemini)",
                                style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold)
                            )
                            Text(
                                text = if (smartState.smartAiEnabled) {
                                    "پاسخگویی آنلاین و هوشمند با آگاهی از ساعت، تقویم، بازارها و زنگ‌ها"
                                } else {
                                    "خاموش است • دستیار به حالت آفلاین بدون نیاز به اینترنت برمی‌گردد"
                                },
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                    Spacer(modifier = Modifier.width(8.dp))
                    Switch(
                        checked = smartState.smartAiEnabled,
                        enabled = assistantEnabled,
                        onCheckedChange = onToggleSmartAi,
                        modifier = Modifier.testTag("smart_ai_enabled_switch")
                    )
                }

                if (smartState.smartAiEnabled) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(14.dp))
                            .background(MaterialTheme.colorScheme.surfaceContainerLowest.copy(alpha = 0.7f))
                            .padding(horizontal = 12.dp, vertical = 6.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "پخش خودکار پاسخ با صدای طبیعی فارسی",
                                style = MaterialTheme.typography.labelLarge
                            )
                            Text(
                                text = "گوینده فعال: ${smartState.selectedPersona.displayNameFa}",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        Spacer(modifier = Modifier.width(8.dp))
                        Switch(
                            checked = smartState.autoSpeakReplies,
                            enabled = assistantEnabled,
                            onCheckedChange = onToggleAutoSpeakAi,
                            modifier = Modifier.testTag("smart_ai_autospeak_switch")
                        )
                    }
                }
            }
        }

        // Interactive Smart Persian Chat Card
        if (smartState.smartAiEnabled) {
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
                        Text(
                            text = "گفتگوی هوشمند با دستیار",
                            style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold)
                        )
                        if (smartState.messages.isNotEmpty()) {
                            IconButton(
                                onClick = onClearAiChat,
                                modifier = Modifier.testTag("clear_ai_chat_button")
                            ) {
                                Icon(
                                    imageVector = Icons.Outlined.DeleteSweep,
                                    contentDescription = "پاک کردن گفتگو",
                                    tint = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                    }

                    // Messages History
                    if (smartState.messages.isEmpty() && smartState.responseState is AiResponseState.Idle) {
                        Surface(
                            shape = RoundedCornerShape(16.dp),
                            color = MaterialTheme.colorScheme.surfaceContainer,
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Text(
                                text = "هر سؤالی به فارسی بپرسید یا از پیشنهادهای سریع زیر انتخاب کنید. دستیار به زمان زنده گوشی، تاریخ شمسی، مناطق جهانی، بازارهای مالی و زنگ‌های فعال دسترسی دارد.",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.padding(12.dp)
                            )
                        }
                    } else {
                        Column(
                            modifier = Modifier.fillMaxWidth(),
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            smartState.messages.forEach { msg ->
                                AiChatBubble(
                                    message = msg,
                                    isSpeakingThis = smartState.speakingMessageId == msg.id,
                                    isSynthesizingThis = smartState.isSynthesizingSpeech &&
                                        smartState.speakingMessageId == msg.id,
                                    onPlayOrStop = {
                                        if (smartState.speakingMessageId == msg.id) {
                                            onStopAiSpeech()
                                        } else {
                                            onSpeakAiMessage(msg.id, msg.text)
                                        }
                                    }
                                )
                            }

                            when (val rs = smartState.responseState) {
                                is AiResponseState.Thinking -> {
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                                        modifier = Modifier.padding(vertical = 4.dp)
                                    ) {
                                        CircularProgressIndicator(
                                            strokeWidth = 2.dp,
                                            modifier = Modifier.size(18.dp)
                                        )
                                        Text(
                                            text = "در حال فکر کردن…",
                                            style = MaterialTheme.typography.bodySmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                    }
                                }

                                is AiResponseState.Streaming -> {
                                    if (rs.partialText.isNotBlank()) {
                                        Surface(
                                            shape = RoundedCornerShape(
                                                topStart = 18.dp,
                                                topEnd = 18.dp,
                                                bottomEnd = 18.dp,
                                                bottomStart = 4.dp
                                            ),
                                            color = MaterialTheme.colorScheme.surfaceContainer,
                                            modifier = Modifier.widthIn(max = 320.dp)
                                        ) {
                                            Text(
                                                text = rs.partialText,
                                                style = MaterialTheme.typography.bodyMedium,
                                                color = MaterialTheme.colorScheme.onSurface,
                                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp)
                                            )
                                        }
                                    }
                                }

                                is AiResponseState.Error -> {
                                    Surface(
                                        shape = RoundedCornerShape(14.dp),
                                        color = MaterialTheme.colorScheme.errorContainer,
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .testTag("smart_ai_error_banner")
                                    ) {
                                        Row(
                                            modifier = Modifier.padding(12.dp),
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                                        ) {
                                            Icon(
                                                imageVector = Icons.Rounded.ErrorOutline,
                                                contentDescription = null,
                                                tint = MaterialTheme.colorScheme.onErrorContainer,
                                                modifier = Modifier.size(20.dp)
                                            )
                                            Text(
                                                text = rs.message,
                                                style = MaterialTheme.typography.bodySmall,
                                                color = MaterialTheme.colorScheme.onErrorContainer
                                            )
                                        }
                                    }
                                }

                                else -> Unit
                            }
                        }
                    }

                    // Quick suggestion chips
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        QUICK_PROMPTS.forEachIndexed { idx, prompt ->
                            SuggestionChip(
                                onClick = {
                                    if (assistantEnabled && !isBusyGenerating) {
                                        onAskSmartAssistant(prompt)
                                    }
                                },
                                enabled = assistantEnabled && !isBusyGenerating,
                                label = { Text(prompt, maxLines = 1) },
                                modifier = Modifier
                                    .height(48.dp)
                                    .testTag("smart_ai_chip_$idx")
                            )
                        }
                    }

                    // Text input + Mic + Send
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        OutlinedTextField(
                            value = inputText,
                            onValueChange = { if (it.length <= 400) inputText = it },
                            placeholder = { Text("سؤال خود را بنویسید…") },
                            singleLine = true,
                            enabled = assistantEnabled,
                            shape = RoundedCornerShape(16.dp),
                            keyboardOptions = KeyboardOptions(imeAction = ImeAction.Send),
                            keyboardActions = KeyboardActions(onSend = { submitMessage() }),
                            modifier = Modifier
                                .weight(1f)
                                .testTag("smart_ai_input")
                        )
                        FilledIconButton(
                            onClick = { onEnsureMicPermission { onStartVoiceQuery() } },
                            enabled = assistantEnabled,
                            modifier = Modifier
                                .size(48.dp)
                                .testTag("smart_ai_mic_button")
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Mic,
                                contentDescription = "پرسیدن با صدا"
                            )
                        }
                        FilledIconButton(
                            onClick = submitMessage,
                            enabled = assistantEnabled && inputText.isNotBlank() && !isBusyGenerating,
                            modifier = Modifier
                                .size(48.dp)
                                .testTag("smart_ai_send_button")
                        ) {
                            Icon(
                                imageVector = Icons.AutoMirrored.Rounded.Send,
                                contentDescription = "ارسال پیام"
                            )
                        }
                    }
                }
            }
        }

        // Downloadable Persian Neural Voice Pack Card
        val packState = smartState.voicePackState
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
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Icon(
                        imageVector = Icons.Rounded.CloudDownload,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.primary
                    )
                    Text(
                        text = "دانلود صدای طبیعی فارسی (آفلاین پس از دانلود)",
                        style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold)
                    )
                }

                Text(
                    text = "یکی از گوینده‌های هوشمند فارسی را انتخاب کنید و یک‌بار دانلود کنید تا در زنگ بیدارباش، بیپ سر ساعت و اعلام زمان بدون اینترنت هم پخش شود.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )

                // Persona selector chips
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    AiVoicePersona.entries.forEach { persona ->
                        val selected = persona == smartState.selectedPersona
                        FilterChip(
                            selected = selected,
                            onClick = { onSelectAiPersona(persona) },
                            enabled = !packState.isDownloading,
                            label = {
                                Text(
                                    text = persona.displayNameFa,
                                    fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium
                                )
                            },
                            modifier = Modifier
                                .height(48.dp)
                                .testTag("ai_persona_chip_${persona.voiceName.lowercase()}")
                        )
                    }
                }

                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(14.dp))
                        .background(MaterialTheme.colorScheme.surfaceContainer)
                        .padding(horizontal = 12.dp, vertical = 8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = smartState.selectedPersona.displayNameFa,
                            style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold)
                        )
                        Text(
                            text = smartState.selectedPersona.descriptionFa,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    Spacer(modifier = Modifier.width(8.dp))
                    FilledTonalButton(
                        onClick = {
                            if (isPreviewPlaying) {
                                onStopAiSpeech()
                            } else {
                                onPreviewAiPersona(smartState.selectedPersona)
                            }
                        },
                        enabled = assistantEnabled && !packState.isDownloading,
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier
                            .height(48.dp)
                            .testTag("preview_ai_persona_button")
                    ) {
                        if (smartState.isSynthesizingSpeech && isPreviewPlaying) {
                            CircularProgressIndicator(
                                strokeWidth = 2.dp,
                                modifier = Modifier.size(16.dp)
                            )
                        } else {
                            Icon(
                                imageVector = if (isPreviewPlaying) Icons.Rounded.Stop else Icons.Rounded.RecordVoiceOver,
                                contentDescription = null,
                                modifier = Modifier.size(18.dp)
                            )
                        }
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(if (isPreviewPlaying) "توقف" else "شنیدن نمونه", maxLines = 1)
                    }
                }

                // Download buttons
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    val essentialLabel = PersianCalendarUtil.localizeDigits("دانلود بسته سریع (۱۲)", usePersianDigits)
                    val fullLabel = PersianCalendarUtil.localizeDigits("دانلود بسته کامل (۳۵)", usePersianDigits)
                    Button(
                        onClick = { onDownloadAiVoicePack(true) },
                        enabled = assistantEnabled && !packState.isDownloading,
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier
                            .weight(1f)
                            .height(48.dp)
                            .testTag("download_voice_pack_essential")
                    ) {
                        Text(
                            text = essentialLabel,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                    OutlinedButton(
                        onClick = { onDownloadAiVoicePack(false) },
                        enabled = assistantEnabled && !packState.isDownloading,
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier
                            .weight(1f)
                            .height(48.dp)
                            .testTag("download_voice_pack_full")
                    ) {
                        Text(
                            text = fullLabel,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }

                // Live progress panel
                if (packState.isDownloading || (packState.totalCount > 0 && packState.completedCount > 0)) {
                    val pct = if (packState.totalCount > 0) {
                        packState.completedCount.toFloat() / packState.totalCount
                    } else 0f
                    val doneStr = PersianCalendarUtil.localizeDigits(packState.completedCount.toString(), usePersianDigits)
                    val totalStr = PersianCalendarUtil.localizeDigits(packState.totalCount.toString(), usePersianDigits)

                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(14.dp))
                            .background(MaterialTheme.colorScheme.surfaceContainer)
                            .padding(12.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = if (packState.isDownloading) {
                                    "در حال دانلود «${packState.currentLabelFa}»…"
                                } else {
                                    packState.currentLabelFa.ifBlank { "ذخیره شد" }
                                },
                                style = MaterialTheme.typography.labelLarge
                            )
                            Text(
                                text = "$doneStr از $totalStr",
                                style = MaterialTheme.typography.labelMedium,
                                color = MaterialTheme.colorScheme.primary
                            )
                        }
                        LinearProgressIndicator(
                            progress = { pct },
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(8.dp)
                                .clip(RoundedCornerShape(4.dp))
                        )
                        if (packState.isDownloading) {
                            OutlinedButton(
                                onClick = onCancelVoicePackDownload,
                                shape = RoundedCornerShape(12.dp),
                                modifier = Modifier
                                    .align(Alignment.End)
                                    .height(48.dp)
                                    .testTag("cancel_voice_pack_download")
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.Stop,
                                    contentDescription = null,
                                    modifier = Modifier.size(16.dp)
                                )
                                Spacer(modifier = Modifier.width(4.dp))
                                Text("توقف دانلود")
                            }
                        }
                    }
                }

                // Voice pack error banner
                packState.lastError?.let { errorText ->
                    Surface(
                        shape = RoundedCornerShape(14.dp),
                        color = MaterialTheme.colorScheme.errorContainer,
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("voice_pack_error_banner")
                    ) {
                        Row(
                            modifier = Modifier.padding(12.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.ErrorOutline,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.onErrorContainer,
                                modifier = Modifier.size(20.dp)
                            )
                            Text(
                                text = errorText,
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onErrorContainer
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun AiChatBubble(
    message: AiChatMessage,
    isSpeakingThis: Boolean,
    isSynthesizingThis: Boolean,
    onPlayOrStop: () -> Unit
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = if (message.isUser) Arrangement.Start else Arrangement.End
    ) {
        Surface(
            shape = RoundedCornerShape(
                topStart = 18.dp,
                topEnd = 18.dp,
                bottomStart = if (message.isUser) 18.dp else 4.dp,
                bottomEnd = if (message.isUser) 4.dp else 18.dp
            ),
            color = if (message.isUser) {
                MaterialTheme.colorScheme.primaryContainer
            } else {
                MaterialTheme.colorScheme.surfaceContainer
            },
            modifier = Modifier.widthIn(max = 320.dp)
        ) {
            if (message.isUser) {
                Text(
                    text = message.text,
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onPrimaryContainer,
                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp)
                )
            } else {
                Row(
                    modifier = Modifier.padding(start = 12.dp, end = 4.dp, top = 6.dp, bottom = 6.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    Text(
                        text = message.text,
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurface,
                        modifier = Modifier
                            .weight(1f, fill = false)
                            .padding(vertical = 4.dp)
                    )
                    IconButton(
                        onClick = onPlayOrStop,
                        modifier = Modifier.testTag("ai_speak_msg_${message.id}")
                    ) {
                        when {
                            isSynthesizingThis -> CircularProgressIndicator(
                                strokeWidth = 2.dp,
                                modifier = Modifier.size(18.dp)
                            )
                            isSpeakingThis -> Icon(
                                imageVector = Icons.Rounded.Stop,
                                contentDescription = "توقف پخش صوتی",
                                tint = MaterialTheme.colorScheme.primary
                            )
                            else -> Box(contentAlignment = Alignment.Center) {
                                Icon(
                                    imageVector = Icons.Rounded.VolumeUp,
                                    contentDescription = "پخش صوتی پاسخ",
                                    tint = MaterialTheme.colorScheme.primary
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}
