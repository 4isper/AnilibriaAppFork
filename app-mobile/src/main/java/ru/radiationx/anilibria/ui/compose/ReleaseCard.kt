package ru.radiationx.anilibria.ui.compose

import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shadow
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.fromHtml
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import ru.radiationx.anilibria.R
import ru.radiationx.anilibria.model.ReleaseItemState
import ru.radiationx.data.entity.domain.types.ReleaseId

private val PosterWidth = 96.dp
private val PosterHeight = 139.8.dp // 96dp * 1.456, как AspectRatioImageView в item_feed_release

/**
 * Карточка релиза для лент (Feed/Favorites/History): постер 96x140 с бейджем
 * «Обновлено», заголовок 16sp bold, HTML-описание 14sp (до 4 строк).
 */
@OptIn(ExperimentalFoundationApi::class)
@Composable
fun ReleaseCard(
    release: ReleaseItemState,
    onClick: () -> Unit,
    onLongClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val colors = LocalAppComposeColors.current
    val mediumFont = FontFamily(Font(R.font.medium))
    Row(
        modifier = modifier
            .fillMaxWidth()
            .background(colors.surface)
            .combinedClickable(onClick = onClick, onLongClick = onLongClick)
            .padding(horizontal = 16.dp, vertical = 12.dp),
    ) {
        Box(
            modifier = Modifier
                .width(PosterWidth)
                .height(PosterHeight)
                .clip(RoundedCornerShape(4.dp))
                .background(colors.imageBackground)
        ) {
            val image = rememberUrlImage(release.posterUrl)
            if (image != null) {
                Image(
                    bitmap = image,
                    contentDescription = null,
                    contentScale = ContentScale.Crop,
                    modifier = Modifier.fillMaxSize(),
                )
            }
            if (release.isNew) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .align(Alignment.TopCenter)
                        .background(
                            Brush.verticalGradient(
                                listOf(Color(0x99000000), Color.Transparent)
                            )
                        )
                        .padding(start = 8.dp, top = 4.dp, end = 8.dp, bottom = 8.dp)
                ) {
                    Text(
                        text = "Обновлено",
                        style = TextStyle(
                            color = Color.White,
                            fontSize = 12.sp,
                            fontFamily = mediumFont,
                            textAlign = TextAlign.Center,
                            shadow = Shadow(
                                color = Color.Black,
                                offset = Offset(0f, 2f),
                                blurRadius = 4f,
                            ),
                        ),
                        modifier = Modifier.fillMaxWidth(),
                    )
                }
            }
        }
        Spacer(Modifier.width(16.dp))
        Column(
            modifier = Modifier
                .weight(1f)
                .height(PosterHeight)
                .padding(bottom = 8.dp)
        ) {
            Text(
                text = release.title,
                color = colors.textPrimary,
                fontSize = 16.sp,
                fontWeight = FontWeight.Bold,
                modifier = Modifier.padding(top = 2.dp),
            )
            Spacer(Modifier.height(4.dp))
            Text(
                text = AnnotatedString.fromHtml(release.description),
                color = colors.textSecondary,
                fontSize = 14.sp,
                maxLines = 4,
                overflow = TextOverflow.Ellipsis,
            )
        }
    }
}

@Preview(showBackground = true, widthDp = 390)
@Composable
private fun ReleaseCardPreview() {
    AppComposeTheme {
        ReleaseCard(
            release = ReleaseItemState(
                id = ReleaseId(1),
                title = "Небеса у берегов Красной реки",
                description = "Жизнь Юри переворачивается, когда магия утягивает её из современной Японии в Хеттскую империю бронзового века.",
                posterUrl = "",
                isNew = true,
            ),
            onClick = {},
            onLongClick = {},
        )
    }
}
