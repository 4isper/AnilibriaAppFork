package ru.radiationx.anilibria.common.fragment

import androidx.compose.runtime.mutableStateListOf
import ru.radiationx.anilibria.navigation.GuidedStackEntry
import ru.radiationx.anilibria.screen.GuidedScreen

/**
 * Стек мастер-шагов (авторизация, фильтры поиска, настройки плеера).
 * Рендерится Compose-оверлеем поверх основного экрана.
 */
class GuidedRouter {

    private var nextId = 1L

    val stack = mutableStateListOf<GuidedStackEntry>()

    val current: GuidedScreen?
        get() = stack.lastOrNull()?.screen

    fun open(screen: GuidedScreen) {
        stack.add(GuidedStackEntry(nextId++, screen))
    }

    fun navigateTo(screen: GuidedScreen) = open(screen)

    fun replace(screen: GuidedScreen) {
        val last = stack.lastOrNull()
        if (last == null) {
            open(screen)
        } else {
            stack[stack.lastIndex] = last.copy(screen = screen)
        }
    }

    fun close() {
        if (stack.isNotEmpty()) {
            stack.removeAt(stack.lastIndex)
        }
    }

    fun exit() = close()

    fun finishGuidedChain() {
        stack.clear()
    }

    fun restore(entries: List<GuidedStackEntry>) {
        stack.clear()
        stack.addAll(entries)
        nextId = (entries.maxOfOrNull { it.id } ?: 0L) + 1L
    }
}
