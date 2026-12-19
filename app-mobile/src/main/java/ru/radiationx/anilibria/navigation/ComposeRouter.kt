package ru.radiationx.anilibria.navigation

import androidx.fragment.app.Fragment
import com.github.terrakok.cicerone.Router
import org.koin.core.context.GlobalContext
import ru.radiationx.anilibria.ui.fragments.TabFragment

/**
 * Роутер вкладки, внутри которой находится фрагмент, или корневой роутер приложения.
 */
fun Fragment.composeRouter(): Router {
    var parent = parentFragment
    while (parent != null) {
        if (parent is TabFragment) return parent.router
        parent = parent.parentFragment
    }
    return GlobalContext.get().get()
}
