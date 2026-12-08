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
    private val configLock = Any()
    private val configFile = File(context.filesDir, "bro_shield.json")
    private val filtersDir = File(context.filesDir, "filters").apply { mkdirs() }
    private val http = OkHttpClient.Builder()
        .connectTimeout(15, TimeUnit.SECONDS)
        .readTimeout(25, TimeUnit.SECONDS)
        .build()

    var needsMigrationRefresh: Boolean = false
        private set

    private val _config = MutableStateFlow(loadConfig())
    val config: StateFlow<ShieldConfig> = _config.asStateFlow()

    init {
        _config.value = migrateOrRebuild(_config.value)
    }

    fun reload() {
        _config.value = migrateOrRebuild(loadConfig())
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
        val snapshot = _config.value.lists.filter { it.enabled }
        val updatedById = HashMap<String, FilterListSource>()
        for (src in snapshot) {
            val downloaded = downloadAndParse(src)
            if (downloaded != null) {
                updatedById[src.id] = downloaded
            }
        }
        if (updatedById.isNotEmpty()) {
            synchronized(configLock) {
                val merged = _config.value.lists.map { cur ->
                    val dl = updatedById[cur.id]
                    if (dl != null) cur.copy(lastUpdatedMs = dl.lastUpdatedMs, sizeBytes = dl.sizeBytes, ruleCount = dl.ruleCount)
                    else cur
                }
                updateConfigLocked(_config.value.copy(lists = merged))
            }
        }
        needsMigrationRefresh = false
        updatedById.size
    }

    suspend fun updateSingle(id: String): Boolean = withContext(Dispatchers.IO) {
        val src = _config.value.lists.firstOrNull { it.id == id } ?: return@withContext false
        val downloaded = downloadAndParse(src) ?: return@withContext false
        synchronized(configLock) {
            val merged = _config.value.lists.map { cur ->
                if (cur.id == id) cur.copy(lastUpdatedMs = downloaded.lastUpdatedMs, sizeBytes = downloaded.sizeBytes, ruleCount = downloaded.ruleCount)
                else cur
            }
            updateConfigLocked(_config.value.copy(lists = merged))
        }
        true
    }

    private fun downloadAndParse(src: FilterListSource): FilterListSource? {
        return try {
            val req = Request.Builder().url(src.url).header("User-Agent", "NavegadorBro/2.1").build()
            val body = http.newCall(req).execute().use { resp ->
                if (!resp.isSuccessful) return null
                resp.body?.string().orEmpty()
            }
            if (body.length < 20) return null
            val (globalHosts, thirdPartyHosts) = parseFilterList(body)
            val file = File(filtersDir, "${src.id}.txt")
            val lines = ArrayList<String>(globalHosts.size + thirdPartyHosts.size).apply {
                addAll(globalHosts)
                thirdPartyHosts.forEach { add("3p:$it") }
            }
            file.writeText(lines.joinToString("\n"))
            src.copy(
                lastUpdatedMs = System.currentTimeMillis(),
                sizeBytes = body.toByteArray().size.toLong(),
                ruleCount = globalHosts.size + thirdPartyHosts.size,
            )
        } catch (_: Exception) {
            null
        }
    }

    private fun parseFilterList(raw: String): Pair<Set<String>, Set<String>> {
        val globalHosts = HashSet<String>(4096)
        val thirdPartyHosts = HashSet<String>(1024)
        val exceptions = HashSet<String>(128)
        raw.lineSequence().forEach { line ->
            val t = line.trim()
            if (t.isEmpty() || t.startsWith("!") || t.startsWith("#") || t.startsWith("[")) return@forEach
            if (t.contains("##") || t.contains("#@#") || t.contains("#?#") || t.contains("#$#")) return@forEach
            if (t.startsWith("@@")) {
                if (t.startsWith("@@||") && t.endsWith("^")) {
                    val h = t.substring(4, t.length - 1).lowercase().removePrefix("www.")
                    if (HOST_REGEX.matches(h)) exceptions.add(h)
                }
                return@forEach
            }
            when {
                t.startsWith("||") -> {
                    val after = t.substring(2)
                    val caret = after.indexOf('^')
                    if (caret > 0) {
                        val host = after.substring(0, caret).lowercase().removePrefix("www.")
                        if (HOST_REGEX.matches(host) && host != "localhost") {
                            val tail = after.substring(caret + 1)
                            when {
                                tail.isEmpty() -> globalHosts.add(host)
                                tail.startsWith("$") -> {
                                    val opts = tail.substring(1).split(',')
                                        .map { it.trim().lowercase() }
                                        .filter { it.isNotEmpty() }
                                    if (opts.isNotEmpty() && opts.all { it in PURE_3P_OPTS }) {
                                        thirdPartyHosts.add(host)
                                    } else if (opts.isNotEmpty() && opts.all { it in PURE_GLOBAL_OPTS }) {
                                        globalHosts.add(host)
                                    }
                                }
                            }
                        }
                    }
                }
                t.startsWith("0.0.0.0 ") || t.startsWith("127.0.0.1 ") -> {
                    val host = t.substringAfter(' ').trim()
                        .substringBefore(' ').substringBefore('\t').substringBefore('#')
                        .lowercase().removePrefix("www.")
                    if (HOST_REGEX.matches(host) && host != "localhost") globalHosts.add(host)
                }
                !t.contains(' ') && !t.contains('/') && !t.contains('$') && !t.contains('*') && !t.contains('|') -> {
                    val host = t.lowercase().removePrefix("www.")
                    if (HOST_REGEX.matches(host) && host != "localhost") globalHosts.add(host)
                }
            }
        }
        globalHosts.removeAll(exceptions)
        thirdPartyHosts.removeAll(exceptions)
        thirdPartyHosts.removeAll(globalHosts)
        return globalHosts to thirdPartyHosts
    }

    private fun migrateOrRebuild(cfg: ShieldConfig): ShieldConfig = synchronized(configLock) {
        if (cfg.filterFormatVersion < ShieldConfig.CURRENT_FILTER_FORMAT_VERSION) {
            val hadCached = filtersDir.listFiles()?.any { it.extension == "txt" } == true
            filtersDir.listFiles()?.forEach { if (it.extension == "txt") it.delete() }
            val migratedLists = cfg.lists.map { it.copy(lastUpdatedMs = 0L, sizeBytes = 0L, ruleCount = 0) }
            val migrated = cfg.copy(
                lists = migratedLists,
                filterFormatVersion = ShieldConfig.CURRENT_FILTER_FORMAT_VERSION,
            )
            val total = rebuildAdBlocker(migrated)
            val finalCfg = migrated.copy(totalActiveRules = total)
            persistConfig(finalCfg)
            needsMigrationRefresh = hadCached
            return@synchronized finalCfg
        }
        var missingCache = false
        val syncedLists = cfg.lists.map { src ->
            if (src.ruleCount > 0 && !File(filtersDir, "${src.id}.txt").exists()) {
                if (src.enabled) missingCache = true
                src.copy(lastUpdatedMs = 0L, sizeBytes = 0L, ruleCount = 0)
            } else src
        }
        val effective = if (missingCache) cfg.copy(lists = syncedLists) else cfg
        val total = rebuildAdBlocker(effective)
        val finalCfg = effective.copy(totalActiveRules = total)
        if (missingCache) {
            persistConfig(finalCfg)
            needsMigrationRefresh = true
        }
        finalCfg
    }

    private fun updateConfig(cfg: ShieldConfig) = synchronized(configLock) {
        updateConfigLocked(cfg)
    }

    private fun updateConfigLocked(cfg: ShieldConfig) {
        val total = rebuildAdBlocker(cfg)
        val finalCfg = cfg.copy(totalActiveRules = total)
        _config.value = finalCfg
        persistConfig(finalCfg)
    }

    private fun persistConfig(cfg: ShieldConfig) {
        try {
            val tmp = File(configFile.parentFile, "bro_shield.tmp")
            tmp.writeText(cfg.toJson().toString())
            if (!tmp.renameTo(configFile)) configFile.writeText(cfg.toJson().toString())
        } catch (_: Exception) {}
    }

    private fun rebuildAdBlocker(cfg: ShieldConfig): Int {
        val combined = HashSet<String>(8192)
        val thirdParty = HashSet<String>(2048)
        cfg.lists.filter { it.enabled }.forEach { src ->
            val f = File(filtersDir, "${src.id}.txt")
            if (f.exists()) {
                try {
                    f.forEachLine { line ->
                        if (line.startsWith("3p:")) {
                            val h = line.substring(3)
                            if (HOST_REGEX.matches(h)) thirdParty.add(h)
                        } else if (line.isNotEmpty() && HOST_REGEX.matches(line)) {
                            combined.add(line)
                        }
                    }
                } catch (_: Exception) {}
            }
        }
        com.DanyMax.navegador.bro.browser.HttpsOnlyGuard.enabled = cfg.httpsOnlyEnabled
        AdBlocker.configure(
            enabled = cfg.adBlockEnabled,
            antiRedirect = cfg.antiRedirectEnabled,
            extraHosts = combined,
            whitelist = cfg.whitelist,
            thirdPartyHosts = thirdParty,
        )
        return AdBlocker.activeRuleCount()
    }

    private fun loadConfig(): ShieldConfig = try {
        if (configFile.exists()) ShieldConfig.fromJson(JSONObject(configFile.readText())) else ShieldConfig()
    } catch (_: Exception) {
        ShieldConfig()
    }

    companion object {
        private val HOST_REGEX = Regex("^[a-z0-9](?:[a-z0-9-]{0,61}[a-z0-9])?(?:\\.[a-z0-9](?:[a-z0-9-]{0,61}[a-z0-9])?)+$")
        private val PURE_3P_OPTS = hashSetOf("third-party", "3p")
        private val PURE_GLOBAL_OPTS = hashSetOf("all", "document", "popup")
    }
}
