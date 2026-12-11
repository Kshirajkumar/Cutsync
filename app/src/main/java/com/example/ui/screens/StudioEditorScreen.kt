package com.example.ui.screens

import android.content.Intent
import android.net.Uri
import android.view.ViewGroup
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.annotation.OptIn
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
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
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowLeft
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.outlined.CheckCircle
import androidx.compose.material.icons.outlined.CloudDone
import androidx.compose.material.icons.outlined.Delete
import androidx.compose.material.icons.outlined.FileDownload
import androidx.compose.material.icons.outlined.Pause
import androidx.compose.material.icons.outlined.PlayArrow
import androidx.compose.material.icons.outlined.Replay
import androidx.compose.material.icons.outlined.Share
import androidx.compose.material.icons.outlined.SwapHoriz
import androidx.compose.material.icons.outlined.Tune
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.RangeSlider
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.media3.common.PlaybackException
import androidx.media3.common.Player
import androidx.media3.common.util.UnstableApi
import androidx.media3.transformer.CompositionPlayer
import androidx.media3.ui.PlayerView
import com.example.R
import com.example.media.Media3CompositionEngine
import com.example.model.CaptionPlacement
import com.example.model.ColorMood
import com.example.model.ExportState
import com.example.model.RemixProject
import com.example.model.TimelineSlot
import com.example.model.ZoomEffect
import com.example.ui.components.bouncyPress
import com.example.ui.theme.CinemaBlack
import com.example.ui.theme.MonoTimecodeStyle
import com.example.ui.theme.StudioTheme
import com.example.viewmodel.CutSyncViewModel
import kotlinx.coroutines.delay
import java.util.Locale

