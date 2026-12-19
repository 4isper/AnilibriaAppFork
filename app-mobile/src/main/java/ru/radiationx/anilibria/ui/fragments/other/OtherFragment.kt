package ru.radiationx.anilibria.ui.fragments.other

import android.os.Bundle
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.ComposeView
import androidx.compose.ui.platform.ViewCompositionStrategy
import androidx.fragment.app.Fragment
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import kotlinx.coroutines.flow.onEach
import org.koin.androidx.viewmodel.ext.android.viewModel
import org.koin.core.parameter.parametersOf
import ru.radiationx.anilibria.navigation.composeRouter
import ru.radiationx.anilibria.ui.compose.AppComposeTheme
import ru.radiationx.anilibria.ui.compose.LocalAppComposeColors
import ru.radiationx.anilibria.ui.compose.rememberScreenInsetsPadding
import ru.radiationx.anilibria.ui.fragments.auth.otp.OtpAcceptDialogFragment
import ru.radiationx.shared.ktx.android.launchInResumed


/**
 * Created by radiationx on 16.12.17.
 */
class OtherFragment : Fragment() {

    private val viewModel by viewModel<OtherViewModel> { parametersOf(composeRouter()) }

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
                }
            }
        }
    }

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        super.onViewCreated(view, savedInstanceState)
        viewModel.refresh()
        viewModel.otpEvent.onEach {
            OtpAcceptDialogFragment().show(childFragmentManager, "otp_f")
        }.launchInResumed(viewLifecycleOwner)
    }
}
