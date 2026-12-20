package ru.radiationx.anilibria.ui.tv.screens

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import org.koin.androidx.compose.koinViewModel
import ru.radiationx.anilibria.screen.suggestions.SuggestionsRecommendsViewModel
import ru.radiationx.anilibria.screen.suggestions.SuggestionsResultViewModel
import ru.radiationx.anilibria.screen.suggestions.SuggestionsRowsViewModel
import ru.radiationx.anilibria.ui.tv.CardsRow
import ru.radiationx.anilibria.ui.tv.CardsRowContent
import ru.radiationx.anilibria.ui.tv.EmptyMessage
import ru.radiationx.anilibria.ui.tv.LocalTvBackground
import ru.radiationx.anilibria.ui.tv.ObserveLifecycle
import ru.radiationx.anilibria.ui.tv.TvButton
import ru.radiationx.anilibria.ui.tv.TvColors
import ru.radiationx.anilibria.ui.tv.TvIconButton
import ru.radiationx.anilibria.ui.tv.TvIcons
import ru.radiationx.anilibria.ui.tv.TvTextField

@Composable
fun SuggestionsScreenContent() {
    val rowsViewModel: SuggestionsRowsViewModel = koinViewModel()
    val resultViewModel: SuggestionsResultViewModel = koinViewModel()
    val recommendsViewModel: SuggestionsRecommendsViewModel = koinViewModel()
    ObserveLifecycle(rowsViewModel, resultViewModel, recommendsViewModel)

    val background = LocalTvBackground.current
    val rowIds by rowsViewModel.rowListData.collectAsStateWithLifecycle()
    val emptyResult by rowsViewModel.emptyResultState.collectAsStateWithLifecycle()
    val resultCards by resultViewModel.resultData.collectAsStateWithLifecycle()
    val resultProgress by resultViewModel.progressState.collectAsStateWithLifecycle()

    var query by rememberSaveable { mutableStateOf("") }
    val searchFocus = remember { androidx.compose.ui.focus.FocusRequester() }

    LaunchedEffect(Unit) {
        background.clearGradient()
    }

    Column(modifier = Modifier.fillMaxSize()) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 48.dp, vertical = 16.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            TvTextField(
                label = "Поиск аниме",
                value = query,
                onValueChange = {
                    query = it
                    resultViewModel.onQueryChange(it)
                },
                modifier = Modifier.weight(1f),
                focusRequester = searchFocus,
                autoFocus = true,
            )
            if (query.isNotEmpty()) {
                Spacer(Modifier.width(12.dp))
                TvIconButton(
                    icon = TvIcons.Close,
                    contentDescription = "Очистить",
                    onClick = {
                        query = ""
                        resultViewModel.onQueryChange("")
                    },
                )
            }
        }
        Box(
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth(),
        ) {
            if (emptyResult) {
                EmptyMessage("Ничего не найдено")
            } else {
                LazyColumn(
                    modifier = Modifier.fillMaxSize(),
                    contentPadding = PaddingValues(bottom = 64.dp),
                ) {
                    rowIds.forEach { rowId ->
                        when (rowId) {
                            SuggestionsRowsViewModel.RESULT_ROW_ID -> {
                                item(key = "result") {
                                    CardsRowContent(
                                        title = "Результат поиска",
                                        items = resultCards,
                                        showTitle = true,
                                        autoFocus = false,
                                        onCardFocused = { background.applyCard(it) },
                                        onCardClick = { resultViewModel.onCardClick(it) },
                                    )
                                }
                            }

                            SuggestionsRowsViewModel.RECOMMENDS_ROW_ID -> {
                                item(key = "recommends") {
                                    CardsRow(
                                        viewModel = recommendsViewModel,
                                        showTitle = true,
                                        autoFocus = false,
                                        onCardFocused = { background.applyCard(it) },
                                    )
                                }
                            }
                        }
                    }
                }
            }
            if (resultProgress) {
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
