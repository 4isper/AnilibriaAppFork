package ru.radiationx.anilibria.ui.fragments.kodik

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.launchIn
import kotlinx.coroutines.flow.onEach
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import ru.radiationx.anilibria.navigation.AppNavigator
import ru.radiationx.anilibria.navigation.KodikTitleRoute
import ru.radiationx.anilibria.navigation.SettingsRoute
import ru.radiationx.data.entity.domain.kodik.KodikApiException
import ru.radiationx.data.entity.domain.kodik.KodikCatalogItem
import ru.radiationx.data.entity.domain.kodik.KodikRelease
import ru.radiationx.data.entity.domain.kodik.KodikTokenMissingException
import ru.radiationx.data.kodik.KodikMatcher
import ru.radiationx.data.repository.KodikRepository
import ru.radiationx.shared.ktx.coRunCatching
import java.io.IOException

data class KodikScreenState(
    val hasToken: Boolean = true,
    val query: String = "",
    val items: List<KodikCatalogItem> = emptyList(),
    val loading: Boolean = false,
    val refreshing: Boolean = false,
    val loadingMore: Boolean = false,
    val nextPage: String? = null,
    val error: String? = null,
    val loadMoreError: String? = null,
)

class KodikViewModel constructor(
    private val navigator: AppNavigator,
    private val kodikRepository: KodikRepository,
) : ViewModel() {

    private val _state = MutableStateFlow(KodikScreenState())
    val state = _state.asStateFlow()

    private var rawItems: List<KodikRelease> = emptyList()
    private var loadJob: Job? = null
    private var searchJob: Job? = null
    private var currentQuery: String = ""

    init {
        kodikRepository
            .observeToken()
            .onEach { token ->
                if (token.isNotBlank()) {
                    // Токен появился/изменился — перезагружаем каталог мимо кэша
                    reload(showLoading = true, force = true)
                } else {
                    loadJob?.cancel()
                    searchJob?.cancel()
                    rawItems = emptyList()
                    _state.value = KodikScreenState(hasToken = false)
                }
            }
            .launchIn(viewModelScope)
    }

    fun onQueryChange(query: String) {
        _state.update { it.copy(query = query) }
        searchJob?.cancel()
        searchJob = viewModelScope.launch {
            delay(500)
            currentQuery = query.trim()
            reload(showLoading = true)
        }
    }

    fun refresh() {
        if (!_state.value.hasToken) return
        reload(
            showLoading = rawItems.isEmpty(),
            refreshing = rawItems.isNotEmpty(),
            force = true,
        )
    }

    fun retry() {
        if (!_state.value.hasToken) return
        if (rawItems.isEmpty()) {
            reload(showLoading = true, force = true)
        } else {
            loadMore()
        }
    }

    fun loadMore() {
        val current = _state.value
        if (!current.hasToken || current.loading || current.loadingMore) return
        val page = current.nextPage ?: return
        loadJob = viewModelScope.launch {
            _state.update { it.copy(loadingMore = true, loadMoreError = null) }
            coRunCatching {
                kodikRepository.catalog(currentQuery, page)
            }.onSuccess { result ->
                rawItems = rawItems + result.items
                _state.update {
                    it.copy(
                        loadingMore = false,
                        items = KodikMatcher.groupForCatalog(rawItems),
                        nextPage = result.nextPage,
                        loadMoreError = null,
                    )
                }
            }.onFailure { error ->
                if (error is CancellationException) throw error
                _state.update {
                    it.copy(loadingMore = false, loadMoreError = error.toUserMessage())
                }
            }
        }
    }

    fun onItemClick(item: KodikCatalogItem) {
        navigator.navigate(
            KodikTitleRoute(
                id = item.id,
                shikimoriId = item.shikimoriId,
                kinopoiskId = item.kinopoiskId,
                titleOrig = item.sample.titleOrig,
                year = item.year,
                title = item.title,
            )
        )
    }

    fun onOpenSettings() {
        navigator.navigate(SettingsRoute)
    }

    private fun reload(
        showLoading: Boolean,
        refreshing: Boolean = false,
        force: Boolean = false,
    ) {
        loadJob?.cancel()
        if (!_state.value.hasToken) return
        loadJob = viewModelScope.launch {
            _state.update {
                it.copy(
                    hasToken = true,
                    loading = showLoading,
                    refreshing = refreshing,
                    error = null,
                    loadMoreError = null,
                )
            }
            coRunCatching {
                kodikRepository.catalog(currentQuery, null, force = force)
            }.onSuccess { page ->
                rawItems = page.items
                _state.update {
                    it.copy(
                        hasToken = true,
                        loading = false,
                        refreshing = false,
                        items = KodikMatcher.groupForCatalog(rawItems),
                        nextPage = page.nextPage,
                        error = null,
                    )
                }
            }.onFailure { error ->
                if (error is CancellationException) throw error
                _state.update {
                    it.copy(
                        hasToken = true,
                        loading = false,
                        refreshing = false,
                        error = error.toUserMessage(),
                    )
                }
            }
        }
    }
}

internal fun Throwable.toUserMessage(): String = when (this) {
    is KodikTokenMissingException -> "Не задан API-токен Kodik. Укажите его в настройках."
    is KodikApiException -> message?.takeIf { it.isNotBlank() } ?: "Kodik вернул ошибку"
    is IOException -> "Нет соединения с сервером Kodik"
    else -> message?.takeIf { it.isNotBlank() } ?: "Не удалось загрузить данные"
}
