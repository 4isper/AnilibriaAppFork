package ru.radiationx.anilibria.ui.tv

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.focusGroup
import androidx.compose.foundation.gestures.BringIntoViewSpec
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.itemsIndexed
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextFieldDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.focus.FocusDirection
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.RectangleShape
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.LocalLifecycleOwner
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.dp
import kotlin.coroutines.resume
import kotlin.math.abs
import androidx.compose.ui.unit.sp
import androidx.compose.runtime.produceState
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.LifecycleOwner
import androidx.lifecycle.ViewModelStore
import androidx.lifecycle.ViewModelStoreOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.repeatOnLifecycle
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.withContext
import ru.radiationx.anilibria.R
import ru.radiationx.anilibria.common.BaseCardsViewModel
import ru.radiationx.anilibria.common.CardItem
import ru.radiationx.anilibria.common.LibriaCard
import ru.radiationx.anilibria.common.LinkCard
import ru.radiationx.anilibria.common.LoadingCard
import ru.radiationx.anilibria.screen.LifecycleViewModel
import ru.radiationx.shared_app.imageloader.loadImageBitmap
import androidx.compose.ui.graphics.asImageBitmap

/**
 * Compose on Android TV defaults to a "pivot" bring-into-view spec that scrolls the focused
 * item to 30% of the viewport even when it is already fully visible. For screens where content
 * should only scroll when actually needed (e.g. details header), use the minimal-scroll behavior.
 */
val TvMinimalBringIntoViewSpec: BringIntoViewSpec = object : BringIntoViewSpec {
    override fun calculateScrollDistance(offset: Float, size: Float, containerSize: Float): Float {
        val trailing = offset + size
        return when {
            offset >= 0f && trailing <= containerSize -> 0f
            offset < 0f && trailing > containerSize -> 0f
            abs(offset) < abs(trailing - containerSize) -> offset
            else -> trailing - containerSize
        }
    }
}

/** Приостанавливает корутину, пока владелец жизненного цикла не перейдёт в RESUMED. */
suspend fun LifecycleOwner.awaitResumed() {
    if (lifecycle.currentState.isAtLeast(Lifecycle.State.RESUMED)) return
    suspendCancellableCoroutine { continuation ->
        lateinit var observer: LifecycleEventObserver
        observer = LifecycleEventObserver { source, event ->
            if (event == Lifecycle.Event.ON_RESUME) {
                source.lifecycle.removeObserver(observer)
                if (continuation.isActive) continuation.resume(Unit)
            }
        }
        lifecycle.addObserver(observer)
        continuation.invokeOnCancellation { lifecycle.removeObserver(observer) }
    }
}

/**
 * Запрашивает фокус на [focusRequester] после того, как активити перейдёт в RESUMED и пройдёт
 * первый кадр. Нужно для autoFocus при восстановлении после process death: в onCreate окно
 * ещё не имеет фокуса, и немедленный requestFocus() теряется.
 */
@Composable
fun RequestFocusOnResume(
    focusRequester: FocusRequester,
    enabled: Boolean = true,
) {
    val lifecycleOwner = LocalLifecycleOwner.current
    val inGuidedOverlay = LocalInGuidedOverlay.current
    val guidedRouter = LocalGuidedRouter.current
    LaunchedEffect(enabled, lifecycleOwner, focusRequester, inGuidedOverlay) {
        if (!enabled) return@LaunchedEffect
        var requested = false
        lifecycleOwner.repeatOnLifecycle(Lifecycle.State.RESUMED) {
            if (!requested) {
                requested = true
                withFrameNanos { }
                // Основной экран под восстановленным guided-оверлеем не должен перехватывать фокус.
                if (inGuidedOverlay || guidedRouter.stack.isEmpty()) {
                    focusRequester.requestFocus()
                }
            }
        }
    }
}

val LocalTvBackground = staticCompositionLocalOf<TvBackgroundManager> {
    error("TvBackgroundManager is not provided")
}

class TvScreenVmOwner : ViewModelStoreOwner {
    override val viewModelStore = ViewModelStore()

    fun clear() {
        viewModelStore.clear()
    }
}

@Composable
fun ObserveLifecycle(vararg viewModels: LifecycleViewModel) {
    val owner = LocalLifecycleOwner.current
    DisposableEffect(owner, viewModels.size) {
        viewModels.forEach { owner.lifecycle.addObserver(it) }
        onDispose {
            viewModels.forEach { owner.lifecycle.removeObserver(it) }
        }
    }
}

