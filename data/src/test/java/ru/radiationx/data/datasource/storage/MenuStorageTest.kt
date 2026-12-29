package ru.radiationx.data.datasource.storage

import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import ru.radiationx.data.entity.domain.other.DataIcons
import ru.radiationx.data.entity.domain.other.LinkMenuItem
import ru.radiationx.data.testutil.FakeSharedPreferences

class MenuStorageTest {

    private val prefs = FakeSharedPreferences()
    private lateinit var storage: MenuStorage

    @Before
    fun setUp() {
        storage = MenuStorage(prefs)
    }

    @Test
    fun `default menu is returned when nothing saved`() = runBlocking {
        val menu = storage.get()

        assertEquals(
            listOf(
                "Группа VK",
                "Канал YouTube",
                "Patreon",
                "Канал Telegram",
                "Чат Discord",
                "Сайт AniLibria",
            ),
            menu.map { it.title }
        )
        assertEquals(DataIcons.VK, menu[0].icon)
        assertEquals("https://vk.com/anilibria", menu[0].absoluteLink)
        assertEquals(DataIcons.YOUTUBE, menu[1].icon)
        assertEquals(DataIcons.ANILIBRIA, menu[5].icon)
        assertTrue(menu.all { it.sitePagePath == null })
        assertNull(prefs.getString("data.local_menu", null))
        assertEquals(menu, storage.observe().first())
    }

    @Test
    fun `save replaces menu, persists json and updates observe`() = runBlocking {
        val custom = listOf(
            LinkMenuItem(
                title = "Сайт",
                absoluteLink = "https://site",
                sitePagePath = null,
                icon = DataIcons.ANILIBRIA,
            ),
            LinkMenuItem(
                title = "О проекте",
                absoluteLink = null,
                sitePagePath = "about",
                icon = null,
            ),
        )

        storage.save(custom)

        assertEquals(custom, storage.get())
        assertEquals(custom, storage.observe().first())
        val saved = prefs.getString("data.local_menu", null)
        assertNotNull(saved)
        assertTrue(saved!!.contains("О проекте"))
        assertTrue(saved.contains("about"))
        assertEquals(custom, MenuStorage(prefs).get())
    }

    @Test
    fun `saving empty list overrides defaults`() = runBlocking {
        storage.save(emptyList())

        assertTrue(storage.get().isEmpty())
        assertTrue(storage.observe().first().isEmpty())
        assertTrue(MenuStorage(prefs).get().isEmpty())
    }

    @Test
    fun `saved menu with missing optional fields loads with nulls`() = runBlocking {
        prefs.edit()
            .putString("data.local_menu", """[{"title":"Только заголовок"}]""")
            .apply()

        val menu = storage.get()

        assertEquals(listOf(LinkMenuItem("Только заголовок", null, null, null)), menu)
    }

    @Test
    fun `stored legacy item keeps absolute link and icon`() = runBlocking {
        prefs.edit()
            .putString(
                "data.local_menu",
                """[{"title":"VK","absoluteLink":"https://vk.com","sitePagePath":null,"icon":"vk"}]"""
            )
            .apply()

        assertEquals(
            listOf(LinkMenuItem("VK", "https://vk.com", null, "vk")),
            storage.get()
        )
    }
}
