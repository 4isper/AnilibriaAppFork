package ru.radiationx.anilibria.ui.tv

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.LocalTextStyle
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.sp

/**
 * Палитра старой XML-темы app-tv (AppTheme / AppTheme.Material):
 * тёмный фон #191b1c, карточки #282828, акцент #FE3635.
 */
object TvColors {
    val windowBackground = Color(0xFF191B1C)
    val cardBackground = Color(0xFF282828)
    val cardBackgroundFocused = Color(0xFF424242)
    val accent = Color(0xFFFE3635)
    val textDefault = Color(0xFFEEEEEE)
    val textSecond = Color(0xFFB2B2B2)
    val textLink = Color(0xFFC23838)
    val divider = Color(0xFF414141)
    val baseIcon = Color(0xFF909090)
    val contrastIcon = Color(0xFFFFFFFF)
    val episodeEven = Color(0xFF303030)
    val scrim = Color(0xB3000000)
    val gradientOverlayStart = Color(0xEE000000)
    val gradientOverlayEnd = Color(0x55000000)
    val buttonBackground = Color(0x33FFFFFF)
    val buttonBackgroundFocused = Color(0xFFFFFFFF)
    val buttonContentFocused = Color(0xFF212121)
    val actionButtonBackground = Color(0x33FFFFFF)
}

private val TvColorScheme = darkColorScheme(
    primary = TvColors.accent,
    onPrimary = TvColors.contrastIcon,
    secondary = TvColors.accent,
    onSecondary = TvColors.contrastIcon,
    background = TvColors.windowBackground,
    onBackground = TvColors.textDefault,
    surface = TvColors.cardBackground,
    onSurface = TvColors.textDefault,
    surfaceVariant = TvColors.cardBackground,
    onSurfaceVariant = TvColors.textSecond,
    outline = TvColors.divider,
    outlineVariant = TvColors.divider,
)

@Composable
fun TvTheme(content: @Composable () -> Unit) {
    MaterialTheme(colorScheme = TvColorScheme) {
        // Как у TextView в старой XML-разметке: без Material-овских letterSpacing/lineHeight.
        val textStyle = MaterialTheme.typography.bodyLarge.copy(
            lineHeight = TextUnit.Unspecified,
            letterSpacing = TextUnit.Unspecified,
        )
        CompositionLocalProvider(LocalTextStyle provides textStyle) {
            content()
        }
    }
}
