package com.jarvis.assistant.data

import android.content.Context
import androidx.core.content.edit
import com.google.gson.Gson
import com.google.gson.reflect.TypeToken
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import java.util.UUID

data class JarvisMemoryItem(
    val id: String,
    val key: String,
    val value: String,
    val updatedAtMs: Long
)

data class JarvisReminder(
    val id: String,
    val text: String,
    val triggerAtMs: Long,
    val fired: Boolean = false
)

data class JarvisTriggerRule(
    val id: String,
    val event: String, // charger_connected, charger_disconnected, battery_low, headset_connected
    val label: String,
    val steps: List<String>,
    val enabled: Boolean = true
)

/**
 * Local JSON store for long-term personal memory, exact voice reminders,
 * and If-Then device event triggers.
 */
class JarvisProStore(context: Context) {
    private val appContext = context.applicationContext
    private val prefs = appContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
    private val memoryPrefs = createEncryptedMemoryPrefs(appContext)
    private val gson = Gson()

    init {
        migrateLegacyMemoriesIfNeeded()
    }

    private val _memories = MutableStateFlow(loadMemories())
    val memories: StateFlow<List<JarvisMemoryItem>> = _memories.asStateFlow()

    private val _reminders = MutableStateFlow(loadReminders())
    val reminders: StateFlow<List<JarvisReminder>> = _reminders.asStateFlow()

    private val _triggers = MutableStateFlow(loadTriggers())
    val triggers: StateFlow<List<JarvisTriggerRule>> = _triggers.asStateFlow()

    private fun createEncryptedMemoryPrefs(ctx: Context): android.content.SharedPreferences {
        return try {
            val masterKey = androidx.security.crypto.MasterKey.Builder(ctx)
                .setKeyScheme(androidx.security.crypto.MasterKey.KeyScheme.AES256_GCM)
                .build()
            androidx.security.crypto.EncryptedSharedPreferences.create(
                ctx,
                ENCRYPTED_MEMORY_PREFS,
                masterKey,
                androidx.security.crypto.EncryptedSharedPreferences.PrefKeyEncryptionScheme.AES256_SIV,
                androidx.security.crypto.EncryptedSharedPreferences.PrefValueEncryptionScheme.AES256_GCM
            )
        } catch (_: Exception) {
            // Fallback to private app prefs only if Keystore is unavailable on unusual devices
            prefs
        }
    }

    private fun migrateLegacyMemoriesIfNeeded() {
        val legacy = prefs.getString(KEY_MEMORIES, null)
        if (!legacy.isNullOrBlank() && memoryPrefs !== prefs) {
            if (memoryPrefs.getString(KEY_MEMORIES, null).isNullOrBlank()) {
                memoryPrefs.edit { putString(KEY_MEMORIES, legacy) }
            }
            prefs.edit { remove(KEY_MEMORIES) }
        }
    }

    fun saveMemory(key: String, value: String): JarvisMemoryItem {
        val k = key.trim().take(48)
        val v = value.trim().take(240)
        val now = System.currentTimeMillis()
        val existing = _memories.value.filterNot { it.key.equals(k, ignoreCase = true) }
        val item = JarvisMemoryItem(UUID.randomUUID().toString().take(8), k, v, now)
        val next = (listOf(item) + existing).take(60)
        memoryPrefs.edit { putString(KEY_MEMORIES, gson.toJson(next)) }
        _memories.value = next
        return item
    }

    fun deleteMemory(id: String): Boolean {
        val before = _memories.value
        val next = before.filterNot { it.id == id || it.key.equals(id, ignoreCase = true) }
        if (next.size == before.size) return false
        memoryPrefs.edit { putString(KEY_MEMORIES, gson.toJson(next)) }
        _memories.value = next
        return true
    }

    fun clearAllMemories() {
        memoryPrefs.edit { remove(KEY_MEMORIES) }
        _memories.value = emptyList()
    }

    fun formatMemoriesForPrompt(): String {
        val list = _memories.value
        if (list.isEmpty()) return ""
        return list.take(25).joinToString("\n") { "- ${it.key}: ${it.value}" }
    }

    fun addReminder(text: String, triggerAtMs: Long): JarvisReminder {
        val item = JarvisReminder(
            id = UUID.randomUUID().toString().take(8),
            text = text.trim().take(180),
            triggerAtMs = triggerAtMs,
            fired = false
        )
        val next = (listOf(item) + _reminders.value).sortedBy { it.triggerAtMs }.take(40)
        prefs.edit { putString(KEY_REMINDERS, gson.toJson(next)) }
        _reminders.value = next
        return item
    }

