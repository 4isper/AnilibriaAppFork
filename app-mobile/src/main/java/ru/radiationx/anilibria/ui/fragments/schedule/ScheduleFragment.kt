package ru.radiationx.anilibria.ui.fragments.schedule

import android.os.Bundle
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.ComposeView
import androidx.compose.ui.platform.ViewCompositionStrategy
import androidx.fragment.app.Fragment
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.lifecycleScope
import kotlinx.coroutines.launch
import org.koin.androidx.viewmodel.ext.android.viewModel
import org.koin.core.parameter.parametersOf
import ru.radiationx.anilibria.navigation.composeRouter
import ru.radiationx.anilibria.ui.compose.AppComposeTheme
import ru.radiationx.anilibria.ui.compose.LocalAppComposeColors
import ru.radiationx.anilibria.ui.compose.rememberScreenInsetsPadding
import ru.radiationx.anilibria.ui.fragments.TopScroller
import ru.radiationx.shared.ktx.android.getExtra
import ru.radiationx.shared.ktx.android.putExtra

class ScheduleFragment : Fragment(), TopScroller {

    companion object {
        private const val ARG_DAY = "arg day"

        fun newInstance(day: Int?) = ScheduleFragment().putExtra {
            putSerializable(ARG_DAY, day)
        }
    }

    private val argDay by lazy { getExtra<Int>(ARG_DAY) }

    private val viewModel by viewModel<ScheduleViewModel> {
        parametersOf(ScheduleExtra(day = argDay), composeRouter())
    }

    private val listState = LazyListState()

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
                        ScheduleScreen(
                            state = state,
                            scrollEvent = viewModel.scrollEvent,
                            onRefresh = viewModel::refresh,
                            onBackClick = viewModel::onBackPressed,
                            onItemClick = viewModel::onItemClick,
                            onCopyClick = viewModel::onCopyClick,
                            onShareClick = viewModel::onShareClick,
                            onShortcutClick = viewModel::onShortcutClick,
                            listState = listState,
                            modifier = Modifier.padding(rememberScreenInsetsPadding()),
                        )
                    }
                }
            }
        }
    }

    override fun scrollToTop() {
        viewLifecycleOwner.lifecycleScope.launch {
            listState.scrollToItem(0)
        }
    }
}
