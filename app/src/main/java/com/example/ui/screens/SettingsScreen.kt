package com.example.ui.screens

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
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
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.Logout
import androidx.compose.material.icons.outlined.Add
import androidx.compose.material.icons.outlined.DarkMode
import androidx.compose.material.icons.outlined.DeleteOutline
import androidx.compose.material.icons.outlined.Key
import androidx.compose.material.icons.outlined.LightMode
import androidx.compose.material.icons.outlined.Refresh
import androidx.compose.material.icons.outlined.SettingsBrightness
import androidx.compose.material.icons.outlined.Visibility
import androidx.compose.material.icons.outlined.VisibilityOff
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.RadioButton
import androidx.compose.material3.RadioButtonDefaults
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.model.KinApiKeyProfile
import com.example.model.OpenRouterModelOption
import com.example.model.ThemePreference
import com.example.model.UiState
import com.example.ui.components.bouncyPress
import com.example.ui.theme.MonoTimecodeStyle
import com.example.ui.theme.StudioTheme
import com.example.viewmodel.SettingsViewModel

@Composable
fun SettingsScreen(
    settingsViewModel: SettingsViewModel,
    userDisplayName: String,
    userEmail: String,
    onBack: () -> Unit,
    onOpenLogout: () -> Unit = {},
    modifier: Modifier = Modifier,
) {
    val context = LocalContext.current
    val palette = StudioTheme.colors
    val settings by settingsViewModel.settingsState.collectAsStateWithLifecycle()
    val keyOpState by settingsViewModel.keyOperationState.collectAsStateWithLifecycle()
    val refreshingKeyId by settingsViewModel.refreshingKeyId.collectAsStateWithLifecycle()

    var keyLabelInput by remember { mutableStateOf("") }
    var apiKeyInput by remember { mutableStateOf("") }
    var revealKeyInput by remember { mutableStateOf(false) }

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
        ) {
            // Pinned Top Header Row
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 20.dp, vertical = 12.dp)
            ) {
                IconButton(
                    onClick = onBack,
                    modifier = Modifier.testTag("settings_back_button")
                ) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                        contentDescription = "Back",
                        tint = palette.textPrimary
                    )
                }
                Column {
                    Text(
                        text = "Settings",
                        style = MaterialTheme.typography.headlineSmall,
                        color = palette.textPrimary
                    )
                    Text(
                        text = "Appearance & Kin OpenRouter models",
                        style = MaterialTheme.typography.bodySmall,
                        color = palette.textSecondary
                    )
                }
            }

            LazyColumn(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(horizontal = 20.dp)
                    .testTag("settings_list"),
                verticalArrangement = Arrangement.spacedBy(18.dp)
            ) {

            // 1. Appearance Switcher
            item {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(
                        text = "Appearance",
                        style = MaterialTheme.typography.titleSmall,
                        color = palette.textPrimary
                    )
                    SingleChoiceSegmentedButtonRow(modifier = Modifier.fillMaxWidth()) {
                        ThemePreference.entries.forEachIndexed { idx, pref ->
                            val selected = settings.themePreference == pref
                            val icon = when (pref) {
                                ThemePreference.SYSTEM -> Icons.Outlined.SettingsBrightness
                                ThemePreference.LIGHT -> Icons.Outlined.LightMode
                                ThemePreference.DARK -> Icons.Outlined.DarkMode
                            }
                            SegmentedButton(
                                selected = selected,
                                onClick = { settingsViewModel.setThemePreference(pref) },
                                shape = SegmentedButtonDefaults.itemShape(
                                    index = idx,
                                    count = ThemePreference.entries.size
                                ),
                                icon = {
                                    Icon(
                                        imageVector = icon,
                                        contentDescription = null,
                                        modifier = Modifier.size(16.dp)
                                    )
                                },
                                colors = SegmentedButtonDefaults.colors(
                                    activeContainerColor = palette.inkButton,
                                    activeContentColor = palette.onInkButton,
                                    inactiveContainerColor = palette.surface,
                                    inactiveContentColor = palette.textSecondary
                                ),
                                modifier = Modifier.testTag("theme_${pref.name.lowercase()}")
                            ) {
                                Text(pref.label, maxLines = 1, overflow = TextOverflow.Ellipsis)
                            }
                        }
                    }
                }
            }

            // 2. Kin Membership & Auto-Routing
            item {
                Surface(
                    color = palette.surface,
                    border = BorderStroke(1.dp, palette.hairline),
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 16.dp, vertical = 14.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = if (settings.isUserInKin) "Kin active · $userDisplayName" else "Add account to Kin",
                                    style = MaterialTheme.typography.titleSmall,
                                    color = palette.textPrimary,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                Text(
                                    text = userEmail.ifBlank { "Use your own OpenRouter key automatically" },
                                    style = MaterialTheme.typography.bodySmall,
                                    color = palette.textSecondary,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                            Switch(
                                checked = settings.isUserInKin,
                                onCheckedChange = settingsViewModel::setUserInKin,
                                colors = SwitchDefaults.colors(
                                    checkedThumbColor = palette.onPrimaryAccent,
                                    checkedTrackColor = palette.successAccent
                                ),
                                modifier = Modifier.testTag("kin_membership_switch")
                            )
                        }

                        HorizontalDivider(color = palette.hairline)

                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 16.dp, vertical = 14.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = "Prefer OpenRouter over Built-in AI",
                                    style = MaterialTheme.typography.titleSmall,
                                    color = palette.textPrimary
                                )
                                Text(
                                    text = if (settings.isUsingOpenRouter) {
                                        "Active key routes Analyze & Remix requests."
                                    } else {
                                        "Currently using Built-in CutSync Core AI."
                                    },
                                    style = MaterialTheme.typography.bodySmall,
                                    color = palette.textSecondary
                                )
                            }
                            Switch(
                                checked = settings.autoUseKinOpenRouter,
                                onCheckedChange = settingsViewModel::setAutoUseKinOpenRouter,
                                enabled = settings.isUserInKin,
                                colors = SwitchDefaults.colors(
                                    checkedThumbColor = palette.onPrimaryAccent,
                                    checkedTrackColor = palette.primaryAccent
                                ),
                                modifier = Modifier.testTag("kin_auto_switch")
                            )
                        }
                    }
                }
            }

            // 3. Add OpenRouter Key
            item {
                val addBtnInteraction = remember { MutableInteractionSource() }
                val isValidating = keyOpState is UiState.Loading || keyOpState is UiState.Streaming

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
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Outlined.Key,
                                contentDescription = null,
                                tint = palette.textPrimary,
                                modifier = Modifier.size(18.dp)
                            )
                            Text(
                                text = "Add OpenRouter Key",
                                style = MaterialTheme.typography.titleSmall,
                                color = palette.textPrimary
                            )
                        }
                        Text(
                            text = "Encrypted locally via Android Keystore. Validating fetches the top 5 Vision + Text models suited for Reel analysis.",
                            style = MaterialTheme.typography.bodySmall,
                            color = palette.textSecondary
                        )

                        OutlinedTextField(
                            value = keyLabelInput,
                            onValueChange = { keyLabelInput = it.take(36) },
                            label = { Text("Label (optional)") },
                            placeholder = { Text("e.g. Studio Key", color = palette.textMuted) },
                            singleLine = true,
                            colors = OutlinedTextFieldDefaults.colors(
                                focusedBorderColor = palette.textPrimary,
                                unfocusedBorderColor = palette.hairline,
                                focusedLabelColor = palette.textPrimary,
                                cursorColor = palette.primaryAccent
                            ),
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("key_label_input")
                        )

                        OutlinedTextField(
                            value = apiKeyInput,
                            onValueChange = {
                                apiKeyInput = it
                                if (keyOpState !is UiState.Idle) {
                                    settingsViewModel.dismissKeyOperationState()
                                }
                            },
                            label = { Text("OpenRouter API Key") },
                            placeholder = { Text("sk-or-v1-...", color = palette.textMuted) },
                            singleLine = true,
                            visualTransformation = if (revealKeyInput) VisualTransformation.None else PasswordVisualTransformation(),
                            trailingIcon = {
                                IconButton(
                                    onClick = { revealKeyInput = !revealKeyInput },
                                    modifier = Modifier.testTag("toggle_key_visibility_button")
                                ) {
                                    Icon(
                                        imageVector = if (revealKeyInput) Icons.Outlined.VisibilityOff else Icons.Outlined.Visibility,
                                        contentDescription = if (revealKeyInput) "Hide API key" else "Show API key",
                                        tint = palette.textSecondary
                                    )
                                }
                            },
                            colors = OutlinedTextFieldDefaults.colors(
                                focusedBorderColor = palette.textPrimary,
                                unfocusedBorderColor = palette.hairline,
                                focusedLabelColor = palette.textPrimary,
                                cursorColor = palette.primaryAccent
                            ),
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("openrouter_api_key_input")
                        )

                        AnimatedVisibility(visible = keyOpState is UiState.Error) {
                            val errMsg = (keyOpState as? UiState.Error)?.message.orEmpty()
                            Surface(
                                color = palette.errorAccent.copy(alpha = 0.08f),
                                border = BorderStroke(1.dp, palette.errorAccent.copy(alpha = 0.4f)),
                                shape = RoundedCornerShape(8.dp),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Text(
                                    text = errMsg,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = palette.errorAccent,
                                    modifier = Modifier.padding(10.dp)
                                )
                            }
                        }

                        Button(
                            onClick = {
                                val raw = apiKeyInput.trim()
                                settingsViewModel.addOpenRouterKey(context, keyLabelInput, raw)
                                if (raw.length >= 16) {
                                    apiKeyInput = ""
                                    keyLabelInput = ""
                                }
                            },
                            enabled = !isValidating && apiKeyInput.isNotBlank(),
                            shape = RoundedCornerShape(10.dp),
                            colors = ButtonDefaults.buttonColors(
                                containerColor = palette.inkButton,
                                contentColor = palette.onInkButton
                            ),
                            interactionSource = addBtnInteraction,
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(46.dp)
                                .bouncyPress(addBtnInteraction)
                                .testTag("add_openrouter_key_button")
                        ) {
                            if (isValidating) {
                                CircularProgressIndicator(
                                    modifier = Modifier.size(16.dp),
                                    color = palette.onInkButton,
                                    strokeWidth = 2.dp
                                )
                                Spacer(modifier = Modifier.width(8.dp))
                                Text("Validating & Fetching Top 5...")
                            } else {
                                Icon(Icons.Outlined.Add, contentDescription = null, modifier = Modifier.size(16.dp))
                                Spacer(modifier = Modifier.width(6.dp))
                                Text("Validate & Add Key", fontWeight = FontWeight.Medium)
                            }
                        }
                    }
                }
            }

            // 4. Saved Keys & Top 5 Vision+Text Models per key
            if (settings.keyProfiles.isNotEmpty()) {
                item {
                    Text(
                        text = "Saved Keys (${settings.keyProfiles.size})",
                        style = MaterialTheme.typography.titleSmall,
                        color = palette.textPrimary
                    )
                }

                items(settings.keyProfiles, key = { it.id }) { profile ->
                    val isActiveKey = profile.id == settings.activeProfile?.id
                    KinKeyProfileCard(
                        profile = profile,
                        isActiveKey = isActiveKey,
                        isRefreshing = refreshingKeyId == profile.id,
                        onSelectKey = { settingsViewModel.selectActiveKey(profile.id) },
                        onSelectModel = { modelId -> settingsViewModel.selectModelForKey(profile.id, modelId) },
                        onRefreshModels = { settingsViewModel.refreshTopFiveModels(context, profile) },
                        onDeleteKey = { settingsViewModel.removeKey(profile.id) }
                    )
                }
            }

            // 5. Account & Session Sign-Out
            item {
                val logoutInteraction = remember { MutableInteractionSource() }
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
                        Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                            Text(
                                text = "Account & Session",
                                style = MaterialTheme.typography.titleSmall,
                                color = palette.textPrimary
                            )
                            Text(
                                text = buildString {
                                    append(userDisplayName.ifBlank { "Creator" })
                                    if (userEmail.isNotBlank()) append(" · $userEmail")
                                    if (settings.preferredNiche.isNotBlank()) append(" · ${settings.preferredNiche}")
                                },
                                style = MaterialTheme.typography.bodySmall,
                                color = palette.textSecondary,
                                maxLines = 2,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                        OutlinedButton(
                            onClick = onOpenLogout,
                            shape = RoundedCornerShape(10.dp),
                            border = BorderStroke(1.dp, palette.errorAccent.copy(alpha = 0.5f)),
                            interactionSource = logoutInteraction,
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(46.dp)
                                .bouncyPress(logoutInteraction)
                                .testTag("settings_logout_button")
                        ) {
                            Icon(
                                imageVector = Icons.AutoMirrored.Filled.Logout,
                                contentDescription = null,
                                tint = palette.errorAccent,
                                modifier = Modifier.size(16.dp)
                            )
                            Spacer(modifier = Modifier.width(8.dp))
                            Text(
                                text = "Review Session & Sign Out",
                                style = MaterialTheme.typography.titleSmall,
                                color = palette.errorAccent,
                                fontWeight = FontWeight.Medium
                            )
                        }
                    }
                }
            }

            item { Spacer(modifier = Modifier.height(24.dp)) }
        }
    }
}
}

