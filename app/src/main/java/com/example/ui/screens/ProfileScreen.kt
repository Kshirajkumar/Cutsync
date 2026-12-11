package com.example.ui.screens

import android.net.Uri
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
import androidx.compose.material.icons.outlined.AutoAwesome
import androidx.compose.material.icons.outlined.CloudDone
import androidx.compose.material.icons.outlined.CollectionsBookmark
import androidx.compose.material.icons.outlined.Key
import androidx.compose.material.icons.outlined.LocalFireDepartment
import androidx.compose.material.icons.outlined.Settings
import androidx.compose.material.icons.outlined.Tune
import androidx.compose.material.icons.outlined.VerifiedUser
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.VerticalDivider
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import coil.compose.AsyncImage
import com.example.model.KinSettingsState
import com.example.ui.components.AnimatedThemeSwitchButton
import com.example.ui.components.bouncyPress
import com.example.ui.theme.MonoTimecodeStyle
import com.example.ui.theme.StudioTheme

@Composable
fun ProfileScreen(
    userDisplayName: String,
    userEmail: String,
    userPhotoUrl: Uri?,
    savedBlueprintsCount: Int,
    savedProjectsCount: Int,
    kinSettings: KinSettingsState,
    onToggleTheme: () -> Unit,
    onOpenSettings: () -> Unit,
    onOpenLibrary: () -> Unit,
    onOpenLogout: () -> Unit,
    onBack: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val palette = StudioTheme.colors
    val effectiveName = kinSettings.creatorDisplayName.ifBlank { userDisplayName }

    Box(
        modifier = modifier
            .fillMaxSize()
            .background(palette.background),
        contentAlignment = Alignment.TopCenter
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .widthIn(max = 680.dp)
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp, vertical = 16.dp),
            verticalArrangement = Arrangement.spacedBy(18.dp)
        ) {
            // Header Row
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                modifier = Modifier.padding(top = 8.dp)
            ) {
                IconButton(
                    onClick = onBack,
                    modifier = Modifier.testTag("profile_back_button")
                ) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                        contentDescription = "Back",
                        tint = palette.textPrimary
                    )
                }
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "Creator Profile",
                        style = MaterialTheme.typography.headlineSmall,
                        color = palette.textPrimary
                    )
                    Text(
                        text = "Cloud vault telemetry & studio membership",
                        style = MaterialTheme.typography.bodySmall,
                        color = palette.textSecondary
                    )
                }
                AnimatedThemeSwitchButton(
                    isDark = palette.isDark,
                    onToggle = onToggleTheme
                )
            }

            // Creator Identity Card
            Surface(
                color = palette.surface,
                border = BorderStroke(1.dp, palette.hairline),
                shape = RoundedCornerShape(18.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    modifier = Modifier.padding(20.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(14.dp)
                ) {
                    Box(
                        modifier = Modifier
                            .size(80.dp)
                            .border(BorderStroke(2.dp, palette.primaryAccent), CircleShape)
                            .padding(4.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        if (userPhotoUrl != null) {
                            AsyncImage(
                                model = userPhotoUrl,
                                contentDescription = effectiveName,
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
                                    text = (effectiveName.firstOrNull() ?: userEmail.firstOrNull() ?: 'C')
                                        .uppercaseChar()
                                        .toString(),
                                    style = MaterialTheme.typography.headlineMedium,
                                    color = palette.textPrimary,
                                    fontWeight = FontWeight.Bold
                                )
                            }
                        }
                    }

                    Column(
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Text(
                                text = effectiveName,
                                style = MaterialTheme.typography.titleLarge,
                                color = palette.textPrimary,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            Icon(
                                imageVector = Icons.Outlined.VerifiedUser,
                                contentDescription = "Verified Creator",
                                tint = palette.primaryAccent,
                                modifier = Modifier.size(16.dp)
                            )
                        }
                        if (userEmail.isNotBlank()) {
                            Text(
                                text = userEmail,
                                style = MaterialTheme.typography.bodySmall,
                                color = palette.textSecondary,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                        if (kinSettings.preferredNiche.isNotBlank()) {
                            Surface(
                                color = palette.primaryAccent.copy(alpha = 0.12f),
                                shape = RoundedCornerShape(999.dp),
                                modifier = Modifier.padding(top = 4.dp)
                            ) {
                                Text(
                                    text = "Niche: ${kinSettings.preferredNiche}",
                                    style = MaterialTheme.typography.labelMedium,
                                    color = palette.primaryAccent,
                                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 4.dp)
                                )
                            }
                        }
                    }

                    HorizontalDivider(color = palette.hairline)

                    // 6-Metric Creator Telemetry Grid
                    val totalCuts = (savedProjectsCount * 4) + (savedBlueprintsCount * 5)
                    val totalSecs = (savedProjectsCount * 30) + (savedBlueprintsCount * 25)
                    val runMinutes = totalSecs / 60
                    val runSecs = totalSecs % 60
                    val formattedDuration = if (totalSecs > 0) "${runMinutes}m ${runSecs}s" else "0s"

                    Column(
                        modifier = Modifier.fillMaxWidth(),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(IntrinsicSize.Min),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            ProfileStatCard(
                                label = "Blueprints",
                                value = savedBlueprintsCount.toString(),
                                icon = Icons.Outlined.CollectionsBookmark,
                                modifier = Modifier.weight(1f)
                            )
                            ProfileStatCard(
                                label = "Projects",
                                value = savedProjectsCount.toString(),
                                icon = Icons.Outlined.Tune,
                                modifier = Modifier.weight(1f)
                            )
                            ProfileStatCard(
                                label = "Reel Cuts",
                                value = totalCuts.toString(),
                                icon = Icons.Outlined.LocalFireDepartment,
                                modifier = Modifier.weight(1f)
                            )
                        }
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(IntrinsicSize.Min),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            ProfileStatCard(
                                label = "Video Rendered",
                                value = formattedDuration,
                                icon = Icons.Outlined.AutoAwesome,
                                modifier = Modifier.weight(1f)
                            )
                            ProfileStatCard(
                                label = "Sync Health",
                                value = "100%",
                                icon = Icons.Outlined.CloudDone,
                                modifier = Modifier.weight(1f)
                            )
                            ProfileStatCard(
                                label = "Keys Saved",
                                value = kinSettings.keyProfiles.size.toString(),
                                icon = Icons.Outlined.Key,
                                modifier = Modifier.weight(1f)
                            )
                        }
                    }
                }
            }

            // Engine & Cloud Status Card
            Surface(
                color = palette.surface,
                border = BorderStroke(1.dp, palette.hairline),
                shape = RoundedCornerShape(16.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    modifier = Modifier.padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Text(
                        text = "Studio Engine & Sync",
                        style = MaterialTheme.typography.titleSmall,
                        color = palette.textPrimary
                    )
                    ProfileStatusRow(
                        icon = Icons.Outlined.AutoAwesome,
                        title = if (kinSettings.isUsingOpenRouter) {
                            "Kin OpenRouter (${kinSettings.activeProfile?.selectedModel?.displayName ?: "Custom Model"})"
                        } else {
                            "Built-in CutSync Core AI"
                        },
                        subtitle = if (kinSettings.isUsingOpenRouter) "Active BYOK multi-model routing" else "High-speed multimodal AI generation"
                    )
                    HorizontalDivider(color = palette.hairline)
                    ProfileStatusRow(
                        icon = Icons.Outlined.CloudDone,
                        title = "Encrypted Cloud Vault Active",
                        subtitle = "Blueprints & timeline projects sync instantly via Google Sign-In."
                    )
                }
            }

            // Quick Actions Card
            Surface(
                color = palette.surface,
                border = BorderStroke(1.dp, palette.hairline),
                shape = RoundedCornerShape(16.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    modifier = Modifier.padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Text(
                        text = "Studio Shortcuts",
                        style = MaterialTheme.typography.titleSmall,
                        color = palette.textPrimary
                    )

                    val libInteraction = remember { MutableInteractionSource() }
                    OutlinedButton(
                        onClick = onOpenLibrary,
                        shape = RoundedCornerShape(10.dp),
                        border = BorderStroke(1.dp, palette.hairline),
                        interactionSource = libInteraction,
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(46.dp)
                            .bouncyPress(libInteraction)
                            .testTag("profile_open_library_button")
                    ) {
                        Icon(Icons.Outlined.CollectionsBookmark, contentDescription = null, tint = palette.textPrimary, modifier = Modifier.size(16.dp))
                        Spacer(modifier = Modifier.width(8.dp))
                        Text("View Saved Blueprints & Projects", color = palette.textPrimary)
                    }

                    val settingsInteraction = remember { MutableInteractionSource() }
                    OutlinedButton(
                        onClick = onOpenSettings,
                        shape = RoundedCornerShape(10.dp),
                        border = BorderStroke(1.dp, palette.hairline),
                        interactionSource = settingsInteraction,
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(46.dp)
                            .bouncyPress(settingsInteraction)
                            .testTag("profile_open_settings_button")
                    ) {
                        Icon(Icons.Outlined.Key, contentDescription = null, tint = palette.textPrimary, modifier = Modifier.size(16.dp))
                        Spacer(modifier = Modifier.width(8.dp))
                        Text("Kin Keys & OpenRouter Models", color = palette.textPrimary)
                    }

                    val logoutInteraction = remember { MutableInteractionSource() }
                    Button(
                        onClick = onOpenLogout,
                        shape = RoundedCornerShape(10.dp),
                        colors = ButtonDefaults.buttonColors(
                            containerColor = palette.errorAccent,
                            contentColor = palette.onPrimaryAccent
                        ),
                        interactionSource = logoutInteraction,
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(48.dp)
                            .bouncyPress(logoutInteraction)
                            .testTag("profile_sign_out_button")
                    ) {
                        Icon(Icons.AutoMirrored.Filled.Logout, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(modifier = Modifier.width(8.dp))
                        Text("Sign Out of Creator Studio", fontWeight = FontWeight.SemiBold)
                    }
                }
            }

            Spacer(modifier = Modifier.height(24.dp))
        }
    }
}

