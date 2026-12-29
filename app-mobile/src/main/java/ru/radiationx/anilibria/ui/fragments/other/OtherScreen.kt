package ru.radiationx.anilibria.ui.fragments.other

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.IconButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.produceState
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import ru.radiationx.anilibria.R
import ru.radiationx.anilibria.ui.compose.AppComposeTheme
import ru.radiationx.anilibria.ui.compose.LocalAppComposeColors
import ru.radiationx.anilibria.ui.compose.rememberDrawableBitmap
import ru.radiationx.shared_app.imageloader.loadImageBitmap

@Composable
fun OtherScreen(
    state: ProfileScreenState,
    onProfileClick: () -> Unit,
    onLogoutClick: () -> Unit,
    onMenuClick: (OtherMenuItemState) -> Unit,
    modifier: Modifier = Modifier,
) {
    val colors = LocalAppComposeColors.current
    LazyColumn(
        modifier = modifier
            .fillMaxSize()
            .background(colors.background)
    ) {
        item(key = "profile") {
            ProfileRow(
                profile = state.profile,
                onProfileClick = onProfileClick,
                onLogoutClick = onLogoutClick,
            )
        }
        state.profileMenuGroups.forEach { item ->
            item(key = "profile_menu_${item.id}") {
                MenuRow(item = item, onMenuClick = onMenuClick)
            }
        }
        item(key = "profile_shadow") {
            OtherShadow(double = state.menuGroups.isNotEmpty())
        }
        state.menuGroups.forEachIndexed { groupIndex, group ->
            group.forEach { item ->
                item(key = "menu_${groupIndex}_${item.id}") {
                    MenuRow(item = item, onMenuClick = onMenuClick)
                }
            }
            item(key = "shadow_$groupIndex") {
                OtherShadow(double = groupIndex != state.menuGroups.lastIndex)
            }
        }
    }
}

@Composable
private fun ProfileRow(
    profile: ProfileItemState,
    onProfileClick: () -> Unit,
    onLogoutClick: () -> Unit,
) {
    val colors = LocalAppComposeColors.current
    val mediumFont = FontFamily(Font(R.font.medium))
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .background(colors.surface)
            .clickable(onClick = onProfileClick)
            .padding(start = 16.dp, top = 12.dp, end = 12.dp, bottom = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        ProfileAvatar(url = profile.avatar)
        Spacer(Modifier.width(16.dp))
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = profile.title,
                color = colors.textPrimary,
                fontSize = 16.sp,
                fontFamily = mediumFont,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            if (!profile.subtitle.isNullOrEmpty()) {
                Text(
                    text = profile.subtitle,
                    color = colors.textSecondary,
                    fontSize = 14.sp,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }
        if (profile.hasAuth) {
            IconButton(
                onClick = onLogoutClick,
                modifier = Modifier
                    .size(48.dp)
                    .semantics { contentDescription = "Выйти" },
            ) {
                val icon = rememberDrawableBitmap(R.drawable.ic_logout, sizeDp = 24)
                if (icon != null) {
                    Image(
                        bitmap = icon,
                        contentDescription = null,
                        modifier = Modifier.size(24.dp),
                    )
                }
            }
        }
    }
}

@Composable
private fun ProfileAvatar(url: String) {
    val context = LocalContext.current
    val colors = LocalAppComposeColors.current
    val bitmap by produceState<ImageBitmap?>(initialValue = null, key1 = url) {
        value = if (url.isNotEmpty()) {
            context.loadImageBitmap(url)?.asImageBitmap()
        } else {
            null
        }
    }
    Box(
        modifier = Modifier
            .size(48.dp)
            .clip(CircleShape)
            .background(colors.divider),
        contentAlignment = Alignment.Center,
    ) {
        val image = bitmap
        if (image != null) {
            Image(
                bitmap = image,
                contentDescription = null,
                contentScale = ContentScale.Crop,
                modifier = Modifier
                    .fillMaxSize()
                    .clip(CircleShape),
            )
        } else {
            val placeholder = rememberDrawableBitmap(R.drawable.ic_person, sizeDp = 24)
            if (placeholder != null) {
                Image(
                    bitmap = placeholder,
                    contentDescription = null,
                    modifier = Modifier.size(24.dp),
                )
            }
        }
    }
}

@Composable
private fun MenuRow(
    item: OtherMenuItemState,
    onMenuClick: (OtherMenuItemState) -> Unit,
) {
    val colors = LocalAppComposeColors.current
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .background(colors.surface)
            .clickable { onMenuClick(item) }
            .padding(horizontal = 16.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        val icon = rememberDrawableBitmap(item.iconRes, sizeDp = 24)
        if (icon != null) {
            Image(
                bitmap = icon,
                contentDescription = null,
                modifier = Modifier.size(24.dp),
            )
        } else {
            Spacer(Modifier.size(24.dp))
        }
        Spacer(Modifier.width(24.dp))
        Text(
            text = item.title,
            color = colors.textPrimary,
            fontSize = 14.sp,
            fontWeight = FontWeight.Bold,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.weight(1f),
        )
    }
}

@Composable
private fun OtherShadow(double: Boolean) {
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .height(8.dp)
    ) {
        val lineColor = Color(0x11000000)
        if (double) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(1.dp)
                    .align(Alignment.TopCenter)
                    .background(lineColor)
            )
        }
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(1.dp)
                .align(Alignment.BottomCenter)
                .background(lineColor)
        )
    }
}

@Preview(showBackground = true, widthDp = 390, heightDp = 780)
@Composable
private fun OtherScreenPreview() {
    AppComposeTheme {
        OtherScreen(
            state = ProfileScreenState(
                profile = ProfileItemState(false, "Гость", "Авторизоваться", ""),
                menuGroups = listOf(
                    listOf(
                        OtherMenuItemState(0, "История", R.drawable.ic_history),
                        OtherMenuItemState(1, "Команда проекта", R.drawable.ic_account_multiple),
                        OtherMenuItemState(2, "Поддержать", R.drawable.ic_gift),
                    ),
                    listOf(OtherMenuItemState(3, "Настройки", R.drawable.ic_settings)),
                ),
            ),
            onProfileClick = {},
            onLogoutClick = {},
            onMenuClick = {},
        )
    }
}
