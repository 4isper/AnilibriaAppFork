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
import ru.radiationx.anilibria.navigation.Auth2FaCodeRoute
import ru.radiationx.anilibria.ui.compose.LocalAppComposeColors
import ru.radiationx.anilibria.ui.navigation.koinGet
import ru.radiationx.shared_app.common.SystemUtils

@Composable
fun Auth2FaCodeRouteContent(
    route: Auth2FaCodeRoute,
    navigator: AppNavigator,
) {
    val viewModel = koinViewModel<Auth2FaCodeViewModel> {
        parametersOf(Auth2FaCodeExtra(route.login, route.password), navigator)
    }
    val systemUtils = koinGet<SystemUtils>()
    val state by viewModel.state.collectAsStateWithLifecycle()
    val colors = LocalAppComposeColors.current

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(colors.surface)
    ) {
        Auth2FaCodeScreen(
            state = state,
            onCodeChange = viewModel::setCode2fa,
            onSignIn = viewModel::signIn,
            onReadClipboard = { systemUtils.readFromClipboard().orEmpty() },
        )
    }
}
