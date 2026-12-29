package ru.radiationx.anilibria.ui.tv.screens

import android.app.Activity
import android.content.Context
import android.content.ContextWrapper
import android.net.Uri
import android.view.KeyEvent
import android.view.WindowManager
import androidx.activity.compose.BackHandler
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.focusable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalLifecycleOwner
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.media3.common.MediaItem
import androidx.media3.common.PlaybackParameters
import androidx.media3.common.Player
import androidx.media3.common.util.UnstableApi
import androidx.media3.datasource.DefaultDataSource
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.exoplayer.source.DefaultMediaSourceFactory
import androidx.media3.ui.AspectRatioFrameLayout
import androidx.media3.ui.PlayerView
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import org.koin.androidx.compose.koinViewModel
import org.koin.core.context.GlobalContext
import org.koin.core.parameter.parametersOf
import ru.radiationx.anilibria.R
import ru.radiationx.anilibria.screen.player.PlayerExtra
import ru.radiationx.anilibria.screen.player.PlayerViewModel
import ru.radiationx.anilibria.ui.tv.LoadingOverlay
import ru.radiationx.anilibria.ui.tv.LocalGuidedRouter
import ru.radiationx.anilibria.ui.tv.ObserveLifecycle
import ru.radiationx.anilibria.ui.tv.TvButton
import ru.radiationx.anilibria.ui.tv.TvColors
import ru.radiationx.anilibria.ui.tv.TvIconButton
import ru.radiationx.anilibria.ui.tv.TvIcons
import ru.radiationx.anilibria.ui.tv.TvProgressBar
import ru.radiationx.anilibria.ui.tv.awaitResumed
import ru.radiationx.data.datasource.holders.PreferencesHolder
import ru.radiationx.data.entity.common.PlayerQuality
import ru.radiationx.data.entity.domain.release.PlayerSkips
import ru.radiationx.data.entity.domain.types.EpisodeId
import ru.radiationx.data.entity.domain.types.ReleaseId
import ru.radiationx.data.player.PlayerDataSourceProvider