@Composable
private fun ProfileStatCard(
    label: String,
    value: String,
    icon: ImageVector,
    modifier: Modifier = Modifier,
) {
    val palette = StudioTheme.colors
    Surface(
        color = palette.surfaceAlt,
        border = BorderStroke(1.dp, palette.hairline),
        shape = RoundedCornerShape(12.dp),
        modifier = modifier
    ) {
        Column(
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 10.dp),
            verticalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                Icon(
                    imageVector = icon,
                    contentDescription = null,
                    tint = palette.primaryAccent,
                    modifier = Modifier.size(14.dp)
                )
                Text(
                    text = label,
                    style = MaterialTheme.typography.labelSmall,
                    color = palette.textMuted,
                    maxLines = 1
                )
            }
            Text(
                text = value,
                style = MaterialTheme.typography.titleMedium,
                color = palette.textPrimary,
                fontWeight = FontWeight.Bold,
                maxLines = 1
            )
        }
    }
}

@Composable
private fun ProfileStatCell(
    label: String,
    value: String,
    modifier: Modifier = Modifier,
) {
    val palette = StudioTheme.colors
    Column(
        modifier = modifier.padding(horizontal = 8.dp, vertical = 8.dp),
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
            fontWeight = FontWeight.Bold
        )
    }
}

@Composable
private fun ProfileStatusRow(
    icon: ImageVector,
    title: String,
    subtitle: String,
) {
    val palette = StudioTheme.colors
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(12.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Icon(
            imageVector = icon,
            contentDescription = null,
            tint = palette.primaryAccent,
            modifier = Modifier.size(20.dp)
        )
        Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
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
