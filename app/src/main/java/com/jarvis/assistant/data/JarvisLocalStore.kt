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
        )
    )

    companion object {
        private const val PREFS_NAME = "jarvis_local_store"
        private const val KEY_NOTES = "notes_json"
        private const val KEY_ROUTINES = "routines_json"
    }
}
