package com.danymaxapps.navegadorbro.ai

import org.json.JSONArray
import org.json.JSONObject

enum class AiEngineMode { CLOUD, NANO }

data class BroAiSource(val title: String, val url: String) {
    fun toJson(): JSONObject = JSONObject().apply {
        put("title", title)
        put("url", url)
    }

    companion object {
        fun fromJson(j: JSONObject) = BroAiSource(
            title = j.optString("title"),
            url = j.optString("url"),
        )
    }
}

data class BroAiMessage(
    val id: String = "msg_${System.nanoTime()}",
    val text: String,
    val isUser: Boolean,
    val timestamp: Long = System.currentTimeMillis(),
    val sources: List<BroAiSource> = emptyList(),
) {
    fun toJson(): JSONObject = JSONObject().apply {
        put("id", id)
        put("text", text)
        put("isUser", isUser)
        put("ts", timestamp)
        if (sources.isNotEmpty()) {
            val arr = JSONArray()
            sources.forEach { arr.put(it.toJson()) }
            put("sources", arr)
        }
    }

    companion object {
        fun fromJson(j: JSONObject): BroAiMessage {
            val sArr = j.optJSONArray("sources")
            val src = if (sArr != null) {
                List(sArr.length()) { BroAiSource.fromJson(sArr.getJSONObject(it)) }
            } else emptyList()
            return BroAiMessage(
                id = j.optString("id", "msg_${System.nanoTime()}"),
                text = j.optString("text"),
                isUser = j.optBoolean("isUser", false),
                timestamp = j.optLong("ts", System.currentTimeMillis()),
                sources = src,
            )
        }
    }
}

data class BroAiPageContext(
    val title: String,
    val url: String,
    val content: String,
)

data class BroAiSession(
    val id: String = "chat_${System.nanoTime()}",
    val title: String = "Nuevo chat",
    val updatedAt: Long = System.currentTimeMillis(),
    val messages: List<BroAiMessage> = emptyList(),
) {
    fun toJson(): JSONObject = JSONObject().apply {
        put("id", id)
        put("title", title)
        put("updatedAt", updatedAt)
        val arr = JSONArray()
        messages.forEach { arr.put(it.toJson()) }
        put("messages", arr)
    }

    companion object {
        fun fromJson(j: JSONObject): BroAiSession {
            val mArr = j.optJSONArray("messages")
            val msgs = if (mArr != null) {
                List(mArr.length()) { BroAiMessage.fromJson(mArr.getJSONObject(it)) }
            } else emptyList()
            return BroAiSession(
                id = j.optString("id", "chat_${System.nanoTime()}"),
                title = j.optString("title", "Chat"),
                updatedAt = j.optLong("updatedAt", System.currentTimeMillis()),
                messages = msgs,
            )
        }
    }
}
