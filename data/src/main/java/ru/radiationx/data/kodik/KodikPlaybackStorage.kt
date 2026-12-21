package ru.radiationx.data.kodik

import com.squareup.moshi.Moshi
import com.squareup.moshi.Types
import com.squareup.moshi.JsonClass
import com.squareup.moshi.Json
import ru.radiationx.data.entity.domain.types.EpisodeId
import java.util.concurrent.ConcurrentHashMap

/** Позиция просмотра серии Kodik (вне истории AniLiberty). */
@JsonClass(generateAdapter = true)
data class KodikPlaybackPosition(
    @Json(name = "position") val positionMs: Long = 0L,
    @Json(name = "duration") val durationMs: Long = 0L,
)

/** Хранилище позиций просмотра Kodik-серий: «продолжить с места». */
interface KodikPlaybackStorage {
    fun get(episodeId: EpisodeId): KodikPlaybackPosition?

    fun save(episodeId: EpisodeId, position: KodikPlaybackPosition)

    fun remove(episodeId: EpisodeId)
}

class MoshiKodikPlaybackStorage(
    moshi: Moshi,
    private val readRaw: () -> String?,
    private val writeRaw: (String?) -> Unit,
) : KodikPlaybackStorage {

    private val adapter = moshi.adapter<Map<String, KodikPlaybackPosition>>(
        Types.newParameterizedType(Map::class.java, String::class.java, KodikPlaybackPosition::class.java)
    )

    private val cache = ConcurrentHashMap<String, KodikPlaybackPosition>()

    init {
        val raw = readRaw()
        if (!raw.isNullOrBlank()) {
            runCatching { adapter.fromJson(raw) }.getOrNull()?.let { loaded ->
                loaded.forEach { (key, value) ->
                    if (key.isNotBlank()) cache[key] = value
                }
            }
        }
    }

    override fun get(episodeId: EpisodeId): KodikPlaybackPosition? = cache[episodeId.id]

    override fun save(episodeId: EpisodeId, position: KodikPlaybackPosition) {
        cache[episodeId.id] = position
        persist()
    }

    override fun remove(episodeId: EpisodeId) {
        if (cache.remove(episodeId.id) != null) {
            persist()
        }
    }

    private fun persist() {
        runCatching { writeRaw(adapter.toJson(cache.toMap())) }
    }
}
