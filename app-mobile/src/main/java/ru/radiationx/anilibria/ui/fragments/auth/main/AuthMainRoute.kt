package ru.radiationx.anilibria.ui.fragments.auth.main

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import org.koin.androidx.compose.koinViewModel
import org.koin.core.parameter.parametersOf
import ru.radiationx.anilibria.navigation.AppNavigator
import ru.radiationx.anilibria.ui.compose.LocalAppComposeColors
import ru.radiationx.anilibria.ui.navigation.koinGet
import ru.radiationx.data.datasource.remote.address.ApiConfig
import ru.radiationx.shared_app.common.SystemUtils

@Composable
fun AuthMainRouteContent(navigator: AppNavigator) {
    val viewModel = koinViewModel<AuthViewModel> { parametersOf(navigator) }
    val apiConfig = koinGet<ApiConfig>()
    val systemUtils = koinGet<SystemUtils>()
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
