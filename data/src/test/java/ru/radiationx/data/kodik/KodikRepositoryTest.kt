package ru.radiationx.data.kodik

import com.squareup.moshi.Moshi
import io.mockk.coEvery
import io.mockk.coVerify
import io.mockk.every
import io.mockk.mockk
import io.mockk.slot
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Assert.fail
import org.junit.Before
import org.junit.Test
import ru.radiationx.data.datasource.holders.AppPreference
import ru.radiationx.data.datasource.holders.PreferencesHolder
import ru.radiationx.data.datasource.remote.api.KodikApi
import ru.radiationx.data.datasource.remote.api.ShikimoriApi
import ru.radiationx.data.entity.domain.kodik.KodikApiException
import ru.radiationx.data.entity.domain.kodik.KodikStream
import ru.radiationx.data.entity.domain.kodik.KodikTokenMissingException
import ru.radiationx.data.entity.response.kodik.KodikSearchResponse
import ru.radiationx.data.entity.response.kodik.KodikSeasonsAdapter
import ru.radiationx.data.repository.KodikRepository
import ru.radiationx.data.testutil.FakeSharedPreferences

class KodikRepositoryTest {

    private val moshi = Moshi.Builder().add(KodikSeasonsAdapter()).build()
    private val responseAdapter = moshi.adapter(KodikSearchResponse::class.java)

    private val kodikApi = mockk<KodikApi>(relaxed = true)
    private val shikimoriApi = mockk<ShikimoriApi>(relaxed = true)
    private val preferences = mockk<PreferencesHolder>(relaxed = true)
    private val tokenSource = mockk<KodikTokenSource>(relaxed = true)
    private val streamResolver = mockk<KodikStreamResolver>(relaxed = true)

    private val sharedPreferences = FakeSharedPreferences()
    private val tokenPreference = AppPreference(
        key = "kodik_token",
        sharedPreferences = sharedPreferences,
        get = { key -> sharedPreferences.getString(key, null) ?: DEFAULT_TOKEN },
        set = { key, value -> sharedPreferences.edit().putString(key, value).apply() },
    )
    private lateinit var repository: KodikRepository

    @Before
    fun setUp() {
        every { tokenSource.defaults() } returns emptyList()
        every { preferences.kodikToken } returns tokenPreference
        repository = KodikRepository(
            kodikApi = kodikApi,
            shikimoriApi = shikimoriApi,
            preferencesHolder = preferences,
            tokenSource = tokenSource,
            streamResolver = streamResolver,
        )
    }

    private fun itemJson(
        id: String,
        title: String = "Тайтл",
        link: String = "//kodik.info/serial/$id",
        year: Int? = 2020,
        translationId: Int = 10,
        translationTitle: String = "AniDUB",
        poster: String? = "//img/$id.jpg",
        shikimoriId: String? = "123",
        quality: String? = "720p",
        titleOrig: String? = null,
    ): String = buildString {
        append("""{"id":"$id","type":"anime-serial","link":"$link","title":"$title","title_orig":${titleOrig?.let { "\"$it\"" } ?: "null"},"other_title":null,"year":$year,"translation":{"id":$translationId,"title":"$translationTitle","type":"voice"},"quality":${quality?.let { "\"$it\"" } ?: "null"},"shikimori_id":${shikimoriId?.let { "\"$it\"" } ?: "null"},"kinopoisk_id":null,"imdb_id":null,"last_season":null,"last_episode":null,"episodes_count":12,"blocked_countries":null,"material_data":{"poster_url":${poster?.let { "\"$it\"" } ?: "null"}},"screenshots":null}""")
    }

    private fun searchResponse(
        items: List<String>,
        nextPage: String? = null,
        error: String? = null,
    ): KodikSearchResponse {
        val raw = buildString {
            append("""{"time":"0.01","total":${items.size},"prev_page":null,"next_page":${nextPage?.let { "\"$it\"" } ?: "null"},"results":[${items.joinToString(",")}],"error":${error?.let { "\"$it\"" } ?: "null"}}""")
        }
        return responseAdapter.fromJson(raw) ?: error("bad json: $raw")
    }

