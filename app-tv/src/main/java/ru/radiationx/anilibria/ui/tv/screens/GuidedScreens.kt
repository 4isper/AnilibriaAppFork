package ru.radiationx.anilibria.ui.tv.screens

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import kotlinx.coroutines.delay
import org.koin.androidx.compose.koinViewModel
import org.koin.core.parameter.parametersOf
import ru.radiationx.anilibria.R
import ru.radiationx.anilibria.screen.auth.credentials.AuthCredentialsViewModel
import ru.radiationx.anilibria.screen.auth.main.AuthViewModel
import ru.radiationx.anilibria.screen.auth.otp.AuthOtpViewModel
import ru.radiationx.anilibria.screen.details.DetailExtra
import ru.radiationx.anilibria.screen.details.other.DetailOtherViewModel
import ru.radiationx.anilibria.screen.player.PlayerExtra
import ru.radiationx.anilibria.screen.player.end_episode.EndEpisodeViewModel
import ru.radiationx.anilibria.screen.player.end_season.EndSeasonViewModel
import ru.radiationx.anilibria.screen.player.episodes.PlayerEpisodesViewModel
import ru.radiationx.anilibria.screen.player.quality.PlayerQualityViewModel
import ru.radiationx.anilibria.screen.player.speed.PlayerSpeedViewModel
import ru.radiationx.anilibria.screen.search.BaseSearchValuesViewModel
import ru.radiationx.anilibria.screen.search.SearchValuesExtra
import ru.radiationx.anilibria.screen.search.completed.SearchCompletedExtra
import ru.radiationx.anilibria.screen.search.completed.SearchCompletedViewModel
import ru.radiationx.anilibria.screen.search.genre.SearchGenreViewModel
import ru.radiationx.anilibria.screen.search.season.SearchSeasonViewModel
import ru.radiationx.anilibria.screen.search.sort.SearchSortExtra
import ru.radiationx.anilibria.screen.search.sort.SearchSortViewModel
import ru.radiationx.anilibria.screen.search.year.SearchYearViewModel
import ru.radiationx.anilibria.screen.update.source.UpdateSourceViewModel
import ru.radiationx.anilibria.ui.tv.GuidedActionRow
import ru.radiationx.anilibria.ui.tv.GuidedButtonsRow
import ru.radiationx.anilibria.ui.tv.GuidedScaffold
import ru.radiationx.anilibria.ui.tv.ObserveLifecycle
import ru.radiationx.anilibria.ui.tv.TvButton
import ru.radiationx.anilibria.ui.tv.TvColors
import ru.radiationx.anilibria.ui.tv.TvTextField
import ru.radiationx.data.entity.domain.search.SearchForm
import ru.radiationx.data.entity.domain.types.EpisodeId
import ru.radiationx.data.entity.domain.types.ReleaseId

enum class SearchValuesKind { YEAR, SEASON, GENRE }

@Composable
fun AuthMainScreen() {
    val viewModel: AuthViewModel = koinViewModel()
    ObserveLifecycle(viewModel)
    val firstFocus = remember { FocusRequester() }
    GuidedScaffold(
        title = "Авторизация",
        description = "Войдите в свой аккаунт удобным для вас способом. \nДля регистрации используйте полную версию сайта.",
    ) {
        GuidedActionRow(
            title = "Войти по коду",
            description = "Используйте мобильное приложение или сайт",
            onClick = viewModel::onCodeClick,
            focusRequester = firstFocus,
            autoFocus = true,
        )
        GuidedActionRow(
            title = "Ввести логин или email",
            onClick = viewModel::onClassicClick,
        )
        GuidedActionRow(
            title = "Пропустить",
            onClick = viewModel::onSkipClick,
        )
    }
}

