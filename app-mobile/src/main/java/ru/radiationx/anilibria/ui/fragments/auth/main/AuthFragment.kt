package ru.radiationx.anilibria.ui.fragments.auth.main

import android.os.Bundle
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.ComposeView
import androidx.compose.ui.platform.ViewCompositionStrategy
import androidx.fragment.app.Fragment
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import org.koin.androidx.viewmodel.ext.android.viewModel
import org.koin.android.ext.android.inject
import ru.radiationx.anilibria.ui.common.BackButtonListener
import ru.radiationx.anilibria.ui.compose.AppComposeTheme
import ru.radiationx.anilibria.ui.compose.LocalAppComposeColors
import ru.radiationx.data.datasource.remote.address.ApiConfig
import ru.radiationx.shared_app.common.SystemUtils

class AuthFragment : Fragment(), BackButtonListener {

    private val viewModel by viewModel<AuthViewModel>()

    private val apiConfig by inject<ApiConfig>()

    private val systemUtils by inject<SystemUtils>()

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
                        AuthScreen(
                            state = state,
                            registrationEvent = viewModel.registrationEvent,
                            onSignIn = viewModel::signIn,
                            onSkip = viewModel::skip,
                            onRegistrationClick = viewModel::registrationClick,
                            onRegistrationToSiteClick = viewModel::registrationToSiteClick,
                            onOpenSiteAccountClick = {
                                systemUtils.externalLink("${apiConfig.siteUrl}/pages/cp.php")
                            },
                            onSocialClick = viewModel::onSocialClick,
                            onLoginChange = viewModel::setLogin,
                            onPasswordChange = viewModel::setPassword,
                        )
                    }
                }
            }
        }
    }

    override fun onBackPressed(): Boolean {
        viewModel.onBackPressed()
        return true
    }
}
