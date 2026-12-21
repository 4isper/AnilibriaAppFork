package ru.radiationx.data.entity.domain.kodik

import ru.radiationx.data.entity.domain.types.EpisodeId
import ru.radiationx.data.entity.domain.types.ReleaseId
import kotlin.math.abs

/**
 * Идентификаторы для нативного воспроизведения и офлайн-загрузок Kodik.
 * Настоящего релиза AniLiberty у Kodik-тайтлов нет, поэтому используются
 * отрицательные псевдо-id (реальные id AniLiberty положительные).
 */
object KodikPlayIds {

    /** Псевдо-релиз для одиночного воспроизведения без привязки к тайтлу. */
    const val STANDALONE_RELEASE_ID = -777001

    private const val DETAIL_BASE = 1000
    private const val DETAIL_RANGE = 500000

    /**
     * Детерминированный псевдо-релиз для тайтла из каталога Kodik:
     * по нему группируются загрузки на экране «Загрузки» и собирается офлайн-плейлист.
     */
    fun detailReleaseId(titleKey: String): ReleaseId {
        val key = titleKey.trim().lowercase()
        if (key.isEmpty()) return ReleaseId(STANDALONE_RELEASE_ID)
        return ReleaseId(-(DETAIL_BASE + abs(key.hashCode()) % DETAIL_RANGE))
    }

    /** Стабильный id серии Kodik по embed-ссылке в рамках релиза/тайтла. */
    fun episodeId(embedLink: String, releaseId: ReleaseId): EpisodeId {
        val link = embedLink.trim()
        return EpisodeId("kodik:${Integer.toHexString(link.hashCode())}", releaseId)
    }
}
