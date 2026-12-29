package ru.radiationx.data.sslcompat

import okhttp3.ConnectionSpec
import org.conscrypt.Conscrypt
import java.security.Provider
import java.security.Security
import javax.net.ssl.SSLContext
import javax.net.ssl.SSLSocketFactory
import javax.net.ssl.TrustManager
import javax.net.ssl.X509TrustManager


class SslCompat constructor(
    private val connectionSpecs: List<ConnectionSpec>,
) {

    val data: Result<Data> by lazy {
        runCatching {
            val conscrypt = Conscrypt.newProvider()
            Security.insertProviderAt(conscrypt, 1)

            val trustManager = Conscrypt.getDefaultX509TrustManager()
            val sslContext = SSLContext.getInstance("TLS", conscrypt).apply {
                init(null, arrayOf<TrustManager>(trustManager), null)
            }
            val tlsVersions = connectionSpecs.flatMap {
                it.tlsVersions.orEmpty()
            }
            val socketFactory = CompatSSLSocketFactory(sslContext.socketFactory, tlsVersions)
            Data(connectionSpecs, conscrypt, trustManager, socketFactory)
        }.onFailure {
            it.printStackTrace()
        }
    }

    class Data(
        val connectionSpec: List<ConnectionSpec>,
        val conscrypt: Provider,
        val trustManager: X509TrustManager,
        val socketFactory: SSLSocketFactory,
    ) {
        override fun toString(): String {
            return conscrypt.toString()
        }
    }
}
