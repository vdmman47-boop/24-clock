package com.example.ui.screens

import android.content.Intent
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import androidx.compose.foundation.Image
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
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.AddPhotoAlternate
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.ColorLens
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.Mic
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Remove
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material.icons.rounded.VolumeUp
import androidx.compose.material.icons.rounded.Widgets
import androidx.compose.material3.AlertDialog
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
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.model.ClockPreferences
import com.example.model.DialBackground
import com.example.model.HourlyChimeStyle
import com.example.ui.clock.Analog24HourClock
import com.example.ui.components.HandColorPicker
import com.example.util.PersianCalendarUtil
import com.example.util.SolarTimesUtil
import com.example.widget.WidgetSize
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File

@Composable
fun DialStyleScreen(
    epochMillis: Long,
    preferences: ClockPreferences,
    onSelectBackground: (DialBackground) -> Unit,
    onPickPhoto: () -> Unit,
    onRemovePhoto: () -> Unit,
    onDarkThemeChange: (Boolean) -> Unit,
    on12HourModeChange: (Boolean) -> Unit,
    onReverseHandsChange: (Boolean) -> Unit,
    onBezelColorChange: (Long) -> Unit,
    onShowSunArcChange: (Boolean) -> Unit,
    onHourlyChimeChange: (Boolean) -> Unit,
    onHourlyChimeStyleChange: (HourlyChimeStyle) -> Unit,
    onHourlyChimeVolumeChange: (Float) -> Unit,
    onPreviewHourlyChime: () -> Unit,
    onMarketAlertsChange: (Boolean) -> Unit,
    onQuietHoursEnabledChange: (Boolean) -> Unit,
    onQuietStartHourChange: (Int) -> Unit,
    onQuietEndHourChange: (Int) -> Unit,
    onNightstandModeChange: (Boolean) -> Unit,
    onWidgetGlassChange: (Boolean) -> Unit,
    onPersianDigitsChange: (Boolean) -> Unit,
    onMinuteTicksChange: (Boolean) -> Unit,
    onPinWidgetClick: (WidgetSize) -> Unit,
    modifier: Modifier = Modifier
) {
    val customPhotoFileExists = remember(preferences.customPhotoPath) {
        preferences.customPhotoPath?.let { File(it).exists() } == true
    }
    var showBezelColorDialog by remember { mutableStateOf(false) }
    val sunTimes = remember(epochMillis / 3_600_000L) {
        SolarTimesUtil.computeForDate(epochMillis)
    }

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
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 16.dp, vertical = 14.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            Text(
                text = "ظاهر و پس‌زمینه ساعت",
                style = MaterialTheme.typography.headlineSmall
            )

            // Live interactive preview
            Box(
                modifier = Modifier.fillMaxWidth(),
                contentAlignment = Alignment.Center
            ) {
                Analog24HourClock(
                    epochMillis = epochMillis,
                    preferences = preferences,
                    includeDateBanner = true,
                    modifier = Modifier.size(220.dp)
                )
            }

            // Dial background gallery (now includes Faravahar!)
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text(
                    text = "طرح پس‌زمینه صفحه",
                    style = MaterialTheme.typography.titleMedium
                )
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    BackgroundThumbnailCard(
                        title = "کرم و طوسی",
                        selected = preferences.background == DialBackground.CLEAN,
                        drawableRes = null,
                        customPhotoPath = null,
                        isCleanSplit = true,
                        onClick = { onSelectBackground(DialBackground.CLEAN) },
                        modifier = Modifier.testTag("bg_option_clean")
                    )
                    BackgroundThumbnailCard(
                        title = "مینیمال",
                        selected = preferences.background == DialBackground.MINIMAL_DISC,
                        drawableRes = null,
                        customPhotoPath = null,
                        isCleanSplit = false,
                        previewContent = {
                            Analog24HourClock(
                                epochMillis = epochMillis,
                                preferences = preferences.copy(
                                    background = DialBackground.MINIMAL_DISC,
                                    showForexHalos = false
                                ),
                                includeDateBanner = false,
                                enableSmoothSweep = false,
                                modifier = Modifier.fillMaxSize()
                            )
                        },
                        onClick = { onSelectBackground(DialBackground.MINIMAL_DISC) },
                        modifier = Modifier.testTag("bg_option_minimal_disc")
                    )
                    BackgroundThumbnailCard(
                        title = "لامپ نیکسی",
                        selected = preferences.background == DialBackground.NIXIE_TUBE,
                        drawableRes = null,
                        customPhotoPath = null,
                        isCleanSplit = false,
                        previewContent = {
                            Analog24HourClock(
                                epochMillis = epochMillis,
                                preferences = preferences.copy(
                                    background = DialBackground.NIXIE_TUBE,
                                    showForexHalos = false
                                ),
                                includeDateBanner = false,
                                enableSmoothSweep = false,
                                modifier = Modifier.fillMaxSize()
                            )
                        },
                        onClick = { onSelectBackground(DialBackground.NIXIE_TUBE) },
                        modifier = Modifier.testTag("bg_option_nixie_tube")
                    )
                    BackgroundThumbnailCard(
                        title = "دیجیتال کلاسیک",
                        selected = preferences.background == DialBackground.RETRO_LCD,
                        drawableRes = null,
                        customPhotoPath = null,
                        isCleanSplit = false,
                        previewContent = {
                            Analog24HourClock(
                                epochMillis = epochMillis,
                                preferences = preferences.copy(
                                    background = DialBackground.RETRO_LCD,
                                    showForexHalos = false
                                ),
                                includeDateBanner = false,
                                enableSmoothSweep = false,
                                modifier = Modifier.fillMaxSize()
                            )
                        },
                        onClick = { onSelectBackground(DialBackground.RETRO_LCD) },
                        modifier = Modifier.testTag("bg_option_retro_lcd")
                    )
                    BackgroundThumbnailCard(
                        title = "فرش ایرانی",
                        selected = preferences.background == DialBackground.CARPET,
                        drawableRes = R.drawable.img_bg_carpet,
                        customPhotoPath = null,
                        isCleanSplit = false,
                        onClick = { onSelectBackground(DialBackground.CARPET) },
                        modifier = Modifier.testTag("bg_option_carpet")
                    )
                    BackgroundThumbnailCard(
                        title = "نقشه ایران",
                        selected = preferences.background == DialBackground.IRAN_MAP,
                        drawableRes = R.drawable.img_bg_iran,
                        customPhotoPath = null,
                        isCleanSplit = false,
                        onClick = { onSelectBackground(DialBackground.IRAN_MAP) },
                        modifier = Modifier.testTag("bg_option_iran")
                    )
                    BackgroundThumbnailCard(
                        title = "شیر و خورشید",
                        selected = preferences.background == DialBackground.LION_SUN,
                        drawableRes = R.drawable.img_bg_lion_sun,
                        customPhotoPath = null,
                        isCleanSplit = false,
                        onClick = { onSelectBackground(DialBackground.LION_SUN) },
                        modifier = Modifier.testTag("bg_option_lion_sun")
                    )
                    BackgroundThumbnailCard(
                        title = "فروهر",
                        selected = preferences.background == DialBackground.FARAVAHAR,
                        drawableRes = R.drawable.img_bg_faravahar,
                        customPhotoPath = null,
                        isCleanSplit = false,
                        onClick = { onSelectBackground(DialBackground.FARAVAHAR) },
                        modifier = Modifier.testTag("bg_option_faravahar")
                    )
                    BackgroundThumbnailCard(
                        title = "عکس شخصی",
                        selected = preferences.background == DialBackground.CUSTOM_PHOTO,
                        drawableRes = null,
                        customPhotoPath = preferences.customPhotoPath.takeIf { customPhotoFileExists },
                        isCleanSplit = false,
                        onClick = {
                            if (customPhotoFileExists) {
                                onSelectBackground(DialBackground.CUSTOM_PHOTO)
                            } else {
                                onPickPhoto()
                            }
                        },
                        modifier = Modifier.testTag("bg_option_custom")
                    )
                }

                // Personal Photo Picker actions (zero storage permission Android Photo Picker)
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Button(
                        onClick = onPickPhoto,
                        shape = RoundedCornerShape(16.dp),
                        modifier = Modifier
                            .weight(1f)
                            .height(48.dp)
                            .testTag("pick_photo_button")
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.AddPhotoAlternate,
                            contentDescription = null,
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(if (customPhotoFileExists) "تغییر عکس شخصی" else "انتخاب عکس شخصی")
                    }

                    if (customPhotoFileExists) {
                        OutlinedButton(
                            onClick = onRemovePhoto,
                            shape = RoundedCornerShape(16.dp),
                            modifier = Modifier
                                .height(48.dp)
                                .testTag("remove_photo_button")
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.DeleteOutline,
                                contentDescription = "حذف عکس",
                                modifier = Modifier.size(18.dp)
                            )
                            Spacer(modifier = Modifier.width(4.dp))
                            Text("حذف")
                        }
                    }
                }
            }

            // Bezel / outer ring color customization
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text(
                    text = "رنگ قاب دور ساعت",
                    style = MaterialTheme.typography.titleMedium
                )
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    ClockPreferences.BezelPalette.forEach { preset ->
                        val isSelected = preferences.bezelColorArgb == preset.colorArgb
                        val base = Color(preset.colorArgb)
                        val light = Color(
                            red = (base.red + (1f - base.red) * 0.44f).coerceIn(0f, 1f),
                            green = (base.green + (1f - base.green) * 0.44f).coerceIn(0f, 1f),
                            blue = (base.blue + (1f - base.blue) * 0.44f).coerceIn(0f, 1f)
                        )
                        val dark = Color(
                            red = (base.red * 0.54f).coerceIn(0f, 1f),
                            green = (base.green * 0.54f).coerceIn(0f, 1f),
                            blue = (base.blue * 0.54f).coerceIn(0f, 1f)
                        )
                        Column(
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(4.dp),
                            modifier = Modifier
                                .minimumInteractiveComponentSize()
                                .clip(RoundedCornerShape(14.dp))
                                .clickable { onBezelColorChange(preset.colorArgb) }
                                .padding(horizontal = 4.dp, vertical = 4.dp)
                                .testTag("bezel_preset_${preset.colorArgb}")
                        ) {
                            Box(
                                contentAlignment = Alignment.Center,
                                modifier = Modifier
                                    .size(48.dp)
                                    .clip(CircleShape)
                                    .background(
                                        Brush.linearGradient(listOf(light, dark, base, light))
                                    )
                                    .border(
                                        width = if (isSelected) 3.dp else 1.dp,
                                        color = if (isSelected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outline,
                                        shape = CircleShape
                                    )
                            ) {
                                if (isSelected) {
                                    Box(
                                        modifier = Modifier
                                            .size(22.dp)
                                            .clip(CircleShape)
                                            .background(Color(0xBB000000)),
                                        contentAlignment = Alignment.Center
                                    ) {
                                        Icon(
                                            imageVector = Icons.Rounded.Check,
                                            contentDescription = "انتخاب‌شده",
                                            tint = Color.White,
                                            modifier = Modifier.size(14.dp)
                                        )
                                    }
                                }
                            }
                            Text(
                                text = preset.nameFa,
                                style = MaterialTheme.typography.labelSmall,
                                color = if (isSelected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }

                    // Custom HSV color picker button
                    Column(
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(4.dp),
                        modifier = Modifier
                            .minimumInteractiveComponentSize()
                            .clip(RoundedCornerShape(14.dp))
                            .clickable { showBezelColorDialog = true }
                            .padding(horizontal = 4.dp, vertical = 4.dp)
                            .testTag("bezel_custom_color_button")
                    ) {
                        Box(
                            contentAlignment = Alignment.Center,
                            modifier = Modifier
                                .size(48.dp)
                                .clip(CircleShape)
                                .background(MaterialTheme.colorScheme.surfaceContainerHighest)
                                .border(
                                    width = 1.5.dp,
                                    color = MaterialTheme.colorScheme.primary.copy(alpha = 0.6f),
                                    shape = CircleShape
                                )
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.ColorLens,
                                contentDescription = "رنگ دلخواه قاب",
                                tint = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.size(22.dp)
                            )
                        }
                        Text(
                            text = "دلخواه",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.primary
                        )
                    }
                }
            }

            // Toggle switches card
            Card(
                shape = RoundedCornerShape(22.dp),
                colors = CardDefaults.cardColors(
                    containerColor = MaterialTheme.colorScheme.surfaceContainerHigh
                )
            ) {
                Column(modifier = Modifier.padding(vertical = 6.dp)) {
                    StyleToggleRow(
                        title = "حالت 12 ساعته (خاموش = 24 ساعته)",
                        checked = preferences.is12HourMode,
                        onCheckedChange = on12HourModeChange,
                        testTag = "switch_12_hour_mode"
                    )
                    StyleToggleRow(
                        title = "حرکت معکوس عقربه‌ها (خلاف جهت)",
                        checked = preferences.isReverseHands,
                        onCheckedChange = onReverseHandsChange,
                        testTag = "switch_reverse_hands"
                    )
                    StyleToggleRow(
                        title = "قوس طلوع و غروب آفتاب (نمای 24 ساعته)",
                        checked = preferences.showSunArc,
                        onCheckedChange = onShowSunArcChange,
                        testTag = "switch_sun_arc"
                    )
                    if (preferences.showSunArc) {
                        Text(
                            text = "امروز: طلوع ${sunTimes.formatSunrise(preferences.showPersianDigits)} • غروب ${sunTimes.formatSunset(preferences.showPersianDigits)}",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.padding(horizontal = 16.dp, vertical = 2.dp)
                        )
                    }
                    StyleToggleRow(
                        title = "بیپ سر ساعت (مثل ساعت سیکو)",
                        checked = preferences.hourlyChimeEnabled,
                        onCheckedChange = onHourlyChimeChange,
                        testTag = "switch_hourly_chime"
                    )
                    StyleToggleRow(
                        title = "هشدار باز و بسته شدن بازارهای بورس",
                        checked = preferences.marketAlertsEnabled,
                        onCheckedChange = onMarketAlertsChange,
                        testTag = "switch_market_alerts"
                    )
                    if (preferences.hourlyChimeEnabled) {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 16.dp, vertical = 4.dp),
                            verticalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Text(
                                text = "انتخاب صدای بیپ سر ساعت (پیش‌نمایش با لمس)",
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
                                        selected = preferences.hourlyChimeStyle == style,
                                        onClick = { onHourlyChimeStyleChange(style) },
                                        label = { Text(style.labelFa) },
                                        modifier = Modifier
                                            .height(48.dp)
                                            .testTag("style_chime_chip_${style.key}")
                                    )
                                }
                            }

                            val chimeVolPct = PersianCalendarUtil.localizeDigits(
                                "${(preferences.hourlyChimeVolume * 100).toInt()}٪",
                                preferences.showPersianDigits
                            )
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween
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
                                        text = "بلندی صدای بیپ ($chimeVolPct)",
                                        style = MaterialTheme.typography.labelLarge,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                                IconButton(
                                    onClick = onPreviewHourlyChime,
                                    modifier = Modifier.testTag("style_preview_chime_button")
                                ) {
                                    Icon(
                                        imageVector = Icons.Rounded.PlayArrow,
                                        contentDescription = "پخش نمونه بیپ",
                                        tint = MaterialTheme.colorScheme.primary
                                    )
                                }
                            }
                            Slider(
                                value = preferences.hourlyChimeVolume,
                                onValueChange = onHourlyChimeVolumeChange,
                                onValueChangeFinished = onPreviewHourlyChime,
                                valueRange = 0.05f..1.0f,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .testTag("style_chime_volume_slider")
                            )
                        }
                        StyleToggleRow(
                            title = "ساعات سکوت بیپ سر ساعت",
                            checked = preferences.quietHoursEnabled,
                            onCheckedChange = onQuietHoursEnabledChange,
                            testTag = "switch_quiet_hours"
                        )
                        if (preferences.quietHoursEnabled) {
                            QuietHoursRow(
                                startHour = preferences.quietStartHour,
                                endHour = preferences.quietEndHour,
                                usePersianDigits = preferences.showPersianDigits,
                                onStartHourChange = onQuietStartHourChange,
                                onEndHourChange = onQuietEndHourChange
                            )
                        }
                    }
                    StyleToggleRow(
                        title = "حالت شبانه رومیزی (Nightstand)",
                        checked = preferences.isNightstandMode,
                        onCheckedChange = onNightstandModeChange,
                        testTag = "switch_nightstand_mode"
                    )
                    StyleToggleRow(
                        title = "حالت تاریک برنامه (Dark Theme)",
                        checked = preferences.isDarkTheme,
                        onCheckedChange = onDarkThemeChange,
                        testTag = "switch_dark_theme"
                    )
                    StyleToggleRow(
                        title = "اعداد فارسی (خاموش = انگلیسی)",
                        checked = preferences.showPersianDigits,
                        onCheckedChange = onPersianDigitsChange,
                        testTag = "switch_persian_digits"
                    )
                    StyleToggleRow(
                        title = "خطوط دقیقه‌ای",
                        checked = preferences.showMinuteTicks,
                        onCheckedChange = onMinuteTicksChange,
                        testTag = "switch_ticks"
                    )
                }
            }

            // Home screen widgets card (4x4, 4x2, 2x2 + transparent glass mode)
            Card(
                shape = RoundedCornerShape(22.dp),
                colors = CardDefaults.cardColors(
                    containerColor = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.4f)
                ),
                modifier = Modifier
                    .fillMaxWidth()
                    .border(
                        width = 1.dp,
                        color = MaterialTheme.colorScheme.primary.copy(alpha = 0.5f),
                        shape = RoundedCornerShape(22.dp)
                    )
            ) {
                Column(
                    modifier = Modifier.padding(18.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(
                            imageVector = Icons.Rounded.Widgets,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(26.dp)
                        )
                        Spacer(modifier = Modifier.width(10.dp))
                        Column {
                            Text(
                                text = "ویجت‌های صفحه اصلی (4×4، 4×2 و 2×2)",
                                style = MaterialTheme.typography.titleMedium
                            )
                            Text(
                                text = "تمامی تغییرات رنگ قاب، عقربه‌ها، قوس آفتاب، حالت معکوس و عکس شخصی روی همه ویجت‌ها اعمال می‌شوند.",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }

                    StyleToggleRow(
                        title = "پس‌زمینه شیشه‌ای و شفاف ویجت",
                        checked = preferences.widgetGlassBackground,
                        onCheckedChange = onWidgetGlassChange,
                        testTag = "switch_widget_glass"
                    )

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Button(
                            onClick = { onPinWidgetClick(WidgetSize.SIZE_4X4) },
                            shape = RoundedCornerShape(14.dp),
                            modifier = Modifier
                                .weight(1f)
                                .height(48.dp)
                                .testTag("style_pin_widget_button")
                        ) {
                            Text("4×4", maxLines = 1)
                        }
                        OutlinedButton(
                            onClick = { onPinWidgetClick(WidgetSize.SIZE_4X2) },
                            shape = RoundedCornerShape(14.dp),
                            modifier = Modifier
                                .weight(1f)
                                .height(48.dp)
                                .testTag("style_pin_widget_4x2_button")
                        ) {
                            Text("4×2", maxLines = 1)
                        }
                        OutlinedButton(
                            onClick = { onPinWidgetClick(WidgetSize.SIZE_2X2) },
                            shape = RoundedCornerShape(14.dp),
                            modifier = Modifier
                                .weight(1f)
                                .height(48.dp)
                                .testTag("style_pin_widget_2x2_button")
                        ) {
                            Text("2×2", maxLines = 1)
                        }
                    }

                    FilledTonalButton(
                        onClick = { onPinWidgetClick(WidgetSize.VOICE_MIC) },
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(48.dp)
                            .testTag("style_pin_voice_widget_button")
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Mic,
                            contentDescription = null,
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("افزودن ویجت میکروفون دستیار صوتی")
                    }
                }
            }

            // Creator credit card with Play Store share action
            val shareContext = LocalContext.current
            Card(
                shape = RoundedCornerShape(18.dp),
                colors = CardDefaults.cardColors(
                    containerColor = MaterialTheme.colorScheme.surfaceContainerLow
                ),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("creator_credit_card")
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 14.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.Center
                    ) {
                        Box(
                            modifier = Modifier
                                .size(34.dp)
                                .clip(RoundedCornerShape(8.dp))
                                .background(Color.Black),
                            contentAlignment = Alignment.Center
                        ) {
                            Image(
                                painter = painterResource(id = R.drawable.img_launcher_logo),
                                contentDescription = "لوگو Vahidrum",
                                modifier = Modifier.size(26.dp)
                            )
                        }
                        Spacer(modifier = Modifier.width(10.dp))
                        Text(
                            text = "سازنده برنامه: Vahidrum v1.2.2",
                            style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold),
                            color = MaterialTheme.colorScheme.onSurface
                        )
                    }

                    FilledTonalButton(
                        onClick = {
                            val shareText = shareContext.getString(R.string.share_app_text)
                            val sendIntent = Intent(Intent.ACTION_SEND).apply {
                                type = "text/plain"
                                putExtra(Intent.EXTRA_TEXT, shareText)
                            }
                            runCatching {
                                shareContext.startActivity(
                                    Intent.createChooser(sendIntent, "اشتراک‌گذاری برنامه")
                                )
                            }
                        },
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(48.dp)
                            .testTag("share_app_button")
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Share,
                            contentDescription = "اشتراک‌گذاری برنامه",
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Text("اشتراک‌گذاری برنامه در گوگل‌پلی")
                    }
                }
            }

            Spacer(modifier = Modifier.height(12.dp))
        }
    }

    if (showBezelColorDialog) {
        AlertDialog(
            onDismissRequest = { showBezelColorDialog = false },
            title = {
                Text(
                    text = "انتخاب رنگ دلخواه قاب دور ساعت",
                    style = MaterialTheme.typography.titleLarge
                )
            },
            text = {
                HandColorPicker(
                    selectedColorArgb = preferences.bezelColorArgb,
                    onColorSelected = onBezelColorChange
                )
            },
            confirmButton = {
                TextButton(onClick = { showBezelColorDialog = false }) {
                    Text("تأیید")
                }
            }
        )
    }
}

