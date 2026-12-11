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
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.dp
import com.example.ui.theme.MonoTimecodeStyle
import com.example.ui.theme.StudioTheme
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import java.util.Locale

private val EditorialEaseOut = CubicBezierEasing(0.22f, 1f, 0.36f, 1f)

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
            // Crisp 9:16 Viewfinder Reticle Mark
            Box(
                modifier = Modifier.size(width = 88.dp, height = 128.dp),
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

                    // Top-left bracket
                    drawLine(strokeColor, Offset(left, top), Offset(left + bracketLen, top), strokeW, StrokeCap.Square)
                    drawLine(strokeColor, Offset(left, top), Offset(left, top + bracketLen), strokeW, StrokeCap.Square)

                    // Top-right bracket
                    drawLine(strokeColor, Offset(right, top), Offset(right - bracketLen, top), strokeW, StrokeCap.Square)
                    drawLine(strokeColor, Offset(right, top), Offset(right, top + bracketLen), strokeW, StrokeCap.Square)

                    // Bottom-left bracket
                    drawLine(strokeColor, Offset(left, bottom), Offset(left + bracketLen, bottom), strokeW, StrokeCap.Square)
                    drawLine(strokeColor, Offset(left, bottom), Offset(left, bottom - bracketLen), strokeW, StrokeCap.Square)

                    // Bottom-right bracket
                    drawLine(strokeColor, Offset(right, bottom), Offset(right - bracketLen, bottom), strokeW, StrokeCap.Square)
                    drawLine(strokeColor, Offset(right, bottom), Offset(right, bottom - bracketLen), strokeW, StrokeCap.Square)

                    // Center playhead hairline
                    val midY = size.height / 2f
                    val lineHalf = (size.width * 0.24f) * wordReveal.value
                    drawLine(
                        color = palette.primaryAccent.copy(alpha = wordReveal.value),
                        start = Offset(size.width / 2f - lineHalf, midY),
                        end = Offset(size.width / 2f + lineHalf, midY),
                        strokeWidth = 1.5.dp.toPx(),
                        cap = StrokeCap.Round
                    )
                }

                // Single tally indicator inside frame
                Box(
                    modifier = Modifier
                        .align(Alignment.TopEnd)
                        .size(18.dp)
                        .alpha(wordReveal.value),
                    contentAlignment = Alignment.Center
                ) {
                    Box(
                        modifier = Modifier
                            .size(6.dp)
                            .background(palette.primaryAccent, CircleShape)
                    )
                }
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
