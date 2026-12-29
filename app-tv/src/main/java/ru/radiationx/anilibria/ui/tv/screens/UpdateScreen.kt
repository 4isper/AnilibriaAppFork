package ru.radiationx.anilibria.ui.tv.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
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
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import kotlinx.coroutines.delay
import org.koin.androidx.compose.koinViewModel
import ru.radiationx.anilibria.screen.update.UpdateViewModel
import ru.radiationx.anilibria.ui.tv.LoadingOverlay
import ru.radiationx.anilibria.ui.tv.LocalGuidedRouter
import ru.radiationx.anilibria.ui.tv.ObserveLifecycle
import ru.radiationx.anilibria.ui.tv.TvButton
import ru.radiationx.anilibria.ui.tv.TvColors
import ru.radiationx.anilibria.ui.tv.TvProgressBar
import ru.radiationx.data.entity.domain.updater.UpdateData

@Composable
fun UpdateScreenContent() {
    val viewModel: UpdateViewModel = koinViewModel()
    ObserveLifecycle(viewModel)

    val updateData by viewModel.updateData.collectAsStateWithLifecycle()
    val progressState by viewModel.progressState.collectAsStateWithLifecycle()
    val downloadShow by viewModel.downloadProgressShowState.collectAsStateWithLifecycle()
    val downloadProgress by viewModel.downloadProgressData.collectAsStateWithLifecycle()

    val buttonFocus = remember { FocusRequester() }
    val guidedStack = LocalGuidedRouter.current.stack
    var wasGuidedOpen by remember { mutableStateOf(false) }
    LaunchedEffect(progressState) {
        if (!progressState) {
            buttonFocus.requestFocus()
        }
    }
    LaunchedEffect(guidedStack.size) {
        if (guidedStack.isNotEmpty()) {
            wasGuidedOpen = true
        } else if (wasGuidedOpen) {
            wasGuidedOpen = false
            delay(60)
            buttonFocus.requestFocus()
        }
    }

    Box(modifier = Modifier.fillMaxSize()) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(horizontal = 48.dp),
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(120.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    text = "Обновление",
                    color = TvColors.textDefault,
                    fontSize = 34.sp,
                    modifier = Modifier.weight(1f),
                )
                Column(
                    horizontalAlignment = Alignment.End,
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    TvButton(
                        text = if (downloadShow) "Отмена" else "Установить",
                        onClick = viewModel::onActionClick,
                        focusRequester = buttonFocus,
                    )
                    if (downloadShow) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            TvProgressBar(
                                progress = if (downloadProgress <= 0) null else downloadProgress / 100f,
                                modifier = Modifier.width(200.dp),
                            )
                            Spacer(Modifier.width(8.dp))
                            Text(
                                text = "$downloadProgress%",
                                color = TvColors.textSecond,
                                fontSize = 12.sp,
                            )
                        }
                    }
                }
            }
            val description = remember(updateData) {
                updateData?.let { buildUpdateDescription(it) } ?: AnnotatedString("")
            }
            Text(
                text = description,
                color = TvColors.textSecond,
                fontSize = 16.sp,
                lineHeight = 21.sp,
                modifier = Modifier
                    .fillMaxSize()
                    .verticalScroll(rememberScrollState())
                    .padding(bottom = 48.dp),
            )
        }
        LoadingOverlay(visible = progressState)
    }
}

private fun buildUpdateDescription(data: UpdateData): AnnotatedString = buildAnnotatedString {
    appendParam("Версия", data.name.orEmpty())
    appendParam("Дата", data.date.orEmpty())
    append("\n")
    appendSection("Важно", data.important)
    appendSection("Добавлено", data.added)
    appendSection("Исправлено", data.fixed)
    appendSection("Изменено", data.changed)
}

private fun AnnotatedString.Builder.appendParam(title: String, value: String) {
    withStyle(SpanStyle(fontWeight = FontWeight.Bold, color = TvColors.textDefault)) {
        append("$title: ")
    }
    append(value)
    append("\n")
}

private fun AnnotatedString.Builder.appendSection(title: String, changes: List<String>) {
    if (changes.isEmpty()) return
    withStyle(SpanStyle(fontWeight = FontWeight.Bold, color = TvColors.textDefault)) {
        append(title)
    }
    append("\n")
    changes.forEachIndexed { index, line ->
        append("— ")
        append(line)
        if (index + 1 < changes.size) append("\n")
    }
    append("\n\n")
}
