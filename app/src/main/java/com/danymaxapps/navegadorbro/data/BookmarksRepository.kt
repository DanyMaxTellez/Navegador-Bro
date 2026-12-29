package com.danymaxapps.navegadorbro.data

import android.content.Context
import android.net.Uri
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import org.json.JSONArray
import java.io.File

class BookmarksRepository(context: Context) {
    companion object {
        const val MAX_PINNED = 5
    }

    private val file = File(context.filesDir, "bro_bookmarks.json")
    private val prefs = context.getSharedPreferences("bro_bookmarks_backup", Context.MODE_PRIVATE)
    private val _items = MutableStateFlow(loadInitial())
    val items: StateFlow<List<BroBookmark>> = _items.asStateFlow()

    val pinned: List<BroBookmark>
        get() = _items.value.filter { it.pinned }.take(MAX_PINNED)

    fun reload() {
        _items.value = loadInitial()
    }

    private fun loadInitial(): List<BroBookmark> {
        val raw = try {
            when {
                file.exists() && file.length() > 2L -> file.readText()
                else -> prefs.getString("json", null)
            }
        } catch (_: Exception) {
            prefs.getString("json", null)
        }
        return try {
            if (!raw.isNullOrBlank()) {
                val arr = JSONArray(raw)
                val parsed = List(arr.length()) { i -> BroBookmark.fromJson(arr.getJSONObject(i)) }
                if (parsed.isNotEmpty()) return ensureBroAiPresent(parsed)
            }
            kDefaultBroBookmarks
        } catch (_: Exception) {
            kDefaultBroBookmarks
        }
    }

    private fun ensureBroAiPresent(list: List<BroBookmark>): List<BroBookmark> {
        if (list.any { it.url == BroBookmark.BRO_AI_URL }) return list
        val pinnedItems = list.filter { it.pinned }.toMutableList()
        val unpinnedItems = list.filterNot { it.pinned }.toMutableList()
        if (pinnedItems.size >= MAX_PINNED) {
            val demoted = pinnedItems.removeAt(pinnedItems.lastIndex).copy(pinned = false)
            unpinnedItems.add(0, demoted)
        }
        val broAi = BroBookmark("bro_ai", "Bro AI", BroBookmark.BRO_AI_URL, "IA", true, 0xFF818CF8)
        val insertIdx = pinnedItems.size.coerceAtMost(2)
        pinnedItems.add(insertIdx, broAi)
        return pinnedItems + unpinnedItems
    }

    fun add(title: String, url: String, category: String = "Herramientas", pin: Boolean = false) {
        val norm = normalizeUrl(url)
        val canPin = pin && _items.value.count { it.pinned } < MAX_PINNED
        val cleanTitle = title.trim().ifEmpty { Uri.parse(norm).host ?: norm }
        val bm = BroBookmark(
            id = "bm_${System.nanoTime()}",
            title = cleanTitle,
            url = norm,
            category = category,
            pinned = canPin,
        )
        updateAll(listOf(bm) + _items.value)
    }

    fun addBatch(entries: List<Pair<String, String>>, category: String = "Importados"): Pair<Int, Int> {
        val palette = longArrayOf(
            0xFF2563EB, 0xFF7C3AED, 0xFF0D9488, 0xFFDC2626,
            0xFFD97706, 0xFF4F46E5, 0xFF0284C7, 0xFF16A34A,
        )
        val existing = _items.value.mapTo(HashSet()) { normCompare(it.url) }
        val toAdd = ArrayList<BroBookmark>()
        var skipped = 0
        var seq = System.nanoTime()
        for ((rawTitle, rawUrl) in entries) {
            val norm = normalizeUrl(rawUrl)
            val key = normCompare(norm)
            if (!existing.add(key)) {
                skipped++
                continue
            }
            val host = try { Uri.parse(norm).host.orEmpty() } catch (_: Exception) { "" }
            val cleanTitle = rawTitle.trim().ifEmpty { host.ifEmpty { norm } }
            val color = palette[kotlin.math.abs(host.hashCode()) % palette.size]
            toAdd.add(
                BroBookmark(
                    id = "bm_${seq++}",
                    title = cleanTitle,
                    url = norm,
                    category = category,
                    pinned = false,
                    colorArgb = color,
                ),
            )
        }
        if (toAdd.isNotEmpty()) {
            updateAll(_items.value + toAdd)
        }
        return toAdd.size to skipped
    }

