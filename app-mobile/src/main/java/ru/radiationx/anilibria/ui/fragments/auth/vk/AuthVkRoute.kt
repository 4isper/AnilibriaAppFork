package ru.radiationx.anilibria.ui.fragments.auth.vk

import android.webkit.WebSettings
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import org.koin.androidx.compose.koinViewModel
import org.koin.core.parameter.parametersOf
import ru.radiationx.anilibria.navigation.AppNavigator
import ru.radiationx.anilibria.navigation.AuthVkRoute
import ru.radiationx.anilibria.ui.common.webpage.WebPageStateWebViewClient
import ru.radiationx.anilibria.ui.common.webpage.compositeWebViewClientOf
import ru.radiationx.anilibria.ui.compose.LocalAppComposeColors
import ru.radiationx.anilibria.ui.fragments.auth.AuthPatternWebViewClient
import ru.radiationx.anilibria.ui.fragments.auth.AuthWebScreen
import ru.radiationx.anilibria.ui.widgets.ExtendedWebView
import ru.radiationx.shared.ktx.android.setWebViewClientCompat

@Composable
fun AuthVkRouteContent(
    route: AuthVkRoute,
    navigator: AppNavigator,
) {
    val viewModel = koinViewModel<AuthVkViewModel> {
        parametersOf(AuthVkExtra(url = route.url), navigator)
    }
    val authPatternWebViewClient = remember(viewModel) {
        AuthPatternWebViewClient(viewModel::onSuccessAuthResult)
    }
    val webPageWebViewClient = remember(viewModel) {
        WebPageStateWebViewClient(viewModel::onPageStateChanged)
    }
    val compositeWebViewClient = remember(authPatternWebViewClient, webPageWebViewClient) {
        compositeWebViewClientOf(
            authPatternWebViewClient,
            webPageWebViewClient
        )
    }
    var webView by remember { mutableStateOf<ExtendedWebView?>(null) }

    DisposableEffect(Unit) {
        onDispose {
            webView?.setWebViewClientCompat(null)
            webView?.stopLoading()
            webView = null
        }
    }
    LaunchedEffect(viewModel) {
        viewModel.reloadEvent.collect {
            webView?.reload()
        }
    }

    val state by viewModel.state.collectAsStateWithLifecycle()
    val colors = LocalAppComposeColors.current

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(colors.surface)
    ) {
        val data = state.data
        AuthWebScreen(
            pageState = state.pageState,
            isAuthProgress = false,
            showClearCookies = state.showClearCookies,
            url = data?.url,
            pattern = data?.pattern,
            onPatternChange = { authPatternWebViewClient.resultPattern = it },
            onWebViewCreated = { view ->
                webView = view
                view.settings.apply {
                    cacheMode = WebSettings.LOAD_NO_CACHE
                }
                view.setWebViewClientCompat(compositeWebViewClient)
            },
            onReload = { webView?.reload() },
            onContinueClick = viewModel::onContinueClick,
            onClearDataClick = viewModel::onClearDataClick,
        )
    }
}
