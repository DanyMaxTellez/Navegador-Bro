package com.danymaxapps.navegadorbro.data

import android.content.Context
import android.net.Uri
import org.json.JSONArray
import org.json.JSONObject
import java.io.File

/**
 * Exports and restores Navegador Bro data (bookmarks & pinned dock, history,
 * Shield filter config & whitelist, and Bro AI memory) as a single JSON file via SAF.
 */
object BackupManager {
    fun exportToUri(context: Context, uri: Uri): Boolean = try {
        val root = JSONObject().apply {
            put("app", "NavegadorBro")
            put("version", 1)
            put("exportedAt", System.currentTimeMillis())
            readJsonArray(File(context.filesDir, "bro_bookmarks.json"))?.let { put("bookmarks", it) }
            readJsonArray(File(context.filesDir, "bro_history.json"))?.let { put("history", it) }
            readJsonObject(File(context.filesDir, "bro_shield.json"))?.let { put("shield", it) }
            readJsonArray(File(context.filesDir, "bro_ai_memory.json"))?.let { put("aiMemory", it) }
        }
        context.contentResolver.openOutputStream(uri, "wt")?.use { out ->
            out.write(root.toString(2).toByteArray(Charsets.UTF_8))
        } != null
    } catch (_: Exception) {
        false
    }

    fun importFromUri(
        context: Context,
        uri: Uri,
        bookmarksRepo: BookmarksRepository,
        historyRepo: HistoryRepository,
        shieldRepo: ShieldRepository,
        broAiMemory: com.danymaxapps.navegadorbro.ai.BroAiMemory? = null,
    ): Boolean = try {
        val text = context.contentResolver.openInputStream(uri)?.bufferedReader()?.use { it.readText() }
            ?: return false
        val root = JSONObject(text)
        if (root.optString("app") != "NavegadorBro") return false

        root.optJSONArray("bookmarks")?.let { arr ->
            val json = arr.toString()
            File(context.filesDir, "bro_bookmarks.json").writeText(json)
            context.getSharedPreferences("bro_bookmarks_backup", Context.MODE_PRIVATE)
                .edit().putString("json", json).apply()
            bookmarksRepo.reload()
        }
        root.optJSONArray("history")?.let { arr ->
            File(context.filesDir, "bro_history.json").writeText(arr.toString())
            historyRepo.reload()
        }
        root.optJSONObject("shield")?.let { obj ->
            File(context.filesDir, "bro_shield.json").writeText(obj.toString())
            shieldRepo.reload()
        }
        root.optJSONArray("aiMemory")?.let { arr ->
            File(context.filesDir, "bro_ai_memory.json").writeText(arr.toString())
            broAiMemory?.reload()
        }
        true
    } catch (_: Exception) {
        false
    }

    private fun readJsonArray(f: File): JSONArray? = try {
        if (f.exists()) JSONArray(f.readText()) else null
    } catch (_: Exception) { null }

    private fun readJsonObject(f: File): JSONObject? = try {
        if (f.exists()) JSONObject(f.readText()) else null
    } catch (_: Exception) { null }
}
