package br.org.bussolaacessivel.ui.theme

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.remember
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import br.org.bussolaacessivel.storage.AppSettings
import br.org.bussolaacessivel.storage.ThemeMode

/** Unidade base de espaçamento (8dp × fator de espaçamento). */
val LocalSpacing = staticCompositionLocalOf { 8.dp }

/** Indicadores e botões ampliados. */
val LocalLargeIndicators = staticCompositionLocalOf { false }

@Composable
fun BussolaTheme(settings: AppSettings, content: @Composable () -> Unit) {
    val dark = when (settings.theme) {
        ThemeMode.SYSTEM -> isSystemInDarkTheme()
        ThemeMode.LIGHT -> false
        ThemeMode.DARK -> true
    }
    val palette = remember(dark, settings.highContrast, settings.accentColorHex) {
        ThemePalette.palette(dark, settings.highContrast, settings.accentColorHex)
    }
    val scheme = remember(palette, dark) {
        val primary = Color(palette.primary)
        val onPrimary = Color(palette.onPrimary)
        val primaryContainer = Color(palette.primaryContainer)
        val onPrimaryContainer = Color(palette.onPrimaryContainer)
        val background = Color(palette.background)
        val onBackground = Color(palette.onBackground)
        val surface = Color(palette.surface)
        val onSurface = Color(palette.onSurface)
        val surfaceVariant = Color(palette.surfaceVariant)
        val onSurfaceVariant = Color(palette.onSurfaceVariant)
        val outline = Color(palette.outline)
        val error = Color(palette.error)
        val onError = Color(palette.onError)
        val errorContainer = Color(palette.errorContainer)
        val onErrorContainer = Color(palette.onErrorContainer)
        if (dark) {
            darkColorScheme(
                primary = primary, onPrimary = onPrimary,
                primaryContainer = primaryContainer, onPrimaryContainer = onPrimaryContainer,
                background = background, onBackground = onBackground,
                surface = surface, onSurface = onSurface,
                surfaceVariant = surfaceVariant, onSurfaceVariant = onSurfaceVariant,
                outline = outline,
                error = error, onError = onError,
                errorContainer = errorContainer, onErrorContainer = onErrorContainer,
                secondary = primary, onSecondary = onPrimary,
                secondaryContainer = primaryContainer, onSecondaryContainer = onPrimaryContainer
            )
        } else {
            lightColorScheme(
                primary = primary, onPrimary = onPrimary,
                primaryContainer = primaryContainer, onPrimaryContainer = onPrimaryContainer,
                background = background, onBackground = onBackground,
                surface = surface, onSurface = onSurface,
                surfaceVariant = surfaceVariant, onSurfaceVariant = onSurfaceVariant,
                outline = outline,
                error = error, onError = onError,
                errorContainer = errorContainer, onErrorContainer = onErrorContainer,
                secondary = primary, onSecondary = onPrimary,
                secondaryContainer = primaryContainer, onSecondaryContainer = onPrimaryContainer
            )
        }
    }

    val density = LocalDensity.current
    val baseSpacing = 8.dp * settings.spacing.factor
    val scaledDensity = Density(
        density = density.density,
        fontScale = (density.fontScale * settings.fontScale.factor).coerceIn(0.5f, 3.0f)
    )

    CompositionLocalProvider(
        LocalDensity provides scaledDensity,
        LocalSpacing provides baseSpacing,
        LocalLargeIndicators provides settings.largeIndicators
    ) {
        MaterialTheme(colorScheme = scheme, content = content)
    }
}

@Composable
fun spacingUnit(): Dp = LocalSpacing.current
