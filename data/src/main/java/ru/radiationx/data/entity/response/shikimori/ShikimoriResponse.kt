package ru.radiationx.data.entity.response.shikimori

import com.squareup.moshi.Json
import com.squareup.moshi.JsonClass

/**
 * Ответ Shikimori API `GET /api/animes/{id}` (нужен только для обогащения
 * метаданных Kodik-тайтлов, поэтому описаны лишь используемые поля).
 */
@JsonClass(generateAdapter = true)
data class ShikimoriAnimeResponse(
    @Json(name = "id") val id: Int?,
    @Json(name = "name") val name: String?,
    @Json(name = "russian") val russian: String?,
    @Json(name = "image") val image: ShikimoriImageResponse?,
    @Json(name = "kind") val kind: String?,
    @Json(name = "score") val score: String?,
    @Json(name = "status") val status: String?,
    @Json(name = "episodes") val episodes: Int?,
    @Json(name = "episodes_aired") val episodesAired: Int?,
    @Json(name = "aired_on") val airedOn: String?,
    @Json(name = "released_on") val releasedOn: String?,
    @Json(name = "rating") val rating: String?,
    @Json(name = "description") val description: String?,
    @Json(name = "genres") val genres: List<ShikimoriGenreResponse>?,
    @Json(name = "studios") val studios: List<ShikimoriStudioResponse>?,
)

@JsonClass(generateAdapter = true)
data class ShikimoriImageResponse(
    @Json(name = "original") val original: String?,
    @Json(name = "preview") val preview: String?,
)

@JsonClass(generateAdapter = true)
data class ShikimoriGenreResponse(
    @Json(name = "id") val id: Int?,
    @Json(name = "name") val name: String?,
    @Json(name = "russian") val russian: String?,
    @Json(name = "kind") val kind: String?,
)

@JsonClass(generateAdapter = true)
data class ShikimoriStudioResponse(
    @Json(name = "id") val id: Int?,
    @Json(name = "name") val name: String?,
    @Json(name = "filtered_name") val filteredName: String?,
    @Json(name = "real") val real: Boolean?,
    @Json(name = "image") val image: String?,
)
