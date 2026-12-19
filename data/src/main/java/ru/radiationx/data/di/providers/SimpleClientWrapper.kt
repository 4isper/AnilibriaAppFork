package ru.radiationx.data.di.providers

import ru.radiationx.data.system.ClientWrapper

class SimpleClientWrapper constructor(
        provider: SimpleOkHttpProvider,
) : ClientWrapper(provider)