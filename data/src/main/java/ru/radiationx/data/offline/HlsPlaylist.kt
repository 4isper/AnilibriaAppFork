package ru.radiationx.data.offline

import okhttp3.HttpUrl.Companion.toHttpUrlOrNull

data class HlsVariant(
    val url: String,
    val bandwidth: Long,
)

/**
 * Разобранный медиа-плейлист HLS (m3u8) с возможностью переписать ссылки
 * на локальные файлы для офлайн-воспроизведения.
 */
data class HlsPlaylist(
    val playlistUrl: String,
    val lines: List<String>,
    val segmentUrls: List<String>,
    val initSegmentUrl: String?,
    val encryptionMethod: String?,
) {
    val isEncrypted: Boolean
        get() = !encryptionMethod.isNullOrEmpty() && !encryptionMethod.equals("NONE", ignoreCase = true)

    /**
     * Возвращает копию плейлиста, где URI сегментов заменены на [segmentFileNames]
     * (имена относительно самого файла плейлиста), а init-сегмент — на [initFileName].
     */
    fun rewrite(segmentFileNames: List<String>, initFileName: String?): String {
        require(segmentFileNames.size == segmentUrls.size) {
            "segmentFileNames size ${segmentFileNames.size} != segments ${segmentUrls.size}"
        }
        val result = ArrayList<String>(lines.size)
        var segmentIndex = 0
        lines.forEach { rawLine ->
            val line = rawLine.trim()
            when {
                line.isEmpty() -> result.add(rawLine)
                line.startsWith("#EXT-X-MAP:") && initFileName != null -> {
                    result.add(replaceMapUri(rawLine, initFileName))
                }

                line.startsWith("#") -> result.add(rawLine)
                else -> {
                    result.add(segmentFileNames[segmentIndex])
                    segmentIndex++
                }
            }
        }
        require(segmentIndex == segmentUrls.size) {
            "playlist has ${segmentIndex} segment lines, expected ${segmentUrls.size}"
        }
        return result.joinToString("\n")
    }

    companion object {
        private val MAP_URI_REGEX = Regex("""(URI\s*=\s*)(["'])([^"']*)\2""")
        internal fun replaceMapUri(line: String, newUri: String): String {
            return MAP_URI_REGEX.replace(line) { match ->
                val prefix = match.groupValues[1]
                val quote = match.groupValues[2]
                "$prefix$quote$newUri$quote"
            }
        }
    }
}

class OfflineDownloadException(message: String) : Exception(message)

object HlsPlaylistParser {

    private val BANDWIDTH_REGEX = Regex("BANDWIDTH=(\\d+)", RegexOption.IGNORE_CASE)
    private val METHOD_REGEX = Regex("METHOD=([^,\\s]+)", RegexOption.IGNORE_CASE)
    private val URI_ATTR_REGEX = Regex("URI=\"([^\"]+)\"")

    fun isMasterPlaylist(text: String): Boolean {
        return text.lineSequence().any { it.trim().startsWith("#EXT-X-STREAM-INF") }
    }

    /** Варианты качества из master-плейлиста (BANDWIDTH + URL варианта). */
    fun parseMaster(text: String, playlistUrl: String): List<HlsVariant> {
        val variants = mutableListOf<HlsVariant>()
        var pendingBandwidth: Long? = null
        text.lines().forEach { raw ->
            val line = raw.trim()
            if (line.isEmpty()) return@forEach
            if (line.startsWith("#EXT-X-STREAM-INF")) {
                pendingBandwidth = BANDWIDTH_REGEX.find(line)?.groupValues?.getOrNull(1)?.toLongOrNull() ?: 0L
            } else if (!line.startsWith("#")) {
                val bandwidth = pendingBandwidth
                if (bandwidth != null) {
                    variants.add(HlsVariant(resolveUrl(playlistUrl, line), bandwidth))
                    pendingBandwidth = null
                }
            }
        }
        return variants
    }

    fun parseMedia(text: String, playlistUrl: String): HlsPlaylist {
        if (!text.contains("#EXTM3U")) {
            throw OfflineDownloadException("Сервер вернул не HLS-плейлист")
        }
        if (isMasterPlaylist(text)) {
            throw OfflineDownloadException("Ожидался медиа-плейлист, получен master-плейлист")
        }
        val lines = text.lines()
        val segmentUrls = mutableListOf<String>()
        var initSegmentUrl: String? = null
        var encryptionMethod: String? = null

        lines.forEach { raw ->
            val line = raw.trim()
            when {
                line.isEmpty() -> Unit
                line.startsWith("#EXT-X-KEY:") -> {
                    val method = METHOD_REGEX.find(line)?.groupValues?.getOrNull(1)
                    if (!method.isNullOrEmpty() && !method.equals("NONE", ignoreCase = true)) {
                        encryptionMethod = method
                    }
                }

                line.startsWith("#EXT-X-MAP:") -> {
                    val uri = URI_ATTR_REGEX.find(line)?.groupValues?.getOrNull(1)
                    if (!uri.isNullOrBlank()) {
                        initSegmentUrl = resolveUrl(playlistUrl, uri)
                    }
                }

                line.startsWith("#") -> Unit
                else -> segmentUrls.add(resolveUrl(playlistUrl, line))
            }
        }
        if (segmentUrls.isEmpty()) {
            throw OfflineDownloadException("В плейлисте нет сегментов")
        }
        return HlsPlaylist(
            playlistUrl = playlistUrl,
            lines = lines,
            segmentUrls = segmentUrls,
            initSegmentUrl = initSegmentUrl,
            encryptionMethod = encryptionMethod,
        )
    }

    fun resolveUrl(baseUrl: String, uri: String): String {
        val trimmed = uri.trim()
        if (trimmed.startsWith("http://") || trimmed.startsWith("https://")) return trimmed
        val resolved = baseUrl.toHttpUrlOrNull()?.resolve(trimmed)
        return resolved?.toString() ?: trimmed
    }
}
