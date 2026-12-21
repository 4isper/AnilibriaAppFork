package ru.radiationx.anilibria.ui.activities.player

import android.content.Context
import android.content.Intent
import android.os.Build
import android.os.Bundle
import android.util.Rational
import android.view.WindowManager
import androidx.activity.OnBackPressedCallback
import androidx.activity.enableEdgeToEdge
import androidx.appcompat.app.AppCompatDelegate
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.ComposeView
import androidx.compose.ui.platform.ViewCompositionStrategy
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.WindowInsetsControllerCompat
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.lifecycleScope
import androidx.media3.common.util.UnstableApi
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.filter
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.launchIn
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.mapLatest
import kotlinx.coroutines.flow.onEach
import kotlinx.coroutines.flow.sample
import ru.radiationx.anilibria.ui.activities.BaseActivity
import ru.radiationx.anilibria.ui.activities.WebPlayerActivity
import ru.radiationx.anilibria.ui.activities.player.controllers.KeepScreenOnController
import ru.radiationx.anilibria.ui.activities.player.controllers.OrientationController
import ru.radiationx.anilibria.ui.activities.player.controllers.PictureInPictureController
import ru.radiationx.anilibria.ui.activities.player.di.SharedPlayerData
import ru.radiationx.anilibria.ui.activities.player.ext.getEpisode
import ru.radiationx.anilibria.ui.activities.player.mappers.toPlaylistItem
import ru.radiationx.anilibria.ui.activities.player.models.PlayerAction
import ru.radiationx.data.entity.domain.kodik.KodikPlayRequest
import ru.radiationx.anilibria.ui.compose.AppComposeTheme
import ru.radiationx.data.entity.domain.types.EpisodeId
import ru.radiationx.media.mobile.PlayerView
import ru.radiationx.media.mobile.models.PlayButtonState
import org.koin.android.ext.android.inject
import org.koin.androidx.viewmodel.ext.android.viewModel
import ru.radiationx.shared.ktx.android.getExtra
import ru.radiationx.shared.ktx.android.getExtraNotNull
import ru.radiationx.shared.ktx.android.isLaunchedFromHistory
import ru.radiationx.shared.ktx.android.launchInResumed
import ru.radiationx.shared.ktx.android.startMainActivity

class VideoPlayerActivity : BaseActivity() {

    companion object {
        private const val ARG_EPISODE_ID = "ARG_EPISODE_ID"
        private const val ARG_KODIK_REQUEST = "ARG_KODIK_REQUEST"
        private const val KEY_EPISODE_ID = "KEY_EPISODE_ID"

        fun newIntent(context: Context, episodeId: EpisodeId) =
            Intent(context, VideoPlayerActivity::class.java).apply {
                putExtra(ARG_EPISODE_ID, episodeId)
            }

        fun newIntent(context: Context, request: KodikPlayRequest) =
            Intent(context, VideoPlayerActivity::class.java).apply {
                putExtra(ARG_EPISODE_ID, request.episodeId)
                putExtra(ARG_KODIK_REQUEST, request)
            }
    }

    private val playAction = PictureInPictureController.Action(
        code = 1,
        title = "Пуск",
        icRes = ru.radiationx.media.mobile.R.drawable.ic_media_play_arrow_24
    )

    private val pauseAction = PictureInPictureController.Action(
        code = 2,
        title = "Пауза",
        icRes = ru.radiationx.media.mobile.R.drawable.ic_media_pause_24
    )

    private val replayAction = PictureInPictureController.Action(
        code = 3,
        title = "Реплей",
        icRes = ru.radiationx.media.mobile.R.drawable.ic_media_replay_24
    )

    private val prevAction = PictureInPictureController.Action(
        code = 4,
        title = "Предыдущая",
        icRes = ru.radiationx.media.mobile.R.drawable.ic_media_skip_previous_24
    )

    private val nextAction = PictureInPictureController.Action(
        code = 5,
        title = "Слудующая",
        icRes = ru.radiationx.media.mobile.R.drawable.ic_media_skip_next_24
    )

    private val pipController by lazy { PictureInPictureController(this) }

    private val orientationController by lazy { OrientationController(this) }

    private val keepScreenOnController by lazy { KeepScreenOnController(this) }

    private val player by inject<PlayerHolder>()

    private val sharedPlayerData by inject<SharedPlayerData>()

    private val viewModel by viewModel<PlayerViewModel>()

    private val settingsViewModel by viewModel<PlayerSettingViewModel>()

    private lateinit var playerView: PlayerView

