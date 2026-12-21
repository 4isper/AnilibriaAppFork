package ru.radiationx.anilibria.ui.tv.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusDirection
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.sp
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
import ru.radiationx.anilibria.ui.tv.RequestFocusOnResume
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
                .height(112.dp)
                .padding(horizontal = 56.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            val keyboard = LocalSoftwareKeyboardController.current
            val focusManager = LocalFocusManager.current
            var micFocused by remember { mutableStateOf(false) }
            Box(
                modifier = Modifier
                    .size(60.dp)
                    .clip(CircleShape)
                    .background(Color(0xFF555555))
                    .then(
                        if (micFocused) Modifier.background(Color(0xFF777777)) else Modifier
                    )
                    .onFocusChanged { micFocused = it.isFocused }
                    .clickable { searchFocus.requestFocus() },
                contentAlignment = Alignment.Center,
            ) {
                Icon(
                    imageVector = TvIcons.Mic,
                    contentDescription = "Голосовой поиск",
                    tint = Color.White,
                    modifier = Modifier.size(28.dp),
                )
            }
            Spacer(Modifier.width(52.dp))
            Box(
                modifier = Modifier
                    .width(600.dp)
                    .height(52.dp)
                    .clip(RoundedCornerShape(2.dp))
                    .background(Color(0xFFB9B8B2))
                    .padding(horizontal = 16.dp),
                contentAlignment = Alignment.CenterStart,
            ) {
                if (query.isEmpty()) {
                    Text(
                        text = "Search",
                        color = Color(0xFF6A6964),
                        fontSize = 18.sp,
                    )
                }
                BasicTextField(
                    value = query,
                    onValueChange = {
                        query = it
                        resultViewModel.onQueryChange(it)
                    },
                    singleLine = true,
                    textStyle = TextStyle(fontSize = 18.sp, color = Color(0xFF212121)),
                    cursorBrush = SolidColor(TvColors.accent),
                    modifier = Modifier
                        .fillMaxWidth()
                        .focusRequester(searchFocus)
                        .onPreviewKeyEvent { event ->
                            if (event.type != KeyEventType.KeyDown) return@onPreviewKeyEvent false
                            when (event.key) {
                                Key.DirectionDown -> {
                                    focusManager.moveFocus(FocusDirection.Down)
                                    true
                                }
                                Key.DirectionUp -> {
                                    focusManager.moveFocus(FocusDirection.Up)
                                    true
                                }
                                else -> false
                            }
                        }
                        .onFocusChanged { if (it.isFocused) keyboard?.show() },
                )
            }
            RequestFocusOnResume(searchFocus)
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
