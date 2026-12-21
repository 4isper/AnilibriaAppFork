package ru.radiationx.data.kodik

import ru.radiationx.data.entity.domain.kodik.KodikPage
import java.util.concurrent.ConcurrentHashMap

/**
 * Небольшой TTL-кэш страниц каталога/поиска Kodik: при повторном входе на вкладку
 * или возврате к тому же запросу не дёргает API повторно.
 */
class KodikCatalogCache(
    private val ttlMs: Long,
    private val maxEntries: Int = 40,
    private val clock: () -> Long = { System.currentTimeMillis() },
) {

    private data class Entry(val page: KodikPage, val storedAt: Long)

    private val entries = ConcurrentHashMap<Pair<String, String?>, Entry>()

    fun get(query: String, nextPage: String?): KodikPage? {
        val key = key(query, nextPage)
        val entry = entries[key] ?: return null
        val age = clock() - entry.storedAt
        if (age !in 0 until ttlMs) {
            entries.remove(key, entry)
            return null
        }
        return entry.page
    }

    fun put(query: String, nextPage: String?, page: KodikPage) {
        val key = key(query, nextPage)
        val now = clock()
        if (!entries.containsKey(key) && entries.size >= maxEntries) {
            // сначала убираем протухшие, затем самую старую запись
            entries.entries.removeAll { (_, value) -> (now - value.storedAt) !in 0 until ttlMs }
            if (entries.size >= maxEntries) {
                entries.minByOrNull { it.value.storedAt }?.let { entries.remove(it.key) }
            }
        }
        entries[key] = Entry(page, now)
    }

    fun clear() {
        entries.clear()
    }

    private fun key(query: String, nextPage: String?): Pair<String, String?> {
        return query.trim().lowercase() to nextPage?.trim()
    }
}