@Composable
private fun QuietHoursRow(
    startHour: Int,
    endHour: Int,
    usePersianDigits: Boolean,
    onStartHourChange: (Int) -> Unit,
    onEndHourChange: (Int) -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 12.dp, vertical = 6.dp),
        horizontalArrangement = Arrangement.SpaceEvenly,
        verticalAlignment = Alignment.CenterVertically
    ) {
        HourStepperChip(
            label = "از ساعت",
            hour = startHour,
            usePersianDigits = usePersianDigits,
            onChange = onStartHourChange,
            testTagPrefix = "quiet_start"
        )
        HourStepperChip(
            label = "تا ساعت",
            hour = endHour,
            usePersianDigits = usePersianDigits,
            onChange = onEndHourChange,
            testTagPrefix = "quiet_end"
        )
    }
}

@Composable
private fun HourStepperChip(
    label: String,
    hour: Int,
    usePersianDigits: Boolean,
    onChange: (Int) -> Unit,
    testTagPrefix: String
) {
    val formatted = PersianCalendarUtil.localizeDigits(
        "${hour.toString().padStart(2, '0')}:00",
        usePersianDigits
    )
    Column(horizontalAlignment = Alignment.CenterHorizontally) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        Row(verticalAlignment = Alignment.CenterVertically) {
            IconButton(
                onClick = { onChange((hour + 23) % 24) },
                modifier = Modifier.testTag("${testTagPrefix}_minus")
            ) {
                Icon(Icons.Rounded.Remove, contentDescription = "کاهش ساعت")
            }
            Text(
                text = formatted,
                style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                color = MaterialTheme.colorScheme.primary
            )
            IconButton(
                onClick = { onChange((hour + 1) % 24) },
                modifier = Modifier.testTag("${testTagPrefix}_plus")
            ) {
                Icon(Icons.Rounded.Add, contentDescription = "افزایش ساعت")
            }
        }
    }
}

