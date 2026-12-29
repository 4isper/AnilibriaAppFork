package ru.radiationx.anilibria.screen.mainpages

import androidx.lifecycle.viewModelScope
import ru.radiationx.anilibria.navigation.TvRouter
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.launch
import ru.radiationx.anilibria.screen.LifecycleViewModel
import ru.radiationx.anilibria.screen.SearchScreen
import ru.radiationx.anilibria.screen.SuggestionsScreen
import ru.radiationx.anilibria.screen.UpdateScreen
import ru.radiationx.data.repository.CheckerRepository
import ru.radiationx.shared.ktx.coRunCatching
import timber.log.Timber

class MainPagesViewModel constructor(
    private val checkerRepository: CheckerRepository,
    private val router: TvRouter,
) : LifecycleViewModel() {

    enum class Page(val id: Long, val title: String) {
        MAIN(1L, "Главная"),
        MY(2L, "Я смотрю"),
        PROFILE(7L, "Профиль"),
    }

    val pages: List<Page> = listOf(Page.MAIN, Page.MY, Page.PROFILE)
    val selectedPage = MutableStateFlow(Page.MAIN)
    val hasUpdatesData = MutableStateFlow(false)

    fun onPageSelected(page: Page) {
        selectedPage.value = page
    }

    init {
        viewModelScope.launch {
            coRunCatching {
                checkerRepository.checkUpdate(true)
            }.onSuccess {
                hasUpdatesData.value = it.hasUpdate
            }.onFailure {
                Timber.e(it)
            }
        }
    }

    fun onAppUpdateClick() {
        router.navigateTo(UpdateScreen())
    }

    fun onCatalogClick() {
        router.navigateTo(SearchScreen())
    }

    fun onSearchClick() {
        router.navigateTo(SuggestionsScreen())
    }
}