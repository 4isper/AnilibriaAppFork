package ru.radiationx.anilibria.ui.compose

import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import ru.radiationx.anilibria.R
import ru.radiationx.anilibria.model.YoutubeItemState

@OptIn(ExperimentalFoundationApi::class)
@Composable
fun YoutubeCard(
    item: YoutubeItemState,
    onClick: () -> Unit,
    onLongClick: () -> Unit,
) {
    val colors = LocalAppComposeColors.current
    val image = rememberUrlImage(item.image)
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .background(colors.surface)
            .combinedClickable(onClick = onClick, onLongClick = onLongClick)
            .padding(horizontal = 16.dp, vertical = 12.dp),
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .aspectRatio(435f / 245f)
                .clip(RoundedCornerShape(6.dp))
                .background(colors.imageBackground)
        ) {
            if (image != null) {
                Image(
                    bitmap = image,
                    contentDescription = null,
                    contentScale = ContentScale.Crop,
                    modifier = Modifier.fillMaxSize(),
                )
            }
            Box(
                modifier = Modifier
                    .align(Alignment.BottomEnd)
                    .padding(8.dp)
                    .background(Color(0x99000000), RoundedCornerShape(3.dp))
                    .padding(horizontal = 6.dp, vertical = 3.dp)
            ) {
                Text(
                    text = "YouTube",
                    color = Color.White,
                    fontSize = 13.sp,
                )
            }
        }
        Text(
            text = item.title,
            color = colors.textPrimary,
            fontSize = 16.sp,
            modifier = Modifier.padding(start = 2.dp, top = 12.dp),
        )
        Row(
            modifier = Modifier.padding(start = 2.dp, top = 4.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            MetaIcon(iconRes = R.drawable.ic_comment)
            Spacer(Modifier.width(4.dp))
            Text(
                text = item.comments,
                color = colors.textSecondary,
                fontSize = 14.sp,
            )
            Spacer(Modifier.width(12.dp))
            MetaIcon(iconRes = R.drawable.ic_eye)
            Spacer(Modifier.width(4.dp))
            Text(
                text = item.views,
                color = colors.textSecondary,
                fontSize = 14.sp,
            )
        }
    }
}

@Composable
private fun MetaIcon(iconRes: Int) {
    val colors = LocalAppComposeColors.current
    val bitmap = rememberDrawableBitmap(iconRes, sizeDp = 16)
    if (bitmap != null) {
        Image(
            bitmap = bitmap,
            contentDescription = null,
            colorFilter = ColorFilter.tint(colors.textSecondary),
            modifier = Modifier.size(16.dp),
        )
    } else {
        Spacer(Modifier.size(16.dp))
    }
}
