package com.example.ui.components

import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.size
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.clipPath
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.AnimationMode
import com.example.ui.theme.JetBrainsMonoFontFamily
import com.example.ui.theme.LocalNeonExtras
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.roundToInt
import kotlin.math.sin

/**
 * 1. Morphing Blob — Smooth, organic liquid morphing where edges undulate fluidly.
 * Best for: App scanning, installed apps loading, and background inspection states.
 */
@Composable
fun MorphingBlobLoader(
    modifier: Modifier = Modifier,
    size: Dp = 44.dp,
    primaryColor: Color = LocalNeonExtras.current.primaryGlow,
    secondaryColor: Color = LocalNeonExtras.current.secondaryGlow
) {
    val animate = LocalNeonExtras.current.animationMode != AnimationMode.MINIMAL
    val phase = if (animate) {
        val transition = rememberInfiniteTransition(label = "morph_blob")
        transition.animateFloat(
            initialValue = 0f,
            targetValue = (2.0 * PI).toFloat(),
            animationSpec = infiniteRepeatable(
                animation = tween(durationMillis = 2600, easing = LinearEasing),
                repeatMode = RepeatMode.Restart
            ),
            label = "morph_phase"
        ).value
    } else {
        0.4f
    }

    Canvas(modifier = modifier.size(size)) {
        val cx = this.size.width / 2f
        val cy = this.size.height / 2f
        val baseR = this.size.minDimension * 0.34f
        val steps = 60

        // Soft outer undulating halo
        val outerPath = buildHarmonicBlobPath(cx, cy, baseR * 1.24f, lobes = 5, amp = 0.14f, phase = -phase)
        drawPath(
            path = outerPath,
            brush = Brush.radialGradient(
                colors = listOf(secondaryColor.copy(alpha = 0.28f), Color.Transparent),
                center = Offset(cx, cy),
                radius = baseR * 1.5f
            )
        )

        // Middle translucent ghost layer
        val midPath = buildHarmonicBlobPath(cx, cy, baseR * 1.07f, lobes = 6, amp = 0.11f, phase = phase + 0.9f, steps = steps)
        drawPath(
            path = midPath,
            brush = Brush.linearGradient(
                colors = listOf(primaryColor.copy(alpha = 0.42f), secondaryColor.copy(alpha = 0.35f))
            )
        )

        // Main glossy liquid blob core
        val corePath = buildHarmonicBlobPath(cx, cy, baseR, lobes = 7, amp = 0.12f, phase = phase, steps = steps)
        drawPath(
            path = corePath,
            brush = Brush.linearGradient(
                colors = listOf(primaryColor, secondaryColor),
                start = Offset(cx - baseR, cy - baseR),
                end = Offset(cx + baseR, cy + baseR)
            )
        )
        drawPath(
            path = corePath,
            color = Color.White.copy(alpha = 0.42f),
            style = Stroke(width = 1.2.dp.toPx())
        )
    }
}

/**
 * 2. Pulsing / Expanding Ripple — Concentric circular wave rings radiating smoothly outward.
 * Best for: Root / permission checks, refresh states, and quick inline loaders.
 */
@Composable
fun PulsingRippleLoader(
    modifier: Modifier = Modifier,
    size: Dp = 44.dp,
    primaryColor: Color = LocalNeonExtras.current.primaryGlow,
    secondaryColor: Color = LocalNeonExtras.current.secondaryGlow
) {
    val animate = LocalNeonExtras.current.animationMode != AnimationMode.MINIMAL
    val t = if (animate) {
        val transition = rememberInfiniteTransition(label = "pulsing_ripple")
        transition.animateFloat(
            initialValue = 0f,
            targetValue = 1f,
            animationSpec = infiniteRepeatable(
                animation = tween(durationMillis = 1900, easing = LinearEasing),
                repeatMode = RepeatMode.Restart
            ),
            label = "ripple_t"
        ).value
    } else {
        0.5f
    }

    Canvas(modifier = modifier.size(size)) {
        val center = Offset(this.size.width / 2f, this.size.height / 2f)
        val maxR = this.size.minDimension * 0.48f

        for (i in 0 until 3) {
            val ringPhase = (t + i / 3f) % 1f
            val r = maxR * (0.28f + 0.72f * ringPhase)
            val alpha = (1f - ringPhase) * 0.72f
            drawCircle(
                color = if (i % 2 == 0) primaryColor.copy(alpha = alpha) else secondaryColor.copy(alpha = alpha),
                radius = r,
                center = center,
                style = Stroke(width = (2.2.dp.toPx() * (1f - ringPhase * 0.4f)))
            )
        }

        // Glowing core orb
        val coreR = maxR * (0.28f + 0.05f * sin(t * 2f * PI).toFloat())
        drawCircle(
            brush = Brush.radialGradient(
                colors = listOf(Color.White.copy(alpha = 0.85f), primaryColor, secondaryColor),
                center = Offset(center.x - coreR * 0.25f, center.y - coreR * 0.25f),
                radius = coreR * 1.35f
            ),
            radius = coreR,
            center = center
        )
    }
}

