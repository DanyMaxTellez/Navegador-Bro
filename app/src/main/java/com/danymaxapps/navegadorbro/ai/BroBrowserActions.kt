package com.danymaxapps.navegadorbro.ai

import com.danymaxapps.navegadorbro.data.BroBookmark

data class PendingBroAction(
    val id: String = "act_${System.nanoTime()}",
    val title: String,
    val detail: String,
    val execute: () -> String,
)

data class BroActionOutcome(
    val directReply: String? = null,
    val pendingAction: PendingBroAction? = null,
)

/**
 * Full browser control engine for Bro AI (works identically with Gemini Nano offline & Gemini Cloud).
 * Supports instant local queries, automatic website categorization (creating new categories dynamically),
 * bookmark/dock CRUD, tab/shield control, and safe confirmation for destructive actions.
 */
object BroBrowserActions {
    private val ACTION_TAG_REGEX = Regex("""\[ACTION:([^\]]+)\]""")

    const val PROTOCOL_INSTRUCTIONS = """
Tienes CONTROL REAL sobre Navegador Bro. Nunca digas que no tienes acceso a los marcadores ni des guías genéricas de PC.
Si el usuario pide ejecutar una acción, incluye al final la etiqueta exacta correspondiente:
- [ACTION:ADD_BOOKMARK|Título|https://url|Categoría]
- [ACTION:DELETE_BOOKMARK|Nombre]
- [ACTION:SET_CATEGORY|Nombre|Categoría]
- [ACTION:ORGANIZE_BOOKMARKS]
- [ACTION:PIN_DOCK|Nombre] / [ACTION:UNPIN_DOCK|Nombre]
- [ACTION:OPEN_URL|Nombre o URL] / [ACTION:OPEN_INCOGNITO|URL] (SOLO si el usuario pide explícitamente abrir o entrar a una web; NUNCA para noticias o resúmenes)
- [ACTION:TOGGLE_ADBLOCK|on/off] / [ACTION:TOGGLE_HTTPS|on/off] / [ACTION:TOGGLE_ANTIREDIRECT|on/off]
- [ACTION:WHITELIST|dominio.com]
- [ACTION:CLOSE_ALL_TABS] / [ACTION:CLEAR_HISTORY] / [ACTION:BURN_SESSION]
"""

    private val MD_LINK_REGEX = Regex("""\[([^\]]+)\]\((https?://[^\s)]+)\)""")
    private val BARE_URL_REGEX = Regex("""https?://[^\s)\]>]+""")

    private fun userExplicitlyAskedToOpen(userPrompt: String): Boolean {
        val low = userPrompt.lowercase()
        return listOf(
            "abre ", "abrir ", "ábreme", "abreme", "ábrelo", "abrelo", "ábrela", "abrela",
            "ábrelos", "abrelos", "ábrelas", "abrelas", "aber ", "ir a ", "entra a ",
            "navega a ", "carga ", "llévame", "llevame", "visita ", "open ", "en pestaña",
        ).any { low.contains(it) }
    }

    fun extractUrlsFromText(text: String): List<String> {
        val found = LinkedHashSet<String>()
        for (m in MD_LINK_REGEX.findAll(text)) {
            val u = m.groupValues[2].trim()
            if (isSafeWebUrl(u)) found.add(u)
        }
        for (m in BARE_URL_REGEX.findAll(text)) {
            val u = m.value.trimEnd('.', ',', ';', ':', '!', '?', ')')
            if (isSafeWebUrl(u)) found.add(u)
        }
        return found.take(8)
    }

