package ru.radiationx.data.datasource.remote.address

import kotlinx.coroutines.flow.MutableSharedFlow

class ApiConfigChanger constructor(
) {
    private val relay = MutableSharedFlow<Unit>()
    fun observeConfigChanges() = relay
    suspend fun onChange() {
        relay.emit(Unit)
    }

}