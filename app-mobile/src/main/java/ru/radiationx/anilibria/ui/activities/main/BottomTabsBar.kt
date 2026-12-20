package ru.radiationx.anilibria.ui.activities.main

import android.content.Context
import android.util.TypedValue
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.Image
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import ru.radiationx.anilibria.ui.compose.LocalAppComposeColors
import ru.radiationx.anilibria.ui.compose.rememberDrawableBitmap

/**
 * Нижняя панель вкладок на Compose (замена RecyclerView + BottomTabsAdapter).
 */
@OptIn(ExperimentalFoundationApi::class)
@Composable
fun BottomTabsBar(
    tabs: List<MainActivity.Tab>,
    selectedKey: String?,
    onTabClick: (MainActivity.Tab) -> Unit,
    onTabLongClick: (MainActivity.Tab) -> Unit,
) {
    val context = LocalContext.current
    val colors = LocalAppComposeColors.current
    val selectedColor = remember(context, colors.isDark) {
        context.resolveAttrColor(
            com.google.android.material.R.attr.colorSecondaryVariant,
            colors.accent,
        )
    }
    val unselectedColor = remember(context, colors.isDark) {
        context.resolveAttrColor(
            com.google.android.material.R.attr.colorOnBackground,
            colors.textPrimary,
        )
    }
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .height(48.dp)
    ) {
        tabs.forEach { tab ->
            val selected = tab.screen.screenKey == selectedKey
            val icon = rememberDrawableBitmap(tab.icon, sizeDp = 24)
            Box(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxHeight()
                    .combinedClickable(
                        onClick = { onTabClick(tab) },
                        onLongClick = { onTabLongClick(tab) },
                    ),
                contentAlignment = Alignment.Center,
            ) {
                if (icon != null) {
                    Image(
                        bitmap = icon,
                        contentDescription = null,
                        colorFilter = ColorFilter.tint(
                            if (selected) selectedColor else unselectedColor
                        ),
                        modifier = Modifier.size(24.dp),
                    )
                }
            }
        }
    }
}

private fun Context.resolveAttrColor(attr: Int, fallback: Color): Color {
    val value = TypedValue()
    val resolved = theme.resolveAttribute(attr, value, true)
    val isColor = value.type in TypedValue.TYPE_FIRST_COLOR_INT..TypedValue.TYPE_LAST_COLOR_INT
    return if (resolved && isColor) Color(value.data) else fallback
}
