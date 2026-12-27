package com.wavelock.ui

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.LockOpen
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.wavelock.ui.theme.WaveColors
import kotlin.math.PI
import kotlin.math.sin

/**
 * Precision vector rendering of WaveLock's Rising Signal-Bar 'W' + Hidden Keyhole
 * mark (Option 1) enhanced with vibrant Royal Cobalt -> Electric Cyan -> White light gradient.
 */
@Composable
fun RisingWLogoMark(
    modifier: Modifier = Modifier,
    progress: Float = 1f,
    keyholeColor: Color = Color(0xFF081226)
) {
    Canvas(modifier = modifier) {
        val w = size.width
        val h = size.height
        val baseY = h * 0.84f

        fun sx(v: Float) = w * (v / 100f)
        fun sy(v: Float) = h * (v / 100f)
        fun lerpY(targetY: Float, p: Float) = baseY + (targetY - baseY) * p

        val p1 = ((progress - 0.00f) / 0.42f).coerceIn(0f, 1f)
        val p2 = ((progress - 0.14f) / 0.44f).coerceIn(0f, 1f)
        val p3 = ((progress - 0.28f) / 0.44f).coerceIn(0f, 1f)
        val pKey = ((progress - 0.44f) / 0.34f).coerceIn(0f, 1f)
        val p4 = ((progress - 0.42f) / 0.50f).coerceIn(0f, 1f)

        // Stroke 1: Leftmost deep indigo-cobalt column
        if (p1 > 0.01f) {
            val topY1 = lerpY(sy(44f), p1)
            val path1 = Path().apply {
                moveTo(sx(8f), topY1)
                lineTo(sx(22.5f), topY1)
                lineTo(sx(36f), baseY)
                lineTo(sx(21.5f), baseY)
                close()
            }
            drawPath(
                path = path1,
                brush = Brush.verticalGradient(
                    colors = listOf(Color(0xFF4F46E5), Color(0xFF1E3A8A)),
                    startY = topY1,
                    endY = baseY
                )
            )
        }

        // Stroke 2: Inner-left royal-blue rising leg
        if (p2 > 0.01f) {
            val peakY = lerpY(sy(31f), p2)
            val archInnerY = lerpY(sy(58f), p2)
            val path2 = Path().apply {
                moveTo(sx(21.5f), baseY)
                lineTo(sx(41.5f), peakY)
                lineTo(sx(50f), peakY)
                lineTo(sx(50f), archInnerY)
                lineTo(sx(36f), baseY)
                close()
            }
            drawPath(
                path = path2,
                brush = Brush.verticalGradient(
                    colors = listOf(Color(0xFF3B82F6), Color(0xFF1D4ED8)),
                    startY = peakY,
                    endY = baseY
                )
            )
        }

        // Stroke 3: Inner-right electric-cyan descending leg
        if (p3 > 0.01f) {
            val peakY = lerpY(sy(31f), p3)
            val archInnerY = lerpY(sy(58f), p3)
            val path3 = Path().apply {
                moveTo(sx(50f), peakY)
                lineTo(sx(58.5f), peakY)
                lineTo(sx(78.5f), baseY)
                lineTo(sx(64f), baseY)
                lineTo(sx(50f), archInnerY)
                close()
            }
            drawPath(
                path = path3,
                brush = Brush.verticalGradient(
                    colors = listOf(Color(0xFF22D3EE), Color(0xFF0284C7)),
                    startY = peakY,
                    endY = baseY
                )
            )
        }

        // Hidden Keyhole Cutout at center peak of the 'W'
        if (pKey > 0.05f) {
            val kr = sx(5.6f) * pKey
            val cx = sx(50f)
            val cy = sy(46.5f)
            drawCircle(
                color = keyholeColor,
                radius = kr,
                center = Offset(cx, cy)
            )
            val slotW = sx(4.8f) * pKey
            drawRect(
                color = keyholeColor,
                topLeft = Offset(cx - slotW / 2f, cy),
                size = Size(slotW, sy(15f) * pKey)
            )
        }

        // Stroke 4: Tallest rightmost rising signal bar (luminous pure white)
        if (p4 > 0.01f) {
            val topY4 = lerpY(sy(15f), p4)
            val path4 = Path().apply {
                moveTo(sx(64f), baseY)
                lineTo(sx(80.5f), topY4)
                lineTo(sx(95f), topY4)
                lineTo(sx(78.5f), baseY)
                close()
            }
            drawPath(
                path = path4,
                brush = Brush.verticalGradient(
                    colors = listOf(Color.White, Color(0xFFE0F2FE)),
                    startY = topY4,
                    endY = baseY
                )
            )
        }
    }
}

