package com.wavelock.ui

import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.GraphicEq
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Speed
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.wavelock.radio.SpeedCheckResult
import com.wavelock.radio.SpeedTestPhase
import com.wavelock.ui.theme.WaveColors
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.ln
import kotlin.math.sin

/**
 * Modern Ookla/Cloudflare-style Live Radial Speedometer Card rendered cleanly
 * in Compose Canvas (60/120fps) with logarithmic speed sweep, live throughput
 * sparkline graph, instant Ping/Jitter metrics, and crisp high-contrast styling.
 */
@Composable
fun ModernSpeedTestCard(
    isTesting: Boolean,
    phase: SpeedTestPhase,
    progress: Float,
    liveMbps: Double?,
    livePingMs: Int?,
    liveJitterMs: Int?,
    liveSamples: List<Double>,
    lastResult: SpeedCheckResult?,
    activeBandLabel: String?,
    onStartTest: () -> Unit,
    modifier: Modifier = Modifier
) {
    val displayedMbps = if (isTesting) {
        liveMbps ?: 0.0
    } else {
        lastResult?.downloadMbps ?: 0.0
    }
    val displayedPing = if (isTesting) livePingMs else lastResult?.pingMs
    val displayedJitter = if (isTesting) liveJitterMs else lastResult?.jitterMs
    val chartSamples = if (isTesting) liveSamples else lastResult?.samples.orEmpty()

    // Logarithmic mapping so 1–100 Mbps sweeps naturally across the 240° gauge
    val targetSweepFraction = mapMbpsToGaugeFraction(displayedMbps)
    val animatedFraction by animateFloatAsState(
        targetValue = if (phase == SpeedTestPhase.PINGING && isTesting) {
            (progress * 0.45f).coerceIn(0.05f, 0.25f)
        } else {
            targetSweepFraction
        },
        animationSpec = spring(
            dampingRatio = 0.72f,
            stiffness = Spring.StiffnessLow
        ),
        label = "speed_gauge_sweep"
    )

    val speedGrade = when {
        isTesting && phase == SpeedTestPhase.PINGING -> "Measuring Ping..."
        isTesting -> "Testing Download..."
        lastResult == null -> "Tap below to measure live speed"
        displayedMbps >= 35.0 -> "Ultra Fast · 4K & Gaming"
        displayedMbps >= 15.0 -> "Fast · HD Stream Ready"
        displayedMbps >= 6.0 -> "Good · Smooth Browsing"
        else -> "Slow · Try another band"
    }
    val gradeColor = when {
        isTesting -> WaveColors.TealAccent
        lastResult == null -> WaveColors.TextMuted
        displayedMbps >= 15.0 -> WaveColors.EmeraldBright
        displayedMbps >= 6.0 -> WaveColors.TealAccent
        else -> WaveColors.AmberWarn
    }

    Column(
        modifier = modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(22.dp))
            .background(WaveColors.CardSurface)
            .border(
                width = 1.dp,
                color = if (isTesting) WaveColors.Emerald.copy(alpha = 0.55f) else WaveColors.CardBorder,
                shape = RoundedCornerShape(22.dp)
            )
            .padding(18.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        // Header
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Box(
                    modifier = Modifier
                        .size(30.dp)
                        .clip(RoundedCornerShape(9.dp))
                        .background(WaveColors.SurfaceEmeraldTint)
                        .border(1.dp, WaveColors.Emerald.copy(alpha = 0.35f), RoundedCornerShape(9.dp)),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Speed,
                        contentDescription = null,
                        tint = WaveColors.EmeraldBright,
                        modifier = Modifier.size(16.dp)
                    )
                }
                Spacer(Modifier.width(9.dp))
                Column {
                    Text(
                        text = "Live Speed Test",
                        color = WaveColors.TextPrimary,
                        fontSize = 15.sp,
                        fontWeight = FontWeight.Bold
                    )
                    Text(
                        text = speedGrade,
                        color = gradeColor,
                        fontSize = 11.sp,
                        fontWeight = FontWeight.Medium
                    )
                }
            }

            if (!activeBandLabel.isNullOrBlank()) {
                Box(
                    modifier = Modifier
                        .clip(RoundedCornerShape(8.dp))
                        .background(WaveColors.InnerTileSurface)
                        .border(1.dp, WaveColors.InnerTileBorder, RoundedCornerShape(8.dp))
                        .padding(horizontal = 9.dp, vertical = 4.dp)
                ) {
                    Text(
                        text = activeBandLabel,
                        color = WaveColors.TextSecondary,
                        fontSize = 11.sp,
                        fontWeight = FontWeight.SemiBold
                    )
                }
            }
        }

        // Radial 240° Speedometer Gauge
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(176.dp),
            contentAlignment = Alignment.Center
        ) {
            Canvas(
                modifier = Modifier
                    .size(214.dp)
            ) {
                val strokeWidth = 14.dp.toPx()
                val pad = strokeWidth + 10.dp.toPx()
                val arcSize = Size(size.width - pad * 2, size.height - pad * 2)
                val topLeft = Offset(pad, pad)
                val startAngle = 150f
                val totalSweep = 240f
                val center = Offset(size.width / 2f, size.height / 2f)
                val outerR = (arcSize.width / 2f) + 12.dp.toPx()

                // Subtle perimeter ticks (25 ticks across 240°)
                val tickCount = 24
                for (i in 0..tickCount) {
                    val frac = i.toFloat() / tickCount.toFloat()
                    val angleRad = Math.toRadians((startAngle + totalSweep * frac).toDouble())
                    val isMajor = i % 4 == 0
                    val rStart = outerR - if (isMajor) 5.dp.toPx() else 2.5.dp.toPx()
                    val rEnd = outerR + if (isMajor) 2.dp.toPx() else 0.5.dp.toPx()
                    val tickActive = frac <= animatedFraction && (isTesting || lastResult != null)
                    drawLine(
                        color = when {
                            tickActive -> WaveColors.EmeraldBright.copy(alpha = 0.85f)
                            isMajor -> Color(0xFF3F3F4C)
                            else -> Color(0xFF272730)
                        },
                        start = Offset(
                            center.x + (cos(angleRad) * rStart).toFloat(),
                            center.y + (sin(angleRad) * rStart).toFloat()
                        ),
                        end = Offset(
                            center.x + (cos(angleRad) * rEnd).toFloat(),
                            center.y + (sin(angleRad) * rEnd).toFloat()
                        ),
                        strokeWidth = if (isMajor) 2.dp.toPx() else 1.2.dp.toPx(),
                        cap = StrokeCap.Round
                    )
                }

                // Background gauge track
                drawArc(
                    color = Color(0xFF22222B),
                    startAngle = startAngle,
                    sweepAngle = totalSweep,
                    useCenter = false,
                    topLeft = topLeft,
                    size = arcSize,
                    style = Stroke(width = strokeWidth, cap = StrokeCap.Round)
                )

                // Active luminous progress arc
                val activeSweep = (totalSweep * animatedFraction).coerceIn(0f, totalSweep)
                if (activeSweep > 1.5f) {
                    val arcBrush = Brush.horizontalGradient(
                        colors = listOf(
                            Color(0xFF10B981),
                            Color(0xFF2DD4BF),
                            Color(0xFF38BDF8)
                        )
                    )
                    // Soft glow behind active arc
                    drawArc(
                        color = WaveColors.Emerald.copy(alpha = 0.22f),
                        startAngle = startAngle,
                        sweepAngle = activeSweep,
                        useCenter = false,
                        topLeft = topLeft,
                        size = arcSize,
                        style = Stroke(width = strokeWidth + 6.dp.toPx(), cap = StrokeCap.Round)
                    )
                    drawArc(
                        brush = arcBrush,
                        startAngle = startAngle,
                        sweepAngle = activeSweep,
                        useCenter = false,
                        topLeft = topLeft,
                        size = arcSize,
                        style = Stroke(width = strokeWidth, cap = StrokeCap.Round)
                    )

                    // Bright indicator dot at the tip of the sweep
                    val tipRad = (startAngle + activeSweep) * (PI / 180.0)
                    val radius = arcSize.width / 2f
                    val tipX = center.x + (cos(tipRad) * radius).toFloat()
                    val tipY = center.y + (sin(tipRad) * radius).toFloat()
                    drawCircle(
                        color = Color.White,
                        radius = 4.5.dp.toPx(),
                        center = Offset(tipX, tipY)
                    )
                }
            }

            // Center Digital Readout
            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                modifier = Modifier.padding(top = 14.dp)
            ) {
                Text(
                    text = if (isTesting || lastResult != null) {
                        "%.1f".format(displayedMbps)
                    } else {
                        "0.0"
                    },
                    color = WaveColors.TextPrimary,
                    fontSize = 36.sp,
                    fontWeight = FontWeight.ExtraBold,
                    letterSpacing = (-1.0).sp
                )
                Text(
                    text = "Mbps",
                    color = WaveColors.TextSecondary,
                    fontSize = 12.sp,
                    fontWeight = FontWeight.SemiBold
                )
                Spacer(Modifier.height(6.dp))
                // Mini Live Sparkline inside gauge lower opening
                if (chartSamples.size >= 2) {
                    SpeedSparkline(
                        samples = chartSamples,
                        modifier = Modifier
                            .width(96.dp)
                            .height(22.dp)
                    )
                } else {
                    Text(
                        text = if (isTesting) "${(progress * 100).toInt()}%" else "4G · 5G",
                        color = WaveColors.TextMuted,
                        fontSize = 11.sp,
                        fontWeight = FontWeight.Medium
                    )
                }
            }
        }

        // 3 Live Result Stat Pills
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            SpeedStatPill(
                label = "Download",
                value = if (lastResult != null || (isTesting && liveMbps != null)) {
                    "${"%.1f".format(displayedMbps)} Mbps"
                } else "--",
                valueColor = WaveColors.EmeraldBright,
                modifier = Modifier.weight(1f)
            )
            SpeedStatPill(
                label = "Ping",
                value = displayedPing?.let { "$it ms" } ?: "--",
                valueColor = when (displayedPing) {
                    null -> WaveColors.TextPrimary
                    in 0..65 -> WaveColors.EmeraldBright
                    in 66..140 -> WaveColors.TealAccent
                    else -> WaveColors.AmberWarn
                },
                modifier = Modifier.weight(1f)
            )
            SpeedStatPill(
                label = "Jitter",
                value = displayedJitter?.let { "$it ms" } ?: "--",
                valueColor = WaveColors.TextPrimary,
                modifier = Modifier.weight(1f)
            )
        }

        // Crisp High-Contrast Action Button
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .height(44.dp)
                .clip(RoundedCornerShape(12.dp))
                .background(if (isTesting) WaveColors.CardSurfaceElevated else WaveColors.PrimaryAction)
                .border(
                    width = 1.dp,
                    color = if (isTesting) WaveColors.Emerald.copy(alpha = 0.45f) else Color.Transparent,
                    shape = RoundedCornerShape(12.dp)
                )
                .clickable(enabled = !isTesting, onClick = onStartTest),
            horizontalArrangement = Arrangement.Center,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Icon(
                imageVector = when {
                    isTesting -> Icons.Rounded.GraphicEq
                    lastResult != null -> Icons.Rounded.Refresh
                    else -> Icons.Rounded.PlayArrow
                },
                contentDescription = null,
                tint = if (isTesting) WaveColors.EmeraldBright else WaveColors.OnPrimaryAction,
                modifier = Modifier.size(18.dp)
            )
            Spacer(Modifier.width(7.dp))
            Text(
                text = when {
                    isTesting -> "Testing · ${(progress * 100).toInt()}%"
                    lastResult != null -> "Test Speed Again"
                    else -> "Start Speed Test"
                },
                color = if (isTesting) WaveColors.TextPrimary else WaveColors.OnPrimaryAction,
                fontSize = 13.sp,
                fontWeight = FontWeight.Bold
            )
        }
    }
}

