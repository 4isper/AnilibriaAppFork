package ru.radiationx.data.offline

import com.squareup.moshi.Json
import com.squareup.moshi.JsonClass
import com.squareup.moshi.Moshi
import com.squareup.moshi.Types
import ru.radiationx.data.entity.common.PlayerQuality
import ru.radiationx.data.entity.domain.types.EpisodeId
import ru.radiationx.data.entity.domain.types.ReleaseId

enum class OfflineDownloadStatus {
    QUEUED,
    DOWNLOADING,
    COMPLETED,
    FAILED,
    PAUSED,
}

/**
 * Параметры карточки Kodik-тайтла, из которой скачаны серии: по ним «Загрузки»
 * открывают экран тайтла обратно. У AniLiberty-релизов этих полей нет.
 */
data class OfflineKodikTitle(
    val id: String? = null,
    val shikimoriId: String? = null,
    val kinopoiskId: String? = null,
    val titleOrig: String? = null,
    val year: Int? = null,
    val title: String? = null,
)

data class OfflineDownload(
    val episodeId: EpisodeId,
    val releaseId: ReleaseId,
    val releaseTitle: String,
    val releasePoster: String?,
    val episodeTitle: String,
    val quality: PlayerQuality,
    val sourceUrl: String,
    val status: OfflineDownloadStatus,
    val progress: Int,
    val bytesDownloaded: Long,
    val bytesTotal: Long,
    val error: String?,
    val playlistFile: String?,
    val createdAt: Long,
    /** Embed-ссылка Kodik: по ней ссылка на поток перерезолвивается при старте/ретрае. */
    val embedLink: String? = null,
    /** Фактическое качество (например, "360p" у Kodik); null — берётся из [quality]. */
    val qualityLabel: String? = null,
    /** Можно возобновить автоматически (прервано процессом или ошибка сети). */
    val autoResume: Boolean = false,
    /** Название озвучки (перевода), в котором скачана серия. */
    val voiceTitle: String? = null,
    /** Карточка Kodik-тайтла для перехода из «Загрузок»; null — AniLiberty-релиз. */
    val kodikTitle: OfflineKodikTitle? = null,
) {
    val isActive: Boolean
        get() = status == OfflineDownloadStatus.QUEUED || status == OfflineDownloadStatus.DOWNLOADING

    val isPlayable: Boolean
        get() = status == OfflineDownloadStatus.COMPLETED && !playlistFile.isNullOrBlank()

    val isPaused: Boolean
        get() = status == OfflineDownloadStatus.PAUSED
}

data class OfflineDownloadRequest(
    val episodeId: EpisodeId,
    val releaseId: ReleaseId,
    val releaseTitle: String,
    val releasePoster: String?,
    val episodeTitle: String,
    val quality: PlayerQuality,
    val sourceUrl: String,
    val embedLink: String? = null,
    val qualityLabel: String? = null,
    /** Название озвучки (перевода), в котором скачивается серия. */
    val voiceTitle: String? = null,
    /** Карточка Kodik-тайтла, из которой скачивается серия. */
    val kodikTitle: OfflineKodikTitle? = null,
)

@JsonClass(generateAdapter = true)
data class OfflineDownloadDb(
    @Json(name = "episodeId") val episodeId: String,
    @Json(name = "releaseId") val releaseId: Int,
    @Json(name = "releaseTitle") val releaseTitle: String,
    @Json(name = "releasePoster") val releasePoster: String?,
    @Json(name = "episodeTitle") val episodeTitle: String,
    @Json(name = "quality") val quality: String,
    @Json(name = "sourceUrl") val sourceUrl: String,
    @Json(name = "status") val status: String,
    @Json(name = "progress") val progress: Int,
    @Json(name = "bytesDownloaded") val bytesDownloaded: Long,
    @Json(name = "bytesTotal") val bytesTotal: Long,
    @Json(name = "error") val error: String?,
    @Json(name = "playlistFile") val playlistFile: String?,
    @Json(name = "createdAt") val createdAt: Long,
    @Json(name = "embedLink") val embedLink: String? = null,
    @Json(name = "qualityLabel") val qualityLabel: String? = null,
    @Json(name = "autoResume") val autoResume: Boolean = false,
    @Json(name = "voiceTitle") val voiceTitle: String? = null,
    @Json(name = "kodikTitle") val kodikTitle: OfflineKodikTitleDb? = null,
)

