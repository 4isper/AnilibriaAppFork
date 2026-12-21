package ru.radiationx.data.entity.response.kodik

import com.squareup.moshi.FromJson
import com.squareup.moshi.Json
import com.squareup.moshi.JsonClass
import com.squareup.moshi.JsonReader
import com.squareup.moshi.JsonWriter
import com.squareup.moshi.ToJson

@JsonClass(generateAdapter = true)
data class KodikSearchResponse(
    @Json(name = "time") val time: String?,
    @Json(name = "total") val total: Int?,
    @Json(name = "prev_page") val prevPage: String?,
    @Json(name = "next_page") val nextPage: String?,
    @Json(name = "results") val results: List<KodikItemResponse>?,
    @Json(name = "error") val error: String?,
)

@JsonClass(generateAdapter = true)
data class KodikErrorResponse(
    @Json(name = "error") val error: String?,
)

/** Файл `kdk_tokns/tokens.json` из репозитория AnimeParsers (поля, которые нам нужны). */
@JsonClass(generateAdapter = true)
data class KodikTokensResponse(
    @Json(name = "stable") val stable: List<KodikTokenEntry>?,
    @Json(name = "unstable") val unstable: List<KodikTokenEntry>?,
    @Json(name = "legacy") val legacy: List<KodikTokenEntry>?,
)

@JsonClass(generateAdapter = true)
data class KodikTokenEntry(
    @Json(name = "tokn") val tokn: String?,
)

/** Параметры страницы плеера Kodik (`var urlParams = '{...}';`). */
@JsonClass(generateAdapter = true)
data class KodikUrlParams(
    @Json(name = "d") val d: String?,
    @Json(name = "d_sign") val dSign: String?,
    @Json(name = "pd") val pd: String?,
    @Json(name = "pd_sign") val pdSign: String?,
    @Json(name = "ref_sign") val refSign: String?,
)

/** Ответ POST-запроса endpoint'а плеера Kodik (`/ftor`). */
@JsonClass(generateAdapter = true)
data class KodikPlayerLinksResponse(
    @Json(name = "links") val links: Map<String, List<KodikPlayerLinkItem>>?,
    @Json(name = "default") val defaultQuality: Int?,
)

@JsonClass(generateAdapter = true)
data class KodikPlayerLinkItem(
    @Json(name = "src") val src: String?,
    @Json(name = "type") val type: String?,
)

@JsonClass(generateAdapter = true)
data class KodikItemResponse(
    @Json(name = "id") val id: String?,
    @Json(name = "type") val type: String?,
    @Json(name = "link") val link: String?,
    @Json(name = "title") val title: String?,
    @Json(name = "title_orig") val titleOrig: String?,
    @Json(name = "other_title") val otherTitle: String?,
    @Json(name = "year") val year: Int?,
    @Json(name = "translation") val translation: KodikTranslationResponse?,
    @Json(name = "quality") val quality: String?,
    @Json(name = "shikimori_id") val shikimoriId: String?,
    @Json(name = "kinopoisk_id") val kinopoiskId: String?,
    @Json(name = "imdb_id") val imdbId: String?,
    @Json(name = "last_season") val lastSeason: Int?,
    @Json(name = "last_episode") val lastEpisode: Int?,
    @Json(name = "episodes_count") val episodesCount: Int?,
    @Json(name = "blocked_countries") val blockedCountries: List<String>?,
    @Json(name = "material_data") val materialData: KodikMaterialDataResponse?,
    @Json(name = "seasons") val seasons: KodikSeasonsResponse?,
    @Json(name = "screenshots") val screenshots: List<String>?,
)

@JsonClass(generateAdapter = true)
data class KodikTranslationResponse(
    @Json(name = "id") val id: Int?,
    @Json(name = "title") val title: String?,
    @Json(name = "type") val type: String?,
)

@JsonClass(generateAdapter = true)
data class KodikMaterialDataResponse(
    @Json(name = "title") val title: String?,
    @Json(name = "anime_title") val animeTitle: String?,
    @Json(name = "title_en") val titleEn: String?,
    @Json(name = "other_titles") val otherTitles: List<String>?,
    @Json(name = "description") val description: String?,
    @Json(name = "anime_description") val animeDescription: String?,
    @Json(name = "poster_url") val posterUrl: String?,
    @Json(name = "year") val year: Int?,
    @Json(name = "genres") val genres: List<String>?,
    @Json(name = "anime_genres") val animeGenres: List<String>?,
    @Json(name = "all_genres") val allGenres: List<String>?,
    @Json(name = "shikimori_rating") val shikimoriRating: Double?,
    @Json(name = "kinopoisk_rating") val kinopoiskRating: Double?,
    @Json(name = "imdb_rating") val imdbRating: Double?,
    @Json(name = "minimal_age") val minimalAge: Int?,
    @Json(name = "rating_mpaa") val ratingMpaa: String?,
    @Json(name = "duration") val duration: Int?,
    @Json(name = "episodes_total") val episodesTotal: Int?,
    @Json(name = "anime_kind") val animeKind: String?,
    @Json(name = "anime_status") val animeStatus: String?,
    @Json(name = "anime_studios") val animeStudios: List<String>?,
)

