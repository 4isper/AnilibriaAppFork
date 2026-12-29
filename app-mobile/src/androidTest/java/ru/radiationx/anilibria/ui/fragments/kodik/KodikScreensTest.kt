package ru.radiationx.anilibria.ui.fragments.kodik

import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.ui.Modifier
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onAllNodesWithContentDescription
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onFirst
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.test.ext.junit.runners.AndroidJUnit4
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import ru.radiationx.anilibria.ui.compose.AppComposeTheme
import ru.radiationx.anilibria.ui.fragments.downloads.DownloadsGroup
import ru.radiationx.anilibria.ui.fragments.downloads.DownloadsSummary
import ru.radiationx.anilibria.ui.fragments.downloads.EpisodeDownloadUi
import ru.radiationx.anilibria.ui.fragments.downloads.DownloadsScreen
import ru.radiationx.anilibria.ui.fragments.downloads.DownloadsScreenState
import ru.radiationx.anilibria.ui.fragments.downloads.DownloadsUsage
import ru.radiationx.data.entity.common.PlayerQuality
import ru.radiationx.data.entity.domain.kodik.KodikCatalogItem
import ru.radiationx.data.entity.domain.kodik.KodikPlayIds
import ru.radiationx.data.entity.domain.kodik.KodikRelease
import ru.radiationx.data.entity.domain.kodik.KodikTranslation
import ru.radiationx.data.entity.domain.types.EpisodeId
import ru.radiationx.data.entity.domain.types.ReleaseId
import ru.radiationx.data.offline.DownloadMetrics
import ru.radiationx.data.offline.OfflineDownload
import ru.radiationx.data.offline.OfflineDownloadStatus

@RunWith(AndroidJUnit4::class)
class KodikScreensTest {

    @get:Rule
    val composeRule = createComposeRule()

    private fun release(title: String, titleOrig: String = "Title Orig") = KodikRelease(
        id = "serial-1",
        type = "anime-serial",
        link = "https://kodik.info/serial/1/hash/720p",
        title = title,
        titleOrig = titleOrig,
        otherTitle = null,
        year = 2024,
        translation = KodikTranslation(10, "AnimeVost", "voice"),
        quality = "720p",
        shikimoriId = "100",
        kinopoiskId = null,
        imdbId = null,
        episodesCount = 12,
        lastSeason = 1,
        lastEpisode = 12,
        poster = null,
        description = null,
        genres = listOf("Экшен"),
        rating = 8.46,
        ageRating = null,
        kind = "tv",
        status = "released",
        studios = emptyList(),
        seasons = emptyList(),
        episodes = emptyList(),
    )

    private val catalogItem = KodikCatalogItem(
        key = "shikimori:100",
        id = "serial-1",
        shikimoriId = "100",
        kinopoiskId = null,
        title = "Киберпанк: Бегущие по краю",
        titleOrig = "Cyberpunk: Edgerunners",
        year = 2022,
        poster = null,
        description = null,
        genres = listOf("Фантастика", "Экшен"),
        rating = 8.46,
        episodesCount = 10,
        quality = "720p",
        translations = listOf(
            KodikTranslation(10, "AnimeVost", "voice"),
            KodikTranslation(11, "AniLibria.TV", "voice"),
        ),
        sample = release("Киберпанк: Бегущие по краю"),
    )

    @Test
    fun kodikScreenWithoutTokenShowsSetupPlaceholder() {
        var settingsClicked = 0
        composeRule.setContent {
            AppComposeTheme {
                KodikScreen(
                    state = KodikScreenState(hasToken = false),
                    listState = LazyListState(),
                    onQueryChange = {},
                    onRefresh = {},
                    onLoadMore = {},
                    onRetry = {},
                    onItemClick = {},
                    onOpenSettings = { settingsClicked++ },
                    modifier = Modifier.fillMaxSize(),
                )
            }
        }

        composeRule.onNodeWithText("Источник Kodik не настроен").assertIsDisplayed()
        composeRule.onNodeWithText("ОТКРЫТЬ НАСТРОЙКИ").performClick()
        assertEquals(1, settingsClicked)
    }

