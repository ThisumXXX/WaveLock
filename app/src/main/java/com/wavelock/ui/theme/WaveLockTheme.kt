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
import com.wavelock.radio.SriLankaCarrierId

/**
 * High-contrast neutral Carbon Graphite palette with pure white readability
 * and meaningful functional/carrier color accents (no blue-on-blue wash).
 */
object WaveColors {
    // Neutral Carbon Surfaces
    val PureBlack = Color(0xFF09090B)
    val DeepNavy = Color(0xFF101014)
    val CardSurface = Color(0xFF141418)
    val CardSurfaceElevated = Color(0xFF1C1C22)
    val InnerTileSurface = Color(0xFF19191F)

    // Neutral Subtle Tints
    val SurfaceSelected = Color(0xFF23232C)
    val SurfaceEmeraldTint = Color(0xFF0D231C)
    val SurfaceAmberTint = Color(0xFF261E0F)
    val SurfaceTealTint = Color(0xFF0E2326)

    // Crisp Hairline Borders
    val CardBorder = Color(0xFF27272F)
    val InnerTileBorder = Color(0xFF2E2E38)
    val BorderActive = Color(0xFF3F3F4A)

    // Functional Accents
    val PrimaryAction = Color(0xFFFFFFFF)
    val OnPrimaryAction = Color(0xFF09090B)
    val Emerald = Color(0xFF10B981)
    val EmeraldBright = Color(0xFF34D399)
    val TealAccent = Color(0xFF2DD4BF)
    val AmberWarn = Color(0xFFF59E0B)
    val CoralAlert = Color(0xFFEF4444)
    val SpeedPurple = Color(0xFFA855F7)

    // Typography
    val TextPrimary = Color(0xFFFAFAFA)
    val TextSecondary = Color(0xFFA1A1AA)
    val TextMuted = Color(0xFF71717A)

    // Carrier Signature Brand Colors
    val BrandDialog = Color(0xFFED1C24)
    val BrandMobitel = Color(0xFF22C55E)
    val BrandHutch = Color(0xFFFF6601)
    val BrandAirtel = Color(0xFFE40000)

    fun carrierBrandColor(id: SriLankaCarrierId): Color = when (id) {
        SriLankaCarrierId.DIALOG -> BrandDialog
        SriLankaCarrierId.MOBITEL -> BrandMobitel
        SriLankaCarrierId.HUTCH -> BrandHutch
        SriLankaCarrierId.AIRTEL -> BrandAirtel
        SriLankaCarrierId.GENERIC -> EmeraldBright
    }

    val SpeedGaugeBrush = Brush.sweepGradient(
        colors = listOf(
            Color(0xFF10B981),
            Color(0xFF2DD4BF),
            Color(0xFF38BDF8),
            Color(0xFFA855F7)
        )
    )
}

private val WaveLockDarkScheme = darkColorScheme(
    primary = WaveColors.Emerald,
    onPrimary = Color(0xFF04140E),
    secondary = WaveColors.TealAccent,
    onSecondary = Color(0xFF09090B),
    tertiary = WaveColors.EmeraldBright,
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
