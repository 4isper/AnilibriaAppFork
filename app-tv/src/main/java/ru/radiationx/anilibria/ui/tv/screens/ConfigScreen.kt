package ru.radiationx.anilibria.ui.tv.screens

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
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
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import kotlinx.coroutines.delay
import org.koin.androidx.compose.koinViewModel
import ru.radiationx.anilibria.R
import ru.radiationx.anilibria.screen.config.ConfiguringViewModel
import ru.radiationx.anilibria.ui.tv.ObserveLifecycle
import ru.radiationx.anilibria.ui.tv.TvButton
import ru.radiationx.anilibria.ui.tv.TvColors
import ru.radiationx.anilibria.ui.tv.TvLogo

@Composable
fun ConfigScreenContent() {
    val viewModel: ConfiguringViewModel = koinViewModel()
    ObserveLifecycle(viewModel)
    val screenState by viewModel.screenStateData.collectAsStateWithLifecycle()

    var started by remember { mutableStateOf(false) }
    var expanded by remember { mutableStateOf(false) }
    val titleAlpha by animateFloatAsState(if (expanded) 1f else 0f, tween(500), label = "configTitleAlpha")
    val repeatFocus = remember { FocusRequester() }

    LaunchedEffect(Unit) {
        expanded = true
        delay(500)
        if (!started) {
            started = true
            viewModel.startConfiguring()
        }
    }
    LaunchedEffect(screenState?.needRefresh) {
        if (screenState?.needRefresh == true) {
            delay(50)
            repeatFocus.requestFocus()
        }
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(TvColors.windowBackground),
    ) {
        Column(modifier = Modifier.fillMaxSize()) {
            Box(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth(),
                contentAlignment = Alignment.Center,
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.Center,
                ) {
                    TvLogo(size = 96.dp)
                    Spacer(Modifier.width(24.dp))
                    Text(
                        text = stringResource(R.string.config_logo_name),
                        color = TvColors.textDefault,
                        fontSize = 96.sp,
                        fontFamily = FontFamily.SansSerif,
                        modifier = Modifier.graphicsLayer { alpha = titleAlpha },
                    )
                }
            }
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(220.dp)
                    .padding(horizontal = 96.dp),
                contentAlignment = Alignment.Center,
            ) {
                val state = screenState
                if (state == null || !state.needRefresh) {
                    CircularProgressIndicator(
                        color = TvColors.baseIcon,
                        strokeWidth = 4.dp,
                        modifier = Modifier.height(48.dp),
                    )
                } else {
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        Text(
                            text = state.status,
                            color = TvColors.textDefault,
                            fontSize = 16.sp,
                            textAlign = TextAlign.Center,
                            modifier = Modifier.padding(bottom = 24.dp),
                        )
                        Row(
                            horizontalArrangement = Arrangement.spacedBy(16.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            TvButton(
                                text = stringResource(R.string.config_action_repeat),
                                onClick = viewModel::repeatCheck,
                                primary = true,
                                focusRequester = repeatFocus,
                            )
                            TvButton(
                                text = stringResource(R.string.config_action_skip),
                                onClick = viewModel::skipCheck,
                            )
                            TvButton(
                                text = if (state.hasNext) {
                                    stringResource(R.string.config_action_next)
                                } else {
                                    stringResource(R.string.config_action_restart)
                                },
                                onClick = viewModel::nextCheck,
                            )
                        }
                    }
                }
            }
        }
    }
}
