package com.example.ui.screens

import android.app.Activity
import android.content.Context
import android.content.ContextWrapper
import android.content.Intent
import android.view.WindowManager
import com.example.R
import com.example.util.ForexMarketUtil
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.DarkMode
import androidx.compose.material.icons.outlined.LightMode
import androidx.compose.material.icons.outlined.NotificationsOff
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Alarm
import androidx.compose.material.icons.rounded.AttachMoney
import androidx.compose.material.icons.rounded.Bedtime
import androidx.compose.material.icons.rounded.GraphicEq
import androidx.compose.material.icons.rounded.Mic
import androidx.compose.material.icons.rounded.MicOff
import androidx.compose.material.icons.rounded.NotificationsActive
import androidx.compose.material.icons.rounded.Palette
import androidx.compose.material.icons.rounded.RotateLeft
import androidx.compose.material.icons.rounded.RotateRight
import androidx.compose.material.icons.rounded.Schedule
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material.icons.rounded.VisibilityOff
import androidx.compose.material.icons.rounded.WbTwilight
import androidx.compose.material.icons.rounded.Widgets
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import kotlinx.coroutines.delay
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.alarm.AlarmScheduler
import com.example.model.AlarmItem
import com.example.model.ClockPreferences
import com.example.model.DialBackground
import com.example.model.WorldZone
import com.example.ui.clock.Analog24HourClock
import com.example.util.PersianCalendarUtil
import com.example.util.SolarTimesUtil
import java.util.Calendar
import java.util.TimeZone
import kotlin.math.roundToInt

