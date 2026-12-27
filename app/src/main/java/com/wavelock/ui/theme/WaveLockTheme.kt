package com.wavelock.ui.theme

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.Density

/**
 * Classic WaveLock Pure Black + Deep Dark Blue palette.
 */
object WaveColors {
    val PureBlack = Color(0xFF020409)
    val DeepNavy = Color(0xFF050A14)
    val CardSurface = Color(0xFF080F1E)
    val CardSurfaceElevated = Color(0xFF0D172B)
    val InnerTileSurface = Color(0xFF050912)
    val SurfaceSelectedBlue = Color(0xFF122444)
    val CardBorder = Color(0xFF15233B)
    val InnerTileBorder = Color(0xFF121E33)
    val BorderSelectedBlue = Color(0xFF2563EB)
    val PrimaryBlue = Color(0xFF1D4ED8)
    val AccentBlue = Color(0xFF60A5FA)
    val StatusDotGreen = Color(0xFF34D399)
    val AmberWarn = Color(0xFFF59E0B)
    val CoralAlert = Color(0xFFEF4444)
    val TextPrimary = Color(0xFFF8FAFC)
    val TextSecondary = Color(0xFF94A3B8)
    val TextMuted = Color(0xFF64748B)
}

private val WaveLockDarkScheme = darkColorScheme(
    primary = WaveColors.PrimaryBlue,
    onPrimary = Color.White,
    secondary = WaveColors.AccentBlue,
    onSecondary = Color(0xFF020409),
    tertiary = WaveColors.StatusDotGreen,
    background = WaveColors.PureBlack,
    onBackground = WaveColors.TextPrimary,
    surface = WaveColors.CardSurface,
    onSurface = WaveColors.TextPrimary,
    surfaceVariant = WaveColors.CardSurfaceElevated,
    onSurfaceVariant = WaveColors.TextSecondary,
    outline = WaveColors.CardBorder,
    error = WaveColors.CoralAlert
)

@Composable
fun WaveLockTheme(content: @Composable () -> Unit) {
    val ctx = LocalContext.current
    val dm = ctx.resources.displayMetrics
    LocalConfiguration.current
    val normalized = computeNormalizedDensity(dm.widthPixels, dm.heightPixels, dm.density)

    CompositionLocalProvider(
        LocalDensity provides Density(
            density = normalized.density,
            fontScale = normalized.fontScale
        )
    ) {
        MaterialTheme(
            colorScheme = WaveLockDarkScheme,
            content = content
        )
    }
}
