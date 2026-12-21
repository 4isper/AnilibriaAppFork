package ru.radiationx.anilibria.ui.tv

import android.app.Activity
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.key
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveableStateHolder
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.lifecycle.viewmodel.compose.LocalViewModelStoreOwner
import ru.radiationx.anilibria.common.fragment.GuidedRouter
import ru.radiationx.anilibria.navigation.TvRouter
import ru.radiationx.anilibria.screen.AuthCredentialsGuidedScreen
import ru.radiationx.anilibria.screen.AuthGuidedScreen
import ru.radiationx.anilibria.screen.AuthOtpGuidedScreen
import ru.radiationx.anilibria.screen.ConfigScreen
import ru.radiationx.anilibria.screen.DetailOtherGuidedScreen
import ru.radiationx.anilibria.screen.DetailsScreen
import ru.radiationx.anilibria.screen.GuidedScreen
import ru.radiationx.anilibria.screen.MainPagesScreen
import ru.radiationx.anilibria.screen.PlayerEndEpisodeGuidedScreen
import ru.radiationx.anilibria.screen.PlayerEndSeasonGuidedScreen
import ru.radiationx.anilibria.screen.PlayerEpisodesGuidedScreen
import ru.radiationx.anilibria.screen.PlayerQualityGuidedScreen
import ru.radiationx.anilibria.screen.PlayerScreen
import ru.radiationx.anilibria.screen.PlayerSpeedGuidedScreen
import ru.radiationx.anilibria.screen.ScheduleScreen
import ru.radiationx.anilibria.screen.SearchCompletedGuidedScreen
import ru.radiationx.anilibria.screen.SearchGenreGuidedScreen
import ru.radiationx.anilibria.screen.SearchScreen
import ru.radiationx.anilibria.screen.SearchSeasonGuidedScreen
import ru.radiationx.anilibria.screen.SearchSortGuidedScreen
import ru.radiationx.anilibria.screen.SearchYearGuidedScreen
import ru.radiationx.anilibria.screen.SuggestionsScreen
import ru.radiationx.anilibria.screen.TvScreen
import ru.radiationx.anilibria.screen.UpdateScreen
import ru.radiationx.anilibria.screen.UpdateSourceScreen
import ru.radiationx.anilibria.ui.tv.screens.AuthCredentialsScreen
import ru.radiationx.anilibria.ui.tv.screens.AuthMainScreen
import ru.radiationx.anilibria.ui.tv.screens.AuthOtpScreen
import ru.radiationx.anilibria.ui.tv.screens.ConfigScreenContent
import ru.radiationx.anilibria.ui.tv.screens.DetailOtherScreen
import ru.radiationx.anilibria.ui.tv.screens.DetailsScreenContent
import ru.radiationx.anilibria.ui.tv.screens.MainPagesScreenContent
import ru.radiationx.anilibria.ui.tv.screens.PlayerEndEpisodeScreen
import ru.radiationx.anilibria.ui.tv.screens.PlayerEndSeasonScreen
import ru.radiationx.anilibria.ui.tv.screens.PlayerEpisodesScreen
import ru.radiationx.anilibria.ui.tv.screens.PlayerQualityScreen
import ru.radiationx.anilibria.ui.tv.screens.PlayerScreenContent
import ru.radiationx.anilibria.ui.tv.screens.PlayerSpeedScreen
import ru.radiationx.anilibria.ui.tv.screens.ScheduleScreenContent
import ru.radiationx.anilibria.ui.tv.screens.SearchCompletedScreen
import ru.radiationx.anilibria.ui.tv.screens.SearchScreenContent
import ru.radiationx.anilibria.ui.tv.screens.SearchSortScreen
import ru.radiationx.anilibria.ui.tv.screens.SearchValuesKind
import ru.radiationx.anilibria.ui.tv.screens.SearchValuesScreen
import ru.radiationx.anilibria.ui.tv.screens.SuggestionsScreenContent
import ru.radiationx.anilibria.ui.tv.screens.UpdateScreenContent
import ru.radiationx.anilibria.ui.tv.screens.UpdateSourceScreenContent

val LocalTvRouter = staticCompositionLocalOf<TvRouter> {
    error("TvRouter is not provided")
}

val LocalGuidedRouter = staticCompositionLocalOf<GuidedRouter> {
    error("GuidedRouter is not provided")
}

val LocalInGuidedOverlay = staticCompositionLocalOf { false }

