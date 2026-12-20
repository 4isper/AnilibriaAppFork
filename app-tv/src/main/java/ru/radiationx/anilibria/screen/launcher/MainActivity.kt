package ru.radiationx.anilibria.screen.launcher

import android.content.Intent
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.lifecycleScope
import androidx.lifecycle.repeatOnLifecycle
import kotlinx.coroutines.flow.filterNotNull
import kotlinx.coroutines.launch
import org.koin.android.ext.android.inject
import org.koin.androidx.viewmodel.ext.android.viewModel
import ru.radiationx.anilibria.common.fragment.GuidedRouter
import ru.radiationx.anilibria.contentprovider.suggestions.SuggestionsContentProvider
import ru.radiationx.anilibria.navigation.TvRouter
import ru.radiationx.anilibria.ui.tv.TvApp
import ru.radiationx.data.entity.domain.types.ReleaseId

class MainActivity : ComponentActivity() {

    private val viewModel: AppLauncherViewModel by viewModel()

    private val router: TvRouter by inject()

    private val guidedRouter: GuidedRouter by inject()

    override fun onCreate(savedInstanceState: Bundle?) {
        setTheme(ru.radiationx.anilibria.R.style.AppTheme)
        super.onCreate(savedInstanceState)
        lifecycle.addObserver(viewModel)

        lifecycleScope.launch {
            repeatOnLifecycle(Lifecycle.State.STARTED) {
                viewModel.appReadyState.filterNotNull().collect {
                    handleIntent(intent)
                }
            }
        }

        if (savedInstanceState == null || router.stack.isEmpty()) {
            viewModel.coldLaunch()
        }

        setContent {
            TvApp(
                router = router,
                guidedRouter = guidedRouter,
            )
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        handleIntent(intent)
    }

    private fun handleIntent(intent: Intent?) {
        intent ?: return
        if (intent.action == SuggestionsContentProvider.INTENT_ACTION) {
            val uri = intent.data ?: return
            val id = uri.lastPathSegment?.toIntOrNull() ?: return
            viewModel.openRelease(ReleaseId(id))
        }
    }
}
