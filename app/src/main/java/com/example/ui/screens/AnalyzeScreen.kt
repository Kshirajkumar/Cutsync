package com.example.ui.screens

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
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
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.BookmarkAdded
import androidx.compose.material.icons.outlined.CheckCircle
import androidx.compose.material.icons.outlined.Clear
import androidx.compose.material.icons.outlined.ContentPaste
import androidx.compose.material.icons.outlined.MovieCreation
import androidx.compose.material.icons.outlined.VideoFile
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
import androidx.compose.material3.VerticalDivider
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.R
import com.example.data.ReferenceInputType
import com.example.model.BlueprintShot
import com.example.model.KinSettingsState
import com.example.model.StyleBlueprint
import com.example.model.UiState
import com.example.ui.components.AnalysisSkeletonLoader
import com.example.ui.components.HomeCreatorHeroCard
import com.example.ui.components.HomeQuickStartShelf
import com.example.ui.components.HomeRecentBlueprintsShelf
import com.example.ui.components.ResilientErrorCard
import com.example.ui.components.StepChecklistProgressCard
import com.example.ui.components.bouncyPress
import com.example.ui.theme.MonoTimecodeStyle
import com.example.ui.theme.StudioTheme
import com.example.viewmodel.CutSyncViewModel
import kotlinx.coroutines.launch
import java.util.Locale