@kotlin.OptIn(ExperimentalLayoutApi::class)
@Composable
fun StudioEditorScreen(
    viewModel: CutSyncViewModel,
    onNavigateToAnalyze: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val context = LocalContext.current
    val palette = StudioTheme.colors
    val activeProject by viewModel.activeProject.collectAsStateWithLifecycle()
    val exportState by viewModel.exportState.collectAsStateWithLifecycle()

    val project = activeProject
    if (project == null) {
        EmptyStudioState(onNavigateToAnalyze = onNavigateToAnalyze, modifier = modifier)
        return
    }

    var selectedSlotIndex by remember(project.id) { mutableIntStateOf(0) }
    val safeSlotIndex = selectedSlotIndex.coerceIn(0, (project.slots.size - 1).coerceAtLeast(0))
    val selectedSlot = project.slots.getOrNull(safeSlotIndex)
    var inspectorTab by remember { mutableIntStateOf(0) }

    val relinkLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia()
    ) { uri ->
        if (uri != null) {
            viewModel.relinkSlotClip(context, safeSlotIndex, uri)
        }
    }

    val exportInteraction = remember { MutableInteractionSource() }

    Box(
        modifier = modifier
            .fillMaxSize()
            .background(palette.background),
        contentAlignment = Alignment.TopCenter
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .widthIn(max = 720.dp)
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp, vertical = 12.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            // Top Toolbar: Title, Cloud Sync, Export
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = project.title,
                        style = MaterialTheme.typography.titleLarge,
                        color = palette.textPrimary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        text = "${project.slots.size} cuts · ${formatDurationSec(project.totalDurationMs)} · 9:16",
                        style = MonoTimecodeStyle,
                        color = palette.textSecondary
                    )
                }

                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    IconButton(
                        onClick = viewModel::saveActiveProjectChanges,
                        modifier = Modifier
                            .size(44.dp)
                            .clip(RoundedCornerShape(10.dp))
                            .border(1.dp, palette.hairline, RoundedCornerShape(10.dp))
                            .background(palette.surface)
                            .testTag("save_project_button")
                    ) {
                        Icon(
                            imageVector = Icons.Outlined.CloudDone,
                            contentDescription = "Save timeline to cloud",
                            tint = palette.textPrimary,
                            modifier = Modifier.size(18.dp)
                        )
                    }

                    Button(
                        onClick = { viewModel.exportActiveProject(context) },
                        shape = RoundedCornerShape(10.dp),
                        colors = ButtonDefaults.buttonColors(
                            containerColor = palette.primaryAccent,
                            contentColor = palette.onPrimaryAccent
                        ),
                        interactionSource = exportInteraction,
                        modifier = Modifier
                            .height(44.dp)
                            .bouncyPress(exportInteraction)
                            .testTag("export_mp4_button")
                    ) {
                        Icon(
                            imageVector = Icons.Outlined.FileDownload,
                            contentDescription = null,
                            modifier = Modifier.size(16.dp)
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(
                            text = stringResource(R.string.export_mp4_cta),
                            fontWeight = FontWeight.SemiBold
                        )
                    }
                }
            }

            // Live 9:16 Monitor Stage
            StudioPreviewPlayer(project = project)

            // Multi-Track Magnetic Timeline
            TimelineTracksCard(
                slots = project.slots,
                selectedIndex = safeSlotIndex,
                onSelectSlot = { selectedSlotIndex = it }
            )

            // Focused Tabbed Inspector (Trim / Motion / Grade / Caption)
            if (selectedSlot != null) {
                Surface(
                    color = palette.surface,
                    border = BorderStroke(1.dp, palette.hairline),
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        modifier = Modifier.padding(14.dp),
                        verticalArrangement = Arrangement.spacedBy(14.dp)
                    ) {
                        // Cut Header + Reorder/Swap/Delete
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = "Cut ${String.format(Locale.US, "%02d", selectedSlot.slotIndex + 1)} · ${selectedSlot.blueprintShotLabel}",
                                    style = MaterialTheme.typography.titleSmall,
                                    color = palette.textPrimary
                                )
                                Text(
                                    text = selectedSlot.sourceLabel,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = palette.textSecondary,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                            Row {
                                IconButton(
                                    onClick = {
                                        if (safeSlotIndex > 0) {
                                            viewModel.moveSlot(safeSlotIndex, safeSlotIndex - 1)
                                            selectedSlotIndex = safeSlotIndex - 1
                                        }
                                    },
                                    enabled = selectedSlot.slotIndex > 0,
                                    modifier = Modifier.testTag("move_slot_left_button")
                                ) {
                                    Icon(
                                        imageVector = Icons.AutoMirrored.Filled.KeyboardArrowLeft,
                                        contentDescription = "Move cut earlier"
                                    )
                                }
                                IconButton(
                                    onClick = {
                                        if (safeSlotIndex < project.slots.lastIndex) {
                                            viewModel.moveSlot(safeSlotIndex, safeSlotIndex + 1)
                                            selectedSlotIndex = safeSlotIndex + 1
                                        }
                                    },
                                    enabled = selectedSlot.slotIndex < project.slots.lastIndex,
                                    modifier = Modifier.testTag("move_slot_right_button")
                                ) {
                                    Icon(
                                        imageVector = Icons.AutoMirrored.Filled.KeyboardArrowRight,
                                        contentDescription = "Move cut later"
                                    )
                                }
                                IconButton(
                                    onClick = {
                                        relinkLauncher.launch(
                                            PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.VideoOnly)
                                        )
                                    },
                                    modifier = Modifier.testTag("replace_slot_button")
                                ) {
                                    Icon(
                                        imageVector = Icons.Outlined.SwapHoriz,
                                        contentDescription = "Replace clip",
                                        tint = palette.textPrimary
                                    )
                                }
                                IconButton(
                                    onClick = {
                                        viewModel.removeSlot(safeSlotIndex)
                                        selectedSlotIndex = (safeSlotIndex - 1).coerceAtLeast(0)
                                    },
                                    enabled = project.slots.size > 1,
                                    modifier = Modifier.testTag("remove_slot_button")
                                ) {
                                    Icon(
                                        imageVector = Icons.Outlined.Delete,
                                        contentDescription = "Remove cut",
                                        tint = palette.errorAccent
                                    )
                                }
                            }
                        }

                        // Inspector Sub-tabs
                        SingleChoiceSegmentedButtonRow(modifier = Modifier.fillMaxWidth()) {
                            listOf("Trim", "Motion", "Grade", "Caption").forEachIndexed { idx, label ->
                                SegmentedButton(
                                    selected = inspectorTab == idx,
                                    onClick = { inspectorTab = idx },
                                    shape = SegmentedButtonDefaults.itemShape(index = idx, count = 4),
                                    colors = SegmentedButtonDefaults.colors(
                                        activeContainerColor = palette.inkButton,
                                        activeContentColor = palette.onInkButton,
                                        inactiveContainerColor = palette.surfaceAlt,
                                        inactiveContentColor = palette.textSecondary
                                    ),
                                    modifier = Modifier.testTag("inspector_tab_$idx")
                                ) {
                                    Text(label, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                }
                            }
                        }

                        when (inspectorTab) {
                            0 -> TrimInspectorTab(
                                slot = selectedSlot,
                                onTrimChange = { startMs, endMs ->
                                    viewModel.updateSlot(safeSlotIndex) {
                                        it.copy(trimStartMs = startMs, trimEndMs = endMs)
                                    }
                                },
                                onSpeedChange = { speed ->
                                    viewModel.updateSlot(safeSlotIndex) {
                                        it.copy(speedMultiplier = speed)
                                    }
                                }
                            )
                            1 -> MotionInspectorTab(
                                slot = selectedSlot,
                                onZoomChange = { zoom ->
                                    viewModel.updateSlot(safeSlotIndex) {
                                        it.copy(zoomEffect = zoom.name)
                                    }
                                }
                            )
                            2 -> GradeInspectorTab(
                                selectedMood = project.colorMoodEnum,
                                onMoodChange = viewModel::updateProjectColorMood
                            )
                            3 -> CaptionInspectorTab(
                                caption = selectedSlot.overlayCaption,
                                placement = project.captionPlacementEnum,
                                onCaptionChange = { caption ->
                                    viewModel.updateSlot(safeSlotIndex) {
                                        it.copy(overlayCaption = caption.take(140))
                                    }
                                },
                                onPlacementChange = viewModel::updateProjectCaptionPlacement
                            )
                        }
                    }
                }
            }

            Spacer(modifier = Modifier.height(24.dp))
        }
    }

    ExportDialog(
        exportState = exportState,
        onCancelExport = viewModel::cancelExport,
        onDismiss = viewModel::dismissExportState,
        onShare = { uriString ->
            val shareIntent = Intent(Intent.ACTION_SEND).apply {
                type = "video/mp4"
                putExtra(Intent.EXTRA_STREAM, Uri.parse(uriString))
                addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
            }
            context.startActivity(Intent.createChooser(shareIntent, "Share CutSync Reel"))
        }
    )
}

