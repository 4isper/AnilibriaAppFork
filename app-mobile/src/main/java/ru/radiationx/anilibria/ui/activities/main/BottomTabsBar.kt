package ru.radiationx.anilibria.ui.activities.main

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
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import ru.radiationx.anilibria.navigation.MainTab
import ru.radiationx.anilibria.navigation.TabRoute
import ru.radiationx.anilibria.ui.compose.LocalAppComposeColors
import ru.radiationx.anilibria.ui.compose.rememberDrawableBitmap
import ru.radiationx.anilibria.ui.navigation.resolveAttrColor

/**
 * Нижняя панель вкладок на Compose.
 */
@OptIn(ExperimentalFoundationApi::class)
@Composable
fun BottomTabsBar(
    tabs: List<MainTab>,
    selectedRoute: TabRoute,
    onTabClick: (MainTab) -> Unit,
    onTabLongClick: (MainTab) -> Unit,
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
            val selected = tab.route == selectedRoute
            val icon = rememberDrawableBitmap(tab.iconRes, sizeDp = 24)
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