@androidx.annotation.OptIn(UnstableApi::class)
@Composable
fun PlayerScreenContent(releaseId: ReleaseId, episodeId: EpisodeId?) {
    val extra = remember(releaseId, episodeId) { PlayerExtra(releaseId, episodeId) }
    val viewModel: PlayerViewModel = koinViewModel { parametersOf(extra) }
    ObserveLifecycle(viewModel)

    val context = LocalContext.current
    val activity = remember(context) { context.findActivity() }
    val video by viewModel.videoData.collectAsStateWithLifecycle()
    val quality by viewModel.qualityState.collectAsStateWithLifecycle()
    val speed by viewModel.speedState.collectAsStateWithLifecycle()

    val preferencesHolder = remember { GlobalContext.get().get<PreferencesHolder>() }
    val autoSkip by preferencesHolder.playerSkipsTimer.collectAsStateWithLifecycle()

    val exoPlayer = remember {
        val dataSourceProvider = GlobalContext.get().get<PlayerDataSourceProvider>()
        val dataSourceType = dataSourceProvider.get()
        val dataSourceFactory = DefaultDataSource.Factory(context, dataSourceType.factory)
        val mediaSourceFactory = DefaultMediaSourceFactory(context).apply {
            setDataSourceFactory(dataSourceFactory)
        }
        ExoPlayer.Builder(context)
            .setMediaSourceFactory(mediaSourceFactory)
            .setHandleAudioBecomingNoisy(true)
            .build()
    }

    var position by remember { mutableLongStateOf(0L) }
    var duration by remember { mutableLongStateOf(0L) }
    var controlsVisible by remember { mutableStateOf(true) }
    var interactionTick by remember { mutableIntStateOf(0) }
    var skipCountdown by remember { mutableStateOf<Int?>(null) }
    val skipped = remember { mutableStateListOf<PlayerSkips.Skip>() }

    val rootFocus = remember { FocusRequester() }
    val playFocus = remember { FocusRequester() }
    val skipFocus = remember { FocusRequester() }
    val qualityFocus = remember { FocusRequester() }
    val speedFocus = remember { FocusRequester() }
    val episodesFocus = remember { FocusRequester() }
    var lastControlFocus by remember { mutableStateOf<FocusRequester?>(null) }
    var wasGuidedOpen by remember { mutableStateOf(false) }
    val guidedOpen = LocalGuidedRouter.current.stack.isNotEmpty()

    val currentSkip: PlayerSkips.Skip? = remember(video, position, skipped.size) {
        val skips = video?.skips
        skips?.opening?.takeIf { it !in skipped && position in it.start..it.end }
            ?: skips?.ending?.takeIf { it !in skipped && position in it.start..it.end }
    }
    val skipActive = currentSkip != null

    DisposableEffect(activity) {
        activity?.window?.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
        onDispose {
            activity?.window?.clearFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
        }
    }

    DisposableEffect(exoPlayer, viewModel) {
        val listener = object : Player.Listener {
            override fun onPlaybackStateChanged(playbackState: Int) {
                when (playbackState) {
                    Player.STATE_ENDED -> viewModel.onComplete(exoPlayer.currentPosition)
                    Player.STATE_READY -> viewModel.onPrepare(exoPlayer.duration)
                }
            }
        }
        exoPlayer.addListener(listener)
        onDispose {
            viewModel.onPauseClick(exoPlayer.currentPosition)
            exoPlayer.removeListener(listener)
            exoPlayer.release()
        }
    }

    val lifecycleOwner = LocalLifecycleOwner.current
    DisposableEffect(lifecycleOwner, exoPlayer, viewModel) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_PAUSE) {
                viewModel.onPauseClick(exoPlayer.currentPosition)
                exoPlayer.pause()
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }

    LaunchedEffect(Unit) {
        viewModel.playAction.collect { shouldPlay ->
            if (shouldPlay) exoPlayer.play() else exoPlayer.pause()
        }
    }

    LaunchedEffect(video) {
        val current = video ?: return@LaunchedEffect
        skipped.clear()
        exoPlayer.setMediaItem(MediaItem.fromUri(Uri.parse(current.url)), false)
        exoPlayer.seekTo(current.seek)
        exoPlayer.prepare()
    }

    LaunchedEffect(speed) {
        speed?.let { exoPlayer.playbackParameters = PlaybackParameters(it) }
    }

    LaunchedEffect(exoPlayer) {
        while (isActive) {
            position = exoPlayer.currentPosition.coerceAtLeast(0L)
            duration = exoPlayer.duration.coerceAtLeast(0L)
            delay(250)
        }
    }

    LaunchedEffect(currentSkip, autoSkip) {
        val skip = currentSkip
        if (skip == null) {
            skipCountdown = null
            return@LaunchedEffect
        }
        controlsVisible = false
        if (autoSkip) {
            for (sec in 5 downTo 1) {
                skipCountdown = sec
                delay(1000)
            }
            skipCountdown = null
            if (currentSkip === skip || currentSkip == skip) {
                exoPlayer.seekTo(skip.end)
                skipped.add(skip)
            }
        } else {
            skipCountdown = null
        }
    }

    LaunchedEffect(controlsVisible, interactionTick, skipActive, guidedOpen) {
        if (controlsVisible && !skipActive && !guidedOpen) {
            delay(5000)
            controlsVisible = false
        }
    }

    LaunchedEffect(controlsVisible, skipActive, currentSkip, guidedOpen) {
        val closedGuided = wasGuidedOpen && !guidedOpen
        wasGuidedOpen = guidedOpen
        if (guidedOpen) return@LaunchedEffect
        lifecycleOwner.awaitResumed()
        delay(40)
        when {
            skipActive -> skipFocus.requestFocus()
            controlsVisible && closedGuided -> (lastControlFocus ?: playFocus).requestFocus()
            controlsVisible -> playFocus.requestFocus()
            else -> rootFocus.requestFocus()
        }
    }

    BackHandler(enabled = controlsVisible && !guidedOpen) {
        controlsVisible = false
    }

    fun showControls() {
        controlsVisible = true
        interactionTick++
    }

    fun seekBy(deltaMs: Long) {
        val target = (exoPlayer.currentPosition + deltaMs)
            .coerceAtLeast(0L)
            .let { if (duration > 0) it.coerceAtMost(duration) else it }
        exoPlayer.seekTo(target)
        interactionTick++
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Color.Black)
            .focusRequester(rootFocus)
            .focusable()
            .onPreviewKeyEvent { event ->
                if (event.type != KeyEventType.KeyDown) return@onPreviewKeyEvent false
                when (event.key) {
                    Key.DirectionCenter, Key.Enter, Key.Spacebar -> {
                        if (!controlsVisible) {
                            val playing = exoPlayer.playWhenReady && exoPlayer.playbackState != Player.STATE_ENDED
                            if (playing) exoPlayer.pause() else exoPlayer.play()
                            interactionTick++
                            true
                        } else {
                            false
                        }
                    }

                    Key.DirectionLeft -> {
                        if (!controlsVisible) {
                            seekBy(-10_000L)
                            true
                        } else {
                            false
                        }
                    }

                    Key.DirectionRight -> {
                        if (!controlsVisible) {
                            seekBy(10_000L)
                            true
                        } else {
                            false
                        }
                    }

                    Key.DirectionUp, Key.DirectionDown -> {
                        if (!controlsVisible) {
                            showControls()
                            true
                        } else {
                            false
                        }
                    }

                    Key.MediaPlayPause -> {
                        if (exoPlayer.isPlaying) exoPlayer.pause() else exoPlayer.play()
                        interactionTick++
                        true
                    }

                    Key.MediaNext -> {
                        viewModel.onNextClick(exoPlayer.currentPosition)
                        true
                    }

                    Key.MediaPrevious -> {
                        viewModel.onPrevClick(exoPlayer.currentPosition)
                        true
                    }

                    else -> false
                }
            },
    ) {
        AndroidView(
            factory = { viewContext ->
                PlayerView(viewContext).apply {
                    useController = false
                    resizeMode = AspectRatioFrameLayout.RESIZE_MODE_FIT
                    setShutterBackgroundColor(android.graphics.Color.BLACK)
                    player = exoPlayer
                }
            },
            modifier = Modifier.fillMaxSize(),
        )

        if (video == null) {
            LoadingOverlay(visible = true)
        }

        if (controlsVisible && !skipActive) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(
                        Brush.verticalGradient(
                            listOf(
                                Color(0x99000000),
                                Color(0x80000000),
                                Color(0x80000000),
                                Color(0xCC000000),
                            )
                        )
                    ),
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(horizontal = 56.dp, vertical = 48.dp),
                ) {
                    Spacer(Modifier.weight(1f))
                    Text(
                        text = video?.title.orEmpty(),
                        color = TvColors.textDefault,
                        fontSize = 28.sp,
                        maxLines = 1,
                    )
                    if (!video?.subtitle.isNullOrEmpty()) {
                        Spacer(Modifier.height(2.dp))
                        Text(
                            text = video?.subtitle.orEmpty(),
                            color = TvColors.textDefault.copy(alpha = 0.85f),
                            fontSize = 16.sp,
                            maxLines = 1,
                        )
                    }
                    Spacer(Modifier.height(20.dp))
                    Row(
                        modifier = Modifier.offset(x = (-12).dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(32.dp),
                    ) {
                        PlayerActionButton(
                            contentDescription = "Предыдущая серия",
                            onClick = {
                                viewModel.onPrevClick(exoPlayer.currentPosition)
                                interactionTick++
                            },
                        ) { focused ->
                            Icon(
                                imageVector = TvIcons.SkipPrevious,
                                contentDescription = null,
                                tint = if (focused) TvColors.buttonContentFocused else TvColors.textDefault,
                                modifier = Modifier.size(28.dp),
                            )
                        }
                        PlayerActionButton(
                            contentDescription = if (exoPlayer.isPlaying) "Пауза" else "Смотреть",
                            onClick = {
                                if (exoPlayer.isPlaying) exoPlayer.pause() else exoPlayer.play()
                                interactionTick++
                            },
                            focusRequester = playFocus,
                        ) { focused ->
                            Icon(
                                imageVector = if (exoPlayer.isPlaying) TvIcons.Pause else TvIcons.PlayArrow,
                                contentDescription = null,
                                tint = if (focused) TvColors.buttonContentFocused else TvColors.textDefault,
                                modifier = Modifier.size(32.dp),
                            )
                        }
                        PlayerActionButton(
                            contentDescription = "Следующая серия",
                            onClick = {
                                viewModel.onNextClick(exoPlayer.currentPosition)
                                interactionTick++
                            },
                        ) { focused ->
                            Icon(
                                imageVector = TvIcons.SkipNext,
                                contentDescription = null,
                                tint = if (focused) TvColors.buttonContentFocused else TvColors.textDefault,
                                modifier = Modifier.size(28.dp),
                            )
                        }
                    }
                    Spacer(Modifier.height(16.dp))
                    TvProgressBar(
                        progress = if (duration > 0) (position.toFloat() / duration).coerceIn(0f, 1f) else 0f,
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(4.dp),
                    )
                    Spacer(Modifier.height(16.dp))
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Row(
                            modifier = Modifier.offset(x = (-12).dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(32.dp),
                        ) {
                            PlayerActionButton(
                                contentDescription = "Качество: ${quality.toLabel()}",
                                onClick = { viewModel.onQualityClick(exoPlayer.currentPosition) },
                                focusRequester = qualityFocus,
                                onFocused = { lastControlFocus = qualityFocus },
                            ) { focused ->
                                val iconRes = when (quality) {
                                    PlayerQuality.SD -> R.drawable.ic_quality_sd_base
                                    PlayerQuality.HD -> R.drawable.ic_quality_hd_base
                                    else -> R.drawable.ic_quality_full_hd_base
                                }
                                Icon(
                                    painter = painterResource(iconRes),
                                    contentDescription = null,
                                    tint = if (focused) TvColors.buttonContentFocused else TvColors.textDefault,
                                    modifier = Modifier.size(28.dp),
                                )
                            }
                            PlayerActionButton(
                                contentDescription = "Скорость воспроизведения",
                                onClick = viewModel::onSpeedClick,
                                focusRequester = speedFocus,
                                onFocused = { lastControlFocus = speedFocus },
                            ) { focused ->
                                Icon(
                                    imageVector = TvIcons.Speed,
                                    contentDescription = null,
                                    tint = if (focused) TvColors.buttonContentFocused else TvColors.textDefault,
                                    modifier = Modifier.size(28.dp),
                                )
                            }
                            PlayerActionButton(
                                contentDescription = "Выбрать серию",
                                onClick = { viewModel.onEpisodesClick(exoPlayer.currentPosition) },
                                focusRequester = episodesFocus,
                                onFocused = { lastControlFocus = episodesFocus },
                            ) { focused ->
                                Icon(
                                    imageVector = TvIcons.PlaylistPlay,
                                    contentDescription = null,
                                    tint = if (focused) TvColors.buttonContentFocused else TvColors.textDefault,
                                    modifier = Modifier.size(28.dp),
                                )
                            }
                        }
                        Spacer(Modifier.weight(1f))
                        Text(
                            text = "${formatTime(position)} / ${formatTime(duration)}",
                            color = Color(0xFFB2EEEE),
                            fontSize = 12.sp,
                        )
                    }
                }
            }
        }

        val skip = currentSkip
        if (skip != null) {
            Row(
                modifier = Modifier
                    .align(Alignment.BottomEnd)
                    .padding(48.dp),
                horizontalArrangement = Arrangement.spacedBy(16.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                val countdown = skipCountdown
                val skipText = if (countdown != null) "Пропустить ($countdown)" else "Пропустить"
                TvButton(
                    text = skipText,
                    onClick = {
                        exoPlayer.seekTo(skip.end)
                        skipped.add(skip)
                        preferencesHolder.playerSkipsTimer.value = true
                    },
                    focusRequester = skipFocus,
                )
                TvButton(
                    text = "Смотреть",
                    onClick = {
                        skipped.add(skip)
                        preferencesHolder.playerSkipsTimer.value = false
                    },
                )
            }
        }
    }
}

