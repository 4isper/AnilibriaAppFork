package ru.radiationx.anilibria

import ru.radiationx.data.datasource.remote.common.CheckerReserveSources

class MobileCheckerSources constructor() : CheckerReserveSources {

    override val sources: List<String> = listOf(
        "https://raw.githubusercontent.com/4isper/AnilibriaAppFork/4isper/dev/check.json"
    )
}