@Composable
fun AuthCredentialsScreen() {
    val viewModel: AuthCredentialsViewModel = koinViewModel()
    ObserveLifecycle(viewModel)
    val progress by viewModel.progressState.collectAsStateWithLifecycle()
    val error by viewModel.error.collectAsStateWithLifecycle()

    var login by remember { androidx.compose.runtime.mutableStateOf("") }
    var password by remember { androidx.compose.runtime.mutableStateOf("") }
    var code by remember { androidx.compose.runtime.mutableStateOf("") }

    val loginFocus = remember { FocusRequester() }
    val loginValid = login.isNotEmpty()
    val passwordValid = password.isNotEmpty()
    val codeValid = code.isEmpty() || code.all { it.isDigit() }
    val canSubmit = loginValid && passwordValid && codeValid && !progress

    GuidedScaffold(
        title = "Авторизация",
        description = "Логин и пароль обязательны для заполнения.\nЕсли вы не настраивали двухфакторную авторизацию, то код вводить не нужно.",
    ) {
        Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
            TvTextField(
                label = "Логин или email",
                value = login,
                onValueChange = { login = it },
                enabled = !progress,
                focusRequester = loginFocus,
                autoFocus = true,
            )
            TvTextField(
                label = "Пароль",
                value = password,
                onValueChange = { password = it },
                enabled = !progress,
                isPassword = true,
            )
            TvTextField(
                label = "Код двухфакторной авторизации",
                value = code,
                onValueChange = { value -> code = value.filter { it.isDigit() } },
                enabled = !progress,
                keyboardType = androidx.compose.ui.text.input.KeyboardType.Number,
            )
            if (error.isNotEmpty()) {
                Text(
                    text = error,
                    color = TvColors.accent,
                    fontSize = 14.sp,
                    modifier = Modifier.padding(top = 4.dp),
                )
            }
            GuidedButtonsRow {
                TvButton(
                    text = "Войти",
                    onClick = { viewModel.onLoginClicked(login, password, code) },
                    enabled = canSubmit,
                    primary = true,
                )
                if (progress) {
                    CircularProgressIndicator(
                        color = TvColors.textDefault,
                        strokeWidth = 2.dp,
                        modifier = Modifier.size(28.dp),
                    )
                }
            }
        }
    }
}

@Composable
fun AuthOtpScreen() {
    val viewModel: AuthOtpViewModel = koinViewModel()
    ObserveLifecycle(viewModel)
    val otpInfo by viewModel.otpInfoData.collectAsStateWithLifecycle()
    val state by viewModel.state.collectAsStateWithLifecycle()
    val actionFocus = remember { FocusRequester() }

    val actionTitle: String
    val actionDescription: String
    val onClick: () -> Unit
    when (state.buttonState) {
        AuthOtpViewModel.ButtonState.COMPLETE -> {
            actionTitle = "Готово"
            actionDescription = "Нажмите, когда введёте код"
            onClick = viewModel::onCompleteClick
        }

        AuthOtpViewModel.ButtonState.EXPIRED -> {
            actionTitle = "Показать новый код"
            actionDescription = "Время действия текущего кода истекло"
            onClick = viewModel::onExpiredClick
        }

        AuthOtpViewModel.ButtonState.REPEAT -> {
            actionTitle = "Повторить"
            actionDescription = "Произошла ошибка"
            onClick = viewModel::onRepeatClick
        }
    }

    GuidedScaffold(
        title = "Код: ${otpInfo?.code ?: "…"}",
        description = otpInfo?.description ?: "Запрашивается код",
    ) {
        GuidedActionRow(
            title = actionTitle,
            description = actionDescription,
            enabled = !state.progress,
            onClick = onClick,
            focusRequester = actionFocus,
            autoFocus = true,
        )
        if (state.progress) {
            Box(modifier = Modifier.padding(start = 16.dp, top = 12.dp)) {
                CircularProgressIndicator(
                    color = TvColors.textDefault,
                    strokeWidth = 2.dp,
                    modifier = Modifier.size(28.dp),
                )
            }
        }
        if (state.error.isNotEmpty()) {
            GuidedActionRow(
                title = "Ошибка",
                description = state.error,
                enabled = false,
                onClick = {},
            )
        }
    }
}

@Composable
fun SearchValuesScreen(initialValues: List<String>, kind: SearchValuesKind) {
    val extra = remember(initialValues, kind) { SearchValuesExtra(initialValues) }
    when (kind) {
        SearchValuesKind.YEAR -> {
            val vm: SearchYearViewModel = koinViewModel { parametersOf(extra) }
            SearchValuesContent(
                viewModel = vm,
                title = "Год",
                description = "Выберите годы выпуска",
            )
        }

        SearchValuesKind.SEASON -> {
            val vm: SearchSeasonViewModel = koinViewModel { parametersOf(extra) }
            SearchValuesContent(
                viewModel = vm,
                title = "Сезон",
                description = "Выберите сезоны",
            )
        }

        SearchValuesKind.GENRE -> {
            val vm: SearchGenreViewModel = koinViewModel { parametersOf(extra) }
            SearchValuesContent(
                viewModel = vm,
                title = "Жанр",
                description = "Выберите жанры",
            )
        }
    }
}