@Composable
fun AnalyzeScreen(
    viewModel: CutSyncViewModel,
    kinSettings: KinSettingsState,
    onOpenRemixSetup: () -> Unit,
    onOpenSettings: () -> Unit,
    userDisplayName: String = "Creator",
    onOpenLibrary: () -> Unit = {},
    onOpenStudio: () -> Unit = {},
    modifier: Modifier = Modifier,
) {
    val context = LocalContext.current
    val clipboard = LocalClipboardManager.current
    val palette = StudioTheme.colors
    val scope = rememberCoroutineScope()
    val listState = rememberLazyListState()

    val urlInput by viewModel.referenceUrlInput.collectAsStateWithLifecycle()
    val parsedLink by viewModel.parsedLink.collectAsStateWithLifecycle()
    val pickedRefClip by viewModel.pickedReferenceClip.collectAsStateWithLifecycle()
    val analysisState by viewModel.analysisState.collectAsStateWithLifecycle()
    val analysisProgress by viewModel.analysisProgress.collectAsStateWithLifecycle()
    val activeBlueprint by viewModel.activeBlueprint.collectAsStateWithLifecycle()
    val blueprintsState by viewModel.blueprintsState.collectAsStateWithLifecycle()
    val projectsState by viewModel.projectsState.collectAsStateWithLifecycle()
    val activeProject by viewModel.activeProject.collectAsStateWithLifecycle()

    val savedBlueprints = (blueprintsState as? UiState.Success)?.data.orEmpty()
    val savedProjects = (projectsState as? UiState.Success)?.data.orEmpty()

    val pickRefVideoLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia()
    ) { uri ->
        if (uri != null) {
            viewModel.onReferenceClipSelected(context, uri)
        }
    }

    val analyzeBtnInteraction = remember { MutableInteractionSource() }
    val isRunning = analysisState is UiState.Loading || analysisState is UiState.Streaming

    Box(
        modifier = modifier
            .fillMaxSize()
            .background(palette.background),
        contentAlignment = Alignment.TopCenter
    ) {
        LazyColumn(
            state = listState,
            modifier = Modifier
                .fillMaxSize()
                .widthIn(max = 680.dp)
                .padding(horizontal = 20.dp)
                .testTag("analyze_list"),
            verticalArrangement = Arrangement.spacedBy(18.dp)
        ) {
            // 1. Personalized Creator Studio Hero Card
            item {
                Spacer(modifier = Modifier.height(6.dp))
                HomeCreatorHeroCard(
                    userDisplayName = userDisplayName,
                    kinSettings = kinSettings,
                    savedBlueprintsCount = savedBlueprints.size,
                    savedProjectsCount = savedProjects.size,
                    hasActiveStudioProject = activeProject != null,
                    onOpenSettings = onOpenSettings,
                    onOpenLibrary = onOpenLibrary,
                    onOpenStudio = onOpenStudio
                )
            }

            // 2. Reference Ingestion Panel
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
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = stringResource(R.string.analyze_title),
                                style = MaterialTheme.typography.titleMedium,
                                color = palette.textPrimary
                            )
                            AnimatedVisibility(
                                visible = urlInput.isNotBlank() || pickedRefClip != null,
                                enter = fadeIn() + expandVertically(),
                                exit = fadeOut() + shrinkVertically()
                            ) {
                                val badgeLabel = when {
                                    pickedRefClip != null -> "Clip ready"
                                    parsedLink.type == ReferenceInputType.YOUTUBE_URL -> "YouTube Short"
                                    parsedLink.type == ReferenceInputType.INSTAGRAM_REEL_URL -> "Instagram Reel"
                                    else -> "Link entered"
                                }
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                                ) {
                                    Icon(
                                        imageVector = Icons.Outlined.CheckCircle,
                                        contentDescription = null,
                                        tint = palette.successAccent,
                                        modifier = Modifier.size(14.dp)
                                    )
                                    Text(
                                        text = badgeLabel,
                                        style = MaterialTheme.typography.labelSmall,
                                        color = palette.successAccent
                                    )
                                }
                            }
                        }
                        OutlinedTextField(
                            value = urlInput,
                            onValueChange = viewModel::onReferenceUrlChanged,
                            label = { Text(stringResource(R.string.analyze_hint)) },
                            placeholder = { Text("https://youtube.com/shorts/...", color = palette.textMuted) },
                            singleLine = true,
                            trailingIcon = {
                                if (urlInput.isNotEmpty()) {
                                    IconButton(
                                        onClick = { viewModel.onReferenceUrlChanged("") },
                                        modifier = Modifier.testTag("clear_ref_url_button")
                                    ) {
                                        Icon(
                                            imageVector = Icons.Outlined.Clear,
                                            contentDescription = "Clear link",
                                            tint = palette.textSecondary
                                        )
                                    }
                                } else {
                                    IconButton(
                                        onClick = {
                                            val clipText = clipboard.getText()?.text.orEmpty()
                                            if (clipText.isNotBlank()) {
                                                viewModel.onReferenceUrlChanged(clipText)
                                            }
                                        },
                                        modifier = Modifier.testTag("paste_ref_url_button")
                                    ) {
                                        Icon(
                                            imageVector = Icons.Outlined.ContentPaste,
                                            contentDescription = "Paste link from clipboard",
                                            tint = palette.textPrimary
                                        )
                                    }
                                }
                            },
                            colors = OutlinedTextFieldDefaults.colors(
                                focusedBorderColor = palette.textPrimary,
                                unfocusedBorderColor = palette.hairline,
                                focusedLabelColor = palette.textPrimary,
                                cursorColor = palette.primaryAccent,
                            ),
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("reference_url_input")
                        )

                        // Instagram or YouTube compatibility note
                        AnimatedVisibility(
                            visible = (parsedLink.type == ReferenceInputType.INSTAGRAM_REEL_URL ||
                                (parsedLink.type == ReferenceInputType.YOUTUBE_URL && kinSettings.isUsingOpenRouter)) &&
                                pickedRefClip == null,
                            enter = fadeIn() + expandVertically(),
                            exit = fadeOut() + shrinkVertically()
                        ) {
                            val msg = if (parsedLink.type == ReferenceInputType.INSTAGRAM_REEL_URL) {
                                "Instagram restricts direct URL reads. Attach a saved Reel or screen recording below."
                            } else {
                                "Kin OpenRouter analyzes uploaded clips. Attach a clip below, or use Built-in Gemini when prompted."
                            }
                            Text(
                                text = msg,
                                style = MaterialTheme.typography.bodySmall,
                                color = palette.warningAccent
                            )
                        }

                        // Compact Video Attachment Strip
                        if (pickedRefClip != null) {
                            val clip = pickedRefClip!!
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(10.dp))
                                    .background(palette.surfaceAlt)
                                    .padding(horizontal = 12.dp, vertical = 10.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                                    modifier = Modifier.weight(1f)
                                ) {
                                    Icon(
                                        imageVector = Icons.Outlined.VideoFile,
                                        contentDescription = "Reference clip",
                                        tint = palette.primaryAccent,
                                        modifier = Modifier.size(18.dp)
                                    )
                                    Column {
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
                                }
                                IconButton(
                                    onClick = viewModel::clearReferenceClip,
                                    modifier = Modifier.testTag("clear_ref_clip_button")
                                ) {
                                    Icon(
                                        imageVector = Icons.Outlined.Clear,
                                        contentDescription = "Remove reference clip",
                                        tint = palette.textSecondary
                                    )
                                }
                            }
                        } else {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(10.dp))
                                    .background(palette.surfaceAlt.copy(alpha = 0.7f))
                                    .clickable {
                                        pickRefVideoLauncher.launch(
                                            PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.VideoOnly)
                                        )
                                    }
                                    .padding(horizontal = 12.dp, vertical = 12.dp)
                                    .testTag("pick_reference_clip_button"),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                                ) {
                                    Icon(
                                        imageVector = Icons.Outlined.VideoFile,
                                        contentDescription = null,
                                        tint = palette.textSecondary,
                                        modifier = Modifier.size(18.dp)
                                    )
                                    Text(
                                        text = stringResource(R.string.pick_reference_clip),
                                        style = MaterialTheme.typography.bodyMedium,
                                        color = palette.textPrimary
                                    )
                                }
                                Text(
                                    text = "Browse",
                                    style = MaterialTheme.typography.labelLarge,
                                    color = palette.textSecondary
                                )
                            }
                        }

                        Button(
                            onClick = { viewModel.analyzeReference(context) },
                            enabled = !isRunning,
                            shape = RoundedCornerShape(10.dp),
                            colors = ButtonDefaults.buttonColors(
                                containerColor = palette.inkButton,
                                contentColor = palette.onInkButton
                            ),
                            interactionSource = analyzeBtnInteraction,
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(48.dp)
                                .bouncyPress(analyzeBtnInteraction)
                                .testTag("analyze_button")
                        ) {
                            Text(
                                text = if (isRunning) "Analyzing..." else stringResource(R.string.analyze_button),
                                style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold)
                            )
                        }
                    }
                }
            }

            // Live Step-by-Step Progress + Skeleton + Error States
            when (val state = analysisState) {
                is UiState.Loading, is UiState.Streaming -> {
                    item {
                        StepChecklistProgressCard(
                            progressState = analysisProgress,
                            onSwitchFastFallback = {
                                viewModel.analyzeReference(context, preferFastFallback = true)
                            },
                            onCancel = viewModel::cancelActiveAnalysis
                        )
                    }
                    item {
                        AnalysisSkeletonLoader()
                    }
                }
                is UiState.Error -> {
                    if (analysisProgress.steps.isNotEmpty()) {
                        item {
                            StepChecklistProgressCard(progressState = analysisProgress)
                        }
                    }
                    item {
                        ResilientErrorCard(
                            errorInfo = state.richError,
                            onRetry = { viewModel.analyzeReference(context) },
                            onFastModelRetry = { viewModel.analyzeReference(context, preferFastFallback = true) },
                            onGeminiFallback = { viewModel.analyzeReference(context, forceBuiltInGemini = true) },
                            onPickLocalClip = {
                                pickRefVideoLauncher.launch(
                                    PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.VideoOnly)
                                )
                            },
                            onOpenKinSettings = onOpenSettings
                        )
                    }
                }
                else -> Unit
            }

            // Architectural Blueprint Spec Sheet
            val blueprint = activeBlueprint
            if (blueprint != null && !isRunning) {
                item {
                    BlueprintSpecSheet(
                        blueprint = blueprint,
                        onSaveCloud = viewModel::saveActiveBlueprintToCloud,
                        onRecreate = onOpenRemixSetup
                    )
                }

                item {
                    ShotSheetSection(shots = blueprint.shots)
                }
            }

            // 3. Curated 1-Tap Style Starters
            item {
                HomeQuickStartShelf(
                    activeBlueprintTitle = activeBlueprint?.title,
                    onSelectPreset = { preset ->
                        viewModel.selectPresetBlueprint(preset, kinSettings.preferredNiche)
                        scope.launch { listState.animateScrollToItem(2) }
                    }
                )
            }

            // 4. Recent Cloud Blueprints Quick Shelf
            if (savedBlueprints.isNotEmpty()) {
                item {
                    HomeRecentBlueprintsShelf(
                        blueprints = savedBlueprints,
                        onSelectBlueprint = { bp ->
                            viewModel.selectPresetBlueprint(bp, kinSettings.preferredNiche)
                            scope.launch { listState.animateScrollToItem(2) }
                        }
                    )
                }
            }

            item { Spacer(modifier = Modifier.height(24.dp)) }
        }
    }
}

