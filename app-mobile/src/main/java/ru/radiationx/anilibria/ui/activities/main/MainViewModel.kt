package ru.radiationx.anilibria.ui.activities.main

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.launchIn
import kotlinx.coroutines.flow.onEach
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.runBlocking
import ru.radiationx.anilibria.navigation.AppNavigator
import ru.radiationx.anilibria.navigation.AuthMainRoute
import ru.radiationx.anilibria.navigation.AuthRoute
import ru.radiationx.data.datasource.remote.address.ApiConfig
import ru.radiationx.data.entity.common.AuthState
import ru.radiationx.data.repository.AuthRepository
import ru.radiationx.data.repository.ConfigurationRepository
import ru.radiationx.data.repository.DonationRepository
import ru.radiationx.data.system.NetworkStatus
import ru.radiationx.shared.ktx.coRunCatching
import timber.log.Timber

data class MainScreenState(
    val needConfig: Boolean = false,
    val mainLogicCompleted: Boolean = false,
    val authState: AuthState = AuthState.NO_AUTH,
)

class MainViewModel constructor(
    private val navigator: AppNavigator,
    private val authRepository: AuthRepository,
    private val donationRepository: DonationRepository,
    private val configurationRepository: ConfigurationRepository,
    private val apiConfig: ApiConfig,
    private val networkStatus: NetworkStatus,
) : ViewModel() {

    private var firstLaunch = true
    private var initialized = false

    private val _state = MutableStateFlow(
        MainScreenState(
            needConfig = apiConfig.needConfig && networkStatus.isOnline(),
            authState = runBlocking { authRepository.getAuthState() },
        )
    )
    val state = _state.asStateFlow()

    fun init() {
        if (initialized) return
        initialized = true

        apiConfig
            .observeNeedConfig()
            .distinctUntilChanged()
            .onEach { needConfig ->
                _state.update { it.copy(needConfig = needConfig) }
                if (!needConfig && firstLaunch) {
                    initMain()
                }
            }
            .launchIn(viewModelScope)

        val needConfig = apiConfig.needConfig && networkStatus.isOnline()
        _state.update { it.copy(needConfig = needConfig) }
        if (needConfig) {
            // экран конфигурации сам проведёт проверки адресов
            return
        }
        if (apiConfig.needConfig) {
            // сети нет — пропускаем проверку конфигурации и сразу пускаем в приложение
            viewModelScope.launch { apiConfig.updateNeedConfig(false) }
        }
        initMain()
    }

    private fun initMain() {
        firstLaunch = false
        val authState = _state.value.authState
        if (authState == AuthState.NO_AUTH && navigator.currentRoute !is AuthRoute) {
            navigator.navigate(AuthMainRoute)
        }
        authRepository
            .observeAuthState()
            .onEach { newAuthState ->
                _state.update { it.copy(authState = newAuthState) }
            }
            .launchIn(viewModelScope)
        _state.update { it.copy(mainLogicCompleted = true) }

        viewModelScope.launch {
            coRunCatching {
                authRepository.loadUser()
            }.onFailure {
                Timber.e(it)
            }
        }
        viewModelScope.launch {
            coRunCatching {
                donationRepository.requestUpdate()
            }.onFailure {
                Timber.e(it)
            }
        }
    }
}
