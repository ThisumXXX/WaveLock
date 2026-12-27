package com.wavelock.ui

import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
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
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableDoubleStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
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
import kotlinx.coroutines.delay
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.ln
import kotlin.math.sin

/**
 * Classic Pure Black + Deep Dark Blue Live Radial Speedometer Card:
 *  - Sweeps live in real time during multi-stream download testing.
 *  - After finishing, holds the measured result permanently in the Download / Ping / Jitter
 *    stat pills below, then smoothly glides the speedometer needle & center readout back to 0.0!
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
    // Gauge target returns smoothly to 0.0 after test completes while lastResult stays displayed below
    var gaugeTargetMbps by remember { mutableDoubleStateOf(0.0) }

    LaunchedEffect(isTesting, liveMbps, lastResult) {
        if (isTesting) {
            gaugeTargetMbps = liveMbps ?: 0.0
        } else if (lastResult != null) {
            gaugeTargetMbps = lastResult.downloadMbps
            delay(1150L)
            gaugeTargetMbps = 0.0
        } else {
            gaugeTargetMbps = 0.0
        }
    }

    val animatedGaugeMbps by animateFloatAsState(
        targetValue = gaugeTargetMbps.toFloat(),
        animationSpec = if (isTesting) {
            spring(dampingRatio = 0.78f, stiffness = Spring.StiffnessMediumLow)
        } else {
            tween(durationMillis = 850, easing = FastOutSlowInEasing)
        },
        label = "gauge_mbps_anim"
    )

    val targetFraction = if (isTesting && phase == SpeedTestPhase.PINGING) {
        (progress * 0.40f).coerceIn(0.04f, 0.22f)
    } else {
        mapMbpsToGaugeFraction(gaugeTargetMbps)
    }

    val animatedFraction by animateFloatAsState(
        targetValue = targetFraction,
        animationSpec = if (isTesting) {
            spring(dampingRatio = 0.75f, stiffness = Spring.StiffnessLow)
        } else {
            tween(durationMillis = 850, easing = FastOutSlowInEasing)
        },
        label = "speed_gauge_sweep"
    )

    val displayedPing = if (isTesting) livePingMs else lastResult?.pingMs
    val displayedJitter = if (isTesting) liveJitterMs else lastResult?.jitterMs
    val chartSamples = if (isTesting) liveSamples else lastResult?.samples.orEmpty()
    val recordedMbps = lastResult?.downloadMbps

    val speedGrade = when {
        isTesting && phase == SpeedTestPhase.PINGING -> "Measuring Ping..."
        isTesting -> "Testing Live Download..."
        lastResult == null -> "Tap below to measure live speed"
        (recordedMbps ?: 0.0) >= 35.0 -> "Ultra Fast · 4K & Gaming"
        (recordedMbps ?: 0.0) >= 15.0 -> "Fast · HD Stream Ready"
        (recordedMbps ?: 0.0) >= 6.0 -> "Good · Smooth Browsing"
        else -> "Slow · Try another band"
    }

    Column(
        modifier = modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(22.dp))
            .background(
                Brush.verticalGradient(
                    listOf(Color(0xFF0B162C), Color(0xFF060B16))
                )
            )
            .border(
                width = 1.dp,
                color = if (isTesting) WaveColors.BorderSelectedBlue.copy(alpha = 0.75f) else WaveColors.CardBorder,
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
                        .background(WaveColors.SurfaceSelectedBlue)
                        .border(1.dp, WaveColors.BorderSelectedBlue.copy(alpha = 0.45f), RoundedCornerShape(9.dp)),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Speed,
                        contentDescription = null,
                        tint = WaveColors.AccentBlue,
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
                        color = if (isTesting) WaveColors.AccentBlue else WaveColors.TextSecondary,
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
                        color = WaveColors.AccentBlue,
                        fontSize = 11.sp,
                        fontWeight = FontWeight.SemiBold
                    )
                }
            }
        }

        // Radial 240° Dark-Blue Speedometer Gauge
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(176.dp),
            contentAlignment = Alignment.Center
        ) {
            Canvas(modifier = Modifier.size(214.dp)) {
                val strokeWidth = 14.dp.toPx()
                val pad = strokeWidth + 10.dp.toPx()
                val arcSize = Size(size.width - pad * 2, size.height - pad * 2)
                val topLeft = Offset(pad, pad)
                val startAngle = 150f
                val totalSweep = 240f
                val center = Offset(size.width / 2f, size.height / 2f)
                val outerR = (arcSize.width / 2f) + 12.dp.toPx()

                val tickCount = 24
                for (i in 0..tickCount) {
                    val frac = i.toFloat() / tickCount.toFloat()
                    val angleRad = Math.toRadians((startAngle + totalSweep * frac).toDouble())
                    val isMajor = i % 4 == 0
                    val rStart = outerR - if (isMajor) 5.dp.toPx() else 2.5.dp.toPx()
                    val rEnd = outerR + if (isMajor) 2.dp.toPx() else 0.5.dp.toPx()
                    val tickActive = frac <= animatedFraction && animatedFraction > 0.01f
                    drawLine(
                        color = when {
                            tickActive -> WaveColors.AccentBlue.copy(alpha = 0.9f)
                            isMajor -> Color(0xFF1F355C)
                            else -> Color(0xFF13223B)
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

                // Background dark-blue gauge track
                drawArc(
                    color = Color(0xFF101D35),
                    startAngle = startAngle,
                    sweepAngle = totalSweep,
                    useCenter = false,
                    topLeft = topLeft,
                    size = arcSize,
                    style = Stroke(width = strokeWidth, cap = StrokeCap.Round)
                )

                val activeSweep = (totalSweep * animatedFraction).coerceIn(0f, totalSweep)
                if (activeSweep > 1.0f) {
                    val arcBrush = Brush.horizontalGradient(
                        colors = listOf(
                            Color(0xFF1E3A8A),
                            Color(0xFF1D4ED8),
                            Color(0xFF3B82F6),
                            Color(0xFF60A5FA)
                        )
                    )
                    drawArc(
                        color = WaveColors.PrimaryBlue.copy(alpha = 0.28f),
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

            // Center Digital Readout (returns smoothly to 0.0 when finished)
            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                modifier = Modifier.padding(top = 14.dp)
            ) {
                Text(
                    text = "%.1f".format(animatedGaugeMbps.coerceAtLeast(0f)),
                    color = WaveColors.TextPrimary,
                    fontSize = 36.sp,
                    fontWeight = FontWeight.ExtraBold,
                    letterSpacing = (-1.0).sp
                )
                Text(
                    text = "Mbps",
                    color = WaveColors.AccentBlue,
                    fontSize = 12.sp,
                    fontWeight = FontWeight.SemiBold
                )
                Spacer(Modifier.height(6.dp))
                if (chartSamples.size >= 2) {
                    SpeedSparkline(
                        samples = chartSamples,
                        modifier = Modifier
                            .width(96.dp)
                            .height(22.dp)
                    )
                } else {
                    Text(
                        text = if (isTesting) "${(progress * 100).toInt()}%" else "Ready",
                        color = WaveColors.TextMuted,
                        fontSize = 11.sp,
                        fontWeight = FontWeight.Medium
                    )
                }
            }
        }

        // 3 Permanent Result Pills (keeps measured Download / Ping / Jitter cleanly even after gauge resets to 0.0)
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            SpeedStatPill(
                label = "Download",
                value = when {
                    isTesting && liveMbps != null -> "${"%.1f".format(liveMbps)} Mbps"
                    recordedMbps != null -> "${"%.1f".format(recordedMbps)} Mbps"
                    else -> "--"
                },
                valueColor = WaveColors.AccentBlue,
                modifier = Modifier.weight(1f)
            )
            SpeedStatPill(
                label = "Ping",
                value = displayedPing?.let { "$it ms" } ?: "--",
                valueColor = WaveColors.TextPrimary,
                modifier = Modifier.weight(1f)
            )
            SpeedStatPill(
                label = "Jitter",
                value = displayedJitter?.let { "$it ms" } ?: "--",
                valueColor = WaveColors.TextPrimary,
                modifier = Modifier.weight(1f)
            )
        }

        // Classic Dark-Blue Action Button
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .height(44.dp)
                .clip(RoundedCornerShape(12.dp))
                .background(if (isTesting) WaveColors.SurfaceSelectedBlue else WaveColors.PrimaryBlue)
                .border(
                    width = 1.dp,
                    color = if (isTesting) WaveColors.BorderSelectedBlue.copy(alpha = 0.6f) else Color.Transparent,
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
                tint = Color.White,
                modifier = Modifier.size(18.dp)
            )
            Spacer(Modifier.width(7.dp))
            Text(
                text = when {
                    isTesting -> "Testing · ${(progress * 100).toInt()}%"
                    lastResult != null -> "Test Speed Again"
                    else -> "Start Speed Test"
                },
                color = Color.White,
                fontSize = 13.sp,
                fontWeight = FontWeight.SemiBold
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
                listOf(WaveColors.PrimaryBlue, WaveColors.AccentBlue)
            ),
            style = Stroke(width = 2.dp.toPx(), cap = StrokeCap.Round)
        )
    }
}

internal fun mapMbpsToGaugeFraction(mbps: Double): Float {
    if (mbps <= 0.0) return 0f
    val normalized = ln(1.0 + mbps) / ln(1.0 + 100.0)
    return normalized.toFloat().coerceIn(0f, 1f)
}