    @Test
    fun kodikScreenShowsCatalogCardAndSearch() {
        var clickedItem: KodikCatalogItem? = null
        var query = ""
        composeRule.setContent {
            AppComposeTheme {
                KodikScreen(
                    state = KodikScreenState(
                        hasToken = true,
                        query = "",
                        items = listOf(catalogItem),
                        nextPage = null,
                    ),
                    listState = LazyListState(),
                    onQueryChange = { query = it },
                    onRefresh = {},
                    onLoadMore = {},
                    onRetry = {},
                    onItemClick = { clickedItem = it },
                    onOpenSettings = {},
                    modifier = Modifier.fillMaxSize(),
                )
            }
        }

        composeRule.onNodeWithText("Киберпанк: Бегущие по краю").assertIsDisplayed()
        composeRule.onNodeWithText("Cyberpunk: Edgerunners").assertIsDisplayed()
        composeRule.onNodeWithText("2022 • ★ 8.5 • 10 эп.").assertIsDisplayed()
        composeRule.onNodeWithText("Озвучки: AnimeVost, AniLibria.TV").assertIsDisplayed()

        composeRule.onNodeWithText("Киберпанк: Бегущие по краю").performClick()
        assertEquals("shikimori:100", clickedItem?.key)
    }

    @Test
    fun kodikScreenShowsErrorWithRetry() {
        var retried = 0
        composeRule.setContent {
            AppComposeTheme {
                KodikScreen(
                    state = KodikScreenState(
                        hasToken = true,
                        error = "Отсутствует или неверный токен",
                    ),
                    listState = LazyListState(),
                    onQueryChange = {},
                    onRefresh = {},
                    onLoadMore = {},
                    onRetry = { retried++ },
                    onItemClick = {},
                    onOpenSettings = {},
                    modifier = Modifier.fillMaxSize(),
                )
            }
        }

        composeRule.onNodeWithText("Ошибка загрузки").assertIsDisplayed()
        composeRule.onNodeWithText("Отсутствует или неверный токен").assertIsDisplayed()
        composeRule.onNodeWithText("ПОВТОРИТЬ").performClick()
        assertEquals(1, retried)
    }

    @Test
    fun kodikDetailScreenSwitchesTranslationsAndPlaysEpisode() {
        val state = KodikDetailScreenState(
            loading = false,
            loaded = true,
            title = "Киберпанк: Бегущие по краю",
            titleOrig = "Cyberpunk: Edgerunners",
            year = 2022,
            genres = listOf("Фантастика"),
            rating = 8.46,
            episodesCount = 10,
            kind = "tv",
            status = "released",
            translations = listOf(
                KodikTranslationTab(
                    key = "10",
                    title = "AnimeVost",
                    quality = "720p",
                    episodes = listOf(
                        KodikEpisodeUi("10:1:1", "Серия 1", "https://kodik.info/seria/1/hash/720p"),
                        KodikEpisodeUi("10:1:2", "Серия 2", "https://kodik.info/seria/2/hash/720p"),
                    ),
                    singleLink = null,
                ),
                KodikTranslationTab(
                    key = "11",
                    title = "AniLibria.TV",
                    quality = "1080p",
                    episodes = listOf(
                        KodikEpisodeUi("11:1:1", "Серия 1", "https://kodik.info/seria/3/hash/1080p"),
                    ),
                    singleLink = null,
                ),
            ),
            selectedTranslationKey = "10",
        )
        var selectedKey: String? = null
        var playedLink: String? = null
        var playedTitle: String? = null
        var downloadLink: String? = null
        var downloadTitle: String? = null
        composeRule.setContent {
            AppComposeTheme {
                KodikDetailScreen(
                    state = state,
                    listState = LazyListState(),
                    onBackClick = {},
                    onRetry = {},
                    onTranslationSelect = { selectedKey = it },
                    onPlay = { link, title ->
                        playedLink = link
                        playedTitle = title
                    },
                    onDownloadClick = { link, title ->
                        downloadLink = link
                        downloadTitle = title
                    },
                    onDownloadCancel = {},
                    onDownloadSelect = {},
                    onDownloadRemove = {},
                    onDownloadDismiss = {},
                    onBatchDownloadClick = {},
                    onBatchDownloadDismiss = {},
                    onBatchDownloadSelect = {},
                    modifier = Modifier.fillMaxSize(),
                )
            }
        }

        // Заголовок дублируется в тулбаре и в шапке тайтла
        composeRule.onAllNodesWithText("Киберпанк: Бегущие по краю").onFirst().assertIsDisplayed()
        composeRule.onNodeWithText("ТВ-сериал • Вышло • 2022 • ★ 8.5 • 10 эп.").assertIsDisplayed()
        composeRule.onNodeWithText("AnimeVost").assertIsDisplayed()
        composeRule.onNodeWithText("Серия 2").assertIsDisplayed()

        composeRule.onNodeWithText("AniLibria.TV").performClick()
        assertEquals("11", selectedKey)

        composeRule.onNodeWithText("Серия 2").performClick()
        assertEquals("https://kodik.info/seria/2/hash/720p", playedLink)
        assertEquals("Серия 2", playedTitle)

        // Кнопка скачивания у серии открывает выбор качества через onDownloadClick
        composeRule.onAllNodesWithContentDescription("Скачать серию").onFirst().performClick()
        assertEquals("https://kodik.info/seria/1/hash/720p", downloadLink)
        assertEquals("Серия 1", downloadTitle)
    }

