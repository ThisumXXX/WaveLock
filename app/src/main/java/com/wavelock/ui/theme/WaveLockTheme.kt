package com.wavelock.ui.theme

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.Density

object WaveColors {
    // Aurora Obsidian Canvas
    val PureBlack = Color(0xFF040712)
    val DeepNavy = Color(0xFF0A142B)
    val AuroraGlowTop = Color(0xFF0D2144)

    // Luminous Layered Glass Surfaces
    val CardSurface = Color(0xFF0B1326)
    val CardSurfaceElevated = Color(0xFF111D38)
    val InnerTileSurface = Color(0xFF080F20)
    val SurfaceSelectedBlue = Color(0xFF132D56)
    val SurfaceCyanTint = Color(0xFF0D293E)
    val SurfaceEmeraldTint = Color(0xFF0A2724)

    // Borders
    val CardBorder = Color(0xFF1B2E52)
    val InnerTileBorder = Color(0xFF172746)
    val BorderSelectedBlue = Color(0xFF38BDF8)

    // Vibrant Accents
    val PrimaryBlue = Color(0xFF2563EB)
    val PrimaryIndigo = Color(0xFF4F46E5)
    val ElectricCyan = Color(0xFF22D3EE)
    val AccentBlue = Color(0xFF38BDF8)
    val StatusDotGreen = Color(0xFF34D399)
    val EmeraldGlow = Color(0xFF10B981)
    val AmberWarn = Color(0xFFFBBF24)
    val CoralAlert = Color(0xFFFB7185)

    // Typography
    val TextPrimary = Color(0xFFF8FAFC)
    val TextSecondary = Color(0xFFA5B4CE)
    val TextMuted = Color(0xFF6B7FA1)

    // Reusable Premium Gradients
    val PrimaryButtonGradient = Brush.horizontalGradient(
        colors = listOf(Color(0xFF2563EB), Color(0xFF0EA5E9))
    )
    val ActiveSegmentGradient = Brush.horizontalGradient(
        colors = listOf(Color(0xFF1D4ED8), Color(0xFF0284C7))
    )
    val CyanIndigoGradient = Brush.horizontalGradient(
        colors = listOf(Color(0xFF06B6D4), Color(0xFF3B82F6), Color(0xFF6366F1))
    )
}

private val WaveLockDarkScheme = darkColorScheme(
    primary = WaveColors.PrimaryBlue,
    onPrimary = Color.White,
    secondary = WaveColors.ElectricCyan,
    onSecondary = Color(0xFF040712),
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
