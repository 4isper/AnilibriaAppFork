package ru.radiationx.anilibria.common

import ru.radiationx.anilibria.navigation.TvRouter
import ru.radiationx.anilibria.screen.DetailsScreen
import ru.radiationx.shared_app.common.SystemUtils

class LibriaCardRouter constructor(
    private val router: TvRouter,
    private val systemUtils: SystemUtils
) {

    fun navigate(libriaCard: LibriaCard) {
        when (val type = libriaCard.type) {
            is LibriaCard.Type.Release -> {
                router.navigateTo(DetailsScreen(type.releaseId))
            }

            is LibriaCard.Type.Youtube -> {
                systemUtils.externalLink(type.link)
            }
        }
    }
}