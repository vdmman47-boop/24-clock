package com.example.data

import android.content.Context
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import org.json.JSONArray
import org.json.JSONObject
import java.util.UUID

data class CalendarNote(
    val id: String = UUID.randomUUID().toString(),
    val year: Int,
    val month: Int,
    val day: Int,
    val text: String,
    val createdAt: Long = System.currentTimeMillis()
)

class CalendarNotesRepository(context: Context) {
    private val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
    private val _notes = MutableStateFlow(loadFromDisk())
    val notes: StateFlow<List<CalendarNote>> = _notes.asStateFlow()

    @Synchronized
    fun addNote(year: Int, month: Int, day: Int, text: String): CalendarNote? {
        val trimmed = text.trim()
        if (trimmed.isEmpty()) return null
        val note = CalendarNote(
            year = year,
            month = month,
            day = day,
            text = trimmed
        )
        val updated = _notes.value + note
        _notes.value = updated
        saveToDisk(updated)
        return note
    }

    @Synchronized
    fun deleteNote(id: String) {
        val updated = _notes.value.filterNot { it.id == id }
        _notes.value = updated
        saveToDisk(updated)
    }

    fun notesForDate(year: Int, month: Int, day: Int): List<CalendarNote> =
        _notes.value.filter { it.year == year && it.month == month && it.day == day }

    fun reloadFromDisk(): List<CalendarNote> {
        val loaded = loadFromDisk()
        _notes.value = loaded
        return loaded
    }

    private fun loadFromDisk(): List<CalendarNote> {
        val raw = prefs.getString(KEY_NOTES_JSON, null) ?: return emptyList()
        return runCatching {
            val arr = JSONArray(raw)
            buildList {
                for (i in 0 until arr.length()) {
                    val obj = arr.getJSONObject(i)
                    add(
                        CalendarNote(
                            id = obj.getString("id"),
                            year = obj.getInt("y"),
                            month = obj.getInt("m"),
                            day = obj.getInt("d"),
                            text = obj.getString("text"),
                            createdAt = obj.optLong("ts", 0L)
                        )
                    )
                }
            }
        }.getOrDefault(emptyList())
    }

    private fun saveToDisk(items: List<CalendarNote>) {
        val arr = JSONArray()
        items.forEach { n ->
            arr.put(
                JSONObject()
                    .put("id", n.id)
                    .put("y", n.year)
                    .put("m", n.month)
                    .put("d", n.day)
                    .put("text", n.text)
                    .put("ts", n.createdAt)
            )
        }
        prefs.edit().putString(KEY_NOTES_JSON, arr.toString()).commit()
    }

    companion object {
        private const val PREFS_NAME = "saat24_calendar_notes"
        private const val KEY_NOTES_JSON = "notes_json"
    }
}