    fun update(updated: BroBookmark) {
        updateAll(_items.value.map { if (it.id == updated.id) updated else it })
    }

    fun remove(id: String) {
        updateAll(_items.value.filterNot { it.id == id })
    }

    fun togglePin(id: String): Boolean {
        val target = _items.value.firstOrNull { it.id == id } ?: return false
        if (!target.pinned && _items.value.count { it.pinned } >= MAX_PINNED) return false
        update(target.copy(pinned = !target.pinned))
        return true
    }

    fun setPinned(id: String, pinned: Boolean): Boolean {
        val target = _items.value.firstOrNull { it.id == id } ?: return false
        if (target.pinned == pinned) return true
        if (pinned && _items.value.count { it.pinned } >= MAX_PINNED) return false
        update(target.copy(pinned = pinned))
        return true
    }

    fun reorderPinned(fromIndex: Int, toIndex: Int) {
        val pinnedList = _items.value.filter { it.pinned }.toMutableList()
        if (fromIndex !in pinnedList.indices || toIndex !in pinnedList.indices || fromIndex == toIndex) return
        val unpinnedList = _items.value.filterNot { it.pinned }
        val moved = pinnedList.removeAt(fromIndex)
        pinnedList.add(toIndex, moved)
        updateAll(pinnedList + unpinnedList)
    }

    /**
     * Pins [id] into the dock at [slotIndex] (0..MAX_PINNED-1).
     * - If already pinned, moves it to [slotIndex].
     * - If not pinned and dock has free space, inserts at [slotIndex] (or appends if >= size).
     * - If not pinned and dock is full (5 items), replaces the item at [slotIndex] and unpins the replaced one.
     * Returns the replaced bookmark's title if a replacement occurred, or null otherwise.
     */
    fun pinAtSlot(id: String, slotIndex: Int): String? {
        val target = _items.value.firstOrNull { it.id == id } ?: return null
        val pinnedList = _items.value.filter { it.pinned }.take(MAX_PINNED).toMutableList()
        val unpinnedList = _items.value.filterNot { it.pinned }.toMutableList()
        val existingIdx = pinnedList.indexOfFirst { it.id == id }
        if (existingIdx >= 0) {
            val dest = slotIndex.coerceIn(0, pinnedList.lastIndex)
            if (existingIdx != dest) {
                val moved = pinnedList.removeAt(existingIdx)
                pinnedList.add(dest, moved)
                updateAll(pinnedList + unpinnedList)
            }
            return null
        }
        unpinnedList.removeAll { it.id == id }
        val pinnedTarget = target.copy(pinned = true)
        var replacedTitle: String? = null
        if (pinnedList.size >= MAX_PINNED) {
            val dest = slotIndex.coerceIn(0, pinnedList.lastIndex)
            val old = pinnedList[dest]
            replacedTitle = old.title
            pinnedList[dest] = pinnedTarget
            unpinnedList.add(0, old.copy(pinned = false))
        } else {
            val dest = slotIndex.coerceIn(0, pinnedList.size)
            pinnedList.add(dest, pinnedTarget)
        }
        updateAll(pinnedList + unpinnedList)
        return replacedTitle
    }

