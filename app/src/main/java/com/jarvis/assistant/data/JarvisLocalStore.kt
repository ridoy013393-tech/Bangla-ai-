package com.jarvis.assistant.data

import android.content.Context
import androidx.core.content.edit
import com.google.gson.Gson
import com.google.gson.reflect.TypeToken
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import java.util.UUID

data class JarvisNote(
    val id: String,
    val text: String,
    val createdAtMs: Long
)

data class JarvisRoutine(
    val id: String,
    val name: String,
    val steps: List<String>,
    val builtIn: Boolean = false
)

data class JarvisAutomationEvent(
    val id: String,
    val appLabel: String,
    val sender: String,
    val action: String,
    val sentText: String,
    val timestampMs: Long
)

data class JarvisSchedule(
    val id: String,
    val label: String,
    val startHour: Int,
    val startMinute: Int,
    val endHour: Int,
    val endMinute: Int,
    val handleCalls: Boolean = true,
    val handleMessages: Boolean = true,
    val enableDnd: Boolean = false,
    val customMessage: String = "",
    val enabled: Boolean = true
) {
    fun isActiveAt(hour: Int, minute: Int): Boolean {
        if (!enabled) return false
        val nowMin = hour * 60 + minute
        val startMin = startHour * 60 + startMinute
        val endMin = endHour * 60 + endMinute
        return if (startMin <= endMin) {
            nowMin in startMin until endMin
        } else {
            // Overnight window (e.g. 22:00 -> 07:00)
            nowMin >= startMin || nowMin < endMin
        }
    }

    fun formatWindow(): String = "%02d:%02d – %02d:%02d".format(startHour, startMinute, endHour, endMinute)
}

/**
 * Persists quick notes and multi-step routines locally as JSON in private SharedPreferences.
 */
class JarvisLocalStore(context: Context) {
    private val prefs = context.applicationContext
        .getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
    private val gson = Gson()

    private val _notes = MutableStateFlow(loadNotes())
    val notes: StateFlow<List<JarvisNote>> = _notes.asStateFlow()

    private val _routines = MutableStateFlow(loadRoutines())
    val routines: StateFlow<List<JarvisRoutine>> = _routines.asStateFlow()

    private val _smsTemplates = MutableStateFlow(loadTemplates())
    val smsTemplates: StateFlow<List<String>> = _smsTemplates.asStateFlow()

    private val _automationEvents = MutableStateFlow(loadAutomationEvents())
    val automationEvents: StateFlow<List<JarvisAutomationEvent>> = _automationEvents.asStateFlow()

    private val _schedules = MutableStateFlow(loadSchedules())
    val schedules: StateFlow<List<JarvisSchedule>> = _schedules.asStateFlow()

    fun addNote(text: String): JarvisNote {
        val cleaned = text.trim()
        val note = JarvisNote(UUID.randomUUID().toString().take(8), cleaned, System.currentTimeMillis())
        val next = listOf(note) + _notes.value
        saveNotes(next)
        return note
    }

    fun deleteNote(id: String): Boolean {
        val before = _notes.value
        val next = before.filterNot { it.id == id }
        if (next.size == before.size) return false
        saveNotes(next)
        return true
    }

    fun findRoutine(name: String): JarvisRoutine? {
        val q = name.trim().lowercase()
        return _routines.value.firstOrNull { it.name.lowercase() == q }
            ?: _routines.value.firstOrNull { it.name.lowercase().contains(q) }
    }

    fun addRoutine(name: String, rawSteps: List<String>): JarvisRoutine {
        val steps = rawSteps.map { it.trim().lowercase() }.filter { it.isNotBlank() }
        val routine = JarvisRoutine(
            id = UUID.randomUUID().toString().take(8),
            name = name.trim(),
            steps = steps,
            builtIn = false
        )
        val next = _routines.value + routine
        saveRoutines(next)
        return routine
    }