    @Test
    fun kodikDetailScreenShowsWatchButtonForMovie() {
        val state = KodikDetailScreenState(
            loading = false,
            loaded = true,
            title = "Фильм",
            translations = listOf(
                KodikTranslationTab(
                    key = "20",
                    title = "AnimeVost",
                    quality = "720p",
                    episodes = emptyList(),
                    singleLink = "https://kodik.info/video/100/hash/720p",
                )
            ),
            selectedTranslationKey = "20",
        )
        var playedLink: String? = null
        var playedTitle: String? = null
        var downloadLink: String? = null
        var downloadTitle: String? = null
        composeRule.setContent {
            AppComposeTheme {
                KodikDetailScreen(
                    state = state,
                    listState = LazyListState(),
                    onBackClick = {},
                    onRetry = {},
                    onTranslationSelect = {},
                    onPlay = { link, title ->
                        playedLink = link
                        playedTitle = title
                    },
                    onDownloadClick = { link, title ->
                        downloadLink = link
                        downloadTitle = title
                    },
                    onDownloadCancel = {},
                    onDownloadSelect = {},
                    onDownloadRemove = {},
                    onDownloadDismiss = {},
                    onBatchDownloadClick = {},
                    onBatchDownloadDismiss = {},
                    onBatchDownloadSelect = {},
                    modifier = Modifier.fillMaxSize(),
                )
            }
        }

        composeRule.onNodeWithText("Озвучка: AnimeVost").assertIsDisplayed()
        composeRule.onNodeWithText("СМОТРЕТЬ").performClick()
        assertEquals("https://kodik.info/video/100/hash/720p", playedLink)
        assertEquals("Фильм", playedTitle)

        composeRule.onNodeWithContentDescription("Скачать серию").performClick()
        assertEquals("https://kodik.info/video/100/hash/720p", downloadLink)
        assertEquals("Фильм", downloadTitle)
    }

    private fun download(
        episode: String,
        title: String,
        status: OfflineDownloadStatus,
        progress: Int = 100,
    ) = OfflineDownload(
        episodeId = EpisodeId(episode, ReleaseId(1)),
        releaseId = ReleaseId(1),
        releaseTitle = "Кошечка из Сакурасо",
        releasePoster = null,
        episodeTitle = title,
        quality = PlayerQuality.HD,
        sourceUrl = "https://example.com/$episode.m3u8",
        status = status,
        progress = progress,
        bytesDownloaded = 1024L * 1024L * 10,
        bytesTotal = 1024L * 1024L * 100,
        error = if (status == OfflineDownloadStatus.FAILED) "Ошибка сервера (404)" else null,
        playlistFile = if (status == OfflineDownloadStatus.COMPLETED) "1/${episode}_hd/index.m3u8" else null,
        createdAt = 1L,
    )

