package com.danymaxapps.navegadorbro.data

import android.content.Context
import android.net.Uri
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import org.json.JSONArray
import org.json.JSONObject
import java.io.File

data class HistoryEntry(
    val url: String,
    val title: String,
    val timestampMs: Long,
) {
    val host: String
        get() = try { Uri.parse(url).host.orEmpty().removePrefix("www.") } catch (_: Exception) { "" }

    val faviconUrl: String
        get() = if (host.isEmpty()) "" else "https://www.google.com/s2/favicons?sz=128&domain=$host"
}

class HistoryRepository(context: Context) {
    private val file = File(context.filesDir, "bro_history.json")
    private val _entries = MutableStateFlow(load())
    val entries: StateFlow<List<HistoryEntry>> = _entries.asStateFlow()

    fun record(url: String, title: String) {
        val cleanUrl = url.trim()
        if (!cleanUrl.startsWith("http://") && !cleanUrl.startsWith("https://")) return
        val cleanTitle = title.trim().ifBlank {
            try { Uri.parse(cleanUrl).host.orEmpty().removePrefix("www.") } catch (_: Exception) { cleanUrl }
        }
        val now = System.currentTimeMillis()
        val updated = buildList {
            add(HistoryEntry(cleanUrl, cleanTitle, now))
            _entries.value.forEach { e ->
                if (e.url != cleanUrl && size < 300) add(e)
            }
        }
        _entries.value = updated
        save(updated)
    }

    fun remove(url: String) {
        val updated = _entries.value.filterNot { it.url == url }
        _entries.value = updated
        save(updated)
    }

    fun clearAll() {
        _entries.value = emptyList()
        save(emptyList())
    }

    fun reload() {
        _entries.value = load()
    }

    private fun load(): List<HistoryEntry> = try {
        if (!file.exists()) emptyList()
        else {
            val arr = JSONArray(file.readText())
            List(arr.length()) { i ->
                val o = arr.getJSONObject(i)
                HistoryEntry(o.optString("u"), o.optString("t"), o.optLong("ts"))
            }.filter { it.url.isNotBlank() }
        }
    } catch (_: Exception) {
        emptyList()
    }

    private fun save(list: List<HistoryEntry>) {
        try {
            val arr = JSONArray()
            list.forEach { e ->
                arr.put(JSONObject().apply {
                    put("u", e.url)
                    put("t", e.title)
                    put("ts", e.timestampMs)
                })
            }
            file.writeText(arr.toString())
        } catch (_: Exception) {}
    }
}
