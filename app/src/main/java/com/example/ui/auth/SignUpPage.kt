package com.example.ui.auth

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.outlined.AutoAwesome
import androidx.compose.material.icons.outlined.Key
import androidx.compose.material.icons.outlined.PersonOutline
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CheckboxDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.ui.components.bouncyPress
import com.example.ui.theme.StudioTheme

private val CREATOR_NICHES = listOf(
    "Lifestyle & Coffee",
    "Tech & Desk",
    "Fitness & POV",
    "Food & Recipe",
    "Travel FPV"
)

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun SignUpPageContent(
    isLoading: Boolean,
    onError: (String) -> Unit,
    onCreateAccountClick: (SignUpOnboardingData) -> Unit,
    onSwitchToLogin: () -> Unit,
) {
    val palette = StudioTheme.colors
    var creatorHandle by rememberSaveable { mutableStateOf("") }
    var selectedNiche by rememberSaveable { mutableStateOf(CREATOR_NICHES.first()) }
    var enrollInKin by rememberSaveable { mutableStateOf(false) }
    var acceptedTerms by rememberSaveable { mutableStateOf(false) }
    val createInteraction = remember { MutableInteractionSource() }

    Column(verticalArrangement = Arrangement.spacedBy(18.dp)) {
        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Text(
                text = "Set Up Your Creator Studio",
                style = MaterialTheme.typography.headlineMedium,
                color = palette.textPrimary
            )
            Text(
                text = "Personalize your default Reel niche and cloud vault, then link your Google account in one tap.",
                style = MaterialTheme.typography.bodyMedium,
                color = palette.textSecondary
            )
        }

        Surface(
            color = palette.surface,
            border = BorderStroke(1.dp, palette.hairline),
            shape = RoundedCornerShape(16.dp),
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(
                modifier = Modifier.padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Icon(
                        imageVector = Icons.Outlined.PersonOutline,
                        contentDescription = null,
                        tint = palette.primaryAccent,
                        modifier = Modifier.size(18.dp)
                    )
                    Text(
                        text = "Creator Identity",
                        style = MaterialTheme.typography.titleSmall,
                        color = palette.textPrimary
                    )
                }

                OutlinedTextField(
                    value = creatorHandle,
                    onValueChange = { creatorHandle = it.take(40) },
                    label = { Text("Creator Handle or Studio Name") },
                    placeholder = { Text("e.g. Alex Studio Reels", color = palette.textMuted) },
                    singleLine = true,
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedBorderColor = palette.textPrimary,
                        unfocusedBorderColor = palette.hairline,
                        focusedLabelColor = palette.textPrimary,
                        cursorColor = palette.primaryAccent
                    ),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("signup_name_input")
                )

                HorizontalDivider(color = palette.hairline)

                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Outlined.AutoAwesome,
                            contentDescription = null,
                            tint = palette.textSecondary,
                            modifier = Modifier.size(16.dp)
                        )
                        Text(
                            text = "Primary Reel Focus",
                            style = MaterialTheme.typography.labelLarge,
                            color = palette.textPrimary
                        )
                    }
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        CREATOR_NICHES.forEachIndexed { idx, niche ->
                            val selected = selectedNiche == niche
                            FilterChip(
                                selected = selected,
                                onClick = { selectedNiche = niche },
                                label = { Text(niche) },
                                colors = FilterChipDefaults.filterChipColors(
                                    selectedContainerColor = palette.inkButton,
                                    selectedLabelColor = palette.onInkButton
                                ),
                                modifier = Modifier.testTag("signup_niche_$idx")
                            )
                        }
                    }
                }

                HorizontalDivider(color = palette.hairline)

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                        modifier = Modifier.weight(1f)
                    ) {
                        Icon(
                            imageVector = Icons.Outlined.Key,
                            contentDescription = null,
                            tint = palette.textSecondary,
                            modifier = Modifier.size(18.dp)
                        )
                        Column {
                            Text(
                                text = "Join Kin (BYOK OpenRouter)",
                                style = MaterialTheme.typography.titleSmall,
                                color = palette.textPrimary
                            )
                            Text(
                                text = "Optional: use your own OpenRouter API key in Settings.",
                                style = MaterialTheme.typography.bodySmall,
                                color = palette.textSecondary
                            )
                        }
                    }
                    Switch(
                        checked = enrollInKin,
                        onCheckedChange = { enrollInKin = it },
                        colors = SwitchDefaults.colors(
                            checkedThumbColor = palette.onPrimaryAccent,
                            checkedTrackColor = palette.successAccent
                        ),
                        modifier = Modifier.testTag("signup_kin_toggle")
                    )
                }

                HorizontalDivider(color = palette.hairline)

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Checkbox(
                        checked = acceptedTerms,
                        onCheckedChange = { acceptedTerms = it },
                        colors = CheckboxDefaults.colors(
                            checkedColor = palette.primaryAccent,
                            checkmarkColor = palette.onPrimaryAccent
                        ),
                        modifier = Modifier.testTag("signup_terms_checkbox")
                    )
                    Text(
                        text = "Sync my blueprints & timelines privately to CutSync Cloud via Google Sign-In.",
                        style = MaterialTheme.typography.bodySmall,
                        color = palette.textSecondary,
                        modifier = Modifier.weight(1f)
                    )
                }
            }
        }

        Button(
            onClick = {
                if (!acceptedTerms) {
                    onError("Please confirm private CutSync Cloud sync above before creating your account.")
                    return@Button
                }
                onCreateAccountClick(
                    SignUpOnboardingData(
                        creatorHandle = creatorHandle.trim(),
                        preferredNiche = selectedNiche,
                        enrollInKin = enrollInKin
                    )
                )
            },
            enabled = !isLoading,
            shape = RoundedCornerShape(12.dp),
            colors = ButtonDefaults.buttonColors(
                containerColor = palette.primaryAccent,
                contentColor = palette.onPrimaryAccent
            ),
            interactionSource = createInteraction,
            modifier = Modifier
                .fillMaxWidth()
                .height(52.dp)
                .bouncyPress(createInteraction)
                .testTag("google_sign_up_button")
        ) {
            if (isLoading) {
                CircularProgressIndicator(
                    modifier = Modifier.size(20.dp),
                    color = palette.onPrimaryAccent,
                    strokeWidth = 2.dp
                )
                Spacer(modifier = Modifier.width(10.dp))
                Text(
                    text = "Creating Studio Account...",
                    style = MaterialTheme.typography.titleMedium
                )
            } else {
                Text(
                    text = stringResource(R.string.sign_up_google),
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.SemiBold
                )
            }
        }

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.Center,
            verticalAlignment = Alignment.CenterVertically
        ) {
            TextButton(
                onClick = onSwitchToLogin,
                enabled = !isLoading,
                modifier = Modifier.testTag("switch_to_login_button")
            ) {
                Icon(
                    imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                    contentDescription = null,
                    tint = palette.textPrimary,
                    modifier = Modifier.size(15.dp)
                )
                Spacer(modifier = Modifier.width(4.dp))
                Text(
                    text = "Already have an account? Log in",
                    style = MaterialTheme.typography.labelLarge,
                    color = palette.textPrimary
                )
            }
        }
    }
}
