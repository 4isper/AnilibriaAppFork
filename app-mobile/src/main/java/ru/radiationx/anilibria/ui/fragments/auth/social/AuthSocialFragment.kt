package ru.radiationx.anilibria.ui.fragments.auth.social

import android.os.Bundle
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.webkit.WebSettings
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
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
import ru.radiationx.anilibria.ui.fragments.auth.AuthAccountErrorSheet
import ru.radiationx.anilibria.ui.fragments.auth.AuthPatternWebViewClient
import ru.radiationx.anilibria.ui.fragments.auth.AuthWebScreen
import ru.radiationx.anilibria.ui.fragments.auth.PageErrorWebViewClient
import ru.radiationx.anilibria.ui.widgets.ExtendedWebView
import ru.radiationx.shared.ktx.android.getExtraNotNull
import ru.radiationx.shared.ktx.android.launchInResumed
import ru.radiationx.shared.ktx.android.setWebViewClientCompat

class AuthSocialFragment : Fragment() {

    companion object {
        private const val ARG_KEY = "key"

        fun newInstance(key: String) = AuthSocialFragment().apply {
            arguments = Bundle().apply {
                putString(ARG_KEY, key)
            }
        }
    }

    private val authPatternWebViewClient by lazy {
        AuthPatternWebViewClient(viewModel::onSuccessAuthResult)
    }

    private val pageErrorWebViewClient by lazy {
        PageErrorWebViewClient(viewModel::logPageError)
    }

    private val webPageWebViewClient by lazy {
        WebPageStateWebViewClient(viewModel::onPageStateChanged)
    }

    private val compositeWebViewClient by lazy {
        compositeWebViewClientOf(
            authPatternWebViewClient,
            pageErrorWebViewClient,
            webPageWebViewClient
        )
    }

    private val viewModel by viewModel<AuthSocialViewModel> {
        parametersOf(AuthSocialExtra(key = getExtraNotNull(ARG_KEY)))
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
                    var showError by rememberSaveable { mutableStateOf(false) }
                    LaunchedEffect(Unit) {
                        viewModel.errorEvent.collect { showError = true }
                    }
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .background(colors.surface)
                    ) {
                        val data = state.data
                        AuthWebScreen(
                            pageState = state.pageState,
                            isAuthProgress = state.isAuthProgress,
                            showClearCookies = state.showClearCookies,
                            url = data?.socialUrl,
                            pattern = data?.resultPattern,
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
                    if (showError) {
                        AuthAccountErrorSheet(
                            onDismiss = {
                                showError = false
                                viewModel.onUserUnderstandWhatToDo()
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

    override fun onDestroyView() {
        webView?.setWebViewClientCompat(null)
        webView?.stopLoading()
        webView = null
        super.onDestroyView()
    }
}
