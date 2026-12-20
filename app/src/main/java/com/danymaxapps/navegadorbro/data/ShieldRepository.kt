package com.danymaxapps.navegadorbro.data

import android.content.Context
import android.net.Uri
import android.util.Log
import com.danymaxapps.navegadorbro.browser.AdBlocker
import com.danymaxapps.navegadorbro.browser.HttpsOnlyGuard
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient
import okhttp3.Request
import org.json.JSONObject
import java.io.File
import java.util.concurrent.TimeUnit

/**
 * Manages updatable ABP / hosts filter lists, per-site whitelist, and Anti-Redirect state.
 * Stores downloaded lists in filesDir/filters/ and compiles them into AdBlocker's fast HashSet.
 * All UI toggles update memory in O(1) on the calling thread and offload disk I/O and filter rebuilds to Dispatchers.IO.
 */
class ShieldRepository(context: Context) {
    private val ioLock = Any()
    private val ioScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private val configFile = File(context.filesDir, "bro_shield.json")
    private val filtersDir = File(context.filesDir, "filters").apply { mkdirs() }
    private val http = OkHttpClient.Builder()
        .connectTimeout(15, TimeUnit.SECONDS)
        .readTimeout(25, TimeUnit.SECONDS)
        .build()

    @Volatile
    var needsMigrationRefresh: Boolean = false
        private set

    private val _config = MutableStateFlow(loadConfig())
    val config: StateFlow<ShieldConfig> = _config.asStateFlow()

    init {
        applyRuntimeFlags(_config.value)
        ioScope.launch {
            if (migrateOrRebuildLocked()) updateAllEnabled()
        }
    }

    fun reload() {
        val loaded = loadConfig()
        _config.value = loaded
        applyRuntimeFlags(loaded)
        ioScope.launch {
            if (migrateOrRebuildLocked()) updateAllEnabled()
        }
    }

    fun setStandardMode(enabled: Boolean) {
        val next = updateState { it.copy(standardMode = enabled) }
        applyRuntimeFlags(next)
        persistAsync()
    }

    fun setAdBlockEnabled(enabled: Boolean) {
        val next = updateState { it.copy(adBlockEnabled = enabled) }
        applyRuntimeFlags(next)
        persistAsync()
    }

    fun setAntiRedirectEnabled(enabled: Boolean) {
        val next = updateState { it.copy(antiRedirectEnabled = enabled) }
        applyRuntimeFlags(next)
        persistAsync()
    }

    fun setHttpsOnlyEnabled(enabled: Boolean) {
        val next = updateState { it.copy(httpsOnlyEnabled = enabled) }
        applyRuntimeFlags(next)
        persistAsync()
    }

    /**
     * Toggles a filter list immediately in UI state and rebuilds the filter sets on Dispatchers.IO.
     * Returns true if the list was just enabled and has never been downloaded yet (lastUpdatedMs == 0L).
     */
    fun toggleList(id: String): Boolean {
        var needsDownload = false
        updateState { cur ->
            val nextLists = cur.lists.map { src ->
                if (src.id == id) {
                    val nowEnabled = !src.enabled
                    if (nowEnabled && src.lastUpdatedMs == 0L) needsDownload = true
                    src.copy(enabled = nowEnabled)
                } else src
            }
            cur.copy(lists = nextLists)
        }
        rebuildAndPersistAsync()
        return needsDownload
    }

    fun addCustomList(name: String, url: String): String {
        val raw = url.trim()
        if (raw.isEmpty()) return ""
        val cleanUrl = if (raw.contains("://")) raw else "https://$raw"
        val parsed = runCatching { Uri.parse(cleanUrl) }.getOrNull() ?: return ""
        val scheme = parsed.scheme?.lowercase().orEmpty()
        if ((scheme != "http" && scheme != "https") || parsed.host.isNullOrBlank()) return ""
        if (_config.value.lists.any { it.url.equals(cleanUrl, ignoreCase = true) }) return ""

        val id = "custom_${System.currentTimeMillis()}"
        val cleanName = name.trim().ifBlank { cleanUrl.substringAfterLast('/').ifBlank { "Filtro personalizado" } }
        val item = FilterListSource(id = id, name = cleanName, url = cleanUrl, enabled = true, custom = true)
        updateState { it.copy(lists = it.lists + item) }
        persistAsync()
        return id
    }

