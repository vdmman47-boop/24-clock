package com.example.ui.screens

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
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
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowLeft
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowRight
import androidx.compose.material.icons.rounded.AcUnit
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.CalendarMonth
import androidx.compose.material.icons.rounded.CalendarViewMonth
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.Eco
import androidx.compose.material.icons.rounded.EditNote
import androidx.compose.material.icons.rounded.Park
import androidx.compose.material.icons.rounded.Today
import androidx.compose.material.icons.rounded.WbSunny
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.CalendarNote
import com.example.util.PersianCalendarUtil
import com.example.util.PersianSeason
import java.util.Calendar

private data class SeasonPalette(
    val accent: Color,
    val softBg: Color,
    val cardBorder: Color,
    val badgeBg: Color,
    val onAccent: Color,
    val icon: ImageVector
)

private fun paletteForSeason(season: PersianSeason, isDark: Boolean): SeasonPalette = when (season) {
    PersianSeason.SPRING -> if (isDark) {
        SeasonPalette(
            accent = Color(0xFF34D399),
            softBg = Color(0xFF0E241B),
            cardBorder = Color(0xFF22C55E).copy(alpha = 0.45f),
            badgeBg = Color(0xFF15382A),
            onAccent = Color(0xFF042216),
            icon = Icons.Rounded.Eco
        )
    } else {
        SeasonPalette(
            accent = Color(0xFF15803D),
            softBg = Color(0xFFECFDF3),
            cardBorder = Color(0xFF22C55E).copy(alpha = 0.45f),
            badgeBg = Color(0xFFD1FAE5),
            onAccent = Color.White,
            icon = Icons.Rounded.Eco
        )
    }

    PersianSeason.SUMMER -> if (isDark) {
        SeasonPalette(
            accent = Color(0xFFFBBF24),
            softBg = Color(0xFF2A1F0A),
            cardBorder = Color(0xFFF59E0B).copy(alpha = 0.48f),
            badgeBg = Color(0xFF3D2C0D),
            onAccent = Color(0xFF241802),
            icon = Icons.Rounded.WbSunny
        )
    } else {
        SeasonPalette(
            accent = Color(0xFFB45309),
            softBg = Color(0xFFFFFBEB),
            cardBorder = Color(0xFFF59E0B).copy(alpha = 0.50f),
            badgeBg = Color(0xFFFEF3C7),
            onAccent = Color.White,
            icon = Icons.Rounded.WbSunny
        )
    }

    PersianSeason.AUTUMN -> if (isDark) {
        SeasonPalette(
            accent = Color(0xFFFB923C),
            softBg = Color(0xFF2B170B),
            cardBorder = Color(0xFFF97316).copy(alpha = 0.48f),
            badgeBg = Color(0xFF3F210F),
            onAccent = Color(0xFF240F03),
            icon = Icons.Rounded.Park
        )
    } else {
        SeasonPalette(
            accent = Color(0xFFC2410C),
            softBg = Color(0xFFFFF7ED),
            cardBorder = Color(0xFFF97316).copy(alpha = 0.48f),
            badgeBg = Color(0xFFFFEDD5),
            onAccent = Color.White,
            icon = Icons.Rounded.Park
        )
    }

    PersianSeason.WINTER -> if (isDark) {
        SeasonPalette(
            accent = Color(0xFF38BDF8),
            softBg = Color(0xFF0C1F30),
            cardBorder = Color(0xFF38BDF8).copy(alpha = 0.46f),
            badgeBg = Color(0xFF122F47),
            onAccent = Color(0xFF041C2B),
            icon = Icons.Rounded.AcUnit
        )
    } else {
        SeasonPalette(
            accent = Color(0xFF0369A1),
            softBg = Color(0xFFF0F9FF),
            cardBorder = Color(0xFF0EA5E9).copy(alpha = 0.45f),
            badgeBg = Color(0xFFE0F2FE),
            onAccent = Color.White,
            icon = Icons.Rounded.AcUnit
        )
    }
}

private val HolidayRedDark = Color(0xFFFF5252)
private val HolidayRedLight = Color(0xFFDC2626)
private val WeekDayShorts = listOf("ش", "ی", "د", "س", "چ", "پ", "ج")

