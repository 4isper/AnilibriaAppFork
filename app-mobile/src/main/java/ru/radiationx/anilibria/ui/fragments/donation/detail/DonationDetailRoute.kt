package ru.radiationx.anilibria.ui.fragments.donation.detail

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import org.koin.androidx.compose.koinViewModel
import org.koin.core.parameter.parametersOf
import ru.radiationx.anilibria.navigation.AppNavigator
import ru.radiationx.anilibria.ui.compose.LocalAppComposeColors
import ru.radiationx.anilibria.ui.compose.rememberScreenInsetsPadding
import ru.radiationx.anilibria.ui.fragments.donation.yoomoney.DonationYooMoneyViewModel
import ru.radiationx.data.entity.domain.donation.DonationInfo

@Composable
fun DonationDetailRouteContent(navigator: AppNavigator) {
    val viewModel = koinViewModel<DonationDetailViewModel> { parametersOf(navigator) }
    val yooMoneyViewModel = koinViewModel<DonationYooMoneyViewModel>()

    val initialInfo = remember {
        DonationInfo(
            cardNewDonations = null,
            cardRelease = null,
            detailContent = emptyList(),
            contentDialogs = emptyList(),
            yooMoneyDialog = null,
        )
    }
    val info by viewModel.state.collectAsStateWithLifecycle(initialValue = initialInfo)
    val yooMoneyState by yooMoneyViewModel.state.collectAsStateWithLifecycle()
    val colors = LocalAppComposeColors.current

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(colors.surface)
    ) {
        DonationDetailScreen(
            content = info.detailContent,
            contentDialogs = info.contentDialogs,
            dialogEvents = viewModel.dialogEvent,
            yooMoneyState = yooMoneyState,
            yooMoneyEvents = viewModel.yoomoneyEvent,
            yooMoneyCloseEvents = yooMoneyViewModel.closeEvent,
            onBackClick = viewModel::onBackPressed,
            onButtonClick = viewModel::onButtonClick,
            onDialogButtonClick = viewModel::onButtonClick,
            onYooMoneyAmountSelect = yooMoneyViewModel::setSelectedAmount,
            onYooMoneyCustomAmount = yooMoneyViewModel::setCustomAmount,
            onYooMoneyPaymentType = yooMoneyViewModel::setPaymentType,
            onYooMoneyAccept = yooMoneyViewModel::onAcceptClick,
            onLinkClick = viewModel::onLinkClick,
            modifier = Modifier.padding(rememberScreenInsetsPadding()),
        )
    }
}
