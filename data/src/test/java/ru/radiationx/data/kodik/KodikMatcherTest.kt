package ru.radiationx.data.kodik

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import ru.radiationx.data.entity.domain.kodik.KodikRelease
import ru.radiationx.data.entity.domain.kodik.KodikTranslation

class KodikMatcherTest {

    private fun release(
        title: String,
        titleOrig: String? = null,
        year: Int? = null,
        type: String? = "anime-serial",
        translationId: Int = 1,
        translationTitle: String = "Озвучка",
        quality: String? = "720p",
        shikimoriId: String? = null,
        poster: String? = null,
        description: String? = null,
        genres: List<String> = emptyList(),
    ) = KodikRelease(
        id = "serial-${titleOrig.hashCode()}",
        type = type,
        link = "https://kodik.info/serial/1/hash/720p",
        title = title,
        titleOrig = titleOrig,
        otherTitle = null,
        year = year,
        translation = KodikTranslation(translationId, translationTitle, "voice"),
        quality = quality,
        shikimoriId = shikimoriId,
        kinopoiskId = null,
        imdbId = null,
        episodesCount = 12,
        lastSeason = 1,
        lastEpisode = 12,
        poster = poster,
        description = description,
        genres = genres,
        rating = null,
        ageRating = null,
        kind = null,
        status = null,
        studios = emptyList(),
        seasons = emptyList(),
        episodes = emptyList(),
    )

    @Test
    fun `normalizes titles and builds query variants latin first`() {
        assertEquals("кошечка из сакурасо новая озвучка", KodikMatcher.normalizeTitle("Кошечка из Сакурасо — новая озвучка!"))
        assertEquals("ежик", KodikMatcher.normalizeTitle("Ежик"))

        val variants = KodikMatcher.titleQueryVariants(
            listOf("Кошечка из Сакурасо — новая озвучка", "Sakurasou no Pet na Kanojo")
        )
        assertEquals("Sakurasou no Pet na Kanojo", variants.first())
        assertTrue(variants.contains("Кошечка из Сакурасо"))
        assertTrue(variants.contains("Кошечка из Сакурасо — новая озвучка"))
    }

    @Test
    fun `detects anilibria translations`() {
        assertTrue(KodikMatcher.isAniLibriaTranslation("AniLibria.TV"))
        assertTrue(KodikMatcher.isAniLibriaTranslation("AniLiberty"))
        assertTrue(KodikMatcher.isAniLibriaTranslation("anilibria"))
        assertFalse(KodikMatcher.isAniLibriaTranslation("AnimeVost"))
        assertFalse(KodikMatcher.isAniLibriaTranslation(null))
    }

    @Test
    fun `selects same title translations filtering year duplicates and anilibria`() {
        val results = listOf(
            release("Кошечка из Сакурасо", "Sakurasou no Pet na Kanojo", 2012, translationId = 1, translationTitle = "AniLibria.TV", quality = "1080p", shikimoriId = "13785"),
            release("Кошечка из Сакурасо", "Sakurasou no Pet na Kanojo", 2012, translationId = 2, translationTitle = "AnimeVost", quality = "720p", shikimoriId = "13785"),
            release("Кошечка из Сакурасо", "Sakurasou no Pet na Kanojo", 2012, translationId = 2, translationTitle = "AnimeVost", quality = "1080p", shikimoriId = "13785"),
            release("Кошечка из Сакурасо", "Sakurasou no Pet na Kanojo", 2012, translationId = 3, translationTitle = "SuperVoice", quality = "480p", shikimoriId = "13785"),
            // Ремейк того же названия другим годом и другим shikimori_id
            release("Кошечка из Сакурасо", "Sakurasou no Pet na Kanojo", 2024, translationId = 4, translationTitle = "Ремейк", quality = "1080p", shikimoriId = "99999"),
            // Другой тайтл с похожим словом — не должен попасть
            release("Сакурасо", "Other Anime", 2012, translationId = 5, translationTitle = "Другая", quality = "720p", shikimoriId = "555"),
            // Не аниме-тип
            release("Кошечка из Сакурасо", "Sakurasou no Pet na Kanojo", 2012, type = "foreign-serial", translationId = 6, translationTitle = "Фильм", shikimoriId = "13785"),
        )

        val selected = KodikMatcher.selectTranslations(
            results = results,
            releaseNames = listOf("Кошечка из Сакурасо — новая озвучка", "Sakurasou no Pet na Kanojo"),
            releaseYear = 2012,
        )

        assertEquals(listOf("AnimeVost", "SuperVoice"), selected.map { it.translationTitle })
        // у AnimeVost выбран вариант 1080p
        assertEquals("1080p", selected.first { it.translationTitle == "AnimeVost" }.quality)
    }

    @Test
    fun `selects translations without year and dominant shikimori`() {
        val results = listOf(
            release("Наруто", "Naruto", 2002, translationId = 10, translationTitle = "Озвучка А", quality = "480p"),
            release("Наруто", "Naruto", 2002, translationId = 11, translationTitle = "Озвучка Б", quality = "720p"),
            release("Наруто: Ураганные хроники", "Naruto: Shippuuden", 2007, translationId = 12, translationTitle = "Озвучка В", quality = "720p"),
        )
        val selected = KodikMatcher.selectTranslations(results, listOf("Наруто"), null)
        assertEquals(listOf("Озвучка А", "Озвучка Б"), selected.map { it.translationTitle })

        // Только AniLibria — результат пустой
        val onlyAnilibria = listOf(
            release("Наруто", "Naruto", 2002, translationId = 10, translationTitle = "AniLibria"),
        )
        assertTrue(KodikMatcher.selectTranslations(onlyAnilibria, listOf("Наруто"), 2002).isEmpty())

        // Нет совпадений по названию
        assertTrue(KodikMatcher.selectTranslations(results, listOf("Совсем другое"), 2002).isEmpty())
    }

    @Test
    fun `groups catalog items by shikimori id preserving order and merging fields`() {
        val items = listOf(
            release("Тайтл", "Title", 2020, translationId = 1, translationTitle = "A", poster = null, description = null, shikimoriId = "100"),
            release("Другой", "Another", 2019, translationId = 2, translationTitle = "B", poster = "https://p/2.jpg", description = "desc2", genres = listOf("Драма"), shikimoriId = "200"),
            release("Тайтл", "Title", 2020, translationId = 3, translationTitle = "B", poster = "https://p/1.jpg", description = "desc1", genres = listOf("Экшен"), shikimoriId = "100"),
        )
        val grouped = KodikMatcher.groupForCatalog(items)
        assertEquals(2, grouped.size)

        val first = grouped[0]
        assertEquals("shikimori:100", first.key)
        assertEquals("https://p/1.jpg", first.poster)
        assertEquals("desc1", first.description)
        assertEquals(listOf("Экшен"), first.genres)
        assertEquals(listOf("A", "B"), first.translations.map { it.title })

        val second = grouped[1]
        assertEquals("shikimori:200", second.key)
        assertEquals(listOf("B"), second.translations.map { it.title })
    }
}
