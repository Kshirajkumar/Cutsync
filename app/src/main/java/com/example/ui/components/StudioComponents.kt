package com.example.ui.components

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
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
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.AutoAwesome
import androidx.compose.material.icons.outlined.Bolt
import androidx.compose.material.icons.outlined.CheckCircle
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.DarkMode
import androidx.compose.material.icons.outlined.ErrorOutline
import androidx.compose.material.icons.outlined.Key
import androidx.compose.material.icons.outlined.LightMode
import androidx.compose.material.icons.outlined.RadioButtonUnchecked
import androidx.compose.material.icons.outlined.Refresh
import androidx.compose.material.icons.outlined.Settings
import androidx.compose.material.icons.outlined.Speed
import androidx.compose.material.icons.outlined.VideoFile
import androidx.compose.material.icons.outlined.WifiOff
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.draw.scale
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.setValue
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.composed
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.core.NetworkCondition
import com.example.model.ErrorKind
import com.example.model.KinSettingsState
import com.example.model.PipelineProgressState
import com.example.model.PipelineStepItem
import com.example.model.RichErrorInfo
import com.example.model.StepStatus
import com.example.ui.theme.MonoTimecodeStyle
import com.example.ui.theme.StudioTheme

fun Modifier.bouncyPress(
    interactionSource: MutableInteractionSource,
    pressedScale: Float = 0.97f,
): Modifier = composed {
    val isPressed by interactionSource.collectIsPressedAsState()
    val scale by animateFloatAsState(
        targetValue = if (isPressed) pressedScale else 1f,
        animationSpec = spring(
            dampingRatio = Spring.DampingRatioNoBouncy,
            stiffness = Spring.StiffnessMedium
        ),
        label = "tactile_scale"
    )
    this.scale(scale)
}

@Composable
fun rememberShimmerBrush(): Brush {
    val palette = StudioTheme.colors
    val transition = rememberInfiniteTransition(label = "shimmer_transition")
    val translateAnim by transition.animateFloat(
        initialValue = 0f,
        targetValue = 1100f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 1200, easing = LinearEasing),
            repeatMode = RepeatMode.Restart
        ),
        label = "shimmer_offset"
    )
    return Brush.linearGradient(
        colors = listOf(
            palette.shimmerBase,
            palette.shimmerHighlight,
            palette.shimmerBase
        ),
        start = Offset(translateAnim - 420f, translateAnim - 420f),
        end = Offset(translateAnim, translateAnim)
    )
}

