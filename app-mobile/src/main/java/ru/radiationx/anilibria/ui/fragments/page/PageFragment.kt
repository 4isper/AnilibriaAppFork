package ru.radiationx.anilibria.ui.fragments.page

import android.net.http.SslError
import android.os.Bundle
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.webkit.SslErrorHandler
import android.webkit.WebResourceResponse
import android.webkit.WebView
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.ComposeView
import androidx.compose.ui.platform.ViewCompositionStrategy
import androidx.fragment.app.Fragment
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import org.koin.android.ext.android.inject
import org.koin.androidx.viewmodel.ext.android.viewModel
import org.koin.core.context.GlobalContext
import org.koin.core.parameter.parametersOf
import ru.radiationx.anilibria.apptheme.AppThemeController
import ru.radiationx.anilibria.extension.generateWithTheme
import ru.radiationx.anilibria.extension.getWebStyleType
import ru.radiationx.anilibria.navigation.composeRouter
import ru.radiationx.anilibria.ui.common.Templates
import ru.radiationx.anilibria.ui.compose.AppComposeTheme
import ru.radiationx.anilibria.ui.compose.LocalAppComposeColors
import ru.radiationx.anilibria.ui.compose.rememberScreenInsetsPadding
import ru.radiationx.anilibria.ui.widgets.ExtendedWebView
import ru.radiationx.data.datasource.remote.address.ApiConfig
import ru.radiationx.data.datasource.remote.api.PageApi
import ru.radiationx.shared.ktx.android.WebResourceErrorCompat
import ru.radiationx.shared.ktx.android.WebResourceRequestCompat
import ru.radiationx.shared.ktx.android.WebViewClientCompat
import ru.radiationx.shared.ktx.android.getExtraNotNull
import ru.radiationx.shared.ktx.android.putExtra
import ru.radiationx.shared.ktx.android.setWebViewClientCompat
import ru.radiationx.shared.ktx.android.toBase64
import ru.radiationx.shared.ktx.android.toException
import ru.radiationx.shared_app.common.SystemUtils
import timber.log.Timber

class PageFragment : Fragment(), ExtendedWebView.JsLifeCycleListener {

    companion object {
        private const val ARG_PATH: String = "page_path"
        private const val ARG_TITLE: String = "page_title"
        private const val WEB_VIEW_SCROLL_Y = "wvsy"

        fun newInstance(pageTitle: String, title: String? = null) = PageFragment().putExtra {
            putString(ARG_PATH, pageTitle)
            putString(ARG_TITLE, title)
        }
    }

    private val argPath by lazy { getExtraNotNull<String>(ARG_PATH) }

    private val viewModel by viewModel<PageViewModel> {
        parametersOf(PageExtra(path = argPath), composeRouter())
    }

    private var pageTitle: String? = null

    private val appThemeController by inject<AppThemeController>()

    private val apiConfig by inject<ApiConfig>()

    private val systemUtils by inject<SystemUtils>()

    private var webViewScrollPos = 0

    private var webView: ExtendedWebView? = null

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        arguments?.let {
            pageTitle = it.getString(ARG_TITLE, null)
        }
    }

    override fun onCreateView(
        inflater: LayoutInflater,
        container: ViewGroup?,
        savedInstanceState: Bundle?,
    ): View {
        webViewScrollPos = savedInstanceState?.getInt(WEB_VIEW_SCROLL_Y, 0) ?: 0
        return ComposeView(requireContext()).apply {
            setViewCompositionStrategy(ViewCompositionStrategy.DisposeOnViewTreeLifecycleDestroyed)
            setContent {
                AppComposeTheme {
                    val state by viewModel.state.collectAsStateWithLifecycle()
                    val colors = LocalAppComposeColors.current
                    val insets = rememberScreenInsetsPadding()
                    var currentWebView by remember { mutableStateOf<ExtendedWebView?>(null) }
                    val content = state.data?.content

                    LaunchedEffect(content, currentWebView) {
                        val view = currentWebView
                        if (content != null && view != null) {
                            view.evalJs("ViewModel.setText('content','${content.toBase64()}');")
                        }
                    }
                    LaunchedEffect(Unit) {
                        appThemeController
                            .observeTheme()
                            .collect { theme ->
                                webView?.evalJs("changeStyleType(\"${theme.getWebStyleType()}\")")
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
                                setupWebView(view)
                                currentWebView = view
                            },
                            onWebViewDisposed = {
                                currentWebView = null
                                webView = null
                            },
                            modifier = Modifier.padding(insets),
                        )
                    }
                }
            }
        }
    }

    private fun resolveTitle(): String = when (argPath) {
        PageApi.PAGE_PATH_TEAM -> "Команда проекта"
        PageApi.PAGE_PATH_DONATE -> "Поддержать"
        else -> pageTitle ?: "Статическая страница"
    }

    private fun setupWebView(view: ExtendedWebView) {
        webView = view
        view.setJsLifeCycleListener(this)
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
                onPageError(error.toException())
            }

            override fun onReceivedHttpError(
                view: WebView,
                request: WebResourceRequestCompat,
                errorResponse: WebResourceResponse,
            ) {
                super.onReceivedHttpError(view, request, errorResponse)
                if (view.url == request.url.toString()) {
                    onPageError(errorResponse.toException(request))
                }
            }

            override fun onReceivedError(
                view: WebView,
                request: WebResourceRequestCompat,
                error: WebResourceErrorCompat,
            ) {
                super.onReceivedError(view, request, error)
                if (view.url == request.url.toString()) {
                    onPageError(error.toException(request))
                }
            }
        }
        view.setWebViewClientCompat(webViewClient)
        val template = GlobalContext.get().get<Templates>().staticPageTemplate
        view.easyLoadData(
            apiConfig.siteUrl,
            template.generateWithTheme(appThemeController.getTheme())
        )
    }

    private fun onPageError(error: Exception) {
        Timber.e(error, "onPageError")
    }

    override fun onResume() {
        super.onResume()
        webView?.onResume()
    }

    override fun onPause() {
        super.onPause()
        webView?.onPause()
    }

    override fun onSaveInstanceState(outState: Bundle) {
        super.onSaveInstanceState(outState)
        webView?.let { view ->
            outState.putInt(WEB_VIEW_SCROLL_Y, view.scrollY)
        }
    }

    override fun onDestroyView() {
        webView?.endWork()
        webView?.setJsLifeCycleListener(null)
        webView?.setWebViewClientCompat(null)
        webView = null
        super.onDestroyView()
    }

    override fun onDomContentComplete(actions: ArrayList<String>) {
    }

    override fun onPageComplete(actions: ArrayList<String>) {
        webView?.syncWithJs {
            webView?.scrollTo(0, webViewScrollPos)
        }
    }
}