    @Test
    fun downloadsScreenShowsStatesAndHandlesActions() {
        val completed = download("1", "Серия 1", OfflineDownloadStatus.COMPLETED)
        val failed = download("2", "Серия 2", OfflineDownloadStatus.FAILED, progress = 0)
        val downloading = download("3", "Серия 3", OfflineDownloadStatus.DOWNLOADING, progress = 42)
        val paused = download("4", "Серия 4", OfflineDownloadStatus.PAUSED, progress = 55)
        var played: OfflineDownload? = null
        var removed: OfflineDownload? = null
        var cancelled: OfflineDownload? = null
        var retried: OfflineDownload? = null
        var pausedClick: OfflineDownload? = null
        var resumedClick: OfflineDownload? = null
        var pauseAllClicked = false
        var resumeAllClicked = false

        composeRule.setContent {
            AppComposeTheme {
                DownloadsScreen(
                    state = DownloadsScreenState(
                        groups = listOf(
                            DownloadsGroup(
                                releaseId = ReleaseId(1),
                                title = "Кошечка из Сакурасо",
                                poster = null,
                                items = listOf(completed, failed, downloading, paused),
                            )
                        ),
                        metrics = mapOf(
                            downloading.episodeId to DownloadMetrics(
                                speedBytesPerSec = 1024L * 1024,
                                etaSeconds = 125,
                            ),
                        ),
                        summary = DownloadsSummary(
                            activeCount = 2,
                            percent = 48,
                            speedBytesPerSec = 1024L * 1024,
                            etaSeconds = 125,
                        ),
                        pausedCount = 1,
                        usage = DownloadsUsage(
                            releasesCount = 1,
                            episodesCount = 4,
                            totalBytes = 130L * 1024L * 1024L,
                        ),
                    ),
                    onBackClick = {},
                    onItemClick = { played = it },
                    onCancelClick = { cancelled = it },
                    onRemoveClick = { removed = it },
                    onRetryClick = { retried = it },
                    onPauseClick = { pausedClick = it },
                    onResumeClick = { resumedClick = it },
                    onPauseAllClick = { pauseAllClicked = true },
                    onResumeAllClick = { resumeAllClicked = true },
                    onGroupClick = {},
                    modifier = Modifier.fillMaxSize(),
                )
            }
        }

        composeRule.onNodeWithText("Кошечка из Сакурасо").assertIsDisplayed()
        composeRule.onNodeWithText("1 релиз · 4 серии · 130 MB").assertIsDisplayed()
        composeRule.onNodeWithText("Серий: 4 • 130 MB").assertIsDisplayed()
        composeRule.onNodeWithText("Скачивается: 2 • 48%").assertIsDisplayed()
        composeRule.onNodeWithText("1.0 МБ/с • ~3 мин").assertIsDisplayed()
        composeRule.onNodeWithText("720p • 100 MB • доступно офлайн").assertIsDisplayed()
        composeRule.onNodeWithText("720p • ошибка: Ошибка сервера (404)").assertIsDisplayed()
        composeRule.onNodeWithText("720p • 42% • 10 MB • 1.0 МБ/с • ~3 мин").assertIsDisplayed()
        composeRule.onNodeWithText("720p • 55% • 10 MB • на паузе").assertIsDisplayed()

        composeRule.onNodeWithText("Пауза всех").assertIsDisplayed().performClick()
        assertTrue(pauseAllClicked)
        composeRule.onNodeWithText("Продолжить всех").assertIsDisplayed().performClick()
        assertTrue(resumeAllClicked)

        composeRule.onNodeWithText("Серия 1").performClick()
        assertEquals(completed, played)

        composeRule.onNodeWithText("Повторить").performClick()
        assertEquals(failed, retried)

        composeRule.onNodeWithContentDescription("Отменить загрузку").performClick()
        assertEquals(downloading, cancelled)

        composeRule.onNodeWithContentDescription("Приостановить загрузку").performClick()
        assertEquals(downloading, pausedClick)

        composeRule.onNodeWithContentDescription("Продолжить загрузку").performClick()
        assertEquals(paused, resumedClick)

        composeRule.onNodeWithText("Серия 2").performClick()
        assertEquals(failed, played)
    }

