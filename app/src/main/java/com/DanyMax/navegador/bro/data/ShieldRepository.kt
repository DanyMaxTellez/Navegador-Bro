package com.DanyMax.navegador.bro.data

import android.content.Context
import com.DanyMax.navegador.bro.browser.AdBlocker
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient
import okhttp3.Request
import org.json.JSONObject
import java.io.File
import java.util.concurrent.TimeUnit

/**
 * Manages updatable ABP / hosts filter lists, per-site whitelist, and Anti-Redirect state.
 * Stores downloaded lists in filesDir/filters/ and compiles them into AdBlocker's fast HashSet.
 */
class ShieldRepository(context: Context) {
    private val configFile = File(context.filesDir, "bro_shield.json")
    private val filtersDir = File(context.filesDir, "filters").apply { mkdirs() }
    private val http = OkHttpClient.Builder()
        .connectTimeout(15, TimeUnit.SECONDS)
        .readTimeout(25, TimeUnit.SECONDS)
        .build()

    private val _config = MutableStateFlow(loadConfig())
    val config: StateFlow<ShieldConfig> = _config.asStateFlow()

    init {
        rebuildAdBlocker(_config.value)
    }

    fun reload() {
        val loaded = loadConfig()
        val total = rebuildAdBlocker(loaded)
        _config.value = loaded.copy(totalActiveRules = total)
    }

    fun setAdBlockEnabled(enabled: Boolean) {
        updateConfig(_config.value.copy(adBlockEnabled = enabled))
    }

    fun setAntiRedirectEnabled(enabled: Boolean) {
        updateConfig(_config.value.copy(antiRedirectEnabled = enabled))
    }

    fun setHttpsOnlyEnabled(enabled: Boolean) {
        updateConfig(_config.value.copy(httpsOnlyEnabled = enabled))
    }

    fun toggleList(id: String) {
        val next = _config.value.lists.map { if (it.id == id) it.copy(enabled = !it.enabled) else it }
        updateConfig(_config.value.copy(lists = next))
    }

    fun addCustomList(name: String, url: String): String {
        val cleanUrl = url.trim().let { if (it.contains("://")) it else "https://$it" }
        val id = "custom_${System.currentTimeMillis()}"
        val cleanName = name.trim().ifBlank { cleanUrl.substringAfterLast('/').ifBlank { "Filtro personalizado" } }
        val item = FilterListSource(id = id, name = cleanName, url = cleanUrl, enabled = true, custom = true)
        updateConfig(_config.value.copy(lists = _config.value.lists + item))
        return id
    }

    fun removeCustomList(id: String) {
        File(filtersDir, "$id.txt").delete()
        val next = _config.value.lists.filterNot { it.id == id && it.custom }
        updateConfig(_config.value.copy(lists = next))
    }

    fun addWhitelist(domain: String) {
        val clean = domain.trim().lowercase().removePrefix("https://").removePrefix("http://")
            .substringBefore('/').removePrefix("www.")
        if (clean.isEmpty()) return
        updateConfig(_config.value.copy(whitelist = _config.value.whitelist + clean))
    }

    fun removeWhitelist(domain: String) {
        updateConfig(_config.value.copy(whitelist = _config.value.whitelist - domain))
    }

    suspend fun updateAllEnabled(): Int = withContext(Dispatchers.IO) {
        var updatedCount = 0
        val currentLists = _config.value.lists.toMutableList()
        for (i in currentLists.indices) {
            val src = currentLists[i]
            if (!src.enabled) continue
            val downloaded = downloadAndParse(src)
            if (downloaded != null) {
                currentLists[i] = downloaded
                updatedCount++
            }
        }
        updateConfig(_config.value.copy(lists = currentLists))
        updatedCount
    }