@Composable
fun TvApp(
    router: TvRouter,
    guidedRouter: GuidedRouter,
) {
    TvTheme {
        val context = LocalContext.current
        val background = remember { TvBackgroundManager(context.applicationContext) }
        val saveableStateHolder = rememberSaveableStateHolder()
        val owners = remember { mutableMapOf<Long, TvScreenVmOwner>() }

        val stack = router.stack
        val guidedStack = guidedRouter.stack
        val stackIds = stack.map { it.id }

        LaunchedEffect(stackIds) {
            val active = stackIds.toSet()
            val removed = owners.keys.filter { it !in active }
            removed.forEach { id ->
                owners.remove(id)?.clear()
                saveableStateHolder.removeState(id)
            }
        }

        val activity = context as? Activity
        BackHandler {
            when {
                guidedStack.isNotEmpty() -> guidedRouter.close()
                stack.size > 1 -> router.exit()
                else -> activity?.finish()
            }
        }

        CompositionLocalProvider(
            LocalTvRouter provides router,
            LocalGuidedRouter provides guidedRouter,
        ) {
            Box(Modifier.fillMaxSize()) {
                TvBackgroundHost(background)

                val entry = stack.lastOrNull()
                if (entry != null) {
                    Box(
                        modifier = Modifier.fillMaxSize(),
                    ) {
                        val owner = owners.getOrPut(entry.id) { TvScreenVmOwner() }
                        key(entry.id) {
                            CompositionLocalProvider(
                                LocalViewModelStoreOwner provides owner,
                                LocalTvBackground provides background,
                            ) {
                                saveableStateHolder.SaveableStateProvider(entry.id) {
                                    ScreenHost(entry.screen)
                                }
                            }
                        }
                    }
                }

                val guidedEntry = guidedStack.lastOrNull()
                if (guidedEntry != null) {
                    key("guided_${guidedEntry.id}") {
                        val owner = remember(guidedEntry.id) { TvScreenVmOwner() }
                        DisposableEffect(guidedEntry.id) {
                            onDispose { owner.clear() }
                        }
                        CompositionLocalProvider(
                            LocalViewModelStoreOwner provides owner,
                            LocalTvBackground provides background,
                            LocalInGuidedOverlay provides true,
                        ) {
                            GuidedHost(guidedEntry.screen)
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun ScreenHost(screen: TvScreen) {
    when (screen) {
        is ConfigScreen -> ConfigScreenContent()
        is MainPagesScreen -> MainPagesScreenContent()
        is DetailsScreen -> DetailsScreenContent(screen.releaseId)
        is ScheduleScreen -> ScheduleScreenContent()
        is UpdateScreen -> UpdateScreenContent()
        is SuggestionsScreen -> SuggestionsScreenContent()
        is SearchScreen -> SearchScreenContent()
        is PlayerScreen -> PlayerScreenContent(screen.releaseId, screen.episodeId)
    }
}

@Composable
private fun GuidedHost(screen: GuidedScreen) {
    val guidedRouter = LocalGuidedRouter.current
    BackHandler { guidedRouter.close() }
    when (screen) {
        is AuthGuidedScreen -> AuthMainScreen()
        is AuthCredentialsGuidedScreen -> AuthCredentialsScreen()
        is AuthOtpGuidedScreen -> AuthOtpScreen()
        is UpdateSourceScreen -> UpdateSourceScreenContent()
        is DetailOtherGuidedScreen -> DetailOtherScreen(screen.releaseId)
        is SearchYearGuidedScreen -> SearchValuesScreen(screen.values, SearchValuesKind.YEAR)
        is SearchSeasonGuidedScreen -> SearchValuesScreen(screen.values, SearchValuesKind.SEASON)
        is SearchGenreGuidedScreen -> SearchValuesScreen(screen.values, SearchValuesKind.GENRE)
        is SearchSortGuidedScreen -> SearchSortScreen(screen.sort)
        is SearchCompletedGuidedScreen -> SearchCompletedScreen(screen.onlyCompleted)
        is PlayerQualityGuidedScreen -> PlayerQualityScreen(screen.releaseId, screen.episodeId)
        is PlayerSpeedGuidedScreen -> PlayerSpeedScreen()
        is PlayerEpisodesGuidedScreen -> PlayerEpisodesScreen(screen.releaseId, screen.episodeId)
        is PlayerEndEpisodeGuidedScreen -> PlayerEndEpisodeScreen(screen.releaseId, screen.episodeId)
        is PlayerEndSeasonGuidedScreen -> PlayerEndSeasonScreen(screen.releaseId, screen.episodeId)
    }
}
