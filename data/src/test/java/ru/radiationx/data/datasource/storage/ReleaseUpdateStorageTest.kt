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
import ru.radiationx.data.entity.domain.release.BlockedInfo
import ru.radiationx.data.entity.domain.release.FavoriteInfo
import ru.radiationx.data.entity.domain.release.Release
import ru.radiationx.data.entity.domain.release.ReleaseUpdate
import ru.radiationx.data.entity.domain.types.ReleaseCode
import ru.radiationx.data.entity.domain.types.ReleaseId
import ru.radiationx.data.testutil.FakeSharedPreferences

class ReleaseUpdateStorageTest {

    private val prefs = FakeSharedPreferences()
    private val moshi = Moshi.Builder().build()
    private lateinit var storage: ReleaseUpdateStorage

    @Before
    fun setUp() {
        storage = ReleaseUpdateStorage(prefs, moshi)
    }

    private fun release(id: Int, torrentUpdate: Int) = Release(
        id = ReleaseId(id),
        code = ReleaseCode("code-$id"),
        names = listOf("Тайтл $id", "Title $id"),
        series = null,
        poster = null,
        torrentUpdate = torrentUpdate,
        status = null,
        statusCode = null,
        types = emptyList(),
        genres = emptyList(),
        voices = emptyList(),
        members = null,
        year = null,
        season = null,
        days = emptyList(),
        description = null,
        announce = null,
        favoriteInfo = FavoriteInfo(0, false),
        link = null,
        franchises = emptyList(),
        showDonateDialog = false,
        blockedInfo = BlockedInfo(false, null),
        moonwalkLink = null,
        episodes = emptyList(),
        sourceEpisodes = emptyList(),
        externalPlaylists = emptyList(),
        rutubePlaylist = emptyList(),
        torrents = emptyList(),
    )

    @Test
    fun `reads persisted updates from preferences`() = runBlocking {
        prefs.edit()
            .putString(
                "data.release_update",
                """[{"id":10,"timestamp":100,"lastOpenTimestamp":50},{"id":20,"timestamp":200,"lastOpenTimestamp":150}]"""
            )
            .apply()

        val updates = storage.getReleases()
        assertEquals(
            listOf(
                ReleaseUpdate(ReleaseId(10), timestamp = 100, lastOpenTimestamp = 50),
                ReleaseUpdate(ReleaseId(20), timestamp = 200, lastOpenTimestamp = 150),
            ),
            updates
        )
        assertEquals(updates, storage.observeEpisodes().first())
        assertEquals(ReleaseUpdate(ReleaseId(10), 100, 50), storage.getRelease(ReleaseId(10)))
        assertNull(storage.getRelease(ReleaseId(99)))
    }

    @Test
    fun `empty preferences produce empty updates`() = runBlocking {
        assertTrue(storage.getReleases().isEmpty())
        assertTrue(storage.observeEpisodes().first().isEmpty())
    }

    @Test
    fun `putAllRelease replaces existing items and persists to preferences`() = runBlocking {
        storage.putAllRelease(
            listOf(
                ReleaseUpdate(ReleaseId(1), timestamp = 10, lastOpenTimestamp = 1),
                ReleaseUpdate(ReleaseId(2), timestamp = 20, lastOpenTimestamp = 2),
            )
        )
        storage.putAllRelease(
            listOf(
                ReleaseUpdate(ReleaseId(2), timestamp = 200, lastOpenTimestamp = 20),
                ReleaseUpdate(ReleaseId(3), timestamp = 300, lastOpenTimestamp = 30),
            )
        )

        assertEquals(
            listOf(
                ReleaseUpdate(ReleaseId(1), 10, 1),
                ReleaseUpdate(ReleaseId(2), 200, 20),
                ReleaseUpdate(ReleaseId(3), 300, 30),
            ),
            storage.getReleases()
        )
        val saved = prefs.getString("data.release_update", null)
        assertNotNull(saved)
        assertTrue(saved!!.contains("\"id\":3"))
        assertTrue(saved.contains("\"timestamp\":300"))

        val restored = ReleaseUpdateStorage(prefs, moshi).getReleases()
        assertEquals(storage.getReleases(), restored)
    }

    @Test
    fun `putInitialRelease adds only unknown releases with max open timestamp`() = runBlocking {
        storage.putAllRelease(listOf(ReleaseUpdate(ReleaseId(1), timestamp = 100, lastOpenTimestamp = 50)))

        storage.putInitialRelease(
            listOf(
                release(1, torrentUpdate = 999),
                release(2, torrentUpdate = 200),
            )
        )

        assertEquals(
            listOf(
                ReleaseUpdate(ReleaseId(1), 100, 50),
                ReleaseUpdate(ReleaseId(2), 200, Int.MAX_VALUE),
            ),
            storage.getReleases()
        )

        // повторный вызов не перезаписывает уже известные релизы
        storage.putInitialRelease(listOf(release(2, torrentUpdate = 300)))
        assertEquals(
            ReleaseUpdate(ReleaseId(2), 200, Int.MAX_VALUE),
            storage.getRelease(ReleaseId(2))
        )
    }

    @Test
    fun `viewRelease moves timestamp to lastOpen and stores new torrent update`() = runBlocking {
        storage.putAllRelease(listOf(ReleaseUpdate(ReleaseId(10), timestamp = 100, lastOpenTimestamp = 5)))

        storage.viewRelease(release(10, torrentUpdate = 500))

        assertEquals(
            ReleaseUpdate(ReleaseId(10), timestamp = 500, lastOpenTimestamp = 100),
            storage.getRelease(ReleaseId(10))
        )
        assertEquals(storage.getReleases(), storage.observeEpisodes().first())
    }

    @Test
    fun `viewRelease ignores unknown release`() = runBlocking {
        storage.putAllRelease(listOf(ReleaseUpdate(ReleaseId(10), timestamp = 100, lastOpenTimestamp = 5)))

        storage.viewRelease(release(99, torrentUpdate = 500))

        assertEquals(
            listOf(ReleaseUpdate(ReleaseId(10), timestamp = 100, lastOpenTimestamp = 5)),
            storage.getReleases()
        )
    }
}