    fun markReminderFired(id: String) {
        val next = _reminders.value.map { if (it.id == id) it.copy(fired = true) else it }
        prefs.edit { putString(KEY_REMINDERS, gson.toJson(next)) }
        _reminders.value = next
    }

    fun deleteReminder(id: String): Boolean {
        val before = _reminders.value
        val next = before.filterNot { it.id == id }
        if (next.size == before.size) return false
        prefs.edit { putString(KEY_REMINDERS, gson.toJson(next)) }
        _reminders.value = next
        return true
    }

    fun addTrigger(event: String, label: String, rawSteps: List<String>): JarvisTriggerRule {
        val item = JarvisTriggerRule(
            id = UUID.randomUUID().toString().take(8),
            event = event.trim().lowercase(),
            label = label.trim().ifEmpty { event }.take(40),
            steps = rawSteps.map { it.trim().lowercase() }.filter { it.isNotBlank() },
            enabled = true
        )
        val next = listOf(item) + _triggers.value
        prefs.edit { putString(KEY_TRIGGERS, gson.toJson(next.take(25))) }
        _triggers.value = next.take(25)
        return item
    }

    fun toggleTrigger(id: String) {
        val next = _triggers.value.map { if (it.id == id) it.copy(enabled = !it.enabled) else it }
        prefs.edit { putString(KEY_TRIGGERS, gson.toJson(next)) }
        _triggers.value = next
    }

    fun deleteTrigger(id: String) {
        val next = _triggers.value.filterNot { it.id == id }
        prefs.edit { putString(KEY_TRIGGERS, gson.toJson(next)) }
        _triggers.value = next
    }

    fun matchingTriggers(event: String): List<JarvisTriggerRule> {
        return _triggers.value.filter { it.enabled && it.event.equals(event, ignoreCase = true) }
    }

    private fun loadMemories(): List<JarvisMemoryItem> {
        val raw = memoryPrefs.getString(KEY_MEMORIES, null) ?: return emptyList()
        return try {
            val type = object : TypeToken<List<JarvisMemoryItem>>() {}.type
            gson.fromJson<List<JarvisMemoryItem>>(raw, type) ?: emptyList()
        } catch (_: Exception) {
            emptyList()
        }
    }

    private fun loadReminders(): List<JarvisReminder> {
        val raw = prefs.getString(KEY_REMINDERS, null) ?: return emptyList()
        return try {
            val type = object : TypeToken<List<JarvisReminder>>() {}.type
            gson.fromJson<List<JarvisReminder>>(raw, type) ?: emptyList()
        } catch (_: Exception) {
            emptyList()
        }
    }

    private fun loadTriggers(): List<JarvisTriggerRule> {
        val raw = prefs.getString(KEY_TRIGGERS, null)
        if (raw.isNullOrBlank()) return defaultTriggers()
        return try {
            val type = object : TypeToken<List<JarvisTriggerRule>>() {}.type
            gson.fromJson<List<JarvisTriggerRule>>(raw, type)?.takeIf { it.isNotEmpty() } ?: defaultTriggers()
        } catch (_: Exception) {
            defaultTriggers()
        }
    }

    private fun defaultTriggers(): List<JarvisTriggerRule> = listOf(
        JarvisTriggerRule(
            id = "chg_quiet",
            event = EVENT_CHARGER_CONNECTED,
            label = "Charger Night Mode",
            steps = listOf("bright_20", "vol_20"),
            enabled = false
        ),
        JarvisTriggerRule(
            id = "bat_save",
            event = EVENT_BATTERY_LOW,
            label = "Low Battery Saver",
            steps = listOf("bright_15", "flash_off"),
            enabled = true
        ),
        JarvisTriggerRule(
            id = "hs_media",
            event = EVENT_HEADSET_CONNECTED,
            label = "Headset Volume Ready",
            steps = listOf("vol_55"),
            enabled = true
        )
    )

    companion object {
        private const val PREFS_NAME = "jarvis_pro_store"
        private const val ENCRYPTED_MEMORY_PREFS = "jarvis_encrypted_memories"
        private const val KEY_MEMORIES = "memories_json"
        private const val KEY_REMINDERS = "reminders_json"
        private const val KEY_TRIGGERS = "triggers_json"

        const val EVENT_CHARGER_CONNECTED = "charger_connected"
        const val EVENT_CHARGER_DISCONNECTED = "charger_disconnected"
        const val EVENT_BATTERY_LOW = "battery_low"
        const val EVENT_HEADSET_CONNECTED = "headset_connected"
    }
}