    fun deleteRoutine(id: String): Boolean {
        val before = _routines.value
        val next = before.filterNot { it.id == id && !it.builtIn }
        if (next.size == before.size) return false
        saveRoutines(next)
        return true
    }

    fun addSmsTemplate(text: String) {
        val cleaned = text.trim().take(200)
        if (cleaned.isEmpty()) return
        val next = (_smsTemplates.value + cleaned).distinct().take(15)
        prefs.edit { putString(KEY_TEMPLATES, gson.toJson(next)) }
        _smsTemplates.value = next
    }

    fun deleteSmsTemplate(text: String) {
        val next = _smsTemplates.value.filterNot { it == text }
        prefs.edit { putString(KEY_TEMPLATES, gson.toJson(next)) }
        _smsTemplates.value = next
    }

    fun recordAutomationEvent(appLabel: String, sender: String, action: String, sentText: String) {
        val evt = JarvisAutomationEvent(
            id = UUID.randomUUID().toString().take(8),
            appLabel = appLabel.take(30),
            sender = sender.take(50),
            action = action,
            sentText = sentText.take(180),
            timestampMs = System.currentTimeMillis()
        )
        val next = (listOf(evt) + _automationEvents.value).take(40)
        prefs.edit { putString(KEY_AUTOMATION_LOG, gson.toJson(next)) }
        _automationEvents.value = next
    }

    fun clearAutomationEvents() {
        prefs.edit { remove(KEY_AUTOMATION_LOG) }
        _automationEvents.value = emptyList()
    }

    fun addSchedule(
        label: String,
        startHour: Int,
        startMinute: Int,
        endHour: Int,
        endMinute: Int,
        handleCalls: Boolean = true,
        handleMessages: Boolean = true,
        enableDnd: Boolean = false,
        customMessage: String = ""
    ): JarvisSchedule {
        val schedule = JarvisSchedule(
            id = UUID.randomUUID().toString().take(8),
            label = label.trim().ifEmpty { "Scheduled Duty" }.take(40),
            startHour = startHour.coerceIn(0, 23),
            startMinute = startMinute.coerceIn(0, 59),
            endHour = endHour.coerceIn(0, 23),
            endMinute = endMinute.coerceIn(0, 59),
            handleCalls = handleCalls,
            handleMessages = handleMessages,
            enableDnd = enableDnd,
            customMessage = customMessage.trim().take(200),
            enabled = true
        )
        val next = listOf(schedule) + _schedules.value
        saveSchedules(next)
        return schedule
    }

    fun toggleSchedule(id: String) {
        val next = _schedules.value.map { if (it.id == id) it.copy(enabled = !it.enabled) else it }
        saveSchedules(next)
    }

    fun deleteSchedule(id: String): Boolean {
        val before = _schedules.value
        val next = before.filterNot { it.id == id }
        if (next.size == before.size) return false
        saveSchedules(next)
        return true
    }

    fun findActiveScheduleNow(): JarvisSchedule? {
        val cal = java.util.Calendar.getInstance()
        val h = cal.get(java.util.Calendar.HOUR_OF_DAY)
        val m = cal.get(java.util.Calendar.MINUTE)
        return _schedules.value.firstOrNull { it.isActiveAt(h, m) }
    }

    private fun saveNotes(list: List<JarvisNote>) {
        prefs.edit { putString(KEY_NOTES, gson.toJson(list.take(100))) }
        _notes.value = list.take(100)
    }

    private fun loadNotes(): List<JarvisNote> {
        val raw = prefs.getString(KEY_NOTES, null) ?: return emptyList()
        return try {
            val type = object : TypeToken<List<JarvisNote>>() {}.type
            gson.fromJson<List<JarvisNote>>(raw, type) ?: emptyList()
        } catch (_: Exception) {
            emptyList()
        }
    }

    private fun saveRoutines(list: List<JarvisRoutine>) {
        prefs.edit { putString(KEY_ROUTINES, gson.toJson(list)) }
        _routines.value = list
    }

