package ru.radiationx.anilibria.ui.compose

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.graphics.vector.addPathNodes
import androidx.compose.ui.unit.dp

/**
 * Иконки для Compose-экранов. Пути взяты из существующих vector-drawable,
 * чтобы не тянуть material-icons и не зависеть от резолва theme-атрибутов
 * в vector XML внутри Compose.
 */
object AppIcons {

    val ArrowBack: ImageVector by lazy {
        icon(
            name = "ArrowBack",
            pathData = "M20,11H7.83l5.59,-5.59L12,4l-8,8 8,8 1.41,-1.41L7.83,13H20v-2z"
        )
    }

    val Close: ImageVector by lazy {
        icon(
            name = "Close",
            pathData = "M19,6.41L17.59,5 12,10.59 6.41,5 5,6.41 10.59,12 5,17.59 6.41,19 12,13.41 17.59,19 19,17.59 13.41,12z"
        )
    }

    val Pause: ImageVector by lazy {
        icon(
            name = "Pause",
            pathData = "M6,19h4V5H6v14zM14,5v14h4V5h-4z"
        )
    }

    val PlayArrow: ImageVector by lazy {
        icon(
            name = "PlayArrow",
            pathData = "M8,5v14l11,-7z"
        )
    }

    val MoreVert: ImageVector by lazy {
        icon(
            name = "MoreVert",
            pathData = "M12,16A2,2 0 0,1 14,18A2,2 0 0,1 12,20A2,2 0 0,1 10,18A2,2 0 0,1 12,16M12,10A2,2 0 0,1 14,12A2,2 0 0,1 12,14A2,2 0 0,1 10,12A2,2 0 0,1 12,10M12,4A2,2 0 0,1 14,6A2,2 0 0,1 12,8A2,2 0 0,1 10,6A2,2 0 0,1 12,4Z"
        )
    }

    val Telegram: ImageVector by lazy {
        icon(
            name = "Telegram",
            pathData = "M9.78,18.65L10.06,14.42L17.74,7.5C18.08,7.19 17.67,7.04 17.22,7.31" +
                "L7.74,13.3L3.64,12C2.76,11.75 2.75,11.14 3.84,10.7L19.81,4.54" +
                "C20.54,4.21 21.24,4.72 20.96,5.84L18.24,18.65C18.05,19.56 17.5,19.78 16.74,19.36" +
                "L12.6,16.3L10.61,18.23C10.38,18.46 10.19,18.65 9.78,18.65Z"
        )
    }

    private fun icon(name: String, pathData: String): ImageVector {
        return ImageVector.Builder(
            name = name,
            defaultWidth = 24.dp,
            defaultHeight = 24.dp,
            viewportWidth = 24f,
            viewportHeight = 24f,
        ).apply {
            addPath(
                pathData = addPathNodes(pathData),
                fill = SolidColor(Color.Black),
            )
        }.build()
    }
}