@OptIn(ExperimentalFoundationApi::class)
@Composable
fun MainClockScreen(
    epochMillis: Long,
    preferences: ClockPreferences,
    alarms: List<AlarmItem>,
    ringingAlarmLabel: String?,
    controlsVisible: Boolean,
    onToggleControls: () -> Unit,
    onToggleTheme: () -> Unit,
    onToggle12HourMode: () -> Unit,
    onToggleReverseHands: () -> Unit,
    onToggleHourlyChime: () -> Unit,
    onToggleNightstandMode: () -> Unit,
    onToggleZoneVisibility: (WorldZone) -> Unit,
    onAddZoneClick: () -> Unit,
    onOpenAlarmsTab: () -> Unit,
    onDismissRingingAlarm: () -> Unit,
    onOpenStyleTab: () -> Unit,
    onPinWidgetClick: () -> Unit,
    onToggleForexHalos: () -> Unit,
    onVoiceAssistantClick: () -> Unit,
    onOpenVoiceTab: () -> Unit,
    isAssistantEnabled: Boolean = true,
    isVoiceListening: Boolean = false,
    isVoiceSpeaking: Boolean = false,
    modifier: Modifier = Modifier
) {
    val isNightstand = preferences.isNightstandMode
    val view = LocalView.current
    val haptics = LocalHapticFeedback.current
    var marketDetailZone by remember { mutableStateOf<WorldZone?>(null) }
    var elTriggerCount by remember { mutableIntStateOf(0) }
    val elBacklightAnim = remember { Animatable(0f) }

    LaunchedEffect(elTriggerCount) {
        if (elTriggerCount > 0) {
            elBacklightAnim.animateTo(1f, animationSpec = tween(durationMillis = 160))
            delay(3_200L)
            elBacklightAnim.animateTo(0f, animationSpec = tween(durationMillis = 650))
        }
    }

    val nextMarketEvent = remember(epochMillis / 60_000L, preferences.zones, preferences.showForexHalos) {
        if (preferences.showForexHalos) {
            ForexMarketUtil.nextMarketEvent(epochMillis, preferences.zones)
        } else {
            null
        }
    }

    DisposableEffect(isNightstand) {
        val window = view.context.findActivity()?.window
        if (isNightstand) {
            window?.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
        }
        onDispose {
            if (isNightstand) {
                window?.clearFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
            }
        }
    }

    val persianDate = remember(epochMillis / 60_000L) {
        PersianCalendarUtil.toPersianDate(epochMillis)
    }
    val sunTimes = remember(epochMillis / 3_600_000L) {
        SolarTimesUtil.computeForDate(epochMillis)
    }
    val nextAlarm = remember(alarms, epochMillis / 60_000L) {
        alarms.filter { it.enabled }
            .minByOrNull { AlarmScheduler.nextTriggerMillis(it, epochMillis) }
    }
    val bgLabel = when (preferences.background) {
        DialBackground.CLEAN -> "کلاسیک"
        DialBackground.MINIMAL_DISC -> "مینیمال"
        DialBackground.NIXIE_TUBE -> "لامپ نیکسی"
        DialBackground.RETRO_LCD -> "دیجیتال کلاسیک"
        DialBackground.CARPET -> "فرش ایرانی"
        DialBackground.IRAN_MAP -> "نقشه ایران"
        DialBackground.LION_SUN -> "شیر و خورشید"
        DialBackground.FARAVAHAR -> "فروهر"
        DialBackground.CUSTOM_PHOTO -> "عکس شخصی"
    }

    val backdropBrush = when {
        isNightstand -> Brush.verticalGradient(listOf(Color(0xFF020806), Color(0xFF000000)))
        preferences.isDarkTheme -> Brush.radialGradient(
            colors = listOf(Color(0xFF1A2233), Color(0xFF0B0F17))
        )
        else -> Brush.radialGradient(
            colors = listOf(Color(0xFFFFFCF6), Color(0xFFF3ECE0))
        )
    }

    // Subtle minute-based anti-burn-in shift while in OLED nightstand mode
    val burnInOffsetX = if (isNightstand) (((epochMillis / 60_000L) % 5L) - 2L).toInt() * 6 else 0
    val burnInOffsetY = if (isNightstand) ((((epochMillis / 60_000L) / 5L) % 5L) - 2L).toInt() * 6 else 0

    val noRippleInteraction = remember { MutableInteractionSource() }

    Box(
        modifier = modifier
            .fillMaxSize()
            .background(backdropBrush)
            .clickable(
                interactionSource = noRippleInteraction,
                indication = null,
                onClick = onToggleControls
            )
            .testTag("main_clock_canvas_tap_area")
    ) {
        // Centered watch layout; top and bottom control sections appear smoothly on tap
        Column(
            modifier = Modifier
                .fillMaxSize()
                .widthIn(max = 620.dp)
                .align(Alignment.Center)
                .then(
                    if (controlsVisible) Modifier.verticalScroll(rememberScrollState()) else Modifier
                )
                .padding(horizontal = 16.dp, vertical = 10.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center
        ) {
            // Active ringing alarm stop banner (always shown while ringing)
            if (ringingAlarmLabel != null) {
                Card(
                    shape = RoundedCornerShape(18.dp),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.tertiary),
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(bottom = 8.dp)
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 14.dp, vertical = 10.dp),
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
                            Spacer(modifier = Modifier.width(8.dp))
                            Text(
                                text = ringingAlarmLabel,
                                style = MaterialTheme.typography.titleSmall,
                                color = MaterialTheme.colorScheme.onTertiary
                            )
                        }
                        Button(
                            onClick = onDismissRingingAlarm,
                            colors = ButtonDefaults.buttonColors(
                                containerColor = MaterialTheme.colorScheme.surface,
                                contentColor = MaterialTheme.colorScheme.tertiary
                            ),
                            modifier = Modifier.testTag("home_stop_alarm_button")
                        ) {
                            Text("توقف")
                        }
                    }
                }
            }

            // Top controls (hidden in minimal default view, revealed when user taps the screen)
            AnimatedVisibility(
                visible = controlsVisible,
                enter = fadeIn() + expandVertically(expandFrom = Alignment.Top),
                exit = fadeOut() + shrinkVertically(shrinkTowards = Alignment.Top)
            ) {
                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(bottom = 12.dp)
                ) {
                    // Header row: Persian date + Seiko chime + 12h/24h switch pill + theme toggle
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = persianDate.weekdayName,
                                style = MaterialTheme.typography.headlineMedium,
                                color = MaterialTheme.colorScheme.primary
                            )
                            Text(
                                text = persianDate.formatLong(preferences.showPersianDigits)
                                    .removePrefix("${persianDate.weekdayName}، "),
                                style = MaterialTheme.typography.titleMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }

                        // Quick Seiko-style hourly beep toggle button (48.dp touch target)
                        Surface(
                            shape = RoundedCornerShape(14.dp),
                            color = if (preferences.hourlyChimeEnabled) {
                                MaterialTheme.colorScheme.primaryContainer
                            } else {
                                MaterialTheme.colorScheme.surfaceContainerHigh
                            },
                            modifier = Modifier
                                .size(48.dp)
                                .clip(RoundedCornerShape(14.dp))
                                .border(
                                    width = if (preferences.hourlyChimeEnabled) 1.5.dp else 1.dp,
                                    color = if (preferences.hourlyChimeEnabled) {
                                        MaterialTheme.colorScheme.primary
                                    } else {
                                        MaterialTheme.colorScheme.outline.copy(alpha = 0.5f)
                                    },
                                    shape = RoundedCornerShape(14.dp)
                                )
                                .clickable(onClick = onToggleHourlyChime)
                                .testTag("toggle_hourly_chime_button")
                        ) {
                            Box(contentAlignment = Alignment.Center) {
                                Icon(
                                    imageVector = if (preferences.hourlyChimeEnabled) {
                                        Icons.Rounded.GraphicEq
                                    } else {
                                        Icons.Outlined.NotificationsOff
                                    },
                                    contentDescription = if (preferences.hourlyChimeEnabled) {
                                        "بیپ سر ساعت فعال"
                                    } else {
                                        "بیپ سر ساعت خاموش"
                                    },
                                    tint = if (preferences.hourlyChimeEnabled) {
                                        MaterialTheme.colorScheme.primary
                                    } else {
                                        MaterialTheme.colorScheme.onSurfaceVariant
                                    },
                                    modifier = Modifier.size(22.dp)
                                )
                            }
                        }

                        Spacer(modifier = Modifier.width(6.dp))

                        // Quick 24H / 12H toggle button (persists synchronously on every tap)
                        Surface(
                            shape = RoundedCornerShape(14.dp),
                            color = if (preferences.is12HourMode) {
                                MaterialTheme.colorScheme.primary
                            } else {
                                MaterialTheme.colorScheme.primaryContainer
                            },
                            modifier = Modifier
                                .height(48.dp)
                                .clip(RoundedCornerShape(14.dp))
                                .border(
                                    width = 1.5.dp,
                                    color = MaterialTheme.colorScheme.primary.copy(
                                        alpha = if (preferences.is12HourMode) 1f else 0.45f
                                    ),
                                    shape = RoundedCornerShape(14.dp)
                                )
                                .clickable(onClick = onToggle12HourMode)
                                .testTag("toggle_12_24_button")
                        ) {
                            Box(
                                contentAlignment = Alignment.Center,
                                modifier = Modifier.padding(horizontal = 14.dp)
                            ) {
                                Text(
                                    text = if (preferences.is12HourMode) "12H" else "24H",
                                    style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold),
                                    color = if (preferences.is12HourMode) {
                                        MaterialTheme.colorScheme.onPrimary
                                    } else {
                                        MaterialTheme.colorScheme.onPrimaryContainer
                                    }
                                )
                            }
                        }

                        Spacer(modifier = Modifier.width(2.dp))

                        IconButton(
                            onClick = onToggleTheme,
                            modifier = Modifier.testTag("toggle_theme_button")
                        ) {
                            Icon(
                                imageVector = if (preferences.isDarkTheme) {
                                    Icons.Outlined.LightMode
                                } else {
                                    Icons.Outlined.DarkMode
                                },
                                contentDescription = "تغییر تم تاریک و روشن",
                                tint = MaterialTheme.colorScheme.primary
                            )
                        }
                    }

                    Spacer(modifier = Modifier.height(8.dp))

                    // Persian Weekday Strip (Saturday شنبه -> Friday جمعه)
                    PersianWeekStrip(
                        todayCalendarDay = persianDate.dayOfWeekIndex,
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("persian_week_strip")
                    )

                    Spacer(modifier = Modifier.height(10.dp))

                    // Alarm + Sunrise/Sunset compact info row
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Surface(
                            shape = RoundedCornerShape(20.dp),
                            color = if (nextAlarm != null) {
                                MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.85f)
                            } else {
                                MaterialTheme.colorScheme.surfaceContainerHigh.copy(alpha = 0.78f)
                            },
                            modifier = Modifier
                                .height(48.dp)
                                .clip(RoundedCornerShape(20.dp))
                                .clickable(onClick = onOpenAlarmsTab)
                                .testTag("home_alarm_shortcut")
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 14.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.Alarm,
                                    contentDescription = "زنگ آلارم",
                                    tint = if (nextAlarm != null) {
                                        MaterialTheme.colorScheme.onPrimaryContainer
                                    } else {
                                        MaterialTheme.colorScheme.onSurfaceVariant
                                    },
                                    modifier = Modifier.size(18.dp)
                                )
                                val alarmText = if (nextAlarm != null) {
                                    PersianCalendarUtil.localizeDigits(
                                        "${nextAlarm.hour.toString().padStart(2, '0')}:${nextAlarm.minute.toString().padStart(2, '0')}",
                                        preferences.showPersianDigits
                                    )
                                } else {
                                    "زنگ"
                                }
                                Text(
                                    text = alarmText,
                                    style = MaterialTheme.typography.labelLarge,
                                    color = if (nextAlarm != null) {
                                        MaterialTheme.colorScheme.onPrimaryContainer
                                    } else {
                                        MaterialTheme.colorScheme.onSurfaceVariant
                                    }
                                )
                            }
                        }

                        Surface(
                            shape = RoundedCornerShape(20.dp),
                            color = MaterialTheme.colorScheme.surfaceContainerHigh.copy(alpha = 0.78f),
                            modifier = Modifier
                                .height(48.dp)
                                .testTag("home_sunrise_sunset_pill")
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 14.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.WbTwilight,
                                    contentDescription = "طلوع و غروب",
                                    tint = Color(0xFFF59E0B),
                                    modifier = Modifier.size(18.dp)
                                )
                                Text(
                                    text = "طلوع ${sunTimes.formatSunrise(preferences.showPersianDigits)} • غروب ${sunTimes.formatSunset(preferences.showPersianDigits)}",
                                    style = MaterialTheme.typography.labelMedium,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }

                        // Forex / Stock Market Status button (Dollar icon only)
                        val forexStatus = remember(epochMillis / 60_000L, preferences.zones) {
                            ForexMarketUtil.getStatus(epochMillis, zones = preferences.zones)
                        }
                        val isForexActive = preferences.showForexHalos && forexStatus.hasAnySessionToday
                        Surface(
                            shape = CircleShape,
                            color = if (isForexActive) {
                                Color(0xFF059669).copy(alpha = 0.92f)
                            } else {
                                MaterialTheme.colorScheme.surfaceContainerHigh.copy(alpha = 0.78f)
                            },
                            modifier = Modifier
                                .size(48.dp)
                                .clip(CircleShape)
                                .clickable(onClick = onToggleForexHalos)
                                .testTag("home_forex_dollar_button")
                        ) {
                            Box(
                                contentAlignment = Alignment.Center,
                                modifier = Modifier.fillMaxSize()
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.AttachMoney,
                                    contentDescription = "ساعت بازار بورس و فارکس",
                                    tint = when {
                                        isForexActive -> Color.White
                                        forexStatus.noZonesSelected || forexStatus.isClosedAllDay -> MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.6f)
                                        else -> MaterialTheme.colorScheme.primary
                                    },
                                    modifier = Modifier.size(24.dp)
                                )
                            }
                        }
                    }
                }
            }

            // Two symmetric circular buttons neatly positioned in the open space above the clock dial
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .widthIn(max = if (controlsVisible) 440.dp else 520.dp)
                    .padding(horizontal = 8.dp, vertical = 6.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                // Reverse-hands circular button (with 'معکوس' badge when active)
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Surface(
                        shape = CircleShape,
                        color = when {
                            isNightstand -> Color(0x22661A10)
                            preferences.isReverseHands -> MaterialTheme.colorScheme.tertiary
                            else -> MaterialTheme.colorScheme.surfaceContainerHigh.copy(
                                alpha = if (controlsVisible) 0.94f else 0.70f
                            )
                        },
                        shadowElevation = if (preferences.isReverseHands && !isNightstand) 6.dp else 2.dp,
                        modifier = Modifier
                            .size(50.dp)
                            .clip(CircleShape)
                            .border(
                                width = if (preferences.isReverseHands) 2.dp else 1.dp,
                                color = when {
                                    isNightstand -> Color(0x44883020)
                                    preferences.isReverseHands -> Color.White.copy(alpha = 0.75f)
                                    else -> MaterialTheme.colorScheme.outline.copy(
                                        alpha = if (controlsVisible) 0.65f else 0.42f
                                    )
                                },
                                shape = CircleShape
                            )
                            .clickable {
                                haptics.performHapticFeedback(HapticFeedbackType.LongPress)
                                onToggleReverseHands()
                            }
                            .testTag("toggle_reverse_hands_button")
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Icon(
                                imageVector = if (preferences.isReverseHands) {
                                    Icons.Rounded.RotateLeft
                                } else {
                                    Icons.Rounded.RotateRight
                                },
                                contentDescription = if (preferences.isReverseHands) {
                                    "حرکت معکوس عقربه‌ها فعال"
                                } else {
                                    "فعال‌سازی حرکت معکوس عقربه‌ها"
                                },
                                tint = when {
                                    isNightstand -> Color(0x99B55030)
                                    preferences.isReverseHands -> MaterialTheme.colorScheme.onTertiary
                                    else -> MaterialTheme.colorScheme.onSurfaceVariant
                                },
                                modifier = Modifier.size(23.dp)
                            )
                        }
                    }

                    AnimatedVisibility(
                        visible = preferences.isReverseHands && !isNightstand,
                        enter = fadeIn(),
                        exit = fadeOut()
                    ) {
                        Surface(
                            shape = RoundedCornerShape(12.dp),
                            color = MaterialTheme.colorScheme.tertiaryContainer.copy(alpha = 0.92f),
                            shadowElevation = 2.dp
                        ) {
                            Text(
                                text = "معکوس",
                                style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                                color = MaterialTheme.colorScheme.onTertiaryContainer,
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp)
                            )
                        }
                    }
                }

                // Always-accessible center pair: Hourly Beep ON/OFF toggle + Voice Time Assistant Mic
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Surface(
                        shape = CircleShape,
                        color = when {
                            isNightstand && preferences.hourlyChimeEnabled -> Color(0x2A184D34)
                            isNightstand -> Color(0x18182220)
                            preferences.hourlyChimeEnabled -> MaterialTheme.colorScheme.primaryContainer
                            else -> MaterialTheme.colorScheme.surfaceContainerHigh.copy(
                                alpha = if (controlsVisible) 0.94f else 0.72f
                            )
                        },
                        shadowElevation = if (preferences.hourlyChimeEnabled && !isNightstand) 4.dp else 2.dp,
                        modifier = Modifier
                            .size(50.dp)
                            .clip(CircleShape)
                            .border(
                                width = if (preferences.hourlyChimeEnabled) 1.8.dp else 1.dp,
                                color = when {
                                    isNightstand && preferences.hourlyChimeEnabled -> Color(0x8842E892)
                                    isNightstand -> Color(0x33608070)
                                    preferences.hourlyChimeEnabled -> MaterialTheme.colorScheme.primary
                                    else -> MaterialTheme.colorScheme.outline.copy(
                                        alpha = if (controlsVisible) 0.65f else 0.42f
                                    )
                                },
                                shape = CircleShape
                            )
                            .clickable {
                                haptics.performHapticFeedback(HapticFeedbackType.LongPress)
                                onToggleHourlyChime()
                            }
                            .testTag("quick_hourly_chime_toggle_button")
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Icon(
                                imageVector = if (preferences.hourlyChimeEnabled) {
                                    Icons.Rounded.NotificationsActive
                                } else {
                                    Icons.Outlined.NotificationsOff
                                },
                                contentDescription = if (preferences.hourlyChimeEnabled) {
                                    "قطع بیپ سر ساعت"
                                } else {
                                    "وصل بیپ سر ساعت"
                                },
                                tint = when {
                                    isNightstand && preferences.hourlyChimeEnabled -> Color(0xFF6FFFB0)
                                    isNightstand -> Color(0x6680A090)
                                    preferences.hourlyChimeEnabled -> MaterialTheme.colorScheme.primary
                                    else -> MaterialTheme.colorScheme.onSurfaceVariant
                                },
                                modifier = Modifier.size(22.dp)
                            )
                        }
                    }

                    Surface(
                        shape = CircleShape,
                        color = when {
                            isVoiceListening -> MaterialTheme.colorScheme.primary
                            isVoiceSpeaking -> Color(0xFF10B981)
                            isNightstand -> Color(0x18182220)
                            else -> MaterialTheme.colorScheme.surfaceContainerHigh.copy(
                                alpha = if (controlsVisible) 0.94f else 0.72f
                            )
                        },
                        shadowElevation = if ((isVoiceListening || isVoiceSpeaking) && !isNightstand) 6.dp else 2.dp,
                        modifier = Modifier
                            .size(50.dp)
                            .clip(CircleShape)
                            .border(
                                width = if (isVoiceListening || isVoiceSpeaking) 1.8.dp else 1.dp,
                                color = when {
                                    isVoiceListening -> MaterialTheme.colorScheme.primary
                                    isVoiceSpeaking -> Color(0xFF10B981)
                                    isNightstand -> Color(0x33608070)
                                    else -> MaterialTheme.colorScheme.outline.copy(
                                        alpha = if (controlsVisible) 0.65f else 0.42f
                                    )
                                },
                                shape = CircleShape
                            )
                            .combinedClickable(
                                onClick = {
                                    haptics.performHapticFeedback(HapticFeedbackType.LongPress)
                                    onVoiceAssistantClick()
                                },
                                onLongClick = {
                                    haptics.performHapticFeedback(HapticFeedbackType.LongPress)
                                    onOpenVoiceTab()
                                }
                            )
                            .testTag("quick_voice_assistant_button")
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Icon(
                                imageVector = when {
                                    !isAssistantEnabled -> Icons.Rounded.MicOff
                                    isVoiceSpeaking -> Icons.Rounded.GraphicEq
                                    else -> Icons.Rounded.Mic
                                },
                                contentDescription = if (isAssistantEnabled) {
                                    "دستیار صوتی ساعت فارسی"
                                } else {
                                    "دستیار صوتی غیرفعال است"
                                },
                                tint = when {
                                    isVoiceListening || isVoiceSpeaking -> Color.White
                                    !isAssistantEnabled -> MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.5f)
                                    isNightstand -> Color(0x886FFFB0)
                                    else -> MaterialTheme.colorScheme.primary
                                },
                                modifier = Modifier.size(23.dp)
                            )
                        }
                    }
                }

                // Nightstand / Super-LumiNova green bedside circular button
                Surface(
                    shape = CircleShape,
                    color = if (isNightstand) {
                        Color(0x2A184D34)
                    } else {
                        MaterialTheme.colorScheme.surfaceContainerHigh.copy(
                            alpha = if (controlsVisible) 0.92f else 0.70f
                        )
                    },
                    shadowElevation = 2.dp,
                    modifier = Modifier
                        .size(50.dp)
                        .clip(CircleShape)
                        .border(
                            width = if (isNightstand) 1.5.dp else 1.dp,
                            color = if (isNightstand) {
                                Color(0x8842E892)
                            } else {
                                MaterialTheme.colorScheme.outline.copy(
                                    alpha = if (controlsVisible) 0.60f else 0.42f
                                )
                            },
                            shape = CircleShape
                        )
                        .clickable {
                            haptics.performHapticFeedback(HapticFeedbackType.LongPress)
                            onToggleNightstandMode()
                        }
                        .testTag("toggle_nightstand_button")
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Icon(
                            imageVector = Icons.Rounded.Bedtime,
                            contentDescription = if (isNightstand) {
                                "خروج از حالت شبانه رومیزی"
                            } else {
                                "حالت شبانه رومیزی"
                            },
                            tint = if (isNightstand) {
                                Color(0xFF6FFFB0)
                            } else {
                                MaterialTheme.colorScheme.onSurfaceVariant
                            },
                            modifier = Modifier.size(22.dp)
                        )
                    }
                }
            }

            // Prominent large analog clock face — ALWAYS visible, centered cleanly in minimal mode
            Analog24HourClock(
                epochMillis = epochMillis,
                preferences = preferences,
                includeDateBanner = true,
                nightstandMode = isNightstand,
                elBacklight = elBacklightAnim.value,
                modifier = Modifier
                    .offset { IntOffset(burnInOffsetX, burnInOffsetY) }
                    .fillMaxWidth()
                    .widthIn(max = if (controlsVisible) 440.dp else 520.dp)
                    .padding(horizontal = if (controlsVisible) 2.dp else 6.dp)
                    .clickable(
                        interactionSource = noRippleInteraction,
                        indication = null,
                        onClick = {
                            if (preferences.background == DialBackground.RETRO_LCD) {
                                haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                elTriggerCount++
                            }
                            onToggleControls()
                        }
                    )
                    .testTag("main_clock_dial")
            )

            // Live market open/close countdown pill (compact, glanceable, tap opens details)
            if (nextMarketEvent != null && !isNightstand) {
                val eventColor = if (nextMarketEvent.isOpen) Color(0xFFF59E0B) else Color(0xFF10B981)
                val actionText = if (nextMarketEvent.isOpen) "تا بازگشایی" else "تا بسته شدن"
                Spacer(modifier = Modifier.height(6.dp))
                Surface(
                    shape = RoundedCornerShape(18.dp),
                    color = MaterialTheme.colorScheme.surfaceContainerHigh.copy(alpha = 0.88f),
                    modifier = Modifier
                        .height(48.dp)
                        .clip(RoundedCornerShape(18.dp))
                        .border(
                            width = 1.dp,
                            color = eventColor.copy(alpha = 0.65f),
                            shape = RoundedCornerShape(18.dp)
                        )
                        .clickable {
                            val matchingZone = preferences.zones.firstOrNull { it.id == nextMarketEvent.zoneId }
                            if (matchingZone != null) marketDetailZone = matchingZone
                        }
                        .testTag("market_countdown_pill")
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 14.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(7.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Schedule,
                            contentDescription = "شمارش معکوس بازار",
                            tint = eventColor,
                            modifier = Modifier.size(17.dp)
                        )
                        Text(
                            text = "${nextMarketEvent.marketNameFa}: ${nextMarketEvent.formatCountdownHms(epochMillis, preferences.showPersianDigits)} $actionText",
                            style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.SemiBold),
                            color = MaterialTheme.colorScheme.onSurface,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
            }

            // Bottom controls (hidden in minimal default view, revealed when user taps the screen)
            AnimatedVisibility(
                visible = controlsVisible,
                enter = fadeIn() + expandVertically(expandFrom = Alignment.Bottom),
                exit = fadeOut() + shrinkVertically(shrinkTowards = Alignment.Bottom)
            ) {
                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(top = 8.dp)
                ) {
                    Spacer(modifier = Modifier.height(6.dp))

                    // Interactive world zone chips: TAP toggles that zone's hand ON/OFF immediately!
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Surface(
                            shape = RoundedCornerShape(16.dp),
                            color = MaterialTheme.colorScheme.tertiaryContainer.copy(alpha = 0.65f),
                            modifier = Modifier.height(48.dp)
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 14.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Box(
                                    modifier = Modifier
                                        .size(11.dp)
                                        .clip(CircleShape)
                                        .background(MaterialTheme.colorScheme.tertiary)
                                )
                                Text(
                                    text = "محلی",
                                    style = MaterialTheme.typography.labelLarge,
                                    color = MaterialTheme.colorScheme.onTertiaryContainer
                                )
                            }
                        }

                        preferences.zones.forEach { zone ->
                            val tz = remember(zone.timeZoneId) {
                                runCatching { TimeZone.getTimeZone(zone.timeZoneId) }
                                    .getOrDefault(TimeZone.getDefault())
                            }
                            val zTime = PersianCalendarUtil.formatTime(
                                epochMillis = epochMillis,
                                timeZone = tz,
                                includeSeconds = false,
                                usePersianDigits = preferences.showPersianDigits
                            )
                            val handColor = Color(zone.colorArgb)
                            val isVisible = zone.isVisible

                            Surface(
                                shape = RoundedCornerShape(16.dp),
                                color = if (isVisible) {
                                    MaterialTheme.colorScheme.surfaceContainerHigh
                                } else {
                                    MaterialTheme.colorScheme.surfaceContainerLow
                                },
                                modifier = Modifier
                                    .height(48.dp)
                                    .alpha(if (isVisible) 1f else 0.56f)
                                    .clip(RoundedCornerShape(16.dp))
                                    .border(
                                        width = if (isVisible) 1.5.dp else 1.dp,
                                        color = if (isVisible) {
                                            handColor.copy(alpha = 0.72f)
                                        } else {
                                            MaterialTheme.colorScheme.outline
                                        },
                                        shape = RoundedCornerShape(16.dp)
                                    )
                                    .combinedClickable(
                                        onClick = { onToggleZoneVisibility(zone) },
                                        onLongClick = {
                                            haptics.performHapticFeedback(HapticFeedbackType.LongPress)
                                            marketDetailZone = zone
                                        }
                                    )
                                    .testTag("zone_chip_${zone.timeZoneId}")
                            ) {
                                Row(
                                    modifier = Modifier.padding(horizontal = 14.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    if (isVisible) {
                                        Box(
                                            modifier = Modifier
                                                .size(11.dp)
                                                .clip(CircleShape)
                                                .background(handColor)
                                        )
                                    } else {
                                        Icon(
                                            imageVector = Icons.Rounded.VisibilityOff,
                                            contentDescription = "عقربه پنهان",
                                            tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                            modifier = Modifier.size(14.dp)
                                        )
                                    }
                                    Text(
                                        text = zone.cityNameFa,
                                        style = MaterialTheme.typography.labelLarge,
                                        color = if (isVisible) {
                                            MaterialTheme.colorScheme.onSurface
                                        } else {
                                            MaterialTheme.colorScheme.onSurfaceVariant
                                        }
                                    )
                                    Text(
                                        text = zTime,
                                        style = MaterialTheme.typography.labelMedium,
                                        color = if (isVisible) handColor else MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                    if (isVisible && preferences.showForexHalos) {
                                        val session = remember(epochMillis / 60_000L, zone) {
                                            ForexMarketUtil.scheduleForTimeZone(zone.timeZoneId)?.let { schedule ->
                                                ForexMarketUtil.computeSession(
                                                    zoneId = zone.id,
                                                    cityNameFa = zone.cityNameFa,
                                                    colorArgb = zone.colorArgb,
                                                    schedule = schedule,
                                                    epochMillis = epochMillis,
                                                    localTz = tz,
                                                    cityTimeZoneId = zone.timeZoneId
                                                )
                                            }
                                        }
                                        if (session != null && session.drawsHaloToday) {
                                            Text(
                                                text = session.formatLocalRange(preferences.showPersianDigits),
                                                style = MaterialTheme.typography.labelSmall,
                                                color = when (session.state) {
                                                    ForexMarketUtil.SessionState.OPEN_NOW -> Color(0xFF10B981)
                                                    ForexMarketUtil.SessionState.UPCOMING_TODAY -> handColor.copy(alpha = 0.9f)
                                                    else -> MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.7f)
                                                }
                                            )
                                        }
                                    }
                                }
                            }
                        }

                        if (preferences.showForexHalos) {
                            val overlap = remember(epochMillis / 60_000L, preferences.zones) {
                                ForexMarketUtil.getStatus(epochMillis, zones = preferences.zones).overlap
                            }
                            if (overlap != null) {
                                Surface(
                                    shape = RoundedCornerShape(16.dp),
                                    color = if (overlap.isLiveNow) Color(0xFFFACC15).copy(alpha = 0.28f) else Color(0xFFFACC15).copy(alpha = 0.14f),
                                    modifier = Modifier
                                        .height(48.dp)
                                        .border(
                                            width = 1.dp,
                                            color = Color(0xFFFACC15).copy(alpha = if (overlap.isLiveNow) 0.9f else 0.55f),
                                            shape = RoundedCornerShape(16.dp)
                                        )
                                        .testTag("overlap_badge_chip")
                                ) {
                                    Row(
                                        modifier = Modifier.padding(horizontal = 12.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                                    ) {
                                        Box(
                                            modifier = Modifier
                                                .size(9.dp)
                                                .clip(CircleShape)
                                                .background(Color(0xFFFACC15))
                                        )
                                        Text(
                                            text = if (overlap.isLiveNow) {
                                                "همپوشانی فعال (${overlap.formatLocalRange(TimeZone.getDefault(), preferences.showPersianDigits)})"
                                            } else {
                                                "همپوشانی لندن و نیویورک ${overlap.formatLocalRange(TimeZone.getDefault(), preferences.showPersianDigits)}"
                                            },
                                            style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.SemiBold),
                                            color = Color(0xFFFDE047)
                                        )
                                    }
                                }
                            }
                        }

                        if (preferences.zones.size < ClockPreferences.MAX_ZONES) {
                            OutlinedButton(
                                onClick = onAddZoneClick,
                                shape = RoundedCornerShape(16.dp),
                                modifier = Modifier
                                    .height(48.dp)
                                    .testTag("quick_add_zone_button")
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.Add,
                                    contentDescription = null,
                                    modifier = Modifier.size(18.dp)
                                )
                                Spacer(modifier = Modifier.width(4.dp))
                                Text("افزودن")
                            }
                        }
                    }

                    Spacer(modifier = Modifier.height(14.dp))

                    // Quick actions: Style + 4x4 widget
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        FilledTonalButton(
                            onClick = onOpenStyleTab,
                            shape = RoundedCornerShape(16.dp),
                            modifier = Modifier
                                .weight(1f)
                                .height(50.dp)
                                .testTag("open_style_button")
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Palette,
                                contentDescription = null,
                                modifier = Modifier.size(18.dp)
                            )
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(
                                text = bgLabel,
                                maxLines = 1,
                                textAlign = TextAlign.Center
                            )
                        }

                        OutlinedButton(
                            onClick = onPinWidgetClick,
                            shape = RoundedCornerShape(16.dp),
                            modifier = Modifier
                                .weight(1f)
                                .height(50.dp)
                                .testTag("home_pin_widget_button")
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Widgets,
                                contentDescription = null,
                                modifier = Modifier.size(18.dp)
                            )
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(
                                text = "ویجت 4×4",
                                maxLines = 1
                            )
                        }
                    }

                    Spacer(modifier = Modifier.height(6.dp))

                    val homeContext = LocalContext.current
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(2.dp)
                    ) {
                        Text(
                            text = "ساعت ۲۴ • Vahidrum v1.2.2",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.65f)
                        )
                        IconButton(
                            onClick = {
                                val shareText = homeContext.getString(R.string.share_app_text)
                                val sendIntent = Intent(Intent.ACTION_SEND).apply {
                                    type = "text/plain"
                                    putExtra(Intent.EXTRA_TEXT, shareText)
                                }
                                runCatching {
                                    homeContext.startActivity(
                                        Intent.createChooser(sendIntent, "اشتراک‌گذاری برنامه")
                                    )
                                }
                            },
                            modifier = Modifier.testTag("home_share_app_button")
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Share,
                                contentDescription = "اشتراک‌گذاری برنامه",
                                tint = MaterialTheme.colorScheme.primary.copy(alpha = 0.85f),
                                modifier = Modifier.size(18.dp)
                            )
                        }
                    }

                    Spacer(modifier = Modifier.height(4.dp))
                }
            }
        }
    }

    marketDetailZone?.let { zone ->
        val schedule = remember(zone.timeZoneId) { ForexMarketUtil.scheduleForTimeZone(zone.timeZoneId) }
        val zoneTz = remember(zone.timeZoneId) {
            runCatching { TimeZone.getTimeZone(zone.timeZoneId) }.getOrDefault(TimeZone.getDefault())
        }
        val session = remember(epochMillis / 60_000L, zone, schedule) {
            schedule?.let {
                ForexMarketUtil.computeSession(
                    zoneId = zone.id,
                    cityNameFa = zone.cityNameFa,
                    colorArgb = zone.colorArgb,
                    schedule = it,
                    epochMillis = epochMillis,
                    localTz = zoneTz,
                    cityTimeZoneId = zone.timeZoneId
                )
            }
        }
        AlertDialog(
            onDismissRequest = { marketDetailZone = null },
            title = {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Box(
                        modifier = Modifier
                            .size(14.dp)
                            .clip(CircleShape)
                            .background(Color(zone.colorArgb))
                    )
                    Text(
                        text = session?.marketNameFa ?: zone.cityNameFa,
                        style = MaterialTheme.typography.titleLarge
                    )
                }
            },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    if (session == null) {
                        Text("اطلاعات بازار بورس برای این منطقه ثبت نشده است.")
                    } else {
                        val stateLabel = when (session.state) {
                            ForexMarketUtil.SessionState.OPEN_NOW -> "وضعیت: باز و در حال معامله"
                            ForexMarketUtil.SessionState.UPCOMING_TODAY -> "وضعیت: امروز باز خواهد شد"
                            ForexMarketUtil.SessionState.ENDED_TODAY -> "وضعیت: معاملات امروز به پایان رسیده"
                            ForexMarketUtil.SessionState.CLOSED_TODAY -> {
                                if (session.holidayNameFa != null) {
                                    "وضعیت: تعطیل رسمی (${session.holidayNameFa})"
                                } else {
                                    "وضعیت: تعطیل پایان هفته"
                                }
                            }
                        }
                        Text(
                            text = stateLabel,
                            style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                            color = when (session.state) {
                                ForexMarketUtil.SessionState.OPEN_NOW -> Color(0xFF10B981)
                                ForexMarketUtil.SessionState.UPCOMING_TODAY -> Color(0xFFF59E0B)
                                ForexMarketUtil.SessionState.CLOSED_TODAY -> Color(0xFFEF4444)
                                else -> MaterialTheme.colorScheme.onSurfaceVariant
                            }
                        )
                        Text(
                            text = session.formatCountdown(epochMillis, preferences.showPersianDigits),
                            style = MaterialTheme.typography.bodyLarge.copy(fontWeight = FontWeight.SemiBold),
                            color = MaterialTheme.colorScheme.primary
                        )
                        Text(
                            text = "ساعت کاری (${zone.cityNameFa}): ${session.formatLocalRange(preferences.showPersianDigits)}",
                            style = MaterialTheme.typography.bodyMedium
                        )
                        Text(
                            text = "معادل ساعت محلی شما: ${session.formatDeviceLocalRange(TimeZone.getDefault(), preferences.showPersianDigits)}",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = {
                    onToggleZoneVisibility(zone)
                    marketDetailZone = null
                }) {
                    Text(if (zone.isVisible) "مخفی کردن عقربه" else "فعال کردن عقربه")
                }
            },
            dismissButton = {
                TextButton(onClick = { marketDetailZone = null }) {
                    Text("بستن")
                }
            }
        )
    }
}