/**
 * Calm ~1.0s executive launch animation revealing the 4 ascending signal-bar strokes
 * of the Rising 'W' + Keyhole emblem over a luminous cyan-indigo aurora halo.
 */
@Composable
fun WaveLockLaunchIntroOverlay(visible: Boolean) {
    AnimatedVisibility(
        visible = visible,
        enter = fadeIn(animationSpec = tween(100)),
        exit = fadeOut(animationSpec = tween(320, easing = FastOutSlowInEasing))
    ) {
        val reveal = remember { Animatable(0f) }
        val textAlpha = remember { Animatable(0f) }

        LaunchedEffect(Unit) {
            reveal.animateTo(
                targetValue = 1f,
                animationSpec = tween(durationMillis = 700, easing = FastOutSlowInEasing)
            )
        }
        LaunchedEffect(Unit) {
            textAlpha.animateTo(
                targetValue = 1f,
                animationSpec = tween(durationMillis = 500, delayMillis = 240, easing = FastOutSlowInEasing)
            )
        }

        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(
                    Brush.verticalGradient(
                        listOf(Color(0xFF08142C), WaveColors.PureBlack)
                    )
                ),
            contentAlignment = Alignment.Center
        ) {
            Canvas(modifier = Modifier.size(250.dp)) {
                val r = (size.minDimension / 2f) * (0.65f + 0.35f * reveal.value)
                drawCircle(
                    brush = Brush.radialGradient(
                        colors = listOf(
                            WaveColors.ElectricCyan.copy(alpha = 0.24f * reveal.value),
                            WaveColors.PrimaryIndigo.copy(alpha = 0.16f * reveal.value),
                            Color.Transparent
                        ),
                        center = center,
                        radius = r.coerceAtLeast(1f)
                    ),
                    radius = r
                )
            }

            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.Center
            ) {
                RisingWLogoMark(
                    modifier = Modifier.size(94.dp),
                    progress = reveal.value,
                    keyholeColor = Color(0xFF060E1F)
                )
                Spacer(Modifier.height(16.dp))
                Text(
                    text = "WaveLock",
                    color = WaveColors.TextPrimary,
                    fontSize = 22.sp,
                    fontWeight = FontWeight.Bold,
                    letterSpacing = 0.3.sp,
                    modifier = Modifier.graphicsLayer {
                        alpha = textAlpha.value
                        translationY = (1f - textAlpha.value) * 10f
                    }
                )
                Spacer(Modifier.height(4.dp))
                Text(
                    text = "4G · 5G Smart Band Lock",
                    color = WaveColors.ElectricCyan.copy(alpha = 0.85f),
                    fontSize = 12.sp,
                    fontWeight = FontWeight.Medium,
                    modifier = Modifier.graphicsLayer {
                        alpha = textAlpha.value
                    }
                )
            }
        }
    }
}

/**
 * Auto-animated 4-column live signal bar visualizer rendered purely inside Canvas
 * with vibrant Cobalt -> Electric Cyan -> Aurora Emerald luminous bars.
 */