@Composable
private fun TrimInspectorTab(
    slot: TimelineSlot,
    onTrimChange: (Long, Long) -> Unit,
    onSpeedChange: (Double) -> Unit,
) {
    val palette = StudioTheme.colors
    val maxDur = slot.clipDurationMs.coerceAtLeast(800L).toFloat()
    val startF = slot.trimStartMs.toFloat().coerceIn(0f, (maxDur - 350f).coerceAtLeast(0f))
    val endF = slot.trimEndMs.toFloat().coerceIn(startF + 350f, maxDur)

    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        Column {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Text(
                    text = "Trim window",
                    style = MaterialTheme.typography.labelMedium,
                    color = palette.textSecondary
                )
                Text(
                    text = "${formatDurationSec(slot.trimStartMs)} — ${formatDurationSec(slot.trimEndMs)}",
                    style = MonoTimecodeStyle,
                    color = palette.textPrimary
                )
            }
            RangeSlider(
                value = startF..endF,
                onValueChange = { range ->
                    val newStart = range.start.toLong().coerceAtLeast(0L)
                    val newEnd = range.endInclusive.toLong().coerceAtLeast(newStart + 350L)
                    onTrimChange(newStart, newEnd)
                },
                valueRange = 0f..maxDur,
                colors = SliderDefaults.colors(
                    thumbColor = palette.primaryAccent,
                    activeTrackColor = palette.primaryAccent,
                    inactiveTrackColor = palette.surfaceAlt
                )
            )
        }

        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Text(
                text = "Playback speed",
                style = MaterialTheme.typography.labelMedium,
                color = palette.textSecondary
            )
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                listOf(0.75, 1.0, 1.25, 1.5).forEach { spd ->
                    val selected = kotlin.math.abs(slot.speedMultiplier - spd) < 0.05
                    FilterChip(
                        selected = selected,
                        onClick = { onSpeedChange(spd) },
                        label = { Text("${spd}x", style = MonoTimecodeStyle) },
                        colors = FilterChipDefaults.filterChipColors(
                            selectedContainerColor = palette.inkButton,
                            selectedLabelColor = palette.onInkButton
                        ),
                        modifier = Modifier.testTag("speed_chip_$spd")
                    )
                }
            }
        }
    }
}

