package ru.radiationx.data.kodik

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test
import ru.radiationx.data.entity.domain.kodik.KodikPage
import ru.radiationx.data.entity.domain.kodik.KodikRelease

class KodikCatalogCacheTest {

    private var now = 0L
    private val cache = KodikCatalogCache(ttlMs = 5_000L, maxEntries = 8, clock = { now })

    private fun release(id: String) = KodikRelease(
        id = id,
        type = "anime-serial",
        link = "//kodik.info/serial/$id",
        title = "Title $id",
        titleOrig = null,
        otherTitle = null,
        year = 2026,
        translation = null,
        quality = null,
        shikimoriId = null,
        kinopoiskId = null,
        imdbId = null,
        episodesCount = null,
        lastSeason = null,
        lastEpisode = null,
        poster = null,
        description = null,
        genres = emptyList(),
        rating = null,
        ageRating = null,
        kind = null,
        status = null,
        studios = emptyList(),
        seasons = emptyList(),
        episodes = emptyList(),
    )

    private fun page(id: String, next: String? = null) = KodikPage(
        items = listOf(release(id)),
        nextPage = next,
        total = 1,
    )

    private fun KodikPage.firstId(): String? = items.single().id

    @Test
    fun `returns cached page within ttl and expires after`() {
        cache.put("", null, page("1"))
        assertEquals("1", cache.get("", null)?.firstId())

        now = 4_999L
        assertEquals("1", cache.get("", null)?.firstId())

        now = 5_000L
        assertNull(cache.get("", null))
    }

    @Test
    fun `separates catalog pages and search queries including case and spaces`() {
        cache.put("", null, page("cat"))
        cache.put("Naruto", null, page("search-first"))
        cache.put("Naruto", "page-2", page("search-second"))

        assertEquals("cat", cache.get("", null)?.firstId())
        assertEquals("search-first", cache.get("  naruto ", null)?.firstId())
        assertEquals("search-second", cache.get("NARUTO", "page-2")?.firstId())
        assertNull(cache.get("Bleach", null))
    }

    @Test
    fun `evicts oldest entry when max entries reached`() {
        val small = KodikCatalogCache(ttlMs = 5_000L, maxEntries = 2, clock = { now })
        small.put("", null, page("first"))
        now = 100L
        small.put("q1", null, page("second"))
        now = 200L
        small.put("q2", null, page("third"))

        assertNull(small.get("", null))
        assertEquals("second", small.get("q1", null)?.firstId())
        assertEquals("third", small.get("q2", null)?.firstId())
    }

    @Test
    fun `expired entries are evicted before oldest on overflow`() {
        val small = KodikCatalogCache(ttlMs = 5_000L, maxEntries = 2, clock = { now })
        small.put("", null, page("expired"))
        now = 6_000L
        small.put("q1", null, page("a"))
        small.put("q2", null, page("b"))
        // протухшая запись вытеснена первой, свежие остались
        assertEquals("a", small.get("q1", null)?.firstId())
        assertEquals("b", small.get("q2", null)?.firstId())
    }

    @Test
    fun `tracks hits misses and entries`() {
        val fresh = KodikCatalogCache(ttlMs = 1_000L, clock = { now })
        assertNull(fresh.get("", null))
        fresh.put("", null, page("1"))
        assertEquals("1", fresh.get("", null)?.firstId())
        assertEquals("1", fresh.get("", null)?.firstId())
        now = 1_000L
        assertNull(fresh.get("", null))

        val stats = fresh.stats()
        assertEquals(0, stats.entries)
        assertEquals(2L, stats.hits)
        assertEquals(2L, stats.misses)
    }

    @Test
    fun `clear removes entries`() {
        cache.put("", null, page("1"))
        cache.clear()
        assertNull(cache.get("", null))
        assertEquals(0, cache.stats().entries)
    }
}
