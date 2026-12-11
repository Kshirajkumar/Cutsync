package com.example.ui.auth

import android.net.Uri
import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedContent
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
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.Logout
import androidx.compose.material.icons.outlined.CloudDone
import androidx.compose.material.icons.outlined.Lock
import androidx.compose.material.icons.outlined.Shield
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.VerticalDivider
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import coil.compose.AsyncImage
import com.example.model.KinSettingsState
import com.example.ui.components.bouncyPress
import com.example.ui.theme.MonoTimecodeStyle
import com.example.ui.theme.StudioTheme
import kotlinx.coroutines.delay

@Composable
fun LogoutScreen(
    displayName: String,
    email: String,
    photoUrl: Uri?,
    savedBlueprintsCount: Int,
    savedProjectsCount: Int,
    kinSettings: KinSettingsState,
    onCancel: () -> Unit,
    onConfirmLogout: () -> Unit,
    skipExitAnimationDelay: Boolean = false,
    modifier: Modifier = Modifier,
) {
    val palette = StudioTheme.colors
    var isSigningOut by remember { mutableStateOf(false) }
    var progressFraction by remember { mutableFloatStateOf(0f) }
    var exitStageLabel by remember { mutableStateOf("Pausing active studio pipelines...") }

    BackHandler(enabled = !isSigningOut, onBack = onCancel)

    val cancelInteraction = remember { MutableInteractionSource() }
    val confirmInteraction = remember { MutableInteractionSource() }

    val pulseTransition = rememberInfiniteTransition(label = "logout_ring_pulse")
    val ringScale by pulseTransition.animateFloat(
        initialValue = 0.96f,
        targetValue = 1.06f,
        animationSpec = infiniteRepeatable(
            animation = tween(1600),
            repeatMode = RepeatMode.Reverse
        ),
        label = "ring_scale"
    )
    val animatedProgress by animateFloatAsState(
        targetValue = progressFraction,
        animationSpec = spring(stiffness = Spring.StiffnessMediumLow),
        label = "logout_progress"
    )

    LaunchedEffect(isSigningOut) {
        if (!isSigningOut) return@LaunchedEffect
        if (skipExitAnimationDelay) {
            progressFraction = 1f
            exitStageLabel = "Closing Firebase & Credential Manager session..."
            onConfirmLogout()
            return@LaunchedEffect
        }
        progressFraction = 0.35f
        exitStageLabel = "Pausing active studio pipelines..."
        delay(160L)
        progressFraction = 0.72f
        exitStageLabel = "Clearing Credential Manager session..."
        delay(180L)
        progressFraction = 1.0f
        exitStageLabel = "Session closed cleanly."
        delay(100L)
        onConfirmLogout()
    }

    Box(
        modifier = modifier
            .fillMaxSize()
            .background(palette.background),
        contentAlignment = Alignment.TopCenter
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .widthIn(max = 600.dp)
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp, vertical = 14.dp),
            verticalArrangement = Arrangement.spacedBy(18.dp)
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                IconButton(
                    onClick = onCancel,
                    enabled = !isSigningOut,
                    modifier = Modifier.testTag("logout_back_button")
                ) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                        contentDescription = "Back to studio",
                        tint = palette.textPrimary
                    )
                }
                Column {
                    Text(
                        text = "Sign Out",
                        style = MaterialTheme.typography.headlineSmall,
                        color = palette.textPrimary
                    )
                    Text(
                        text = "Session handoff & cloud verification",
                        style = MaterialTheme.typography.bodySmall,
                        color = palette.textSecondary
                    )
                }
            }

            // Creator Session Identity Card
            Surface(
                color = palette.surface,
                border = BorderStroke(1.dp, palette.hairline),
                shape = RoundedCornerShape(16.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    modifier = Modifier.padding(20.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Box(
                        modifier = Modifier
                            .size(76.dp)
                            .scale(if (isSigningOut) 1f else ringScale)
                            .border(
                                width = 1.5.dp,
                                color = if (isSigningOut) palette.errorAccent else palette.hairline,
                                shape = CircleShape
                            )
                            .padding(6.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        if (photoUrl != null) {
                            AsyncImage(
                                model = photoUrl,
                                contentDescription = displayName,
                                modifier = Modifier
                                    .fillMaxSize()
                                    .clip(CircleShape),
                                contentScale = ContentScale.Crop
                            )
                        } else {
                            Box(
                                modifier = Modifier
                                    .fillMaxSize()
                                    .clip(CircleShape)
                                    .background(palette.surfaceAlt),
                                contentAlignment = Alignment.Center
                            ) {
                                Text(
                                    text = (displayName.firstOrNull() ?: email.firstOrNull() ?: 'C')
                                        .uppercaseChar()
                                        .toString(),
                                    style = MaterialTheme.typography.headlineSmall,
                                    color = palette.textPrimary,
                                    fontWeight = FontWeight.SemiBold
                                )
                            }
                        }
                    }

                    Column(
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(2.dp)
                    ) {
                        Text(
                            text = displayName.ifBlank { "CutSync Creator" },
                            style = MaterialTheme.typography.titleLarge,
                            color = palette.textPrimary,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        if (email.isNotBlank()) {
                            Text(
                                text = email,
                                style = MaterialTheme.typography.bodySmall,
                                color = palette.textSecondary,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }

                    HorizontalDivider(color = palette.hairline)

                    // Synced Cloud Telemetry Strip
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(IntrinsicSize.Min)
                    ) {
                        LogoutStatCell(
                            label = "Blueprints",
                            value = "$savedBlueprintsCount synced",
                            modifier = Modifier.weight(1f)
                        )
                        VerticalDivider(color = palette.hairline, modifier = Modifier.fillMaxHeight())
                        LogoutStatCell(
                            label = "Timelines",
                            value = "$savedProjectsCount saved",
                            modifier = Modifier.weight(1f)
                        )
                        VerticalDivider(color = palette.hairline, modifier = Modifier.fillMaxHeight())
                        LogoutStatCell(
                            label = "Engine",
                            value = if (kinSettings.isUsingOpenRouter) "Kin BYOK" else "Gemini",
                            modifier = Modifier.weight(1f)
                        )
                    }
                }
            }

            // Reassurance & Teardown Details
            Surface(
                color = palette.surface,
                border = BorderStroke(1.dp, palette.hairline),
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    modifier = Modifier.padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    LogoutCheckRow(
                        icon = Icons.Outlined.CloudDone,
                        title = "Cloud Library Preserved",
                        subtitle = "Your analyzed blueprints and editable remix projects remain encrypted under your Google UID."
                    )
                    HorizontalDivider(color = palette.hairline)
                    LogoutCheckRow(
                        icon = Icons.Outlined.Lock,
                        title = "Local Keystore Vault Protected",
                        subtitle = "Saved Kin OpenRouter keys stay AES-256-GCM encrypted in Android Keystore on this device."
                    )
                    HorizontalDivider(color = palette.hairline)
                    LogoutCheckRow(
                        icon = Icons.Outlined.Shield,
                        title = "Credential Manager Reset",
                        subtitle = "Clears active auto sign-in tokens so you can switch Google accounts cleanly next login."
                    )
                }
            }

            AnimatedContent(
                targetState = isSigningOut,
                transitionSpec = { fadeIn(tween(180)) togetherWith fadeOut(tween(140)) },
                label = "logout_actions"
            ) { signingOut ->
                if (signingOut) {
                    Surface(
                        color = palette.surface,
                        border = BorderStroke(1.dp, palette.errorAccent.copy(alpha = 0.4f)),
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(
                            modifier = Modifier.padding(16.dp),
                            verticalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                CircularProgressIndicator(
                                    modifier = Modifier.size(18.dp),
                                    color = palette.errorAccent,
                                    strokeWidth = 2.dp
                                )
                                Text(
                                    text = exitStageLabel,
                                    style = MaterialTheme.typography.titleSmall,
                                    color = palette.textPrimary
                                )
                            }
                            LinearProgressIndicator(
                                progress = { animatedProgress },
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(6.dp)
                                    .clip(RoundedCornerShape(3.dp)),
                                color = palette.errorAccent,
                                trackColor = palette.surfaceAlt,
                                strokeCap = StrokeCap.Round
                            )
                        }
                    }
                } else {
                    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        Button(
                            onClick = { isSigningOut = true },
                            shape = RoundedCornerShape(12.dp),
                            colors = ButtonDefaults.buttonColors(
                                containerColor = palette.errorAccent,
                                contentColor = palette.onPrimaryAccent
                            ),
                            interactionSource = confirmInteraction,
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(50.dp)
                                .bouncyPress(confirmInteraction)
                                .testTag("confirm_logout_button")
                        ) {
                            Icon(
                                imageVector = Icons.AutoMirrored.Filled.Logout,
                                contentDescription = null,
                                modifier = Modifier.size(18.dp)
                            )
                            Spacer(modifier = Modifier.width(8.dp))
                            Text(
                                text = "Sign Out of CutSync",
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.SemiBold
                            )
                        }

                        OutlinedButton(
                            onClick = onCancel,
                            shape = RoundedCornerShape(12.dp),
                            border = BorderStroke(1.dp, palette.hairline),
                            interactionSource = cancelInteraction,
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(48.dp)
                                .bouncyPress(cancelInteraction)
                                .testTag("cancel_logout_button")
                        ) {
                            Text(
                                text = "Stay in Studio",
                                style = MaterialTheme.typography.titleSmall,
                                color = palette.textPrimary
                            )
                        }
                    }
                }
            }

            Spacer(modifier = Modifier.height(24.dp))
        }
    }
}

@Composable
private fun LogoutStatCell(
    label: String,
    value: String,
    modifier: Modifier = Modifier,
) {
    val palette = StudioTheme.colors
    Column(
        modifier = modifier.padding(horizontal = 8.dp, vertical = 6.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(2.dp)
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall,
            color = palette.textMuted
        )
        Text(
            text = value,
            style = MonoTimecodeStyle,
            color = palette.textPrimary,
            maxLines = 1
        )
    }
}

@Composable
private fun LogoutCheckRow(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    title: String,
    subtitle: String,
) {
    val palette = StudioTheme.colors
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(12.dp),
        verticalAlignment = Alignment.Top
    ) {
        Icon(
            imageVector = icon,
            contentDescription = null,
            tint = palette.textSecondary,
            modifier = Modifier
                .padding(top = 2.dp)
                .size(18.dp)
        )
        Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
            Text(
                text = title,
                style = MaterialTheme.typography.titleSmall,
                color = palette.textPrimary
            )
            Text(
                text = subtitle,
                style = MaterialTheme.typography.bodySmall,
                color = palette.textSecondary
            )
        }
    }
}