@kotlin.OptIn(ExperimentalLayoutApi::class)
@Composable
private fun MotionInspectorTab(
    slot: TimelineSlot,
    onZoomChange: (ZoomEffect) -> Unit,
) {
    val palette = StudioTheme.colors
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Text(
            text = "Camera motion preset",
            style = MaterialTheme.typography.labelMedium,
            color = palette.textSecondary
        )
        FlowRow(
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            ZoomEffect.entries.forEach { zoom ->
                val selected = slot.zoomEnum == zoom
                FilterChip(
                    selected = selected,
                    onClick = { onZoomChange(zoom) },
                    label = { Text(zoom.label) },
                    colors = FilterChipDefaults.filterChipColors(
                        selectedContainerColor = palette.inkButton,
                        selectedLabelColor = palette.onInkButton
                    ),
                    modifier = Modifier.testTag("zoom_chip_${zoom.name}")
                )
            }
        }
    }
}

@kotlin.OptIn(ExperimentalLayoutApi::class)
@Composable
private fun GradeInspectorTab(
    selectedMood: ColorMood,
    onMoodChange: (ColorMood) -> Unit,
) {
    val palette = StudioTheme.colors
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Text(
            text = "Color grade applied across timeline",
            style = MaterialTheme.typography.labelMedium,
            color = palette.textSecondary
        )
        FlowRow(
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            ColorMood.entries.forEach { mood ->
                val selected = selectedMood == mood
                FilterChip(
                    selected = selected,
                    onClick = { onMoodChange(mood) },
                    label = { Text(mood.label) },
                    colors = FilterChipDefaults.filterChipColors(
                        selectedContainerColor = palette.inkButton,
                        selectedLabelColor = palette.onInkButton
                    ),
                    modifier = Modifier.testTag("mood_chip_${mood.name}")
                )
            }
        }
    }
}

@Composable
private fun CaptionInspectorTab(
    caption: String,
    placement: CaptionPlacement,
    onCaptionChange: (String) -> Unit,
    onPlacementChange: (CaptionPlacement) -> Unit,
) {
    val palette = StudioTheme.colors
    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        OutlinedTextField(
            value = caption,
            onValueChange = onCaptionChange,
            label = { Text("Burned-in caption") },
            placeholder = { Text("Leave blank for no caption on this cut", color = palette.textMuted) },
            singleLine = true,
            colors = OutlinedTextFieldDefaults.colors(
                focusedBorderColor = palette.textPrimary,
                unfocusedBorderColor = palette.hairline,
                focusedLabelColor = palette.textPrimary,
                cursorColor = palette.primaryAccent
            ),
            modifier = Modifier
                .fillMaxWidth()
                .testTag("slot_caption_input")
        )
        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Text(
                text = "Vertical placement",
                style = MaterialTheme.typography.labelMedium,
                color = palette.textSecondary
            )
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                CaptionPlacement.entries.forEach { pos ->
                    val selected = placement == pos
                    FilterChip(
                        selected = selected,
                        onClick = { onPlacementChange(pos) },
                        label = { Text(pos.label) },
                        colors = FilterChipDefaults.filterChipColors(
                            selectedContainerColor = palette.inkButton,
                            selectedLabelColor = palette.onInkButton
                        ),
                        modifier = Modifier.testTag("caption_pos_${pos.name}")
                    )
                }
            }
        }
    }
}

