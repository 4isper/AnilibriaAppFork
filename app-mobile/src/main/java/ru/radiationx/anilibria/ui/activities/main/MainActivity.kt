package ru.radiationx.anilibria.ui.activities.main

import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Bundle
import androidx.activity.enableEdgeToEdge
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.ComposeView
import androidx.compose.ui.platform.ViewCompositionStrategy
import ru.radiationx.anilibria.R
import ru.radiationx.anilibria.ui.activities.BaseActivity
import ru.radiationx.anilibria.ui.compose.AppComposeTheme

class MainActivity : BaseActivity() {

    companion object {
        private const val ACTION_OPEN_UPDATES = "ru.radiationx.anilibria.action.OPEN_UPDATES"

        fun newIntent(context: Context, url: String? = null) =
            Intent(context, MainActivity::class.java).apply {
                data = url?.let { Uri.parse(it) }
            }

        fun updateIntent(context: Context) =
            Intent(context, MainActivity::class.java).apply {
                action = ACTION_OPEN_UPDATES
            }
    }

    private var pendingLink by mutableStateOf<String?>(null)

    private var pendingUpdates by mutableStateOf(false)

    override fun onCreate(savedInstanceState: Bundle?) {
        setTheme(R.style.DayNightAppTheme_NoActionBar)
        enableEdgeToEdge()
        super.onCreate(savedInstanceState)

        if (savedInstanceState == null) {
            consumeIntent(intent)
        } else {
            intent?.let { intent ->
                intent.data = null
                if (intent.action == ACTION_OPEN_UPDATES) {
                    intent.action = null
                }
            }
        }

        val composeView = ComposeView(this).apply {
            setViewCompositionStrategy(ViewCompositionStrategy.DisposeOnViewTreeLifecycleDestroyed)
            setContent {
                AppComposeTheme {
                    MainApp(
                        pendingLink = pendingLink,
                        onLinkHandled = { pendingLink = null },
                        pendingUpdates = pendingUpdates,
                        onUpdatesHandled = { pendingUpdates = false },
                    )
                }
            }
        }
        setContentView(composeView)
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        consumeIntent(intent)
    }

    private fun consumeIntent(intent: Intent?) {
        if (intent == null) return
        if (intent.action == ACTION_OPEN_UPDATES) {
            pendingUpdates = true
            intent.action = null
        }
        intent.data?.let { uri ->
            pendingLink = uri.toString()
            intent.data = null
        }
    }
}