@Composable
fun ActiveEnginePill(
    kinSettings: KinSettingsState,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val palette = StudioTheme.colors
    val isKin = kinSettings.isUsingOpenRouter
    val activeModel = kinSettings.activeProfile?.selectedModel
    val dotColor = if (isKin) palette.successAccent else palette.textMuted
    val interactionSource = remember { MutableInteractionSource() }

    Surface(
        onClick = onClick,
        color = palette.surface,
        border = BorderStroke(1.dp, palette.hairline),
        shape = RoundedCornerShape(999.dp),
        interactionSource = interactionSource,
        modifier = modifier
            .bouncyPress(interactionSource)
            .testTag("active_engine_pill")
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            Box(
                modifier = Modifier
                    .size(6.dp)
                    .background(dotColor, CircleShape)
            )
            Text(
                text = if (isKin && activeModel != null) {
                    "Kin · ${activeModel.displayName}"
                } else {
                    "CutSync Core AI"
                },
                style = MaterialTheme.typography.labelMedium,
                color = palette.textPrimary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

@Composable
fun StepChecklistProgressCard(
    progressState: PipelineProgressState,
    onSwitchFastFallback: (() -> Unit)? = null,
    onCancel: (() -> Unit)? = null,
    modifier: Modifier = Modifier,
) {
    val palette = StudioTheme.colors
    val animatedOverall by animateFloatAsState(
        targetValue = (progressState.overallPercent / 100f).coerceIn(0f, 1f),
        animationSpec = tween(durationMillis = 260, easing = FastOutSlowInEasing),
        label = "overall_progress"
    )

    Surface(
        color = palette.surface,
        border = BorderStroke(1.dp, palette.hairline),
        shape = RoundedCornerShape(14.dp),
        modifier = modifier.fillMaxWidth()
    ) {
        Column {
            // Header
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 12.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Text(
                            text = "Processing",
                            style = MaterialTheme.typography.titleSmall,
                            color = palette.textPrimary
                        )
                        Text(
                            text = "· ${progressState.activeEngineLabel}",
                            style = MaterialTheme.typography.bodySmall,
                            color = palette.textSecondary,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                    Text(
                        text = "${progressState.overallPercent}% total · ${progressState.elapsedSec}s elapsed",
                        style = MonoTimecodeStyle,
                        color = palette.textMuted
                    )
                }
                if (onCancel != null) {
                    TextButton(
                        onClick = onCancel,
                        modifier = Modifier.testTag("cancel_pipeline_button")
                    ) {
                        Icon(
                            imageVector = Icons.Outlined.Close,
                            contentDescription = "Cancel",
                            tint = palette.textSecondary,
                            modifier = Modifier.size(16.dp)
                        )
                        Spacer(modifier = Modifier.width(4.dp))
                        Text("Cancel", color = palette.textSecondary)
                    }
                }
            }

            LinearProgressIndicator(
                progress = { animatedOverall },
                modifier = Modifier
                    .fillMaxWidth()
                    .height(2.dp),
                color = palette.primaryAccent,
                trackColor = palette.hairline
            )

            // Slow network banner
            AnimatedVisibility(
                visible = progressState.networkCondition == NetworkCondition.SLOW,
                enter = fadeIn() + expandVertically(),
                exit = fadeOut() + shrinkVertically()
            ) {
                Column {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .background(palette.warningAccent.copy(alpha = 0.08f))
                            .padding(horizontal = 16.dp, vertical = 10.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Outlined.Speed,
                            contentDescription = "Slow network",
                            tint = palette.warningAccent,
                            modifier = Modifier.size(18.dp)
                        )
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "Slow connection detected",
                                style = MaterialTheme.typography.labelLarge,
                                color = palette.warningAccent
                            )
                            Text(
                                text = "Still waiting on AI response. You can switch to a faster model.",
                                style = MaterialTheme.typography.bodySmall,
                                color = palette.textSecondary
                            )
                        }
                        if (onSwitchFastFallback != null) {
                            OutlinedButton(
                                onClick = onSwitchFastFallback,
                                shape = RoundedCornerShape(8.dp),
                                border = BorderStroke(1.dp, palette.warningAccent.copy(alpha = 0.5f)),
                                modifier = Modifier.testTag("switch_fast_model_button")
                            ) {
                                Text(
                                    text = "Fast Model",
                                    style = MaterialTheme.typography.labelMedium,
                                    color = palette.warningAccent
                                )
                            }
                        }
                    }
                    HorizontalDivider(color = palette.hairline)
                }
            }

            // Hairlined step rows
            progressState.steps.forEachIndexed { idx, step ->
                StepProgressRow(step = step)
                if (idx < progressState.steps.lastIndex) {
                    HorizontalDivider(
                        color = palette.hairline,
                        modifier = Modifier.padding(horizontal = 16.dp)
                    )
                }
            }
        }
    }
}

