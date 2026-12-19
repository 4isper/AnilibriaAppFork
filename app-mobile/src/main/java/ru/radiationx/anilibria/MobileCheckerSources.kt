package ru.radiationx.anilibria

import ru.radiationx.data.datasource.remote.common.CheckerReserveSources
import javax.inject.Inject

class MobileCheckerSources @Inject constructor() : CheckerReserveSources {

    override val sources: List<String> = listOf(
        "https://raw.githubusercontent.com/4isper/AnilibriaAppFork/4isper/dev/check.json"
    )
}