/**
 * Обёртка над полем `seasons` ответа Kodik. Эпизоды в JSON приходят либо
 * строкой-ссылкой, либо объектом `{ "link": "...", "title": "..." }`,
 * поэтому карта разбирается вручную адаптером [KodikSeasonsAdapter].
 */
class KodikSeasonsResponse(
    val seasons: Map<String, KodikSeasonResponse>,
)

data class KodikSeasonResponse(
    val title: String?,
    val link: String?,
    val episodes: Map<String, KodikEpisodeResponse>,
)

data class KodikEpisodeResponse(
    val link: String?,
    val title: String?,
)

class KodikSeasonsAdapter {

    @FromJson
    fun fromJson(reader: JsonReader): KodikSeasonsResponse {
        if (reader.peek() == JsonReader.Token.NULL) {
            reader.nextNull<Unit>()
            return KodikSeasonsResponse(emptyMap())
        }
        val seasons = linkedMapOf<String, KodikSeasonResponse>()
        reader.beginObject()
        while (reader.hasNext()) {
            val seasonKey = reader.nextName()
            if (reader.peek() == JsonReader.Token.NULL) {
                reader.nextNull<Unit>()
                continue
            }
            seasons[seasonKey] = readSeason(reader)
        }
        reader.endObject()
        return KodikSeasonsResponse(seasons)
    }

    private fun readSeason(reader: JsonReader): KodikSeasonResponse {
        var link: String? = null
        var title: String? = null
        val episodes = linkedMapOf<String, KodikEpisodeResponse>()
        reader.beginObject()
        while (reader.hasNext()) {
            when (reader.nextName()) {
                "link" -> link = reader.stringOrNull()
                "title" -> title = reader.stringOrNull()
                "episodes" -> readEpisodes(reader, episodes)
                else -> reader.skipValue()
            }
        }
        reader.endObject()
        return KodikSeasonResponse(title = title, link = link, episodes = episodes)
    }

    private fun readEpisodes(reader: JsonReader, target: MutableMap<String, KodikEpisodeResponse>) {
        if (reader.peek() == JsonReader.Token.NULL) {
            reader.nextNull<Unit>()
            return
        }
        reader.beginObject()
        while (reader.hasNext()) {
            val episodeKey = reader.nextName()
            target[episodeKey] = readEpisode(reader)
        }
        reader.endObject()
    }

    private fun readEpisode(reader: JsonReader): KodikEpisodeResponse {
        return when (reader.peek()) {
            JsonReader.Token.STRING -> KodikEpisodeResponse(link = reader.nextString(), title = null)
            JsonReader.Token.NULL -> {
                reader.nextNull<Unit>()
                KodikEpisodeResponse(link = null, title = null)
            }

            JsonReader.Token.BEGIN_OBJECT -> {
                var link: String? = null
                var title: String? = null
                reader.beginObject()
                while (reader.hasNext()) {
                    when (reader.nextName()) {
                        "link" -> link = reader.stringOrNull()
                        "title" -> title = reader.stringOrNull()
                        else -> reader.skipValue()
                    }
                }
                reader.endObject()
                KodikEpisodeResponse(link = link, title = title)
            }

            else -> {
                reader.skipValue()
                KodikEpisodeResponse(link = null, title = null)
            }
        }
    }

    private fun JsonReader.stringOrNull(): String? {
        return when (peek()) {
            JsonReader.Token.NULL -> {
                nextNull<Unit>()
                null
            }

            else -> nextString()
        }
    }

    @ToJson
    fun toJson(writer: JsonWriter, value: KodikSeasonsResponse?) {
        if (value == null) {
            writer.nullValue()
            return
        }
        writer.beginObject()
        value.seasons.forEach { (seasonKey, season) ->
            writer.name(seasonKey)
            writer.beginObject()
            season.title?.let { writer.name("title").value(it) }
            season.link?.let { writer.name("link").value(it) }
            writer.name("episodes")
            writer.beginObject()
            season.episodes.forEach { (episodeKey, episode) ->
                writer.name(episodeKey)
                if (episode.title == null) {
                    writer.value(episode.link)
                } else {
                    writer.beginObject()
                    episode.link?.let { writer.name("link").value(it) }
                    writer.name("title").value(episode.title)
                    writer.endObject()
                }
            }
            writer.endObject()
            writer.endObject()
        }
        writer.endObject()
    }
}