@Composable
private fun SearchValuesContent(
    viewModel: BaseSearchValuesViewModel,
    title: String,
    description: String,
) {
    ObserveLifecycle(viewModel)
    val values by viewModel.valuesData.collectAsStateWithLifecycle()
    val checked by viewModel.checkedIndicesData.collectAsStateWithLifecycle()
    val selectedIndex by viewModel.selectedIndex.collectAsStateWithLifecycle()
    val progress by viewModel.progressState.collectAsStateWithLifecycle()

    val checkedMap = remember(checked) { checked.toMap() }
    val listState = rememberLazyListState()
    val targetIndex = (selectedIndex ?: 0).coerceIn(0, (values.size - 1).coerceAtLeast(0))
    val focusRequester = remember { FocusRequester() }

    LaunchedEffect(values.size, targetIndex) {
        if (values.isNotEmpty()) {
            listState.scrollToItem(targetIndex)
            delay(80)
            focusRequester.requestFocus()
        }
    }

    GuidedScaffold(
        title = title,
        description = description,
        translucent = true,
    ) {
        if (values.isEmpty()) {
            Box(modifier = Modifier.fillMaxWidth()) {
                if (progress) {
                    CircularProgressIndicator(
                        color = TvColors.textDefault,
                        strokeWidth = 2.dp,
                        modifier = Modifier.size(36.dp),
                    )
                }
            }
        } else {
            LazyColumn(
                state = listState,
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth(),
            ) {
                itemsIndexed(values) { index, value ->
                    GuidedActionRow(
                        title = value,
                        onClick = {
                            val isChecked = checkedMap[index] ?: false
                            viewModel.setSelected(index, !isChecked)
                        },
                        showCheck = true,
                        checked = checkedMap[index] ?: false,
                        focusRequester = if (index == targetIndex) focusRequester else null,
                    )
                }
            }
        }
        GuidedButtonsRow {
            TvButton(
                text = "Ок",
                onClick = viewModel::applyValues,
                primary = true,
            )
            TvButton(
                text = "Сбросить",
                onClick = viewModel::resetSelected,
            )
        }
    }
}

@Composable
fun SearchSortScreen(sort: SearchForm.Sort) {
    val extra = remember(sort) { SearchSortExtra(sort) }
    val viewModel: SearchSortViewModel = koinViewModel { parametersOf(extra) }
    ObserveLifecycle(viewModel)
    val titles by viewModel.titlesData.collectAsStateWithLifecycle()
    val selectedIndex by viewModel.selectedIndex.collectAsStateWithLifecycle()
    val focusRequester = remember { FocusRequester() }

    LaunchedEffect(selectedIndex, titles.size) {
        if (titles.isNotEmpty()) {
            delay(60)
            focusRequester.requestFocus()
        }
    }

    GuidedScaffold(
        title = "Сортировка",
        description = "Выберите порядок сортировки",
        translucent = true,
    ) {
        titles.forEachIndexed { index, title ->
            GuidedActionRow(
                title = title,
                selected = index == selectedIndex,
                onClick = { viewModel.applySort(index) },
                focusRequester = if (index == (selectedIndex ?: 0)) focusRequester else null,
            )
        }
    }
}

@Composable
fun SearchCompletedScreen(onlyCompleted: Boolean) {
    val extra = remember(onlyCompleted) { SearchCompletedExtra(onlyCompleted) }
    val viewModel: SearchCompletedViewModel = koinViewModel { parametersOf(extra) }
    ObserveLifecycle(viewModel)
    val titles by viewModel.titlesData.collectAsStateWithLifecycle()
    val selectedIndex by viewModel.selectedIndex.collectAsStateWithLifecycle()
    val focusRequester = remember { FocusRequester() }

    LaunchedEffect(selectedIndex, titles.size) {
        if (titles.isNotEmpty()) {
            delay(60)
            focusRequester.requestFocus()
        }
    }

    GuidedScaffold(
        title = "Завершенность",
        description = "Показывать только завершенные релизы?",
        translucent = true,
    ) {
        titles.forEachIndexed { index, title ->
            GuidedActionRow(
                title = title,
                selected = index == selectedIndex,
                onClick = { viewModel.applySort(index) },
                focusRequester = if (index == (selectedIndex ?: 0)) focusRequester else null,
            )
        }
    }
}