@Composable
fun PersianCalendarScreen(
    epochMillis: Long,
    isDarkTheme: Boolean,
    usePersianDigits: Boolean,
    notes: List<CalendarNote> = emptyList(),
    onAddNote: (Int, Int, Int, String) -> Unit = { _, _, _, _ -> },
    onDeleteNote: (String) -> Unit = {},
    modifier: Modifier = Modifier
) {
    val today = remember(epochMillis / 60_000L) {
        PersianCalendarUtil.toPersianDate(epochMillis)
    }

    var selectedYear by remember { mutableIntStateOf(today.year) }
    var selectedMonth by remember { mutableIntStateOf(today.month) }
    var selectedDay by remember { mutableIntStateOf(today.day) }
    var showFullYear by remember { mutableStateOf(false) }
    var showAddNoteDialog by remember { mutableStateOf(false) }
    var noteDraft by remember { mutableStateOf("") }

    val holidayRed = if (isDarkTheme) HolidayRedDark else HolidayRedLight
    val activeSeason = PersianCalendarUtil.seasonForMonth(selectedMonth)
    val seasonPalette = paletteForSeason(activeSeason, isDarkTheme)

    val bgBrush = Brush.verticalGradient(
        colors = listOf(
            if (showFullYear) MaterialTheme.colorScheme.background else seasonPalette.softBg,
            MaterialTheme.colorScheme.background
        )
    )

    Box(
        modifier = modifier
            .fillMaxSize()
            .background(bgBrush),
        contentAlignment = Alignment.TopCenter
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .widthIn(max = 680.dp)
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 16.dp, vertical = 12.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            // Top Header: Title + One-tap "کل سال" / "نمای ماه" toggle + Today button
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "تقویم شمسی",
                        style = MaterialTheme.typography.headlineSmall,
                        color = if (showFullYear) MaterialTheme.colorScheme.onBackground else seasonPalette.accent
                    )
                    Text(
                        text = PersianCalendarUtil.localizeDigits(
                            "${today.weekdayName}، ${today.day} ${today.monthName} ${today.year}",
                            usePersianDigits
                        ),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }

                // Jump to Today button
                IconButton(
                    onClick = {
                        selectedYear = today.year
                        selectedMonth = today.month
                        selectedDay = today.day
                        showFullYear = false
                    },
                    modifier = Modifier.testTag("calendar_today_button")
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Today,
                        contentDescription = "امروز",
                        tint = seasonPalette.accent
                    )
                }

                // Single toggle button: Full Year / Month View
                FilledTonalButton(
                    onClick = { showFullYear = !showFullYear },
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier
                        .height(48.dp)
                        .testTag("calendar_toggle_year_button")
                ) {
                    Icon(
                        imageVector = if (showFullYear) Icons.Rounded.CalendarViewMonth else Icons.Rounded.CalendarMonth,
                        contentDescription = null,
                        modifier = Modifier.size(18.dp)
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(if (showFullYear) "نمای ماه" else "کل سال")
                }
            }

            // 4-Season color legend chips
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                PersianSeason.entries.forEach { season ->
                    val pal = paletteForSeason(season, isDarkTheme)
                    val isSelected = !showFullYear && season == activeSeason
                    Surface(
                        shape = RoundedCornerShape(12.dp),
                        color = if (isSelected) pal.accent else pal.badgeBg,
                        modifier = Modifier
                            .weight(1f)
                            .height(38.dp)
                            .clip(RoundedCornerShape(12.dp))
                            .clickable {
                                selectedMonth = season.months.first()
                                selectedDay = 1
                                showFullYear = false
                            }
                    ) {
                        Row(
                            horizontalArrangement = Arrangement.Center,
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier.padding(horizontal = 4.dp)
                        ) {
                            Icon(
                                imageVector = pal.icon,
                                contentDescription = null,
                                tint = if (isSelected) pal.onAccent else pal.accent,
                                modifier = Modifier.size(14.dp)
                            )
                            Spacer(modifier = Modifier.width(4.dp))
                            Text(
                                text = season.titleFa,
                                style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                                color = if (isSelected) pal.onAccent else pal.accent,
                                maxLines = 1
                            )
                        }
                    }
                }
            }

            AnimatedContent(
                targetState = showFullYear,
                transitionSpec = { fadeIn() togetherWith fadeOut() },
                label = "calendar_view_mode"
            ) { isYearView ->
                if (isYearView) {
                    FullYearView(
                        year = selectedYear,
                        todayYear = today.year,
                        todayMonth = today.month,
                        todayDay = today.day,
                        isDarkTheme = isDarkTheme,
                        usePersianDigits = usePersianDigits,
                        holidayRed = holidayRed,
                        notes = notes,
                        onPrevYear = { selectedYear -= 1 },
                        onNextYear = { selectedYear += 1 },
                        onSelectMonth = { month ->
                            selectedMonth = month
                            selectedDay = if (selectedYear == today.year && month == today.month) today.day else 1
                            showFullYear = false
                        }
                    )
                } else {
                    SingleMonthView(
                        year = selectedYear,
                        month = selectedMonth,
                        selectedDay = selectedDay.coerceAtMost(PersianCalendarUtil.daysInJalaliMonth(selectedYear, selectedMonth)),
                        todayYear = today.year,
                        todayMonth = today.month,
                        todayDay = today.day,
                        season = activeSeason,
                        palette = seasonPalette,
                        usePersianDigits = usePersianDigits,
                        holidayRed = holidayRed,
                        notes = notes,
                        onPrevMonth = {
                            if (selectedMonth == 1) {
                                selectedMonth = 12
                                selectedYear -= 1
                            } else {
                                selectedMonth -= 1
                            }
                            selectedDay = 1
                        },
                        onNextMonth = {
                            if (selectedMonth == 12) {
                                selectedMonth = 1
                                selectedYear += 1
                            } else {
                                selectedMonth += 1
                            }
                            selectedDay = 1
                        },
                        onSelectDay = { day -> selectedDay = day },
                        onAddNoteClick = {
                            noteDraft = ""
                            showAddNoteDialog = true
                        },
                        onDeleteNote = onDeleteNote
                    )
                }
            }

            Spacer(modifier = Modifier.height(12.dp))
        }
    }

    if (showAddNoteDialog) {
        val monthName = PersianCalendarUtil.MONTH_NAMES[selectedMonth - 1]
        AlertDialog(
            onDismissRequest = { showAddNoteDialog = false },
            title = {
                Text(
                    text = PersianCalendarUtil.localizeDigits("یادداشت جدید ($selectedDay $monthName $selectedYear)", usePersianDigits),
                    style = MaterialTheme.typography.titleMedium
                )
            },
            text = {
                OutlinedTextField(
                    value = noteDraft,
                    onValueChange = { noteDraft = it },
                    placeholder = { Text("متن یادداشت یا یادآور…") },
                    minLines = 2,
                    maxLines = 4,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("calendar_note_input")
                )
            },
            confirmButton = {
                TextButton(
                    enabled = noteDraft.trim().isNotEmpty(),
                    onClick = {
                        onAddNote(selectedYear, selectedMonth, selectedDay, noteDraft)
                        noteDraft = ""
                        showAddNoteDialog = false
                    },
                    modifier = Modifier.testTag("calendar_note_save_button")
                ) {
                    Text("ذخیره")
                }
            },
            dismissButton = {
                TextButton(onClick = { showAddNoteDialog = false }) {
                    Text("انصراف")
                }
            }
        )
    }
}

