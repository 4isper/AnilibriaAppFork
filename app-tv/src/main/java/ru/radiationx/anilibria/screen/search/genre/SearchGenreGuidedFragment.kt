package ru.radiationx.anilibria.screen.search.genre

import org.koin.core.parameter.parametersOf
import ru.radiationx.anilibria.screen.search.BaseSearchValuesGuidedFragment
import ru.radiationx.anilibria.screen.search.BaseSearchValuesViewModel
import org.koin.androidx.viewmodel.ext.android.viewModel

class SearchGenreGuidedFragment : BaseSearchValuesGuidedFragment() {

    override val viewModel: BaseSearchValuesViewModel by viewModel<SearchGenreViewModel> {
        parametersOf(argExtra)
    }
}