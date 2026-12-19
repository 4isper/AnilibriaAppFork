package ru.radiationx.data.updater

import com.squareup.moshi.Moshi
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test
import ru.radiationx.data.entity.response.updater.UpdateDataRootResponse
import java.io.File

/**
 * Сверяет файлы обновлений в корне репозитория с версией приложения в version catalog.
 * Ловит ситуацию, когда версию подняли, а check.json / check-tv.json забыли обновить.
 */
class ForkUpdateFilesTest {

    private val rootDir = File("..").canonicalFile

    private val moshi = Moshi.Builder().build()

    private fun parseUpdateFile(name: String): UpdateDataRootResponse {
        val file = File(rootDir, name)
        assertTrue("Файл $name не найден: ${file.path}", file.isFile)
        val parsed = moshi.adapter(UpdateDataRootResponse::class.java).fromJson(file.readText())
        assertNotNull("Не удалось разобрать $name", parsed)
        return parsed!!
    }

    private fun catalogVersion(key: String): Int {
        val catalog = File(rootDir, "gradle/libs.versions.toml").readText()
        val match = Regex("""^$key = "(\d+)"$""", RegexOption.MULTILINE).find(catalog)
        assertNotNull("В version catalog нет ключа $key", match)
        return match!!.groupValues[1].toInt()
    }

    @Test
    fun `mobile check json matches version catalog`() {
        val update = parseUpdateFile("check.json").update
        assertEquals(catalogVersion("mobile-version-code").toString(), update.code)
        assertTrue(update.links.isNotEmpty())
    }

    @Test
    fun `tv check json matches version catalog`() {
        val update = parseUpdateFile("check-tv.json").update
        assertEquals(catalogVersion("tv-version-code").toString(), update.code)
        assertTrue(update.links.isNotEmpty())
    }
}
