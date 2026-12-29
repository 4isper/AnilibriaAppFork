package ru.radiationx.anilibria.common

import android.content.Context
import io.mockk.mockk
import org.junit.Assert.assertEquals
import org.junit.Assert.assertThrows
import org.junit.Test
import ru.radiationx.data.entity.domain.feed.FeedItem
import ru.radiationx.data.entity.domain.release.Episode
import ru.radiationx.data.entity.domain.release.QualityInfo
import ru.radiationx.data.entity.domain.types.EpisodeId
import ru.radiationx.data.entity.domain.types.FeedId
import ru.radiationx.data.entity.domain.types.ReleaseId
import ru.radiationx.anilibria.testutil.tvRelease

class CardsDataConverterTest {

    private val context = mockk<Context>(relaxed = true)
    private val converter = CardsDataConverter(context)

    @Test
    fun `release maps title and description parts`() {
        val release = tvRelease(
            id = 5,
            title = "Наруто",
            year = "2002",
            season = "Осень",
            series = "1-220",
            genres = listOf("экшен", "приключения"),
            torrentUpdate = 0,
            poster = "//poster/5",
        )

        val card = converter.toCard(release)

        assertEquals("Наруто", card.title)
        assertEquals("2002 Осень • Экшен • Серии: 1-220", card.description)
        assertEquals("//poster/5", card.image)
        assertEquals(LibriaCard.Type.Release(ReleaseId(5)), card.type)
        assertEquals(LibriaCard.Type.Release(ReleaseId(5)).hashCode(), card.getId())
    }

    @Test
    fun `release with null fields uses fallbacks`() {
        val release = tvRelease(
            id = 6,
            title = "",
            titleEng = "",
            year = null,
            season = null,
            series = null,
            genres = emptyList(),
            poster = null,
        ).copy(names = emptyList())

        val card = converter.toCard(release)

        assertEquals("", card.title)
        assertEquals("  • Серии: Не доступно", card.description)
        assertEquals("", card.image)
        assertEquals(LibriaCard.Type.Release(ReleaseId(6)), card.type)
    }

    @Test
    fun `episodes do not affect card conversion`() {
        val release = tvRelease(
            id = 7,
            title = "С эпизодами",
            genres = listOf("драма"),
            episodes = listOf(
                Episode(
                    id = EpisodeId("1", ReleaseId(7)),
                    title = "Серия 1",
                    qualityInfo = QualityInfo("//sd", "//hd", null),
                    updatedAt = null,
                    skips = null,
                )
            ),
        )
        val card = converter.toCard(release)
        assertEquals("С эпизодами", card.title)
        assertEquals("2020 Весна • Драма • Серии: 1-12", card.description)
    }

    @Test
    fun `feed item with release maps release card`() {
        val release = tvRelease(id = 8, title = "Лента")
        val feed = FeedItem(
            id = FeedId(ReleaseId(8), null),
            release = release,
            youtube = null,
        )

        val card = converter.toCard(feed)

        assertEquals("Лента", card.title)
        assertEquals(LibriaCard.Type.Release(ReleaseId(8)), card.type)
    }

    @Test
    fun `feed item without release or youtube throws`() {
        val feed = FeedItem(FeedId(null, null), null, null)
        assertThrows(RuntimeException::class.java) {
            converter.toCard(feed)
        }
    }

    @Test
    fun `card ids are derived from content`() {
        val releaseType = LibriaCard.Type.Release(ReleaseId(1))
        assertEquals(releaseType.hashCode(), LibriaCard("t", "d", "i", releaseType).getId())
        val youtubeType = LibriaCard.Type.Youtube("https://youtu.be/1")
        assertEquals(youtubeType.hashCode(), LibriaCard("t", "d", "i", youtubeType).getId())
        assertEquals("Загрузить еще".hashCode(), LinkCard("Загрузить еще").getId())
        assertEquals("Ошибка".hashCode(), LoadingCard("Ошибка", "desc", isError = true).getId())
    }
}
