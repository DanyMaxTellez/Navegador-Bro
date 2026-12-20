package com.danymaxapps.navegadorbro.data

import org.json.JSONArray
import org.json.JSONObject

data class FilterListSource(
    val id: String,
    val name: String,
    val url: String,
    val enabled: Boolean = true,
    val custom: Boolean = false,
    val lastUpdatedMs: Long = 0L,
    val sizeBytes: Long = 0L,
    val ruleCount: Int = 0,
) {
    fun toJson(): JSONObject = JSONObject().apply {
        put("id", id); put("name", name); put("url", url)
        put("enabled", enabled); put("custom", custom)
        put("updated", lastUpdatedMs); put("size", sizeBytes); put("rules", ruleCount)
    }

    companion object {
        fun fromJson(j: JSONObject) = FilterListSource(
            id = j.optString("id"),
            name = j.optString("name"),
            url = j.optString("url"),
            enabled = j.optBoolean("enabled", true),
            custom = j.optBoolean("custom", false),
            lastUpdatedMs = j.optLong("updated", 0L),
            sizeBytes = j.optLong("size", 0L),
            ruleCount = j.optInt("rules", 0),
        )
    }
}

data class ShieldConfig(
    val standardMode: Boolean = false,
    val adBlockEnabled: Boolean = true,
    val antiRedirectEnabled: Boolean = true,
    val httpsOnlyEnabled: Boolean = false,
    val whitelist: Set<String> = emptySet(),
    val lists: List<FilterListSource> = DEFAULT_FILTER_LISTS,
    val totalActiveRules: Int = 0,
    val filterFormatVersion: Int = CURRENT_FILTER_FORMAT_VERSION,
) {
    fun toJson(): JSONObject = JSONObject().apply {
        put("standardMode", standardMode)
        put("adBlock", adBlockEnabled)
        put("antiRedirect", antiRedirectEnabled)
        put("httpsOnly", httpsOnlyEnabled)
        put("filterFormatVersion", filterFormatVersion)
        put("whitelist", JSONArray(whitelist.toList()))
        val arr = JSONArray()
        lists.forEach { arr.put(it.toJson()) }
        put("lists", arr)
    }

    companion object {
        const val CURRENT_FILTER_FORMAT_VERSION = 2

        val DEFAULT_FILTER_LISTS = listOf(
            FilterListSource("peter_lowe", "Peter Lowe's list", "https://pgl.yoyo.org/adservers/serverlist.php?hostformat=hosts&showintro=0&mimetype=plaintext", true),
            FilterListSource("easylist", "EasyList", "https://easylist.to/easylist/easylist.txt", true),
            FilterListSource("easylist_es", "EasyList Spanish", "https://easylist-downloads.adblockplus.org/easylistspanish.txt", true),
            FilterListSource("easyprivacy", "EasyPrivacy", "https://easylist.to/easylist/easyprivacy.txt", true),
            FilterListSource("spam404", "Spam404 (Malware)", "https://raw.githubusercontent.com/Spam404/lists/master/main-blacklist.txt", true),
            FilterListSource("fanboy_annoy", "Fanboy's Annoyance List", "https://secure.fanboy.co.nz/fanboy-annoyance.txt", false),
        )

        fun fromJson(j: JSONObject): ShieldConfig {
            val wlArr = j.optJSONArray("whitelist")
            val wl = buildSet {
                if (wlArr != null) for (i in 0 until wlArr.length()) {
                    val v = wlArr.optString(i).trim().lowercase()
                    if (v.isNotEmpty()) add(v)
                }
            }
            val lArr = j.optJSONArray("lists")
            val parsedLists = if (lArr != null && lArr.length() > 0) {
                List(lArr.length()) { FilterListSource.fromJson(lArr.getJSONObject(it)) }
            } else DEFAULT_FILTER_LISTS
            return ShieldConfig(
                standardMode = j.optBoolean("standardMode", false),
                adBlockEnabled = j.optBoolean("adBlock", true),
                antiRedirectEnabled = j.optBoolean("antiRedirect", true),
                httpsOnlyEnabled = j.optBoolean("httpsOnly", false),
                whitelist = wl,
                lists = parsedLists,
                filterFormatVersion = j.optInt("filterFormatVersion", 1),
            )
        }
    }
}
