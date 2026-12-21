package ru.radiationx.data.kodik

import com.squareup.moshi.Moshi
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import ru.radiationx.data.entity.domain.kodik.KodikRelease
import ru.radiationx.data.entity.mapper.applyShikimoriMeta
import ru.radiationx.data.entity.mapper.toDomainPage
import ru.radiationx.data.entity.mapper.toMeta
import ru.radiationx.data.entity.response.kodik.KodikErrorResponse
import ru.radiationx.data.entity.response.kodik.KodikSeasonsAdapter
import ru.radiationx.data.entity.response.kodik.KodikSearchResponse
import ru.radiationx.data.entity.response.shikimori.ShikimoriAnimeResponse

class KodikParsingTest {

    private val moshi = Moshi.Builder().add(KodikSeasonsAdapter()).build()
    private val searchAdapter = moshi.adapter(KodikSearchResponse::class.java)
    private val errorAdapter = moshi.adapter(KodikErrorResponse::class.java)
    private val shikimoriAdapter = moshi.adapter(ShikimoriAnimeResponse::class.java)

    private val searchJson = """
        {
          "time": "3ms",
          "total": 2,
          "prev_page": null,
          "next_page": "https://kodik-api.com/search?token=t&next_page=2",
          "results": [
            {
              "id": "serial-45534",
              "type": "anime-serial",
              "link": "//kodik.info/serial/45534/d8619e900d122ea8eff8b55891b09bac/720p",
              "title": "Киберпанк: Бегущие по краю",
              "title_orig": "Cyberpunk: Edgerunners",
              "year": 2022,
              "shikimori_id": "42310",
              "kinopoisk_id": "2000102",
              "translation": {"id": 610, "title": "AniLibria.TV", "type": "voice"},
              "quality": "WEB-DLRip 720p",
              "last_season": 1,
              "last_episode": 10,
              "episodes_count": 10,
              "blocked_countries": [],
              "material_data": {
                "description": "<p>Описание</p>",
                "poster_url": "//i.kodik.biz/poster.jpg",
                "genres": ["фантастика"],
                "anime_genres": ["Фантастика", "Экшен"],
                "shikimori_rating": 8.46,
                "minimal_age": 17,
                "anime_kind": "tv",
                "anime_studios": ["Studio Trigger"]
              },
              "seasons": {
                "1": {
                  "link": "//kodik.info/serial/45534/d8619e900d122ea8eff8b55891b09bac/720p",
                  "episodes": {
                    "2": {"link": "//kodik.info/seria/104981223/hash2/720p", "title": "Серия 2"},
                    "1": "//kodik.info/seria/104981222/hash1/720p"
                  }
                }
              }
            },
            {
              "id": "movie-100",
              "type": "anime",
              "link": "//kodik.info/video/100/abcdef/720p",
              "title": "Фильм",
              "title_orig": "Movie",
              "year": 2020,
              "translation": {"id": 611, "title": "AnimeVost", "type": "voice"},
              "quality": "WEB-DLRip",
              "blocked_countries": ["UA"]
            }
          ]
        }
    """.trimIndent()

    @Test
    fun `parses search response with seasons in both episode formats`() {
        val response = searchAdapter.fromJson(searchJson)
        assertNotNull(response)
        val page = response!!.toDomainPage()

        assertEquals(2, page.items.size)
        assertEquals("https://kodik-api.com/search?token=t&next_page=2", page.nextPage)
        assertEquals(2, page.total)

        val serial = page.items[0]
        assertEquals("serial-45534", serial.id)
        assertEquals("Киберпанк: Бегущие по краю", serial.title)
        assertEquals("Cyberpunk: Edgerunners", serial.titleOrig)
        assertEquals(2022, serial.year)
        assertEquals("AniLibria.TV", serial.translation?.title)
        assertEquals(610, serial.translation?.id)
        assertEquals("https://kodik.info/serial/45534/d8619e900d122ea8eff8b55891b09bac/720p", serial.link)
        assertEquals("https://i.kodik.biz/poster.jpg", serial.poster)
        assertEquals("<p>Описание</p>", serial.description)
        assertEquals(listOf("Фантастика", "Экшен"), serial.genres)
        assertEquals(8.46, serial.rating!!, 0.0001)
        assertEquals("17+", serial.ageRating)
        assertEquals(listOf("Studio Trigger"), serial.studios)
        assertTrue(serial.isSeries)

        assertEquals(1, serial.seasons.size)
        val season = serial.seasons.first()
        assertEquals(1, season.number)
        assertEquals(listOf("1", "2"), season.episodes.map { it.number })
        assertEquals("https://kodik.info/seria/104981222/hash1/720p", season.episodes[0].link)
        assertNull(season.episodes[0].title)
        assertEquals("https://kodik.info/seria/104981223/hash2/720p", season.episodes[1].link)
        assertEquals("Серия 2", season.episodes[1].title)
        assertEquals(2, serial.episodes.size)
        assertEquals("https://kodik.info/seria/104981222/hash1/720p", serial.firstPlayableLink)

        val movie = page.items[1]
        assertEquals("anime", movie.type)
        assertEquals("https://kodik.info/video/100/abcdef/720p", movie.link)
        assertFalse(movie.isSeries)
        assertTrue(movie.episodes.isEmpty())
        assertEquals("https://kodik.info/video/100/abcdef/720p", movie.firstPlayableLink)
        assertEquals("AnimeVost", movie.translationTitle)
    }