    private fun loadRoutines(): List<JarvisRoutine> {
        val raw = prefs.getString(KEY_ROUTINES, null)
        if (raw.isNullOrBlank()) return defaultRoutines()
        return try {
            val type = object : TypeToken<List<JarvisRoutine>>() {}.type
            val loaded = gson.fromJson<List<JarvisRoutine>>(raw, type)
            if (loaded.isNullOrEmpty()) defaultRoutines() else loaded
        } catch (_: Exception) {
            defaultRoutines()
        }
    }

    private fun defaultRoutines(): List<JarvisRoutine> = listOf(
        JarvisRoutine(
            id = "sleep",
            name = "Sleep Mode",
            steps = listOf("media_pause", "dnd_on", "flash_off", "vol_15", "bright_10"),
            builtIn = true
        ),
        JarvisRoutine(
            id = "morning",
            name = "Morning Mode",
            steps = listOf("dnd_off", "vol_65", "bright_70"),
            builtIn = true
        ),
        JarvisRoutine(
            id = "work",
            name = "Work Mode",
            steps = listOf("dnd_on", "vol_25", "bright_55"),
            builtIn = true
        ),
        JarvisRoutine(
            id = "night_light",
            name = "Torch & Quiet",
            steps = listOf("flash_on", "vol_20"),
            builtIn = true
        ),
        JarvisRoutine(
            id = "busy_focus",
            name = "Busy Focus",
            steps = listOf("busy_on", "auto_reply_on", "dnd_on", "vol_15"),
            builtIn = true
        )
    )

    private fun loadTemplates(): List<String> {
        val raw = prefs.getString(KEY_TEMPLATES, null)
        if (raw.isNullOrBlank()) return defaultTemplates()
        return try {
            val type = object : TypeToken<List<String>>() {}.type
            gson.fromJson<List<String>>(raw, type)?.takeIf { it.isNotEmpty() } ?: defaultTemplates()
        } catch (_: Exception) {
            defaultTemplates()
        }
    }

    private fun defaultTemplates(): List<String> = listOf(
        "এখন একটু ব্যস্ত আছি, পরে কল দিচ্ছি।",
        "মিটিংয়ে আছি, জরুরি হলে মেসেজ করুন।",
        "ড্রাইভ করছি, পৌঁছে কথা বলব।",
        "I'm busy right now, I'll call you back soon."
    )

    private fun loadAutomationEvents(): List<JarvisAutomationEvent> {
        val raw = prefs.getString(KEY_AUTOMATION_LOG, null) ?: return emptyList()
        return try {
            val type = object : TypeToken<List<JarvisAutomationEvent>>() {}.type
            gson.fromJson<List<JarvisAutomationEvent>>(raw, type) ?: emptyList()
        } catch (_: Exception) {
            emptyList()
        }
    }

    private fun saveSchedules(list: List<JarvisSchedule>) {
        prefs.edit { putString(KEY_SCHEDULES, gson.toJson(list.take(20))) }
        _schedules.value = list.take(20)
    }

    private fun loadSchedules(): List<JarvisSchedule> {
        val raw = prefs.getString(KEY_SCHEDULES, null) ?: return emptyList()
        return try {
            val type = object : TypeToken<List<JarvisSchedule>>() {}.type
            gson.fromJson<List<JarvisSchedule>>(raw, type) ?: emptyList()
        } catch (_: Exception) {
            emptyList()
        }
    }

    companion object {
        private const val PREFS_NAME = "jarvis_local_store"
        private const val KEY_NOTES = "notes_json"
        private const val KEY_ROUTINES = "routines_json"
        private const val KEY_TEMPLATES = "sms_templates_json"
        private const val KEY_AUTOMATION_LOG = "automation_log_json"
        private const val KEY_SCHEDULES = "schedules_json"
    }
}