@Composable
private fun SpeedStatPill(
    label: String,
    value: String,
    valueColor: Color,
    modifier: Modifier = Modifier
) {
    Column(
        modifier = modifier
            .clip(RoundedCornerShape(12.dp))
            .background(WaveColors.InnerTileSurface)
            .border(1.dp, WaveColors.InnerTileBorder, RoundedCornerShape(12.dp))
            .padding(vertical = 9.dp, horizontal = 8.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Text(
            text = label,
            color = WaveColors.TextMuted,
            fontSize = 10.sp,
            fontWeight = FontWeight.Medium
        )
        Spacer(Modifier.height(3.dp))
        Text(
            text = value,
            color = valueColor,
            fontSize = 12.sp,
            fontWeight = FontWeight.Bold,
            maxLines = 1
        )
    }
}

@Composable
private fun SpeedSparkline(
    samples: List<Double>,
    modifier: Modifier = Modifier
) {
    Canvas(modifier = modifier) {
        if (samples.size < 2) return@Canvas
        val maxVal = (samples.maxOrNull() ?: 1.0).coerceAtLeast(1.0)
        val minVal = (samples.minOrNull() ?: 0.0).coerceAtMost(maxVal * 0.6)
        val range = (maxVal - minVal).coerceAtLeast(0.5)
        val stepX = size.width / (samples.size - 1).toFloat()

        val path = Path()
        samples.forEachIndexed { idx, v ->
            val x = idx * stepX
            val norm = ((v - minVal) / range).toFloat().coerceIn(0f, 1f)
            val y = size.height - (norm * (size.height - 4f)) - 2f
            if (idx == 0) path.moveTo(x, y) else path.lineTo(x, y)
        }

        drawPath(
            path = path,
            brush = Brush.horizontalGradient(
                listOf(WaveColors.Emerald, WaveColors.TealAccent)
            ),
            style = Stroke(width = 2.dp.toPx(), cap = StrokeCap.Round)
        )
    }
}

/**
 * Logarithmic gauge scale: 0 Mbps -> 0.0, 5 Mbps -> 0.38, 15 Mbps -> 0.59,
 * 30 Mbps -> 0.74, 50 Mbps -> 0.85, 100+ Mbps -> 1.0.
 */
internal fun mapMbpsToGaugeFraction(mbps: Double): Float {
    if (mbps <= 0.0) return 0f
    val normalized = ln(1.0 + mbps) / ln(1.0 + 100.0)
    return normalized.toFloat().coerceIn(0f, 1f)
}
