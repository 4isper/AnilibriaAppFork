package ru.radiationx.data.entity.mapper

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import ru.radiationx.data.entity.domain.updater.UpdateData
import ru.radiationx.data.entity.response.updater.UpdateDataResponse

class UpdaterMapperTest {

    private fun response(
        code: String = "7301",
        links: List<UpdateDataResponse.UpdateLink> = emptyList(),
    ) = UpdateDataResponse(
        code = code,
        build = "0",
        name = "2.14.2-fork.1",
        date = "19 декабря 2026 г.",
        links = links,
        important = emptyList(),
        added = emptyList(),
        fixed = emptyList(),
        changed = emptyList(),
    )

    @Test
    fun `update is available when server code is higher`() {
        val data = response(code = "7302").toDomain(currentCode = 7301)
        assertTrue(data.hasUpdate)
        assertEquals(7302, data.code)
    }

    @Test
    fun `no update when codes are equal`() {
        assertFalse(response(code = "7301").toDomain(currentCode = 7301).hasUpdate)
    }

    @Test
    fun `no update when server code is lower`() {
        assertFalse(response(code = "73").toDomain(currentCode = 7301).hasUpdate)
    }

    @Test
    fun `non numeric server code is treated as zero`() {
        val data = response(code = "unknown").toDomain(currentCode = 7301)
        assertEquals(0, data.code)
        assertFalse(data.hasUpdate)
    }

    @Test
    fun `link type and defaults are mapped`() {
        val data = response(
            links = listOf(
                UpdateDataResponse.UpdateLink("APK", "https://example.com/app.apk", "file"),
                UpdateDataResponse.UpdateLink("Сайт", "https://example.com", "site"),
                UpdateDataResponse.UpdateLink(null, null, null),
            )
        ).toDomain(currentCode = 7301)

        assertEquals(3, data.links.size)
        assertEquals(UpdateData.LinkType.FILE, data.links[0].type)
        assertEquals("APK", data.links[0].name)
        assertEquals("https://example.com/app.apk", data.links[0].url)
        assertEquals(UpdateData.LinkType.SITE, data.links[1].type)
        assertEquals(UpdateData.LinkType.SITE, data.links[2].type)
        assertEquals("Unknown", data.links[2].name)
        assertEquals("", data.links[2].url)
    }
}
