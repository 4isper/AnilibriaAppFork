package ru.radiationx.anilibria.ui.compose

import android.content.Context
import android.content.res.Configuration
import android.util.TypedValue
import androidx.annotation.ColorRes
import androidx.compose.material3.LocalTextStyle
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.remember
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.platform.LocalContext
import androidx.core.content.ContextCompat
import ru.radiationx.anilibria.R

/**
 * Цвета текущей XML-темы приложения, зарезолвленные из атрибутов темы.
 * Нужны, чтобы Compose-экраны выглядели так же, как соседние View-экраны,
 * и не заводить второй набор цветов.
 */
@Immutable
data class AppComposeColors(
    val surface: Color,
    val background: Color,
    val textPrimary: Color,
    val textSecondary: Color,
    val accent: Color,
    val onAccent: Color,
    val divider: Color,
    val outline: Color,
    val imageBackground: Color,
    val episodeEven: Color,
    val isDark: Boolean,
)

val LocalAppComposeColors = staticCompositionLocalOf<AppComposeColors> {
    error("AppComposeColors is not provided. Wrap content with AppComposeTheme.")
}

@Composable
fun AppComposeTheme(content: @Composable () -> Unit) {
    val context = LocalContext.current
    val configuration = LocalConfiguration.current
    val isDark = (configuration.uiMode and Configuration.UI_MODE_NIGHT_MASK) ==
        Configuration.UI_MODE_NIGHT_YES
    val colors = remember(context, isDark) { resolveColors(context, isDark) }
    val colorScheme = remember(colors) {
        val base = if (colors.isDark) darkColorScheme() else lightColorScheme()
        base.copy(
            primary = colors.accent,
            onPrimary = colors.onAccent,
            secondary = colors.accent,
            onSecondary = colors.onAccent,
            background = colors.background,
            onBackground = colors.textPrimary,
            surface = colors.surface,
            onSurface = colors.textPrimary,
            onSurfaceVariant = colors.textSecondary,
            outline = colors.outline,
            outlineVariant = colors.divider,
        )
    }
    CompositionLocalProvider(LocalAppComposeColors provides colors) {
        MaterialTheme(colorScheme = colorScheme) {
            // Как у TextView в старой XML-разметке: без Material-овских letterSpacing/lineHeight,
            // иначе текст с fontSize = 14.sp получает lineHeight 24.sp и ширину с трекингом.
            val textStyle = MaterialTheme.typography.bodyLarge.copy(
                lineHeight = TextUnit.Unspecified,
                letterSpacing = TextUnit.Unspecified,
            )
            CompositionLocalProvider(LocalTextStyle provides textStyle) {
                content()
            }
        }
    }
}

private fun resolveColors(context: Context, isDark: Boolean): AppComposeColors {
    return AppComposeColors(
        surface = context.themeColor(com.google.android.material.R.attr.colorSurface, android.R.color.white),
        background = context.themeColor(android.R.attr.colorBackground, android.R.color.white),
        textPrimary = context.themeColor(R.attr.textDefault, android.R.color.black),
        textSecondary = context.themeColor(R.attr.textSecond, android.R.color.darker_gray),
        // colorSecondary, а не colorPrimary: в теме настроек colorPrimary белый,
        // акцент всегда лежит в colorSecondary
        accent = context.themeColor(com.google.android.material.R.attr.colorSecondary, R.color.alib_red),
        onAccent = context.themeColor(com.google.android.material.R.attr.colorOnPrimary, android.R.color.white),
        divider = context.themeColor(R.attr.divider_line, android.R.color.darker_gray),
        outline = context.themeColor(R.attr.btn_border, android.R.color.darker_gray),
        imageBackground = context.themeColor(R.attr.imageBackground, android.R.color.transparent),
        episodeEven = context.themeColor(R.attr.episode_even, android.R.color.transparent),
        isDark = isDark,
    )
}

private fun Context.themeColor(attr: Int, @ColorRes fallback: Int): Color {
    val value = TypedValue()
    val resolved = theme.resolveAttribute(attr, value, true)
    val isColor = value.type in TypedValue.TYPE_FIRST_COLOR_INT..TypedValue.TYPE_LAST_COLOR_INT
    return if (resolved && isColor) {
        Color(value.data)
    } else {
        Color(ContextCompat.getColor(this, fallback))
    }
}