@Composable
private fun StyleToggleRow(
    title: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit,
    testTag: String
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable { onCheckedChange(!checked) }
            .padding(horizontal = 16.dp, vertical = 10.dp)
            .testTag(testTag),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(
            text = title,
            style = MaterialTheme.typography.bodyLarge,
            modifier = Modifier.weight(1f)
        )
        Spacer(modifier = Modifier.width(12.dp))
        Switch(
            checked = checked,
            onCheckedChange = onCheckedChange
        )
    }
}

@Composable
private fun BackgroundThumbnailCard(
    title: String,
    selected: Boolean,
    drawableRes: Int?,
    customPhotoPath: String?,
    isCleanSplit: Boolean,
    previewContent: (@Composable () -> Unit)? = null,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    var thumb by remember { mutableStateOf<Bitmap?>(null) }

    LaunchedEffect(drawableRes, customPhotoPath) {
        thumb = withContext(Dispatchers.IO) {
            when {
                drawableRes != null -> {
                    val opts = BitmapFactory.Options().apply { inSampleSize = 4 }
                    runCatching { BitmapFactory.decodeResource(context.resources, drawableRes, opts) }.getOrNull()
                }
                customPhotoPath != null -> {
                    val opts = BitmapFactory.Options().apply { inSampleSize = 4 }
                    runCatching { BitmapFactory.decodeFile(customPhotoPath, opts) }.getOrNull()
                }
                else -> null
            }
        }
    }

    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(6.dp),
        modifier = modifier
            .width(92.dp)
            .clip(RoundedCornerShape(16.dp))
            .clickable(onClick = onClick)
            .padding(4.dp)
    ) {
        Box(
            contentAlignment = Alignment.Center,
            modifier = Modifier
                .size(76.dp)
                .clip(CircleShape)
                .border(
                    width = if (selected) 3.dp else 1.dp,
                    color = if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outline,
                    shape = CircleShape
                )
        ) {
                val currentThumb = thumb
                when {
                    previewContent != null -> {
                        previewContent()
                    }
                    isCleanSplit -> {
                        Column(modifier = Modifier.fillMaxSize()) {
                            Box(
                                modifier = Modifier
                                    .weight(1f)
                                    .fillMaxWidth()
                                    .background(
                                        Brush.verticalGradient(listOf(Color(0xFFFFFBF0), Color(0xFFE9DBC0)))
                                    )
                            )
                            Box(
                                modifier = Modifier
                                    .weight(1f)
                                    .fillMaxWidth()
                                    .background(
                                        Brush.verticalGradient(listOf(Color(0xFFCED4DD), Color(0xFFA1AAB7)))
                                    )
                            )
                        }
                    }
                    currentThumb != null -> {
                        Image(
                            bitmap = currentThumb.asImageBitmap(),
                            contentDescription = title,
                            contentScale = ContentScale.Crop,
                            modifier = Modifier.fillMaxSize()
                        )
                    }
                else -> {
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .background(MaterialTheme.colorScheme.surfaceContainerHighest),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.AddPhotoAlternate,
                            contentDescription = title,
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(28.dp)
                        )
                    }
                }
            }

            if (selected) {
                Box(
                    contentAlignment = Alignment.Center,
                    modifier = Modifier
                        .align(Alignment.BottomEnd)
                        .padding(4.dp)
                        .size(22.dp)
                        .clip(CircleShape)
                        .background(MaterialTheme.colorScheme.primary)
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Check,
                        contentDescription = "انتخاب‌شده",
                        tint = MaterialTheme.colorScheme.onPrimary,
                        modifier = Modifier.size(14.dp)
                    )
                }
            }
        }
        Text(
            text = title,
            style = MaterialTheme.typography.labelSmall,
            color = if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurface,
            textAlign = TextAlign.Center,
            maxLines = 2
        )
    }
}