@OptIn(UnstableApi::class)
@Composable
private fun StudioPreviewPlayer(project: RemixProject) {
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current
    val palette = StudioTheme.colors
    val hasValidClips = project.slots.any { it.sourceUriString.isNotBlank() }

    var isPlaying by remember { mutableStateOf(false) }
    var positionMs by remember { mutableLongStateOf(0L) }
    var durationMs by remember { mutableLongStateOf(project.totalDurationMs) }
    var previewError by remember { mutableStateOf<String?>(null) }

    val compositionSignature = remember(project) {
        project.colorMood + "|" + project.captionPlacement + "|" +
            project.slots.joinToString(";") {
                "${it.sourceUriString}:${it.trimStartMs}:${it.trimEndMs}:${it.speedMultiplier}:${it.zoomEffect}:${it.overlayCaption}"
            }
    }

    val compositionPlayer = remember(context) {
        runCatching { CompositionPlayer.Builder(context).build() }.getOrNull()
    }

    DisposableEffect(compositionPlayer, lifecycleOwner) {
        val player = compositionPlayer ?: return@DisposableEffect onDispose {}
        val listener = object : Player.Listener {
            override fun onIsPlayingChanged(playing: Boolean) {
                isPlaying = playing
            }

            override fun onPlayerError(error: PlaybackException) {
                previewError = error.localizedMessage ?: "Preview codec unavailable on this device; export still encodes to H.264."
            }
        }
        val lifecycleObserver = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_PAUSE) {
                player.pause()
            }
        }
        player.addListener(listener)
        lifecycleOwner.lifecycle.addObserver(lifecycleObserver)
        onDispose {
            lifecycleOwner.lifecycle.removeObserver(lifecycleObserver)
            player.removeListener(listener)
            player.release()
        }
    }

    LaunchedEffect(compositionSignature, hasValidClips, compositionPlayer) {
        val player = compositionPlayer ?: return@LaunchedEffect
        if (!hasValidClips) return@LaunchedEffect
        previewError = null
        try {
            val comp = Media3CompositionEngine.buildComposition(project)
            player.setComposition(comp)
            player.repeatMode = Player.REPEAT_MODE_ALL
            player.prepare()
            durationMs = project.totalDurationMs
        } catch (e: Exception) {
            previewError = e.localizedMessage ?: "Could not prepare live preview."
        }
    }

    LaunchedEffect(isPlaying, compositionPlayer) {
        val player = compositionPlayer ?: return@LaunchedEffect
        while (isPlaying) {
            positionMs = player.currentPosition.coerceAtLeast(0L)
            delay(100L)
        }
    }

    Surface(
        color = palette.surface,
        border = BorderStroke(1.dp, palette.hairline),
        shape = RoundedCornerShape(14.dp),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(CinemaBlack)
                    .padding(vertical = 12.dp),
                contentAlignment = Alignment.Center
            ) {
                Box(
                    modifier = Modifier
                        .widthIn(max = 220.dp)
                        .aspectRatio(9f / 16f)
                        .clip(RoundedCornerShape(8.dp))
                        .background(Color.Black),
                    contentAlignment = Alignment.Center
                ) {
                    if (hasValidClips && compositionPlayer != null) {
                        AndroidView(
                            factory = { ctx ->
                                PlayerView(ctx).apply {
                                    useController = false
                                    layoutParams = ViewGroup.LayoutParams(
                                        ViewGroup.LayoutParams.MATCH_PARENT,
                                        ViewGroup.LayoutParams.MATCH_PARENT
                                    )
                                    player = compositionPlayer
                                }
                            },
                            update = { view ->
                                if (view.player !== compositionPlayer) {
                                    view.player = compositionPlayer
                                }
                            },
                            modifier = Modifier.fillMaxSize()
                        )
                    }
                    if (previewError != null) {
                        Surface(
                            color = CinemaBlack.copy(alpha = 0.9f),
                            shape = RoundedCornerShape(8.dp),
                            modifier = Modifier.padding(10.dp)
                        ) {
                            Text(
                                text = previewError.orEmpty(),
                                style = MaterialTheme.typography.bodySmall,
                                color = palette.warningAccent,
                                modifier = Modifier.padding(10.dp)
                            )
                        }
                    }
                }
            }

            HorizontalDivider(color = palette.hairline)

            // Transport Bar
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 10.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Text(
                    text = formatTimecode(positionMs),
                    style = MonoTimecodeStyle,
                    color = palette.textPrimary
                )
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    IconButton(
                        onClick = {
                            runCatching { compositionPlayer?.seekTo(0L) }
                            positionMs = 0L
                        },
                        modifier = Modifier
                            .size(42.dp)
                            .clip(CircleShape)
                            .background(palette.surfaceAlt)
                            .testTag("preview_restart_button")
                    ) {
                        Icon(
                            imageVector = Icons.Outlined.Replay,
                            contentDescription = "Restart preview",
                            tint = palette.textPrimary,
                            modifier = Modifier.size(18.dp)
                        )
                    }
                    IconButton(
                        onClick = {
                            val player = compositionPlayer ?: return@IconButton
                            runCatching {
                                if (player.isPlaying) {
                                    player.pause()
                                } else {
                                    player.play()
                                }
                            }
                        },
                        modifier = Modifier
                            .size(42.dp)
                            .clip(CircleShape)
                            .background(palette.inkButton)
                            .testTag("preview_play_pause_button")
                    ) {
                        Icon(
                            imageVector = if (isPlaying) Icons.Outlined.Pause else Icons.Outlined.PlayArrow,
                            contentDescription = if (isPlaying) "Pause preview" else "Play preview",
                            tint = palette.onInkButton,
                            modifier = Modifier.size(20.dp)
                        )
                    }
                }
                Text(
                    text = formatTimecode(durationMs),
                    style = MonoTimecodeStyle,
                    color = palette.textMuted
                )
            }
        }
    }
}

