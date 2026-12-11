package com.example.ui.components

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowForward
import androidx.compose.material.icons.outlined.AutoAwesome
import androidx.compose.material.icons.outlined.Bolt
import androidx.compose.material.icons.outlined.CollectionsBookmark
import androidx.compose.material.icons.outlined.PlayCircle
import androidx.compose.material.icons.outlined.Tune
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.model.BlueprintShot
import com.example.model.KinSettingsState
import com.example.model.SourcePlatform
import com.example.model.StyleBlueprint
import com.example.ui.theme.MonoTimecodeStyle
import com.example.ui.theme.StudioTheme

val HomeStarterPresets: List<StyleBlueprint> = listOf(
    StyleBlueprint(
        title = "Coffee Match-Cut",
        sourcePlatform = SourcePlatform.INSTAGRAM_REEL.name,
        totalDurationMs = 7_500L,
        aspectRatio = "9:16",
        pacingStyle = "Beat Match-Cut",
        estimatedBpm = 128L,
        hookStrategy = "0.8s pour close-up synced to percussive snap",
        colorGradingProfile = "Warm espresso shadows with clean daylight highlights",
        audioCueSummary = "128 BPM lo-fi groove with snappy cup-set Foley",
        captionStyle = "Compact lowercase centered hook + rhythm beat words",
        overallSummary = "Tight rhythm reel pairing rapid morning ritual shots on 4-beat markers.",
        shots = listOf(
            BlueprintShot(0, 1100L, "Macro Pour Hook", "Fast Push-In", "Whip Cut", 1.1, "Morning ritual starts", "Tight espresso stream into chilled glass"),
            BlueprintShot(1, 1800L, "Overhead Desk Reveal", "Slide Right", "Match Cut", 1.0, "Zero-clutter zone", "Clean walnut desk workspace sweep"),
            BlueprintShot(2, 2200L, "POV Action Shot", "Handheld Tilt", "Hard Beat Cut", 1.25, "Ready to ship", "Hands opening laptop synced to beat drop"),
            BlueprintShot(3, 2400L, "Looping Outro", "Gentle Pull-Back", "Seamless Loop", 1.0, "Save for tomorrow", "Final coffee sip framing matching opening clip")
        )
    ),
    StyleBlueprint(
        title = "Whip-Pan Tech Unboxing",
        sourcePlatform = SourcePlatform.YOUTUBE_SHORTS.name,
        totalDurationMs = 9_200L,
        aspectRatio = "9:16",
        pacingStyle = "Kinetic Whip-Cut",
        estimatedBpm = 142L,
        hookStrategy = "Instant lid lift + bass hit within first 0.6s",
        colorGradingProfile = "Crisp neutral studio grade with deep contrast",
        audioCueSummary = "142 BPM electronic pulse with crisp whoosh transitions",
        captionStyle = "High-contrast bold spec callouts in upper-third safe zone",
        overallSummary = "Energetic product showcase driven by speed-ramped motion transitions.",
        shots = listOf(
            BlueprintShot(0, 1200L, "Hero Box Hook", "Snap Zoom In", "Whip Pan", 1.35, "Worth the hype?", "Immediate top-down seal tear"),
            BlueprintShot(1, 2100L, "Hardware Detail", "Arc Orbit", "Speed Ramp", 1.5, "Machined aluminum", "Close profile sweep catching rim light"),
            BlueprintShot(2, 2700L, "Setup Integration", "Dolly Left", "Beat Cut", 1.0, "Desk upgrade live", "Device placed next to studio monitor"),
            BlueprintShot(3, 3200L, "Verdict Close", "Static Locked", "Hard Cut", 1.0, "Full test in comments", "Creator reaction & crisp final frame")
        )
    ),
    StyleBlueprint(
        title = "Minimalist Desk Workflow",
        sourcePlatform = SourcePlatform.UPLOADED_CLIP.name,
        totalDurationMs = 10_400L,
        aspectRatio = "9:16",
        pacingStyle = "Editorial Slow-Glide",
        estimatedBpm = 96L,
        hookStrategy = "Architectural wide shot transitioning into crisp screen detail",
        colorGradingProfile = "Soft matte film stock with natural skin tones",
        audioCueSummary = "96 BPM ambient synth with subtle mechanical keystrokes",
        captionStyle = "Clean editorial subtitle strip at bottom safe margin",
        overallSummary = "Measured, calm studio sequence emphasizing intentional pacing and framing.",
        shots = listOf(
            BlueprintShot(0, 2600L, "Wide Atmosphere", "Slow Dolly In", "Cross Dissolve", 0.85, "Deep work block", "Window light across studio desk"),
            BlueprintShot(1, 2600L, "Tool Close-Up", "Pan Right", "Soft Cut", 1.0, "3 tools only", "Mechanical keyboard and notebook detail"),
            BlueprintShot(2, 2600L, "Focus Sequence", "Static Framed", "Hard Cut", 1.0, "No notifications", "Clean monitor workflow capture"),
            BlueprintShot(3, 2600L, "Sign-Off Frame", "Gentle Zoom Out", "Fade Hold", 0.9, "Your turn", "Balanced studio wrap-up shot")
        )
    ),
)