    @Test
    fun `parses error response`() {
        val response = searchAdapter.fromJson("""{"error":"Отсутствует или неверный токен"}""")
        assertNotNull(response)
        assertEquals("Отсутствует или неверный токен", response!!.error)
        assertNull(response.results)
        assertTrue(response.toDomainPage().items.isEmpty())

        val error = errorAdapter.fromJson("""{"error":"Что-то пошло не так"}""")
        assertEquals("Что-то пошло не так", error?.error)
    }

    @Test
    fun `seasons adapter survives empty and null values`() {
        val response = searchAdapter.fromJson(
            """{"results":[{"id":"x","type":"anime-serial","link":"//kodik.info/serial/1/h/720p","seasons":null}]}"""
        )
        val page = response!!.toDomainPage()
        assertEquals(1, page.items.size)
        assertTrue(page.items.first().seasons.isEmpty())

        val empty = searchAdapter.fromJson(
            """{"results":[{"id":"x","type":"anime-serial","link":"//kodik.info/serial/1/h/720p","seasons":{"1":{"episodes":{}}}}]}"""
        )
        assertTrue(empty!!.toDomainPage().items.first().episodes.isEmpty())
    }

    @Test
    fun `maps shikimori metadata and strips bbcode`() {
        val json = """
            {
              "id": 5114,
              "name": "Fullmetal Alchemist: Brotherhood",
              "russian": "Стальной алхимик: Братство",
              "image": {"original": "/system/animes/original/5114.jpg", "preview": "/system/animes/preview/5114.jpg"},
              "kind": "tv",
              "score": "9.16",
              "status": "released",
              "episodes": 64,
              "aired_on": "2009-04-05",
              "description": "[character=11]Эдвард[/character] и [url=/anime/z1]Альфонс[/url] ищут философский камень.\n\nВторая строка.",
              "genres": [
                {"id": 1, "name": "Action", "russian": "Экшен", "kind": "genre"},
                {"id": 2, "name": "Adventure", "russian": null, "kind": "genre"}
              ],
              "studios": [
                {"id": 1, "name": "Bones", "filtered_name": "bones", "real": true, "image": null},
                {"id": 2, "name": "Fake", "filtered_name": "fake", "real": false, "image": null}
              ]
            }
        """.trimIndent()
        val response = shikimoriAdapter.fromJson(json)!!
        val meta = response.toMeta("https://shikimori.one")

        assertEquals("https://shikimori.one/system/animes/original/5114.jpg", meta.poster)
        assertEquals(9.16, meta.rating!!, 0.0001)
        assertEquals(2009, meta.year)
        assertEquals(64, meta.episodesCount)
        assertEquals("tv", meta.kind)
        assertEquals("released", meta.status)
        assertEquals(listOf("Экшен", "Adventure"), meta.genres)
        assertEquals(listOf("Bones"), meta.studios)
        assertEquals(
            "Эдвард и Альфонс ищут философский камень.<br><br>Вторая строка.",
            meta.description,
        )
    }

    @Test
    fun `applies shikimori metadata with fallback to kodik data`() {
        val kodik: KodikRelease = searchAdapter.fromJson(searchJson)!!.toDomainPage().items.first()
        val meta = shikimoriAdapter.fromJson(
            """{"score":"8.0","episodes":12,"image":{"preview":"/img.jpg"},"genres":[{"russian":"Драма"}]}"""
        )!!.toMeta("https://shikimori.me")

        val merged = listOf(kodik).applyShikimoriMeta(meta).single()
        assertEquals("https://shikimori.me/img.jpg", merged.poster)
        assertEquals(8.0, merged.rating!!, 0.0001)
        assertEquals(12, merged.episodesCount)
        assertEquals(listOf("Драма"), merged.genres)
        // Описание и год Shikimori не заданы — остаются данные Kodik
        assertEquals("<p>Описание</p>", merged.description)
        assertEquals(2022, merged.year)

        val untouched = listOf(kodik).applyShikimoriMeta(null).single()
        assertEquals(kodik, untouched)
    }
}