@Composable
private fun StepProgressRow(step: PipelineStepItem) {
    val palette = StudioTheme.colors
    val rowBg by animateColorAsState(
        targetValue = when (step.status) {
            StepStatus.IN_PROGRESS -> palette.surfaceAlt.copy(alpha = 0.55f)
            else -> palette.surface
        },
        animationSpec = tween(220),
        label = "step_row_bg"
    )
    val animatedStepFraction by animateFloatAsState(
        targetValue = (step.progressPercent / 100f).coerceIn(0f, 1f),
        animationSpec = tween(220, easing = FastOutSlowInEasing),
        label = "step_fraction"
    )

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .background(rowBg)
            .padding(horizontal = 16.dp, vertical = 12.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            when (step.status) {
                StepStatus.COMPLETED -> Icon(
                    imageVector = Icons.Outlined.CheckCircle,
                    contentDescription = "Completed",
                    tint = palette.successAccent,
                    modifier = Modifier.size(18.dp)
                )
                StepStatus.IN_PROGRESS -> CircularProgressIndicator(
                    modifier = Modifier.size(16.dp),
                    color = palette.primaryAccent,
                    strokeWidth = 2.dp
                )
                StepStatus.FAILED -> Icon(
                    imageVector = Icons.Outlined.ErrorOutline,
                    contentDescription = "Failed",
                    tint = palette.errorAccent,
                    modifier = Modifier.size(18.dp)
                )
                StepStatus.PENDING -> Icon(
                    imageVector = Icons.Outlined.RadioButtonUnchecked,
                    contentDescription = "Pending",
                    tint = palette.textMuted,
                    modifier = Modifier.size(18.dp)
                )
            }

            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = step.title,
                    style = MaterialTheme.typography.titleSmall,
                    color = when (step.status) {
                        StepStatus.PENDING -> palette.textSecondary
                        StepStatus.FAILED -> palette.errorAccent
                        else -> palette.textPrimary
                    },
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = step.subtitle,
                    style = MaterialTheme.typography.bodySmall,
                    color = palette.textMuted,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }

            Text(
                text = "Avg ${step.avgEstimatedSec}s",
                style = MonoTimecodeStyle,
                color = palette.textMuted
            )
        }

        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(start = 28.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            val barColor = when (step.status) {
                StepStatus.COMPLETED -> palette.successAccent
                StepStatus.FAILED -> palette.errorAccent
                StepStatus.IN_PROGRESS -> palette.primaryAccent
                StepStatus.PENDING -> palette.hairline
            }
            LinearProgressIndicator(
                progress = { animatedStepFraction },
                modifier = Modifier
                    .weight(1f)
                    .height(4.dp)
                    .clip(RoundedCornerShape(2.dp)),
                color = barColor,
                trackColor = palette.surfaceAlt,
                strokeCap = StrokeCap.Round
            )
            Text(
                text = "${step.progressPercent}%",
                style = MonoTimecodeStyle,
                color = when (step.status) {
                    StepStatus.COMPLETED -> palette.successAccent
                    StepStatus.IN_PROGRESS -> palette.textPrimary
                    else -> palette.textMuted
                }
            )
            val countdownText = when (step.status) {
                StepStatus.COMPLETED -> "Done"
                StepStatus.FAILED -> "Stopped"
                StepStatus.PENDING -> "~${step.avgEstimatedSec}s"
                StepStatus.IN_PROGRESS -> "~${step.remainingSec}s left"
            }
            Text(
                text = countdownText,
                style = MaterialTheme.typography.labelSmall,
                color = if (step.status == StepStatus.IN_PROGRESS) palette.textSecondary else palette.textMuted
            )
        }
    }
}

@Composable
fun AnalysisSkeletonLoader(modifier: Modifier = Modifier) {
    val palette = StudioTheme.colors
    val brush = rememberShimmerBrush()

    Surface(
        color = palette.surface,
        border = BorderStroke(1.dp, palette.hairline),
        shape = RoundedCornerShape(14.dp),
        modifier = modifier.fillMaxWidth()
    ) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Box(
                modifier = Modifier
                    .fillMaxWidth(0.28f)
                    .height(10.dp)
                    .clip(RoundedCornerShape(4.dp))
                    .background(brush)
            )
            Box(
                modifier = Modifier
                    .fillMaxWidth(0.68f)
                    .height(20.dp)
                    .clip(RoundedCornerShape(6.dp))
                    .background(brush)
            )
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(14.dp)
                    .clip(RoundedCornerShape(4.dp))
                    .background(brush)
            )
            HorizontalDivider(color = palette.hairline)
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                repeat(3) {
                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .height(24.dp)
                            .clip(RoundedCornerShape(4.dp))
                            .background(brush)
                    )
                }
            }
        }
    }
}