    /**
     * Handles commands like "ábrelos en pestañas separadas", "abre los links en pestañas",
     * "open them in separate tabs" directly from the URLs in recent assistant replies.
     */
    fun tryHandleOpenPreviousLinks(
        prompt: String,
        history: List<BroAiMessage>,
        bridge: BroBrowserBridge,
    ): BroActionOutcome? {
        val low = prompt.trim().lowercase()
        val wantsOpen = listOf(
            "ábrelos", "abrelos", "ábrelas", "abrelas", "ábrelo", "abrelo", "ábrela", "abrela",
            "abre ", "abrir ", "aber ", "open ",
        ).any { low.contains(it) }
        val refersToLinksOrTabs = listOf(
            "ábrelos", "abrelos", "ábrelas", "abrelas", "link", "enlace", "pestaña", "pestana",
            "tab", "resultado", "todos", "esos", "estos", "them", "separad", "diferente", "comparar", "compara",
        ).any { low.contains(it) }
        if (!wantsOpen || !refersToLinksOrTabs) return null

        val incognito = low.contains("incógnito") || low.contains("incognito")
        // Collect URLs from the most recent assistant message that actually has links/sources
        val urls = LinkedHashSet<String>()
        for (msg in history.asReversed()) {
            if (msg.isUser) continue
            extractUrlsFromText(msg.text).forEach { urls.add(it) }
            msg.sources.forEach { src -> if (isSafeWebUrl(src.url)) urls.add(src.url) }
            if (urls.isNotEmpty()) break
        }
        if (urls.isEmpty()) return null

        val toOpen = urls.take(8)
        val count = bridge.onOpenUrlsInTabs(toOpen, incognito)
        if (count <= 0) return null
        val list = toOpen.take(count).joinToString("\n") { u ->
            val host = try { android.net.Uri.parse(u).host.orEmpty().removePrefix("www.") } catch (_: Exception) { u }
            "• [$host]($u)"
        }
        return BroActionOutcome(
            directReply = "Listo, abrí **$count pestañas separadas**:\n\n$list",
        )
    }

    fun tryHandleDirectCommand(prompt: String, bridge: BroBrowserBridge): BroActionOutcome? {
        val low = prompt.trim().lowercase()
        val all = bridge.bookmarksRepo.items.value.filterNot { it.url == BroBookmark.BRO_AI_URL }

        // 1. Count bookmarks
        if ((low.contains("cuanto") || low.contains("cuánto") || low.contains("cantidad") || low.contains("total")) &&
            (low.contains("marcador") || low.contains("sitio") || low.contains("web") || low.contains("favorito"))
        ) {
            val byCat = all.groupBy { it.category }.entries.sortedByDescending { it.value.size }
                .joinToString("\n") { "• ${it.key}: ${it.value.size}" }
            return BroActionOutcome(directReply = "Tienes **${all.size} marcadores** guardados en Navegador Bro:\n\n$byCat")
        }

        // 2. Analyze & auto-categorize all websites (creating new categories automatically)
        if ((low.contains("organiza") || low.contains("analiza") || low.contains("categor") || low.contains("ordena")) &&
            (low.contains("marcador") || low.contains("sitio") || low.contains("web") || low.contains("todos"))
        ) {
            return BroActionOutcome(directReply = autoCategorizeAll(bridge))
        }

        // 3. Dock status
        if (low.contains("dock") && (low.contains("qué") || low.contains("que ") || low.contains("cual") || low.contains("cuál") || low.contains("tengo"))) {
            val dock = bridge.bookmarksRepo.items.value.filter { it.pinned }
            val list = dock.mapIndexed { i, b -> "${i + 1}. ${b.title}" }.joinToString("\n")
            return BroActionOutcome(directReply = "Tienes **${dock.size}/5 accesos fijados en el Dock**:\n\n$list")
        }

        // 4. Open tabs count
        if ((low.contains("cuanta") || low.contains("cuánta") || low.contains("cuanto") || low.contains("cuánto")) && low.contains("pestaña")) {
            val total = bridge.controller.tabs.size
            val incog = bridge.controller.tabs.count { it.isIncognito }
            return BroActionOutcome(directReply = "Tienes **$total pestañas abiertas** ($incog en modo incógnito).")
        }

        // 5. Open incognito tab
        if ((low.contains("abre") || low.contains("nueva")) && (low.contains("incógnito") || low.contains("incognito"))) {
            bridge.onOpenUrlInBrowser("https://www.google.com", true)
            return BroActionOutcome(directReply = "Listo, abrí una nueva pestaña incógnito aislada.")
        }

        // 6. Destructive actions with confirmation
        if ((low.contains("borra") || low.contains("limpia") || low.contains("elimina")) && low.contains("historial")) {
            return BroActionOutcome(
                directReply = "¿Confirmas que quieres borrar todo el historial de navegación?",
                pendingAction = PendingBroAction(
                    title = "Borrar historial",
                    detail = "Se eliminarán ${bridge.historyRepo.entries.value.size} entradas del historial.",
                    execute = { bridge.historyRepo.clearAll(); "Historial borrado por completo." },
                ),
            )
        }
        if (low.contains("quema") && low.contains("sesi")) {
            return BroActionOutcome(
                directReply = "¿Confirmas que quieres quemar la sesión actual?",
                pendingAction = PendingBroAction(
                    title = "Quemar sesión",
                    detail = "Cerrará todas las pestañas y borrará cookies, caché e historial.",
                    execute = { bridge.onBurnSession(); "Sesión quemada sin rastros." },
                ),
            )
        }
        if (low.contains("cierra") && low.contains("todas") && low.contains("pestaña")) {
            return BroActionOutcome(
                directReply = "¿Confirmas cerrar las ${bridge.controller.tabs.size} pestañas abiertas?",
                pendingAction = PendingBroAction(
                    title = "Cerrar todas las pestañas",
                    detail = "Se cerrarán ${bridge.controller.tabs.size} pestañas.",
                    execute = { bridge.controller.closeAllTabs(); "Todas las pestañas fueron cerradas." },
                ),
            )
        }
        return null
    }

