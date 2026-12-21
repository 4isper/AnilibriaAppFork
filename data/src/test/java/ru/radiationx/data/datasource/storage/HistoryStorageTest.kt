package ru.radiationx.data.datasource.storage

import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import ru.radiationx.data.entity.domain.types.ReleaseId
import ru.radiationx.data.testutil.FakeSharedPreferences

class HistoryStorageTest {

    private val prefs = FakeSharedPreferences()
    private lateinit var storage: HistoryStorage

    @Before
    fun setUp() {
        storage = HistoryStorage(prefs)
    }

    @Test
    fun `reads persisted history ids from preferences`() = runBlocking {
        prefs.edit()
            .putString("data.local_history_new", """[{"id":10},{"id":20},{"id":30}]""")
            .apply()

        val ids = listOf(ReleaseId(10), ReleaseId(20), ReleaseId(30))
        assertEquals(ids, storage.getIds())
        assertEquals(ids, storage.observeIds().first())
    }

    @Test
    fun `empty preferences produce empty history`() = runBlocking {
        assertTrue(storage.getIds().isEmpty())
        assertTrue(storage.observeIds().first().isEmpty())
    }

    @Test
    fun `putId appends new id and moves existing to the end`() = runBlocking {
        storage.putAllIds(listOf(ReleaseId(1), ReleaseId(2)))

        storage.putId(ReleaseId(1))
        assertEquals(listOf(ReleaseId(2), ReleaseId(1)), storage.getIds())
        assertEquals(listOf(ReleaseId(2), ReleaseId(1)), storage.observeIds().first())

        storage.putId(ReleaseId(3))
        assertEquals(listOf(ReleaseId(2), ReleaseId(1), ReleaseId(3)), storage.getIds())
        val saved = prefs.getString("data.local_history_new", null)
        assertNotNull(saved)
        assertTrue(saved!!.contains("\"id\":3"))
    }

    @Test
    fun `putAllIds handles duplicates and persists result`() = runBlocking {
        storage.putAllIds(listOf(ReleaseId(1), ReleaseId(2)))
        storage.putAllIds(listOf(ReleaseId(2), ReleaseId(3), ReleaseId(2)))

        assertEquals(listOf(ReleaseId(1), ReleaseId(3), ReleaseId(2)), storage.getIds())
        assertEquals(
            listOf(ReleaseId(1), ReleaseId(3), ReleaseId(2)),
            HistoryStorage(prefs).getIds()
        )
    }

    @Test
    fun `removeId removes only existing id and saves`() = runBlocking {
        storage.putAllIds(listOf(ReleaseId(1), ReleaseId(2), ReleaseId(3)))

        storage.removeId(ReleaseId(2))
        assertEquals(listOf(ReleaseId(1), ReleaseId(3)), storage.getIds())
        assertEquals(listOf(ReleaseId(1), ReleaseId(3)), storage.observeIds().first())

        storage.removeId(ReleaseId(99))
        assertEquals(listOf(ReleaseId(1), ReleaseId(3)), storage.getIds())
        assertEquals(
            listOf(ReleaseId(1), ReleaseId(3)),
            HistoryStorage(prefs).getIds()
        )
    }

    @Test
    fun `removeId on empty history keeps empty list persisted`() = runBlocking {
        storage.removeId(ReleaseId(1))

        assertTrue(storage.getIds().isEmpty())
        val saved = prefs.getString("data.local_history_new", null)
        assertEquals("[]", saved)
        assertFalse(saved.isNullOrBlank())
    }
}
