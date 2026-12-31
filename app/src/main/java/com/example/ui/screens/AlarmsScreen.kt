package com.example.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Alarm
import androidx.compose.material.icons.rounded.AlarmOff
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.NotificationsActive
import androidx.compose.material.icons.rounded.RecordVoiceOver
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TimePicker
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.material3.rememberTimePickerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.model.AlarmItem
import com.example.util.PersianCalendarUtil
import java.util.Calendar
import java.util.UUID

@Composable
fun AlarmsScreen(
    alarms: List<AlarmItem>,
    ringingLabel: String?,
    usePersianDigits: Boolean,
    is12HourMode: Boolean,
    voiceAssistantEnabled: Boolean = true,
    activeVoiceProfileName: String = "خودم",
    onSaveAlarm: (AlarmItem) -> Unit,
    onToggleAlarm: (id: String, enabled: Boolean) -> Unit,
    onDeleteAlarm: (id: String) -> Unit,
    onDismissRinging: () -> Unit,
    onRequestNotificationPermission: () -> Unit,
    modifier: Modifier = Modifier
) {
    var showEditor by remember { mutableStateOf(false) }
    var editingAlarm by remember { mutableStateOf<AlarmItem?>(null) }

    Box(
        modifier = modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background),
        contentAlignment = Alignment.TopCenter
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .widthIn(max = 620.dp)
                .padding(horizontal = 16.dp)
        ) {
            Spacer(modifier = Modifier.height(14.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column {
                    Text(
                        text = "زنگ آلارم",
                        style = MaterialTheme.typography.headlineSmall
                    )
                    Text(
                        text = "تنظیم زنگ روزانه یا تکرار در روزهای هفته",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }

            if (ringingLabel != null) {
                Spacer(modifier = Modifier.height(12.dp))
                Card(
                    shape = RoundedCornerShape(20.dp),
                    colors = CardDefaults.cardColors(
                        containerColor = MaterialTheme.colorScheme.tertiary
                    ),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 16.dp, vertical = 14.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier.weight(1f)
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.NotificationsActive,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.onTertiary
                            )
                            Spacer(modifier = Modifier.width(10.dp))
                            Text(
                                text = ringingLabel,
                                style = MaterialTheme.typography.titleMedium,
                                color = MaterialTheme.colorScheme.onTertiary
                            )
                        }
                        Button(
                            onClick = onDismissRinging,
                            colors = ButtonDefaults.buttonColors(
                                containerColor = MaterialTheme.colorScheme.surface,
                                contentColor = MaterialTheme.colorScheme.tertiary
                            ),
                            modifier = Modifier.testTag("stop_alarm_button")
                        ) {
                            Text("توقف زنگ")
                        }
                    }
                }
            }

            Spacer(modifier = Modifier.height(14.dp))

            if (alarms.isEmpty()) {
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxWidth(),
                    contentAlignment = Alignment.Center
                ) {
                    Column(
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(10.dp),
                        modifier = Modifier.padding(24.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.AlarmOff,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(56.dp)
                        )
                        Text(
                            text = "هنوز زنگی تنظیم نشده است",
                            style = MaterialTheme.typography.titleLarge,
                            textAlign = TextAlign.Center
                        )
                        Text(
                            text = "دکمه «زنگ جدید» را بزنید و ساعت، عنوان و روزهای تکرار را مشخص کنید.",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            textAlign = TextAlign.Center
                        )
                    }
                }
            } else {
                LazyColumn(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxWidth(),
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                    contentPadding = PaddingValues(bottom = 12.dp)
                ) {
                    items(alarms, key = { it.id }) { alarm ->
                        val timeText = remember(alarm.hour, alarm.minute, is12HourMode, usePersianDigits) {
                            val raw = if (is12HourMode) {
                                val h12 = if (alarm.hour % 12 == 0) 12 else alarm.hour % 12
                                val suffix = if (alarm.hour < 12) "AM" else "PM"
                                "${h12.toString().padStart(2, '0')}:${alarm.minute.toString().padStart(2, '0')} $suffix"
                            } else {
                                "${alarm.hour.toString().padStart(2, '0')}:${alarm.minute.toString().padStart(2, '0')}"
                            }
                            PersianCalendarUtil.localizeDigits(raw, usePersianDigits)
                        }
                        val repeatSummary = remember(alarm.repeatDays) {
                            when {
                                alarm.repeatDays.isEmpty() -> "یک‌بار"
                                alarm.repeatDays.size == 7 -> "هر روز"
                                else -> AlarmItem.PersianWeekOrder
                                    .filter { it in alarm.repeatDays }
                                    .joinToString("، ") { AlarmItem.fullDayName(it) }
                            }
                        }

                        Card(
                            shape = RoundedCornerShape(20.dp),
                            colors = CardDefaults.cardColors(
                                containerColor = MaterialTheme.colorScheme.surfaceContainerHigh
                            ),
                            modifier = Modifier
                                .fillMaxWidth()
                                .alpha(if (alarm.enabled) 1f else 0.62f)
                                .clip(RoundedCornerShape(20.dp))
                                .border(
                                    width = 1.dp,
                                    color = if (alarm.enabled) {
                                        MaterialTheme.colorScheme.primary.copy(alpha = 0.45f)
                                    } else {
                                        MaterialTheme.colorScheme.outlineVariant
                                    },
                                    shape = RoundedCornerShape(20.dp)
                                )
                                .clickable {
                                    editingAlarm = alarm
                                    showEditor = true
                                }
                                .testTag("alarm_card_${alarm.id}")
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(start = 16.dp, end = 8.dp, top = 12.dp, bottom = 12.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = timeText,
                                        style = MaterialTheme.typography.headlineMedium.copy(
                                            fontSize = 28.sp,
                                            fontWeight = FontWeight.Bold
                                        ),
                                        color = if (alarm.enabled) {
                                            MaterialTheme.colorScheme.primary
                                        } else {
                                            MaterialTheme.colorScheme.onSurfaceVariant
                                        }
                                    )
                                    Text(
                                        text = if (alarm.label.isNotBlank()) {
                                            "${alarm.label} • $repeatSummary"
                                        } else {
                                            repeatSummary
                                        },
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                    if (alarm.speakWithVoiceProfile) {
                                        Spacer(modifier = Modifier.height(4.dp))
                                        Row(
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.spacedBy(4.dp)
                                        ) {
                                            Icon(
                                                imageVector = Icons.Rounded.RecordVoiceOver,
                                                contentDescription = "بیدارباش با صدای ضبط‌شده",
                                                tint = MaterialTheme.colorScheme.primary,
                                                modifier = Modifier.size(14.dp)
                                            )
                                            Text(
                                                text = "بیدارباش با صدای «$activeVoiceProfileName»",
                                                style = MaterialTheme.typography.labelSmall,
                                                color = MaterialTheme.colorScheme.primary
                                            )
                                        }
                                    }
                                }

                                Switch(
                                    checked = alarm.enabled,
                                    onCheckedChange = { enabled ->
                                        if (enabled) onRequestNotificationPermission()
                                        onToggleAlarm(alarm.id, enabled)
                                    },
                                    modifier = Modifier.testTag("alarm_switch_${alarm.id}")
                                )

                                IconButton(
                                    onClick = { onDeleteAlarm(alarm.id) },
                                    modifier = Modifier.testTag("alarm_delete_${alarm.id}")
                                ) {
                                    Icon(
                                        imageVector = Icons.Rounded.DeleteOutline,
                                        contentDescription = "حذف زنگ",
                                        tint = MaterialTheme.colorScheme.tertiary,
                                        modifier = Modifier.size(20.dp)
                                    )
                                }
                            }
                        }
                    }
                }
            }

            Button(
                onClick = {
                    editingAlarm = null
                    showEditor = true
                },
                shape = RoundedCornerShape(18.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(vertical = 12.dp)
                    .height(52.dp)
                    .testTag("add_alarm_button")
            ) {
                Icon(
                    imageVector = Icons.Rounded.Add,
                    contentDescription = null,
                    modifier = Modifier.size(20.dp)
                )
                Spacer(modifier = Modifier.width(8.dp))
                Text("زنگ جدید")
            }
        }
    }

    if (showEditor) {
        AlarmEditorDialog(
            initial = editingAlarm,
            is12HourMode = is12HourMode,
            voiceAssistantEnabled = voiceAssistantEnabled,
            activeVoiceProfileName = activeVoiceProfileName,
            onDismiss = { showEditor = false },
            onConfirm = { item ->
                onRequestNotificationPermission()
                onSaveAlarm(item)
                showEditor = false
            }
        )
    }
}

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
private fun AlarmEditorDialog(
    initial: AlarmItem?,
    is12HourMode: Boolean,
    voiceAssistantEnabled: Boolean,
    activeVoiceProfileName: String,
    onDismiss: () -> Unit,
    onConfirm: (AlarmItem) -> Unit
) {
    val now = remember { Calendar.getInstance() }
    val pickerState = rememberTimePickerState(
        initialHour = initial?.hour ?: now.get(Calendar.HOUR_OF_DAY),
        initialMinute = initial?.minute ?: ((now.get(Calendar.MINUTE) + 5) % 60),
        is24Hour = !is12HourMode
    )
    var label by remember(initial?.id) { mutableStateOf(initial?.label.orEmpty()) }
    var repeatDays by remember(initial?.id) { mutableStateOf(initial?.repeatDays ?: emptySet()) }
    var speakWithVoice by remember(initial?.id) { mutableStateOf(initial?.speakWithVoiceProfile ?: false) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(
                    imageVector = Icons.Rounded.Alarm,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.primary
                )
                Spacer(modifier = Modifier.width(8.dp))
                Text(if (initial == null) "زنگ جدید" else "ویرایش زنگ")
            }
        },
        text = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState()),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                TimePicker(state = pickerState)

                OutlinedTextField(
                    value = label,
                    onValueChange = { label = it },
                    label = { Text("عنوان زنگ (اختیاری)") },
                    placeholder = { Text("مثلاً بیدارباش") },
                    singleLine = true,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("alarm_label_input")
                )

                Column(
                    modifier = Modifier.fillMaxWidth(),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Text(
                        text = "تکرار در روزهای هفته (خالی = یک‌بار):",
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    FlowRow(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        AlarmItem.PersianWeekOrder.forEach { day ->
                            val selected = day in repeatDays
                            Surface(
                                shape = CircleShape,
                                color = if (selected) {
                                    MaterialTheme.colorScheme.primary
                                } else {
                                    MaterialTheme.colorScheme.surfaceContainerHighest
                                },
                                modifier = Modifier
                                    .minimumInteractiveComponentSize()
                                    .size(38.dp)
                                    .clip(CircleShape)
                                    .clickable {
                                        repeatDays = if (selected) repeatDays - day else repeatDays + day
                                    }
                            ) {
                                Box(contentAlignment = Alignment.Center) {
                                    Text(
                                        text = AlarmItem.shortDayName(day),
                                        style = MaterialTheme.typography.labelLarge,
                                        color = if (selected) {
                                            MaterialTheme.colorScheme.onPrimary
                                        } else {
                                            MaterialTheme.colorScheme.onSurface
                                        }
                                    )
                                }
                            }
                        }
                    }
                }

                // Voice wake-up option
                Surface(
                    shape = RoundedCornerShape(14.dp),
                    color = MaterialTheme.colorScheme.surfaceContainer,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable { speakWithVoice = !speakWithVoice }
                            .padding(horizontal = 12.dp, vertical = 10.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.RecordVoiceOver,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.primary,
                                    modifier = Modifier.size(18.dp)
                                )
                                Text(
                                    text = "بیدارباش با صدای ضبط‌شده",
                                    style = MaterialTheme.typography.titleSmall
                                )
                            }
                            Text(
                                text = if (voiceAssistantEnabled) {
                                    "پخش «صبح بخیر» و ساعت با صدای «$activeVoiceProfileName»"
                                } else {
                                    "برای پخش، دستیار صوتی را در تب دستیار روشن کنید"
                                },
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        Spacer(modifier = Modifier.width(8.dp))
                        Switch(
                            checked = speakWithVoice,
                            onCheckedChange = { speakWithVoice = it },
                            modifier = Modifier.testTag("alarm_voice_wake_switch")
                        )
                    }
                }
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    val saved = AlarmItem(
                        id = initial?.id ?: UUID.randomUUID().toString(),
                        hour = pickerState.hour,
                        minute = pickerState.minute,
                        label = label.trim(),
                        enabled = true,
                        repeatDays = repeatDays,
                        speakWithVoiceProfile = speakWithVoice
                    )
                    onConfirm(saved)
                },
                modifier = Modifier.testTag("save_alarm_button")
            ) {
                Text("ذخیره")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("انصراف")
            }
        }
    )
}
