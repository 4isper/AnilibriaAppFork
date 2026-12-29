package ru.radiationx.anilibria.ui.fragments.comments

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import android.view.View
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import ru.radiationx.anilibria.R
import ru.radiationx.anilibria.ui.common.webpage.WebPageViewState
import ru.radiationx.anilibria.ui.compose.LocalAppComposeColors
import ru.radiationx.anilibria.ui.compose.rememberDrawableBitmap
import ru.radiationx.anilibria.ui.widgets.ExtendedWebView

/**
 * Комментарии ВКонтакте (WebView) с Compose-оверлеями загрузки и ошибок.
 */
@Composable
fun VkCommentsScreen(
    state: VkCommentsScreenState,
    onReloadPage: () -> Unit,
    onReloadData: () -> Unit,
    onCloseVkBlocked: () -> Unit,
    onCloseJsError: () -> Unit,
    onWebViewCreated: (ExtendedWebView) -> Unit,
    onWebViewDisposed: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val colors = LocalAppComposeColors.current
    val anyLoading = state.data.loading || state.pageState == WebPageViewState.Loading
    val pageError = state.pageState as? WebPageViewState.Error
    val showWebView = state.pageState == WebPageViewState.Success &&
        !anyLoading &&
        pageError == null &&
        !state.vkBlockedVisible &&
        state.data.error == null &&
        !state.jsErrorVisible
    Box(
        modifier = modifier
            .fillMaxSize()
            .background(colors.surface)
    ) {
        AndroidView(
            factory = { context ->
                ExtendedWebView(context).also(onWebViewCreated)
            },
            update = { view ->
                view.visibility = if (showWebView) View.VISIBLE else View.INVISIBLE
            },
            onRelease = { onWebViewDisposed() },
            modifier = Modifier.fillMaxSize(),
        )

        if (anyLoading) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(colors.surface),
                contentAlignment = Alignment.Center,
            ) {
                CircularProgressIndicator(
                    modifier = Modifier.size(48.dp),
                    color = colors.accent,
                    strokeWidth = 3.dp,
                )
            }
        }
        if (pageError != null) {
            CommentsScreenHolder(
                title = "Не удалось загрузить страницу",
                subtitle = pageError.error.description,
                primaryText = "Обновить",
                onPrimaryClick = onReloadPage,
            )
        }
        if (state.vkBlockedVisible) {
            CommentsScreenHolder(
                title = "Нет доступа к vk.com",
                subtitle = "Комментарии могут не работать",
                secondaryText = "Скрыть предупреждение",
                onSecondaryClick = onCloseVkBlocked,
            )
        }
        if (state.data.error != null) {
            CommentsScreenHolder(
                title = "Не удалось загрузить данные",
                primaryText = "Обновить",
                onPrimaryClick = onReloadData,
            )
        }
        if (state.jsErrorVisible) {
            CommentsScreenHolder(
                subtitle = "Обнаружены проблемы с виджетом комментариев ВКонтакте. Комментарии могут работать неправильно или вообще не работать.",
                primaryText = "Ок",
                onPrimaryClick = onCloseJsError,
            )
        }
    }
}

@Composable
private fun CommentsScreenHolder(
    title: String? = null,
    subtitle: String? = null,
    primaryText: String? = null,
    secondaryText: String? = null,
    onPrimaryClick: (() -> Unit)? = null,
    onSecondaryClick: (() -> Unit)? = null,
) {
    val colors = LocalAppComposeColors.current
    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(colors.surface),
        contentAlignment = Alignment.Center,
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 24.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            val icon = rememberDrawableBitmap(R.drawable.ic_alert_outline, sizeDp = 96)
            if (icon != null) {
                Image(
                    bitmap = icon,
                    contentDescription = null,
                    colorFilter = ColorFilter.tint(colors.textSecondary),
                    modifier = Modifier.size(96.dp),
                )
            }
            if (title != null) {
                Spacer(Modifier.height(24.dp))
                Text(
                    text = title,
                    color = colors.textPrimary,
                    fontSize = 20.sp,
                    textAlign = TextAlign.Center,
                    modifier = Modifier.fillMaxWidth(),
                )
            }
            if (subtitle != null) {
                Spacer(Modifier.height(16.dp))
                Text(
                    text = subtitle,
                    color = colors.textSecondary,
                    fontSize = 16.sp,
                    lineHeight = 22.sp,
                    textAlign = TextAlign.Center,
                    modifier = Modifier.fillMaxWidth(),
                )
            }
            if (primaryText != null && onPrimaryClick != null) {
                Spacer(Modifier.height(24.dp))
                Button(
                    onClick = onPrimaryClick,
                    shape = RoundedCornerShape(4.dp),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = colors.accent,
                        contentColor = colors.onAccent,
                    ),
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(48.dp),
                ) {
                    Text(text = primaryText, fontSize = 14.sp)
                }
            }
            if (secondaryText != null && onSecondaryClick != null) {
                Spacer(Modifier.height(8.dp))
                OutlinedButton(
                    onClick = onSecondaryClick,
                    shape = RoundedCornerShape(4.dp),
                    border = BorderStroke(1.dp, colors.outline),
                        colors = ButtonDefaults.outlinedButtonColors(contentColor = colors.accent),
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(48.dp),
                ) {
                    Text(text = secondaryText.uppercase(), fontSize = 14.sp)
                }
            }
        }
    }
}