@Composable
fun HomeCreatorHeroCard(
    userDisplayName: String,
    kinSettings: KinSettingsState,
    savedBlueprintsCount: Int,
    savedProjectsCount: Int,
    hasActiveStudioProject: Boolean,
    onOpenSettings: () -> Unit,
    onOpenLibrary: () -> Unit,
    onOpenStudio: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val palette = StudioTheme.colors
    val firstName = userDisplayName
        .trim()
        .substringBefore(' ')
        .ifBlank { "Creator" }
    val pulseTransition = rememberInfiniteTransition(label = "home_live_pulse")
    val dotAlpha by pulseTransition.animateFloat(
        initialValue = 0.45f,
        targetValue = 1.0f,
        animationSpec = infiniteRepeatable(
            animation = tween(1200, easing = LinearEasing),
            repeatMode = RepeatMode.Reverse
        ),
        label = "home_dot_alpha"
    )

    val libraryInteraction = remember { MutableInteractionSource() }
    val studioInteraction = remember { MutableInteractionSource() }

    Surface(
        color = palette.surface,
        border = BorderStroke(1.dp, palette.hairline),
        shape = RoundedCornerShape(16.dp),
        modifier = modifier.fillMaxWidth()
    ) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.Top
            ) {
                Column(
                    modifier = Modifier.weight(1f),
                    verticalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Box(
                            modifier = Modifier
                                .size(7.dp)
                                .alpha(dotAlpha)
                                .background(palette.primaryAccent, CircleShape)
                        )
                        Text(
                            text = if (kinSettings.preferredNiche.isNotBlank()) {
                                "STUDIO · ${kinSettings.preferredNiche.uppercase()}"
                            } else {
                                "STUDIO · 9:16 REEL ENGINE"
                            },
                            style = MonoTimecodeStyle,
                            color = palette.textSecondary,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                    Text(
                        text = "Ready to cut, $firstName",
                        style = MaterialTheme.typography.headlineMedium,
                        color = palette.textPrimary
                    )
                    Text(
                        text = "Decode a winning Short or Reel, drop in your clips, and build an editable beat-synced MP4.",
                        style = MaterialTheme.typography.bodySmall,
                        color = palette.textSecondary
                    )
                }

                Spacer(modifier = Modifier.width(8.dp))

                ActiveEnginePill(
                    kinSettings = kinSettings,
                    onClick = onOpenSettings
                )
            }

            // Quick-Jump Studio Telemetry Strip
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Surface(
                    color = palette.surfaceAlt,
                    border = BorderStroke(1.dp, palette.hairline),
                    shape = RoundedCornerShape(10.dp),
                    modifier = Modifier
                        .weight(1f)
                        .bouncyPress(libraryInteraction)
                        .clip(RoundedCornerShape(10.dp))
                        .clickable(
                            interactionSource = libraryInteraction,
                            indication = null,
                            onClick = onOpenLibrary
                        )
                        .testTag("home_jump_library")
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Outlined.CollectionsBookmark,
                            contentDescription = "Open saved library",
                            tint = palette.textPrimary,
                            modifier = Modifier.size(16.dp)
                        )
                        Column {
                            Text(
                                text = "$savedBlueprintsCount Blueprints",
                                style = MaterialTheme.typography.labelLarge,
                                color = palette.textPrimary,
                                maxLines = 1
                            )
                            Text(
                                text = "$savedProjectsCount projects synced",
                                style = MaterialTheme.typography.labelSmall,
                                color = palette.textMuted,
                                maxLines = 1
                            )
                        }
                    }
                }

                Surface(
                    color = if (hasActiveStudioProject) palette.primaryAccent.copy(alpha = 0.12f) else palette.surfaceAlt,
                    border = BorderStroke(
                        width = 1.dp,
                        color = if (hasActiveStudioProject) palette.primaryAccent.copy(alpha = 0.45f) else palette.hairline
                    ),
                    shape = RoundedCornerShape(10.dp),
                    modifier = Modifier
                        .weight(1f)
                        .bouncyPress(studioInteraction)
                        .clip(RoundedCornerShape(10.dp))
                        .clickable(
                            interactionSource = studioInteraction,
                            indication = null,
                            onClick = onOpenStudio
                        )
                        .testTag("home_jump_studio")
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Outlined.Tune,
                            contentDescription = "Open Timeline Studio",
                            tint = if (hasActiveStudioProject) palette.primaryAccent else palette.textPrimary,
                            modifier = Modifier.size(16.dp)
                        )
                        Column {
                            Text(
                                text = if (hasActiveStudioProject) "Resume Studio" else "Timeline Studio",
                                style = MaterialTheme.typography.labelLarge,
                                color = if (hasActiveStudioProject) palette.primaryAccent else palette.textPrimary,
                                maxLines = 1
                            )
                            Text(
                                text = if (hasActiveStudioProject) "Active timeline open" else "Trim & export 9:16",
                                style = MaterialTheme.typography.labelSmall,
                                color = palette.textMuted,
                                maxLines = 1
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun HomeQuickStartShelf(
    activeBlueprintTitle: String?,
    onSelectPreset: (StyleBlueprint) -> Unit,
    modifier: Modifier = Modifier,
) {
    val palette = StudioTheme.colors
    Column(
        modifier = modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                Icon(
                    imageVector = Icons.Outlined.Bolt,
                    contentDescription = null,
                    tint = palette.primaryAccent,
                    modifier = Modifier.size(16.dp)
                )
                Text(
                    text = "Quick-Start Style Starters",
                    style = MaterialTheme.typography.titleSmall,
                    color = palette.textPrimary
                )
            }
            Text(
                text = "1-tap template",
                style = MaterialTheme.typography.labelSmall,
                color = palette.textMuted
            )
        }

        LazyRow(
            horizontalArrangement = Arrangement.spacedBy(10.dp),
            contentPadding = PaddingValues(end = 4.dp)
        ) {
            itemsIndexed(HomeStarterPresets) { idx, preset ->
                val isSelected = activeBlueprintTitle == preset.title
                val cardInteraction = remember { MutableInteractionSource() }
                Surface(
                    color = if (isSelected) palette.surfaceAlt else palette.surface,
                    border = BorderStroke(
                        width = 1.dp,
                        color = if (isSelected) palette.primaryAccent.copy(alpha = 0.65f) else palette.hairline
                    ),
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier
                        .width(214.dp)
                        .bouncyPress(cardInteraction)
                        .clip(RoundedCornerShape(14.dp))
                        .clickable(
                            interactionSource = cardInteraction,
                            indication = null,
                            onClick = { onSelectPreset(preset) }
                        )
                        .testTag("home_preset_$idx")
                ) {
                    Column(
                        modifier = Modifier.padding(14.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = "${preset.estimatedBpm} BPM · ${preset.aspectRatio}",
                                style = MonoTimecodeStyle,
                                color = if (isSelected) palette.primaryAccent else palette.textSecondary
                            )
                            Icon(
                                imageVector = Icons.Outlined.PlayCircle,
                                contentDescription = null,
                                tint = if (isSelected) palette.primaryAccent else palette.textMuted,
                                modifier = Modifier.size(16.dp)
                            )
                        }
                        Text(
                            text = preset.title,
                            style = MaterialTheme.typography.titleSmall,
                            color = palette.textPrimary,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Text(
                            text = "${preset.shots.size} cuts · ${preset.pacingStyle}",
                            style = MaterialTheme.typography.bodySmall,
                            color = palette.textSecondary,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
            }
        }
    }
}

@Composable
fun HomeRecentBlueprintsShelf(
    blueprints: List<StyleBlueprint>,
    onSelectBlueprint: (StyleBlueprint) -> Unit,
    modifier: Modifier = Modifier,
) {
    val palette = StudioTheme.colors
    AnimatedVisibility(
        visible = blueprints.isNotEmpty(),
        enter = fadeIn() + expandVertically()
    ) {
        Column(
            modifier = modifier.fillMaxWidth(),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                Icon(
                    imageVector = Icons.Outlined.AutoAwesome,
                    contentDescription = null,
                    tint = palette.textSecondary,
                    modifier = Modifier.size(15.dp)
                )
                Text(
                    text = "Recent Cloud Blueprints",
                    style = MaterialTheme.typography.titleSmall,
                    color = palette.textPrimary
                )
            }
            LazyRow(
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                itemsIndexed(blueprints.take(6)) { _, bp ->
                    val interaction = remember { MutableInteractionSource() }
                    Surface(
                        color = palette.surface,
                        border = BorderStroke(1.dp, palette.hairline),
                        shape = RoundedCornerShape(999.dp),
                        modifier = Modifier
                            .bouncyPress(interaction)
                            .clip(RoundedCornerShape(999.dp))
                            .clickable(
                                interactionSource = interaction,
                                indication = null,
                                onClick = { onSelectBlueprint(bp) }
                            )
                            .testTag("home_recent_bp_${bp.id}")
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 14.dp, vertical = 8.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Text(
                                text = bp.title,
                                style = MaterialTheme.typography.labelLarge,
                                color = palette.textPrimary,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            Text(
                                text = "${bp.estimatedBpm} BPM",
                                style = MonoTimecodeStyle,
                                color = palette.primaryAccent
                            )
                            Icon(
                                imageVector = Icons.AutoMirrored.Filled.ArrowForward,
                                contentDescription = null,
                                tint = palette.textMuted,
                                modifier = Modifier.size(13.dp)
                            )
                        }
                    }
                }
            }
        }
    }
}
