package ru.radiationx.anilibria.ui.fragments.configuring

import android.os.Bundle
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import androidx.compose.runtime.getValue
import androidx.compose.ui.platform.ComposeView
import androidx.compose.ui.platform.ViewCompositionStrategy
import androidx.fragment.app.Fragment
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import org.koin.androidx.viewmodel.ext.android.viewModel
import ru.radiationx.anilibria.ui.compose.AppComposeTheme
import ru.radiationx.data.entity.common.ConfigScreenState

class ConfiguringFragment : Fragment() {

    private val viewModel by viewModel<ConfiguringViewModel>()

    override fun onCreateView(
        inflater: LayoutInflater,
        container: ViewGroup?,
        savedInstanceState: Bundle?,
    ): View {
        return ComposeView(requireContext()).apply {
            setViewCompositionStrategy(ViewCompositionStrategy.DisposeOnViewTreeLifecycleDestroyed)
            setContent {
                AppComposeTheme {
                    val state by viewModel.state.collectAsStateWithLifecycle(
                        initialValue = ConfigScreenState()
                    )
                    ConfiguringScreen(
                        state = state,
                        onRefreshClick = viewModel::continueCheck,
                        onSkipClick = viewModel::skipCheck,
                        onNextClick = viewModel::nextCheck,
                    )
                }
            }
        }
    }
}