    @Test
    fun `hasToken and observeToken read preference or default token source`() = runBlocking {
        assertTrue(repository.hasToken())
        assertEquals(DEFAULT_TOKEN, repository.observeToken().first())
        assertTrue(repository.observeTokenAvailable().first())

        sharedPreferences.edit().putString("kodik_token", "").apply()
        assertFalse(repository.hasToken())
        assertFalse(repository.observeTokenAvailable().first())
        assertEquals("", repository.observeToken().first())
    }

    @Test
    fun `catalog loads fresh titles via list, maps page and caches result`() = runBlocking {
        val paramsSlot = slot<Map<String, String>>()
        coEvery { kodikApi.list(DEFAULT_TOKEN, capture(paramsSlot), null) } returns
            searchResponse(listOf(itemJson("serial-1")), nextPage = "https://kodik-api.com/list?token=old&page=2")

        val page = repository.catalog("")
        assertEquals(1, page.items.size)
        val release = page.items.single()
        assertEquals("https://kodik.info/serial/serial-1", release.link)
        assertEquals("Тайтл", release.title)
        assertEquals(2020, release.year)
        assertEquals("AniDUB", release.translationTitle)
        assertEquals("https://img/serial-1.jpg", release.poster)
        assertEquals("720p", release.quality)
        assertEquals("https://kodik-api.com/list?token=old&page=2", page.nextPage)
        assertEquals("updated_at", paramsSlot.captured["sort"])
        assertEquals("desc", paramsSlot.captured["order"])
        assertEquals("40", paramsSlot.captured["limit"])

        // повторный запрос берётся из кэша
        val cached = repository.catalog("")
        assertEquals(page, cached)
        coVerify(exactly = 1) { kodikApi.list(DEFAULT_TOKEN, any(), null) }

        // force обновляет
        coEvery { kodikApi.list(DEFAULT_TOKEN, any(), null) } returns searchResponse(emptyList())
        assertEquals(0, repository.catalog("", force = true).items.size)
        coVerify(exactly = 2) { kodikApi.list(DEFAULT_TOKEN, any(), null) }
    }

    @Test
    fun `catalog search substitutes token in next page and caches per query`() = runBlocking {
        val paramsSlot = slot<Map<String, String>>()
        val pageSlot = slot<String>()
        coEvery { kodikApi.search(DEFAULT_TOKEN, capture(paramsSlot), capture(pageSlot)) } returns
            searchResponse(listOf(itemJson("serial-7", title = "Naruto")), nextPage = "next-2")

        val page = repository.catalog(" Naruto ", nextPage = "https://kodik-api.com/search?token=old&page=2")
        assertEquals("Naruto", page.items.single().title)
        assertEquals("Naruto", paramsSlot.captured["title"])
        assertEquals("100", paramsSlot.captured["limit"])
        assertEquals("https://kodik-api.com/search?token=$DEFAULT_TOKEN&page=2", pageSlot.captured)

        repository.catalog("Naruto", nextPage = "https://kodik-api.com/search?token=old&page=2")
        coVerify(exactly = 1) { kodikApi.search(DEFAULT_TOKEN, any(), any()) }
    }

    @Test
    fun `api error response throws KodikApiException`() = runBlocking {
        coEvery { kodikApi.list(DEFAULT_TOKEN, any(), any()) } returns searchResponse(emptyList(), error = "invalid token")
        try {
            repository.catalog("")
            fail("expected exception")
        } catch (e: KodikApiException) {
            assertEquals("invalid token", e.message)
        }
    }

    @Test
    fun `missing token throws KodikTokenMissingException`() = runBlocking {
        sharedPreferences.edit().putString("kodik_token", "").apply()
        try {
            repository.catalog("")
            fail("expected exception")
        } catch (_: KodikTokenMissingException) {
            // ok
        }
    }

    @Test
    fun `token error recovers candidate token, saves it and retries request`() = runBlocking {
        sharedPreferences.edit().putString("kodik_token", "bad-token").apply()
        coEvery { kodikApi.list("bad-token", any(), any()) } throws KodikApiException("Неверный токен")
        coEvery { tokenSource.candidateTokens("bad-token") } returns listOf("fresh-token")
        coEvery { kodikApi.search("fresh-token", match { it["limit"] == "1" && it["title"] == "a" }, null) } returns
            searchResponse(emptyList())
        coEvery { kodikApi.list("fresh-token", any(), any()) } returns searchResponse(listOf(itemJson("serial-2")))

        val page = repository.catalog("")
        assertEquals("serial-2", page.items.single().id)
        assertEquals("fresh-token", tokenPreference.value)
        coVerify { kodikApi.list("fresh-token", any(), null) }
    }