@Composable
private fun TimelineTracksCard(
    slots: List<TimelineSlot>,
    selectedIndex: Int,
    onSelectSlot: (Int) -> Unit,
) {
    val palette = StudioTheme.colors
    Surface(
        color = palette.surface,
        border = BorderStroke(1.dp, palette.hairline),
        shape = RoundedCornerShape(14.dp),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(
            modifier = Modifier.padding(12.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "Timeline",
                    style = MaterialTheme.typography.titleSmall,
                    color = palette.textPrimary
                )
                Text(
                    text = "Tap a clip to edit",
                    style = MaterialTheme.typography.bodySmall,
                    color = palette.textMuted
                )
            }

            // Ruler ticks
            Canvas(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(10.dp)
            ) {
                val ticks = 24
                val step = size.width / ticks
                for (i in 0..ticks) {
                    val x = i * step
                    val tall = i % 4 == 0
                    drawLine(
                        color = if (tall) palette.textMuted else palette.hairline,
                        start = Offset(x, if (tall) 0f else 4.dp.toPx()),
                        end = Offset(x, size.height),
                        strokeWidth = 1.dp.toPx()
                    )
                }
            }

            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                slots.forEachIndexed { idx, slot ->
                    val isSelected = idx == selectedIndex
                    val cardWidth = ((slot.effectiveDurationMs / 1000f) * 64f).coerceIn(88f, 180f).dp

                    Column(
                        modifier = Modifier
                            .width(cardWidth)
                            .clip(RoundedCornerShape(8.dp))
                            .background(if (isSelected) palette.elevated else palette.surfaceAlt)
                            .border(
                                width = if (isSelected) 1.5.dp else 1.dp,
                                color = if (isSelected) palette.primaryAccent else palette.hairline,
                                shape = RoundedCornerShape(8.dp)
                            )
                            .clickable { onSelectSlot(idx) }
                            .padding(8.dp)
                            .testTag("timeline_slot_$idx"),
                        verticalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Text(
                                text = String.format(Locale.US, "%02d", idx + 1),
                                style = MonoTimecodeStyle,
                                color = if (isSelected) palette.primaryAccent else palette.textMuted
                            )
                            Text(
                                text = formatDurationSec(slot.effectiveDurationMs),
                                style = MaterialTheme.typography.labelSmall,
                                color = palette.textSecondary
                            )
                        }
                        Text(
                            text = slot.sourceLabel.ifBlank { "Clip ${idx + 1}" },
                            style = MaterialTheme.typography.bodySmall,
                            color = palette.textPrimary,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Text(
                            text = slot.overlayCaption.ifBlank { slot.blueprintShotLabel },
                            style = MaterialTheme.typography.labelSmall,
                            color = palette.textMuted,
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
private fun EmptyStudioState(
    onNavigateToAnalyze: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val palette = StudioTheme.colors
    val ctaInteraction = remember { MutableInteractionSource() }
    Box(
        modifier = modifier
            .fillMaxSize()
            .background(palette.background)
            .padding(24.dp),
        contentAlignment = Alignment.Center
    ) {
        Surface(
            color = palette.surface,
            border = BorderStroke(1.dp, palette.hairline),
            shape = RoundedCornerShape(14.dp),
            modifier = Modifier.widthIn(max = 440.dp)
        ) {
            Column(
                modifier = Modifier.padding(24.dp),
                horizontalAlignment = Alignment.Start,
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Icon(
                    imageVector = Icons.Outlined.Tune,
                    contentDescription = null,
                    tint = palette.textPrimary,
                    modifier = Modifier.size(32.dp)
                )
                Text(
                    text = "No Active Timeline",
                    style = MaterialTheme.typography.headlineSmall,
                    color = palette.textPrimary
                )
                Text(
                    text = "Analyze a reference Reel or open a saved project from your library to edit cuts and export MP4.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = palette.textSecondary
                )
                Button(
                    onClick = onNavigateToAnalyze,
                    shape = RoundedCornerShape(10.dp),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = palette.inkButton,
                        contentColor = palette.onInkButton
                    ),
                    interactionSource = ctaInteraction,
                    modifier = Modifier
                        .height(46.dp)
                        .bouncyPress(ctaInteraction)
                        .testTag("empty_studio_cta")
                ) {
                    Text(
                        text = "Analyze a Reference",
                        fontWeight = FontWeight.Medium
                    )
                }
            }
        }
    }
}

@Composable
private fun ExportDialog(
    exportState: ExportState,
    onCancelExport: () -> Unit,
    onDismiss: () -> Unit,
    onShare: (String) -> Unit,
) {
    if (exportState is ExportState.Idle) return
    val palette = StudioTheme.colors

    AlertDialog(
        onDismissRequest = {
            if (exportState !is ExportState.Exporting) onDismiss()
        },
        containerColor = palette.surface,
        title = {
            Text(
                text = when (exportState) {
                    is ExportState.Exporting -> "Rendering 9:16 MP4"
                    is ExportState.Completed -> "Export Complete"
                    is ExportState.Failed -> "Export Issue"
                    ExportState.Idle -> ""
                },
                style = MaterialTheme.typography.titleLarge,
                color = palette.textPrimary
            )
        },
        text = {
            when (exportState) {
                is ExportState.Exporting -> {
                    Column(
                        verticalArrangement = Arrangement.spacedBy(12.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        CircularProgressIndicator(color = palette.primaryAccent)
                        Text(
                            text = "${exportState.progressPercent}% encoded",
                            style = MonoTimecodeStyle,
                            color = palette.textPrimary
                        )
                        LinearProgressIndicator(
                            progress = { exportState.progressPercent / 100f },
                            modifier = Modifier.fillMaxWidth(),
                            color = palette.primaryAccent,
                            trackColor = palette.surfaceAlt
                        )
                    }
                }
                is ExportState.Completed -> {
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Outlined.CheckCircle,
                                contentDescription = "Exported",
                                tint = palette.successAccent
                            )
                            Text(
                                text = "Saved to Movies/CutSync",
                                style = MaterialTheme.typography.titleSmall,
                                color = palette.successAccent
                            )
                        }
                        Text(
                            text = exportState.displayName,
                            style = MonoTimecodeStyle,
                            color = palette.textSecondary
                        )
                    }
                }
                is ExportState.Failed -> {
                    Text(
                        text = exportState.message,
                        style = MaterialTheme.typography.bodyMedium,
                        color = palette.errorAccent
                    )
                }
                ExportState.Idle -> Unit
            }
        },
        confirmButton = {
            when (exportState) {
                is ExportState.Completed -> {
                    Button(
                        onClick = { onShare(exportState.contentUri) },
                        colors = ButtonDefaults.buttonColors(
                            containerColor = palette.inkButton,
                            contentColor = palette.onInkButton
                        )
                    ) {
                        Icon(
                            imageVector = Icons.Outlined.Share,
                            contentDescription = null,
                            modifier = Modifier.size(16.dp)
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("Share MP4", fontWeight = FontWeight.Medium)
                    }
                }
                is ExportState.Exporting -> {
                    TextButton(onClick = {
                        onCancelExport()
                        onDismiss()
                    }) {
                        Text("Cancel", color = palette.errorAccent)
                    }
                }
                is ExportState.Failed -> {
                    TextButton(onClick = onDismiss) {
                        Text("Close", color = palette.textPrimary)
                    }
                }
                ExportState.Idle -> Unit
            }
        },
        dismissButton = {
            if (exportState is ExportState.Completed) {
                OutlinedButton(onClick = onDismiss) {
                    Text("Done", color = palette.textPrimary)
                }
            }
        }
    )
}

private fun formatTimecode(ms: Long): String {
    val totalTenths = (ms / 100L).coerceAtLeast(0L)
    val secs = totalTenths / 10L
    val tenths = totalTenths % 10L
    val mins = secs / 60L
    val remSecs = secs % 60L
    return String.format(Locale.US, "%02d:%02d.%d", mins, remSecs, tenths)
}