    @Test
    fun downloadsScreenEmptyState() {
        composeRule.setContent {
            AppComposeTheme {
                DownloadsScreen(
                    state = DownloadsScreenState(),
                    onBackClick = {},
                    onItemClick = {},
                    onCancelClick = {},
                    onRemoveClick = {},
                    onRetryClick = {},
                    onPauseClick = {},
                    onResumeClick = {},
                    onPauseAllClick = {},
                    onResumeAllClick = {},
                    onGroupClick = {},
                    modifier = Modifier.fillMaxSize(),
                )
            }
        }

        composeRule.onNodeWithText("Загрузки").assertIsDisplayed()
        composeRule.onNodeWithText("Нет загрузок").assertIsDisplayed()
    }

    @Test
    fun kodikDetailShowsDownloadProgressAndPausedControls() {
        val downloadingLink = "https://kodik.info/seria/1/hash/720p"
        val pausedLink = "https://kodik.info/seria/2/hash/720p"
        val releaseId = ReleaseId(KodikPlayIds.STANDALONE_RELEASE_ID)
        val state = KodikDetailScreenState(
            loading = false,
            loaded = true,
            title = "Тайтл",
            releaseId = releaseId,
            downloads = mapOf(
                KodikPlayIds.episodeId(downloadingLink, releaseId) to EpisodeDownloadUi(
                    status = OfflineDownloadStatus.DOWNLOADING,
                    progress = 42,
                    quality = PlayerQuality.SD,
                    qualityLabel = "480p",
                ),
                KodikPlayIds.episodeId(pausedLink, releaseId) to EpisodeDownloadUi(
                    status = OfflineDownloadStatus.PAUSED,
                    progress = 55,
                    quality = PlayerQuality.HD,
                    qualityLabel = "720p",
                ),
            ),
            translations = listOf(
                KodikTranslationTab(
                    key = "10",
                    title = "AnimeVost",
                    quality = "720p",
                    episodes = listOf(
                        KodikEpisodeUi("10:1:1", "Серия 1", downloadingLink),
                        KodikEpisodeUi("10:1:2", "Серия 2", pausedLink),
                    ),
                    singleLink = null,
                ),
            ),
            selectedTranslationKey = "10",
        )
        var clickedLink: String? = null
        var clickedTitle: String? = null
        composeRule.setContent {
            AppComposeTheme {
                KodikDetailScreen(
                    state = state,
                    listState = LazyListState(),
                    onBackClick = {},
                    onRetry = {},
                    onTranslationSelect = {},
                    onPlay = { _, _ -> },
                    onDownloadClick = { link, title ->
                        clickedLink = link
                        clickedTitle = title
                    },
                    onDownloadCancel = {},
                    onDownloadSelect = {},
                    onDownloadRemove = {},
                    onDownloadDismiss = {},
                    onBatchDownloadClick = {},
                    onBatchDownloadDismiss = {},
                    onBatchDownloadSelect = {},
                    modifier = Modifier.fillMaxSize(),
                )
            }
        }

        composeRule.onNodeWithText("42%").assertIsDisplayed()
        composeRule.onNodeWithContentDescription("Отменить загрузку").assertIsDisplayed()
        composeRule.onNodeWithContentDescription("Продолжить загрузку").performClick()
        // Для PAUSED тап по кнопке уходит в onDownloadClick — VM продолжает загрузку
        assertEquals(pausedLink, clickedLink)
        assertEquals("Серия 2", clickedTitle)
    }

