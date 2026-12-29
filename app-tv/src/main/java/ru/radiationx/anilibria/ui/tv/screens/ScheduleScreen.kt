package ru.radiationx.anilibria.ui.tv.screens

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import org.koin.androidx.compose.koinViewModel
import ru.radiationx.anilibria.screen.schedule.ScheduleViewModel
import ru.radiationx.anilibria.ui.tv.CardsRowContent
import ru.radiationx.anilibria.ui.tv.LocalTvBackground
import ru.radiationx.anilibria.ui.tv.ObserveLifecycle
import ru.radiationx.anilibria.ui.tv.TvColors
import ru.radiationx.anilibria.ui.tv.TvTopBar

@Composable
fun ScheduleScreenContent() {
    val viewModel: ScheduleViewModel = koinViewModel()
    ObserveLifecycle(viewModel)
    val background = LocalTvBackground.current
    val rows by viewModel.scheduleRows.collectAsStateWithLifecycle()

    Column(modifier = Modifier.fillMaxSize()) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .height(112.dp)
                .padding(horizontal = 56.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.End,
        ) {
            Text(
                text = "Расписание",
                color = TvColors.textDefault,
                fontSize = 44.sp,
            )
        }
        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(bottom = 64.dp),
        ) {
            itemsIndexed(rows) { index, day ->
                Column(modifier = Modifier.fillMaxWidth()) {
                    Text(
                        text = day.first,
                        color = TvColors.textDefault,
                        fontSize = 22.sp,
                        modifier = Modifier.padding(start = 48.dp, top = 12.dp, bottom = 4.dp),
                    )
                    CardsRowContent(
                        title = "",
                        items = day.second,
                        showTitle = false,
                        autoFocus = index == 0,
                        onCardFocused = { background.applyCard(it) },
                        onCardClick = { viewModel.onCardClick(it) },
                    )
                }
            }
        }
    }
}
