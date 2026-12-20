package ru.radiationx.anilibria.ui.fragments.page

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import ru.radiationx.anilibria.ui.compose.AlibriaToolbar
import ru.radiationx.anilibria.ui.compose.LocalAppComposeColors
import ru.radiationx.anilibria.ui.widgets.ExtendedWebView

@Composable
fun PageScreen(
    title: String,
    loading: Boolean,
    onBackClick: () -> Unit,
    onWebViewCreated: (ExtendedWebView) -> Unit,
    onWebViewDisposed: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val colors = LocalAppComposeColors.current
    Column(
        modifier = modifier
            .fillMaxSize()
            .background(colors.background)
    ) {
        AlibriaToolbar(
            title = title,
            onBackClick = onBackClick,
            modifier = Modifier.background(colors.surface),
        )
        Box(
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth()
                .background(colors.surface)
        ) {
            AndroidView(
                factory = { context ->
                    ExtendedWebView(context).also(onWebViewCreated)
                },
                onRelease = { onWebViewDisposed() },
                modifier = Modifier.fillMaxSize(),
            )
            if (loading) {
                CircularProgressIndicator(
                    modifier = Modifier
                        .align(Alignment.Center)
                        .padding(top = 4.dp),
                    color = colors.accent,
                    strokeWidth = 3.dp,
                )
            }
        }
    }
}