    private var showSettings by mutableStateOf(false)

    private var showPlaylist by mutableStateOf(false)

    override fun attachBaseContext(newBase: Context?) {
        delegate.localNightMode = AppCompatDelegate.MODE_NIGHT_YES
        super.attachBaseContext(newBase)
    }

    @UnstableApi
    override fun onCreate(savedInstanceState: Bundle?) {
        enableEdgeToEdge()
        super.onCreate(savedInstanceState)
        playerView = PlayerView(this)
        if (isLaunchedFromHistory()) {
            startMainActivity()
            finish()
            return
        }
        val kodikRequest = intent.getExtra<KodikPlayRequest>(ARG_KODIK_REQUEST)
        if (kodikRequest != null) {
            sharedPlayerData.attachKodik(kodikRequest)
        } else {
            sharedPlayerData.attach(getExtraNotNull(ARG_EPISODE_ID))
        }
        onBackPressedDispatcher.addCallback(this, object : OnBackPressedCallback(true) {
            override fun handleOnBackPressed() {
                if (!playerView.uiLockState.value) {
                    isEnabled = false
                    onBackPressedDispatcher.onBackPressed()
                }
            }
        })
        initKeepScreenOnController()
        initUiController()
        initFullscreenController()
        initPipController()
        initSettingsController()
        initStateCollectors()
        setPlayerContent()
        handleEpisode(intent, savedInstanceState, false)
        updateWebPlayerFallback()
    }

    private fun initStateCollectors() {
        viewModel.actions.onEach { action ->
            when (action) {
                is PlayerAction.PlayEpisode -> {
                    val items = action.episodes.map { it.toPlaylistItem() }
                    val index = action.episodes.indexOfFirst { it.id == action.episodeId }
                    playerView.prepare(items, index, action.seek)
                }

                is PlayerAction.PlaylistChange -> {
                    val items = action.episodes.map { it.toPlaylistItem() }
                    playerView.changePlaylist(items)
                }

                is PlayerAction.Play -> {
                    if (action.seek != null && action.seek != playerView.timelineState.value.position) {
                        playerView.seekTo(action.seek)
                    }
                    // fix case when app hidden before "play" called
                    if (lifecycle.currentState.isAtLeast(Lifecycle.State.STARTED)) {
                        playerView.play()
                    }
                }

                is PlayerAction.ShowPlaylist -> {
                    showPlaylist = true
                }
            }
        }.launchIn(lifecycleScope)

        settingsViewModel.actions.onEach {
            showSettings = true
        }.launchIn(lifecycleScope)

        settingsViewModel.settingsState.onEach {
            playerView.setSpeed(it.currentSpeed)
            playerView.setSkipsEnabled(it.skipsEnabled)
            playerView.setSkipsTimerEnabled(it.skipsTimerEnabled)
        }.launchIn(lifecycleScope)

        settingsViewModel.settingsState.onEach {
            player.getPlayer().pauseAtEndOfMediaItems = !it.autoplayEnabled
        }.launchInResumed(this)

        playerView.timelineState
            .sample(10000)
            .filter { it.duration > 0 }
            .map { it.position to it.duration }
            .distinctUntilChanged()
            .onEach { (position, duration) ->
                val episode = playerView.playlistState.value.currentItem?.getEpisode()
                if (episode != null) {
                    viewModel.saveEpisodeSeek(episode.id, position, duration)
                }
            }
            .launchIn(lifecycleScope)

        playerView.mediaItemTransitionFlow
            .onEach { playerView.pause() }
            .onEach { transition ->
                val episode = transition.mediaItem?.getEpisode() ?: return@onEach
                viewModel.onEpisodeChanged(episode.id)
            }
            .mapLatest { transition ->
                val timeline = playerView.timelineState.first { it.duration > 0 }
                transition to timeline
            }
            .onEach { (transition, timeline) ->
                val episode = transition.mediaItem?.getEpisode() ?: return@onEach
                viewModel.onEpisodeTransition(episode.id, timeline.duration)
            }
            .launchIn(lifecycleScope)
    }

