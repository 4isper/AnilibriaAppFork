package ru.radiationx.anilibria.ui.activities.updatechecker

import android.content.Context
import android.content.Intent
import android.os.Bundle
import androidx.activity.enableEdgeToEdge
import androidx.compose.runtime.getValue
import androidx.compose.ui.platform.ComposeView
import androidx.compose.ui.platform.ViewCompositionStrategy
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.lifecycleScope
import kotlinx.coroutines.flow.launchIn
import kotlinx.coroutines.flow.onEach
import org.koin.android.ext.android.inject
import org.koin.androidx.viewmodel.ext.android.viewModel
import org.koin.core.parameter.parametersOf
import ru.radiationx.anilibria.ui.activities.BaseActivity
import ru.radiationx.anilibria.ui.compose.AppComposeTheme
import ru.radiationx.shared.ktx.android.getExtraNotNull
import ru.radiationx.shared.ktx.android.isLaunchedFromHistory
import ru.radiationx.shared.ktx.android.launchInResumed
import ru.radiationx.shared.ktx.android.startMainActivity
import ru.radiationx.shared_app.common.SystemUtils

class UpdateCheckerActivity : BaseActivity() {

    companion object {
        private const val ARG_FORCE = "force"

        fun newIntent(context: Context, force: Boolean) =
            Intent(context, UpdateCheckerActivity::class.java).apply {
                putExtra(ARG_FORCE, force)
                action = Intent.ACTION_VIEW
            }
    }

    private val viewModel by viewModel<CheckerViewModel> {
        parametersOf(CheckerExtra(forceLoad = getExtraNotNull(ARG_FORCE)))
    }

    private val systemUtils by inject<SystemUtils>()

    override fun onCreate(savedInstanceState: Bundle?) {
        enableEdgeToEdge()
        super.onCreate(savedInstanceState)
        if (isLaunchedFromHistory()) {
            startMainActivity()
            finish()
            return
        }
        viewModel.checkUpdate()

        val composeView = ComposeView(this).apply {
            setViewCompositionStrategy(ViewCompositionStrategy.DisposeOnViewTreeLifecycleDestroyed)
            setContent {
                AppComposeTheme {
                    val state by viewModel.state.collectAsStateWithLifecycle(
                        initialValue = CheckerScreenState()
                    )
                    UpdateCheckerScreen(
                        state = state,
                        onBackClick = { finish() },
                        onRetryClick = { viewModel.checkUpdate(true) },
                        onLinkClick = viewModel::onLinkClick,
                        onCancelDownloadClick = viewModel::onCancelDownloadClick,
                    )
                }
            }
        }
        setContentView(composeView)

        viewModel.openDownloadedFileAction.observe().onEach {
            systemUtils.openLocalFile(it)
        }.launchInResumed(this)
    }
}