@Composable
fun UpdateSourceScreenContent() {
    val viewModel: UpdateSourceViewModel = koinViewModel()
    ObserveLifecycle(viewModel)
    val sources by viewModel.sourcesData.collectAsStateWithLifecycle()
    val focusRequester = remember { FocusRequester() }

    LaunchedEffect(sources.size) {
        if (sources.isNotEmpty()) {
            delay(60)
            focusRequester.requestFocus()
        }
    }

    GuidedScaffold(
        title = "Источник обновления",
        description = "Выберите, откуда скачать обновление",
        translucent = true,
    ) {
        sources.forEachIndexed { index, link ->
            GuidedActionRow(
                title = link.name,
                onClick = { viewModel.onLinkClick(index) },
                focusRequester = if (index == 0) focusRequester else null,
            )
        }
    }
}

@Composable
fun DetailOtherScreen(releaseId: ReleaseId) {
    val extra = remember(releaseId) { DetailExtra(releaseId) }
    val viewModel: DetailOtherViewModel = koinViewModel { parametersOf(extra) }
    ObserveLifecycle(viewModel)
    val focusRequester = remember { FocusRequester() }

    GuidedScaffold(
        title = "Другие действия",
        description = "Управление историей просмотров релиза",
        translucent = true,
    ) {
        GuidedActionRow(
            title = "Сбросить историю просмотров",
            onClick = viewModel::onClearClick,
            focusRequester = focusRequester,
            autoFocus = true,
        )
        GuidedActionRow(
            title = "Отметить всё как просмотренное",
            onClick = viewModel::onMarkClick,
        )
    }
}

@Composable
fun PlayerQualityScreen(releaseId: ReleaseId, episodeId: EpisodeId?) {
    val extra = remember(releaseId, episodeId) { PlayerExtra(releaseId, episodeId) }
    val viewModel: PlayerQualityViewModel = koinViewModel { parametersOf(extra) }
    ObserveLifecycle(viewModel)
    val available by viewModel.availableData.collectAsStateWithLifecycle()
    val selected by viewModel.selectedData.collectAsStateWithLifecycle()
    val focusRequester = remember { FocusRequester() }

    val items = remember(available) {
        available.mapNotNull { id ->
            when (id) {
                PlayerQualityViewModel.SD_ACTION_ID -> Triple(id, "480p", R.drawable.ic_quality_sd_base)
                PlayerQualityViewModel.HD_ACTION_ID -> Triple(id, "720p", R.drawable.ic_quality_hd_base)
                PlayerQualityViewModel.FULL_HD_ACTION_ID -> Triple(id, "1080p", R.drawable.ic_quality_full_hd_base)
                else -> null
            }
        }
    }
    val focusId = selected?.takeIf { id -> items.any { it.first == id } } ?: items.firstOrNull()?.first

    LaunchedEffect(items.size, focusId) {
        if (items.isNotEmpty()) {
            delay(60)
            focusRequester.requestFocus()
        }
    }

    GuidedScaffold(
        title = "Качество",
        description = "Выберите качество видео",
        translucent = true,
    ) {
        items.forEach { (id, title, iconRes) ->
            GuidedActionRow(
                title = title,
                iconRes = iconRes,
                selected = id == selected,
                onClick = { viewModel.applyQuality(id) },
                focusRequester = if (id == focusId) focusRequester else null,
            )
        }
    }
}

@Composable
fun PlayerSpeedScreen() {
    val viewModel: PlayerSpeedViewModel = koinViewModel()
    ObserveLifecycle(viewModel)
    val state by viewModel.speedState.collectAsStateWithLifecycle()
    val focusRequester = remember { FocusRequester() }

    LaunchedEffect(state.selectedIndex, state.speeds.size) {
        if (state.speeds.isNotEmpty()) {
            delay(60)
            focusRequester.requestFocus()
        }
    }

    GuidedScaffold(
        title = "Скорость воспроизведения",
        description = "Выберите скорость воспроизведения",
        translucent = true,
    ) {
        state.speeds.forEachIndexed { index, speed ->
            val title = if (speed == 1.0f) "Нормальная" else "${speed}x"
            GuidedActionRow(
                title = title,
                selected = index == state.selectedIndex,
                onClick = { viewModel.applySpeed(index) },
                focusRequester = if (index == (state.selectedIndex ?: 0)) focusRequester else null,
            )
        }
    }
}