    fun removeCustomList(id: String) {
        updateState { cur -> cur.copy(lists = cur.lists.filterNot { it.id == id && it.custom }) }
        ioScope.launch {
            runCatching { File(filtersDir, "$id.txt").delete() }
            rebuildAndPersistBlocking()
        }
    }

    fun addWhitelist(domain: String) {
        val clean = domain.trim().lowercase().removePrefix("https://").removePrefix("http://")
            .substringBefore('/').removePrefix("www.")
        if (clean.isEmpty()) return
        val next = updateState { it.copy(whitelist = it.whitelist + clean) }
        AdBlocker.setWhitelist(next.whitelist)
        persistAsync()
    }

    fun removeWhitelist(domain: String) {
        val next = updateState { it.copy(whitelist = it.whitelist - domain) }
        AdBlocker.setWhitelist(next.whitelist)
        persistAsync()
    }

    suspend fun updateAllEnabled(): Int = withContext(Dispatchers.IO) {
        val snapshot = _config.value.lists.filter { it.enabled }
        val updatedById = coroutineScope {
            snapshot.map { src ->
                async(Dispatchers.IO) { src.id to downloadAndParse(src) }
            }.awaitAll()
                .mapNotNull { (id, dl) -> if (dl != null) id to dl else null }
                .toMap()
        }
        if (updatedById.isNotEmpty()) {
            updateState { cur ->
                val merged = cur.lists.map { item ->
                    val dl = updatedById[item.id]
                    if (dl != null) item.copy(lastUpdatedMs = dl.lastUpdatedMs, sizeBytes = dl.sizeBytes, ruleCount = dl.ruleCount)
                    else item
                }
                cur.copy(lists = merged)
            }
            rebuildAndPersistBlocking()
        }
        needsMigrationRefresh = false
        updatedById.size
    }

    suspend fun updateSingle(id: String): Boolean = withContext(Dispatchers.IO) {
        val src = _config.value.lists.firstOrNull { it.id == id } ?: return@withContext false
        val downloaded = downloadAndParse(src) ?: return@withContext false
        updateState { cur ->
            val merged = cur.lists.map { item ->
                if (item.id == id) item.copy(lastUpdatedMs = downloaded.lastUpdatedMs, sizeBytes = downloaded.sizeBytes, ruleCount = downloaded.ruleCount)
                else item
            }
            cur.copy(lists = merged)
        }
        rebuildAndPersistBlocking()
        true
    }

