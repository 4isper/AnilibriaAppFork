package ru.radiationx.data.cache

import org.junit.Assert.assertEquals
import org.junit.Test
import java.io.File
import java.nio.file.Files

class CacheSizeTest {

    @Test
    fun `sums files recursively and returns zero for missing dir`() {
        val root = Files.createTempDirectory("cache-size").toFile()
        File(root, "player/file1").apply { parentFile?.mkdirs(); writeBytes(ByteArray(100)) }
        File(root, "image_cache/nested/file2").apply { parentFile?.mkdirs(); writeBytes(ByteArray(250)) }
        File(root, "root.bin").writeBytes(ByteArray(50))
        File(root, "empty_dir").mkdirs()

        assertEquals(400L, calculateDirSize(root))
        assertEquals(0L, calculateDirSize(File(root, "does-not-exist")))
        assertEquals(100L, calculateDirSize(File(root, "player/file1")))
        root.deleteRecursively()
    }
}