/**
 * 3. Rotating Scalloped / Starburst — Spinning wavy rosette / gear ring.
 * Best for: Global archive / DEX / file processing modal dialogs (indeterminate tasks).
 */
@Composable
fun ScallopedStarburstLoader(
    modifier: Modifier = Modifier,
    size: Dp = 44.dp,
    primaryColor: Color = LocalNeonExtras.current.primaryGlow,
    secondaryColor: Color = LocalNeonExtras.current.secondaryGlow
) {
    val animate = LocalNeonExtras.current.animationMode != AnimationMode.MINIMAL
    val angle = if (animate) {
        val transition = rememberInfiniteTransition(label = "scalloped_spin")
        transition.animateFloat(
            initialValue = 0f,
            targetValue = 360f,
            animationSpec = infiniteRepeatable(
                animation = tween(durationMillis = 2800, easing = LinearEasing),
                repeatMode = RepeatMode.Restart
            ),
            label = "starburst_angle"
        ).value
    } else {
        0f
    }

    val surfaceColor = LocalNeonExtras.current.surfaceElevated
    Canvas(modifier = modifier.size(size)) {
        val cx = this.size.width / 2f
        val cy = this.size.height / 2f
        val outerR = this.size.minDimension * 0.40f
        val innerR = outerR * 0.50f

        rotate(degrees = angle, pivot = Offset(cx, cy)) {
            val rosette = buildHarmonicBlobPath(cx, cy, outerR, lobes = 12, amp = 0.14f, phase = 0f, steps = 96)
            drawPath(
                path = rosette,
                brush = Brush.sweepGradient(
                    colors = listOf(primaryColor, secondaryColor, primaryColor),
                    center = Offset(cx, cy)
                )
            )
            drawPath(
                path = rosette,
                color = Color.White.copy(alpha = 0.32f),
                style = Stroke(width = 1.dp.toPx())
            )
            val hole = buildHarmonicBlobPath(cx, cy, innerR, lobes = 12, amp = 0.08f, phase = (PI / 12.0).toFloat(), steps = 72)
            drawPath(path = hole, color = surfaceColor)
        }
    }
}

/**
 * 4. Liquid Wave Fill — Rising animated wave inside a circular progress boundary.
 * Best for: AntiSplit merge progress card & determinate task progress dialogs.
 */
