package ru.radiationx.anilibria.ui.fragments.other

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import org.koin.androidx.compose.koinViewModel
import org.koin.core.parameter.parametersOf
import ru.radiationx.anilibria.navigation.AppNavigator
import ru.radiationx.anilibria.ui.compose.LocalAppComposeColors
import ru.radiationx.anilibria.ui.compose.rememberScreenInsetsPadding
import ru.radiationx.anilibria.ui.fragments.auth.otp.OtpAcceptDialog
import ru.radiationx.anilibria.ui.fragments.auth.otp.OtpAcceptViewModel

@Composable
fun OtherRouteContent(navigator: AppNavigator) {
    val viewModel = koinViewModel<OtherViewModel> { parametersOf(navigator) }
    val otpViewModel = koinViewModel<OtpAcceptViewModel>()

    LaunchedEffect(viewModel) {
        viewModel.refresh()
    }

    val state by viewModel.state.collectAsStateWithLifecycle()
    val colors = LocalAppComposeColors.current
    var showOtp by rememberSaveable { mutableStateOf(false) }
    LaunchedEffect(Unit) {
        viewModel.otpEvent.collect { showOtp = true }
    }
    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(colors.background)
    ) {
        OtherScreen(
            state = state,
            onProfileClick = viewModel::onProfileClick,
            onLogoutClick = viewModel::signOut,
            onMenuClick = viewModel::onMenuClick,
            modifier = Modifier.padding(rememberScreenInsetsPadding()),
        )
    }
    if (showOtp) {
        val otpState by otpViewModel.state.collectAsStateWithLifecycle()
        LaunchedEffect(Unit) {
            otpViewModel.closeEvent.collect { showOtp = false }
        }
        OtpAcceptDialog(
            state = otpState,
            onAcceptClick = otpViewModel::onAcceptClick,
            onDismiss = { showOtp = false },
        )
    }
}