@Composable
fun TvBackgroundHost(
    manager: TvBackgroundManager,
    modifier: Modifier = Modifier,
) {
    val color by animateColorAsState(manager.targetColor, tween(500), label = "tvBgColor")
    val foreground by animateFloatAsState(manager.targetForeground, tween(500), label = "tvBgForeground")
    Box(
        modifier = modifier
            .fillMaxSize()
            .drawBehind {
                drawRect(color)
                drawRect(
                    brush = Brush.linearGradient(
                        colors = listOf(TvColors.gradientOverlayStart, TvColors.gradientOverlayEnd),
                        start = Offset(0f, size.height),
                        end = Offset(size.width, 0f),
                    )
                )
                if (foreground > 0f) {
                    drawRect(TvColors.windowBackground.copy(alpha = foreground))
                }
            }
    )
}

@Composable
fun rememberUrlImage(url: String?): ImageBitmap? {
    val context = LocalContext.current
    val image by produceState<ImageBitmap?>(initialValue = null, key1 = url) {
        if (url.isNullOrBlank()) {
            value = null
            return@produceState
        }
        value = withContext(Dispatchers.IO) {
            runCatching { context.loadImageBitmap(url)?.asImageBitmap() }.getOrNull()
        }
    }
    return image
}

@Composable
fun TvSearchOrb(
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    var focused by remember { mutableStateOf(false) }
    Box(
        modifier = modifier
            .size(60.dp)
            .clip(CircleShape)
            .background(TvColors.accent)
            .onFocusChanged { focused = it.isFocused }
            .border(2.dp, if (focused) TvColors.contrastIcon else Color.Transparent, CircleShape)
            .clickable(onClick = onClick),
        contentAlignment = Alignment.Center,
    ) {
        Icon(
            imageVector = TvIcons.Search,
            contentDescription = "Поиск",
            tint = TvColors.contrastIcon,
            modifier = Modifier.size(28.dp),
        )
    }
}