@Composable
private fun KinKeyProfileCard(
    profile: KinApiKeyProfile,
    isActiveKey: Boolean,
    isRefreshing: Boolean,
    onSelectKey: () -> Unit,
    onSelectModel: (String) -> Unit,
    onRefreshModels: () -> Unit,
    onDeleteKey: () -> Unit,
) {
    val palette = StudioTheme.colors

    Surface(
        color = palette.surface,
        border = BorderStroke(
            width = 1.dp,
            color = if (isActiveKey) palette.textPrimary.copy(alpha = 0.45f) else palette.hairline
        ),
        shape = RoundedCornerShape(14.dp),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 12.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Text(
                            text = profile.label,
                            style = MaterialTheme.typography.titleMedium,
                            color = palette.textPrimary,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        if (isActiveKey) {
                            Text(
                                text = "· Active",
                                style = MaterialTheme.typography.labelSmall,
                                color = palette.successAccent
                            )
                        }
                    }
                    Text(
                        text = profile.maskedKey,
                        style = MonoTimecodeStyle,
                        color = palette.textMuted
                    )
                }

                Row(verticalAlignment = Alignment.CenterVertically) {
                    if (!isActiveKey) {
                        OutlinedButton(
                            onClick = onSelectKey,
                            shape = RoundedCornerShape(8.dp),
                            border = BorderStroke(1.dp, palette.hairline),
                            modifier = Modifier.testTag("use_key_${profile.id}")
                        ) {
                            Text("Use", color = palette.textPrimary, style = MaterialTheme.typography.labelMedium)
                        }
                    }
                    IconButton(
                        onClick = onRefreshModels,
                        enabled = !isRefreshing,
                        modifier = Modifier.testTag("refresh_models_${profile.id}")
                    ) {
                        if (isRefreshing) {
                            CircularProgressIndicator(
                                modifier = Modifier.size(16.dp),
                                color = palette.primaryAccent,
                                strokeWidth = 2.dp
                            )
                        } else {
                            Icon(
                                imageVector = Icons.Outlined.Refresh,
                                contentDescription = "Refresh top 5 models",
                                tint = palette.textSecondary
                            )
                        }
                    }
                    IconButton(
                        onClick = onDeleteKey,
                        modifier = Modifier.testTag("delete_key_${profile.id}")
                    ) {
                        Icon(
                            imageVector = Icons.Outlined.DeleteOutline,
                            contentDescription = "Remove key",
                            tint = palette.errorAccent
                        )
                    }
                }
            }

            HorizontalDivider(color = palette.hairline)

            Text(
                text = "Top ${profile.topFiveModels.size} Vision + Text Models",
                style = MaterialTheme.typography.labelMedium,
                color = palette.textSecondary,
                modifier = Modifier.padding(horizontal = 16.dp, vertical = 10.dp)
            )

            profile.topFiveModels.take(5).forEachIndexed { idx, model ->
                TopModelRow(
                    model = model,
                    selected = profile.selectedModelId == model.id,
                    onSelect = {
                        if (!isActiveKey) onSelectKey()
                        onSelectModel(model.id)
                    }
                )
                if (idx < profile.topFiveModels.take(5).lastIndex) {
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
private fun TopModelRow(
    model: OpenRouterModelOption,
    selected: Boolean,
    onSelect: () -> Unit,
) {
    val palette = StudioTheme.colors
    val interactionSource = remember { MutableInteractionSource() }

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .background(if (selected) palette.surfaceAlt.copy(alpha = 0.65f) else palette.surface)
            .clickable(interactionSource = interactionSource, indication = null, onClick = onSelect)
            .padding(horizontal = 12.dp, vertical = 10.dp)
            .testTag("select_model_${model.id}"),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        RadioButton(
            selected = selected,
            onClick = onSelect,
            colors = RadioButtonDefaults.colors(
                selectedColor = palette.primaryAccent,
                unselectedColor = palette.textMuted
            )
        )
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = model.displayName,
                style = MaterialTheme.typography.titleSmall,
                color = palette.textPrimary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Text(
                text = "${model.provider} · ${model.suitabilityNote}",
                style = MaterialTheme.typography.bodySmall,
                color = palette.textSecondary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
        Text(
            text = "Vision+Text",
            style = MaterialTheme.typography.labelSmall,
            color = if (selected) palette.primaryAccent else palette.textMuted
        )
    }
}
