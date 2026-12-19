package ru.radiationx.anilibria.ui.fragments.teams

import android.os.Bundle
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.ComposeView
import androidx.compose.ui.platform.ViewCompositionStrategy
import androidx.compose.ui.platform.LocalDensity
import androidx.fragment.app.Fragment
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.lifecycleScope
import androidx.transition.AutoTransition
import kotlinx.coroutines.launch
import org.koin.android.ext.android.inject
import org.koin.androidx.viewmodel.ext.android.viewModel
import org.koin.core.parameter.parametersOf
import ru.radiationx.anilibria.navigation.composeRouter
import ru.radiationx.anilibria.ui.compose.AppComposeTheme
import ru.radiationx.anilibria.ui.compose.LocalAppComposeColors
import ru.radiationx.anilibria.ui.fragments.TopScroller
import ru.radiationx.anilibria.utils.dimensions.DimensionsProvider
import ru.radiationx.shared.ktx.android.putExtra

/**
 * Compose-пилот: экран команд полностью на Compose, без XML-разметки и адаптеров.
 * Фрагмент остаётся только оболочкой (навигация Cicerone, ViewModel из Koin,
 * размеры из DimensionsProvider).
 */
class TeamsFragment : Fragment(), TopScroller {

    companion object {
        private const val ARG_QUERY = "arg_query"

        fun newInstance(query: String?) = TeamsFragment().putExtra {
            putString(ARG_QUERY, query)
        }
    }

    private val argQuery by lazy { arguments?.getString(ARG_QUERY) }

    private val viewModel by viewModel<TeamsViewModel> { parametersOf(composeRouter()) }

    private val dimensionsProvider by inject<DimensionsProvider>()

    private val listState = LazyListState()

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
                    val state by viewModel.state.collectAsStateWithLifecycle()
                    val dimensions by dimensionsProvider
                        .observe()
                        .collectAsStateWithLifecycle(initialValue = dimensionsProvider.get())
                    var query by rememberSaveable { mutableStateOf(argQuery.orEmpty()) }

                    LaunchedEffect(Unit) {
                        viewModel.setQueryText(query)
                    }

                    val colors = LocalAppComposeColors.current
                    val density = LocalDensity.current
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .background(colors.surface)
                    ) {
                        TeamsScreen(
                            state = state,
                            query = query,
                            onQueryChange = {
                                query = it
                                viewModel.setQueryText(it)
                            },
                            onBackClick = viewModel::onBackPressed,
                            onApplyClick = viewModel::onHeaderActionClick,
                            listState = listState,
                            modifier = Modifier.padding(
                                start = with(density) { dimensions.left.toDp() },
                                top = with(density) { dimensions.top.toDp() },
                                end = with(density) { dimensions.right.toDp() },
                            ),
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
