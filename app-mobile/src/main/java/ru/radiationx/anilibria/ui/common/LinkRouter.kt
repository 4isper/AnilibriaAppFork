package ru.radiationx.anilibria.ui.common

import android.net.Uri
import ru.radiationx.anilibria.navigation.AppNavigator
import ru.radiationx.anilibria.navigation.AppRoute
import ru.radiationx.anilibria.navigation.HistoryRoute
import ru.radiationx.anilibria.navigation.ReleaseRoute
import ru.radiationx.anilibria.presentation.common.ILinkHandler
import java.util.regex.Pattern

/**
 * Created by radiationx on 03.02.18.
 */
class LinkRouter constructor(
) : ILinkHandler {

    private val releaseDetail by lazy {
        Pattern.compile("\\/release\\/([\\s\\S]*?)\\.html|tracker\\/\\?ELEMENT_CODE=([^&]+)")
    }

    private val historyImport by lazy {
        Pattern.compile("^content[\\s\\S]*?\\.json\$")
    }

    override fun handle(url: String, navigator: AppNavigator?, doNavigate: Boolean): Boolean {
        findRoute(url)?.also { route ->
            if (doNavigate) {
                navigator?.navigate(route)
            }
            return true
        }
        return false
    }

    override fun findRoute(url: String): AppRoute? {
        if (checkUnsupported(url)) {
            return null
        }

        releaseCodeLegacy(url)?.let { code ->
            return ReleaseRoute(code = code)
        }
        releaseCode(url)?.let { code ->
            return ReleaseRoute(code = code)
        }
        historyImport.matcher(url).let {
            if (it.find()) {
                return HistoryRoute(importUri = url)
            }
        }
        return null
    }

    private fun releaseCodeLegacy(url: String): String? {
        return releaseDetail.matcher(url).let {
            if (it.find()) {
                it.group(1) ?: it.group(2)
            } else {
                null
            }
        }
    }

    private fun releaseCode(url: String): String? {
        val segments = Uri.parse(url).pathSegments
        if (segments.getOrNull(0) != "anime") return null
        if (segments.getOrNull(1) != "releases") return null
        if (segments.getOrNull(2) != "release") return null
        return segments.getOrNull(3)
    }

    private fun checkUnsupported(url: String): Boolean {
        if (url.contains("communication/forum")) return true
        return false
    }

}