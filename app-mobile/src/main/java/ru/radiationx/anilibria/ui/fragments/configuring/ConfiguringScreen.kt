package ru.radiationx.anilibria.ui.fragments.configuring

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.res.colorResource
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.DpSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.platform.LocalDensity
import ru.radiationx.anilibria.R
import ru.radiationx.anilibria.ui.compose.AppComposeTheme
import ru.radiationx.anilibria.ui.compose.AppLoadingIndicator
import ru.radiationx.anilibria.ui.compose.LocalAppComposeColors
import ru.radiationx.data.entity.common.ConfigScreenState

@Composable
fun ConfiguringScreen(
    state: ConfigScreenState,
    onRefreshClick: () -> Unit,
    onSkipClick: () -> Unit,
    onNextClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val colors = LocalAppComposeColors.current
    BoxWithConstraints(
        modifier = modifier
            .fillMaxSize()
            .background(colors.surface)
    ) {
        val density = LocalDensity.current
        val logo = painterResource(R.drawable.alib_splash_fg)
        val logoSize = logo.intrinsicSize.toDpSize(density)
        val contentTop = (maxHeight - logoSize.height) / 2
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(top = contentTop),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Image(
                painter = logo,
                contentDescription = null,
                colorFilter = ColorFilter.tint(colorResource(R.color.alib_red)),
            )
            if (!state.needRefresh) {
                Spacer(Modifier.height(24.dp))
                AppLoadingIndicator(modifier = Modifier.size(48.dp))
            }
            Spacer(Modifier.height(16.dp))
            Text(
                text = "Обновление конфигурации",
                color = colors.textPrimary,
                fontSize = 18.sp,
                textAlign = TextAlign.Center,
                modifier = Modifier.padding(horizontal = 48.dp),
            )
        }

        Column(
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .fillMaxWidth()
                .padding(bottom = 24.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Text(
                text = state.status,
                color = colors.textSecondary,
                fontSize = 14.sp,
                textAlign = TextAlign.Center,
                maxLines = 5,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 24.dp)
                    .padding(bottom = 24.dp),
            )
            if (state.needRefresh) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 24.dp),
                    horizontalArrangement = Arrangement.spacedBy(16.dp),
                ) {
                    Button(
                        onClick = onRefreshClick,
                        shape = RoundedCornerShape(4.dp),
                        modifier = Modifier
                            .weight(1f)
                            .height(48.dp),
                        colors = ButtonDefaults.buttonColors(
                            containerColor = colors.accent,
                            contentColor = colors.onAccent,
                        ),
                        border = BorderStroke(1.dp, colors.outline),
                    ) {
                        Text("Повторить".uppercase(), fontSize = 14.sp)
                    }
                    OutlinedButton(
                        onClick = onSkipClick,
                        shape = RoundedCornerShape(4.dp),
                        modifier = Modifier
                            .weight(1f)
                            .height(48.dp),
                        border = BorderStroke(1.dp, colors.outline),
                        colors = ButtonDefaults.outlinedButtonColors(contentColor = colors.accent),
                    ) {
                        Text("Пропустить".uppercase(), fontSize = 14.sp)
                    }
                }
                Spacer(Modifier.height(8.dp))
                OutlinedButton(
                    onClick = onNextClick,
                    shape = RoundedCornerShape(4.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 24.dp)
                        .height(48.dp),
                    border = BorderStroke(1.dp, colors.outline),
                    colors = ButtonDefaults.outlinedButtonColors(contentColor = colors.accent),
                ) {
                    Text(
                        text = (if (state.hasNext) "Следующий шаг" else "Начать проверку заново").uppercase(),
                        fontSize = 14.sp,
                    )
                }
            }
        }
    }
}

private fun Size.toDpSize(density: Density): DpSize = with(density) {
    DpSize(width.toDp(), height.toDp())
}

@Preview(showBackground = true, widthDp = 390, heightDp = 780)
@Composable
private fun ConfiguringScreenLoadingPreview() {
    AppComposeTheme {
        ConfiguringScreen(
            state = ConfigScreenState(status = "Проверка доступности API…"),
            onRefreshClick = {},
            onSkipClick = {},
            onNextClick = {},
        )
    }
}

@Preview(showBackground = true, widthDp = 390, heightDp = 780)
@Composable
private fun ConfiguringScreenRefreshPreview() {
    AppComposeTheme {
        ConfiguringScreen(
            state = ConfigScreenState(
                status = "Не удалось загрузить конфигурацию",
                needRefresh = true,
                hasNext = true,
            ),
            onRefreshClick = {},
            onSkipClick = {},
            onNextClick = {},
        )
    }
}
