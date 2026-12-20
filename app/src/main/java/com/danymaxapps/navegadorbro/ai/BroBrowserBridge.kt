package com.danymaxapps.navegadorbro.ai

import com.danymaxapps.navegadorbro.browser.BrowserController
import com.danymaxapps.navegadorbro.data.BookmarksRepository
import com.danymaxapps.navegadorbro.data.BroBookmark
import com.danymaxapps.navegadorbro.data.HistoryRepository
import com.danymaxapps.navegadorbro.data.ShieldRepository
import com.danymaxapps.navegadorbro.downloads.DownloadRepository
import com.danymaxapps.navegadorbro.downloads.DownloadStatus

/**
 * Live bridge giving Bro AI real-time read & control access to Navegador Bro
 * (bookmarks, categories, dock, tabs, Shield, history, and downloads).
 */
class BroBrowserBridge(
    val bookmarksRepo: BookmarksRepository,
    val controller: BrowserController,
    val historyRepo: HistoryRepository,
    val shieldRepo: ShieldRepository,
    val downloadsRepo: DownloadRepository,
    val onOpenUrlInBrowser: (url: String, incognito: Boolean) -> Unit,
    val onOpenUrlsInTabs: (urls: List<String>, incognito: Boolean) -> Int = { urls, incog ->
        urls.forEach { onOpenUrlInBrowser(it, incog) }
        urls.size
    },
    val onBurnSession: () -> Unit,
) {
    fun buildSnapshot(): String {
        val all = bookmarksRepo.items.value.filterNot { it.url == BroBookmark.BRO_AI_URL }
        val pinned = bookmarksRepo.items.value.filter { it.pinned }
        val byCat = all.groupBy { it.category }.entries.sortedByDescending { it.value.size }
            .joinToString(", ") { "${it.key} (${it.value.size})" }
        val sampleNames = all.take(45).joinToString(", ") { "${it.title} [${it.category}]" }
        val dockNames = pinned.joinToString(", ") { it.title }
        val shield = shieldRepo.config.value
        val tabsCount = controller.tabs.size
        val incogCount = controller.tabs.count { it.isIncognito }
        val activeUrl = controller.activeTab?.url.orEmpty()
        val histCount = historyRepo.entries.value.size
        val dlActive = downloadsRepo.items.value.count { it.status == DownloadStatus.DOWNLOADING || it.status == DownloadStatus.QUEUED }

        return buildString {
            appendLine("ESTADO REAL DEL NAVEGADOR BRO:")
            appendLine("- Marcadores guardados: ${all.size} (categorías: $byCat)")
            appendLine("- Dock fijado (${pinned.size}/5): $dockNames")
            appendLine("- Lista de marcadores: $sampleNames")
            appendLine("- Pestañas abiertas: $tabsCount ($incogCount incógnito)${if (activeUrl.isNotBlank()) " · Actual: $activeUrl" else ""}")
            appendLine("- Escudo Web: AdBlock=${if (shield.adBlockEnabled) "ON" else "OFF"}, Anti-redirecciones=${if (shield.antiRedirectEnabled) "ON" else "OFF"}, Solo HTTPS=${if (shield.httpsOnlyEnabled) "ON" else "OFF"}")
            appendLine("- Historial: $histCount entradas · Descargas activas: $dlActive")
        }
    }

    fun findBookmark(query: String): BroBookmark? {
        val q = query.trim().lowercase()
        if (q.isEmpty()) return null
        val list = bookmarksRepo.items.value
        return list.firstOrNull { it.title.equals(q, ignoreCase = true) }
            ?: list.firstOrNull { it.title.lowercase().contains(q) || it.host.lowercase().contains(q) }
    }
}
