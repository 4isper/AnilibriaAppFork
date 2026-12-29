package ru.radiationx.data.datasource.storage

import com.squareup.moshi.Moshi
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import ru.radiationx.data.entity.domain.release.EpisodeAccess
import ru.radiationx.data.entity.domain.types.EpisodeId
import ru.radiationx.data.entity.domain.types.ReleaseId
import ru.radiationx.data.testutil.FakeSharedPreferences

class EpisodesCheckerStorageTest {

    private val prefs = FakeSharedPreferences()
    private val moshi = Moshi.Builder().build()
    private lateinit var storage: EpisodesCheckerStorage

    @Before
    fun setUp() {
        storage = EpisodesCheckerStorage(prefs, moshi)
    }

    private fun access(
        episode: String,
        releaseId: Int,
        seek: Long = 0L,
        viewed: Boolean = false,
        lastAccess: Long = 0L,
    ) = EpisodeAccess(EpisodeId(episode, ReleaseId(releaseId)), seek, viewed, lastAccess)

    @Test
    fun `empty preferences produce no episodes`() = runBlocking {
        assertTrue(storage.getEpisodes().isEmpty())
        assertNull(storage.getEpisode(EpisodeId("1", ReleaseId(1))))
        assertTrue(storage.observeEpisodes().first().isEmpty())
    }

    @Test
    fun `putEpisode persists and replaces existing episode`() = runBlocking {
        val first = access("1", 10, seek = 100, viewed = false, lastAccess = 1000)
        storage.putEpisode(first)
        assertEquals(listOf(first), storage.getEpisodes())
        assertEquals(first, storage.getEpisode(first.id))
        assertTrue(prefs.getString("data.local_episodes_v2", null)!!.contains("\"id\":\"1\""))

        val updated = access("1", 10, seek = 200, viewed = true, lastAccess = 2000)
        storage.putEpisode(updated)

        assertEquals(listOf(updated), storage.getEpisodes())
        assertEquals(updated, storage.getEpisode(updated.id))
        assertEquals(2000L, storage.getEpisode(updated.id)?.lastAccessRaw)
        assertEquals(updated, storage.observeEpisodes().first().single())

        val restored = EpisodesCheckerStorage(prefs, moshi).getEpisodes()
        assertEquals(listOf(updated), restored)
    }

    @Test
    fun `putAllEpisode replaces and appends and filters by release`() = runBlocking {
        val existing = access("1", 10, lastAccess = 1)
        val otherRelease = access("2", 20, lastAccess = 2)
        storage.putAllEpisode(listOf(existing, otherRelease))

        val updated = access("1", 10, seek = 500, viewed = true, lastAccess = 500)
        val added = access("3", 10, lastAccess = 3)
        storage.putAllEpisode(listOf(updated, added))

        assertEquals(3, storage.getEpisodes().size)
        assertEquals(updated, storage.getEpisode(updated.id))
        assertEquals(added, storage.getEpisode(added.id))
        assertEquals(listOf(updated, added), storage.getEpisodes(ReleaseId(10)))
        assertEquals(listOf(otherRelease), storage.getEpisodes(ReleaseId(20)))
    }

    @Test
    fun `remove deletes only episodes of requested release`() = runBlocking {
        val first = access("1", 10)
        val second = access("2", 10)
        val other = access("3", 20)
        storage.putAllEpisode(listOf(first, second, other))

        storage.remove(ReleaseId(10))

        assertEquals(listOf(other), storage.getEpisodes())
        assertNull(storage.getEpisode(first.id))
        assertNull(storage.getEpisode(second.id))
        assertNotNull(storage.getEpisode(other.id))
        assertEquals(listOf(other), EpisodesCheckerStorage(prefs, moshi).getEpisodes())
    }

    @Test
    fun `legacy storage is migrated and new key takes priority afterwards`() = runBlocking {
        prefs.edit()
            .putString(
                "data.local_episodes",
                """[{"id":7,"releaseId":100,"seek":500,"isViewed":true,"lastAccess":900}]"""
            )
            .apply()

        val legacy = storage.getEpisodes().single()
        assertEquals(EpisodeId("7", ReleaseId(100)), legacy.id)
        assertEquals(500L, legacy.seek)
        assertTrue(legacy.isViewed)
        assertEquals(900L, legacy.lastAccessRaw)

        val added = access("new", 200, seek = 10, lastAccess = 20)
        storage.putEpisode(added)

        // при первом сохранении мигрированные legacy-серии переносятся в новый ключ
        val recreated = EpisodesCheckerStorage(prefs, moshi)
        assertEquals(listOf(legacy, added), recreated.getEpisodes())
    }

    @Test
    fun `new key data is used even when legacy key exists`() = runBlocking {
        prefs.edit()
            .putString(
                "data.local_episodes",
                """[{"id":7,"releaseId":100,"seek":500,"isViewed":true,"lastAccess":900}]"""
            )
            .putString(
                "data.local_episodes_v2",
                """[{"id":"actual","releaseId":5,"seek":15,"isViewed":false,"lastAccess":25}]"""
            )
            .apply()

        val episode = storage.getEpisodes().single()
        assertEquals(EpisodeId("actual", ReleaseId(5)), episode.id)
        assertEquals(15L, episode.seek)
        assertEquals(25L, episode.lastAccessRaw)
    }
}
