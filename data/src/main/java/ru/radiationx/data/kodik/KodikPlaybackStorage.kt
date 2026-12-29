package ru.radiationx.data.kodik

import com.squareup.moshi.Moshi
import com.squareup.moshi.Types
import com.squareup.moshi.JsonClass
import com.squareup.moshi.Json
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import ru.radiationx.data.entity.domain.types.EpisodeId

/** Позиция просмотра серии Kodik (вне истории AniLiberty). */
@JsonClass(generateAdapter = true)
data class KodikPlaybackPosition(
    @Json(name = "position") val positionMs: Long = 0L,
    @Json(name = "duration") val durationMs: Long = 0L,
    /**
     * Серия просмотрена: позиция хотя бы раз сохранялась либо серия досмотрена
     * до конца (тогда [positionMs] сброшена в 0, чтобы следующий запуск был с начала).
     */
    @Json(name = "viewed") val viewed: Boolean = false,
)

/** Хранилище позиций просмотра Kodik-серий: «продолжить с места». */
interface KodikPlaybackStorage {
    fun get(episodeId: EpisodeId): KodikPlaybackPosition?

    fun save(episodeId: EpisodeId, position: KodikPlaybackPosition)

    fun remove(episodeId: EpisodeId)

    /**
     * Все сохранённые позиции (ключ — `EpisodeId.id`) с реактивными обновлениями:
     * экраны релиза и «Загрузок» перерисовывают отметки просмотра без перезапуска.
     */
    fun observe(): Flow<Map<String, KodikPlaybackPosition>>
}

class MoshiKodikPlaybackStorage(
    moshi: Moshi,
    private val readRaw: () -> String?,
    private val writeRaw: (String?) -> Unit,
) : KodikPlaybackStorage {

    private val adapter = moshi.adapter<Map<String, KodikPlaybackPosition>>(
        Types.newParameterizedType(Map::class.java, String::class.java, KodikPlaybackPosition::class.java)
    )

    private val positions = MutableStateFlow(loadFromRaw())

    override fun get(episodeId: EpisodeId): KodikPlaybackPosition? = positions.value[episodeId.id]

    override fun observe(): Flow<Map<String, KodikPlaybackPosition>> = positions.asStateFlow()

    override fun save(episodeId: EpisodeId, position: KodikPlaybackPosition) {
        positions.update { it + (episodeId.id to position) }
        persist()
    }

    override fun remove(episodeId: EpisodeId) {
        if (!positions.value.containsKey(episodeId.id)) return
        positions.update { it - episodeId.id }
        persist()
    }

    private fun loadFromRaw(): Map<String, KodikPlaybackPosition> {
        val raw = readRaw()
        if (raw.isNullOrBlank()) return emptyMap()
        return runCatching { adapter.fromJson(raw) }
            .getOrNull()
            ?.filterKeys { it.isNotBlank() }
            ?: emptyMap()
    }

    private fun persist() {
        try {
            writeRaw(adapter.toJson(positions.value))
        } catch (_: Exception) {
        }
    }
}