@Composable
fun AnimatedSignalBarsMeter(
    bars: Int,
    isScanning: Boolean,
    isLocked: Boolean,
    modifier: Modifier = Modifier
) {
    val clampedBars = bars.coerceIn(0, 4)

    val level0 by animateFloatAsState(
        targetValue = if (clampedBars >= 1) 1f else 0f,
        animationSpec = spring(dampingRatio = 0.72f, stiffness = Spring.StiffnessMediumLow),
        label = "bar0"
    )
    val level1 by animateFloatAsState(
        targetValue = if (clampedBars >= 2) 1f else 0f,
        animationSpec = spring(dampingRatio = 0.72f, stiffness = Spring.StiffnessLow),
        label = "bar1"
    )
    val level2 by animateFloatAsState(
        targetValue = if (clampedBars >= 3) 1f else 0f,
        animationSpec = spring(dampingRatio = 0.74f, stiffness = Spring.StiffnessLow),
        label = "bar2"
    )
    val level3 by animateFloatAsState(
        targetValue = if (clampedBars >= 4) 1f else 0f,
        animationSpec = spring(dampingRatio = 0.75f, stiffness = Spring.StiffnessLow),
        label = "bar3"
    )

    val infinite = rememberInfiniteTransition(label = "signal_bars_wave")
    val wavePhase by infinite.animateFloat(
        initialValue = 0f,
        targetValue = (2.0 * PI).toFloat(),
        animationSpec = infiniteRepeatable(
            animation = tween(
                durationMillis = if (isScanning) 1100 else 2100,
                easing = LinearEasing
            ),
            repeatMode = RepeatMode.Restart
        ),
        label = "wave_phase"
    )

    val levels = listOf(level0, level1, level2, level3)
    val maxHeightFractions = listOf(0.36f, 0.56f, 0.78f, 1.0f)
    val barGradients = listOf(
        Color(0xFF4F46E5) to Color(0xFF3B82F6),
        Color(0xFF2563EB) to Color(0xFF0EA5E9),
        Color(0xFF0284C7) to Color(0xFF22D3EE),
        Color(0xFF10B981) to Color(0xFFA7F3D0)
    )

    Canvas(modifier = modifier.size(width = 52.dp, height = 40.dp)) {
        val barCount = 4
        val gap = 4.5.dp.toPx()
        val barW = (size.width - gap * (barCount - 1)) / barCount
        val corner = CornerRadius(barW * 0.45f, barW * 0.45f)
        val trackColor = Color(0xFF152645)

        for (i in 0 until barCount) {
            val left = i * (barW + gap)
            val fullBarH = size.height * maxHeightFractions[i]
            val trackTop = size.height - fullBarH

            drawRoundRect(
                color = trackColor,
                topLeft = Offset(left, trackTop),
                size = Size(barW, fullBarH),
                cornerRadius = corner
            )

            val waveSine = sin(wavePhase - i * 0.85f)
            val normalizedWave = (waveSine + 1f) * 0.5f

            val activeFill = when {
                isScanning -> (0.28f + 0.72f * normalizedWave)
                levels[i] > 0.02f -> {
                    val breathe = if (isLocked) {
                        0.92f + 0.08f * sin(wavePhase)
                    } else {
                        0.84f + 0.16f * normalizedWave
                    }
                    (levels[i] * breathe).coerceIn(0f, 1f)
                }
                else -> 0.18f * normalizedWave
            }

            if (activeFill > 0.02f) {
                val drawH = (fullBarH * activeFill).coerceAtLeast(barW * 0.6f)
                val drawTop = size.height - drawH
                val isRealActive = isScanning || levels[i] > 0.2f
                val alpha = when {
                    isScanning -> 0.58f + 0.42f * normalizedWave
                    isRealActive -> 0.88f + 0.12f * normalizedWave
                    else -> 0.24f
                }

                val isHighestActive = !isScanning && i == (clampedBars - 1) && clampedBars > 0
                val bottomCol = barGradients[i].first.copy(alpha = alpha)
                val topCol = (if (isHighestActive) Color(0xFFF0FDFA) else barGradients[i].second)
                    .copy(alpha = alpha)

                if (isRealActive) {
                    drawRoundRect(
                        color = WaveColors.ElectricCyan.copy(alpha = 0.18f * alpha),
                        topLeft = Offset(left - 1.2.dp.toPx(), drawTop - 1.2.dp.toPx()),
                        size = Size(barW + 2.4.dp.toPx(), drawH + 2.4.dp.toPx()),
                        cornerRadius = corner
                    )
                }

                drawRoundRect(
                    brush = Brush.verticalGradient(
                        colors = listOf(topCol, bottomCol),
                        startY = drawTop,
                        endY = size.height
                    ),
                    topLeft = Offset(left, drawTop),
                    size = Size(barW, drawH),
                    cornerRadius = corner
                )
            }
        }
    }
}

/**
 * Luminous lock orb with electric-cyan/emerald expanding concentric radar rings when Locked or Scanning.
 */
@Composable
fun AnimatedLockOrb(
    isActive: Boolean,
    isScanning: Boolean,
    modifier: Modifier = Modifier
) {
    val bgColor by animateColorAsState(
        targetValue = if (isActive) Color(0xFF0E2F44) else Color(0xFF101D38),
        animationSpec = tween(260),
        label = "orb_bg"
    )
    val borderColor by animateColorAsState(
        targetValue = if (isActive) WaveColors.ElectricCyan else Color(0xFF233A63),
        animationSpec = tween(260),
        label = "orb_border"
    )
    val iconTint by animateColorAsState(
        targetValue = if (isActive) WaveColors.ElectricCyan else WaveColors.AccentBlue,
        animationSpec = tween(260),
        label = "orb_tint"
    )
    val scale by animateFloatAsState(
        targetValue = if (isActive) 1.02f else 0.96f,
        animationSpec = spring(dampingRatio = 0.58f, stiffness = Spring.StiffnessMedium),
        label = "orb_scale"
    )

    val pulse = rememberInfiniteTransition(label = "lock_radar")
    val ringProgress by pulse.animateFloat(
        initialValue = 0f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = if (isScanning) 1350 else 2300, easing = LinearEasing),
            repeatMode = RepeatMode.Restart
        ),
        label = "ring_progress"
    )

    Box(
        modifier = modifier.size(56.dp),
        contentAlignment = Alignment.Center
    ) {
        if (isActive || isScanning) {
            Canvas(modifier = Modifier.fillMaxSize()) {
                val baseR = size.minDimension * 0.42f
                val maxExpand = size.minDimension * 0.15f
                for (ring in 0..1) {
                    val p = (ringProgress + ring * 0.5f) % 1f
                    val alpha = (1f - p) * 0.42f
                    val radius = baseR + maxExpand * p
                    drawCircle(
                        color = WaveColors.ElectricCyan.copy(alpha = alpha),
                        radius = radius,
                        style = Stroke(width = 1.3.dp.toPx())
                    )
                }
            }
        }

        Box(
            modifier = Modifier
                .size(48.dp)
                .graphicsLayer {
                    scaleX = scale
                    scaleY = scale
                }
                .clip(RoundedCornerShape(15.dp))
                .background(bgColor)
                .border(1.2.dp, borderColor, RoundedCornerShape(15.dp)),
            contentAlignment = Alignment.Center
        ) {
            Icon(
                imageVector = if (isActive) Icons.Rounded.Lock else Icons.Rounded.LockOpen,
                contentDescription = null,
                tint = iconTint,
                modifier = Modifier.size(22.dp)
            )
        }
    }
}

