package ru.radiationx.data.di.providers

import ru.radiationx.data.system.ClientWrapper

class MainClientWrapper constructor(
        provider: MainOkHttpProvider
) : ClientWrapper(provider)