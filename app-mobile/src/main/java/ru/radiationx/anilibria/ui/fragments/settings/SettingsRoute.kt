package ru.radiationx.anilibria.ui.fragments.settings

import android.Manifest
import android.content.pm.PackageManager
import android.os.Build
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalContext
import androidx.core.content.ContextCompat
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import ru.radiationx.anilibria.BuildConfig
import ru.radiationx.anilibria.apptheme.AppThemeController
import ru.radiationx.anilibria.notifications.NewEpisodesNotifier
import ru.radiationx.anilibria.notifications.NewEpisodesScheduler
import ru.radiationx.anilibria.ui.navigation.koinGet
import ru.radiationx.data.SharedBuildConfig
import ru.radiationx.data.datasource.holders.PreferencesHolder
import ru.radiationx.data.kodik.KodikDefaults

/**
 * Экран настроек как маршрут Navigation 3 (бывший SettingsActivity).
 */
@Composable
fun SettingsRouteContent(
    onBackClick: () -> Unit,
    onCheckUpdateClick: () -> Unit,
) {
    val context = LocalContext.current
    val preferences = koinGet<PreferencesHolder>()
    val sharedBuildConfig = koinGet<SharedBuildConfig>()
    val appThemeController = koinGet<AppThemeController>()

    var pendingTestNotification by rememberSaveable { mutableStateOf(false) }

    val notificationsPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { granted ->
        when {
            granted && pendingTestNotification -> {
                pendingTestNotification = false
                NewEpisodesNotifier.showTest(context)
            }

            !granted -> {
                pendingTestNotification = false
                Toast.makeText(
                    context,
                    "Уведомления запрещены — включите их в настройках системы",
                    Toast.LENGTH_SHORT
                ).show()
            }
        }
    }

    fun requestNotificationsPermissionIfNeeded(): Boolean {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.TIRAMISU) return true
        val granted = ContextCompat.checkSelfPermission(
            context,
            Manifest.permission.POST_NOTIFICATIONS
        ) == PackageManager.PERMISSION_GRANTED
        if (!granted) {
            notificationsPermissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
        }
        return granted
    }

    val notificationsAll by preferences.notificationsAll.collectAsStateWithLifecycle()
    val episodesReverse by preferences.episodesIsReverse.collectAsStateWithLifecycle()
    val playerSkips by preferences.playerSkips.collectAsStateWithLifecycle()
    val playerSkipsTimer by preferences.playerSkipsTimer.collectAsStateWithLifecycle()
    val playerInactiveTimer by preferences.playerInactiveTimer.collectAsStateWithLifecycle()
    val playerAutoplay by preferences.playerAutoplay.collectAsStateWithLifecycle()
    val playerQuality by preferences.playerQuality.collectAsStateWithLifecycle()
    val downloadQualityMode by preferences.downloadQuality.collectAsStateWithLifecycle()
    val downloadParallelLimit by preferences.downloadParallelLimit.collectAsStateWithLifecycle()
    val playerTransport by preferences.playerTransport.collectAsStateWithLifecycle()
    val kodikToken by preferences.kodikToken.collectAsStateWithLifecycle()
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
            downloadQualityMode = downloadQualityMode,
            downloadParallelLimit = downloadParallelLimit,
            playerTransport = playerTransport,
            themeMode = themeMode,
            kodikToken = kodikToken.trim().ifBlank { KodikDefaults.TOKENS.firstOrNull().orEmpty() },
            versionName = sharedBuildConfig.versionName,
            buildDate = sharedBuildConfig.buildDate,
            debug = BuildConfig.DEBUG,
        ),
        onBackClick = onBackClick,
        onNotificationsChange = { enabled ->
            preferences.notificationsAll.value = enabled
            NewEpisodesScheduler.sync(context, enabled)
            if (enabled) {
                requestNotificationsPermissionIfNeeded()
            }
        },
        onTestNotificationClick = {
            if (requestNotificationsPermissionIfNeeded()) {
                NewEpisodesNotifier.showTest(context)
            } else {
                pendingTestNotification = true
            }
        },
        onThemeSelect = appThemeController::setMode,
        onEpisodesReverseChange = { preferences.episodesIsReverse.value = it },
        onQualitySelect = { preferences.playerQuality.value = it },
        onDownloadQualitySelect = { preferences.downloadQuality.value = it },
        onDownloadParallelSelect = { preferences.downloadParallelLimit.value = it },
        onPlayerSkipsChange = { preferences.playerSkips.value = it },
        onPlayerSkipsTimerChange = { preferences.playerSkipsTimer.value = it },
        onPlayerInactiveTimerChange = { preferences.playerInactiveTimer.value = it },
        onPlayerAutoplayChange = { preferences.playerAutoplay.value = it },
        onTransportSelect = { preferences.playerTransport.value = it },
        onKodikTokenChange = { preferences.kodikToken.value = it },
        onCheckUpdateClick = onCheckUpdateClick,
    )
}
