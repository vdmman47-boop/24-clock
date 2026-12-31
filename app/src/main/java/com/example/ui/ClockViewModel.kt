package com.example.ui

import android.app.Application
import android.net.Uri
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.alarm.AlarmPlayer
import com.example.alarm.AlarmRepository
import com.example.alarm.AlarmScheduler
import com.example.alarm.HourlyChimeScheduler
import com.example.alarm.MarketAlertScheduler
import com.example.alarm.SeikoChimePlayer
import com.example.data.CalendarNote
import com.example.data.CalendarNotesRepository
import com.example.data.ClockPreferencesRepository
import com.example.model.AlarmItem
import com.example.model.ClockPreferences
import com.example.model.DialBackground
import com.example.model.PresetCity
import com.example.model.WorldCityCatalog
import com.example.model.WorldZone
import com.example.widget.Saat24WidgetProvider
import com.example.widget.WidgetSize
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import java.util.Calendar
import java.util.UUID

enum class AppTab {
    CLOCK,
    CALENDAR,
    ZONES,
    VOICE,
    ALARMS,
    STYLE
}

class ClockViewModel(application: Application) : AndroidViewModel(application) {
    private val appContext = application.applicationContext
    private val repository = ClockPreferencesRepository(appContext)
    private val alarmRepository = AlarmRepository(appContext)
    private val notesRepository = CalendarNotesRepository(appContext)

    val preferences: StateFlow<ClockPreferences> = repository.preferences
    val alarms: StateFlow<List<AlarmItem>> = alarmRepository.alarms
    val calendarNotes: StateFlow<List<CalendarNote>> = notesRepository.notes
    val ringingAlarmLabel: StateFlow<String?> = AlarmPlayer.ringingLabel

    private val _currentTimeMillis = MutableStateFlow(System.currentTimeMillis())
    val currentTimeMillis: StateFlow<Long> = _currentTimeMillis.asStateFlow()

    private val _currentTab = MutableStateFlow(AppTab.CLOCK)
    val currentTab: StateFlow<AppTab> = _currentTab.asStateFlow()

    private val _hourlyChimeExactAllowed = MutableStateFlow(HourlyChimeScheduler.canScheduleExact(appContext))
    val hourlyChimeExactAllowed: StateFlow<Boolean> = _hourlyChimeExactAllowed.asStateFlow()

    private val _messages = MutableSharedFlow<String>(extraBufferCapacity = 4)
    val messages: SharedFlow<String> = _messages.asSharedFlow()

    init {
        if (preferences.value.hourlyChimeEnabled) {
            HourlyChimeScheduler.scheduleNext(appContext)
        }
        if (preferences.value.marketAlertsEnabled) {
            MarketAlertScheduler.scheduleNext(appContext)
        }
        // UI 1-second wall-clock ticker synced to :000ms
        viewModelScope.launch {
            while (isActive) {
                val now = System.currentTimeMillis()
                _currentTimeMillis.value = now
                val waitMs = 1000L - (now % 1000L)
                delay(waitMs.coerceAtLeast(80L))
            }
        }
        // Dedicated exact top-of-hour beep synchronizer locked to the phone wall clock
        viewModelScope.launch {
            while (isActive) {
                val now = System.currentTimeMillis()
                val msToHour = HourlyChimeScheduler.msUntilNextTopOfHour(now)
                delay(msToHour)
                val exactNow = System.currentTimeMillis()
                _currentTimeMillis.value = exactNow
                if (preferences.value.hourlyChimeEnabled) {
                    val chimed = HourlyChimeScheduler.triggerIfDue(appContext, exactNow)
                    if (chimed) {
                        HourlyChimeScheduler.scheduleNext(appContext, exactNow)
                    }
                }
                delay(1_050L)
            }
        }
    }

    fun refreshExactAlarmStatus() {
        val allowed = HourlyChimeScheduler.canScheduleExact(appContext)
        _hourlyChimeExactAllowed.value = allowed
        if (preferences.value.hourlyChimeEnabled) {
            HourlyChimeScheduler.scheduleNext(appContext)
        }
    }

    fun selectTab(tab: AppTab) {
        _currentTab.value = tab
    }

    fun setDarkTheme(isDark: Boolean) {
        updateAndSync { it.copy(isDarkTheme = isDark) }
    }

    fun setBackground(background: DialBackground) {
        updateAndSync { it.copy(background = background) }
    }

    fun set12HourMode(is12Hour: Boolean) {
        updateAndSync { it.copy(is12HourMode = is12Hour) }
    }

    fun toggle12HourMode() {
        updateAndSync { it.copy(is12HourMode = !it.is12HourMode) }
    }

    fun setReverseHands(reverse: Boolean) {
        updateAndSync { it.copy(isReverseHands = reverse) }
    }

    fun toggleReverseHands() {
        val updated = repository.update { it.copy(isReverseHands = !it.isReverseHands) }
        refreshWidget()
        _messages.tryEmit(
            if (updated.isReverseHands) "حالت معکوس فعال شد (عقربه‌ها برعکس حرکت می‌کنند)."
            else "حالت عادی ساعت فعال شد."
        )
    }

