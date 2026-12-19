package ru.radiationx.anilibria.ui.activities

import android.Manifest
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import android.os.Bundle
import android.widget.Toast
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.runtime.getValue
import androidx.compose.ui.platform.ComposeView
import androidx.compose.ui.platform.ViewCompositionStrategy
import androidx.core.content.ContextCompat
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import org.koin.android.ext.android.inject
import ru.radiationx.anilibria.BuildConfig
import ru.radiationx.anilibria.R
import ru.radiationx.anilibria.apptheme.AppThemeController
import ru.radiationx.anilibria.navigation.Screens
import ru.radiationx.anilibria.notifications.NewEpisodesNotifier
import ru.radiationx.anilibria.notifications.NewEpisodesScheduler
import ru.radiationx.anilibria.ui.compose.AppComposeTheme
import ru.radiationx.anilibria.ui.fragments.settings.SettingsScreen
import ru.radiationx.anilibria.ui.fragments.settings.SettingsScreenState
import ru.radiationx.data.SharedBuildConfig
import ru.radiationx.data.datasource.holders.PreferencesHolder

/**
 * Экран настроек полностью на Compose. Раньше здесь был PreferenceFragmentCompat
 * с preferences.xml, кастомными preference-layout'ами и taiwa-шторками.
 */
class SettingsActivity : BaseActivity() {

    private val preferences by inject<PreferencesHolder>()

    private val sharedBuildConfig by inject<SharedBuildConfig>()

    private val appThemeController by inject<AppThemeController>()

    private var pendingTestNotification = false

    private val notificationsPermissionLauncher =
        registerForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
            when {
                granted && pendingTestNotification -> {
                    pendingTestNotification = false
                    NewEpisodesNotifier.showTest(this)
                }

                !granted -> {
                    pendingTestNotification = false
                    Toast.makeText(
                        this,
                        "Уведомления запрещены — включите их в настройках системы",
                        Toast.LENGTH_SHORT
                    ).show()
                }
            }
        }

    override fun onCreate(savedInstanceState: Bundle?) {
        setTheme(R.style.PreferencesDayNightAppTheme)
        enableEdgeToEdge()
        super.onCreate(savedInstanceState)

        val composeView = ComposeView(this).apply {
            setViewCompositionStrategy(ViewCompositionStrategy.DisposeOnViewTreeLifecycleDestroyed)
            setContent {
                AppComposeTheme {
                    val notificationsAll by preferences.notificationsAll.collectAsStateWithLifecycle()
                    val episodesReverse by preferences.episodesIsReverse.collectAsStateWithLifecycle()
                    val playerSkips by preferences.playerSkips.collectAsStateWithLifecycle()
                    val playerSkipsTimer by preferences.playerSkipsTimer.collectAsStateWithLifecycle()
                    val playerInactiveTimer by preferences.playerInactiveTimer.collectAsStateWithLifecycle()
                    val playerAutoplay by preferences.playerAutoplay.collectAsStateWithLifecycle()
                    val playerQuality by preferences.playerQuality.collectAsStateWithLifecycle()
                    val playerTransport by preferences.playerTransport.collectAsStateWithLifecycle()
                    val themeMode by appThemeController.observeMode()
                        .collectAsStateWithLifecycle(initialValue = appThemeController.getMode())

                    SettingsScreen(
                        state = SettingsScreenState(
                            notificationsAll = notificationsAll,
                            episodesReverse = episodesReverse,
                            playerSkips = playerSkips,
                            playerSkipsTimer = playerSkipsTimer,
                            playerInactiveTimer = playerInactiveTimer,
                            playerAutoplay = playerAutoplay,
                            playerQuality = playerQuality,
                            playerTransport = playerTransport,
                            themeMode = themeMode,
                            versionName = sharedBuildConfig.versionName,
                            buildDate = sharedBuildConfig.buildDate,
                            debug = BuildConfig.DEBUG,
                        ),
                        onBackClick = ::finish,
                        onNotificationsChange = { enabled ->
                            preferences.notificationsAll.value = enabled
                            NewEpisodesScheduler.sync(this@SettingsActivity, enabled)
                            if (enabled) {
                                requestNotificationsPermissionIfNeeded()
                            }
                        },
                        onTestNotificationClick = {
                            if (requestNotificationsPermissionIfNeeded()) {
                                NewEpisodesNotifier.showTest(this@SettingsActivity)
                            } else {
                                pendingTestNotification = true
                            }
                        },
                        onThemeSelect = appThemeController::setMode,
                        onEpisodesReverseChange = { preferences.episodesIsReverse.value = it },
                        onQualitySelect = { preferences.playerQuality.value = it },
                        onPlayerSkipsChange = { preferences.playerSkips.value = it },
                        onPlayerSkipsTimerChange = { preferences.playerSkipsTimer.value = it },
                        onPlayerInactiveTimerChange = { preferences.playerInactiveTimer.value = it },
                        onPlayerAutoplayChange = { preferences.playerAutoplay.value = it },
                        onTransportSelect = { preferences.playerTransport.value = it },
                        onCheckUpdateClick = {
                            startActivity(Screens.AppUpdateScreen(true).createIntent(this@SettingsActivity))
                        },
                    )
                }
            }
        }
        setContentView(composeView)
    }

    private fun requestNotificationsPermissionIfNeeded(): Boolean {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.TIRAMISU) return true
        val granted = ContextCompat.checkSelfPermission(
            this,
            Manifest.permission.POST_NOTIFICATIONS
        ) == PackageManager.PERMISSION_GRANTED
        if (!granted) {
            notificationsPermissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
        }
        return granted
    }

    companion object {

        fun newIntent(context: Context): Intent {
            return Intent(context, SettingsActivity::class.java)
        }
    }
}
