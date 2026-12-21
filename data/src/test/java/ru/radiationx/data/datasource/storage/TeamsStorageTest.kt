package ru.radiationx.data.datasource.storage

import com.squareup.moshi.Moshi
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertThrows
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import ru.radiationx.data.entity.response.team.TeamResponse
import ru.radiationx.data.entity.response.team.TeamRoleResponse
import ru.radiationx.data.entity.response.team.TeamUserResponse
import ru.radiationx.data.entity.response.team.TeamsResponse
import ru.radiationx.data.testutil.FakeSharedPreferences

class TeamsStorageTest {

    private val prefs = FakeSharedPreferences()
    private val moshi = Moshi.Builder().build()
    private lateinit var storage: TeamsStorage

    @Before
    fun setUp() {
        storage = TeamsStorage(moshi, prefs)
    }

    private fun teams() = TeamsResponse(
        headerRoles = listOf(TeamRoleResponse("Главный", "#339966")),
        teams = listOf(
            TeamResponse(
                title = "Разработка",
                description = "Описание",
                users = listOf(
                    TeamUserResponse(
                        nickname = "Alice",
                        roles = listOf(TeamRoleResponse("Админ", "#800000")),
                        isIntern = true,
                        isVacation = false,
                    )
                ),
            )
        ),
    )

    @Test
    fun `missing preferences produce no data and get fails`() = runBlocking {
        assertThrows(IllegalArgumentException::class.java) {
            runBlocking { storage.get() }
        }
        assertNull(prefs.getString("teams", null))
    }

    @Test
    fun `save persists data and exposes it in get and observe`() = runBlocking {
        val data = teams()
        storage.save(data)

        assertEquals(data, storage.get())
        assertEquals(data, storage.observe().first())
        val saved = prefs.getString("teams", null)
        assertNotNull(saved)
        assertTrue(saved!!.contains("Разработка"))
        assertTrue(saved.contains("Alice"))
    }

    @Test
    fun `new storage instance restores saved teams`() = runBlocking {
        val data = teams()
        storage.save(data)

        val restored = TeamsStorage(moshi, prefs)
        assertEquals(data, restored.get())
        assertEquals(data, restored.observe().first())
    }

    @Test
    fun `delete removes persisted data and clears current value`(): Unit = runBlocking {
        storage.save(teams())
        assertEquals(teams(), storage.get())

        storage.delete()

        assertNull(prefs.getString("teams", null))
        assertThrows(IllegalArgumentException::class.java) {
            runBlocking { storage.get() }
        }
    }

    @Test
    fun `corrupted json is ignored and can be overwritten by save`() = runBlocking {
        prefs.edit().putString("teams", "{broken json").apply()

        assertThrows(IllegalArgumentException::class.java) {
            runBlocking { storage.get() }
        }

        val data = teams()
        storage.save(data)

        assertEquals(data, storage.get())
        assertEquals(data, TeamsStorage(moshi, prefs).get())
    }
}
