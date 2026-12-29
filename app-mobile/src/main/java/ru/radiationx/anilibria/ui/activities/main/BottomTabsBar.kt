package ru.radiationx.anilibria.ui.activities.main

import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.Image
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Text
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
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
    tabBadges: Map<TabRoute, Int> = emptyMap(),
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
            val badgeCount = tabBadges[tab.route] ?: 0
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
                Box(contentAlignment = Alignment.Center) {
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
                    if (badgeCount > 0) {
                        Box(
                            modifier = Modifier
                                .align(Alignment.TopEnd)
                                .offset(x = 8.dp, y = (-4).dp)
                                .defaultMinSize(minWidth = 14.dp, minHeight = 14.dp)
                                .background(colors.accent, CircleShape)
                                .semantics { contentDescription = "Активные загрузки: $badgeCount" }
                                .padding(horizontal = 3.dp),
                            contentAlignment = Alignment.Center,
                        ) {
                            Text(
                                text = if (badgeCount > 9) "9+" else badgeCount.toString(),
                                color = colors.onAccent,
                                fontSize = 9.sp,
                                fontWeight = FontWeight.Bold,
                                lineHeight = 10.sp,
                            )
                        }
                    }
                }
            }
        }
    }
}
