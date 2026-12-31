package com.example.alarm

import android.content.Context
import com.example.model.AlarmItem
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import org.json.JSONArray
import org.json.JSONObject

class AlarmRepository(context: Context) {
    private val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)

    private val _alarms = MutableStateFlow(loadSync())
    val alarms: StateFlow<List<AlarmItem>> = _alarms.asStateFlow()

    fun loadSync(): List<AlarmItem> {
        val raw = prefs.getString(KEY_ALARMS, null) ?: return emptyList()
        return runCatching {
            val arr = JSONArray(raw)
            buildList {
                for (i in 0 until arr.length()) {
                    val obj = arr.getJSONObject(i)
                    val daysArr = obj.optJSONArray("days") ?: JSONArray()
                    val days = buildSet {
                        for (j in 0 until daysArr.length()) {
                            add(daysArr.getInt(j))
                        }
                    }
                    add(
                        AlarmItem(
                            id = obj.getString("id"),
                            hour = obj.getInt("hour").coerceIn(0, 23),
                            minute = obj.getInt("minute").coerceIn(0, 59),
                            label = obj.optString("label", ""),
                            enabled = obj.optBoolean("enabled", true),
                            repeatDays = days,
                            speakWithVoiceProfile = obj.optBoolean("voice_wake", false)
                        )
                    )
                }
            }.sortedWith(compareBy({ it.hour }, { it.minute }))
        }.getOrDefault(emptyList())
    }

    private fun save(list: List<AlarmItem>) {
        val sorted = list.sortedWith(compareBy({ it.hour }, { it.minute }))
        val arr = JSONArray()
        sorted.forEach { item ->
            val daysArr = JSONArray()
            item.repeatDays.forEach { daysArr.put(it) }
            arr.put(
                JSONObject()
                    .put("id", item.id)
                    .put("hour", item.hour)
                    .put("minute", item.minute)
                    .put("label", item.label)
                    .put("enabled", item.enabled)
                    .put("days", daysArr)
                    .put("voice_wake", item.speakWithVoiceProfile)
            )
        }
        prefs.edit().putString(KEY_ALARMS, arr.toString()).apply()
        _alarms.value = sorted
    }

    fun upsert(item: AlarmItem): List<AlarmItem> {
        val current = loadSync().toMutableList()
        val idx = current.indexOfFirst { it.id == item.id }
        if (idx >= 0) current[idx] = item else current.add(item)
        save(current)
        return _alarms.value
    }

    fun setEnabled(id: String, enabled: Boolean): AlarmItem? {
        val current = loadSync().toMutableList()
        val idx = current.indexOfFirst { it.id == id }
        if (idx < 0) return null
        val updated = current[idx].copy(enabled = enabled)
        current[idx] = updated
        save(current)
        return updated
    }

    fun delete(id: String) {
        save(loadSync().filterNot { it.id == id })
    }

    companion object {
        private const val PREFS_NAME = "saat24_alarms"
        private const val KEY_ALARMS = "alarms_json"
    }
}
