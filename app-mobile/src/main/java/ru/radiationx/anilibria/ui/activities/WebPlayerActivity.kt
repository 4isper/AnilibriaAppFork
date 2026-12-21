package ru.radiationx.anilibria.ui.activities

import android.annotation.SuppressLint
import android.content.Context
import android.content.Intent
import android.graphics.Color
import android.net.http.SslError
import android.os.Bundle
import android.view.View
import android.view.ViewGroup
import android.view.WindowManager
import android.webkit.SslErrorHandler
import android.webkit.WebChromeClient
import android.webkit.WebResourceResponse
import android.webkit.WebSettings
import android.webkit.WebView
import android.widget.FrameLayout
import org.koin.android.ext.android.inject
import org.koin.core.context.GlobalContext
import ru.radiationx.anilibria.apptheme.AppTheme
import ru.radiationx.anilibria.extension.generateWithTheme
import ru.radiationx.anilibria.ui.common.Templates
import ru.radiationx.anilibria.ui.widgets.ExtendedWebView
import ru.radiationx.data.datasource.remote.address.ApiConfig
import ru.radiationx.shared.ktx.android.WebResourceErrorCompat
import ru.radiationx.shared.ktx.android.WebResourceRequestCompat
import ru.radiationx.shared.ktx.android.WebViewClientCompat
import ru.radiationx.shared.ktx.android.getExtraNotNull
import ru.radiationx.shared.ktx.android.isLaunchedFromHistory
import ru.radiationx.shared.ktx.android.setWebViewClientCompat
import ru.radiationx.shared.ktx.android.startMainActivity
import ru.radiationx.shared.ktx.android.toException
import ru.radiationx.shared_app.common.SystemUtils
import timber.log.Timber

class WebPlayerActivity : BaseActivity() {

    companion object {
        const val ARG_URL = "iframe_url"
        const val ARG_RELEASE_CODE = "release_code"

        fun newIntent(context: Context, link: String, code: String? = null) =
            Intent(context, WebPlayerActivity::class.java).apply {
                putExtra(ARG_URL, link)
                putExtra(ARG_RELEASE_CODE, code.orEmpty())
            }
    }

    private val argUrl by lazy { getExtraNotNull(ARG_URL, "") }
    private val argReleaseCode by lazy { getExtraNotNull(ARG_RELEASE_CODE, "") }

    private val apiConfig by inject<ApiConfig>()

    private val systemUtils by inject<SystemUtils>()

    private lateinit var rootView: FrameLayout
    private lateinit var webView: ExtendedWebView
    private var customView: View? = null

    private fun isInvalidIntent(): Boolean {
        return isLaunchedFromHistory() || argUrl.isEmpty()
    }

    @SuppressLint("SetJavaScriptEnabled")
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        if (isInvalidIntent()) {
            startMainActivity()
            finish()
            return
        }

        window.setFlags(
            WindowManager.LayoutParams.FLAG_FULLSCREEN,
            WindowManager.LayoutParams.FLAG_FULLSCREEN
        )
        supportActionBar?.hide()

        rootView = FrameLayout(this).apply {
            setBackgroundColor(Color.BLACK)
        }
        webView = ExtendedWebView(this)
        rootView.addView(
            webView,
            FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.MATCH_PARENT,
            )
        )
        setContentView(rootView)

        webView.settings.apply {
            cacheMode = WebSettings.LOAD_NO_CACHE
            // Плеер Kodik / RUTUBE стартует сам после открытия серии
            mediaPlaybackRequiresUserGesture = false
        }
        webView.webChromeClient = object : WebChromeClient() {
            override fun onShowCustomView(view: View?, callback: CustomViewCallback?) {
                if (customView != null) {
                    callback?.onCustomViewHidden()
                    return
                }
                customView = view
                view?.layoutParams = FrameLayout.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT,
                    ViewGroup.LayoutParams.MATCH_PARENT,
                )
                view?.setBackgroundColor(Color.BLACK)
                rootView.addView(view)
                webView.visibility = View.GONE
            }

            override fun onHideCustomView() {
                customView?.let { rootView.removeView(it) }
                customView = null
                webView.visibility = View.VISIBLE
            }
        }

        val webViewClient = object : WebViewClientCompat() {

            private val urlRegex =
                Regex("https?:\\/\\/(?:vk\\.com\\/video_ext|streamguard\\.cc)")

            override fun shouldOverrideUrlLoading(
                view: WebView,
                request: WebResourceRequestCompat,
            ): Boolean {
                val url = request.url.toString()
                return urlRegex.find(url)?.let {
                    systemUtils.externalLink(url)
                    true
                } ?: false
            }

            override fun onPageFinished(view: WebView, url: String) {
            }

            override fun onReceivedSslError(
                view: WebView,
                handler: SslErrorHandler,
                error: SslError,
            ) {
                onPageError(error.toException())
            }

            override fun onReceivedHttpError(
                view: WebView,
                request: WebResourceRequestCompat,
                errorResponse: WebResourceResponse,
            ) {
                if (view.url == request.url.toString()) {
                    onPageError(errorResponse.toException(request))
                }
            }

            override fun onReceivedError(
                view: WebView,
                request: WebResourceRequestCompat,
                error: WebResourceErrorCompat,
            ) {
                if (view.url == request.url.toString()) {
                    onPageError(error.toException(request))
                }
            }
        }

        webView.setWebViewClientCompat(webViewClient)

        loadUrl()
    }

    override fun onDestroy() {
        if (!isInvalidIntent() && ::webView.isInitialized) {
            webView.setWebViewClientCompat(null)
        }
        super.onDestroy()
    }

    private fun loadUrl() {
        val baseUrl = if (argReleaseCode.isNotEmpty()) {
            "${apiConfig.widgetsSiteUrl}/release/$argReleaseCode.html"
        } else {
            "${apiConfig.widgetsSiteUrl}/"
        }

        val template = GlobalContext.get().get<Templates>().videoPageTemplate
        template.setVariableOpt("iframe_url", argUrl)

        webView.easyLoadData(baseUrl, template.generateWithTheme(AppTheme.DARK))
    }

    private fun onPageError(error: Exception) {
        Timber.e(error, "onPageError")
    }
}