@JsonClass(generateAdapter = true)
data class OfflineKodikTitleDb(
    @Json(name = "id") val id: String? = null,
    @Json(name = "shikimoriId") val shikimoriId: String? = null,
    @Json(name = "kinopoiskId") val kinopoiskId: String? = null,
    @Json(name = "titleOrig") val titleOrig: String? = null,
    @Json(name = "year") val year: Int? = null,
    @Json(name = "title") val title: String? = null,
)

interface OfflineDownloadStorage {
    fun load(): List<OfflineDownload>
    fun save(downloads: List<OfflineDownload>)
}

/**
 * Хранилище записей о загрузках поверх Moshi. Сырые чтение/запись строки
 * передаются лямбдами, чтобы не завязываться на SharedPreferences и
 * покрывать сериализацию JVM-тестами.
 */
class MoshiOfflineDownloadStorage constructor(
    moshi: Moshi,
    private val readRaw: () -> String?,
    private val writeRaw: (String) -> Unit,
) : OfflineDownloadStorage {

    private val adapter by lazy {
        val type = Types.newParameterizedType(List::class.java, OfflineDownloadDb::class.java)
        moshi.adapter<List<OfflineDownloadDb>>(type)
    }

    @Synchronized
    override fun load(): List<OfflineDownload> {
        val raw = readRaw() ?: return emptyList()
        val items = runCatching { adapter.fromJson(raw) }.getOrNull() ?: return emptyList()
        return items.mapNotNull { it.toDomain() }
    }

    @Synchronized
    override fun save(downloads: List<OfflineDownload>) {
        writeRaw(adapter.toJson(downloads.map { it.toDb() }))
    }

    private fun OfflineDownload.toDb(): OfflineDownloadDb = OfflineDownloadDb(
        episodeId = episodeId.id,
        releaseId = releaseId.id,
        releaseTitle = releaseTitle,
        releasePoster = releasePoster,
        episodeTitle = episodeTitle,
        quality = quality.name,
        sourceUrl = sourceUrl,
        status = status.name,
        progress = progress,
        bytesDownloaded = bytesDownloaded,
        bytesTotal = bytesTotal,
        error = error,
        playlistFile = playlistFile,
        createdAt = createdAt,
        embedLink = embedLink,
        qualityLabel = qualityLabel,
        autoResume = autoResume,
        voiceTitle = voiceTitle,
        kodikTitle = kodikTitle?.toDb(),
    )

    private fun OfflineDownloadDb.toDomain(): OfflineDownload? {
        if (episodeId.isBlank() || sourceUrl.isBlank()) return null
        val qualityValue = runCatching { PlayerQuality.valueOf(quality) }.getOrNull()
            ?: return null
        val statusValue = runCatching { OfflineDownloadStatus.valueOf(status) }.getOrNull()
            ?: OfflineDownloadStatus.FAILED
        return OfflineDownload(
            episodeId = EpisodeId(episodeId, ReleaseId(releaseId)),
            releaseId = ReleaseId(releaseId),
            releaseTitle = releaseTitle,
            releasePoster = releasePoster,
            episodeTitle = episodeTitle,
            quality = qualityValue,
            sourceUrl = sourceUrl,
            status = statusValue,
            progress = progress.coerceIn(0, 100),
            bytesDownloaded = bytesDownloaded.coerceAtLeast(0L),
            bytesTotal = bytesTotal.coerceAtLeast(0L),
            error = error,
            playlistFile = playlistFile,
            createdAt = createdAt,
            embedLink = embedLink,
            qualityLabel = qualityLabel,
            autoResume = autoResume,
            voiceTitle = voiceTitle,
            kodikTitle = kodikTitle?.toDomain(),
        )
    }

    private fun OfflineKodikTitle.toDb(): OfflineKodikTitleDb = OfflineKodikTitleDb(
        id = id,
        shikimoriId = shikimoriId,
        kinopoiskId = kinopoiskId,
        titleOrig = titleOrig,
        year = year,
        title = title,
    )

    private fun OfflineKodikTitleDb.toDomain(): OfflineKodikTitle = OfflineKodikTitle(
        id = id,
        shikimoriId = shikimoriId,
        kinopoiskId = kinopoiskId,
        titleOrig = titleOrig,
        year = year,
        title = title,
    )
}
