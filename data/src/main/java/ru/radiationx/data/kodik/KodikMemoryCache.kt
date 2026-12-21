package ru.radiationx.data.kodik

import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.atomic.AtomicLong

/** Статистика in-memory кэша: число записей и попадания/промахи. */
data class CacheStats(
    val entries: Int = 0,
    val hits: Long = 0,
    val misses: Long = 0,
)

/** Сводная статистика in-memory кэшей Kodik. */
data class KodikCacheStats(
    val catalog: CacheStats = CacheStats(),
    val streams: CacheStats = CacheStats(),
    val translations: CacheStats = CacheStats(),
    val shikimori: CacheStats = CacheStats(),
)

/**
 * TTL-кэш в памяти с ограничением размера, вытеснением самых старых записей
 * и счётчиками hit/miss. Протухшие записи удаляются при обращении.
 */
class KodikMemoryCache<K : Any, V : Any>(
    private val ttlMs: Long,
    private val maxEntries: Int,
    private val clock: () -> Long = { System.currentTimeMillis() },
) {

    private data class Entry<V>(val value: V, val storedAt: Long)

    private val entries = ConcurrentHashMap<K, Entry<V>>()
    private val hits = AtomicLong(0)
    private val misses = AtomicLong(0)

    fun get(key: K): V? {
        val entry = entries[key]
        if (entry == null) {
            misses.incrementAndGet()
            return null
        }
        val age = clock() - entry.storedAt
        if (age !in 0 until ttlMs) {
            entries.remove(key, entry)
            misses.incrementAndGet()
            return null
        }
        hits.incrementAndGet()
        return entry.value
    }

    fun put(key: K, value: V) {
        val now = clock()
        if (!entries.containsKey(key) && entries.size >= maxEntries) {
            entries.entries.removeAll { (_, value) -> (now - value.storedAt) !in 0 until ttlMs }
            if (entries.size >= maxEntries) {
                entries.minByOrNull { it.value.storedAt }?.let { entries.remove(it.key) }
            }
        }
        entries[key] = Entry(value, now)
    }

    fun clear() {
        entries.clear()
    }

    fun size(): Int = entries.size

    fun stats(): CacheStats = CacheStats(
        entries = entries.size,
        hits = hits.get(),
        misses = misses.get(),
    )
}