    private fun downloadAndParse(src: FilterListSource): FilterListSource? {
        return try {
            val req = Request.Builder().url(src.url).header("User-Agent", "NavegadorBro/2.2").build()
            val body = http.newCall(req).execute().use { resp ->
                if (!resp.isSuccessful) {
                    Log.w(TAG, "Filter list ${src.id} HTTP ${resp.code}")
                    return null
                }
                resp.body?.string().orEmpty()
            }
            if (body.length < 20) return null
            val (globalHosts, thirdPartyHosts) = parseFilterList(body)
            val file = File(filtersDir, "${src.id}.txt")
            val tmp = File(filtersDir, "${src.id}.tmp")
            tmp.bufferedWriter().use { w ->
                globalHosts.forEach { w.append(it).append('\n') }
                thirdPartyHosts.forEach { w.append("3p:").append(it).append('\n') }
            }
            if (!tmp.renameTo(file)) {
                tmp.copyTo(file, overwrite = true)
                tmp.delete()
            }
            src.copy(
                lastUpdatedMs = System.currentTimeMillis(),
                sizeBytes = body.toByteArray().size.toLong(),
                ruleCount = globalHosts.size + thirdPartyHosts.size,
            )
        } catch (e: Exception) {
            Log.w(TAG, "Failed to update filter list ${src.id}: ${e.message}")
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

    private fun migrateOrRebuildLocked(): Boolean = synchronized(ioLock) {
        val cfg = _config.value
        if (cfg.filterFormatVersion < ShieldConfig.CURRENT_FILTER_FORMAT_VERSION) {
            val hadCached = filtersDir.listFiles()?.any { it.extension == "txt" } == true
            filtersDir.listFiles()?.forEach { if (it.extension == "txt") it.delete() }
            val migrated = updateState { cur ->
                cur.copy(
                    lists = cur.lists.map { it.copy(lastUpdatedMs = 0L, sizeBytes = 0L, ruleCount = 0) },
                    filterFormatVersion = ShieldConfig.CURRENT_FILTER_FORMAT_VERSION,
                )
            }
            val total = rebuildFilterSets(migrated)
            val finalCfg = updateState { it.copy(totalActiveRules = total) }
            persistConfigLocked(finalCfg)
            needsMigrationRefresh = hadCached
            return@synchronized hadCached
        }
        var missingCache = false
        val syncedLists = cfg.lists.map { src ->
            if (src.ruleCount > 0 && !File(filtersDir, "${src.id}.txt").exists()) {
                if (src.enabled) missingCache = true
                src.copy(lastUpdatedMs = 0L, sizeBytes = 0L, ruleCount = 0)
            } else src
        }
        val effective = if (missingCache) updateState { it.copy(lists = syncedLists) } else cfg
        val total = rebuildFilterSets(effective)
        val finalCfg = updateState { it.copy(totalActiveRules = total) }
        if (missingCache) {
            persistConfigLocked(finalCfg)
            needsMigrationRefresh = true
        }
        missingCache
    }

    private fun updateState(transform: (ShieldConfig) -> ShieldConfig): ShieldConfig {
        var result: ShieldConfig = _config.value
        _config.update { cur ->
            transform(cur).also { result = it }
        }
        return result
    }

    private fun applyRuntimeFlags(cfg: ShieldConfig) {
        val shieldActive = !cfg.standardMode
        HttpsOnlyGuard.enabled = shieldActive && cfg.httpsOnlyEnabled
        AdBlocker.setFlags(
            enabled = shieldActive && cfg.adBlockEnabled,
            antiRedirect = shieldActive && cfg.antiRedirectEnabled,
        )
        AdBlocker.setWhitelist(cfg.whitelist)
        com.danymaxapps.navegadorbro.browser.TrackingCleaner.enabled = shieldActive
    }

    private fun persistAsync() {
        ioScope.launch {
            synchronized(ioLock) {
                persistConfigLocked(_config.value)
            }
        }
    }

    private fun rebuildAndPersistAsync() {
        ioScope.launch { rebuildAndPersistBlocking() }
    }

    private fun rebuildAndPersistBlocking() = synchronized(ioLock) {
        val total = rebuildFilterSets(_config.value)
        val finalCfg = updateState { it.copy(totalActiveRules = total) }
        persistConfigLocked(finalCfg)
    }

    private fun persistConfigLocked(cfg: ShieldConfig) {
        try {
            val json = cfg.toJson().toString()
            val tmp = File(configFile.parentFile, "bro_shield.tmp")
            tmp.writeText(json)
            if (!tmp.renameTo(configFile)) configFile.writeText(json)
        } catch (e: Exception) {
            Log.w(TAG, "Failed to persist shield config: ${e.message}")
        }
    }

    private fun rebuildFilterSets(cfg: ShieldConfig): Int {
        val combined = HashSet<String>(8192)
        val thirdParty = HashSet<String>(2048)
        cfg.lists.filter { it.enabled }.forEach { src ->
            val f = File(filtersDir, "${src.id}.txt")
            if (f.exists()) {
                try {
                    f.bufferedReader().useLines { seq ->
                        seq.forEach { line ->
                            if (line.startsWith("3p:")) {
                                val h = line.substring(3)
                                if (h.isNotEmpty()) thirdParty.add(h)
                            } else if (line.isNotEmpty()) {
                                combined.add(line)
                            }
                        }
                    }
                } catch (e: Exception) {
                    Log.w(TAG, "Failed reading filter cache ${src.id}: ${e.message}")
                }
            }
        }
        AdBlocker.setFilterSets(extraHosts = combined, thirdPartyHosts = thirdParty)
        return AdBlocker.activeRuleCount()
    }

    private fun loadConfig(): ShieldConfig = try {
        if (configFile.exists()) ShieldConfig.fromJson(JSONObject(configFile.readText())) else ShieldConfig()
    } catch (e: Exception) {
        Log.w(TAG, "Failed to load shield config, using defaults: ${e.message}")
        ShieldConfig()
    }

    companion object {
        private const val TAG = "ShieldRepo"
        private val HOST_REGEX = Regex("^[a-z0-9](?:[a-z0-9-]{0,61}[a-z0-9])?(?:\\.[a-z0-9](?:[a-z0-9-]{0,61}[a-z0-9])?)+$")
        private val PURE_3P_OPTS = hashSetOf("third-party", "3p")
        private val PURE_GLOBAL_OPTS = hashSetOf("all", "document", "popup")
    }
}
