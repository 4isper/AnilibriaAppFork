package ru.radiationx.anilibria.ui.tv.screens

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.gestures.LocalBringIntoViewSpec
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.focusGroup
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRestorer
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.graphics.ColorUtils
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import kotlinx.coroutines.delay
import org.koin.androidx.compose.koinViewModel
import org.koin.core.parameter.parametersOf
import ru.radiationx.anilibria.R
import ru.radiationx.anilibria.common.DetailsState
import ru.radiationx.anilibria.common.LibriaDetails
import ru.radiationx.anilibria.screen.details.DetailExtra
import ru.radiationx.anilibria.screen.details.DetailHeaderViewModel
import ru.radiationx.anilibria.screen.details.DetailRecommendsViewModel
import ru.radiationx.anilibria.screen.details.DetailRelatedViewModel
import ru.radiationx.anilibria.screen.details.DetailsViewModel
import ru.radiationx.anilibria.ui.tv.CardsRow
import ru.radiationx.anilibria.ui.tv.LocalGuidedRouter
import ru.radiationx.anilibria.ui.tv.LocalTvBackground
import ru.radiationx.anilibria.ui.tv.ObserveLifecycle
import ru.radiationx.anilibria.ui.tv.TvButton
import ru.radiationx.anilibria.ui.tv.TvColors
import ru.radiationx.anilibria.ui.tv.TvIcons
import ru.radiationx.anilibria.ui.tv.TvMinimalBringIntoViewSpec
import ru.radiationx.anilibria.ui.tv.TvIconButton
import ru.radiationx.anilibria.ui.tv.rememberUrlImage
import ru.radiationx.data.entity.domain.types.ReleaseId

@Composable
fun DetailsScreenContent(releaseId: ReleaseId) {
    val extra = remember(releaseId) { DetailExtra(releaseId) }
    val detailsViewModel: DetailsViewModel = koinViewModel { parametersOf(extra) }
    val headerViewModel: DetailHeaderViewModel = koinViewModel { parametersOf(extra) }
    val relatedViewModel: DetailRelatedViewModel = koinViewModel { parametersOf(extra) }
    val recommendsViewModel: DetailRecommendsViewModel = koinViewModel { parametersOf(extra) }
    ObserveLifecycle(detailsViewModel, headerViewModel, relatedViewModel, recommendsViewModel)

    val background = LocalTvBackground.current
    val rowIds by detailsViewModel.rowListData.collectAsStateWithLifecycle()
    val details by headerViewModel.releaseData.collectAsStateWithLifecycle()
    val state by headerViewModel.progressState.collectAsStateWithLifecycle()

    BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
        val headerHeight = maxHeight - 1.dp
        val scrollState = rememberScrollState()
        CompositionLocalProvider(
            LocalBringIntoViewSpec provides TvMinimalBringIntoViewSpec,
        ) {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .verticalScroll(scrollState)
                    .padding(bottom = 64.dp),
            ) {
                rowIds.forEach { rowId ->
                    when (rowId) {
                        DetailsViewModel.RELEASE_ROW_ID -> DetailHeader(
                            details = details,
                            state = state,
                            scrollState = scrollState,
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(headerHeight),
                            onContinueClick = headerViewModel::onContinueClick,
                            onPlayClick = headerViewModel::onPlayClick,
                            onFavoriteClick = headerViewModel::onFavoriteClick,
                            onOtherClick = headerViewModel::onOtherClick,
                        )

                        DetailsViewModel.RELATED_ROW_ID -> CardsRow(
                            viewModel = relatedViewModel,
                            showTitle = true,
                            autoFocus = false,
                            onCardFocused = { background.applyCard(it) },
                        )

                        DetailsViewModel.RECOMMENDS_ROW_ID -> CardsRow(
                            viewModel = recommendsViewModel,
                            showTitle = true,
                            autoFocus = false,
                            onCardFocused = { background.applyCard(it) },
                        )
                    }
                }
            }
        }
        if (state.loadingProgress) {
            CircularProgressIndicator(
                color = TvColors.textDefault,
                strokeWidth = 4.dp,
                modifier = Modifier
                    .align(Alignment.Center)
                    .size(64.dp),
            )
        }
    }
}