private fun PlayerQuality?.toLabel(): String = when (this) {
    PlayerQuality.SD -> "480p"
    PlayerQuality.HD -> "720p"
    PlayerQuality.FULLHD -> "1080p"
    null -> "Качество"
}

@Composable
private fun PlayerActionButton(
    contentDescription: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    focusRequester: FocusRequester? = null,
    onFocused: () -> Unit = {},
    content: @Composable (focused: Boolean) -> Unit,
) {
    var focused by remember { mutableStateOf(false) }
    val scale by animateFloatAsState(if (focused) 1.12f else 1f, label = "playerActionScale")
    Box(
        modifier = modifier
            .size(48.dp)
            .graphicsLayer {
                scaleX = scale
                scaleY = scale
            }
            .clip(CircleShape)
            .background(if (focused) TvColors.buttonBackgroundFocused else Color.Transparent)
            .onFocusChanged {
                focused = it.isFocused
                if (it.isFocused) onFocused()
            }
            .then(if (focusRequester != null) Modifier.focusRequester(focusRequester) else Modifier)
            .clickable(onClick = onClick)
            .semantics { this.contentDescription = contentDescription },
        contentAlignment = Alignment.Center,
    ) {
        content(focused)
    }
}

private fun formatTime(ms: Long): String {
    val totalSeconds = (ms / 1000).coerceAtLeast(0)
    val hours = totalSeconds / 3600
    val minutes = (totalSeconds % 3600) / 60
    val seconds = totalSeconds % 60
    return if (hours > 0) {
        "$hours:${minutes.toString().padStart(2, '0')}:${seconds.toString().padStart(2, '0')}"
    } else {
        "$minutes:${seconds.toString().padStart(2, '0')}"
    }
}

private fun Context.findActivity(): Activity? {
    var current: Context = this
    while (current is ContextWrapper) {
        if (current is Activity) return current
        current = current.baseContext
    }
    return null
}
