package ru.radiationx.anilibria.ui.fragments.auth.main

import android.os.Bundle
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.ComposeView
import androidx.compose.ui.platform.ViewCompositionStrategy
import androidx.fragment.app.Fragment
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import org.koin.android.ext.android.inject
import org.koin.androidx.viewmodel.ext.android.viewModel
import org.koin.core.parameter.parametersOf
import ru.radiationx.anilibria.ui.compose.AppComposeTheme
import ru.radiationx.anilibria.ui.compose.LocalAppComposeColors
import ru.radiationx.shared.ktx.android.getExtraNotNull
import ru.radiationx.shared.ktx.android.putExtra
import ru.radiationx.shared_app.common.SystemUtils

class Auth2FaCodeFragment : Fragment() {

    companion object {
        private const val ARG_LOGIN = "arg_login"
        private const val ARG_PASSWORD = "arg_password"

        fun newInstance(login: String, password: String) = Auth2FaCodeFragment().putExtra {
            putString(ARG_LOGIN, login)
            putString(ARG_PASSWORD, password)
        }
    }

    private val viewModel by viewModel<Auth2FaCodeViewModel> {
        parametersOf(
            Auth2FaCodeExtra(
                login = getExtraNotNull(ARG_LOGIN),
                password = getExtraNotNull(ARG_PASSWORD),
            )
        )
    }

    private val systemUtils by inject<SystemUtils>()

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
                            .background(colors.surface)
                    ) {
                        Auth2FaCodeScreen(
                            state = state,
                            onCodeChange = viewModel::setCode2fa,
                            onSignIn = viewModel::signIn,
                            onReadClipboard = { systemUtils.readFromClipboard().orEmpty() },
                        )
                    }
                }
            }
        }
    }
}
