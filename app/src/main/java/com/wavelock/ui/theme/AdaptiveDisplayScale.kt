package com.wavelock.ui.theme

import kotlin.math.min

data class NormalizedDisplayScale(
    val density: Float,
    val fontScale: Float
)

/**
 * Normalizes phone display density toward a crisp 392dp logical width and locks
 * `fontScale = 1.0f` so WaveLock looks identical across huge/tiny OEM DPI and
 * system font settings while preserving natural density on tablets (`>= 600dp`).
 */
fun computeNormalizedDensity(
    widthPx: Int,
    heightPx: Int,
    baseDensity: Float
): NormalizedDisplayScale {
    if (widthPx <= 0 || heightPx <= 0 || baseDensity <= 0f) {
        return NormalizedDisplayScale(density = baseDensity.coerceAtLeast(1f), fontScale = 1.0f)
    }
    val smallestPx = min(widthPx, heightPx).toFloat()
    val smallestDp = smallestPx / baseDensity
    if (smallestDp >= 600f) {
        return NormalizedDisplayScale(density = baseDensity, fontScale = 1.0f)
    }
    val idealDensity = smallestPx / 392f
    val clamped = idealDensity.coerceIn(baseDensity * 0.85f, baseDensity * 1.18f)
    return NormalizedDisplayScale(density = clamped, fontScale = 1.0f)
}
