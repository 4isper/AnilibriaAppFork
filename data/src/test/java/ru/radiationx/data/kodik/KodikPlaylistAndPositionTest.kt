package ru.radiationx.data.kodik

import com.squareup.moshi.Moshi
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Test
import ru.radiationx.data.entity.domain.kodik.KodikPlayEpisode
import ru.radiationx.data.entity.domain.kodik.KodikPlayIds
import ru.radiationx.data.entity.domain.kodik.KodikPlayRequest
import ru.radiationx.data.entity.domain.types.EpisodeId
import ru.radiationx.data.entity.domain.types.ReleaseId

class KodikPlaylistAndPositionTest {

    private val moshi = Moshi.Builder().build()

    private fun episodeId(id: String, releaseId: Int = -10) = EpisodeId(id, ReleaseId(releaseId))

    @Test
    fun `play request without playlist wraps current episode`() {
        val link = "https://kodikplayer.com/seria/1/hash/720p"
        val request = KodikPlayRequest.create(
            embedLink = link,
            releaseTitle = "Тайтл",
            episodeTitle = "Серия 1",
            episodeId = episodeId("kodik:1"),
        )
        assertEquals(listOf(link), request.episodes.map { it.embedLink })
        assertEquals("Серия 1", request.episodes.single().title)
        assertEquals(episodeId("kodik:1"), request.episodes.single().episodeId)
    }

    @Test
    fun `play request keeps playlist order and adds missing current episode`() {
        val link1 = "https://kodikplayer.com/seria/1/hash/720p"
        val link2 = "https://kodikplayer.com/seria/2/hash/720p"
        val playlist = listOf(
            KodikPlayEpisode(episodeId("kodik:1"), "Серия 1", link1),
            KodikPlayEpisode(episodeId("kodik:2"), "Серия 2", link2),
        )
        val request = KodikPlayRequest.create(
            embedLink = link2,
            releaseTitle = "Тайтл",
            episodeTitle = "Серия 2",
            episodeId = episodeId("kodik:2"),
            playlist = playlist,
        )
        assertEquals(listOf("kodik:1", "kodik:2"), request.episodes.map { it.episodeId.id })

        // текущей серии нет в списке — она добавляется первой
        val missingCurrent = KodikPlayRequest.create(
            embedLink = "https://kodikplayer.com/seria/3/hash/720p",
            releaseTitle = "Тайтл",
            episodeTitle = "Серия 3",
            episodeId = episodeId("kodik:3"),
            playlist = playlist,
        )
        assertEquals(listOf("kodik:3", "kodik:1", "kodik:2"), missingCurrent.episodes.map { it.episodeId.id })
        assertEquals("kodik:3", missingCurrent.episodeId.id)
    }

    @Test
    fun `playback position storage round trips save update and remove`() {
        var raw: String? = null
        val storage = MoshiKodikPlaybackStorage(moshi, { raw }, { raw = it })
        val first = episodeId("kodik:1")
        val second = episodeId("kodik:2")

        storage.save(first, KodikPlaybackPosition(positionMs = 120_000, durationMs = 1_440_000))
        storage.save(second, KodikPlaybackPosition(positionMs = 5_000, durationMs = 1_440_000))
        assertEquals(KodikPlaybackPosition(120_000, 1_440_000), storage.get(first))

        storage.save(first, KodikPlaybackPosition(positionMs = 130_000, durationMs = 1_440_000))
        storage.remove(second)
        assertNull(storage.get(second))

        // перезагрузка из хранилища
        val restored = MoshiKodikPlaybackStorage(moshi, { raw }, { raw = it })
        assertNotNull(restored.get(first))
        assertEquals(130_000L, restored.get(first)!!.positionMs)
        assertNull(restored.get(second))
    }

    @Test
    fun `playback position storage tolerates corrupted and legacy json`() {
        val corrupted = MoshiKodikPlaybackStorage(moshi, { "{not json" }, { })
        assertNull(corrupted.get(episodeId("kodik:1")))

        val legacy = MoshiKodikPlaybackStorage(
            moshi,
            { """{"kodik:1":{"position":42000}}""" },
            { },
        )
        val position = legacy.get(episodeId("kodik:1"))
        assertEquals(42_000L, position?.positionMs)
        assertEquals(0L, position?.durationMs)
        assertEquals(false, position?.viewed)
    }

    @Test
    fun `viewed flag survives persistence and observe reflects changes`() = runBlocking {
        var raw: String? = null
        val storage = MoshiKodikPlaybackStorage(moshi, { raw }, { raw = it })
        val episode = episodeId("kodik:1")

        assertTrue(storage.observe().first().isEmpty())

        // досмотренная серия: позиция сброшена, отметка о просмотре остаётся
        storage.save(
            episode,
            KodikPlaybackPosition(positionMs = 0L, durationMs = 1_440_000, viewed = true),
        )
        val saved = storage.get(episode)
        assertEquals(true, saved?.viewed)
        assertEquals(0L, saved?.positionMs)
        assertEquals(1, storage.observe().first().size)

        val restored = MoshiKodikPlaybackStorage(moshi, { raw }, { raw = it })
        assertEquals(true, restored.get(episode)?.viewed)

        storage.remove(episode)
        assertNull(storage.get(episode))
        assertTrue(storage.observe().first().isEmpty())
    }

    @Test
    fun `play ids helper maps same link differently for different releases`() {
        val link = "https://kodikplayer.com/seria/1/hash/720p"
        val releaseA = ReleaseId(-1000)
        val releaseB = ReleaseId(-2000)
        val episodeA = KodikPlayIds.episodeId(link, releaseA)
        assertEquals(episodeA, KodikPlayIds.episodeId(link, releaseA))
        assertTrue(episodeA != KodikPlayIds.episodeId(link, releaseB))
    }

    private fun assertTrue(value: Boolean) = org.junit.Assert.assertTrue(value)
}
