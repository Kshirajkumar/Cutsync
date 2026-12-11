package com.example.ui.screens

import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.outlined.AddPhotoAlternate
import androidx.compose.material.icons.outlined.AutoFixHigh
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.VideoLibrary
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.model.KinSettingsState
import com.example.model.UiState
import com.example.ui.components.ActiveEnginePill
import com.example.ui.components.AnalysisSkeletonLoader
import com.example.ui.components.ResilientErrorCard
import com.example.ui.components.StepChecklistProgressCard
import com.example.ui.components.bouncyPress
import com.example.ui.theme.MonoTimecodeStyle
import com.example.ui.theme.StudioTheme
import com.example.viewmodel.CutSyncViewModel

@Composable
fun RemixSetupScreen(
    viewModel: CutSyncViewModel,
    kinSettings: KinSettingsState,
    onBack: () -> Unit,
    onRemixReady: () -> Unit,
    onOpenSettings: () -> Unit,
    modifier: Modifier = Modifier,
) {
    BackHandler(onBack = onBack)

    val context = LocalContext.current
    val palette = StudioTheme.colors
    val activeBlueprint by viewModel.activeBlueprint.collectAsStateWithLifecycle()
    val userClips by viewModel.userClips.collectAsStateWithLifecycle()
    val topic by viewModel.remixTopic.collectAsStateWithLifecycle()
    val remixBuildState by viewModel.remixBuildState.collectAsStateWithLifecycle()
    val remixProgress by viewModel.remixProgress.collectAsStateWithLifecycle()

    val pickClipsLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickMultipleVisualMedia(maxItems = 12)
    ) { uris ->
        if (uris.isNotEmpty()) {
            viewModel.onUserClipsPicked(context, uris)
        }
    }

    val isGenerating = remixBuildState is UiState.Loading || remixBuildState is UiState.Streaming
    val pickClipsInteraction = remember { MutableInteractionSource() }
    val buildBtnInteraction = remember { MutableInteractionSource() }

    Box(
        modifier = modifier
            .fillMaxSize()
            .background(palette.background),
        contentAlignment = Alignment.TopCenter
    ) {
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .widthIn(max = 680.dp)
                .padding(horizontal = 20.dp)
                .testTag("remix_list"),
            verticalArrangement = Arrangement.spacedBy(18.dp)
        ) {
            item {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(top = 8.dp)
                ) {
                    IconButton(
                        onClick = onBack,
                        modifier = Modifier.testTag("remix_back_button")
                    ) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                            contentDescription = "Back to blueprint",
                            tint = palette.textPrimary
                        )
                    }
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "Supply Footage",
                            style = MaterialTheme.typography.headlineSmall,
                            color = palette.textPrimary
                        )
                        Text(
                            text = activeBlueprint?.title ?: "Selected Blueprint",
                            style = MaterialTheme.typography.bodySmall,
                            color = palette.textSecondary,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                    ActiveEnginePill(
                        kinSettings = kinSettings,
                        onClick = onOpenSettings
                    )
                }
            }

            item {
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
                        Text(
                            text = "Caption Context",
                            style = MaterialTheme.typography.titleSmall,
                            color = palette.textPrimary
                        )
                        OutlinedTextField(
                            value = topic,
                            onValueChange = viewModel::onRemixTopicChanged,
                            label = { Text("Reel topic or niche") },
                            placeholder = { Text("e.g. Morning pour-over workflow at my desk", color = palette.textMuted) },
                            maxLines = 2,
                            colors = OutlinedTextFieldDefaults.colors(
                                focusedBorderColor = palette.textPrimary,
                                unfocusedBorderColor = palette.hairline,
                                focusedLabelColor = palette.textPrimary,
                                cursorColor = palette.primaryAccent
                            ),
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("remix_topic_input")
                        )

                        HorizontalDivider(color = palette.hairline)

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = "Media Bin",
                                style = MaterialTheme.typography.titleSmall,
                                color = palette.textPrimary
                            )
                            Text(
                                text = "${userClips.size} / 12 clips",
                                style = MonoTimecodeStyle,
                                color = palette.textMuted
                            )
                        }

                        OutlinedButton(
                            onClick = {
                                pickClipsLauncher.launch(
                                    PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.VideoOnly)
                                )
                            },
                            shape = RoundedCornerShape(10.dp),
                            border = BorderStroke(1.dp, palette.hairline),
                            interactionSource = pickClipsInteraction,
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(46.dp)
                                .bouncyPress(pickClipsInteraction)
                                .testTag("pick_user_clips_button")
                        ) {
                            Icon(
                                imageVector = Icons.Outlined.AddPhotoAlternate,
                                contentDescription = null,
                                tint = palette.textPrimary,
                                modifier = Modifier.size(18.dp)
                            )
                            Spacer(modifier = Modifier.width(8.dp))
                            Text(
                                text = if (userClips.isEmpty()) "Select Video Clips" else "Add More Clips",
                                color = palette.textPrimary,
                                fontWeight = FontWeight.Medium
                            )
                        }
                    }
                }
            }

            if (userClips.isNotEmpty()) {
                item {
                    Surface(
                        color = palette.surface,
                        border = BorderStroke(1.dp, palette.hairline),
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column {
                            userClips.forEachIndexed { idx, clip ->
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(horizontal = 14.dp, vertical = 10.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                                ) {
                                    val thumb = clip.sampleFrames.firstOrNull()
                                    if (thumb != null) {
                                        Image(
                                            bitmap = thumb.asImageBitmap(),
                                            contentDescription = clip.displayName,
                                            modifier = Modifier
                                                .size(48.dp)
                                                .clip(RoundedCornerShape(8.dp)),
                                            contentScale = ContentScale.Crop
                                        )
                                    } else {
                                        Box(
                                            modifier = Modifier
                                                .size(48.dp)
                                                .clip(RoundedCornerShape(8.dp))
                                                .background(palette.surfaceAlt),
                                            contentAlignment = Alignment.Center
                                        ) {
                                            Icon(
                                                imageVector = Icons.Outlined.VideoLibrary,
                                                contentDescription = null,
                                                tint = palette.textSecondary,
                                                modifier = Modifier.size(18.dp)
                                            )
                                        }
                                    }
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(
                                            text = clip.displayName,
                                            style = MaterialTheme.typography.titleSmall,
                                            color = palette.textPrimary,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                        Text(
                                            text = "${formatDurationSec(clip.durationMs)} · ${clip.width}x${clip.height}",
                                            style = MonoTimecodeStyle,
                                            color = palette.textSecondary
                                        )
                                    }
                                    IconButton(
                                        onClick = { viewModel.removeUserClip(clip.uri) },
                                        modifier = Modifier.testTag("remove_user_clip_$idx")
                                    ) {
                                        Icon(
                                            imageVector = Icons.Outlined.Close,
                                            contentDescription = "Remove clip",
                                            tint = palette.textSecondary
                                        )
                                    }
                                }
                                if (idx < userClips.lastIndex) {
                                    HorizontalDivider(
                                        color = palette.hairline,
                                        modifier = Modifier.padding(horizontal = 14.dp)
                                    )
                                }
                            }
                        }
                    }
                }
            }

            when (val state = remixBuildState) {
                is UiState.Loading, is UiState.Streaming -> {
                    item {
                        StepChecklistProgressCard(
                            progressState = remixProgress,
                            onSwitchFastFallback = {
                                viewModel.buildAiRemix(
                                    context = context,
                                    preferFastFallback = true,
                                    onProjectReady = onRemixReady
                                )
                            },
                            onCancel = viewModel::cancelActiveRemix
                        )
                    }
                    item {
                        AnalysisSkeletonLoader()
                    }
                }
                is UiState.Error -> {
                    item {
                        ResilientErrorCard(
                            errorInfo = state.richError,
                            onRetry = {
                                viewModel.buildAiRemix(context = context, onProjectReady = onRemixReady)
                            },
                            onFastModelRetry = {
                                viewModel.buildAiRemix(
                                    context = context,
                                    preferFastFallback = true,
                                    onProjectReady = onRemixReady
                                )
                            },
                            onGeminiFallback = {
                                viewModel.buildAiRemix(
                                    context = context,
                                    forceBuiltInGemini = true,
                                    onProjectReady = onRemixReady
                                )
                            },
                            onOpenKinSettings = onOpenSettings
                        )
                    }
                }
                else -> Unit
            }

            item {
                Button(
                    onClick = {
                        viewModel.buildAiRemix(context = context, onProjectReady = onRemixReady)
                    },
                    enabled = !isGenerating && userClips.isNotEmpty(),
                    shape = RoundedCornerShape(12.dp),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = palette.primaryAccent,
                        contentColor = palette.onPrimaryAccent
                    ),
                    interactionSource = buildBtnInteraction,
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(50.dp)
                        .bouncyPress(buildBtnInteraction)
                        .testTag("build_remix_button")
                ) {
                    Icon(
                        imageVector = Icons.Outlined.AutoFixHigh,
                        contentDescription = null,
                        modifier = Modifier.size(18.dp)
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(
                        text = if (isGenerating) "Building Timeline..." else "Auto-Edit My Reel",
                        style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold)
                    )
                }
                Spacer(modifier = Modifier.height(24.dp))
            }
        }
    }
}