    /** Places [id] on the 4x4 Home grid (0..15). If [preferredSlot] is -1, uses the first free slot. */
    fun placeOnHome(id: String, preferredSlot: Int = -1): Boolean {
        val current = _items.value
        val target = current.firstOrNull { it.id == id } ?: return false
        val used = current.filter { it.id != id && it.homeSlot in 0 until 16 }.map { it.homeSlot }.toSet()
        val chosen = when {
            preferredSlot in 0 until 16 && preferredSlot !in used -> preferredSlot
            preferredSlot in 0 until 16 -> {
                // Target slot occupied: if there's another free slot, bump occupant there; else swap if target was on home
                val free = (0 until 16).firstOrNull { it !in used }
                if (free != null) {
                    val bumped = current.firstOrNull { it.homeSlot == preferredSlot }
                    val next = current.map { bm ->
                        when (bm.id) {
                            id -> bm.copy(homeSlot = preferredSlot)
                            bumped?.id -> bm.copy(homeSlot = free)
                            else -> bm
                        }
                    }
                    updateAll(next)
                    return true
                } else if (target.homeSlot in 0 until 16) {
                    moveOnHome(id, preferredSlot)
                    return true
                } else {
                    return false
                }
            }
            target.homeSlot in 0 until 16 -> return true
            else -> (0 until 16).firstOrNull { it !in used } ?: return false
        }
        update(target.copy(homeSlot = chosen))
        return true
    }

    /** Moves a bookmark on the 4x4 Home grid to [targetSlot] (0..15), swapping if occupied. */
    fun moveOnHome(id: String, targetSlot: Int) {
        if (targetSlot !in 0 until 16) return
        val current = _items.value
        val target = current.firstOrNull { it.id == id } ?: return
        val oldSlot = target.homeSlot
        if (oldSlot == targetSlot) return
        val occupant = current.firstOrNull { it.id != id && it.homeSlot == targetSlot }
        val next = current.map { bm ->
            when (bm.id) {
                id -> bm.copy(homeSlot = targetSlot)
                occupant?.id -> bm.copy(homeSlot = oldSlot)
                else -> bm
            }
        }
        updateAll(next)
    }

    /** Removes [id] from the 4x4 Home grid without deleting the bookmark from the drawer. */
    fun removeFromHome(id: String) {
        val target = _items.value.firstOrNull { it.id == id } ?: return
        if (target.homeSlot >= 0) {
            update(target.copy(homeSlot = -1))
        }
    }

    /** Moves a bookmark from the 4x4 Home grid directly into a Dock slot (0..MAX_PINNED-1). */
    fun moveHomeToDock(id: String, dockSlot: Int): String? {
        removeFromHome(id)
        return pinAtSlot(id, dockSlot)
    }

    /** Moves a bookmark from the Dock onto a 4x4 Home grid cell (0..15). */
    fun moveDockToHome(id: String, targetSlot: Int): Boolean {
        val placed = placeOnHome(id, targetSlot)
        if (placed) {
            setPinned(id, false)
        }
        return placed
    }

    fun updateCategoriesBatch(idToCategory: Map<String, String>): Int {
        if (idToCategory.isEmpty()) return 0
        var changed = 0
        val next = _items.value.map { bm ->
            val newCat = idToCategory[bm.id]
            if (newCat != null && newCat != bm.category) {
                changed++
                bm.copy(category = newCat)
            } else bm
        }
        if (changed > 0) updateAll(next)
        return changed
    }

    fun containsUrl(url: String): Boolean {
        val norm = normCompare(url)
        return _items.value.any { normCompare(it.url) == norm }
    }

    fun removeByUrl(url: String) {
        val norm = normCompare(url)
        updateAll(_items.value.filterNot { normCompare(it.url) == norm })
    }

    private fun updateAll(list: List<BroBookmark>) {
        _items.value = list
        try {
            val arr = JSONArray()
            list.forEach { arr.put(it.toJson()) }
            val json = arr.toString()
            prefs.edit().putString("json", json).apply()
            val tmp = File(file.parentFile, "bro_bookmarks.tmp")
            tmp.writeText(json)
            if (!tmp.renameTo(file)) file.writeText(json)
        } catch (_: Exception) {}
    }

    private fun normCompare(u: String): String = u.trim().lowercase().trimEnd('/')

    private fun normalizeUrl(raw: String): String {
        val t = raw.trim()
        if (t.isEmpty()) return "https://www.google.com"
        if (t == BroBookmark.BRO_AI_URL ||
            t.startsWith("http://", ignoreCase = true) ||
            t.startsWith("https://", ignoreCase = true)
        ) {
            return t
        }
        return if (t.contains("://")) "https://www.google.com" else "https://$t"
    }
}