    private fun setPlayerContent() {
        val composeView = ComposeView(this).apply {
            setViewCompositionStrategy(ViewCompositionStrategy.DisposeOnViewTreeLifecycleDestroyed)
            setContent {
                AppComposeTheme {
                    val loadingState by viewModel.loadingState.collectAsStateWithLifecycle()
                    val settingsState by produceState<PlayerSettingsState?>(
                        initialValue = null,
                        key1 = settingsViewModel,
                    ) {
                        settingsViewModel.settingsState.collect { value = it }
                    }
                    val dataState by sharedPlayerData.dataState.collectAsStateWithLifecycle()
                    val episodeId by sharedPlayerData.episodeId.collectAsStateWithLifecycle()
                    val kodikLink = sharedPlayerData.kodikRequest?.embedLink
                    PlayerScreen(
                        playerView = playerView,
                        loadingState = loadingState,
                        settingsState = settingsState,
                        playlistData = dataState.data,
                        currentEpisodeId = episodeId,
                        showSettings = showSettings,
                        showPlaylist = showPlaylist,
                        onDismissSettings = { showSettings = false },
                        onDismissPlaylist = { showPlaylist = false },
                        onBackClick = { finish() },
                        onPlaylistClick = { viewModel.onPlaylistClick() },
                        onRefreshClick = { viewModel.refresh() },
                        onQualitySelected = settingsViewModel::onQualitySelected,
                        onSpeedSelected = settingsViewModel::onSpeedSelected,
                        onSkipsSelected = settingsViewModel::onSkipsEnabledSelected,
                        onSkipsTimerSelected = settingsViewModel::onSkipsTimerEnabledChange,
                        onInactiveTimerSelected = settingsViewModel::onInactiveTimerEnabledChange,
                        onAutoplaySelected = settingsViewModel::onAutoplayEnabledChange,
                        onEpisodeSelected = { episode ->
                            sharedPlayerData.onEpisodeSelected.set(episode)
                            showPlaylist = false
                        },
                        onWebPlayerClick = kodikLink?.let { link ->
                            {
                                startActivity(
                                    WebPlayerActivity.newIntent(this@VideoPlayerActivity, link)
                                )
                            }
                        },
                    )
                }
            }
        }
        setContentView(composeView)
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        handleEpisode(intent, null, true)
    }

    @UnstableApi
    override fun onStart() {
        super.onStart()

        player.attach(this)
        playerView.setPlayer(player.getPlayer())
    }

    override fun onStop() {
        super.onStop()

        playerView.pause()
        val timeline = playerView.timelineState.value.takeIf { it.duration > 0 }
        val episode = playerView.playlistState.value.currentItem?.getEpisode()
        if (timeline != null && episode != null) {
            viewModel.saveEpisodeSeek(episode.id, timeline.position, timeline.duration)
        }

        playerView.setPlayer(null)
        player.detach()
    }

    override fun onSaveInstanceState(outState: Bundle) {
        super.onSaveInstanceState(outState)
        outState.putParcelable(KEY_EPISODE_ID, viewModel.episodeId.value)
    }

    override fun onDestroy() {
        super.onDestroy()
        if (!isLaunchedFromHistory() && ::playerView.isInitialized) {
            playerView.destroy()
            player.destroy()
        }
    }

    override fun onUserInteraction() {
        super.onUserInteraction()
        keepScreenOnController.onUserInteraction()
        playerView.onInteraction()
    }

    private fun handleEpisode(intent: Intent, bundle: Bundle?, isNewIntent: Boolean) {
        val kodikRequest = intent.getExtra<KodikPlayRequest>(ARG_KODIK_REQUEST)
        val intentEpisodeId = intent.getExtraNotNull<EpisodeId>(ARG_EPISODE_ID)
        val savedEpisodeId = bundle?.getExtra<EpisodeId>(KEY_EPISODE_ID)
        val episodeId = if (isNewIntent) {
            intentEpisodeId
        } else {
            savedEpisodeId ?: intentEpisodeId
        }
        if (isNewIntent) {
            if (kodikRequest != null) {
                sharedPlayerData.attachKodik(kodikRequest)
            } else {
                sharedPlayerData.clearKodikRequest()
            }
            updateWebPlayerFallback()
        }
        viewModel.initialPlayEpisode(episodeId)
    }

    /** Кнопка «Открыть в веб-плеере» в панели ошибок — только для Kodik-серий. */
    private fun updateWebPlayerFallback() {
        if (!::playerView.isInitialized) return
        val hasKodik = sharedPlayerData.kodikRequest != null
        playerView.setWebPlayerFallbackVisible(hasKodik)
        playerView.onWebPlayerClick = if (hasKodik) {
            {
                sharedPlayerData.kodikRequest?.let { request ->
                    startActivity(WebPlayerActivity.newIntent(this, request.embedLink))
                }
            }
        } else {
            null
        }
    }