/**
 * Dual-harmonic luminous RF aurora wave strip rendered purely in Canvas with edge tapering.
 */
@Composable
fun LiveRfWaveStrip(
    isActive: Boolean,
    isScanning: Boolean,
    signalBars: Int,
    modifier: Modifier = Modifier
) {
    val infinite = rememberInfiniteTransition(label = "rf_wave_strip")
    val phase by infinite.animateFloat(
        initialValue = 0f,
        targetValue = (2.0 * PI).toFloat(),
        animationSpec = infiniteRepeatable(
            animation = tween(
                durationMillis = when {
                    isScanning -> 1250
                    isActive -> 2600
                    else -> 3400
                },
                easing = LinearEasing
            ),
            repeatMode = RepeatMode.Restart
        ),
        label = "rf_phase"
    )

    val ampFactor by animateFloatAsState(
        targetValue = when {
            isScanning -> 0.88f
            isActive -> 0.78f
            signalBars >= 3 -> 0.65f
            signalBars >= 1 -> 0.48f
            else -> 0.22f
        },
        animationSpec = tween(420),
        label = "rf_amp"
    )

    Canvas(
        modifier = modifier
            .fillMaxWidth()
            .height(24.dp)
    ) {
        val midY = size.height / 2f
        val maxAmp = (size.height * 0.42f) * ampFactor
        val steps = 72
        val dx = size.width / steps

        val secondaryPath = Path()
        val primaryPath = Path()

        for (i in 0..steps) {
            val t = i.toFloat() / steps.toFloat()
            val x = i * dx
            val envelope = sin(t * PI).toFloat()
            val y2 = midY + sin(t * 2.0 * PI * 2.2 - phase * 1.15 + 0.9).toFloat() * maxAmp * 0.72f * envelope
            val y1 = midY + sin(t * 2.0 * PI * 3.0 - phase).toFloat() * maxAmp * envelope

            if (i == 0) {
                secondaryPath.moveTo(x, y2)
                primaryPath.moveTo(x, y1)
            } else {
                secondaryPath.lineTo(x, y2)
                primaryPath.lineTo(x, y1)
            }
        }

        drawLine(
            brush = Brush.horizontalGradient(
                listOf(Color.Transparent, Color(0xFF1D3560), Color.Transparent)
            ),
            start = Offset(0f, midY),
            end = Offset(size.width, midY),
            strokeWidth = 0.8.dp.toPx()
        )

        drawPath(
            path = secondaryPath,
            brush = Brush.horizontalGradient(
                listOf(
                    Color.Transparent,
                    WaveColors.PrimaryIndigo.copy(alpha = 0.52f),
                    WaveColors.PrimaryBlue.copy(alpha = 0.56f),
                    Color.Transparent
                )
            ),
            style = Stroke(width = 1.4.dp.toPx(), cap = StrokeCap.Round)
        )

        drawPath(
            path = primaryPath,
            brush = Brush.horizontalGradient(
                listOf(
                    Color.Transparent,
                    WaveColors.ElectricCyan.copy(alpha = if (isActive || isScanning) 0.92f else 0.65f),
                    Color(0xFF6EE7B7).copy(alpha = if (isActive) 0.95f else 0.55f),
                    WaveColors.AccentBlue.copy(alpha = if (isActive || isScanning) 0.92f else 0.65f),
                    Color.Transparent
                )
            ),
            style = Stroke(width = 1.8.dp.toPx(), cap = StrokeCap.Round)
        )
    }
}
