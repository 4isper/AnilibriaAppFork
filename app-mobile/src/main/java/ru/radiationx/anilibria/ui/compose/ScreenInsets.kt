package ru.radiationx.anilibria.ui.compose

import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.platform.LocalDensity
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import org.koin.core.context.GlobalContext
import ru.radiationx.anilibria.utils.dimensions.DimensionsProvider

/**
 * Отступы экрана под системные панели и вырез.
 * [DimensionsProvider] хранит значения в пикселях, здесь они переводятся в dp
 * через текущую плотность — ровно как делает View-обёртка updatePadding.
 */
@Composable
fun rememberScreenInsetsPadding(): PaddingValues {
    val provider = remember { GlobalContext.get().get<DimensionsProvider>() }
    val dimensions by provider
        .observe()
        .collectAsStateWithLifecycle(initialValue = provider.get())
    val density = LocalDensity.current
    return remember(dimensions, density) {
        PaddingValues(
            start = with(density) { dimensions.left.toDp() },
            top = with(density) { dimensions.top.toDp() },
            end = with(density) { dimensions.right.toDp() },
        )
    }
}
