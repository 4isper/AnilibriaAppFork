package ru.radiationx.anilibria.ui.fragments.auth

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import ru.radiationx.anilibria.R
import ru.radiationx.anilibria.ui.common.webpage.WebPageViewState
import ru.radiationx.anilibria.ui.compose.AppIcons
import ru.radiationx.anilibria.ui.compose.LocalAppComposeColors
import ru.radiationx.anilibria.ui.compose.rememberDrawableBitmap
import ru.radiationx.anilibria.ui.widgets.ExtendedWebView

/**
 * Общий Compose-экран WebView-авторизации (AuthSocial/AuthVk): WebView в
 * AndroidView + Compose-оверлеи загрузки/ошибки/подтверждения cookie.
 */
@Composable
fun AuthWebScreen(
    pageState: WebPageViewState,
    isAuthProgress: Boolean,
    showClearCookies: Boolean,
    url: String?,
    pattern: String?,
    onPatternChange: (String?) -> Unit,
    onWebViewCreated: (ExtendedWebView) -> Unit,
    onReload: () -> Unit,
    onContinueClick: () -> Unit,
    onClearDataClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val colors = LocalAppComposeColors.current
    var webView by remember { mutableStateOf<ExtendedWebView?>(null) }
    val currentPatternChange by rememberUpdatedState(onPatternChange)
    val currentWebViewCreated by rememberUpdatedState(onWebViewCreated)

    LaunchedEffect(url, webView) {
        val view = webView
        if (url != null && view != null) {
            currentPatternChange(pattern)
            view.loadUrl(url)
        }
    }

    Box(
        modifier = modifier
            .fillMaxSize()
            .background(colors.surface)
    ) {
        AndroidView(
            factory = { context ->
                ExtendedWebView(context).also { view ->
                    currentWebViewCreated(view)
                    webView = view
                }
            },
            modifier = Modifier.fillMaxSize(),
        )

        val loading = isAuthProgress || pageState == WebPageViewState.Loading
        when {
            loading -> Box(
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

            pageState is WebPageViewState.Error -> AuthScreenHolder(
                iconRes = R.drawable.ic_alert_outline,
                title = "Не удалось загрузить данные",
                primaryText = "Обновить",
                onPrimaryClick = onReload,
            )

            showClearCookies -> AuthScreenHolder(
                iconRes = R.drawable.ic_information,
                subtitle = "Обнаружен автоматический вход по старым данным авторизации. Хотите продолжить?",
                primaryText = "Продолжить",
                secondaryText = "Ввести другие данные",
                onPrimaryClick = onContinueClick,
                onSecondaryClick = onClearDataClick,
            )
        }
    }
}

@Composable
private fun AuthScreenHolder(
    iconRes: Int,
    title: String? = null,
    subtitle: String? = null,
    primaryText: String,
    secondaryText: String? = null,
    onPrimaryClick: () -> Unit,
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
            val icon = rememberDrawableBitmap(iconRes, sizeDp = 96)
            if (icon != null) {
                androidx.compose.foundation.Image(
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

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AuthAccountErrorSheet(
    onDismiss: () -> Unit,
) {
    val colors = LocalAppComposeColors.current
    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
        containerColor = colors.surface,
        contentColor = colors.textPrimary,
    ) {
        Text(
            text = "Не найден связанный аккаунт.\n\nЕсли у вас уже есть аккаунт на сайте AniLibria.tv, то привяжите этот аккаунт в личном кабинете.\n\nЕсли аккаунта нет, то зарегистрируйте его на сайте.",
            color = colors.textPrimary,
            fontSize = 16.sp,
            lineHeight = 24.sp,
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 24.dp, vertical = 8.dp),
        )
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp),
            horizontalArrangement = androidx.compose.foundation.layout.Arrangement.End,
        ) {
            TextButton(onClick = onDismiss) {
                Text(
                    text = "Перейти",
                    color = colors.accent,
                    fontSize = 14.sp,
                    fontWeight = FontWeight.Bold,
                )
            }
            TextButton(onClick = onDismiss) {
                Text(
                    text = "Отмена",
                    color = colors.accent,
                    fontSize = 14.sp,
                    fontWeight = FontWeight.Bold,
                )
            }
        }
        Spacer(Modifier.height(16.dp))
    }
}
