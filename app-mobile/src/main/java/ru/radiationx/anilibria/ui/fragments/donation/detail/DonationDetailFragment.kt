package ru.radiationx.anilibria.ui.fragments.donation.detail

import android.os.Bundle
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.ComposeView
import androidx.compose.ui.platform.ViewCompositionStrategy
import androidx.fragment.app.Fragment
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.transition.AutoTransition
import kotlinx.coroutines.flow.onEach
import org.koin.androidx.viewmodel.ext.android.viewModel
import org.koin.core.parameter.parametersOf
import ru.radiationx.anilibria.navigation.composeRouter
import ru.radiationx.anilibria.ui.compose.AppComposeTheme
import ru.radiationx.anilibria.ui.compose.LocalAppComposeColors
import ru.radiationx.anilibria.ui.compose.rememberScreenInsetsPadding
import ru.radiationx.anilibria.ui.fragments.donation.yoomoney.DonationYooMoneyDialogFragment
import ru.radiationx.data.entity.domain.donation.DonationInfo
import ru.radiationx.shared.ktx.android.launchInResumed

class DonationDetailFragment : Fragment() {

    private val viewModel by viewModel<DonationDetailViewModel> { parametersOf(composeRouter()) }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enterTransition = AutoTransition()
        exitTransition = AutoTransition()
    }

    override fun onCreateView(
        inflater: LayoutInflater,
        container: ViewGroup?,
        savedInstanceState: Bundle?,
    ): View {
        return ComposeView(requireContext()).apply {
            setViewCompositionStrategy(ViewCompositionStrategy.DisposeOnViewTreeLifecycleDestroyed)
            setContent {
                AppComposeTheme {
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
                            onBackClick = viewModel::onBackPressed,
                            onButtonClick = viewModel::onButtonClick,
                            onDialogButtonClick = viewModel::onButtonClick,
                            onLinkClick = viewModel::onLinkClick,
                            modifier = Modifier.padding(rememberScreenInsetsPadding()),
                        )
                    }
                }
            }
        }
    }

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        super.onViewCreated(view, savedInstanceState)
        viewModel.yoomoneyEvent.onEach {
            DonationYooMoneyDialogFragment().show(childFragmentManager, "yoomoney")
        }.launchInResumed(viewLifecycleOwner)
    }
}
