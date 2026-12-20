package com.danymaxapps.navegadorbro.data

import android.content.Context
import android.net.Uri
import android.text.Html
import org.json.JSONObject

data class BookmarkImportResult(val added: Int, val skippedDuplicates: Int)

/**
 * Universal bookmark importer/exporter supporting:
 * - Netscape Bookmark HTML (exported by Soul Browser, Google Chrome, Firefox, Edge, Brave, Opera)
 * - Google Chrome JSON ("Bookmarks" file with roots.bookmark_bar / other / synced)
 */
object BookmarkImporter {
    private val HTML_LINK_REGEX = Regex(
        """<a\b[^>]*href\s*=\s*(["'])(.*?)\1[^>]*>(.*?)</a>""",
        setOf(RegexOption.IGNORE_CASE, RegexOption.DOT_MATCHES_ALL),
    )
    private val TAG_STRIP_REGEX = Regex("<[^>]+>")

    fun importFromUri(context: Context, uri: Uri, repo: BookmarksRepository): BookmarkImportResult? {
        val raw = try {
            context.contentResolver.openInputStream(uri)?.bufferedReader(Charsets.UTF_8)?.use { it.readText() }
        } catch (_: Exception) {
            null
        } ?: return null

        val trimmed = raw.removePrefix("\uFEFF").trim()
        if (trimmed.isEmpty()) return null

        val extracted = when {
            trimmed.startsWith("{") -> parseChromeJson(trimmed)
            else -> parseNetscapeHtml(trimmed)
        }
        if (extracted.isEmpty()) return BookmarkImportResult(0, 0)
        val (added, skipped) = repo.addBatch(extracted)
        return BookmarkImportResult(added, skipped)
    }

    fun exportToHtmlUri(context: Context, uri: Uri, bookmarks: List<BroBookmark>): Boolean = try {
        val sb = StringBuilder()
        sb.appendLine("<!DOCTYPE NETSCAPE-Bookmark-file-1>")
        sb.appendLine("<META HTTP-EQUIV=\"Content-Type\" CONTENT=\"text/html; charset=UTF-8\">")
        sb.appendLine("<TITLE>Marcadores - Navegador Bro</TITLE>")
        sb.appendLine("<H1>Marcadores de Navegador Bro</H1>")
        sb.appendLine("<DL><p>")
        bookmarks.forEach { bm ->
            val safeUrl = escapeHtml(bm.url)
            val safeTitle = escapeHtml(bm.title)
            sb.appendLine("    <DT><A HREF=\"$safeUrl\">$safeTitle</A>")
        }
        sb.appendLine("</DL><p>")
        context.contentResolver.openOutputStream(uri, "wt")?.use { out ->
            out.write(sb.toString().toByteArray(Charsets.UTF_8))
        } != null
    } catch (_: Exception) {
        false
    }

    private fun parseNetscapeHtml(html: String): List<Pair<String, String>> {
        val out = ArrayList<Pair<String, String>>()
        HTML_LINK_REGEX.findAll(html).forEach { match ->
            val href = decodeHtml(match.groupValues[2].trim())
            if (!href.startsWith("http://", ignoreCase = true) && !href.startsWith("https://", ignoreCase = true)) {
                return@forEach
            }
            val rawTitle = TAG_STRIP_REGEX.replace(match.groupValues[3], "").trim()
            val title = decodeHtml(rawTitle).replace(Regex("\\s+"), " ").trim()
            out.add(title to href)
        }
        return out
    }

    private fun parseChromeJson(jsonText: String): List<Pair<String, String>> {
        val out = ArrayList<Pair<String, String>>()
        try {
            val root = JSONObject(jsonText)
            val roots = root.optJSONObject("roots") ?: return out
            val keys = roots.keys()
            while (keys.hasNext()) {
                val node = roots.optJSONObject(keys.next())
                if (node != null) collectChromeNode(node, out)
            }
        } catch (_: Exception) {}
        return out
    }

    private fun collectChromeNode(node: JSONObject, out: MutableList<Pair<String, String>>) {
        val type = node.optString("type")
        if (type == "url") {
            val url = node.optString("url").trim()
            if (url.startsWith("http://", ignoreCase = true) || url.startsWith("https://", ignoreCase = true)) {
                out.add(node.optString("name").trim() to url)
            }
            return
        }
        val children = node.optJSONArray("children") ?: return
        for (i in 0 until children.length()) {
            val child = children.optJSONObject(i)
            if (child != null) collectChromeNode(child, out)
        }
    }

    private fun decodeHtml(text: String): String = try {
        Html.fromHtml(text, Html.FROM_HTML_MODE_LEGACY).toString()
    } catch (_: Exception) {
        text
    }

    private fun escapeHtml(text: String): String = text
        .replace("&", "&amp;")
        .replace("<", "&lt;")
        .replace(">", "&gt;")
        .replace("\"", "&quot;")
}
