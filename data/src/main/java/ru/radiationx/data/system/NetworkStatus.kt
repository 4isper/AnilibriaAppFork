package ru.radiationx.data.system

import android.content.Context
import android.net.ConnectivityManager
import android.net.NetworkCapabilities

/** Проверка наличия активного интернет-соединения. */
interface NetworkStatus {
    fun isOnline(): Boolean
}

class AndroidNetworkStatus constructor(
    private val context: Context,
) : NetworkStatus {

    override fun isOnline(): Boolean {
        val manager = context.getSystemService(Context.CONNECTIVITY_SERVICE) as? ConnectivityManager
            ?: return true
        return runCatching {
            val network = manager.activeNetwork ?: return false
            val capabilities = manager.getNetworkCapabilities(network) ?: return false
            capabilities.hasCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET) &&
                capabilities.hasCapability(NetworkCapabilities.NET_CAPABILITY_VALIDATED)
        }.getOrDefault(true)
    }
}
