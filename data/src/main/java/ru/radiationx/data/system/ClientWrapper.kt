package ru.radiationx.data.system

import okhttp3.OkHttpClient
import javax.inject.Provider

open class ClientWrapper constructor(
    provider: Provider<OkHttpClient>,
) {

    private var client: OkHttpClient = provider.get()

    @Synchronized
    fun set(client: OkHttpClient) {
        this.client = client
    }

    @Synchronized
    fun get(): OkHttpClient = client

}