@Composable
private fun PersianWeekStrip(
    todayCalendarDay: Int,
    modifier: Modifier = Modifier
) {
    Surface(
        shape = RoundedCornerShape(16.dp),
        color = MaterialTheme.colorScheme.surfaceContainerHigh.copy(alpha = 0.72f),
        modifier = modifier
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 4.dp, vertical = 6.dp),
            horizontalArrangement = Arrangement.SpaceEvenly,
            verticalAlignment = Alignment.CenterVertically
        ) {
            AlarmItem.PersianWeekOrder.forEach { day ->
                val isToday = day == todayCalendarDay
                val dayLabel = when (day) {
                    Calendar.SATURDAY -> "شنبه"
                    Calendar.SUNDAY -> "۱شنبه"
                    Calendar.MONDAY -> "۲شنبه"
                    Calendar.TUESDAY -> "۳شنبه"
                    Calendar.WEDNESDAY -> "۴شنبه"
                    Calendar.THURSDAY -> "۵شنبه"
                    Calendar.FRIDAY -> "جمعه"
                    else -> ""
                }
                Box(
                    contentAlignment = Alignment.Center,
                    modifier = Modifier
                        .weight(1f)
                        .clip(RoundedCornerShape(11.dp))
                        .background(
                            if (isToday) MaterialTheme.colorScheme.primary else Color.Transparent
                        )
                        .padding(vertical = 6.dp, horizontal = 2.dp)
                ) {
                    Text(
                        text = dayLabel,
                        style = MaterialTheme.typography.labelSmall.copy(
                            fontSize = 11.sp,
                            fontWeight = if (isToday) FontWeight.Bold else FontWeight.Medium
                        ),
                        color = if (isToday) {
                            MaterialTheme.colorScheme.onPrimary
                        } else {
                            MaterialTheme.colorScheme.onSurfaceVariant
                        },
                        maxLines = 1,
                        overflow = TextOverflow.Clip,
                        textAlign = TextAlign.Center
                    )
                }
            }
        }
    }
}

private tailrec fun Context.findActivity(): Activity? = when (this) {
    is Activity -> this
    is ContextWrapper -> baseContext.findActivity()
    else -> null
}
