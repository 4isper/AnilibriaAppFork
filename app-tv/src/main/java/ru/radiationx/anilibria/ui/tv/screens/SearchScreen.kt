package ru.radiationx.anilibria.ui.tv.screens

import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import kotlinx.coroutines.delay
import org.koin.androidx.compose.koinViewModel
import ru.radiationx.anilibria.screen.search.SearchFormViewModel
import ru.radiationx.anilibria.screen.search.SearchViewModel
import ru.radiationx.anilibria.ui.tv.CardsGridContent
import ru.radiationx.anilibria.ui.tv.EmptyMessage
import ru.radiationx.anilibria.ui.tv.LocalGuidedRouter
import ru.radiationx.anilibria.ui.tv.LocalTvBackground
import ru.radiationx.anilibria.ui.tv.ObserveLifecycle
import ru.radiationx.anilibria.ui.tv.TvButton
import ru.radiationx.anilibria.ui.tv.TvColors
import ru.radiationx.anilibria.ui.tv.TvIcons

@Composable
fun SearchScreenContent() {
    val cardsViewModel: SearchViewModel = koinViewModel()
    val formViewModel: SearchFormViewModel = koinViewModel()
    ObserveLifecycle(cardsViewModel, formViewModel)

    val background = LocalTvBackground.current
    val cards by cardsViewModel.cardsData.collectAsStateWithLifecycle()
    val progress by cardsViewModel.progressState.collectAsStateWithLifecycle()
    val year by formViewModel.yearData.collectAsStateWithLifecycle()
    val season by formViewModel.seasonData.collectAsStateWithLifecycle()
    val genre by formViewModel.genreData.collectAsStateWithLifecycle()
    val sort by formViewModel.sortData.collectAsStateWithLifecycle()
    val completed by formViewModel.onlyCompletedData.collectAsStateWithLifecycle()

    val guidedStack = LocalGuidedRouter.current.stack
    val yearFocus = remember { FocusRequester() }
    val seasonFocus = remember { FocusRequester() }
    val genreFocus = remember { FocusRequester() }
    val sortFocus = remember { FocusRequester() }
    val completedFocus = remember { FocusRequester() }
    var lastFilterFocus by remember { mutableStateOf<FocusRequester?>(null) }
    var wasGuidedOpen by remember { mutableStateOf(false) }

    LaunchedEffect(Unit) {
        background.clearGradient()
        yearFocus.requestFocus()
    }
    LaunchedEffect(guidedStack.size) {
        if (guidedStack.isNotEmpty()) {
            wasGuidedOpen = true
        } else if (wasGuidedOpen) {
            wasGuidedOpen = false
            delay(60)
            (lastFilterFocus ?: yearFocus).requestFocus()
        }
    }

    Column(modifier = Modifier.fillMaxSize()) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 48.dp, vertical = 16.dp),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    text = "Каталог",
                    color = TvColors.textDefault,
                    fontSize = 34.sp,
                    modifier = Modifier.weight(1f),
                )
                TvButton(
                    text = "Поиск",
                    icon = TvIcons.Search,
                    onClick = cardsViewModel::onSearchClick,
                    contentPadding = PaddingValues(horizontal = 16.dp, vertical = 10.dp),
                )
            }
            Spacer(Modifier.height(12.dp))
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                SearchFilterButton(
                    text = year.orEmpty(),
                    onClick = {
                        lastFilterFocus = yearFocus
                        formViewModel.onYearClick()
                    },
                    focusRequester = yearFocus,
                )
                SearchFilterButton(
                    text = season.orEmpty(),
                    onClick = {
                        lastFilterFocus = seasonFocus
                        formViewModel.onSeasonClick()
                    },
                    focusRequester = seasonFocus,
                )
                SearchFilterButton(
                    text = genre.orEmpty(),
                    onClick = {
                        lastFilterFocus = genreFocus
                        formViewModel.onGenreClick()
                    },
                    focusRequester = genreFocus,
                )
                SearchFilterButton(
                    text = sort.orEmpty(),
                    onClick = {
                        lastFilterFocus = sortFocus
                        formViewModel.onSortClick()
                    },
                    focusRequester = sortFocus,
                )
                SearchFilterButton(
                    text = completed.orEmpty(),
                    onClick = {
                        lastFilterFocus = completedFocus
                        formViewModel.onOnlyCompletedClick()
                    },
                    focusRequester = completedFocus,
                )
            }
        }
        Box(
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth(),
        ) {
            if (cards.isEmpty() && !progress) {
                EmptyMessage("По данным параметрам ничего не найдено")
            } else {
                CardsGridContent(
                    items = cards,
                    columns = 6,
                    onCardFocused = { background.applyCard(it) },
                    onCardClick = { cardsViewModel.onLibriaCardClick(it) },
                    onLinkClick = { cardsViewModel.onLinkCardClick() },
                    onLinkBind = { cardsViewModel.onLinkCardBind() },
                    onLoadingClick = { cardsViewModel.onLoadingCardClick() },
                )
            }
            if (progress) {
                CircularProgressIndicator(
                    color = TvColors.textDefault,
                    modifier = Modifier
                        .align(Alignment.TopCenter)
                        .padding(top = 16.dp),
                )
            }
        }
    }
}

@Composable
fun SearchFilterButton(
    text: String,
    onClick: () -> Unit,
    focusRequester: FocusRequester? = null,
) {
    TvButton(
        text = text,
        onClick = onClick,
        focusRequester = focusRequester,
        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 8.dp),
        fontSize = 14,
    )
}
