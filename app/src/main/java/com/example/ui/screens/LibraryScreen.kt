package com.example.ui.screens

import android.content.Intent
import android.net.Uri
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
import androidx.compose.material.icons.automirrored.filled.OpenInNew
import androidx.compose.material.icons.outlined.DeleteOutline
import androidx.compose.material.icons.outlined.MovieCreation
import androidx.compose.material.icons.outlined.Share
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.R
import com.example.model.ProjectStatus
import com.example.model.RemixProject
import com.example.model.StyleBlueprint
import com.example.model.UiState
import com.example.ui.components.LibrarySkeletonLoader
import com.example.ui.components.bouncyPress
import com.example.ui.theme.MonoTimecodeStyle
import com.example.ui.theme.StudioTheme
import com.example.viewmodel.CutSyncViewModel

@Composable
fun LibraryScreen(
    viewModel: CutSyncViewModel,
    onRecreateBlueprint: (StyleBlueprint) -> Unit,
    onOpenProject: (RemixProject) -> Unit,
    onGoToAnalyze: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val context = LocalContext.current
    val palette = StudioTheme.colors
    val blueprintsState by viewModel.blueprintsState.collectAsStateWithLifecycle()
    val projectsState by viewModel.projectsState.collectAsStateWithLifecycle()
    var selectedTab by remember { mutableIntStateOf(0) }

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
                .testTag("library_list"),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            item {
                Spacer(modifier = Modifier.height(6.dp))
                Text(
                    text = "Library",
                    style = MaterialTheme.typography.headlineMedium,
                    color = palette.textPrimary
                )
                Spacer(modifier = Modifier.height(10.dp))
                SingleChoiceSegmentedButtonRow(modifier = Modifier.fillMaxWidth()) {
                    listOf("Blueprints", "Projects").forEachIndexed { idx, label ->
                        SegmentedButton(
                            selected = selectedTab == idx,
                            onClick = { selectedTab = idx },
                            shape = SegmentedButtonDefaults.itemShape(index = idx, count = 2),
                            colors = SegmentedButtonDefaults.colors(
                                activeContainerColor = palette.inkButton,
                                activeContentColor = palette.onInkButton,
                                inactiveContainerColor = palette.surface,
                                inactiveContentColor = palette.textSecondary
                            ),
                            modifier = Modifier.testTag("library_tab_$idx")
                        ) {
                            Text(label)
                        }
                    }
                }
            }

            if (selectedTab == 0) {
                when (val state = blueprintsState) {
                    is UiState.Loading -> {
                        item { LibrarySkeletonLoader() }
                    }
                    is UiState.Error -> {
                        item { ErrorBannerCard(message = state.message) }
                    }
                    is UiState.Success -> {
                        if (state.data.isEmpty()) {
                            item {
                                EmptyLibraryCard(
                                    title = "No Style Blueprints",
                                    subtitle = "Analyze a YouTube Short or Reel clip to save its cut rhythm and reuse it anytime.",
                                    ctaLabel = "Analyze a Reference",
                                    onAction = onGoToAnalyze
                                )
                            }
                        } else {
                            item {
                                Surface(
                                    color = palette.surface,
                                    border = BorderStroke(1.dp, palette.hairline),
                                    shape = RoundedCornerShape(14.dp),
                                    modifier = Modifier.fillMaxWidth()
                                ) {
                                    Column {
                                        state.data.forEachIndexed { idx, blueprint ->
                                            SavedBlueprintRow(
                                                blueprint = blueprint,
                                                onRecreate = { onRecreateBlueprint(blueprint) },
                                                onDelete = { viewModel.deleteBlueprint(blueprint.id) }
                                            )
                                            if (idx < state.data.lastIndex) {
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
                    }
                    else -> Unit
                }
            } else {
                when (val state = projectsState) {
                    is UiState.Loading -> {
                        item { LibrarySkeletonLoader() }
                    }
                    is UiState.Error -> {
                        item { ErrorBannerCard(message = state.message) }
                    }
                    is UiState.Success -> {
                        if (state.data.isEmpty()) {
                            item {
                                EmptyLibraryCard(
                                    title = "No Remix Projects",
                                    subtitle = "Select a blueprint and map your footage to build an editable timeline.",
                                    ctaLabel = "Start a Remix",
                                    onAction = onGoToAnalyze
                                )
                            }
                        } else {
                            item {
                                Surface(
                                    color = palette.surface,
                                    border = BorderStroke(1.dp, palette.hairline),
                                    shape = RoundedCornerShape(14.dp),
                                    modifier = Modifier.fillMaxWidth()
                                ) {
                                    Column {
                                        state.data.forEachIndexed { idx, project ->
                                            SavedProjectRow(
                                                project = project,
                                                onOpen = { onOpenProject(project) },
                                                onDelete = { viewModel.deleteProject(project.id) },
                                                onShareExported = { uri ->
                                                    val intent = Intent(Intent.ACTION_SEND).apply {
                                                        type = "video/mp4"
                                                        putExtra(Intent.EXTRA_STREAM, Uri.parse(uri))
                                                        addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
                                                    }
                                                    context.startActivity(Intent.createChooser(intent, "Share Exported Reel"))
                                                }
                                            )
                                            if (idx < state.data.lastIndex) {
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
                    }
                    else -> Unit
                }
            }

            item { Spacer(modifier = Modifier.height(24.dp)) }
        }
    }
}

@Composable
private fun SavedBlueprintRow(
    blueprint: StyleBlueprint,
    onRecreate: () -> Unit,
    onDelete: () -> Unit,
) {
    val palette = StudioTheme.colors
    val btnInteraction = remember { MutableInteractionSource() }
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = blueprint.platformEnum.label,
                    style = MaterialTheme.typography.labelSmall,
                    color = palette.textMuted
                )
                Text(
                    text = blueprint.title,
                    style = MaterialTheme.typography.titleMedium,
                    color = palette.textPrimary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
            IconButton(
                onClick = onDelete,
                modifier = Modifier.testTag("delete_blueprint_${blueprint.id}")
            ) {
                Icon(
                    imageVector = Icons.Outlined.DeleteOutline,
                    contentDescription = "Delete blueprint",
                    tint = palette.textSecondary
                )
            }
        }
        Text(
            text = blueprint.overallSummary,
            style = MaterialTheme.typography.bodySmall,
            color = palette.textSecondary,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis
        )
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = "${blueprint.shots.size} shots · ${blueprint.estimatedBpm} BPM · ${formatDurationSec(blueprint.totalDurationMs)}",
                style = MonoTimecodeStyle,
                color = palette.textMuted
            )
            Button(
                onClick = onRecreate,
                shape = RoundedCornerShape(8.dp),
                colors = ButtonDefaults.buttonColors(
                    containerColor = palette.inkButton,
                    contentColor = palette.onInkButton
                ),
                interactionSource = btnInteraction,
                modifier = Modifier
                    .height(38.dp)
                    .bouncyPress(btnInteraction)
                    .testTag("recreate_blueprint_${blueprint.id}")
            ) {
                Icon(
                    imageVector = Icons.Outlined.MovieCreation,
                    contentDescription = null,
                    modifier = Modifier.size(15.dp)
                )
                Spacer(modifier = Modifier.width(6.dp))
                Text("Recreate", style = MaterialTheme.typography.labelLarge)
            }
        }
    }
}

@Composable
private fun SavedProjectRow(
    project: RemixProject,
    onOpen: () -> Unit,
    onDelete: () -> Unit,
    onShareExported: (String) -> Unit,
) {
    val palette = StudioTheme.colors
    val openInteraction = remember { MutableInteractionSource() }
    val isExported = project.statusEnum == ProjectStatus.EXPORTED

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = project.statusEnum.label,
                    style = MaterialTheme.typography.labelSmall,
                    color = if (isExported) palette.successAccent else palette.textMuted
                )
                Text(
                    text = project.title,
                    style = MaterialTheme.typography.titleMedium,
                    color = palette.textPrimary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
            IconButton(
                onClick = onDelete,
                modifier = Modifier.testTag("delete_project_${project.id}")
            ) {
                Icon(
                    imageVector = Icons.Outlined.DeleteOutline,
                    contentDescription = "Delete project",
                    tint = palette.textSecondary
                )
            }
        }

        Text(
            text = "${project.blueprintTitle} · ${project.slots.size} cuts · ${formatDurationSec(project.totalDurationMs)}",
            style = MonoTimecodeStyle,
            color = palette.textSecondary
        )

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            if (!project.lastExportedUri.isNullOrBlank()) {
                OutlinedButton(
                    onClick = { onShareExported(project.lastExportedUri) },
                    shape = RoundedCornerShape(8.dp),
                    border = BorderStroke(1.dp, palette.hairline),
                    modifier = Modifier.weight(1f)
                ) {
                    Icon(
                        imageVector = Icons.Outlined.Share,
                        contentDescription = null,
                        tint = palette.textPrimary,
                        modifier = Modifier.size(15.dp)
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text("Share MP4", color = palette.textPrimary)
                }
            }
            Button(
                onClick = onOpen,
                shape = RoundedCornerShape(8.dp),
                colors = ButtonDefaults.buttonColors(
                    containerColor = palette.inkButton,
                    contentColor = palette.onInkButton
                ),
                interactionSource = openInteraction,
                modifier = Modifier
                    .weight(1f)
                    .bouncyPress(openInteraction)
                    .testTag("open_project_${project.id}")
            ) {
                Icon(
                    imageVector = Icons.AutoMirrored.Filled.OpenInNew,
                    contentDescription = null,
                    modifier = Modifier.size(15.dp)
                )
                Spacer(modifier = Modifier.width(6.dp))
                Text("Open Studio", fontWeight = FontWeight.Medium)
            }
        }
    }
}

@Composable
private fun EmptyLibraryCard(
    title: String,
    subtitle: String,
    ctaLabel: String,
    onAction: () -> Unit,
) {
    val palette = StudioTheme.colors
    val ctaInteraction = remember { MutableInteractionSource() }
    Surface(
        color = palette.surface,
        border = BorderStroke(1.dp, palette.hairline),
        shape = RoundedCornerShape(14.dp),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(
            modifier = Modifier.padding(18.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Image(
                painter = painterResource(id = R.drawable.img_empty_library),
                contentDescription = title,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(156.dp)
                    .clip(RoundedCornerShape(10.dp)),
                contentScale = ContentScale.Crop
            )
            Text(
                text = title,
                style = MaterialTheme.typography.titleLarge,
                color = palette.textPrimary
            )
            Text(
                text = subtitle,
                style = MaterialTheme.typography.bodyMedium,
                color = palette.textSecondary
            )
            Button(
                onClick = onAction,
                shape = RoundedCornerShape(10.dp),
                colors = ButtonDefaults.buttonColors(
                    containerColor = palette.inkButton,
                    contentColor = palette.onInkButton
                ),
                interactionSource = ctaInteraction,
                modifier = Modifier
                    .height(46.dp)
                    .bouncyPress(ctaInteraction)
                    .testTag("empty_library_cta")
            ) {
                Text(ctaLabel, fontWeight = FontWeight.Medium)
            }
        }
    }
}

@Composable
private fun ErrorBannerCard(message: String) {
    val palette = StudioTheme.colors
    Surface(
        color = palette.errorAccent.copy(alpha = 0.08f),
        border = BorderStroke(1.dp, palette.errorAccent.copy(alpha = 0.4f)),
        shape = RoundedCornerShape(12.dp),
        modifier = Modifier.fillMaxWidth()
    ) {
        Text(
            text = message,
            style = MaterialTheme.typography.bodyMedium,
            color = palette.errorAccent,
            modifier = Modifier.padding(14.dp)
        )
    }
}