@Composable
fun LibrarySkeletonLoader(modifier: Modifier = Modifier) {
    val palette = StudioTheme.colors
    val brush = rememberShimmerBrush()
    Surface(
        color = palette.surface,
        border = BorderStroke(1.dp, palette.hairline),
        shape = RoundedCornerShape(14.dp),
        modifier = modifier.fillMaxWidth()
    ) {
        Column {
            repeat(3) { idx ->
                Column(
                    modifier = Modifier.padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth(0.25f)
                            .height(10.dp)
                            .clip(RoundedCornerShape(4.dp))
                            .background(brush)
                    )
                    Box(
                        modifier = Modifier
                            .fillMaxWidth(0.62f)
                            .height(16.dp)
                            .clip(RoundedCornerShape(5.dp))
                            .background(brush)
                    )
                    Box(
                        modifier = Modifier
                            .fillMaxWidth(0.9f)
                            .height(12.dp)
                            .clip(RoundedCornerShape(4.dp))
                            .background(brush)
                    )
                }
                if (idx < 2) {
                    HorizontalDivider(color = palette.hairline)
                }
            }
        }
    }
}

@kotlin.OptIn(ExperimentalLayoutApi::class)
@Composable
fun ResilientErrorCard(
    errorInfo: RichErrorInfo,
    onRetry: () -> Unit,
    onFastModelRetry: (() -> Unit)? = null,
    onGeminiFallback: (() -> Unit)? = null,
    onPickLocalClip: (() -> Unit)? = null,
    onOpenKinSettings: (() -> Unit)? = null,
    modifier: Modifier = Modifier,
) {
    val palette = StudioTheme.colors
    var cooldownSecondsLeft by androidx.compose.runtime.remember { androidx.compose.runtime.mutableIntStateOf(10) }
    var isCoolingDown by androidx.compose.runtime.remember { androidx.compose.runtime.mutableStateOf(true) }

    androidx.compose.runtime.LaunchedEffect(Unit) {
        while (cooldownSecondsLeft > 0) {
            kotlinx.coroutines.delay(1000L)
            cooldownSecondsLeft -= 1
        }
        isCoolingDown = false
    }

    val icon = when (errorInfo.kind) {
        ErrorKind.NETWORK_OFFLINE -> Icons.Outlined.WifiOff
        ErrorKind.SLOW_TIMEOUT -> Icons.Outlined.Speed
        ErrorKind.AUTH_OR_CREDITS -> Icons.Outlined.Key
        else -> Icons.Outlined.ErrorOutline
    }

    Surface(
        color = palette.surface,
        border = BorderStroke(1.dp, palette.errorAccent.copy(alpha = 0.45f)),
        shape = RoundedCornerShape(16.dp),
        modifier = modifier.fillMaxWidth()
    ) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Row(
                verticalAlignment = Alignment.Top,
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Icon(
                    imageVector = icon,
                    contentDescription = "Error",
                    tint = palette.errorAccent,
                    modifier = Modifier.size(18.dp)
                )
                Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Text(
                        text = errorInfo.message,
                        style = MaterialTheme.typography.bodyMedium,
                        color = palette.textPrimary
                    )
                    if (isCoolingDown) {
                        Text(
                            text = "Cooldown active: retry available in ${cooldownSecondsLeft}s",
                            style = MonoTimecodeStyle,
                            color = palette.warningAccent
                        )
                    }
                }
            }

            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Button(
                    onClick = {
                        if (!isCoolingDown) {
                            isCoolingDown = true
                            cooldownSecondsLeft = 10
                            onRetry()
                        }
                    },
                    enabled = !isCoolingDown,
                    shape = RoundedCornerShape(10.dp),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = palette.inkButton,
                        contentColor = palette.onInkButton,
                        disabledContainerColor = palette.surfaceAlt,
                        disabledContentColor = palette.textMuted
                    ),
                    modifier = Modifier.testTag("error_retry_button")
                ) {
                    Icon(Icons.Outlined.Refresh, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(
                        text = if (isCoolingDown) "Cooldown (${cooldownSecondsLeft}s)" else "Retry Now",
                        fontWeight = FontWeight.Medium
                    )
                }

                if (errorInfo.canSwitchFastModel && onFastModelRetry != null) {
                    OutlinedButton(
                        onClick = onFastModelRetry,
                        shape = RoundedCornerShape(10.dp),
                        border = BorderStroke(1.dp, palette.hairline),
                        modifier = Modifier.testTag("error_fast_model_button")
                    ) {
                        Icon(Icons.Outlined.Bolt, contentDescription = null, tint = palette.textPrimary, modifier = Modifier.size(16.dp))
                        Spacer(modifier = Modifier.width(4.dp))
                        Text("Fast Model", color = palette.textPrimary)
                    }
                }

                if (errorInfo.canUseGeminiFallback && onGeminiFallback != null) {
                    OutlinedButton(
                        onClick = onGeminiFallback,
                        shape = RoundedCornerShape(10.dp),
                        border = BorderStroke(1.dp, palette.hairline),
                        modifier = Modifier.testTag("error_gemini_fallback_button")
                    ) {
                        Icon(Icons.Outlined.AutoAwesome, contentDescription = null, tint = palette.textPrimary, modifier = Modifier.size(16.dp))
                        Spacer(modifier = Modifier.width(4.dp))
                        Text("Use Gemini", color = palette.textPrimary)
                    }
                }

                if (errorInfo.canPickLocalClip && onPickLocalClip != null) {
                    OutlinedButton(
                        onClick = onPickLocalClip,
                        shape = RoundedCornerShape(10.dp),
                        border = BorderStroke(1.dp, palette.hairline),
                        modifier = Modifier.testTag("error_pick_clip_button")
                    ) {
                        Icon(Icons.Outlined.VideoFile, contentDescription = null, tint = palette.textPrimary, modifier = Modifier.size(16.dp))
                        Spacer(modifier = Modifier.width(4.dp))
                        Text("Pick Clip", color = palette.textPrimary)
                    }
                }

                if (errorInfo.canOpenKinSettings && onOpenKinSettings != null) {
                    OutlinedButton(
                        onClick = onOpenKinSettings,
                        shape = RoundedCornerShape(10.dp),
                        border = BorderStroke(1.dp, palette.hairline),
                        modifier = Modifier.testTag("error_kin_settings_button")
                    ) {
                        Icon(Icons.Outlined.Settings, contentDescription = null, tint = palette.textPrimary, modifier = Modifier.size(16.dp))
                        Spacer(modifier = Modifier.width(4.dp))
                        Text("Kin Settings", color = palette.textPrimary)
                    }
                }
            }
        }
    }
}

