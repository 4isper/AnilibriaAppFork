package ru.radiationx.anilibria

import ru.radiationx.data.migration.MigrationExecutor

class AppMigrationExecutor constructor() : MigrationExecutor {

    override fun execute(current: Int, lastSaved: Int, history: List<Int>) {
    }
}