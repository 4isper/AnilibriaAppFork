package ru.radiationx.anilibria.ui.fragments.comments

import android.os.Bundle
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.webkit.CookieManager
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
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
import kotlinx.coroutines.flow.onEach
import org.koin.android.ext.android.inject
import org.koin.androidx.viewmodel.ext.android.viewModel
import org.koin.core.context.GlobalContext
import org.koin.core.parameter.parametersOf
import ru.radiationx.anilibria.R
import ru.radiationx.anilibria.apptheme.AppThemeController
import ru.radiationx.anilibria.extension.generateWithTheme
import ru.radiationx.anilibria.extension.getWebStyleType
import ru.radiationx.anilibria.navigation.composeRouter
import ru.radiationx.anilibria.ui.common.Templates
import ru.radiationx.anilibria.ui.common.webpage.WebPageStateWebViewClient
import ru.radiationx.anilibria.ui.common.webpage.compositeWebViewClientOf
import ru.radiationx.anilibria.ui.compose.AppComposeTheme
import ru.radiationx.anilibria.ui.compose.LocalAppComposeColors
import ru.radiationx.anilibria.ui.fragments.TopScroller
import ru.radiationx.anilibria.ui.fragments.comments.webview.VkWebChromeClient
import ru.radiationx.anilibria.ui.fragments.comments.webview.VkWebViewClient
import ru.radiationx.anilibria.ui.fragments.release.details.requireReleaseExtra
import ru.radiationx.anilibria.ui.widgets.ExtendedWebView
import ru.radiationx.data.datasource.remote.IClient
import ru.radiationx.data.di.MainClientQualifier
import ru.radiationx.shared.ktx.android.launchInResumed
import ru.radiationx.shared.ktx.android.setWebViewClientCompat
import ru.radiationx.shared.ktx.android.toBase64
import ru.radiationx.shared_app.common.SystemUtils

class LazyVkCommentsFragment : Fragment(), TopScroller {

    companion object {
        const val WEB_VIEW_SCROLL_Y = "wvsy"
    }

    private val viewModel by viewModel<VkCommentsViewModel> {
        parametersOf(requireReleaseExtra(), composeRouter())
    }

    private val appThemeController by inject<AppThemeController>()

    private val systemUtils by inject<SystemUtils>()

    private var webViewScrollPos = 0

    private var webView: ExtendedWebView? = null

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
                                webView?.evalJs("changeStyleType(\"${theme.getWebStyleType()}\")")
                            }
                    }

                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .background(colors.surface)
                    ) {
                        VkCommentsScreen(
                            state = state,
                            onReloadPage = viewModel::pageReload,
                            onReloadData = viewModel::refresh,
                            onCloseVkBlocked = viewModel::closeVkBlockedError,
                            onCloseJsError = viewModel::closeJsError,
                            onWebViewCreated = { view ->
                                setupWebView(view)
                                currentWebView = view
                            },
                            onWebViewDisposed = {
                                currentWebView = null
                                webView = null
                            },
                        )
                    }
                }
            }
        }
    }

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        super.onViewCreated(view, savedInstanceState)
        viewModel.reloadEvent.onEach {
            webView?.reload()
        }.launchInResumed(viewLifecycleOwner)
    }

    private fun setupWebView(view: ExtendedWebView) {
        webView = view
        val jsListener = object : ExtendedWebView.JsLifeCycleListener {
            override fun onDomContentComplete(actions: ArrayList<String>?) {
            }

            override fun onPageComplete(actions: ArrayList<String>?) {
                view.syncWithJs {
                    view.scrollTo(0, webViewScrollPos)
                }
            }
        }
        view.setJsLifeCycleListener(jsListener)
        view.settings.apply {
            databaseEnabled = true
        }
        val webViewClient = compositeWebViewClientOf(
            WebPageStateWebViewClient { viewModel.onNewPageState(it) },
            VkWebViewClient(
                viewModel,
                systemUtils,
                GlobalContext.get().get<IClient>(qualifier = MainClientQualifier),
                GlobalContext.get().get<VkCommentsCss>(),
                appThemeController,
            )
        )
        view.setWebViewClientCompat(webViewClient)
        view.webChromeClient = VkWebChromeClient(viewModel)

        val cookieManager = CookieManager.getInstance()
        cookieManager.setAcceptCookie(true)
        cookieManager.setAcceptThirdPartyCookies(view, true)
    }

    override fun onSaveInstanceState(outState: Bundle) {
        super.onSaveInstanceState(outState)
        webView?.let { view ->
            outState.putInt(WEB_VIEW_SCROLL_Y, view.scrollY)
        }
    }

    override fun onPause() {
        super.onPause()
        viewModel.setVisibleToUser(false)
    }

    override fun onResume() {
        super.onResume()
        viewModel.setVisibleToUser(true)
    }

    override fun onDestroyView() {
        webView?.setJsLifeCycleListener(null)
        webView?.setWebViewClientCompat(null)
        webView?.webChromeClient = android.webkit.WebChromeClient()
        webView?.endWork()
        webView = null
        super.onDestroyView()
    }

    override fun scrollToTop() {
        webView?.scrollY = 0
    }
}
