package ru.radiationx.data.di.providers

import ru.radiationx.data.SharedBuildConfig
import ru.radiationx.data.system.Client

class SimpleNetworkClient constructor(
    clientWrapper: SimpleClientWrapper,
    sharedBuildConfig: SharedBuildConfig,
) : Client(clientWrapper, sharedBuildConfig)