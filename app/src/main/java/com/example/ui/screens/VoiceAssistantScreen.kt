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
import androidx.compose.material.icons.rounded.AttachMoney
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.CalendarToday
import androidx.compose.material.icons.rounded.CloudOff
import androidx.compose.material.icons.rounded.GraphicEq
import androidx.compose.material.icons.rounded.Hearing
import androidx.compose.material.icons.rounded.Mic
import androidx.compose.material.icons.rounded.MicOff
import androidx.compose.material.icons.rounded.NotificationsActive
import androidx.compose.material.icons.rounded.NotificationsOff
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.RecordVoiceOver
import androidx.compose.material.icons.rounded.Schedule
import androidx.compose.material.icons.rounded.VolumeUp
import androidx.compose.material.icons.rounded.Widgets
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Slider
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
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
import java.util.TimeZone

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
    onEnsureMicPermission: (onGranted: () -> Unit) -> Unit,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current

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
                        (uiState.isListening || uiState.isSpeakingTime)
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
                                    onEnsureMicPermission { onStartVoiceQuery() }
                                }
                                .testTag("voice_hero_mic_button")
                        ) {
                            Box(contentAlignment = Alignment.Center) {
                                Icon(
                                    imageVector = when {
                                        !uiState.assistantEnabled -> Icons.Rounded.MicOff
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
                            text = "پس از بیپ، زمان با صدای «${smartState.selectedPersona.displayNameFa}» یا صدای فارسی گوشی گفته می‌شود",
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

        Text(
            text = "ساعت زنده گوشی: ${PersianCalendarUtil.formatTime(epochMillis, timeZone = TimeZone.getDefault(), includeSeconds = true, usePersianDigits = usePersianDigits)} • ساعت ۲۴ (Vahidrum v1.2.2)",
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.7f),
            modifier = Modifier.padding(bottom = 12.dp)
        )
    }
}
