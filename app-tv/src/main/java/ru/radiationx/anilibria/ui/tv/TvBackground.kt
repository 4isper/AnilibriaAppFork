package ru.radiationx.anilibria.ui.tv

import android.content.Context
import android.graphics.Bitmap
import android.graphics.Color as AndroidColor
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toArgb
import androidx.palette.graphics.Palette
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import ru.radiationx.anilibria.common.LibriaCard
import ru.radiationx.anilibria.common.LinkCard
import ru.radiationx.anilibria.common.LoadingCard
import ru.radiationx.shared.ktx.android.asSoftware
import ru.radiationx.shared.ktx.coRunCatching
import ru.radiationx.shared_app.imageloader.loadImageBitmap
import timber.log.Timber

/**
 * Фоновая заставка как в старом GradientBackgroundManager: цвет из постера + чёрный градиент,
 * поверх — затемнение цветом windowBackground при отсутствии фокуса на карточке.
 */
class TvBackgroundManager(
    private val context: Context,
) {

    var targetColor by mutableStateOf(TvColors.accent)
        private set

    var targetForeground by mutableFloatStateOf(1f)
        private set

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
    private var imageJob: Job? = null
    private val urlColorMap = mutableMapOf<String, Int>()

    private val defaultColor: Int = TvColors.accent.toArgb()

    private val defaultColorSelector: (Palette) -> Int = { palette ->
        palette.getMutedColor(defaultColor)
    }

    fun clearGradient() {
        imageJob?.cancel()
        targetForeground = 1f
    }

    fun applyDefault() {
        imageJob?.cancel()
        targetColor = Color(defaultColor)
        targetForeground = 0f
    }

    fun applyImage(
        url: String,
        colorSelector: ((Palette) -> Int?)? = null,
        colorModifier: (Int) -> Int = { it },
    ) {
        if (url.isBlank()) {
            applyDefault()
            return
        }
        val selector = colorSelector ?: defaultColorSelector
        val cached = urlColorMap[url]
        if (colorSelector == null && cached != null) {
            targetColor = Color(colorModifier(cached))
            targetForeground = 0f
            return
        }
        imageJob?.cancel()
        imageJob = scope.launch {
            coRunCatching {
                val bitmap = withContext(Dispatchers.IO) {
                    context.loadImageBitmap(url)
                } ?: return@coRunCatching null
                withContext(Dispatchers.Default) {
                    bitmap.asSoftware { software ->
                        Palette.Builder(software).generate()
                    }
                }
            }.onSuccess { palette ->
                if (palette == null) {
                    applyDefault()
                    return@onSuccess
                }
                val color = selector(palette) ?: defaultColorSelector(palette)
                if (colorSelector == null) {
                    urlColorMap[url] = color
                }
                targetColor = Color(colorModifier(color))
                targetForeground = 0f
            }.onFailure {
                Timber.e(it)
            }
        }
    }

    fun applyCard(card: Any?) {
        when (card) {
            is LibriaCard -> applyImage(card.image)
            is LinkCard, is LoadingCard, null -> Unit
            else -> clearGradient()
        }
    }
}

fun Palette.getMutedColorSafe(defaultColor: Int): Int {
    val muted = getMutedColor(defaultColor)
    return if (muted == AndroidColor.TRANSPARENT) defaultColor else muted
}
