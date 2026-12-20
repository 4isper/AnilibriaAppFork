package ru.radiationx.anilibria.ui.fragments.auth.vk

import android.os.Bundle
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.webkit.WebSettings
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.ComposeView
import androidx.compose.ui.platform.ViewCompositionStrategy
import androidx.fragment.app.Fragment
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import kotlinx.coroutines.flow.onEach
import org.koin.androidx.viewmodel.ext.android.viewModel
import org.koin.core.parameter.parametersOf
import ru.radiationx.anilibria.ui.common.webpage.WebPageStateWebViewClient
import ru.radiationx.anilibria.ui.common.webpage.compositeWebViewClientOf
import ru.radiationx.anilibria.ui.compose.AppComposeTheme
import ru.radiationx.anilibria.ui.compose.LocalAppComposeColors
import ru.radiationx.anilibria.ui.fragments.auth.AuthPatternWebViewClient
import ru.radiationx.anilibria.ui.fragments.auth.AuthWebScreen
import ru.radiationx.anilibria.ui.widgets.ExtendedWebView
import ru.radiationx.shared.ktx.android.getExtraNotNull
import ru.radiationx.shared.ktx.android.launchInResumed
import ru.radiationx.shared.ktx.android.putExtra
import ru.radiationx.shared.ktx.android.setWebViewClientCompat

class AuthVkFragment : Fragment() {

    companion object {
        private const val ARG_URL = "ARG_SOCIAL_URL"

        fun newInstance(url: String) = AuthVkFragment().putExtra {
            putString(ARG_URL, url)
        }
    }

    private val authPatternWebViewClient by lazy {
        AuthPatternWebViewClient(viewModel::onSuccessAuthResult)
    }

    private val webPageWebViewClient by lazy {
        WebPageStateWebViewClient(viewModel::onPageStateChanged)
    }

    private val compositeWebViewClient by lazy {
        compositeWebViewClientOf(
            authPatternWebViewClient,
            webPageWebViewClient
        )
    }

    private val viewModel by viewModel<AuthVkViewModel> {
        parametersOf(AuthVkExtra(url = getExtraNotNull(ARG_URL)))
    }

    private var webView: ExtendedWebView? = null

    override fun onCreateView(
        inflater: LayoutInflater,
        container: ViewGroup?,
        savedInstanceState: Bundle?,
    ): View {
        return ComposeView(requireContext()).apply {
            setViewCompositionStrategy(ViewCompositionStrategy.DisposeOnViewTreeLifecycleDestroyed)
            setContent {
                AppComposeTheme {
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
            }
        }
    }

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        super.onViewCreated(view, savedInstanceState)
        viewModel.reloadEvent.onEach {
            webView?.reload()
        }.launchInResumed(viewLifecycleOwner)
    }

    override fun onDestroyView() {
        webView?.setWebViewClientCompat(null)
        webView?.stopLoading()
        webView = null
        super.onDestroyView()
    }
}