    fun setBezelColor(colorArgb: Long) {
        updateAndSync { it.copy(bezelColorArgb = colorArgb) }
    }

    fun setShowSunArc(show: Boolean) {
        updateAndSync { it.copy(showSunArc = show) }
    }

    fun setQuietHoursEnabled(enabled: Boolean) {
        updateAndSync { it.copy(quietHoursEnabled = enabled) }
    }

    fun setQuietStartHour(hour: Int) {
        updateAndSync { it.copy(quietStartHour = ((hour % 24) + 24) % 24) }
    }

    fun setQuietEndHour(hour: Int) {
        updateAndSync { it.copy(quietEndHour = ((hour % 24) + 24) % 24) }
    }

    fun setNightstandMode(enabled: Boolean) {
        updateAndSync { it.copy(isNightstandMode = enabled) }
    }

    fun toggleNightstandMode() {
        updateAndSync { it.copy(isNightstandMode = !it.isNightstandMode) }
    }

    fun setWidgetGlassBackground(enabled: Boolean) {
        updateAndSync { it.copy(widgetGlassBackground = enabled) }
    }

    fun setHourlyChimeEnabled(enabled: Boolean) {
        updateAndSync { it.copy(hourlyChimeEnabled = enabled) }
        if (enabled) {
            SeikoChimePlayer.playBeepAsync(
                style = preferences.value.hourlyChimeStyle,
                volume = preferences.value.hourlyChimeVolume
            )
            HourlyChimeScheduler.scheduleNext(appContext)
            val exactNote = if (HourlyChimeScheduler.canScheduleExact(appContext)) " (همگام دقیق با ساعت گوشی)" else ""
            _messages.tryEmit("بیپ سر ساعت با صدای «${preferences.value.hourlyChimeStyle.labelFa}» فعال شد$exactNote.")
        } else {
            HourlyChimeScheduler.cancel(appContext)
            _messages.tryEmit("بیپ سر ساعت خاموش شد.")
        }
        _hourlyChimeExactAllowed.value = HourlyChimeScheduler.canScheduleExact(appContext)
    }

    fun setHourlyChimeStyle(style: com.example.model.HourlyChimeStyle) {
        updateAndSync { it.copy(hourlyChimeStyle = style) }
        SeikoChimePlayer.playBeepAsync(style = style, volume = preferences.value.hourlyChimeVolume)
        _messages.tryEmit("صدای بیپ سر ساعت روی «${style.labelFa}» تنظیم شد.")
    }

    fun setHourlyChimeVolume(volume: Float) {
        val clamped = volume.coerceIn(0.05f, 1.0f)
        updateAndSync { it.copy(hourlyChimeVolume = clamped) }
    }

    fun previewHourlyChime() {
        SeikoChimePlayer.playBeepAsync(
            style = preferences.value.hourlyChimeStyle,
            volume = preferences.value.hourlyChimeVolume
        )
    }

    fun toggleHourlyChime() {
        val next = !preferences.value.hourlyChimeEnabled
        setHourlyChimeEnabled(next)
    }

    fun setShowPersianDigits(show: Boolean) {
        updateAndSync { it.copy(showPersianDigits = show) }
    }

    fun setShowMinuteTicks(show: Boolean) {
        updateAndSync { it.copy(showMinuteTicks = show) }
    }

    fun setShowDigitalReadout(show: Boolean) {
        updateAndSync { it.copy(showDigitalReadout = show) }
    }

    fun setMarketAlertsEnabled(enabled: Boolean) {
        updateAndSync { it.copy(marketAlertsEnabled = enabled) }
        if (enabled) {
            MarketAlertScheduler.scheduleNext(appContext)
            _messages.tryEmit("هشدار باز و بسته شدن بازارهای فعال روشن شد.")
        } else {
            MarketAlertScheduler.cancel(appContext)
            _messages.tryEmit("هشدار باز و بسته شدن بازارها خاموش شد.")
        }
    }

    fun addCalendarNote(year: Int, month: Int, day: Int, text: String) {
        val added = notesRepository.addNote(year, month, day, text)
        if (added != null) {
            _messages.tryEmit("یادداشت در تقویم ذخیره شد.")
        }
    }

    fun deleteCalendarNote(id: String) {
        notesRepository.deleteNote(id)
        _messages.tryEmit("یادداشت حذف شد.")
    }

    fun toggleShowForexHalos() {
        val prefs = preferences.value
        val current = prefs.showForexHalos
        if (current) {
            updateAndSync { it.copy(showForexHalos = false) }
            _messages.tryEmit("حاله‌های ساعت بازار غیرفعال شد.")
            return
        }

        val now = System.currentTimeMillis()
        val status = com.example.util.ForexMarketUtil.getStatus(now, zones = prefs.zones)
        when {
            status.noZonesSelected -> {
                _messages.tryEmit(status.summaryText)
                updateAndSync { it.copy(showForexHalos = false) }
            }
            status.isClosedAllDay -> {
                _messages.tryEmit(status.summaryText)
                updateAndSync { it.copy(showForexHalos = false) }
            }
            else -> {
                updateAndSync { it.copy(showForexHalos = true) }
                _messages.tryEmit(status.summaryText)
            }
        }
    }

