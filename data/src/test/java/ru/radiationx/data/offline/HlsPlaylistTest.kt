package ru.radiationx.data.offline

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Assert.fail
import org.junit.Test

class HlsPlaylistTest {

    private val baseUrl = "https://cache-rfn.libria.fun/videos/media/ts/10289/19/480/hash.m3u8"

    private val mediaPlaylist = """
        #EXTM3U
        #EXT-X-VERSION:6
        #EXT-X-TARGETDURATION:12
        #EXT-X-KEY:METHOD=NONE
        #EXT-X-MAP:URI="init.mp4"
        #EXTINF:11.302956,
        seg0.ts
        #EXTINF:9.259256,
        https://cdn.example.com/videos/seg1.ts?token=abc
        #EXTINF:10.0,
        ../other/seg2.ts
    """.trimIndent()

    @Test
    fun `parses media playlist with relative absolute and parent segments`() {
        assertFalse(HlsPlaylistParser.isMasterPlaylist(mediaPlaylist))
        val playlist = HlsPlaylistParser.parseMedia(mediaPlaylist, baseUrl)

        assertFalse(playlist.isEncrypted)
        assertNull(playlist.encryptionMethod)
        assertEquals("https://cache-rfn.libria.fun/videos/media/ts/10289/19/480/init.mp4", playlist.initSegmentUrl)
        assertEquals(
            listOf(
                "https://cache-rfn.libria.fun/videos/media/ts/10289/19/480/seg0.ts",
                "https://cdn.example.com/videos/seg1.ts?token=abc",
                "https://cache-rfn.libria.fun/videos/media/ts/10289/19/other/seg2.ts",
            ),
            playlist.segmentUrls,
        )
    }

    @Test
    fun `rewrites playlist to local file names`() {
        val playlist = HlsPlaylistParser.parseMedia(mediaPlaylist, baseUrl)
        val rewritten = playlist.rewrite(
            segmentFileNames = listOf("seg_00000.ts", "seg_00001.ts", "seg_00002.ts"),
            initFileName = "init.mp4",
        )
        val lines = rewritten.lines()
        assertTrue(lines.contains("#EXTM3U"))
        assertTrue(lines.contains("#EXT-X-MAP:URI=\"init.mp4\""))
        assertTrue(lines.contains("seg_00000.ts"))
        assertTrue(lines.contains("seg_00001.ts"))
        assertTrue(lines.contains("seg_00002.ts"))
        assertFalse(rewritten.contains("cdn.example.com"))
        assertFalse(rewritten.contains("seg0.ts"))
        assertEquals(mediaPlaylist.lines().size, lines.size)
        assertEquals(3, lines.count { it.startsWith("seg_") })
        // оригинальный EXT-X-MAP заменён на локальный файл
        assertEquals(1, lines.count { it.startsWith("#EXT-X-MAP:") })
    }

    @Test
    fun `detects encrypted streams`() {
        val encrypted = mediaPlaylist.replace(
            "#EXT-X-KEY:METHOD=NONE",
            "#EXT-X-KEY:METHOD=AES-128,URI=\"key.bin\",IV=0x00000000000000000000000000000001",
        )
        val playlist = HlsPlaylistParser.parseMedia(encrypted, baseUrl)
        assertTrue(playlist.isEncrypted)
        assertEquals("AES-128", playlist.encryptionMethod)
    }

    @Test
    fun `parses master playlist variants`() {
        val master = """
            #EXTM3U
            #EXT-X-STREAM-INF:BANDWIDTH=800000,RESOLUTION=640x360
            360/index.m3u8
            #EXT-X-STREAM-INF:BANDWIDTH=2400000,RESOLUTION=1280x720
            https://cdn.example.com/720/index.m3u8
        """.trimIndent()
        assertTrue(HlsPlaylistParser.isMasterPlaylist(master))
        val variants = HlsPlaylistParser.parseMaster(master, baseUrl)
        assertEquals(2, variants.size)
        assertEquals(800000L, variants[0].bandwidth)
        assertEquals("https://cache-rfn.libria.fun/videos/media/ts/10289/19/480/360/index.m3u8", variants[0].url)
        assertEquals(2400000L, variants[1].bandwidth)
        assertEquals("https://cdn.example.com/720/index.m3u8", variants[1].url)
        assertEquals(2400000L, variants.maxByOrNull { it.bandwidth }?.bandwidth)

        try {
            HlsPlaylistParser.parseMedia(master, baseUrl)
            fail("Expected OfflineDownloadException")
        } catch (_: OfflineDownloadException) {
        }
    }

    @Test
    fun `rejects non playlist and empty playlist`() {
        try {
            HlsPlaylistParser.parseMedia("<html>error</html>", baseUrl)
            fail("Expected OfflineDownloadException")
        } catch (_: OfflineDownloadException) {
        }
        try {
            HlsPlaylistParser.parseMedia("#EXTM3U\n#EXT-X-ENDLIST", baseUrl)
            fail("Expected OfflineDownloadException")
        } catch (_: OfflineDownloadException) {
        }
    }

    @Test
    fun `rewrite requires matching segment count`() {
        val playlist = HlsPlaylistParser.parseMedia(mediaPlaylist, baseUrl)
        try {
            playlist.rewrite(listOf("only_one.ts"), null)
            fail("Expected IllegalArgumentException")
        } catch (_: IllegalArgumentException) {
        }
    }
}