@Composable
private fun BlueprintSpecSheet(
    blueprint: StyleBlueprint,
    onSaveCloud: () -> Unit,
    onRecreate: () -> Unit,
) {
    val palette = StudioTheme.colors
    val saveInteraction = remember { MutableInteractionSource() }
    val recreateInteraction = remember { MutableInteractionSource() }

    Surface(
        color = palette.surface,
        border = BorderStroke(1.dp, palette.hairline),
        shape = RoundedCornerShape(14.dp),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column {
            Column(
                modifier = Modifier.padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = blueprint.platformEnum.label,
                        style = MaterialTheme.typography.labelMedium,
                        color = palette.textSecondary
                    )
                    if (blueprint.id.isNotBlank()) {
                        Text(
                            text = "Synced",
                            style = MaterialTheme.typography.labelSmall,
                            color = palette.successAccent
                        )
                    }
                }
                Text(
                    text = blueprint.title,
                    style = MaterialTheme.typography.headlineSmall,
                    color = palette.textPrimary
                )
                Text(
                    text = blueprint.overallSummary,
                    style = MaterialTheme.typography.bodyMedium,
                    color = palette.textSecondary
                )
            }

            HorizontalDivider(color = palette.hairline)

            // 3-Column Metric Strip
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(IntrinsicSize.Min)
            ) {
                MetricCell(
                    label = "Cadence",
                    value = "${blueprint.estimatedBpm} BPM",
                    modifier = Modifier.weight(1f)
                )
                VerticalDivider(color = palette.hairline, modifier = Modifier.fillMaxHeight())
                MetricCell(
                    label = "Length",
                    value = formatDurationSec(blueprint.totalDurationMs),
                    modifier = Modifier.weight(1f)
                )
                VerticalDivider(color = palette.hairline, modifier = Modifier.fillMaxHeight())
                MetricCell(
                    label = "Frame",
                    value = blueprint.aspectRatio,
                    modifier = Modifier.weight(1f)
                )
            }

            HorizontalDivider(color = palette.hairline)

            // Monochrome Beat Rhythm Strip with single Vermilion hook block
            Column(
                modifier = Modifier.padding(horizontal = 16.dp, vertical = 14.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text(
                        text = "Rhythm · ${blueprint.pacingStyle}",
                        style = MaterialTheme.typography.labelMedium,
                        color = palette.textSecondary
                    )
                    Text(
                        text = "${blueprint.shots.size} cuts",
                        style = MonoTimecodeStyle,
                        color = palette.textMuted
                    )
                }
                PacingRhythmVisualizer(shots = blueprint.shots)
            }

            HorizontalDivider(color = palette.hairline)

            // Action Strip (prominent above technical notes & never obscured by bottom snackbars)
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(16.dp),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                OutlinedButton(
                    onClick = onSaveCloud,
                    shape = RoundedCornerShape(10.dp),
                    border = BorderStroke(1.dp, palette.hairline),
                    interactionSource = saveInteraction,
                    modifier = Modifier
                        .weight(1f)
                        .height(46.dp)
                        .bouncyPress(saveInteraction)
                        .testTag("save_blueprint_button")
                ) {
                    Icon(
                        imageVector = Icons.Outlined.BookmarkAdded,
                        contentDescription = null,
                        tint = palette.textPrimary,
                        modifier = Modifier.size(16.dp)
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(
                        text = if (blueprint.id.isBlank()) stringResource(R.string.save_blueprint_cta) else "Saved",
                        color = palette.textPrimary,
                        maxLines = 1
                    )
                }

                Button(
                    onClick = onRecreate,
                    shape = RoundedCornerShape(10.dp),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = palette.primaryAccent,
                        contentColor = palette.onPrimaryAccent
                    ),
                    interactionSource = recreateInteraction,
                    modifier = Modifier
                        .weight(1.4f)
                        .height(46.dp)
                        .bouncyPress(recreateInteraction)
                        .testTag("recreate_cta")
                ) {
                    Icon(
                        imageVector = Icons.Outlined.MovieCreation,
                        contentDescription = null,
                        modifier = Modifier.size(16.dp)
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(
                        text = stringResource(R.string.recreate_cta),
                        fontWeight = FontWeight.SemiBold,
                        maxLines = 1
                    )
                }
            }

            HorizontalDivider(color = palette.hairline)

            // Spec Key-Value Notes
            Column(
                modifier = Modifier.padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                SpecNoteRow(label = "Hook", value = blueprint.hookStrategy)
                SpecNoteRow(label = "Color", value = blueprint.colorGradingProfile)
                SpecNoteRow(label = "Audio", value = blueprint.audioCueSummary)
                SpecNoteRow(label = "Captions", value = blueprint.captionStyle)
            }
        }
    }
}

