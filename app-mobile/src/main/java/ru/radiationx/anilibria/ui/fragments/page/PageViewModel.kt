package ru.radiationx.anilibria.ui.fragments.page

import ru.radiationx.anilibria.navigation.AppNavigator
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import ru.radiationx.anilibria.presentation.common.IErrorHandler
import ru.radiationx.data.entity.domain.page.PageLibria
import ru.radiationx.data.repository.PageRepository
import ru.radiationx.shared.ktx.coRunCatching

data class PageExtra(
    val path: String,
)

class PageViewModel constructor(
    argExtra: PageExtra,
    private val pageRepository: PageRepository,
    private val navigator: AppNavigator,
    private val errorHandler: IErrorHandler,
) : ViewModel() {

    private val _state = MutableStateFlow(PageScreenState())
    val state = _state.asStateFlow()

    init {
        loadPage(argExtra.path)
    }

    fun onBackPressed() {
        navigator.back()
    }

    private fun loadPage(pagePath: String) {
        viewModelScope.launch {
            _state.update { it.copy(loading = true) }
            coRunCatching {
                pageRepository.getPage(pagePath)
            }.onSuccess { data ->
                _state.update { it.copy(data = data) }
            }.onFailure {
                errorHandler.handle(it)
            }
            _state.update { it.copy(loading = false) }
        }
    }
}

data class PageScreenState(
    val loading: Boolean = false,
    val data: PageLibria? = null,
)