    suspend fun updateSingle(id: String): Boolean = withContext(Dispatchers.IO) {
        val list = _config.value.lists.toMutableList()
        val idx = list.indexOfFirst { it.id == id }
        if (idx < 0) return@withContext false
        val downloaded = downloadAndParse(list[idx]) ?: return@withContext false
        list[idx] = downloaded
        updateConfig(_config.value.copy(lists = list))
        true
    }

    private fun downloadAndParse(src: FilterListSource): FilterListSource? {
        return try {
            val req = Request.Builder().url(src.url).header("User-Agent", "NavegadorBro/2.0").build()
            val body = http.newCall(req).execute().use { resp ->
                if (!resp.isSuccessful) return null
                resp.body?.string().orEmpty()
            }
            if (body.length < 20) return null
            val domains = extractDomains(body)
            val file = File(filtersDir, "${src.id}.txt")
            val text = domains.joinToString("\n")
            file.writeText(text)
            src.copy(
                lastUpdatedMs = System.currentTimeMillis(),
                sizeBytes = body.toByteArray().size.toLong(),
                ruleCount = domains.size,
            )
        } catch (_: Exception) {
            null
        }
    }

    private fun extractDomains(raw: String): Set<String> {
        val out = HashSet<String>(4096)
        raw.lineSequence().forEach { line ->
            val t = line.trim()
            if (t.isEmpty() || t.startsWith("!") || t.startsWith("#") || t.startsWith("@@") || t.contains("##")) return@forEach
            val host = when {
                // ABP format: ||example.com^ or ||example.com^$third-party
                t.startsWith("||") -> {
                    val after = t.substring(2)
                    val end = after.indexOfAny(charArrayOf('^', '/', '$', '*'))
                    if (end > 0 && (after[end] == '^' || after[end] == '$')) after.substring(0, end) else ""
                }
                // Hosts format: 0.0.0.0 example.com or 127.0.0.1 example.com
                t.startsWith("0.0.0.0 ") || t.startsWith("127.0.0.1 ") -> {
                    t.substringAfter(' ').trim().substringBefore(' ').substringBefore('#')
                }
                // Plain domain list (e.g. Spam404)
                !t.contains(' ') && !t.contains('/') && t.contains('.') -> t
                else -> ""
            }.lowercase().removePrefix("www.")
            if (host.length in 4..120 && host.contains('.') && host != "localhost" && !host.startsWith(".")) {
                out.add(host)
            }
        }
        return out
    }

    private fun updateConfig(cfg: ShieldConfig) {
        val total = rebuildAdBlocker(cfg)
        val finalCfg = cfg.copy(totalActiveRules = total)
        _config.value = finalCfg
        try {
            val tmp = File(configFile.parentFile, "bro_shield.tmp")
            tmp.writeText(finalCfg.toJson().toString())
            if (!tmp.renameTo(configFile)) configFile.writeText(finalCfg.toJson().toString())
        } catch (_: Exception) {}
    }

    private fun rebuildAdBlocker(cfg: ShieldConfig): Int {
        val combined = HashSet<String>(8192)
        cfg.lists.filter { it.enabled }.forEach { src ->
            val f = File(filtersDir, "${src.id}.txt")
            if (f.exists()) {
                try {
                    f.forEachLine { l -> if (l.isNotEmpty()) combined.add(l) }
                } catch (_: Exception) {}
            }
        }
        com.DanyMax.navegador.bro.browser.HttpsOnlyGuard.enabled = cfg.httpsOnlyEnabled
        AdBlocker.configure(
            enabled = cfg.adBlockEnabled,
            antiRedirect = cfg.antiRedirectEnabled,
            extraHosts = combined,
            whitelist = cfg.whitelist,
        )
        return AdBlocker.activeRuleCount()
    }

    private fun loadConfig(): ShieldConfig = try {
        if (configFile.exists()) ShieldConfig.fromJson(JSONObject(configFile.readText())) else ShieldConfig()
    } catch (_: Exception) {
        ShieldConfig()
    }
}
