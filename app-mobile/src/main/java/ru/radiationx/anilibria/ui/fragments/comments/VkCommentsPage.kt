package ru.radiationx.anilibria.ui.fragments.comments

import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import org.koin.core.context.GlobalContext
import ru.radiationx.anilibria.apptheme.AppThemeController
import ru.radiationx.anilibria.extension.generateWithTheme
import ru.radiationx.anilibria.extension.getWebStyleType
import ru.radiationx.anilibria.ui.common.Templates
import ru.radiationx.anilibria.ui.widgets.ExtendedWebView
import ru.radiationx.shared.ktx.android.toBase64

/**
 * Страница комментариев ВКонтакте: загружает шаблон в WebView и обновляет тему.
 * Используется из [ru.radiationx.anilibria.ui.fragments.release.details.ReleaseScreen]
 * на второй странице pager'а.
 */
@Composable
fun VkCommentsPage(
    state: VkCommentsScreenState,
    onReloadPage: () -> Unit,
    onReloadData: () -> Unit,
    onCloseVkBlocked: () -> Unit,
    onCloseJsError: () -> Unit,
    onWebViewCreated: (ExtendedWebView) -> Unit,
    onWebViewDisposed: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val appThemeController = remember { GlobalContext.get().get<AppThemeController>() }
    var currentWebView by remember { mutableStateOf<ExtendedWebView?>(null) }
    val body = state.data.data

    LaunchedEffect(body, currentWebView) {
        val view = currentWebView
        if (body != null && view != null) {
            val template = GlobalContext.get().get<Templates>().vkCommentsTemplate
            view.easyLoadData(
                body.url,
                template.generateWithTheme(appThemeController.getTheme())
            )
            view.evalJs("ViewModel.setText('content','${body.script.toBase64()}');")
        }
    }
    LaunchedEffect(Unit) {
        appThemeController
            .observeTheme()
            .collect { theme ->
                currentWebView?.evalJs("changeStyleType(\"${theme.getWebStyleType()}\")")
            }
    }

    VkCommentsScreen(
        state = state,
        onReloadPage = onReloadPage,
        onReloadData = onReloadData,
        onCloseVkBlocked = onCloseVkBlocked,
        onCloseJsError = onCloseJsError,
        onWebViewCreated = { view ->
            onWebViewCreated(view)
            currentWebView = view
        },
        onWebViewDisposed = {
            currentWebView = null
            onWebViewDisposed()
        },
        modifier = modifier,
    )
}