    @Test
    fun `findTranslations returns cached matched translations and respects year`() = runBlocking {
        coEvery { kodikApi.search(DEFAULT_TOKEN, any(), null) } returns searchResponse(
            listOf(
                itemJson("s1", title = "Тайтл", year = 2020, translationId = 1, translationTitle = "AniDUB", poster = "//p1.jpg"),
                itemJson("s2", title = "Тайтл", year = 2019, translationId = 2, translationTitle = "AniLibria", poster = null),
            )
        )

        val result = repository.findTranslations(10289, listOf("Тайтл"), 2020)
        assertEquals(listOf("AniDUB"), result.map { it.translationTitle })

        val cached = repository.findTranslations(10289, listOf("Тайтл"), 2020)
        assertEquals(result, cached)
        coVerify(exactly = 1) { kodikApi.search(DEFAULT_TOKEN, any(), null) }
    }

    @Test
    fun `findTranslations returns empty without token`() = runBlocking {
        sharedPreferences.edit().putString("kodik_token", "").apply()
        assertTrue(repository.findTranslations(1, listOf("Тайтл"), null).isEmpty())
        coVerify(exactly = 0) { kodikApi.search(any(), any(), any()) }
    }

    @Test
    fun `loadTitle deduplicates translations keeping poster and returns without shikimori`() = runBlocking {
        val paramsSlot = slot<Map<String, String>>()
        coEvery { kodikApi.search(DEFAULT_TOKEN, capture(paramsSlot), null) } returns searchResponse(
            listOf(
                itemJson("s1", title = "Тайтл", translationId = 5, translationTitle = "AniDUB", poster = null, shikimoriId = null),
                itemJson("s2", title = "Тайтл", translationId = 5, translationTitle = "AniDUB", poster = "//img/p2.jpg", shikimoriId = null),
            )
        )

        val releases = repository.loadTitle(
            id = "serial-1",
            shikimoriId = null,
            kinopoiskId = null,
            titleOrig = null,
            year = 2020,
        )
        assertEquals(1, releases.size)
        assertEquals("https://img/p2.jpg", releases.single().poster)
        assertEquals("serial-1", paramsSlot.captured["id"])
        assertEquals("100", paramsSlot.captured["limit"])
        assertEquals("true", paramsSlot.captured["with_seasons"])
        coVerify(exactly = 0) { shikimoriApi.getAnime(any()) }
    }

    @Test
    fun `loadTitle falls back to original title query and calls shikimori meta`() = runBlocking {
        val paramsSlot = slot<Map<String, String>>()
        coEvery { kodikApi.search(DEFAULT_TOKEN, capture(paramsSlot), null) } answers {
            val params = paramsSlot.captured
            if (params.containsKey("title_orig")) {
                searchResponse(listOf(itemJson("s3", title = "Тайтл", titleOrig = "Original")))
            } else {
                searchResponse(emptyList())
            }
        }
        coEvery { shikimoriApi.getAnime("123") } returns null

        val releases = repository.loadTitle(
            id = null,
            shikimoriId = null,
            kinopoiskId = null,
            titleOrig = "Original",
            year = null,
        )
        assertEquals("s3", releases.single().id)
        coVerify { kodikApi.search(DEFAULT_TOKEN, match { it["title_orig"] == "Original" }, null) }
        coVerify { shikimoriApi.getAnime("123") }
    }

    @Test
    fun `resolveStream caches stream per embed link and refreshes on force`() = runBlocking {
        val stream = KodikStream(mapOf(720 to "https://cdn/720.m3u8"))
        coEvery { streamResolver.resolve("https://kodik/1") } returns stream

        val first = repository.resolveStream("https://kodik/1")
        val second = repository.resolveStream("  https://kodik/1 ")
        assertEquals(stream, first)
        assertEquals(stream, second)
        coVerify(exactly = 1) { streamResolver.resolve("https://kodik/1") }

        repository.resolveStream("https://kodik/1", force = true)
        coVerify(exactly = 2) { streamResolver.resolve("https://kodik/1") }
    }

    companion object {
        private const val DEFAULT_TOKEN = "token-1"
    }
}
