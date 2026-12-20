package ru.radiationx.anilibria.presentation.common

import ru.radiationx.anilibria.navigation.AppNavigator
import ru.radiationx.anilibria.navigation.AppRoute

/**
 * Created by radiationx on 03.02.18.
 */
interface ILinkHandler {
    fun handle(url: String, navigator: AppNavigator?, doNavigate: Boolean = true): Boolean
    fun findRoute(url: String): AppRoute?
}
