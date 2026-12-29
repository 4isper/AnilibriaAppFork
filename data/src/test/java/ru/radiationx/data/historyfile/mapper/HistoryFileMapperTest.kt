package ru.radiationx.data.historyfile.mapper

import com.squareup.moshi.Moshi
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import ru.radiationx.data.entity.domain.release.EpisodeAccess
import ru.radiationx.data.entity.domain.release.ReleaseUpdate
import ru.radiationx.data.entity.domain.types.EpisodeId
import ru.radiationx.data.entity.domain.types.ReleaseId
import ru.radiationx.data.historyfile.models.EpisodeAccessExport
import ru.radiationx.data.historyfile.models.HistoryExport
import ru.radiationx.data.historyfile.models.ReleaseHistoryExport
import ru.radiationx.data.historyfile.models.ReleaseUpdateExport

class HistoryFileMapperTest {

    private val moshi = Moshi.Builder().build()

    @Test
    fun `episode access export roundtrip preserves all fields`() {
        val access = EpisodeAccess(
            id = EpisodeId("episode-7", ReleaseId(42)),
            seek = 120_000L,
            isViewed = true,
            lastAccess = 999L,
        )

        val export = access.toExport()
        assertEquals("episode-7", export.id)
        assertEquals(42, export.releaseId)
        assertEquals(120_000L, export.seek)
        assertTrue(export.isViewed)
        assertEquals(999L, export.lastAccess)

        assertEquals(access, export.toDomain())
        assertEquals(EpisodeId("episode-7", ReleaseId(42)), export.toDomain().id)
        assertEquals(999L, export.toDomain().lastAccessRaw)
    }

    @Test
    fun `release update export roundtrip preserves timestamps`() {
        val update = ReleaseUpdate(ReleaseId(5), timestamp = 1000, lastOpenTimestamp = 900)
        val export = update.toExport()
        assertEquals(ReleaseUpdateExport(id = 5, timestamp = 1000, lastOpenTimestamp = 900), export)
        assertEquals(update, export.toDomain())
    }

    @Test
    fun `release id export roundtrip`() {
        val export = ReleaseId(17).toExport()
        assertEquals(ReleaseHistoryExport(id = 17), export)
        assertEquals(ReleaseId(17), export.toDomain())
    }

    @Test
    fun `history export json uses short field names and parses back`() {
        val data = HistoryExport(
            history = listOf(ReleaseId(1).toExport(), ReleaseId(2).toExport()),
            updates = listOf(ReleaseUpdate(ReleaseId(1), 10, 5).toExport()),
            episodes = listOf(
                EpisodeAccess(EpisodeId("e1", ReleaseId(1)), 700L, true, 800L).toExport()
            ),
        )
        val adapter = moshi.adapter(HistoryExport::class.java)

        val json = adapter.toJson(data)

        assertTrue(json.contains("\"history\":[{\"rid\":1},{\"rid\":2}]"))
        assertTrue(json.contains("\"updates\":[{\"rid\":1,\"ts\":10,\"lots\":5}]"))
        assertTrue(json.contains("\"eid\":\"e1\""))
        assertTrue(json.contains("\"la\":800"))
        assertEquals(data, adapter.fromJson(json))

        val parsed = adapter.fromJson(
            """{"history":[{"rid":3}],"updates":[{"rid":4,"ts":40,"lots":30}],"episodes":[{"eid":"e2","rid":4,"s":50,"iv":false,"la":60}]}"""
        )
        requireNotNull(parsed)
        assertEquals(listOf(ReleaseId(3)), parsed.history.map { it.toDomain() })
        assertEquals(
            listOf(ReleaseUpdate(ReleaseId(4), 40, 30)),
            parsed.updates.map { it.toDomain() }
        )
        assertEquals(
            listOf(EpisodeAccess(EpisodeId("e2", ReleaseId(4)), 50L, false, 60L)),
            parsed.episodes.map { it.toDomain() }
        )
    }
}