    private fun initSettingsController() {
        playerView.onSkipClick = {
            settingsViewModel.onSkipsTimerEnabledChange(true)
        }

        playerView.onCancelSkipClick = {
            settingsViewModel.onSkipsTimerEnabledChange(false)
        }
    }

    private fun initUiController() {
        playerView.onSettingsClick = {
            settingsViewModel.onSettingsClick()
        }

        combine(
            viewModel.loadingState.map { it.loading || it.error != null }.distinctUntilChanged(),
            playerView.uiShowState
        ) { loadingVisible, playerVisible ->
            loadingVisible || playerVisible
        }.onEach { isUiVisible ->
            WindowCompat.getInsetsController(window, window.decorView).apply {
                if (isUiVisible) {
                    show(WindowInsetsCompat.Type.navigationBars())
                    show(WindowInsetsCompat.Type.statusBars())
                    show(WindowInsetsCompat.Type.displayCutout())
                } else {
                    hide(WindowInsetsCompat.Type.navigationBars())
                    hide(WindowInsetsCompat.Type.statusBars())
                    hide(WindowInsetsCompat.Type.displayCutout())
                }
            }
        }.launchIn(lifecycleScope)
    }

    private fun initKeepScreenOnController() {
        playerView.playerState.onEach {
            keepScreenOnController.setPlaying(it.isPlaying)
        }.launchIn(lifecycleScope)

        keepScreenOnController.state.onEach {
            window.decorView.keepScreenOn = it
        }.launchIn(lifecycleScope)

        settingsViewModel.settingsState.onEach {
            keepScreenOnController.setTimerEnabled(it.inactiveTimerEnabled)
        }.launchIn(lifecycleScope)
    }

    private fun initFullscreenController() {
        WindowCompat.getInsetsController(window, window.decorView).apply {
            systemBarsBehavior = WindowInsetsControllerCompat.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE
        }
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
            window.attributes.layoutInDisplayCutoutMode = if (isInMultiWindowMode) {
                WindowManager.LayoutParams.LAYOUT_IN_DISPLAY_CUTOUT_MODE_DEFAULT
            } else {
                WindowManager.LayoutParams.LAYOUT_IN_DISPLAY_CUTOUT_MODE_SHORT_EDGES
            }
        }
        orientationController.init()
        orientationController.setOrientation(OrientationController.Orientation.LANDSCAPE)
        orientationController.state.onEach {
            playerView.setFullscreenVisible(it.available)
            playerView.setFullscreenActive(it.actualOrientation == OrientationController.Orientation.LANDSCAPE)
        }.launchIn(lifecycleScope)

        playerView.onFullscreenClick = {
            orientationController.updateOrientation {
                if (it == OrientationController.Orientation.LANDSCAPE) {
                    null
                } else {
                    OrientationController.Orientation.LANDSCAPE
                }
            }
        }

        playerView.uiLockState.onEach {
            orientationController.setUiLock(it)
        }.launchIn(lifecycleScope)
    }

    private fun initPipController() {
        pipController.init()
        playerView.outputState.onEach { videoOutputState ->
            val aspectRatio = videoOutputState.videoSize.let {
                Rational(it.width, it.height)
            }
            pipController.updateParams {
                it.copy(
                    sourceHintRect = videoOutputState.hintRect,
                    aspectRatio = aspectRatio
                )
            }
        }.launchIn(lifecycleScope)

        combine(
            playerView.playerState.map { it.commands }.distinctUntilChanged(),
            playerView.playButtonState
        ) { commands, playButtonState ->
            buildList {
                add(prevAction.copy(isEnabled = commands.seekToPreviousMediaItem))
                when (playButtonState) {
                    PlayButtonState.PLAY -> add(playAction)
                    PlayButtonState.PAUSE -> add(pauseAction)
                    PlayButtonState.REPLAY -> add(replayAction)
                }
                add(nextAction.copy(isEnabled = commands.seekToNextMediaItem))
            }
        }.onEach { actions ->
            pipController.updateParams {
                it.copy(actions = actions)
            }
        }.launchIn(lifecycleScope)

        pipController.state.onEach {
            playerView.setPipVisible(it.canEnter)
            playerView.setPipActive(it.active)
        }.launchIn(lifecycleScope)

        playerView.onPipClick = {
            pipController.enter()
        }

        pipController.actionsListener = {
            when (it.code) {
                prevAction.code -> {
                    playerView.prev()
                }

                nextAction.code -> {
                    playerView.next()
                }

                playAction.code, pauseAction.code, replayAction.code -> {
                    playerView.handlePlayClick()
                }
            }
        }
    }
}
