package ru.radiationx.anilibria.ui.compose

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.nestedscroll.NestedScrollConnection
import androidx.compose.ui.input.nestedscroll.NestedScrollSource
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.zIndex

/**
 * Состояние сворачиваемой шапки (аналог AppBarLayout с scroll|enterAlways):
 * при скролле вниз шапка уезжает вверх, при скролле вверх — сразу возвращается.
 */
@Stable
class CollapsingHeaderState {
    internal var offsetPx by mutableFloatStateOf(0f)
        private set
    internal var heightPx by mutableFloatStateOf(0f)
        private set

    val height: Dp
        @Composable get() = with(LocalDensity.current) { heightPx.toDp() }

    val isCollapsed: Boolean
        get() = heightPx > 0f && offsetPx <= -heightPx + 0.5f

    fun expand() {
        offsetPx = 0f
    }

    internal fun updateHeight(height: Int) {
        heightPx = height.toFloat()
        offsetPx = offsetPx.coerceIn(-heightPx, 0f)
    }

    internal fun dispatchScroll(delta: Float): Float {
        if (heightPx <= 0f) return 0f
        val newOffset = (offsetPx + delta).coerceIn(-heightPx, 0f)
        val consumed = newOffset - offsetPx
        offsetPx = newOffset
        return consumed
    }
}

@Composable
fun rememberCollapsingHeaderState(): CollapsingHeaderState =
    remember { CollapsingHeaderState() }

/**
 * Layout с шапкой поверх контента: контент получает top padding высотой шапки,
 * поэтому при сворачивании прокручивается под неё на всю высоту экрана.
 */
@Composable
fun CollapsingHeaderScaffold(
    state: CollapsingHeaderState,
    modifier: Modifier = Modifier,
    enabled: () -> Boolean = { true },
    header: @Composable () -> Unit,
    content: @Composable BoxScope.(PaddingValues) -> Unit,
) {
    val colors = LocalAppComposeColors.current
    val enabledState = rememberUpdatedState(enabled)
    val connection = remember(state) {
        object : NestedScrollConnection {
            override fun onPreScroll(available: Offset, source: NestedScrollSource): Offset {
                if (!enabledState.value()) return Offset.Zero
                val consumed = state.dispatchScroll(available.y)
                return if (consumed == 0f) Offset.Zero else Offset(0f, consumed)
            }
        }
    }
    val topPadding = PaddingValues(top = state.height)
    Box(
        modifier = modifier
            .fillMaxSize()
            .clipToBounds()
    ) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .nestedScroll(connection)
        ) {
            content(topPadding)
        }
        Box(
            modifier = Modifier
                .align(Alignment.TopStart)
                .fillMaxWidth()
                .onSizeChanged { state.updateHeight(it.height) }
                .graphicsLayer { translationY = state.offsetPx }
                .background(colors.surface)
                .zIndex(1f)
        ) {
            header()
        }
    }
}