@Composable
fun TvButton(
    text: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    primary: Boolean = false,
    outlined: Boolean = false,
    icon: ImageVector? = null,
    focusRequester: FocusRequester? = null,
    autoFocus: Boolean = false,
    fontSize: Int = 16,
    letterSpacing: TextUnit = 0.4.sp,
    cornerRadius: Dp = 24.dp,
    focusScale: Float = 1.1f,
    contentPadding: PaddingValues = PaddingValues(horizontal = 24.dp, vertical = 14.dp),
) {
    var focused by remember { mutableStateOf(false) }
    val scale by animateFloatAsState(if (focused) focusScale else 1f, label = "tvButtonScale")
    val background = when {
        !enabled -> TvColors.buttonBackground.copy(alpha = 0.4f)
        primary -> TvColors.accent
        focused -> TvColors.buttonBackgroundFocused
        outlined -> Color.Transparent
        else -> TvColors.buttonBackground
    }
    val contentColor = when {
        !enabled -> TvColors.textSecond.copy(alpha = 0.5f)
        primary -> TvColors.contrastIcon
        focused -> TvColors.buttonContentFocused
        outlined -> TvColors.textDefault
        else -> TvColors.textDefault
    }
    val shape = RoundedCornerShape(cornerRadius)
    Box(
        modifier = modifier
            .graphicsLayer {
                scaleX = scale
                scaleY = scale
            }
            .clip(shape)
            .background(background)
            .then(
                if (outlined && !focused) {
                    Modifier.border(1.dp, TvColors.textDefault.copy(alpha = 0.55f), shape)
                } else {
                    Modifier
                }
            )
            .onFocusChanged { focused = it.isFocused }
            .then(if (focusRequester != null) Modifier.focusRequester(focusRequester) else Modifier)
            .clickable(enabled = enabled, onClick = onClick)
            .padding(contentPadding),
        contentAlignment = Alignment.Center,
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            if (icon != null) {
                Icon(
                    imageVector = icon,
                    contentDescription = null,
                    tint = contentColor,
                    modifier = Modifier.size(20.dp),
                )
                Spacer(Modifier.width(6.dp))
            }
            Text(
                text = text.uppercase(),
                color = contentColor,
                fontSize = fontSize.sp,
                fontWeight = FontWeight.Medium,
                letterSpacing = letterSpacing,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
    }
    if (autoFocus && focusRequester != null) {
        RequestFocusOnResume(focusRequester)
    }
}

@Composable
fun TvIconButton(
    icon: ImageVector,
    contentDescription: String?,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    focusRequester: FocusRequester? = null,
    autoFocus: Boolean = false,
    size: Dp = 48.dp,
) {
    var focused by remember { mutableStateOf(false) }
    val scale by animateFloatAsState(if (focused) 1.1f else 1f, label = "tvIconBtnScale")
    Box(
        modifier = modifier
            .size(size)
            .graphicsLayer {
                scaleX = scale
                scaleY = scale
            }
            .clip(CircleShape)
            .background(if (focused) TvColors.buttonBackgroundFocused else TvColors.buttonBackground)
            .onFocusChanged { focused = it.isFocused }
            .then(if (focusRequester != null) Modifier.focusRequester(focusRequester) else Modifier)
            .clickable(enabled = enabled, onClick = onClick)
            .semantics { this.contentDescription = contentDescription.orEmpty() },
        contentAlignment = Alignment.Center,
    ) {
        Icon(
            imageVector = icon,
            contentDescription = null,
            tint = if (focused) TvColors.buttonContentFocused else TvColors.textDefault,
            modifier = Modifier.size(size * 0.5f),
        )
    }
    if (autoFocus && focusRequester != null) {
        RequestFocusOnResume(focusRequester)
    }
}

@Composable
fun TvCard(
    item: CardItem,
    modifier: Modifier = Modifier,
    autoFocus: Boolean = false,
    focusRequester: FocusRequester? = null,
    onFocused: () -> Unit = {},
    onClick: () -> Unit = {},
    onLinkBind: () -> Unit = {},
) {
    val isYoutube = item is LibriaCard && item.type is LibriaCard.Type.Youtube
    val width = if (isYoutube) 330.dp else 130.dp
    val height = 185.dp
    var focused by remember { mutableStateOf(false) }
    val scale by animateFloatAsState(if (focused) 1.15f else 1f, label = "tvCardScale")
    val shape = RectangleShape
    if (item is LinkCard) {
        LaunchedEffect(item) { onLinkBind() }
    }
    Box(
        modifier = modifier
            .size(width = width, height = height)
            .graphicsLayer {
                scaleX = scale
                scaleY = scale
                shadowElevation = if (focused) 18.dp.toPx() else 0f
                this.shape = shape
                clip = true
            }
            .clip(shape)
            .background(TvColors.cardBackground)
            .onFocusChanged {
                focused = it.isFocused
                if (it.isFocused) onFocused()
            }
            .then(if (focusRequester != null) Modifier.focusRequester(focusRequester) else Modifier)
            .clickable(onClick = onClick),
        contentAlignment = Alignment.Center,
    ) {
        when (item) {
            is LibriaCard -> {
                val image = rememberUrlImage(item.image)
                if (image != null) {
                    androidx.compose.foundation.Image(
                        bitmap = image,
                        contentDescription = item.title,
                        contentScale = ContentScale.Crop,
                        modifier = Modifier.fillMaxSize(),
                    )
                }
            }

            is LinkCard -> {
                Icon(
                    imageVector = TvIcons.ArrowForward,
                    contentDescription = item.title,
                    tint = TvColors.contrastIcon,
                    modifier = Modifier.size(48.dp),
                )
            }

            is LoadingCard -> {
                if (item.isError) {
                    Icon(
                        imageVector = TvIcons.Refresh,
                        contentDescription = item.title,
                        tint = TvColors.contrastIcon,
                        modifier = Modifier.size(48.dp),
                    )
                } else {
                    CircularProgressIndicator(
                        color = TvColors.contrastIcon,
                        strokeWidth = 3.dp,
                        modifier = Modifier.size(44.dp),
                    )
                }
            }
        }
    }
    if (autoFocus && focusRequester != null) {
        RequestFocusOnResume(focusRequester)
    }
}

@Composable
fun CardDescription(
    title: String,
    subtitle: String,
    modifier: Modifier = Modifier,
) {
    Column(
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = 56.dp, vertical = 8.dp),
    ) {
        if (title.isNotEmpty()) {
            Text(
                text = title,
                color = TvColors.textDefault,
                fontSize = 20.sp,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
        if (subtitle.isNotEmpty()) {
            Text(
                text = subtitle,
                color = TvColors.textSecond,
                fontSize = 16.sp,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
    }
}

@Composable
fun CardsRow(
    viewModel: BaseCardsViewModel,
    modifier: Modifier = Modifier,
    showTitle: Boolean = true,
    autoFocus: Boolean = false,
    contentStartPadding: Dp = 48.dp,
    onCardFocused: (CardItem?) -> Unit = {},
) {
    val cards by viewModel.cardsData.collectAsStateWithLifecycle()
    val title by viewModel.rowTitle.collectAsStateWithLifecycle()
    CardsRowContent(
        title = title,
        items = cards,
        modifier = modifier,
        showTitle = showTitle,
        autoFocus = autoFocus,
        contentStartPadding = contentStartPadding,
        onCardFocused = onCardFocused,
        onCardClick = { viewModel.onLibriaCardClick(it) },
        onLinkClick = { viewModel.onLinkCardClick() },
        onLinkBind = { viewModel.onLinkCardBind() },
        onLoadingClick = { viewModel.onLoadingCardClick() },
    )
}

@Composable
fun CardsRowContent(
    title: String,
    items: List<CardItem>,
    modifier: Modifier = Modifier,
    showTitle: Boolean = true,
    autoFocus: Boolean = false,
    contentStartPadding: Dp = 48.dp,
    onCardFocused: (CardItem?) -> Unit = {},
    onCardClick: (LibriaCard) -> Unit = {},
    onLinkClick: () -> Unit = {},
    onLinkBind: () -> Unit = {},
    onLoadingClick: () -> Unit = {},
) {
    val firstFocus = remember { FocusRequester() }
    var rowFocused by remember { mutableStateOf(false) }
    var focusedItem by remember { mutableStateOf<CardItem?>(null) }
    Column(
        modifier = modifier
            .fillMaxWidth()
            .onFocusChanged { rowFocused = it.hasFocus },
    ) {
        if (showTitle && title.isNotEmpty()) {
            Text(
                text = title,
                color = TvColors.textDefault,
                fontSize = 22.sp,
                fontWeight = FontWeight.Medium,
                modifier = Modifier.padding(start = 56.dp, end = 56.dp, top = 12.dp, bottom = 8.dp),
            )
        }
        LazyRow(
            modifier = Modifier
                .fillMaxWidth()
                .height(214.dp)
                .focusGroup(),
            contentPadding = PaddingValues(start = contentStartPadding, end = 48.dp, top = 10.dp, bottom = 10.dp),
            horizontalArrangement = Arrangement.spacedBy(16.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            itemsIndexed(items, key = { index, item -> "${item.getId()}_$index" }) { index, item ->
                val requester = if (index == 0) firstFocus else null
                TvCard(
                    item = item,
                    autoFocus = autoFocus && index == 0,
                    focusRequester = requester,
                    onFocused = {
                        focusedItem = item
                        onCardFocused(item)
                    },
                    onClick = {
                        when (item) {
                            is LibriaCard -> onCardClick(item)
                            is LinkCard -> onLinkClick()
                            is LoadingCard -> onLoadingClick()
                        }
                    },
                    onLinkBind = onLinkBind,
                )
            }
        }
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(56.dp),
            contentAlignment = Alignment.CenterStart,
        ) {
            val item = focusedItem
            if (rowFocused && item != null) {
                val (descTitle, descSubtitle) = when (item) {
                    is LibriaCard -> item.title to item.description
                    is LinkCard -> item.title to ""
                    is LoadingCard -> item.title to item.description
                    else -> "" to ""
                }
                CardDescription(title = descTitle, subtitle = descSubtitle)
            }
        }
    }
}

@Composable
fun TvRowsList(
    rows: List<Pair<Long, BaseCardsViewModel>>,
    modifier: Modifier = Modifier,
    showTitles: Boolean = true,
    autoFocus: Boolean = true,
    contentStartPadding: Dp = 48.dp,
    onCardFocused: (CardItem?) -> Unit = {},
    onFirstCardSelected: (CardItem?) -> Unit = onCardFocused,
) {
    val firstRow = rows.firstOrNull()?.second
    if (firstRow != null) {
        val firstCards by firstRow.cardsData.collectAsStateWithLifecycle()
        LaunchedEffect(firstCards) {
            firstCards.firstOrNull { it is LibriaCard }?.let(onFirstCardSelected)
        }
    }
    LazyColumn(
        modifier = modifier.fillMaxSize(),
        contentPadding = PaddingValues(bottom = 64.dp),
    ) {
        itemsIndexed(rows, key = { _, item -> item.first }) { index, item ->
            CardsRow(
                viewModel = item.second,
                showTitle = showTitles,
                autoFocus = autoFocus && index == 0,
                contentStartPadding = contentStartPadding,
                onCardFocused = onCardFocused,
            )
        }
    }
}

@Composable
fun CardsGridContent(
    items: List<CardItem>,
    columns: Int,
    modifier: Modifier = Modifier,
    autoFocus: Boolean = false,
    onCardFocused: (CardItem?) -> Unit = {},
    onCardClick: (LibriaCard) -> Unit = {},
    onLinkClick: () -> Unit = {},
    onLinkBind: () -> Unit = {},
    onLoadingClick: () -> Unit = {},
) {
    val firstFocus = remember { FocusRequester() }
    var focusedItem by remember { mutableStateOf<CardItem?>(null) }
    Box(modifier = modifier.fillMaxSize()) {
        LazyVerticalGrid(
            columns = GridCells.Fixed(columns),
            modifier = Modifier
                .fillMaxSize()
                .focusGroup(),
            contentPadding = PaddingValues(start = 66.dp, end = 66.dp, top = 32.dp, bottom = 120.dp),
            horizontalArrangement = Arrangement.spacedBy(10.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            itemsIndexed(items, key = { index, item -> "${item.getId()}_$index" }) { index, item ->
                Box(
                    modifier = Modifier.fillMaxWidth(),
                    contentAlignment = Alignment.Center,
                ) {
                    TvCard(
                        item = item,
                        autoFocus = autoFocus && index == 0,
                        focusRequester = if (index == 0) firstFocus else null,
                        onFocused = {
                            focusedItem = item
                            onCardFocused(item)
                        },
                        onClick = {
                            when (item) {
                                is LibriaCard -> onCardClick(item)
                                is LinkCard -> onLinkClick()
                                is LoadingCard -> onLoadingClick()
                            }
                        },
                        onLinkBind = onLinkBind,
                    )
                }
            }
        }
        val item = focusedItem
        if (item != null) {
            val (descTitle, descSubtitle) = when (item) {
                is LibriaCard -> item.title to item.description
                is LinkCard -> item.title to ""
                is LoadingCard -> item.title to item.description
                else -> "" to ""
            }
            Box(
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .fillMaxWidth()
                    .height(96.dp)
                    .background(
                        Brush.verticalGradient(
                            listOf(Color.Transparent, TvColors.windowBackground.copy(alpha = 0.9f))
                        )
                    ),
                contentAlignment = Alignment.BottomCenter,
            ) {
                CardDescription(title = descTitle, subtitle = descSubtitle)
            }
        }
    }
}

@Composable
fun TvTopBar(
    title: String,
    modifier: Modifier = Modifier,
    onBackClick: (() -> Unit)? = null,
    actions: @Composable RowScope.() -> Unit = {},
) {
    Row(
        modifier = modifier
            .fillMaxWidth()
            .height(96.dp)
            .padding(horizontal = 48.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        if (onBackClick != null) {
            TvIconButton(
                icon = TvIcons.ArrowBack,
                contentDescription = "Назад",
                onClick = onBackClick,
            )
            Spacer(Modifier.width(16.dp))
        }
        Text(
            text = title,
            color = TvColors.textDefault,
            fontSize = 34.sp,
            fontWeight = FontWeight.Normal,
            modifier = Modifier.weight(1f),
        )
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp),
            content = actions,
        )
    }
}

@Composable
fun LoadingOverlay(
    visible: Boolean,
    modifier: Modifier = Modifier,
) {
    if (visible) {
        Box(
            modifier = modifier.fillMaxSize(),
            contentAlignment = Alignment.Center,
        ) {
            CircularProgressIndicator(
                color = TvColors.textDefault,
                strokeWidth = 4.dp,
                modifier = Modifier.size(64.dp),
            )
        }
    }
}

@Composable
fun EmptyMessage(
    text: String,
    modifier: Modifier = Modifier,
) {
    Box(
        modifier = modifier.fillMaxSize(),
        contentAlignment = Alignment.Center,
    ) {
        Text(
            text = text,
            color = TvColors.textSecond,
            fontSize = 24.sp,
            textAlign = TextAlign.Center,
        )
    }
}

@Composable
fun GuidedScaffold(
    title: String,
    description: String,
    modifier: Modifier = Modifier,
    translucent: Boolean = false,
    content: @Composable ColumnScope.() -> Unit,
) {
    if (translucent) {
        // Вариант для плеера/фильтров/доп. действий (Leanback AppTheme.Player.LeanbackWizard):
        // затемнение текущего экрана + правая панель со списком действий без заголовка.
        Box(
            modifier = modifier
                .fillMaxSize()
                .background(Color(0x33000000)),
        ) {
            Column(
                modifier = Modifier
                    .align(Alignment.CenterEnd)
                    .fillMaxHeight()
                    .fillMaxWidth(0.375f)
                    .background(TvColors.cardBackground)
                    .padding(horizontal = 16.dp, vertical = 48.dp),
                verticalArrangement = Arrangement.Center,
                content = content,
            )
        }
        return
    }
    Row(
        modifier = modifier
            .fillMaxSize()
            .background(TvColors.cardBackground)
            .padding(start = 56.dp, end = 24.dp, top = 56.dp, bottom = 56.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(
            modifier = Modifier
                .weight(1f)
                .padding(end = 32.dp),
        ) {
            Text(
                text = title,
                color = TvColors.textDefault,
                fontSize = 34.sp,
                fontWeight = FontWeight.Normal,
            )
            if (description.isNotEmpty()) {
                Spacer(Modifier.height(8.dp))
                Text(
                    text = description,
                    color = TvColors.textSecond,
                    fontSize = 16.sp,
                    lineHeight = 22.sp,
                )
            }
        }
        Column(
            modifier = Modifier
                .width(316.dp)
                .fillMaxHeight()
                .padding(vertical = 48.dp),
            verticalArrangement = Arrangement.Center,
            content = content,
        )
    }
}

@Composable
fun GuidedActionRow(
    title: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    description: String? = null,
    enabled: Boolean = true,
    selected: Boolean = false,
    showCheck: Boolean = false,
    checked: Boolean = false,
    iconRes: Int? = null,
    focusRequester: FocusRequester? = null,
    autoFocus: Boolean = false,
) {
    var focused by remember { mutableStateOf(false) }
    val shape = RoundedCornerShape(2.dp)
    Row(
        modifier = modifier
            .fillMaxWidth()
            .padding(vertical = 2.dp)
            .clip(shape)
            .background(
                when {
                    focused -> TvColors.cardBackgroundFocused
                    selected -> TvColors.cardBackground.copy(alpha = 0.6f)
                    else -> Color.Transparent
                }
            )
            .onFocusChanged { focused = it.isFocused }
            .then(if (focusRequester != null) Modifier.focusRequester(focusRequester) else Modifier)
            .clickable(enabled = enabled, onClick = onClick)
            .padding(horizontal = 12.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        if (iconRes != null) {
            Icon(
                painter = painterResource(iconRes),
                contentDescription = null,
                tint = if (enabled) TvColors.textDefault else TvColors.textSecond,
                modifier = Modifier
                    .padding(end = 16.dp)
                    .size(28.dp),
            )
        }
        if (showCheck) {
            Box(
                modifier = Modifier
                    .padding(end = 16.dp)
                    .size(22.dp)
                    .border(2.dp, if (checked) TvColors.accent else TvColors.baseIcon, RoundedCornerShape(3.dp))
                    .background(if (checked) TvColors.accent else Color.Transparent, RoundedCornerShape(3.dp)),
                contentAlignment = Alignment.Center,
            ) {
                if (checked) {
                    Icon(
                        imageVector = TvIcons.Check,
                        contentDescription = null,
                        tint = TvColors.contrastIcon,
                        modifier = Modifier.size(16.dp),
                    )
                }
            }
        }
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = title,
                color = when {
                    !enabled -> TvColors.textSecond
                    selected -> TvColors.contrastIcon
                    else -> TvColors.textDefault
                },
                fontSize = 18.sp,
                fontWeight = if (selected || focused) FontWeight.Medium else FontWeight.Normal,
            )
            if (!description.isNullOrEmpty()) {
                Text(
                    text = description,
                    color = TvColors.textSecond,
                    fontSize = 14.sp,
                )
            }
        }
        if (selected && !showCheck) {
            Icon(
                imageVector = TvIcons.Check,
                contentDescription = "Выбрано",
                tint = TvColors.accent,
                modifier = Modifier
                    .padding(start = 16.dp)
                    .size(22.dp),
            )
        }
    }
    if (autoFocus && focusRequester != null) {
        RequestFocusOnResume(focusRequester)
    }
}

@Composable
fun GuidedButtonsRow(
    modifier: Modifier = Modifier,
    content: @Composable RowScope.() -> Unit,
) {
    Row(
        modifier = modifier
            .fillMaxWidth()
            .padding(top = 16.dp),
        horizontalArrangement = Arrangement.spacedBy(12.dp),
        verticalAlignment = Alignment.CenterVertically,
        content = content,
    )
}

@Composable
fun TvTextField(
    label: String,
    value: String,
    onValueChange: (String) -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    isPassword: Boolean = false,
    keyboardType: KeyboardType = KeyboardType.Text,
    focusRequester: FocusRequester? = null,
    autoFocus: Boolean = false,
) {
    val keyboard = LocalSoftwareKeyboardController.current
    val focusManager = LocalFocusManager.current
    OutlinedTextField(
        value = value,
        onValueChange = onValueChange,
        modifier = modifier
            .fillMaxWidth()
            .onPreviewKeyEvent { event ->
                if (event.type != KeyEventType.KeyDown) return@onPreviewKeyEvent false
                when (event.key) {
                    Key.DirectionDown -> {
                        focusManager.moveFocus(FocusDirection.Down)
                        true
                    }

                    Key.DirectionUp -> {
                        focusManager.moveFocus(FocusDirection.Up)
                        true
                    }

                    else -> false
                }
            }
            .onFocusChanged {
                if (it.isFocused) keyboard?.show()
            }
            .then(if (focusRequester != null) Modifier.focusRequester(focusRequester) else Modifier),
        enabled = enabled,
        label = { Text(label, fontSize = 14.sp) },
        singleLine = true,
        textStyle = androidx.compose.ui.text.TextStyle(fontSize = 18.sp, color = TvColors.textDefault),
        visualTransformation = if (isPassword) PasswordVisualTransformation() else VisualTransformation.None,
        keyboardOptions = KeyboardOptions(keyboardType = keyboardType),
        keyboardActions = KeyboardActions(onDone = { keyboard?.hide() }),
        shape = RoundedCornerShape(6.dp),
        colors = OutlinedTextFieldDefaults.colors(
            focusedTextColor = TvColors.textDefault,
            unfocusedTextColor = TvColors.textDefault,
            disabledTextColor = TvColors.textSecond,
            focusedContainerColor = Color.Transparent,
            unfocusedContainerColor = Color.Transparent,
            disabledContainerColor = Color.Transparent,
            cursorColor = TvColors.accent,
            focusedBorderColor = TvColors.accent,
            unfocusedBorderColor = TvColors.divider,
            disabledBorderColor = TvColors.divider.copy(alpha = 0.5f),
            focusedLabelColor = TvColors.accent,
            unfocusedLabelColor = TvColors.textSecond,
            disabledLabelColor = TvColors.textSecond.copy(alpha = 0.5f),
        ),
    )
    if (autoFocus && focusRequester != null) {
        RequestFocusOnResume(focusRequester)
    }
}

@Composable
fun TvProgressBar(
    progress: Float?,
    modifier: Modifier = Modifier,
) {
    if (progress == null) {
        LinearProgressIndicator(
            modifier = modifier,
            color = TvColors.accent,
            trackColor = TvColors.divider,
        )
    } else {
        LinearProgressIndicator(
            progress = { progress },
            modifier = modifier,
            color = TvColors.accent,
            trackColor = TvColors.divider,
        )
    }
}

@Composable
fun TvScreenRoot(
    modifier: Modifier = Modifier,
    content: @Composable () -> Unit,
) {
    Box(
        modifier = modifier
            .fillMaxSize()
            .background(TvColors.windowBackground),
    ) {
        content()
    }
}

@Composable
fun TvLogo(
    modifier: Modifier = Modifier,
    tint: Color = TvColors.accent,
    size: Dp = 48.dp,
) {
    Icon(
        painter = painterResource(R.drawable.alib_splash_fg),
        contentDescription = "AniLiberty",
        tint = tint,
        modifier = modifier.size(size),
    )
}

