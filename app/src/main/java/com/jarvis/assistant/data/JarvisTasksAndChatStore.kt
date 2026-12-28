package com.jarvis.assistant.data

import android.content.Context
import androidx.core.content.edit
import com.google.gson.Gson
import com.google.gson.reflect.TypeToken
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import java.util.UUID

data class JarvisTodoItem(
    val id: String,
    val text: String,
    val done: Boolean = false,
    val createdAtMs: Long = System.currentTimeMillis()
)

data class JarvisShoppingItem(
    val id: String,
    val name: String,
    val bought: Boolean = false,
    val createdAtMs: Long = System.currentTimeMillis()
)

data class JarvisChatEntry(
    val id: String,
    val role: String, // "user", "jarvis", "tool"
    val text: String,
    val timestampMs: Long = System.currentTimeMillis()
)

/**
 * Local storage for Phase 7+ voice To-Do list, Shopping list, and opt-in searchable
 * conversation history (strictly disabled by default until user enables it).
 */
class JarvisTasksAndChatStore(context: Context) {
    private val prefs = context.applicationContext
        .getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
    private val gson = Gson()

    private val _todos = MutableStateFlow(loadTodos())
    val todos: StateFlow<List<JarvisTodoItem>> = _todos.asStateFlow()

    private val _shopping = MutableStateFlow(loadShopping())
    val shopping: StateFlow<List<JarvisShoppingItem>> = _shopping.asStateFlow()

    private val _chatHistory = MutableStateFlow(loadChat())
    val chatHistory: StateFlow<List<JarvisChatEntry>> = _chatHistory.asStateFlow()

    fun addTodo(text: String): JarvisTodoItem {
        val item = JarvisTodoItem(UUID.randomUUID().toString().take(8), text.trim().take(160))
        val next = (listOf(item) + _todos.value).take(80)
        prefs.edit { putString(KEY_TODOS, gson.toJson(next)) }
        _todos.value = next
        return item
    }

    fun toggleTodo(idOrText: String): Boolean {
        var found = false
        val q = idOrText.trim().lowercase()
        val next = _todos.value.map {
            if (it.id.equals(q, true) || it.text.lowercase().contains(q)) {
                found = true
                it.copy(done = !it.done)
            } else it
        }
        if (found) {
            prefs.edit { putString(KEY_TODOS, gson.toJson(next)) }
            _todos.value = next
        }
        return found
    }

    fun deleteTodo(idOrText: String): Boolean {
        val q = idOrText.trim().lowercase()
        val before = _todos.value
        val next = before.filterNot { it.id.equals(q, true) || it.text.equals(q, true) }
        if (next.size == before.size) return false
        prefs.edit { putString(KEY_TODOS, gson.toJson(next)) }
        _todos.value = next
        return true
    }

    fun addShoppingItem(name: String): JarvisShoppingItem {
        val item = JarvisShoppingItem(UUID.randomUUID().toString().take(8), name.trim().take(120))
        val next = (listOf(item) + _shopping.value).take(100)
        prefs.edit { putString(KEY_SHOPPING, gson.toJson(next)) }
        _shopping.value = next
        return item
    }

    fun toggleShoppingItem(idOrName: String): Boolean {
        val q = idOrName.trim().lowercase()
        var found = false
        val next = _shopping.value.map {
            if (it.id.equals(q, true) || it.name.lowercase().contains(q)) {
                found = true
                it.copy(bought = !it.bought)
            } else it
        }
        if (found) {
            prefs.edit { putString(KEY_SHOPPING, gson.toJson(next)) }
            _shopping.value = next
        }
        return found
    }

    fun removeShoppingItem(idOrName: String): Boolean {
        val q = idOrName.trim().lowercase()
        val before = _shopping.value
        val next = before.filterNot { it.id.equals(q, true) || it.name.lowercase() == q }
        if (next.size == before.size) return false
        prefs.edit { putString(KEY_SHOPPING, gson.toJson(next)) }
        _shopping.value = next
        return true
    }

    fun recordChat(role: String, text: String, enabled: Boolean) {
        if (!enabled) return
        val cleaned = text.trim().take(400)
        if (cleaned.isEmpty()) return
        val entry = JarvisChatEntry(UUID.randomUUID().toString().take(8), role, cleaned)
        val next = (listOf(entry) + _chatHistory.value).take(200)
        prefs.edit { putString(KEY_CHAT, gson.toJson(next)) }
        _chatHistory.value = next
    }

    fun clearChatHistory() {
        prefs.edit { remove(KEY_CHAT) }
        _chatHistory.value = emptyList()
    }

    private fun loadTodos(): List<JarvisTodoItem> = try {
        val raw = prefs.getString(KEY_TODOS, null) ?: return emptyList()
        gson.fromJson(raw, object : TypeToken<List<JarvisTodoItem>>() {}.type) ?: emptyList()
    } catch (_: Exception) {
        emptyList()
    }

    private fun loadShopping(): List<JarvisShoppingItem> = try {
        val raw = prefs.getString(KEY_SHOPPING, null) ?: return emptyList()
        gson.fromJson(raw, object : TypeToken<List<JarvisShoppingItem>>() {}.type) ?: emptyList()
    } catch (_: Exception) {
        emptyList()
    }

    private fun loadChat(): List<JarvisChatEntry> = try {
        val raw = prefs.getString(KEY_CHAT, null) ?: return emptyList()
        gson.fromJson(raw, object : TypeToken<List<JarvisChatEntry>>() {}.type) ?: emptyList()
    } catch (_: Exception) {
        emptyList()
    }

    companion object {
        private const val PREFS_NAME = "jarvis_tasks_chat_store"
        private const val KEY_TODOS = "todos_json"
        private const val KEY_SHOPPING = "shopping_json"
        private const val KEY_CHAT = "chat_history_json"
    }
}