@Composable
private fun SingleMonthView(
    year: Int,
    month: Int,
    selectedDay: Int,
    todayYear: Int,
    todayMonth: Int,
    todayDay: Int,
    season: PersianSeason,
    palette: SeasonPalette,
    usePersianDigits: Boolean,
    holidayRed: Color,
    notes: List<CalendarNote>,
    onPrevMonth: () -> Unit,
    onNextMonth: () -> Unit,
    onSelectDay: (Int) -> Unit,
    onAddNoteClick: () -> Unit,
    onDeleteNote: (String) -> Unit
) {
    val monthName = PersianCalendarUtil.MONTH_NAMES[month - 1]
    val daysCount = PersianCalendarUtil.daysInJalaliMonth(year, month)
    val firstDow = PersianCalendarUtil.dayOfWeekForJalali(year, month, 1)
    val leadingBlanks = PersianCalendarUtil.persianWeekIndex(firstDow)

    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        // Month navigation card styled in active season palette
        Card(
            shape = RoundedCornerShape(24.dp),
            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainer),
            modifier = Modifier
                .fillMaxWidth()
                .border(1.5.dp, palette.cardBorder, RoundedCornerShape(24.dp))
        ) {
            Column(modifier = Modifier.padding(14.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    IconButton(onClick = onPrevMonth, modifier = Modifier.testTag("calendar_prev_month")) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Rounded.KeyboardArrowRight,
                            contentDescription = "ماه قبل",
                            tint = palette.accent
                        )
                    }

                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(
                            imageVector = palette.icon,
                            contentDescription = season.titleFa,
                            tint = palette.accent,
                            modifier = Modifier.size(20.dp)
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(
                            text = PersianCalendarUtil.localizeDigits("$monthName $year", usePersianDigits),
                            style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.Bold),
                            color = palette.accent
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Surface(
                            shape = RoundedCornerShape(10.dp),
                            color = palette.badgeBg
                        ) {
                            Text(
                                text = season.titleFa,
                                style = MaterialTheme.typography.labelSmall,
                                color = palette.accent,
                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                            )
                        }
                    }

                    IconButton(onClick = onNextMonth, modifier = Modifier.testTag("calendar_next_month")) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Rounded.KeyboardArrowLeft,
                            contentDescription = "ماه بعد",
                            tint = palette.accent
                        )
                    }
                }

                Spacer(modifier = Modifier.height(10.dp))

                // Weekday headers (Saturday -> Friday, Friday in RED)
                Row(modifier = Modifier.fillMaxWidth()) {
                    WeekDayShorts.forEachIndexed { idx, label ->
                        Text(
                            text = label,
                            style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold),
                            color = if (idx == 6) holidayRed else MaterialTheme.colorScheme.onSurfaceVariant,
                            textAlign = TextAlign.Center,
                            modifier = Modifier.weight(1f)
                        )
                    }
                }

                Spacer(modifier = Modifier.height(6.dp))

                // Monthly grid rows
                val totalCells = leadingBlanks + daysCount
                val rows = (totalCells + 6) / 7
                Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    for (r in 0 until rows) {
                        Row(modifier = Modifier.fillMaxWidth()) {
                            for (c in 0 until 7) {
                                val cellIndex = r * 7 + c
                                val dayNum = cellIndex - leadingBlanks + 1
                                if (dayNum in 1..daysCount) {
                                    val dow = PersianCalendarUtil.dayOfWeekForJalali(year, month, dayNum)
                                    val isFriday = dow == Calendar.FRIDAY
                                    val solarHoliday = PersianCalendarUtil.solarHolidayName(month, dayNum)
                                    val isHoliday = isFriday || solarHoliday != null
                                    val isToday = year == todayYear && month == todayMonth && dayNum == todayDay
                                    val isSelected = dayNum == selectedDay

                                    Box(
                                        contentAlignment = Alignment.Center,
                                        modifier = Modifier
                                            .weight(1f)
                                            .aspectRatio(1f)
                                            .padding(2.dp)
                                            .clip(RoundedCornerShape(12.dp))
                                            .background(
                                                when {
                                                    isToday -> palette.accent
                                                    isSelected && isHoliday -> holidayRed.copy(alpha = 0.22f)
                                                    isSelected -> palette.badgeBg
                                                    solarHoliday != null -> holidayRed.copy(alpha = 0.14f)
                                                    else -> Color.Transparent
                                                }
                                            )
                                            .border(
                                                width = if (isSelected && !isToday) 1.5.dp else 0.dp,
                                                color = if (isSelected && !isToday) {
                                                    if (isHoliday) holidayRed else palette.accent
                                                } else {
                                                    Color.Transparent
                                                },
                                                shape = RoundedCornerShape(12.dp)
                                            )
                                            .clickable { onSelectDay(dayNum) }
                                    ) {
                                        Column(horizontalAlignment = Alignment.CenterHorizontally) {
                                            Text(
                                                text = PersianCalendarUtil.localizeDigits(dayNum.toString(), usePersianDigits),
                                                style = MaterialTheme.typography.titleSmall.copy(
                                                    fontWeight = if (isToday || isHoliday || isSelected) FontWeight.Bold else FontWeight.Medium
                                                ),
                                                color = when {
                                                    isToday -> palette.onAccent
                                                    isHoliday -> holidayRed
                                                    else -> MaterialTheme.colorScheme.onSurface
                                                }
                                            )
                                            val hasNote = notes.any { it.year == year && it.month == month && it.day == dayNum }
                                            if (solarHoliday != null || hasNote) {
                                                Row(horizontalArrangement = Arrangement.spacedBy(3.dp)) {
                                                    if (solarHoliday != null) {
                                                        Box(
                                                            modifier = Modifier
                                                                .size(5.dp)
                                                                .clip(CircleShape)
                                                                .background(if (isToday) palette.onAccent else holidayRed)
                                                        )
                                                    }
                                                    if (hasNote) {
                                                        Box(
                                                            modifier = Modifier
                                                                .size(5.dp)
                                                                .clip(CircleShape)
                                                                .background(if (isToday) palette.onAccent else palette.accent)
                                                        )
                                                    }
                                                }
                                            }
                                        }
                                    }
                                } else {
                                    Spacer(modifier = Modifier.weight(1f))
                                }
                            }
                        }
                    }
                }
            }
        }

        // Selected day details card
        val selectedDow = PersianCalendarUtil.dayOfWeekForJalali(year, month, selectedDay)
        val selectedHoliday = PersianCalendarUtil.solarHolidayName(month, selectedDay)
        val selectedIsFriday = selectedDow == Calendar.FRIDAY
        val gregorianLabel = PersianCalendarUtil.formatGregorianForJalali(year, month, selectedDay, usePersianDigits)

        Card(
            shape = RoundedCornerShape(20.dp),
            colors = CardDefaults.cardColors(
                containerColor = if (selectedHoliday != null || selectedIsFriday) {
                    holidayRed.copy(alpha = 0.12f)
                } else {
                    palette.badgeBg.copy(alpha = 0.7f)
                }
            ),
            modifier = Modifier
                .fillMaxWidth()
                .border(
                    width = 1.dp,
                    color = if (selectedHoliday != null || selectedIsFriday) {
                        holidayRed.copy(alpha = 0.45f)
                    } else {
                        palette.cardBorder
                    },
                    shape = RoundedCornerShape(20.dp)
                )
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(16.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                    Text(
                        text = PersianCalendarUtil.localizeDigits(
                            "${PersianCalendarUtil.weekdayName(selectedDow)}، $selectedDay $monthName $year",
                            usePersianDigits
                        ),
                        style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                        color = if (selectedHoliday != null || selectedIsFriday) holidayRed else MaterialTheme.colorScheme.onSurface
                    )
                    Text(
                        text = "میلادی: $gregorianLabel",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    if (selectedHoliday != null) {
                        Text(
                            text = "تعطیل رسمی: $selectedHoliday",
                            style = MaterialTheme.typography.labelLarge,
                            color = holidayRed
                        )
                    } else if (selectedIsFriday) {
                        Text(
                            text = "تعطیل پایان هفته (جمعه)",
                            style = MaterialTheme.typography.labelLarge,
                            color = holidayRed
                        )
                    }
                }
                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = palette.accent
                ) {
                    Text(
                        text = season.titleFa,
                        style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold),
                        color = palette.onAccent,
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp)
                    )
                }
            }
        }

        // Day notes / reminders card
        val dayNotes = remember(notes, year, month, selectedDay) {
            notes.filter { it.year == year && it.month == month && it.day == selectedDay }
        }
        Card(
            shape = RoundedCornerShape(20.dp),
            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerHigh),
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(
                modifier = Modifier.padding(14.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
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
                            imageVector = Icons.Rounded.EditNote,
                            contentDescription = null,
                            tint = palette.accent,
                            modifier = Modifier.size(20.dp)
                        )
                        Text(
                            text = PersianCalendarUtil.localizeDigits("یادداشت‌های $selectedDay $monthName", usePersianDigits),
                            style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                            color = palette.accent
                        )
                    }
                    FilledTonalButton(
                        onClick = onAddNoteClick,
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier
                            .height(48.dp)
                            .testTag("calendar_add_note_button")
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
                if (dayNotes.isEmpty()) {
                    Text(
                        text = "هنوز یادداشتی برای این روز ثبت نشده است.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                } else {
                    dayNotes.forEach { note ->
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(12.dp))
                                .background(palette.softBg)
                                .padding(start = 12.dp, top = 6.dp, bottom = 6.dp, end = 4.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Text(
                                text = note.text,
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurface,
                                modifier = Modifier.weight(1f)
                            )
                            IconButton(
                                onClick = { onDeleteNote(note.id) },
                                modifier = Modifier.testTag("calendar_delete_note_${note.id}")
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.DeleteOutline,
                                    contentDescription = "حذف یادداشت",
                                    tint = holidayRed
                                )
                            }
                        }
                    }
                }
            }
        }

        // Current month's official Solar Hijri holidays list
        val monthHolidays = remember(month) {
            (1..daysCount).mapNotNull { d ->
                PersianCalendarUtil.solarHolidayName(month, d)?.let { d to it }
            }
        }
        if (monthHolidays.isNotEmpty()) {
            Card(
                shape = RoundedCornerShape(20.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerHigh),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    modifier = Modifier.padding(14.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Text(
                        text = "تعطیلات رسمی $monthName",
                        style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                        color = holidayRed
                    )
                    monthHolidays.forEach { (d, title) ->
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(10.dp))
                                .clickable { onSelectDay(d) }
                                .padding(vertical = 4.dp, horizontal = 4.dp)
                        ) {
                            Box(
                                contentAlignment = Alignment.Center,
                                modifier = Modifier
                                    .size(28.dp)
                                    .clip(CircleShape)
                                    .background(holidayRed.copy(alpha = 0.16f))
                            ) {
                                Text(
                                    text = PersianCalendarUtil.localizeDigits(d.toString(), usePersianDigits),
                                    style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold),
                                    color = holidayRed
                                )
                            }
                            Text(
                                text = title,
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun FullYearView(
    year: Int,
    todayYear: Int,
    todayMonth: Int,
    todayDay: Int,
    isDarkTheme: Boolean,
    usePersianDigits: Boolean,
    holidayRed: Color,
    notes: List<CalendarNote>,
    onPrevYear: () -> Unit,
    onNextYear: () -> Unit,
    onSelectMonth: (Int) -> Unit
) {
    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        // Year header bar
        Card(
            shape = RoundedCornerShape(18.dp),
            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerHigh)
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 8.dp, vertical = 4.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                IconButton(onClick = onPrevYear, modifier = Modifier.testTag("calendar_prev_year")) {
                    Icon(Icons.AutoMirrored.Rounded.KeyboardArrowRight, contentDescription = "سال قبل")
                }
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Text(
                        text = PersianCalendarUtil.localizeDigits("سال $year", usePersianDigits),
                        style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.Bold)
                    )
                    if (PersianCalendarUtil.isJalaliLeapYear(year)) {
                        Text(
                            text = "سال کبیسه (اسفند 30 روزه)",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.primary
                        )
                    }
                }
                IconButton(onClick = onNextYear, modifier = Modifier.testTag("calendar_next_year")) {
                    Icon(Icons.AutoMirrored.Rounded.KeyboardArrowLeft, contentDescription = "سال بعد")
                }
            }
        }

        // 4 seasons grouped with their own unique seasonal palettes
        PersianSeason.entries.forEach { season ->
            val pal = paletteForSeason(season, isDarkTheme)
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    modifier = Modifier.padding(horizontal = 4.dp)
                ) {
                    Icon(
                        imageVector = pal.icon,
                        contentDescription = null,
                        tint = pal.accent,
                        modifier = Modifier.size(18.dp)
                    )
                    Text(
                        text = season.titleFa,
                        style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                        color = pal.accent
                    )
                }

                // 3 mini-month cards side by side in a crisp row (or 2+1 on very compact screens? 3 columns fits 110dp easily!)
                val chunked = season.months.chunked(2)
                chunked.forEach { pair ->
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        pair.forEach { month ->
                            MiniMonthCard(
                                year = year,
                                month = month,
                                todayYear = todayYear,
                                todayMonth = todayMonth,
                                todayDay = todayDay,
                                palette = pal,
                                usePersianDigits = usePersianDigits,
                                holidayRed = holidayRed,
                                notes = notes,
                                onClick = { onSelectMonth(month) },
                                modifier = Modifier.weight(1f)
                            )
                        }
                        if (pair.size == 1) {
                            Spacer(modifier = Modifier.weight(1f))
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun MiniMonthCard(
    year: Int,
    month: Int,
    todayYear: Int,
    todayMonth: Int,
    todayDay: Int,
    palette: SeasonPalette,
    usePersianDigits: Boolean,
    holidayRed: Color,
    notes: List<CalendarNote>,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val monthName = PersianCalendarUtil.MONTH_NAMES[month - 1]
    val daysCount = PersianCalendarUtil.daysInJalaliMonth(year, month)
    val firstDow = PersianCalendarUtil.dayOfWeekForJalali(year, month, 1)
    val leadingBlanks = PersianCalendarUtil.persianWeekIndex(firstDow)

    Card(
        shape = RoundedCornerShape(18.dp),
        colors = CardDefaults.cardColors(containerColor = palette.softBg),
        modifier = modifier
            .clip(RoundedCornerShape(18.dp))
            .border(1.dp, palette.cardBorder, RoundedCornerShape(18.dp))
            .clickable(onClick = onClick)
            .testTag("mini_month_$month")
    ) {
        Column(modifier = Modifier.padding(10.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = monthName,
                    style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                    color = palette.accent
                )
                if (year == todayYear && month == todayMonth) {
                    Box(
                        modifier = Modifier
                            .size(8.dp)
                            .clip(CircleShape)
                            .background(palette.accent)
                    )
                }
            }

            Spacer(modifier = Modifier.height(6.dp))

            Row(modifier = Modifier.fillMaxWidth()) {
                WeekDayShorts.forEachIndexed { idx, w ->
                    Text(
                        text = w,
                        style = MaterialTheme.typography.labelSmall.copy(fontSize = 9.sp),
                        color = if (idx == 6) holidayRed else MaterialTheme.colorScheme.onSurfaceVariant,
                        textAlign = TextAlign.Center,
                        modifier = Modifier.weight(1f)
                    )
                }
            }

            Spacer(modifier = Modifier.height(3.dp))

            val totalCells = leadingBlanks + daysCount
            val rows = (totalCells + 6) / 7
            for (r in 0 until rows) {
                Row(modifier = Modifier.fillMaxWidth()) {
                    for (c in 0 until 7) {
                        val dayNum = (r * 7 + c) - leadingBlanks + 1
                        if (dayNum in 1..daysCount) {
                            val dow = PersianCalendarUtil.dayOfWeekForJalali(year, month, dayNum)
                            val isHoliday = dow == Calendar.FRIDAY || PersianCalendarUtil.solarHolidayName(month, dayNum) != null
                            val isToday = year == todayYear && month == todayMonth && dayNum == todayDay

                            val hasNote = notes.any { it.year == year && it.month == month && it.day == dayNum }
                            Box(
                                contentAlignment = Alignment.Center,
                                modifier = Modifier
                                    .weight(1f)
                                    .aspectRatio(1f)
                                    .padding(0.5.dp)
                                    .clip(CircleShape)
                                    .background(if (isToday) palette.accent else Color.Transparent)
                            ) {
                                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                                    Text(
                                        text = PersianCalendarUtil.localizeDigits(dayNum.toString(), usePersianDigits),
                                        style = MaterialTheme.typography.labelSmall.copy(
                                            fontSize = 9.5.sp,
                                            fontWeight = if (isToday || isHoliday) FontWeight.Bold else FontWeight.Normal
                                        ),
                                        color = when {
                                            isToday -> palette.onAccent
                                            isHoliday -> holidayRed
                                            else -> MaterialTheme.colorScheme.onSurface
                                        },
                                        maxLines = 1
                                    )
                                    if (hasNote && !isToday) {
                                        Box(
                                            modifier = Modifier
                                                .size(3.dp)
                                                .clip(CircleShape)
                                                .background(palette.accent)
                                        )
                                    }
                                }
                            }
                        } else {
                            Spacer(modifier = Modifier.weight(1f))
                        }
                    }
                }
            }
        }
    }
}
