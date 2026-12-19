package ru.radiationx.anilibria.screen

import androidx.fragment.app.Fragment
import androidx.lifecycle.ViewModel
import org.koin.androidx.viewmodel.ext.android.viewModel
import org.koin.core.parameter.ParametersHolder

/**
 * ViewModel, общий для родительского фрагмента и его детей (владелец — parentFragment).
 */
inline fun <reified T : ViewModel> Fragment.parentViewModel(
    noinline parameters: (() -> ParametersHolder)? = null,
): Lazy<T> = viewModel(ownerProducer = { requireParentFragment() }, parameters = parameters)