@Composable
private fun MetricCell(
    label: String,
    value: String,
    modifier: Modifier = Modifier,
) {
    val palette = StudioTheme.colors
    Column(
        modifier = modifier.padding(horizontal = 12.dp, vertical = 12.dp),
        verticalArrangement = Arrangement.spacedBy(2.dp)
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.bodySmall,
            color = palette.textMuted
        )
        Text(
            text = value,
            style = MonoTimecodeStyle,
            color = palette.textPrimary
        )
    }
}

@Composable
private fun PacingRhythmVisualizer(shots: List<BlueprintShot>) {
    val palette = StudioTheme.colors
    val total = shots.sumOf { it.durationMs }.coerceAtLeast(1L).toFloat()
    Canvas(
        modifier = Modifier
            .fillMaxWidth()
            .height(10.dp)
            .clip(RoundedCornerShape(3.dp))
            .background(palette.surfaceAlt)
    ) {
        var xCursor = 0f
        val gap = 2.dp.toPx()
        val usableWidth = (size.width - gap * (shots.size - 1).coerceAtLeast(0)).coerceAtLeast(1f)
        shots.forEachIndexed { idx, shot ->
            val segW = (shot.durationMs / total) * usableWidth
            val color = when {
                idx == 0 -> palette.primaryAccent
                idx % 2 == 1 -> palette.textPrimary.copy(alpha = 0.72f)
                else -> palette.textSecondary.copy(alpha = 0.55f)
            }
            drawRoundRect(
                color = color,
                topLeft = Offset(xCursor, 0f),
                size = Size(segW.coerceAtLeast(4f), size.height),
                cornerRadius = CornerRadius(2.dp.toPx(), 2.dp.toPx())
            )
            xCursor += segW + gap
        }
    }
}