@Composable
private fun DetailHeader(
    details: LibriaDetails?,
    state: DetailsState,
    scrollState: androidx.compose.foundation.ScrollState,
    modifier: Modifier = Modifier,
    onContinueClick: () -> Unit,
    onPlayClick: () -> Unit,
    onFavoriteClick: () -> Unit,
    onOtherClick: () -> Unit,
) {
    val background = LocalTvBackground.current
    val poster = rememberUrlImage(details?.image)
    val continueFocus = remember { FocusRequester() }
    val playFocus = remember { FocusRequester() }
    val hiddenAlpha = if (state.loadingProgress) 0f else 1f

    LaunchedEffect(details?.image) {
        val image = details?.image
        if (!image.isNullOrBlank()) {
            background.applyImage(
                url = image,
                colorSelector = { null },
                colorModifier = ::brightenDetailColor,
            )
        }
    }
    val guidedRouter = LocalGuidedRouter.current
    LaunchedEffect(details?.id, details?.hasViewed, details?.hasEpisodes) {
        val current = details ?: return@LaunchedEffect
        delay(60)
        if (guidedRouter.stack.isEmpty()) {
            if (current.hasViewed) {
                continueFocus.requestFocus()
            } else if (current.hasEpisodes) {
                playFocus.requestFocus()
            }
        }
        delay(120)
        scrollState.scrollTo(0)
    }


    Box(modifier = modifier) {
        Row(
            modifier = Modifier
                .fillMaxSize()
                .padding(start = 56.dp, end = 56.dp, top = 48.dp, bottom = 138.dp),
        ) {
            Column(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxHeight()
                    .padding(end = 40.dp),
            ) {
                if (details != null && hiddenAlpha > 0f) {
                    Text(
                        text = details.titleRu,
                        color = TvColors.textDefault,
                        fontSize = 34.sp,
                        maxLines = 3,
                        overflow = TextOverflow.Ellipsis,
                    )
                    if (details.titleEn.isNotEmpty()) {
                        Spacer(Modifier.height(4.dp))
                        Text(
                            text = details.titleEn,
                            color = TvColors.textDefault,
                            fontSize = 16.sp,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                    Spacer(Modifier.height(6.dp))
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                    ) {
                        Text(
                            text = details.extra,
                            color = TvColors.textDefault,
                            fontSize = 16.sp,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.weight(1f, fill = false),
                        )
                        if (details.hasFullHd) {
                            Icon(
                                painter = painterResource(R.drawable.ic_fullhd),
                                contentDescription = "FullHD",
                                tint = TvColors.textDefault,
                                modifier = Modifier.size(20.dp),
                            )
                        }
                        if (details.favoriteCount != "0") {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Text(
                                    text = details.favoriteCount,
                                    color = TvColors.textDefault,
                                    fontSize = 16.sp,
                                )
                                Spacer(Modifier.width(2.dp))
                                Icon(
                                    imageVector = if (details.isFavorite) TvIcons.Star else TvIcons.StarBorder,
                                    contentDescription = null,
                                    tint = TvColors.textDefault,
                                    modifier = Modifier.size(18.dp),
                                )
                            }
                        }
                    }
                    if (details.announce.isNotEmpty()) {
                        Spacer(Modifier.height(10.dp))
                        Box(
                            modifier = Modifier
                                .clip(RoundedCornerShape(4.dp))
                                .background(Color(0x33FFFFFF))
                                .padding(horizontal = 8.dp, vertical = 4.dp),
                        ) {
                            Text(
                                text = details.announce,
                                color = TvColors.textDefault,
                                fontSize = 14.sp,
                            )
                        }
                    }
                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .fillMaxWidth(),
                        contentAlignment = Alignment.CenterStart,
                    ) {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(top = 16.dp)
                                .clip(RoundedCornerShape(8.dp))
                                .background(Color(0x0FFFFFFF))
                                .padding(horizontal = 16.dp, vertical = 10.dp),
                        ) {
                            Text(
                                text = details.description,
                                color = TvColors.textDefault.copy(alpha = 0.8f),
                                fontSize = 14.sp,
                                lineHeight = 19.sp,
                                maxLines = 4,
                                overflow = TextOverflow.Ellipsis,
                            )
                        }
                    }
                } else {
                    Spacer(Modifier.weight(1f))
                }
            }

            if (details != null) {
                Box(
                    modifier = Modifier
                        .fillMaxHeight()
                        .aspectRatio(260f / 370f)
                        .clip(RoundedCornerShape(8.dp))
                        .background(TvColors.cardBackground),
                    contentAlignment = Alignment.Center,
                ) {
                    if (poster != null) {
                        Image(
                            bitmap = poster,
                            contentDescription = details.titleRu,
                            contentScale = ContentScale.Crop,
                            modifier = Modifier.fillMaxSize(),
                        )
                    }
                }
            }
        }

        if (details != null) {
            Row(
                modifier = Modifier
                    .align(Alignment.BottomStart)
                    .padding(start = 56.dp, bottom = 72.dp)
                    .focusRestorer()
                    .focusGroup(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(16.dp),
            ) {
                if (details.hasViewed) {
                    TvButton(
                        text = "Продолжить",
                        onClick = onContinueClick,
                        focusRequester = continueFocus,
                    )
                }
                if (details.hasEpisodes) {
                    TvButton(
                        text = "Смотреть",
                        onClick = onPlayClick,
                        focusRequester = playFocus,
                    )
                }
                TvButton(
                    text = if (details.isFavorite) "Убрать из избранного" else "Добавить в избранное",
                    onClick = onFavoriteClick,
                )
                if (details.hasEpisodes || details.hasViewed) {
                    TvIconButton(
                        icon = TvIcons.MoreVert,
                        contentDescription = "Другие действия",
                        onClick = onOtherClick,
                    )
                }
            }
        }

        if (state.updateProgress && !state.loadingProgress) {
            CircularProgressIndicator(
                color = TvColors.textDefault,
                strokeWidth = 2.dp,
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .padding(bottom = 72.dp)
                    .size(28.dp),
            )
        }
        Icon(
            imageVector = TvIcons.ArrowDown,
            contentDescription = null,
            tint = TvColors.textDefault.copy(alpha = 0.75f),
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .padding(bottom = 28.dp)
                .size(28.dp),
        )
    }
}

private fun brightenDetailColor(color: Int): Int {
    val hsl = FloatArray(3)
    ColorUtils.colorToHSL(color, hsl)
    hsl[1] = (hsl[1] + 0.05f).coerceAtMost(1.0f)
    hsl[2] = (hsl[2] + 0.05f).coerceAtMost(1.0f)
    return ColorUtils.HSLToColor(hsl)
}
