package ru.radiationx.anilibria.ui.navigation

import android.app.Activity
import android.content.Context
import android.content.ContextWrapper
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.repeatOnLifecycle
import kotlinx.coroutines.flow.Flow
import org.koin.core.context.GlobalContext
import ru.radiationx.anilibria.navigation.TabRoute

fun Context.findActivity(): Activity? {
    var context: Context = this
    while (context is ContextWrapper) {
        if (context is Activity) return context
        context = context.baseContext
    }
    return null
}

@Composable
inline fun <reified T : Any> koinGet(): T = remember {
    GlobalContext.get().get<T>()
}

/**
 * Повторный тап по активной вкладке: срабатывает только у экрана,
 * который сейчас RESUMED (верхний экран стека вкладки).
 */
@Composable
fun OnTabReselectEffect(
    reselectEvents: Flow<TabRoute>,
    onReselect: () -> Unit,
) {
    val lifecycleOwner = LocalLifecycleOwner.current
    val currentOnReselect by rememberUpdatedState(onReselect)
    LaunchedEffect(reselectEvents, lifecycleOwner) {
        lifecycleOwner.repeatOnLifecycle(Lifecycle.State.RESUMED) {
            reselectEvents.collect {
                currentOnReselect()
            }
        }
    }
}

fun Context.resolveAttrColor(attr: Int, fallback: androidx.compose.ui.graphics.Color): androidx.compose.ui.graphics.Color {
    val value = android.util.TypedValue()
    val resolved = theme.resolveAttribute(attr, value, true)
    val isColor = value.type in android.util.TypedValue.TYPE_FIRST_COLOR_INT..android.util.TypedValue.TYPE_LAST_COLOR_INT
    return if (resolved && isColor) androidx.compose.ui.graphics.Color(value.data) else fallback
}