@Composable
private fun SpecNoteRow(label: String, value: String) {
    val palette = StudioTheme.colors
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(12.dp),
        verticalAlignment = Alignment.Top
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelMedium,
            color = palette.textMuted,
            modifier = Modifier.width(64.dp)
        )
        Text(
            text = value,
            style = MaterialTheme.typography.bodySmall,
            color = palette.textPrimary,
            modifier = Modifier.weight(1f)
        )
    }
}

@Composable
private fun ShotSheetSection(shots: List<BlueprintShot>) {
    val palette = StudioTheme.colors
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Text(
            text = "Shot Breakdown",
            style = MaterialTheme.typography.titleMedium,
            color = palette.textPrimary
        )
        Surface(
            color = palette.surface,
            border = BorderStroke(1.dp, palette.hairline),
            shape = RoundedCornerShape(14.dp),
            modifier = Modifier.fillMaxWidth()
        ) {
            Column {
                shots.forEachIndexed { idx, shot ->
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 16.dp, vertical = 12.dp),
                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                        verticalAlignment = Alignment.Top
                    ) {
                        Text(
                            text = String.format(Locale.US, "%02d", idx + 1),
                            style = MonoTimecodeStyle,
                            color = if (idx == 0) palette.primaryAccent else palette.textMuted,
                            modifier = Modifier.padding(top = 2.dp)
                        )
                        Column(
                            modifier = Modifier.weight(1f),
                            verticalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    text = shot.shotType,
                                    style = MaterialTheme.typography.titleSmall,
                                    color = palette.textPrimary,
                                    modifier = Modifier.weight(1f)
                                )
                                Text(
                                    text = "${formatDurationSec(shot.durationMs)} · ${shot.speedMultiplier}x",
                                    style = MonoTimecodeStyle,
                                    color = palette.textSecondary
                                )
                            }
                            if (shot.visualDescription.isNotBlank()) {
                                Text(
                                    text = shot.visualDescription,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = palette.textSecondary
                                )
                            }
                            Text(
                                text = buildString {
                                    append("${shot.cameraMotion} → ${shot.transitionType}")
                                    if (shot.captionHint.isNotBlank()) {
                                        append(" · \"${shot.captionHint}\"")
                                    }
                                },
                                style = MaterialTheme.typography.labelSmall,
                                color = palette.textMuted,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }
                    if (idx < shots.lastIndex) {
                        HorizontalDivider(
                            color = palette.hairline,
                            modifier = Modifier.padding(horizontal = 16.dp)
                        )
                    }
                }
            }
        }
    }
}

fun formatDurationSec(ms: Long): String {
    val sec = ms / 1000.0
    return String.format(Locale.US, "%.2fs", sec)
}
