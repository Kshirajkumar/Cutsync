package com.example.ui.components

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.example.ui.theme.MonoTimecodeStyle
import com.example.ui.theme.StudioTheme
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import java.util.Locale

private val EditorialEaseOut = CubicBezierEasing(0.22f, 1f, 0.36f, 1f)

@Composable
fun CutSyncLogoMark(
    size: Dp = 28.dp,
    modifier: Modifier = Modifier,
) {
    val palette = StudioTheme.colors
    Canvas(modifier = modifier.size(size)) {
        val w = this.size.width
        val h = this.size.height
        val strokeW = (w * 0.105f).coerceAtLeast(1.8f)

        // Vertical 9:16 cinema frame bounds inside square
        val frameW = w * 0.56f
        val frameH = h * 0.86f
        val left = (w - frameW) / 2f
        val top = (h - frameH) / 2f
        val radius = CornerRadius(w * 0.11f, w * 0.11f)

        drawRoundRect(
            color = palette.textPrimary,
            topLeft = Offset(left, top),
            size = Size(frameW, frameH),
            cornerRadius = radius,
            style = Stroke(width = strokeW)
        )

        // Diagonal razor sync cut across the frame
        val cutPath = Path().apply {
            moveTo(left - w * 0.12f, top + frameH * 0.34f)
            lineTo(left + frameW + w * 0.12f, top + frameH * 0.72f)
        }
        drawPath(
            path = cutPath,
            color = palette.background,
            style = Stroke(width = strokeW * 1.9f, cap = StrokeCap.Round)
        )
        drawLine(
            color = palette.textPrimary,
            start = Offset(left - w * 0.08f, top + frameH * 0.34f),
            end = Offset(left + frameW + w * 0.08f, top + frameH * 0.72f),
            strokeWidth = strokeW,
            cap = StrokeCap.Round
        )

        // Precision vermilion tally dot in top-right quadrant
        drawCircle(
            color = palette.primaryAccent,
            radius = (w * 0.09f).coerceAtLeast(2f),
            center = Offset(left + frameW * 0.72f, top + frameH * 0.24f)
        )
    }
}

@Composable
fun CinemaLaunchOverlay(
    onFinished: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val palette = StudioTheme.colors
    val frameReveal = remember { Animatable(0f) }
    val wordReveal = remember { Animatable(0f) }
    val timecodeFrames = remember { Animatable(0f) }
    val curtainExit = remember { Animatable(0f) }

    LaunchedEffect(Unit) {
        launch {
            frameReveal.animateTo(
                targetValue = 1f,
                animationSpec = tween(durationMillis = 520, easing = EditorialEaseOut)
            )
        }
        launch {
            delay(120L)
            wordReveal.animateTo(
                targetValue = 1f,
                animationSpec = tween(durationMillis = 440, easing = EditorialEaseOut)
            )
        }
        launch {
            timecodeFrames.animateTo(
                targetValue = 24f,
                animationSpec = tween(durationMillis = 760, easing = EditorialEaseOut)
            )
        }
        delay(860L)
        curtainExit.animateTo(
            targetValue = 1f,
            animationSpec = tween(durationMillis = 320, easing = EditorialEaseOut)
        )
        onFinished()
    }

    val exitAlpha = 1f - curtainExit.value
    val exitScale = 1f + (curtainExit.value * 0.025f)
    val frameCount = timecodeFrames.value.toInt().coerceIn(0, 24)

    Box(
        modifier = modifier
            .fillMaxSize()
            .graphicsLayer {
                alpha = exitAlpha
                scaleX = exitScale
                scaleY = exitScale
            }
            .background(palette.background)
            .clickable(
                interactionSource = remember { MutableInteractionSource() },
                indication = null,
                onClick = onFinished
            ),
        contentAlignment = Alignment.Center
    ) {
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center
        ) {
            // Crisp 9:16 Viewfinder Reticle + Split CutSync Emblem
            Box(
                modifier = Modifier.size(width = 96.dp, height = 128.dp),
                contentAlignment = Alignment.Center
            ) {
                Canvas(modifier = Modifier.fillMaxSize()) {
                    val p = frameReveal.value
                    val inset = (1f - p) * (size.minDimension * 0.18f)
                    val left = inset
                    val top = inset
                    val right = size.width - inset
                    val bottom = size.height - inset
                    val bracketLen = 16.dp.toPx() * p
                    val strokeW = 2.dp.toPx()
                    val strokeColor = palette.textPrimary.copy(alpha = p)

                    drawLine(strokeColor, Offset(left, top), Offset(left + bracketLen, top), strokeW, StrokeCap.Square)
                    drawLine(strokeColor, Offset(left, top), Offset(left, top + bracketLen), strokeW, StrokeCap.Square)
                    drawLine(strokeColor, Offset(right, top), Offset(right - bracketLen, top), strokeW, StrokeCap.Square)
                    drawLine(strokeColor, Offset(right, top), Offset(right, top + bracketLen), strokeW, StrokeCap.Square)
                    drawLine(strokeColor, Offset(left, bottom), Offset(left + bracketLen, bottom), strokeW, StrokeCap.Square)
                    drawLine(strokeColor, Offset(left, bottom), Offset(left, bottom - bracketLen), strokeW, StrokeCap.Square)
                    drawLine(strokeColor, Offset(right, bottom), Offset(right - bracketLen, bottom), strokeW, StrokeCap.Square)
                    drawLine(strokeColor, Offset(right, bottom), Offset(right, bottom - bracketLen), strokeW, StrokeCap.Square)
                }

                CutSyncLogoMark(
                    size = 56.dp,
                    modifier = Modifier.graphicsLayer {
                        val s = 0.85f + (0.15f * wordReveal.value)
                        scaleX = s
                        scaleY = s
                        alpha = wordReveal.value
                    }
                )
            }

            Spacer(modifier = Modifier.height(22.dp))

            Text(
                text = buildAnnotatedString {
                    withStyle(SpanStyle(fontWeight = FontWeight.Bold, color = palette.textPrimary)) {
                        append("Cut")
                    }
                    withStyle(SpanStyle(fontWeight = FontWeight.Normal, color = palette.textSecondary)) {
                        append("Sync")
                    }
                },
                style = MaterialTheme.typography.headlineMedium,
                modifier = Modifier.graphicsLayer {
                    alpha = wordReveal.value
                    translationY = (1f - wordReveal.value) * 14.dp.toPx()
                }
            )

            Spacer(modifier = Modifier.height(6.dp))

            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                modifier = Modifier.alpha(wordReveal.value * 0.85f)
            ) {
                Box(
                    modifier = Modifier
                        .width((28f * wordReveal.value).dp)
                        .height(1.dp)
                        .background(palette.hairline)
                )
                Text(
                    text = String.format(Locale.US, "00:00:%02d", frameCount),
                    style = MonoTimecodeStyle,
                    color = palette.textMuted
                )
                Box(
                    modifier = Modifier
                        .width((28f * wordReveal.value).dp)
                        .height(1.dp)
                        .background(palette.hairline)
                )
            }
        }
    }
}
