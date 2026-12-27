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
 * Precision vector rendering of WaveLock's Rising Signal-Bar 'W' + Hidden Keyhole mark
 * tuned for the high-contrast neutral Carbon Graphite + Emerald/White aesthetic.
 */
@Composable
fun RisingWLogoMark(
    modifier: Modifier = Modifier,
    progress: Float = 1f,
    keyholeColor: Color = Color(0xFF141418)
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
                    colors = listOf(Color(0xFF52525B), Color(0xFF3F3F46)),
                    startY = topY1,
                    endY = baseY
                )
            )
        }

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
                    colors = listOf(Color(0xFF10B981), Color(0xFF059669)),
                    startY = peakY,
                    endY = baseY
                )
            )
        }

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
                    colors = listOf(Color(0xFF34D399), Color(0xFF14B8A6)),
                    startY = peakY,
                    endY = baseY
                )
            )
        }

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
                    colors = listOf(Color.White, Color(0xFFE4E4E7)),
                    startY = topY4,
                    endY = baseY
                )
            )
        }
    }
}

@Composable
fun WaveLockLaunchIntroOverlay(visible: Boolean) {
    AnimatedVisibility(
        visible = visible,
        enter = fadeIn(animationSpec = tween(100)),
        exit = fadeOut(animationSpec = tween(300, easing = FastOutSlowInEasing))
    ) {
        val reveal = remember { Animatable(0f) }
        val textAlpha = remember { Animatable(0f) }

        LaunchedEffect(Unit) {
            reveal.animateTo(
                targetValue = 1f,
                animationSpec = tween(durationMillis = 680, easing = FastOutSlowInEasing)
            )
        }
        LaunchedEffect(Unit) {
            textAlpha.animateTo(
                targetValue = 1f,
                animationSpec = tween(durationMillis = 480, delayMillis = 220, easing = FastOutSlowInEasing)
            )
        }

        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(WaveColors.PureBlack),
            contentAlignment = Alignment.Center
        ) {
            Canvas(modifier = Modifier.size(240.dp)) {
                val r = (size.minDimension / 2f) * (0.65f + 0.35f * reveal.value)
                drawCircle(
                    brush = Brush.radialGradient(
                        colors = listOf(
                            WaveColors.Emerald.copy(alpha = 0.22f * reveal.value),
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
                    keyholeColor = WaveColors.PureBlack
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
                    text = "4G · 5G Smart Signal Lock",
                    color = WaveColors.EmeraldBright,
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
 * High-contrast 4-column animated signal bar visualizer using clear Emerald / Teal / Amber
 * strength colors against clean charcoal tracks.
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
    val barColorPair = when {
        isLocked || clampedBars >= 3 -> WaveColors.Emerald to WaveColors.EmeraldBright
        clampedBars == 2 -> Color(0xFFD97706) to WaveColors.AmberWarn
        else -> Color(0xFFE11D48) to WaveColors.AmberWarn
    }

    Canvas(modifier = modifier.size(width = 50.dp, height = 38.dp)) {
        val barCount = 4
        val gap = 4.5.dp.toPx()
        val barW = (size.width - gap * (barCount - 1)) / barCount
        val corner = CornerRadius(barW * 0.45f, barW * 0.45f)
        val trackColor = Color(0xFF272730)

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
                        0.86f + 0.14f * normalizedWave
                    }
                    (levels[i] * breathe).coerceIn(0f, 1f)
                }
                else -> 0.14f * normalizedWave
            }

            if (activeFill > 0.02f) {
                val drawH = (fullBarH * activeFill).coerceAtLeast(barW * 0.6f)
                val drawTop = size.height - drawH
                val isRealActive = isScanning || levels[i] > 0.2f
                val alpha = when {
                    isScanning -> 0.58f + 0.42f * normalizedWave
                    isRealActive -> 0.88f + 0.12f * normalizedWave
                    else -> 0.22f
                }

                val bottomCol = (if (isScanning) WaveColors.TealAccent else barColorPair.first).copy(alpha = alpha)
                val topCol = (if (isScanning) WaveColors.EmeraldBright else barColorPair.second).copy(alpha = alpha)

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

@Composable
fun AnimatedLockOrb(
    isActive: Boolean,
    isScanning: Boolean,
    modifier: Modifier = Modifier
) {
    val bgColor by animateColorAsState(
        targetValue = if (isActive) WaveColors.SurfaceEmeraldTint else WaveColors.CardSurfaceElevated,
        animationSpec = tween(260),
        label = "orb_bg"
    )
    val borderColor by animateColorAsState(
        targetValue = if (isActive) WaveColors.EmeraldBright else WaveColors.CardBorder,
        animationSpec = tween(260),
        label = "orb_border"
    )
    val iconTint by animateColorAsState(
        targetValue = if (isActive) WaveColors.EmeraldBright else WaveColors.TextSecondary,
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
        modifier = modifier.size(54.dp),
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
                        color = WaveColors.EmeraldBright.copy(alpha = alpha),
                        radius = radius,
                        style = Stroke(width = 1.3.dp.toPx())
                    )
                }
            }
        }

        Box(
            modifier = Modifier
                .size(46.dp)
                .graphicsLayer {
                    scaleX = scale
                    scaleY = scale
                }
                .clip(RoundedCornerShape(14.dp))
                .background(bgColor)
                .border(1.2.dp, borderColor, RoundedCornerShape(14.dp)),
            contentAlignment = Alignment.Center
        ) {
            Icon(
                imageVector = if (isActive) Icons.Rounded.Lock else Icons.Rounded.LockOpen,
                contentDescription = null,
                tint = iconTint,
                modifier = Modifier.size(21.dp)
            )
        }
    }
}

@Composable
fun LiveRfWaveStrip(
    isActive: Boolean,
    isScanning: Boolean,
    signalBars: Int,
    accentColor: Color = WaveColors.EmeraldBright,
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
            isScanning -> 0.86f
            isActive -> 0.76f
            signalBars >= 3 -> 0.62f
            signalBars >= 1 -> 0.46f
            else -> 0.2f
        },
        animationSpec = tween(420),
        label = "rf_amp"
    )

    Canvas(
        modifier = modifier
            .fillMaxWidth()
            .height(20.dp)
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
            val y2 = midY + sin(t * 2.0 * PI * 2.2 - phase * 1.15 + 0.9).toFloat() * maxAmp * 0.68f * envelope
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
                listOf(Color.Transparent, Color(0xFF27272F), Color.Transparent)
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
                    Color(0xFF52525B).copy(alpha = 0.55f),
                    Color(0xFF52525B).copy(alpha = 0.55f),
                    Color.Transparent
                )
            ),
            style = Stroke(width = 1.2.dp.toPx(), cap = StrokeCap.Round)
        )

        drawPath(
            path = primaryPath,
            brush = Brush.horizontalGradient(
                listOf(
                    Color.Transparent,
                    accentColor.copy(alpha = if (isActive || isScanning) 0.9f else 0.65f),
                    Color.White.copy(alpha = if (isActive) 0.85f else 0.45f),
                    accentColor.copy(alpha = if (isActive || isScanning) 0.9f else 0.65f),
                    Color.Transparent
                )
            ),
            style = Stroke(width = 1.6.dp.toPx(), cap = StrokeCap.Round)
        )
    }
}
