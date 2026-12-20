package com.danymaxapps.navegadorbro.ai

import android.content.Context
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import org.json.JSONArray
import java.io.File

/**
 * Private on-device personal memory & notes for Bro AI (stored in bro_ai_memory.json).
 * Injected into every prompt so both Gemini Nano and Gemini Cloud remember user preferences.
 */
class BroAiMemory(context: Context) {
    private val file = File(context.applicationContext.filesDir, "bro_ai_memory.json")
    private val _notes = MutableStateFlow(load())
    val notes: StateFlow<List<String>> = _notes.asStateFlow()

    fun reload() {
        _notes.value = load()
    }

    fun addNote(raw: String): Boolean {
        val clean = raw.trim().take(240)
        if (clean.isEmpty()) return false
        if (_notes.value.any { it.equals(clean, ignoreCase = true) }) return false
        val next = (listOf(clean) + _notes.value).take(40)
        update(next)
        return true
    }

    fun removeByQuery(query: String): String? {
        val q = query.trim().lowercase()
        if (q.isEmpty()) return null
        val target = _notes.value.firstOrNull { it.lowercase().contains(q) } ?: return null
        update(_notes.value - target)
        return target
    }

    fun removeAt(index: Int) {
        val cur = _notes.value
        if (index !in cur.indices) return
        update(cur.filterIndexed { i, _ -> i != index })
    }

    fun clearAll() {
        update(emptyList())
    }

    fun buildPromptSection(): String {
        val list = _notes.value
        if (list.isEmpty()) return ""
        return buildString {
            appendLine("MEMORIA PERSONAL DEL USUARIO (respeta estas preferencias y notas):")
            list.forEach { appendLine("- $it") }
        }
    }

    private fun update(list: List<String>) {
        _notes.value = list
        try {
            val arr = JSONArray()
            list.forEach { arr.put(it) }
            val tmp = File(file.parentFile, "bro_ai_memory.tmp")
            tmp.writeText(arr.toString())
            if (!tmp.renameTo(file)) file.writeText(arr.toString())
        } catch (_: Exception) {}
    }

    private fun load(): List<String> = try {
        if (!file.exists()) emptyList()
        else {
            val arr = JSONArray(file.readText())
            List(arr.length()) { arr.optString(it).trim() }.filter { it.isNotEmpty() }
        }
    } catch (_: Exception) {
        emptyList()
    }
}