    fun addZoneFromPreset(city: PresetCity, colorArgb: Long? = null, customLabel: String? = null) {
        val current = preferences.value.zones
        if (current.size >= ClockPreferences.MAX_ZONES) return
        val usedColors = current.map { it.colorArgb }.toSet()
        val chosenColor = colorArgb
            ?: if (city.suggestedColor !in usedColors) city.suggestedColor
            else WorldCityCatalog.HandPalette.firstOrNull { it !in usedColors } ?: city.suggestedColor
        val label = customLabel?.trim().takeUnless { it.isNullOrEmpty() } ?: city.nameFa
        val shortCode = if (customLabel.isNullOrBlank()) city.shortCode else label.take(3)
        val newZone = WorldZone(
            id = UUID.randomUUID().toString(),
            timeZoneId = city.timeZoneId,
            cityNameFa = label,
            shortCode = shortCode,
            colorArgb = chosenColor,
            isVisible = true
        )
        updateAndSync { it.copy(zones = (it.zones + newZone).take(ClockPreferences.MAX_ZONES)) }
        if (preferences.value.marketAlertsEnabled) MarketAlertScheduler.scheduleNext(appContext)
    }

    fun toggleZoneVisibility(zoneId: String) {
        updateAndSync { state ->
            state.copy(
                zones = state.zones.map { z ->
                    if (z.id == zoneId) z.copy(isVisible = !z.isVisible) else z
                }
            )
        }
        if (preferences.value.marketAlertsEnabled) MarketAlertScheduler.scheduleNext(appContext)
    }

    fun updateZone(zoneId: String, cityNameFa: String, shortCode: String, colorArgb: Long) {
        updateAndSync { state ->
            state.copy(
                zones = state.zones.map { z ->
                    if (z.id == zoneId) {
                        val trimmedName = cityNameFa.trim().ifEmpty { z.cityNameFa }
                        val trimmedCode = shortCode.trim().ifEmpty { trimmedName.take(3) }
                        z.copy(
                            cityNameFa = trimmedName,
                            shortCode = trimmedCode,
                            colorArgb = colorArgb
                        )
                    } else {
                        z
                    }
                }
            )
        }
        if (preferences.value.marketAlertsEnabled) MarketAlertScheduler.scheduleNext(appContext)
    }

    fun removeZone(zoneId: String) {
        updateAndSync { state ->
            state.copy(zones = state.zones.filterNot { it.id == zoneId })
        }
        if (preferences.value.marketAlertsEnabled) MarketAlertScheduler.scheduleNext(appContext)
    }

    // Alarm management
    fun saveAlarm(item: AlarmItem) {
        alarmRepository.upsert(item)
        if (item.enabled) {
            AlarmScheduler.schedule(appContext, item)
            val hh = item.hour.toString().padStart(2, '0')
            val mm = item.minute.toString().padStart(2, '0')
            _messages.tryEmit("زنگ برای ساعت $hh:$mm تنظیم شد.")
        } else {
            AlarmScheduler.cancel(appContext, item.id)
        }
        refreshWidget()
    }

    fun toggleAlarm(id: String, enabled: Boolean) {
        val updated = alarmRepository.setEnabled(id, enabled) ?: return
        if (enabled) {
            AlarmScheduler.schedule(appContext, updated)
        } else {
            AlarmScheduler.cancel(appContext, id)
        }
        refreshWidget()
    }

    fun deleteAlarm(id: String) {
        AlarmScheduler.cancel(appContext, id)
        alarmRepository.delete(id)
        refreshWidget()
    }

    fun dismissRingingAlarm() {
        AlarmScheduler.dismissNotification(appContext)
    }

    fun importCustomPhoto(uri: Uri) {
        viewModelScope.launch {
            val result = repository.saveCustomPhoto(uri)
            if (result.isSuccess) {
                refreshWidget()
                _messages.tryEmit("عکس پس‌زمینه ذخیره شد و روی ویجت هم اعمال می‌شود.")
            } else {
                _messages.tryEmit("خطا در خواندن تصویر انتخاب‌شده.")
            }
        }
    }

    fun removeCustomPhoto() {
        repository.clearCustomPhoto()
        refreshWidget()
    }

    fun requestPinWidget(size: WidgetSize = WidgetSize.SIZE_4X4): Boolean {
        val ok = Saat24WidgetProvider.requestPinWidget(appContext, size)
        _messages.tryEmit(
            if (ok) "درخواست افزودن ویجت ${size.label} ارسال شد."
            else "برای افزودن ویجت ${size.label}، روی صفحه اصلی نگه دارید و «ساعت ۲۴» را انتخاب کنید."
        )
        return ok
    }

    private fun updateAndSync(transform: (ClockPreferences) -> ClockPreferences) {
        repository.update(transform)
        refreshWidget()
    }

    private fun refreshWidget() {
        Saat24WidgetProvider.refreshAllWidgets(appContext)
        Saat24WidgetProvider.scheduleNextTick(appContext)
    }
}