@Composable
fun LiquidWaveFillLoader(
    progress: Float,
    modifier: Modifier = Modifier,
    size: Dp = 50.dp,
    primaryColor: Color = LocalNeonExtras.current.primaryGlow,
    secondaryColor: Color = LocalNeonExtras.current.secondaryGlow,
    showPercentage: Boolean = true
) {
    val clamped = progress.coerceIn(0f, 1f)
    val animate = LocalNeonExtras.current.animationMode != AnimationMode.MINIMAL
    val wavePhase = if (animate) {
        val transition = rememberInfiniteTransition(label = "liquid_wave")
        transition.animateFloat(
            initialValue = 0f,
            targetValue = (2.0 * PI).toFloat(),
            animationSpec = infiniteRepeatable(
                animation = tween(durationMillis = 1600, easing = LinearEasing),
                repeatMode = RepeatMode.Restart
            ),
            label = "wave_phase"
        ).value
    } else {
        0f
    }

    val textColor = LocalNeonExtras.current.textPrimary
    val borderColor = LocalNeonExtras.current.border

    Box(
        contentAlignment = Alignment.Center,
        modifier = modifier.size(size)
    ) {
        Canvas(modifier = Modifier.fillMaxSize()) {
            val w = this.size.width
            val h = this.size.height
            val stroke = 3.2.dp.toPx()
            val radius = (this.size.minDimension - stroke) / 2f
            val center = Offset(w / 2f, h / 2f)

            val innerClip = Path().apply {
                addOval(
                    androidx.compose.ui.geometry.Rect(
                        left = center.x - radius,
                        top = center.y - radius,
                        right = center.x + radius,
                        bottom = center.y + radius
                    )
                )
            }

            clipPath(innerClip) {
                // Soft dark glass cavity
                drawRect(color = primaryColor.copy(alpha = 0.08f))

                val waterLevel = (center.y + radius) - (radius * 2f * clamped.coerceAtLeast(0.18f))
                val waveAmp = 3.2.dp.toPx()

                // Back secondary wave
                val backWave = Path().apply {
                    moveTo(0f, h)
                    var x = 0f
                    while (x <= w + 4f) {
                        val norm = (x / w) * 2f * PI.toFloat()
                        val y = waterLevel - 1.5.dp.toPx() + sin(norm * 1.4f - wavePhase) * (waveAmp * 0.85f)
                        lineTo(x, y)
                        x += 4f
                    }
                    lineTo(w, h)
                    close()
                }
                drawPath(
                    path = backWave,
                    color = secondaryColor.copy(alpha = 0.50f)
                )

                // Front primary glossy wave
                val frontWave = Path().apply {
                    moveTo(0f, h)
                    var x = 0f
                    while (x <= w + 4f) {
                        val norm = (x / w) * 2f * PI.toFloat()
                        val y = waterLevel + sin(norm * 1.5f + wavePhase) * waveAmp
                        lineTo(x, y)
                        x += 4f
                    }
                    lineTo(w, h)
                    close()
                }
                drawPath(
                    path = frontWave,
                    brush = Brush.verticalGradient(
                        colors = listOf(primaryColor.copy(alpha = 0.92f), secondaryColor.copy(alpha = 0.88f)),
                        startY = waterLevel - waveAmp,
                        endY = h
                    )
                )

                // Delicate floating droplet highlights
                val dropY = waterLevel - waveAmp * 1.7f - (sin(wavePhase) * 2.dp.toPx())
                drawCircle(
                    color = Color.White.copy(alpha = 0.65f),
                    radius = 1.6.dp.toPx(),
                    center = Offset(center.x + radius * 0.25f, dropY)
                )
            }

            // Track ring
            drawCircle(
                color = borderColor.copy(alpha = 0.55f),
                radius = radius,
                center = center,
                style = Stroke(width = stroke)
            )
            // Active sweep arc
            drawArc(
                brush = Brush.sweepGradient(
                    colors = listOf(primaryColor, secondaryColor, primaryColor),
                    center = center
                ),
                startAngle = -90f,
                sweepAngle = (clamped * 360f).coerceIn(28f, 360f),
                useCenter = false,
                topLeft = Offset(stroke / 2f, stroke / 2f),
                size = Size(w - stroke, h - stroke),
                style = Stroke(width = stroke, cap = StrokeCap.Round)
            )
        }

        if (showPercentage) {
            Text(
                text = "${(clamped * 100f).roundToInt()}%",
                fontFamily = JetBrainsMonoFontFamily,
                fontSize = 10.sp,
                fontWeight = FontWeight.ExtraBold,
                color = textColor
            )
        }
    }
}

private fun buildHarmonicBlobPath(
    cx: Float,
    cy: Float,
    baseRadius: Float,
    lobes: Int,
    amp: Float,
    phase: Float,
    steps: Int = 64
): Path {
    val path = Path()
    for (i in 0..steps) {
        val theta = (i.toFloat() / steps.toFloat()) * 2f * PI.toFloat()
        val mod = 1f + amp * sin(theta * lobes + phase) + (amp * 0.35f) * cos(theta * (lobes - 2) - phase * 1.3f)
        val r = baseRadius * mod
        val x = cx + cos(theta) * r
        val y = cy + sin(theta) * r
        if (i == 0) path.moveTo(x, y) else path.lineTo(x, y)
    }
    path.close()
    return path
}
