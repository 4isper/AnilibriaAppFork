package ru.radiationx.anilibria.ui.fragments.page

import android.net.http.SslError
import android.webkit.SslErrorHandler
import android.webkit.WebResourceResponse
import android.webkit.WebView
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalLifecycleOwner
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import org.koin.androidx.compose.koinViewModel
import org.koin.core.parameter.parametersOf
import ru.radiationx.anilibria.apptheme.AppThemeController
import ru.radiationx.anilibria.extension.generateWithTheme
import ru.radiationx.anilibria.extension.getWebStyleType
import ru.radiationx.anilibria.navigation.AppNavigator
import ru.radiationx.anilibria.ui.common.Templates
import ru.radiationx.anilibria.ui.compose.LocalAppComposeColors
import ru.radiationx.anilibria.ui.compose.rememberScreenInsetsPadding
import ru.radiationx.anilibria.ui.navigation.koinGet
import ru.radiationx.anilibria.ui.widgets.ExtendedWebView
import ru.radiationx.data.datasource.remote.address.ApiConfig
import ru.radiationx.data.datasource.remote.api.PageApi
import ru.radiationx.shared.ktx.android.WebResourceErrorCompat
import ru.radiationx.shared.ktx.android.WebResourceRequestCompat
import ru.radiationx.shared.ktx.android.WebViewClientCompat
import ru.radiationx.shared.ktx.android.setWebViewClientCompat
import ru.radiationx.shared.ktx.android.toBase64
import ru.radiationx.shared.ktx.android.toException
import ru.radiationx.shared_app.common.SystemUtils
import timber.log.Timber

@Composable
fun PageRouteContent(
    path: String,
    titleArg: String?,
    navigator: AppNavigator,
) {
    val viewModel = koinViewModel<PageViewModel> {
        parametersOf(PageExtra(path = path), navigator)
    }
    val appThemeController = koinGet<AppThemeController>()
    val apiConfig = koinGet<ApiConfig>()
    val systemUtils = koinGet<SystemUtils>()
    val templates = koinGet<Templates>()

    val state by viewModel.state.collectAsStateWithLifecycle()
    val colors = LocalAppComposeColors.current
    val insets = rememberScreenInsetsPadding()
    var webView by remember { mutableStateOf<ExtendedWebView?>(null) }
    var webViewScrollPos by rememberSaveable { mutableIntStateOf(0) }
    val content = state.data?.content

    fun resolveTitle(): String = when (path) {
        PageApi.PAGE_PATH_TEAM -> "Команда проекта"
        PageApi.PAGE_PATH_DONATE -> "Поддержать"
        else -> titleArg ?: "Статическая страница"
    }

    LaunchedEffect(content, webView) {
        val view = webView
        if (content != null && view != null) {
            view.evalJs("ViewModel.setText('content','${content.toBase64()}');")
        }
    }
    LaunchedEffect(Unit) {
        appThemeController
            .observeTheme()
            .collect { theme -> webView?.evalJs("changeStyleType(\"${theme.getWebStyleType()}\")") }
    }

    val lifecycleOwner = LocalLifecycleOwner.current
    DisposableEffect(lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
            when (event) {
                Lifecycle.Event.ON_RESUME -> webView?.onResume()
                Lifecycle.Event.ON_PAUSE -> {
                    webView?.let { view ->
                        webViewScrollPos = view.scrollY
                        view.onPause()
                    }
                }

                else -> Unit
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose {
            lifecycleOwner.lifecycle.removeObserver(observer)
            webView?.endWork()
            webView?.setJsLifeCycleListener(null)
            webView?.setWebViewClientCompat(null)
            webView = null
        }
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(colors.background)
    ) {
        PageScreen(
            title = resolveTitle(),
            loading = state.loading,
            onBackClick = viewModel::onBackPressed,
            onWebViewCreated = { view ->
                webView = view
                view.setJsLifeCycleListener(object : ExtendedWebView.JsLifeCycleListener {
                    override fun onDomContentComplete(actions: ArrayList<String>?) {
                    }

                    override fun onPageComplete(actions: ArrayList<String>?) {
                        view.syncWithJs {
                            view.scrollTo(0, webViewScrollPos)
                        }
                    }
                })
                val webViewClient = object : WebViewClientCompat() {
                    override fun shouldOverrideUrlLoading(
                        view: WebView,
                        request: WebResourceRequestCompat,
                    ): Boolean {
                        systemUtils.externalLink(request.url.toString())
                        return true
                    }

                    override fun onPageFinished(view: WebView, url: String) {
                    }

                    override fun onReceivedSslError(
                        view: WebView,
                        handler: SslErrorHandler,
                        error: SslError,
                    ) {
                        super.onReceivedSslError(view, handler, error)
                        Timber.e(error.toException(), "onPageError")
                    }

                    override fun onReceivedHttpError(
                        view: WebView,
                        request: WebResourceRequestCompat,
                        errorResponse: WebResourceResponse,
                    ) {
                        super.onReceivedHttpError(view, request, errorResponse)
                        if (view.url == request.url.toString()) {
                            Timber.e(errorResponse.toException(request), "onPageError")
                        }
                    }

                    override fun onReceivedError(
                        view: WebView,
                        request: WebResourceRequestCompat,
                        error: WebResourceErrorCompat,
                    ) {
                        super.onReceivedError(view, request, error)
                        if (view.url == request.url.toString()) {
                            Timber.e(error.toException(request), "onPageError")
                        }
                    }
                }
                view.setWebViewClientCompat(webViewClient)
                val template = templates.staticPageTemplate
                view.easyLoadData(
                    apiConfig.siteUrl,
                    template.generateWithTheme(appThemeController.getTheme())
                )
            },
            onWebViewDisposed = { webView = null },
            modifier = Modifier.padding(insets),
        )
    }
}
