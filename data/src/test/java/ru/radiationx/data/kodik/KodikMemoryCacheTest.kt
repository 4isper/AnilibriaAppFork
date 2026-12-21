package ru.radiationx.data.kodik

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class KodikMemoryCacheTest {

    private var now = 0L
    private val cache = KodikMemoryCache<String, String>(
        ttlMs = 1_000L,
        maxEntries = 2,
        clock = { now },
    )

    @Test
    fun `returns cached value within ttl and expires after`() {
        cache.put("a", "value-a")
        assertEquals("value-a", cache.get("a"))

        now = 999L
        assertEquals("value-a", cache.get("a"))

        now = 1_000L
        assertNull(cache.get("a"))
        assertEquals(0, cache.size())
    }

    @Test
    fun `tracks hits misses and entries`() {
        assertNull(cache.get("missing"))
        cache.put("a", "1")
        assertEquals("1", cache.get("a"))
        assertEquals("1", cache.get("a"))
        assertNull(cache.get("b"))

        val stats = cache.stats()
        assertEquals(1, stats.entries)
        assertEquals(2L, stats.hits)
        assertEquals(2L, stats.misses)
    }

    @Test
    fun `evicts oldest entry on overflow and expired entries first`() {
        cache.put("first", "1")
        now = 100L
        cache.put("second", "2")
        now = 200L
        cache.put("third", "3") // вытесняет первую запись

        assertNull(cache.get("first"))
        assertEquals("2", cache.get("second"))
        assertEquals("3", cache.get("third"))

        // протухшие записи вытесняются раньше свежих
        val fresh = KodikMemoryCache<String, String>(ttlMs = 1_000L, maxEntries = 2, clock = { now })
        fresh.put("old", "o")
        now = 2_000L
        fresh.put("a", "a")
        fresh.put("b", "b")
        assertEquals("a", fresh.get("a"))
        assertEquals("b", fresh.get("b"))
    }

    @Test
    fun `clear removes entries but keeps counters for diagnostics`() {
        cache.put("a", "1")
        cache.get("a")
        cache.clear()
        assertEquals(0, cache.size())
        assertNull(cache.get("a"))

        val stats = cache.stats()
        assertEquals(0, stats.entries)
        assertEquals(1L, stats.hits)
        assertEquals(1L, stats.misses)
    }

    @Test
    fun `overwriting existing key does not evict others`() {
        cache.put("a", "1")
        cache.put("b", "2")
        cache.put("a", "1-updated")
        assertEquals("1-updated", cache.get("a"))
        assertEquals("2", cache.get("b"))
    }
}
