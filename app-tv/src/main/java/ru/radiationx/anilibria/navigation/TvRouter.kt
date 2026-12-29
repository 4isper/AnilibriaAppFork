package ru.radiationx.anilibria.navigation

import androidx.compose.runtime.mutableStateListOf
import ru.radiationx.anilibria.screen.GuidedScreen
import ru.radiationx.anilibria.screen.TvScreen

data class TvStackEntry(
    val id: Long,
    val screen: TvScreen,
)

data class GuidedStackEntry(
    val id: Long,
    val screen: GuidedScreen,
)

/**
 * Навигация основного стека экранов. Заменяет Cicerone Router:
 * методы названы так же, чтобы ViewModel'и не пришлось переписывать целиком.
 */
class TvRouter {

    private var nextId = 1L

    val stack = mutableStateListOf<TvStackEntry>()

    val current: TvScreen?
        get() = stack.lastOrNull()?.screen

    fun navigateTo(screen: TvScreen) {
        stack.add(TvStackEntry(nextId++, screen))
    }

    fun replaceScreen(screen: TvScreen) {
        val last = stack.lastOrNull()
        if (last == null) {
            navigateTo(screen)
        } else {
            stack[stack.lastIndex] = last.copy(screen = screen)
        }
    }

    fun newRootScreen(screen: TvScreen) {
        stack.clear()
        navigateTo(screen)
    }

    fun exit() {
        if (stack.size > 1) {
            stack.removeAt(stack.lastIndex)
        }
    }

    fun backTo(screen: TvScreen) {
        val index = stack.indexOfFirst { it.screen == screen }
        if (index >= 0) {
            while (stack.size > index + 1) {
                stack.removeAt(stack.lastIndex)
            }
        }
    }

    fun resetToRoot() {
        if (stack.size > 1) {
            val root = stack.first()
            stack.clear()
            stack.add(root)
        }
    }

    fun restore(entries: List<TvStackEntry>) {
        stack.clear()
        stack.addAll(entries)
        nextId = (entries.maxOfOrNull { it.id } ?: 0L) + 1L
    }
}