    private fun isSafeWebUrl(url: String): Boolean {
        val u = url.trim().lowercase()
        if (u.startsWith("http://") || u.startsWith("https://")) return true
        // Allow bare domain/host without scheme (will be normalized to https://), but reject javascript:, file:, content:, intent:, data:
        return !u.contains("://") && !u.startsWith("javascript:") && !u.startsWith("file:") &&
            !u.startsWith("content:") && !u.startsWith("data:") && !u.startsWith("intent:")
    }

    fun processAiReply(
        rawReply: String,
        userPrompt: String,
        bridge: BroBrowserBridge,
        allowAutoActions: Boolean = true,
    ): Pair<String, PendingBroAction?> {
        val matches = ACTION_TAG_REGEX.findAll(rawReply).toList()
        if (matches.isEmpty()) return rawReply to null
        var cleaned = ACTION_TAG_REGEX.replace(rawReply, "").trim()
        val notes = ArrayList<String>()
        var pending: PendingBroAction? = null
        val urlsToOpen = ArrayList<String>()
        val incognitoUrlsToOpen = ArrayList<String>()

        for (m in matches) {
            val parts = m.groupValues[1].split("|").map { it.trim() }
            val cmd = parts.firstOrNull().orEmpty().uppercase()
            if (!allowAutoActions && cmd != "OPEN_URL" && cmd != "OPEN_INCOGNITO") continue
            when (cmd) {
                "ADD_BOOKMARK" -> {
                    val title = parts.getOrNull(1).orEmpty()
                    val url = parts.getOrNull(2).orEmpty()
                    val cat = parts.getOrNull(3).orEmpty().ifBlank { classifySite(title, url) }
                    if (url.isNotBlank() && isSafeWebUrl(url)) {
                        bridge.bookmarksRepo.add(title.ifBlank { url }, url, cat)
                        notes.add("Marcador \"$title\" creado en $cat.")
                    }
                }
                "DELETE_BOOKMARK" -> {
                    val q = parts.getOrNull(1).orEmpty()
                    val bm = bridge.findBookmark(q)
                    if (bm != null && bm.url != BroBookmark.BRO_AI_URL) {
                        pending = PendingBroAction(
                            title = "Eliminar marcador",
                            detail = "${bm.title} (${bm.host})",
                            execute = { bridge.bookmarksRepo.remove(bm.id); "Marcador \"${bm.title}\" eliminado." },
                        )
                    } else notes.add("No encontré el marcador \"$q\".")
                }
                "SET_CATEGORY" -> {
                    val q = parts.getOrNull(1).orEmpty()
                    val cat = parts.getOrNull(2).orEmpty()
                    val bm = bridge.findBookmark(q)
                    if (bm != null && cat.isNotBlank()) {
                        bridge.bookmarksRepo.update(bm.copy(category = cat))
                        notes.add("\"${bm.title}\" movido a categoría $cat.")
                    }
                }
                "ORGANIZE_BOOKMARKS" -> notes.add(autoCategorizeAll(bridge))
                "PIN_DOCK" -> {
                    val bm = bridge.findBookmark(parts.getOrNull(1).orEmpty())
                    if (bm != null) {
                        val ok = bridge.bookmarksRepo.setPinned(bm.id, true)
                        notes.add(if (ok) "\"${bm.title}\" fijado en el Dock." else "El Dock ya tiene 5 accesos. Quita uno primero.")
                    }
                }
                "UNPIN_DOCK" -> {
                    val bm = bridge.findBookmark(parts.getOrNull(1).orEmpty())
                    if (bm != null) {
                        bridge.bookmarksRepo.setPinned(bm.id, false)
                        notes.add("\"${bm.title}\" quitado del Dock.")
                    }
                }
                "OPEN_URL", "OPEN_INCOGNITO" -> {
                    if (userExplicitlyAskedToOpen(userPrompt)) {
                        val target = parts.getOrNull(1).orEmpty()
                        val bm = bridge.findBookmark(target)
                        val url = bm?.url ?: target
                        if (url.isNotBlank() && url != BroBookmark.BRO_AI_URL && isSafeWebUrl(url)) {
                            if (cmd == "OPEN_INCOGNITO") incognitoUrlsToOpen.add(url) else urlsToOpen.add(url)
                        }
                    }
                }
                "TOGGLE_ADBLOCK" -> {
                    val on = parts.getOrNull(1)?.lowercase() != "off"
                    bridge.shieldRepo.setAdBlockEnabled(on)
                    notes.add("Bloqueador de anuncios ${if (on) "activado" else "desactivado"}.")
                }
                "TOGGLE_HTTPS" -> {
                    val on = parts.getOrNull(1)?.lowercase() != "off"
                    bridge.shieldRepo.setHttpsOnlyEnabled(on)
                    notes.add("Modo solo HTTPS ${if (on) "activado" else "desactivado"}.")
                }
                "TOGGLE_ANTIREDIRECT" -> {
                    val on = parts.getOrNull(1)?.lowercase() != "off"
                    bridge.shieldRepo.setAntiRedirectEnabled(on)
                    notes.add("Escudo anti-redirecciones ${if (on) "activado" else "desactivado"}.")
                }
                "WHITELIST" -> {
                    val dom = parts.getOrNull(1).orEmpty()
                    if (dom.isNotBlank()) {
                        bridge.shieldRepo.addWhitelist(dom)
                        notes.add("$dom añadido a la lista blanca.")
                    }
                }
                "CLOSE_ALL_TABS" -> pending = PendingBroAction(title = "Cerrar pestañas", detail = "Se cerrarán ${bridge.controller.tabs.size} pestañas.") {
                    bridge.controller.closeAllTabs(); "Todas las pestañas cerradas."
                }
                "CLEAR_HISTORY" -> pending = PendingBroAction(title = "Borrar historial", detail = "Se limpiará todo el historial.") {
                    bridge.historyRepo.clearAll(); "Historial borrado."
                }
                "BURN_SESSION" -> pending = PendingBroAction(title = "Quemar sesión", detail = "Cerrará pestañas y borrará cookies, caché e historial.") {
                    bridge.onBurnSession(); "Sesión quemada."
                }
            }
        }
        if (urlsToOpen.isNotEmpty()) {
            bridge.onOpenUrlsInTabs(urlsToOpen.distinct(), false)
        }
        if (incognitoUrlsToOpen.isNotEmpty()) {
            bridge.onOpenUrlsInTabs(incognitoUrlsToOpen.distinct(), true)
        }
        if (notes.isNotEmpty()) {
            cleaned = if (cleaned.isBlank()) notes.joinToString("\n") else "$cleaned\n\n${notes.joinToString("\n")}"
        }
        return cleaned to pending
    }