@Composable
fun PlayerEpisodesScreen(releaseId: ReleaseId, episodeId: EpisodeId?) {
    val extra = remember(releaseId, episodeId) { PlayerExtra(releaseId, episodeId) }
    val viewModel: PlayerEpisodesViewModel = koinViewModel { parametersOf(extra) }
    ObserveLifecycle(viewModel)
    val groups by viewModel.episodesData.collectAsStateWithLifecycle()
    val selectedAction by viewModel.selectedAction.collectAsStateWithLifecycle()

    val rows = remember(groups) {
        buildList<EpisodeRow> {
            if (groups.size <= 1) {
                groups.firstOrNull()?.actions?.forEach { add(EpisodeRow.Action(it)) }
            } else {
                groups.forEach { group ->
                    add(EpisodeRow.GroupTitle(group.title))
                    group.actions.forEach { add(EpisodeRow.Action(it)) }
                }
            }
        }
    }
    val selectedIndex = remember(rows, selectedAction) {
        rows.indexOfFirst { it is EpisodeRow.Action && it.action.id == selectedAction?.id }
            .takeIf { it >= 0 }
            ?: rows.indexOfFirst { it is EpisodeRow.Action }.coerceAtLeast(0)
    }
    val listState = rememberLazyListState()
    val focusRequester = remember { FocusRequester() }

    LaunchedEffect(rows.size, selectedIndex) {
        if (rows.isNotEmpty()) {
            listState.scrollToItem(selectedIndex)
            delay(80)
            focusRequester.requestFocus()
        }
    }

    GuidedScaffold(
        title = "Серии",
        description = "Выберите серию для просмотра",
        translucent = true,
    ) {
        LazyColumn(
            state = listState,
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth(),
        ) {
            itemsIndexed(rows) { index, row ->
                when (row) {
                    is EpisodeRow.GroupTitle -> {
                        Text(
                            text = row.title,
                            color = TvColors.textSecond,
                            fontSize = 14.sp,
                            modifier = Modifier.padding(start = 16.dp, top = 16.dp, bottom = 6.dp),
                        )
                    }

                    is EpisodeRow.Action -> {
                        val action = row.action
                        GuidedActionRow(
                            title = action.title,
                            description = action.description,
                            selected = action.id == selectedAction?.id,
                            onClick = { viewModel.applyEpisode(action.id) },
                            focusRequester = if (index == selectedIndex) focusRequester else null,
                        )
                    }
                }
            }
        }
    }
}

private sealed interface EpisodeRow {
    data class GroupTitle(val title: String) : EpisodeRow
    data class Action(val action: PlayerEpisodesViewModel.Action) : EpisodeRow
}

@Composable
fun PlayerEndEpisodeScreen(releaseId: ReleaseId, episodeId: EpisodeId?) {
    val extra = remember(releaseId, episodeId) { PlayerExtra(releaseId, episodeId) }
    val viewModel: EndEpisodeViewModel = koinViewModel { parametersOf(extra) }
    ObserveLifecycle(viewModel)
    val focusRequester = remember { FocusRequester() }

    GuidedScaffold(
        title = "Серия завершена",
        description = "",
        translucent = true,
    ) {
        GuidedActionRow(
            title = "Начать серию заново",
            onClick = viewModel::onReplayClick,
            focusRequester = focusRequester,
            autoFocus = true,
        )
        GuidedActionRow(
            title = "Включить следующую серию",
            onClick = viewModel::onNextClick,
        )
    }
}

@Composable
fun PlayerEndSeasonScreen(releaseId: ReleaseId, episodeId: EpisodeId?) {
    val extra = remember(releaseId, episodeId) { PlayerExtra(releaseId, episodeId) }
    val viewModel: EndSeasonViewModel = koinViewModel { parametersOf(extra) }
    ObserveLifecycle(viewModel)
    val focusRequester = remember { FocusRequester() }

    GuidedScaffold(
        title = "Просмотр завершен",
        description = "",
        translucent = true,
    ) {
        GuidedActionRow(
            title = "Начать серию заново",
            onClick = viewModel::onReplayEpisodeClick,
            focusRequester = focusRequester,
            autoFocus = true,
        )
        GuidedActionRow(
            title = "Начать с первой серии",
            onClick = viewModel::onReplaySeasonClick,
        )
        GuidedActionRow(
            title = "Закрыть плеер",
            onClick = viewModel::onCloseClick,
        )
    }
}
