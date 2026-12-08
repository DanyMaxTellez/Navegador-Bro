package com.DanyMax.navegador.bro.ai

import android.content.Context

/**
 * Persists Bro AI preferences: Cloud vs Gemini Nano mode, Gemini API key, and live web search toggle.
 */
class BroAiConfig(context: Context) {
    private val prefs = context.applicationContext.getSharedPreferences("bro_ai_prefs", Context.MODE_PRIVATE)

    var apiKey: String
        get() = prefs.getString("api_key", "").orEmpty()
        set(value) {
            val clean = value.trim()
            val prev = prefs.getString("api_key", "").orEmpty()
            val ed = prefs.edit().putString("api_key", clean)
            if (prev != clean) ed.remove("cached_model")
            ed.apply()
        }

    var cachedModel: String
        get() = prefs.getString("cached_model", "").orEmpty()
        set(value) { prefs.edit().putString("cached_model", value.trim()).apply() }

    var engineMode: AiEngineMode
        get() = if (prefs.getBoolean("use_nano", false)) AiEngineMode.NANO else AiEngineMode.CLOUD
        set(value) { prefs.edit().putBoolean("use_nano", value == AiEngineMode.NANO).apply() }

    var webSearchEnabled: Boolean
        get() = prefs.getBoolean("web_search", true)
        set(value) { prefs.edit().putBoolean("web_search", value).apply() }
}