    fun autoCategorizeAll(bridge: BroBrowserBridge): String {
        val all = bridge.bookmarksRepo.items.value.filterNot { it.url == BroBookmark.BRO_AI_URL }
        val updates = HashMap<String, String>()
        val counts = LinkedHashMap<String, Int>()
        for (bm in all) {
            val cat = classifySite(bm.title, bm.url)
            updates[bm.id] = cat
            counts[cat] = (counts[cat] ?: 0) + 1
        }
        val changed = bridge.bookmarksRepo.updateCategoriesBatch(updates)
        val summary = counts.entries.sortedByDescending { it.value }.joinToString("\n") { "• ${it.key}: ${it.value}" }
        return "Analicé tus **${all.size} sitios web** ($changed actualizados) y organicé la barra de categorías:\n\n$summary\n\nYa puedes filtrar por estas categorías en el cajón de accesos web."
    }

    private fun classifySite(title: String, url: String): String {
        val t = "${title.lowercase()} ${url.lowercase()}"
        return when {
            anyOf(t, "cuevana", "pelis", "cine", "movie", "playhub", "cyberflix", "netflix", "primevideo", "disney", "hbo", "series", "anime", "verpelis", "repelis") -> "Películas"
            anyOf(t, "apk", "moddroid", "getmod", "modded", "apkmirror", "apkpure", "fdroid", "izzyondroid", "happymod", "liteapk") -> "APKs y Mods"
            anyOf(t, "torrent", "1337x", "piratebay", "nyaa", "magnet", "elitetorrent", "mejortorrent") -> "Torrents"
            anyOf(t, "youtube", "youtu.be", "twitch", "vimeo", "dailymotion", "tiktok", "kick.com") -> "Video"
            anyOf(t, "spotify", "soundcloud", "deezer", "music", "radio", "tidal", "apple.com/music") -> "Música"
            anyOf(t, "gemini", "chatgpt", "openai", "claude", "aistudio", "perplexity", "copilot", "midjourney", "huggingface", "deepseek", "grok") -> "IA"
            anyOf(t, "github", "gitlab", "stackoverflow", "developer.", "npmjs", "kotlin", "android.com", "codepen", "replit", "vercel", "firebase") -> "Dev"
            anyOf(t, "facebook", "instagram", "x.com", "twitter", "reddit", "telegram", "whatsapp", "discord", "linkedin", "threads", "pinterest") -> "Redes"
            anyOf(t, "amazon", "mercadolibre", "aliexpress", "ebay", "temu", "shein", "walmart", "bestbuy", "tienda", "shop", "store") -> "Compras"
            anyOf(t, "news", "noticias", "bbc", "cnn", "elpais", "infobae", "marca", "espn", "wikipedia", "diario", "periodico") -> "Noticias"
            anyOf(t, "pdf", "ilovepdf", "smallpdf", "canva", "docs.google", "drive.google", "notion", "office", "mega.nz", "mediafire") -> "Docs y Nube"
            anyOf(t, "windy", "weather", "clima", "tiempo", "accuweather", "maps.google", "waze") -> "Clima y Mapas"
            anyOf(t, "game", "juego", "steam", "epicgames", "itch.io", "roblox", "xbox", "playstation", "ign.com") -> "Juegos"
            else -> "Herramientas"
        }
    }

    private fun anyOf(text: String, vararg keys: String): Boolean = keys.any { text.contains(it) }
}
