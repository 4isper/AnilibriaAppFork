package ru.radiationx.anilibria.ui.tv.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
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
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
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
import ru.radiationx.anilibria.ui.tv.RequestFocusOnResume
import ru.radiationx.anilibria.ui.tv.TvButton
import ru.radiationx.anilibria.ui.tv.TvColors
import ru.radiationx.anilibria.ui.tv.TvIcons
import ru.radiationx.anilibria.ui.tv.TvSearchOrb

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
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .height(112.dp)
                .padding(horizontal = 56.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            TvSearchOrb(onClick = cardsViewModel::onSearchClick)
            Spacer(Modifier.weight(1f))
            Text(
                text = "Каталог",
                color = TvColors.textDefault,
                fontSize = 44.sp,
            )
        }
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 60.dp),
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
                    autoFocus = true,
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
    var focused by remember { androidx.compose.runtime.mutableStateOf(false) }
    Box(
        modifier = Modifier
            .clip(RoundedCornerShape(4.dp))
            .background(if (focused) Color(0x33FFFFFF) else Color.Transparent)
            .onFocusChanged { focused = it.isFocused }
            .then(if (focusRequester != null) Modifier.focusRequester(focusRequester) else Modifier)
            .clickable(onClick = onClick)
            .padding(horizontal = 14.dp, vertical = 8.dp),
    ) {
        Text(
            text = text,
            color = TvColors.textDefault,
            fontSize = 14.sp,
        )
    }
}