@Composable
fun AnimatedThemeSwitchButton(
    isDark: Boolean,
    onToggle: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val palette = StudioTheme.colors
    val rotation by animateFloatAsState(
        targetValue = if (isDark) 360f else 0f,
        animationSpec = spring(dampingRatio = Spring.DampingRatioMediumBouncy, stiffness = Spring.StiffnessLow),
        label = "theme_icon_rotation"
    )
    val scale by animateFloatAsState(
        targetValue = 1f,
        animationSpec = spring(stiffness = Spring.StiffnessMedium),
        label = "theme_icon_scale"
    )
    val interaction = remember { MutableInteractionSource() }

    Surface(
        color = palette.surfaceAlt,
        border = BorderStroke(1.dp, palette.hairline),
        shape = RoundedCornerShape(999.dp),
        modifier = modifier
            .bouncyPress(interaction, pressedScale = 0.92f)
            .clip(RoundedCornerShape(999.dp))
            .clickable(
                interactionSource = interaction,
                indication = null,
                onClick = onToggle
            )
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 14.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Icon(
                imageVector = if (isDark) Icons.Outlined.DarkMode else Icons.Outlined.LightMode,
                contentDescription = "Toggle Theme",
                tint = palette.primaryAccent,
                modifier = Modifier
                    .size(16.dp)
                    .rotate(rotation)
                    .scale(scale)
            )
            Text(
                text = if (isDark) "Studio Dark" else "Daylight",
                style = MaterialTheme.typography.labelMedium,
                color = palette.textPrimary,
                fontWeight = FontWeight.Medium
            )
        }
    }
}