    @Test
    fun kodikDetailBatchSelectionDownloadsChosenEpisodes() {
        val state = KodikDetailScreenState(
            loading = false,
            loaded = true,
            title = "Тайтл",
            translations = listOf(
                KodikTranslationTab(
                    key = "10",
                    title = "AnimeVost",
                    quality = "720p",
                    episodes = listOf(
                        KodikEpisodeUi("10:1:1", "Серия 1", "https://kodik.info/seria/1/hash/720p"),
                        KodikEpisodeUi("10:1:2", "Серия 2", "https://kodik.info/seria/2/hash/720p"),
                        KodikEpisodeUi("10:1:3", "Серия 3", "https://kodik.info/seria/3/hash/720p"),
                    ),
                    singleLink = null,
                ),
            ),
            selectedTranslationKey = "10",
        )
        var batchEpisodes: List<KodikEpisodeUi> = emptyList()
        composeRule.setContent {
            AppComposeTheme {
                KodikDetailScreen(
                    state = state,
                    listState = LazyListState(),
                    onBackClick = {},
                    onRetry = {},
                    onTranslationSelect = {},
                    onPlay = { _, _ -> },
                    onDownloadClick = { _, _ -> },
                    onDownloadCancel = {},
                    onDownloadSelect = {},
                    onDownloadRemove = {},
                    onDownloadDismiss = {},
                    onBatchDownloadClick = { episodes -> batchEpisodes = episodes },
                    onBatchDownloadDismiss = {},
                    onBatchDownloadSelect = {},
                    modifier = Modifier.fillMaxSize(),
                )
            }
        }

        composeRule.onNodeWithText("Скачать все").assertIsDisplayed()
        composeRule.onNodeWithText("Выбрать").performClick()
        // в режиме выбора правые контролы скрыты, выбор — тапом по строкам
        composeRule.onNodeWithText("Серия 2").performClick()
        composeRule.onNodeWithText("Серия 3").performClick()
        composeRule.onNodeWithText("Скачать (2)").assertIsDisplayed().performClick()

        assertEquals(
            listOf(
                "https://kodik.info/seria/2/hash/720p",
                "https://kodik.info/seria/3/hash/720p",
            ),
            batchEpisodes.map { it.link },
        )
        assertEquals(listOf("Серия 2", "Серия 3"), batchEpisodes.map { it.title })
    }

    @Test
    fun kodikDetailDownloadAllPassesAllTranslationEpisodes() {
        val episodes = (1..3).map { index ->
            KodikEpisodeUi("10:1:$index", "Серия $index", "https://kodik.info/seria/$index/hash/720p")
        }
        val state = KodikDetailScreenState(
            loading = false,
            loaded = true,
            title = "Тайтл",
            translations = listOf(
                KodikTranslationTab(
                    key = "10",
                    title = "AnimeVost",
                    quality = "720p",
                    episodes = episodes,
                    singleLink = null,
                ),
            ),
            selectedTranslationKey = "10",
        )
        var batchEpisodes: List<KodikEpisodeUi> = emptyList()
        composeRule.setContent {
            AppComposeTheme {
                KodikDetailScreen(
                    state = state,
                    listState = LazyListState(),
                    onBackClick = {},
                    onRetry = {},
                    onTranslationSelect = {},
                    onPlay = { _, _ -> },
                    onDownloadClick = { _, _ -> },
                    onDownloadCancel = {},
                    onDownloadSelect = {},
                    onDownloadRemove = {},
                    onDownloadDismiss = {},
                    onBatchDownloadClick = { list -> batchEpisodes = list },
                    onBatchDownloadDismiss = {},
                    onBatchDownloadSelect = {},
                    modifier = Modifier.fillMaxSize(),
                )
            }
        }

        composeRule.onNodeWithText("Скачать все").performClick()
        assertEquals(episodes, batchEpisodes)
    }
}
