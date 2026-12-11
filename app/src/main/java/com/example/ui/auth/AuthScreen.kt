package com.example.ui.auth

import android.app.Activity
import android.content.Context
import android.content.ContextWrapper
import android.util.Log
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.SizeTransform
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowForward
import androidx.compose.material.icons.outlined.CheckCircle
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.DarkMode
import androidx.compose.material.icons.outlined.LightMode
import androidx.compose.material.icons.outlined.VerifiedUser
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.dp
import androidx.credentials.ClearCredentialStateRequest
import androidx.credentials.CredentialManager
import androidx.credentials.CustomCredential
import androidx.credentials.GetCredentialRequest
import androidx.credentials.exceptions.GetCredentialCancellationException
import com.example.R
import com.example.model.ThemePreference
import com.example.ui.components.AnimatedThemeSwitchButton
import com.example.ui.components.CutSyncLogoMark
import com.example.ui.components.bouncyPress
import com.example.ui.theme.CinemaBlack
import com.example.ui.theme.MonoTimecodeStyle
import com.example.ui.theme.StudioTheme
import com.google.android.libraries.identity.googleid.GetGoogleIdOption
import com.google.android.libraries.identity.googleid.GetSignInWithGoogleOption
import com.google.android.libraries.identity.googleid.GoogleIdTokenCredential
import com.google.android.libraries.identity.googleid.GoogleIdTokenCredential.Companion.TYPE_GOOGLE_ID_TOKEN_CREDENTIAL
import com.google.firebase.Firebase
import com.google.firebase.auth.GoogleAuthProvider
import com.google.firebase.auth.auth
import com.google.firebase.auth.userProfileChangeRequest
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.launch
import kotlinx.coroutines.tasks.await
import kotlinx.coroutines.withContext
import kotlin.math.sin

enum class AuthMode {
    LOGIN,
    SIGN_UP,
}

data class SignUpOnboardingData(
    val creatorHandle: String,
    val preferredNiche: String,
    val enrollInKin: Boolean,
)

private tailrec fun Context?.findActivity(): Activity? = when (this) {
    is Activity -> this
    is ContextWrapper -> baseContext.findActivity()
    else -> null
}

fun attemptAutoSignIn(
    context: Context,
    credentialManager: CredentialManager,
    onAuthSuccess: () -> Unit,
    onUnauthenticated: () -> Unit,
    scope: CoroutineScope,
) {
    if (Firebase.auth.currentUser != null) {
        onAuthSuccess()
        return
    }
    val activity = context.findActivity()
    if (activity == null) {
        onUnauthenticated()
        return
    }
    val clientId = try {
        context.getString(R.string.default_web_client_id)
    } catch (_: Exception) {
        onUnauthenticated()
        return
    }
    val googleIdOption = GetGoogleIdOption.Builder()
        .setFilterByAuthorizedAccounts(true)
        .setServerClientId(clientId)
        .setAutoSelectEnabled(true)
        .build()
    val request = GetCredentialRequest.Builder()
        .addCredentialOption(googleIdOption)
        .build()
    scope.launch {
        try {
            val cred = credentialManager.getCredential(activity, request).credential
            if (cred is CustomCredential && cred.type == TYPE_GOOGLE_ID_TOKEN_CREDENTIAL) {
                val token = GoogleIdTokenCredential.createFrom(cred.data).idToken
                Firebase.auth.signInWithCredential(
                    GoogleAuthProvider.getCredential(token, null)
                ).await()
                onAuthSuccess()
            } else {
                onUnauthenticated()
            }
        } catch (e: CancellationException) {
            throw e
        } catch (_: Exception) {
            onUnauthenticated()
        }
    }
}

fun onGoogleSignInClicked(
    context: Context,
    credentialManager: CredentialManager,
    preferredHandle: String? = null,
    onAuthSuccess: () -> Unit,
    onAuthError: (String) -> Unit,
    scope: CoroutineScope,
    onAuthCancelled: () -> Unit = {},
) {
    val activity = context.findActivity() ?: run {
        onAuthError("Unable to launch Google Sign-In without an Activity context.")
        return
    }
    val clientId = try {
        context.getString(R.string.default_web_client_id)
    } catch (_: Exception) {
        onAuthError("Google Sign-In configuration missing: default_web_client_id not found.")
        return
    }
    val signInOption = GetSignInWithGoogleOption.Builder(serverClientId = clientId).build()
    val request = GetCredentialRequest.Builder()
        .addCredentialOption(signInOption)
        .build()
    scope.launch {
        try {
            val cred = credentialManager.getCredential(activity, request).credential
            if (cred is CustomCredential && cred.type == TYPE_GOOGLE_ID_TOKEN_CREDENTIAL) {
                val token = GoogleIdTokenCredential.createFrom(cred.data).idToken
                val result = Firebase.auth.signInWithCredential(
                    GoogleAuthProvider.getCredential(token, null)
                ).await()
                val cleanHandle = preferredHandle?.trim().orEmpty()
                if (cleanHandle.isNotBlank() && result.user != null) {
                    runCatching {
                        result.user?.updateProfile(
                            userProfileChangeRequest { displayName = cleanHandle }
                        )?.await()
                    }
                }
                onAuthSuccess()
            } else {
                onAuthError("Unexpected credential type returned.")
            }
        } catch (e: GetCredentialCancellationException) {
            Log.w("Auth", "Google Sign-In cancelled or dismissed: ${e.message}", e)
            onAuthCancelled()
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Log.e("Auth", "Google Sign-In failed", e)
            onAuthError(e.localizedMessage ?: "Sign in failed. Please try again.")
        }
    }
}

fun signOutUser(
    credentialManager: CredentialManager,
    scope: CoroutineScope,
    onSignOutComplete: () -> Unit = {},
) {
    scope.launch {
        withContext(NonCancellable) {
            try {
                credentialManager.clearCredentialState(ClearCredentialStateRequest())
            } catch (e: Exception) {
                Log.w("Auth", "Failed to clear credential state: ${e.message}")
            } finally {
                Firebase.auth.signOut()
                onSignOutComplete()
            }
        }
    }
}

@Composable
fun AuthScreen(
    themePreference: ThemePreference,
    onToggleTheme: (ThemePreference) -> Unit,
    onAuthSuccess: () -> Unit,
    onSignUpProfileReady: (SignUpOnboardingData) -> Unit = {},
    justLoggedOutMessage: String? = null,
    onDismissLoggedOutMessage: () -> Unit = {},
    initialMode: AuthMode = AuthMode.LOGIN,
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val credentialManager = remember(context) { CredentialManager.create(context) }
    val palette = StudioTheme.colors

    var authMode by rememberSaveable(initialMode) { mutableStateOf(initialMode) }
    var isLoading by remember { mutableStateOf(false) }
    var errorMessage by remember { mutableStateOf<String?>(null) }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(palette.background)
            .windowInsetsPadding(WindowInsets.safeDrawing)
    ) {
        // Subtle animated cinema cadence backdrop
        AuthCadenceBackdrop(
            accentColor = palette.primaryAccent,
            gridColor = palette.hairline,
            modifier = Modifier.fillMaxSize()
        )

        Column(
            modifier = Modifier
                .fillMaxSize()
                .verticalScroll(rememberScrollState())
                .widthIn(max = 520.dp)
                .align(Alignment.TopCenter)
                .padding(horizontal = 24.dp, vertical = 18.dp),
            verticalArrangement = Arrangement.spacedBy(18.dp)
        ) {
            // Minimal Editorial Top Row
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    CutSyncLogoMark(size = 26.dp)
                    Column {
                        Text(
                            text = buildAnnotatedString {
                                withStyle(SpanStyle(fontWeight = FontWeight.Bold, color = palette.textPrimary)) {
                                    append("Cut")
                                }
                                withStyle(SpanStyle(fontWeight = FontWeight.Normal, color = palette.textSecondary)) {
                                    append("Sync")
                                }
                            },
                            style = MaterialTheme.typography.titleLarge
                        )
                        Text(
                            text = if (authMode == AuthMode.LOGIN) "CREATOR STUDIO" else "NEW ACCOUNT",
                            style = MaterialTheme.typography.labelSmall,
                            color = palette.textMuted
                        )
                    }
                }
                AnimatedThemeSwitchButton(
                    isDark = palette.isDark,
                    onToggle = {
                        val next = if (palette.isDark) ThemePreference.LIGHT else ThemePreference.DARK
                        onToggleTheme(next)
                    },
                    modifier = Modifier.testTag("auth_theme_toggle")
                )
            }

            // Post-Logout Receipt Banner
            AnimatedVisibility(
                visible = !justLoggedOutMessage.isNullOrBlank(),
                enter = fadeIn() + expandVertically(),
                exit = fadeOut() + shrinkVertically()
            ) {
                Surface(
                    color = palette.successAccent.copy(alpha = 0.10f),
                    border = BorderStroke(1.dp, palette.successAccent.copy(alpha = 0.42f)),
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("logged_out_receipt_card")
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 14.dp, vertical = 10.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Outlined.CheckCircle,
                            contentDescription = "Signed out safely",
                            tint = palette.successAccent,
                            modifier = Modifier.size(18.dp)
                        )
                        Text(
                            text = justLoggedOutMessage.orEmpty(),
                            style = MaterialTheme.typography.bodySmall,
                            color = palette.textPrimary,
                            modifier = Modifier.weight(1f)
                        )
                        IconButton(
                            onClick = onDismissLoggedOutMessage,
                            modifier = Modifier
                                .size(32.dp)
                                .testTag("dismiss_logged_out_button")
                        ) {
                            Icon(
                                imageVector = Icons.Outlined.Close,
                                contentDescription = "Dismiss signed-out notice",
                                tint = palette.textSecondary,
                                modifier = Modifier.size(16.dp)
                            )
                        }
                    }
                }
            }

            // Animated Segmented Login / Sign Up Mode Switcher
            SingleChoiceSegmentedButtonRow(modifier = Modifier.fillMaxWidth()) {
                listOf(
                    AuthMode.LOGIN to "Log In",
                    AuthMode.SIGN_UP to "Sign Up"
                ).forEachIndexed { idx, (mode, label) ->
                    SegmentedButton(
                        selected = authMode == mode,
                        onClick = {
                            if (!isLoading) {
                                errorMessage = null
                                authMode = mode
                            }
                        },
                        shape = SegmentedButtonDefaults.itemShape(index = idx, count = 2),
                        colors = SegmentedButtonDefaults.colors(
                            activeContainerColor = palette.inkButton,
                            activeContentColor = palette.onInkButton,
                            inactiveContainerColor = palette.surface,
                            inactiveContentColor = palette.textSecondary
                        ),
                        modifier = Modifier.testTag(
                            if (mode == AuthMode.LOGIN) "auth_mode_login" else "auth_mode_signup"
                        )
                    ) {
                        Text(label, fontWeight = FontWeight.Medium)
                    }
                }
            }

            // Shared Error Feedback Banner
            AnimatedVisibility(
                visible = errorMessage != null,
                enter = fadeIn() + expandVertically(),
                exit = fadeOut() + shrinkVertically()
            ) {
                Surface(
                    color = palette.errorAccent.copy(alpha = 0.10f),
                    border = BorderStroke(1.dp, palette.errorAccent.copy(alpha = 0.4f)),
                    shape = RoundedCornerShape(10.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text(
                        text = errorMessage.orEmpty(),
                        color = palette.errorAccent,
                        style = MaterialTheme.typography.bodyMedium,
                        modifier = Modifier.padding(12.dp)
                    )
                }
            }

            // Spring-Animated Switch Between Login Page & Sign Up Page
            AnimatedContent(
                targetState = authMode,
                transitionSpec = {
                    val forward = targetState == AuthMode.SIGN_UP
                    (slideInHorizontally(
                        animationSpec = spring(
                            dampingRatio = Spring.DampingRatioLowBouncy,
                            stiffness = Spring.StiffnessMediumLow
                        )
                    ) { width -> if (forward) width / 5 else -width / 5 } + fadeIn(tween(220)))
                        .togetherWith(
                            slideOutHorizontally(tween(180)) { width ->
                                if (forward) -width / 5 else width / 5
                            } + fadeOut(tween(160))
                        )
                        .using(SizeTransform(clip = false))
                },
                label = "auth_mode_content"
            ) { mode ->
                when (mode) {
                    AuthMode.LOGIN -> {
                        LoginPageContent(
                            isLoading = isLoading,
                            onLoginClick = {
                                errorMessage = null
                                isLoading = true
                                onGoogleSignInClicked(
                                    context = context,
                                    credentialManager = credentialManager,
                                    onAuthSuccess = {
                                        isLoading = false
                                        onAuthSuccess()
                                    },
                                    onAuthError = { msg ->
                                        isLoading = false
                                        errorMessage = msg
                                    },
                                    scope = scope,
                                    onAuthCancelled = {
                                        isLoading = false
                                    }
                                )
                            },
                            onSwitchToSignUp = {
                                errorMessage = null
                                authMode = AuthMode.SIGN_UP
                            }
                        )
                    }
                    AuthMode.SIGN_UP -> {
                        SignUpPageContent(
                            isLoading = isLoading,
                            onError = { errorMessage = it },
                            onCreateAccountClick = { onboardingData ->
                                errorMessage = null
                                isLoading = true
                                onSignUpProfileReady(onboardingData)
                                onGoogleSignInClicked(
                                    context = context,
                                    credentialManager = credentialManager,
                                    preferredHandle = onboardingData.creatorHandle,
                                    onAuthSuccess = {
                                        isLoading = false
                                        onAuthSuccess()
                                    },
                                    onAuthError = { msg ->
                                        isLoading = false
                                        errorMessage = msg
                                    },
                                    scope = scope,
                                    onAuthCancelled = {
                                        isLoading = false
                                    }
                                )
                            },
                            onSwitchToLogin = {
                                errorMessage = null
                                authMode = AuthMode.LOGIN
                            }
                        )
                    }
                }
            }

            Spacer(modifier = Modifier.height(12.dp))
        }
    }
}

@Composable
private fun AuthCadenceBackdrop(
    accentColor: Color,
    gridColor: Color,
    modifier: Modifier = Modifier,
) {
    val transition = rememberInfiniteTransition(label = "auth_cadence_bg")
    val phase by transition.animateFloat(
        initialValue = 0f,
        targetValue = (Math.PI * 2.0).toFloat(),
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 5200, easing = LinearEasing),
            repeatMode = RepeatMode.Restart
        ),
        label = "wave_phase"
    )

    Canvas(modifier = modifier) {
        val barCount = 18
        val spacing = size.width / (barCount + 1)
        val topY = size.height * 0.04f
        val maxAmp = 28.dp.toPx()

        for (i in 1..barCount) {
            val x = i * spacing
            val wave = (sin(phase + i * 0.55f) + 1f) * 0.5f
            val h = 10.dp.toPx() + wave * maxAmp
            drawLine(
                color = if (i % 5 == 0) accentColor.copy(alpha = 0.16f) else gridColor.copy(alpha = 0.25f),
                start = Offset(x, topY),
                end = Offset(x, topY + h),
                strokeWidth = 2.dp.toPx()
            )
        }
    }
}

@Composable
private fun LoginPageContent(
    isLoading: Boolean,
    onLoginClick: () -> Unit,
    onSwitchToSignUp: () -> Unit,
) {
    val palette = StudioTheme.colors
    val signInInteraction = remember { MutableInteractionSource() }
    val pulseTransition = rememberInfiniteTransition(label = "tally_pulse")
    val tallyAlpha by pulseTransition.animateFloat(
        initialValue = 0.45f,
        targetValue = 1.0f,
        animationSpec = infiniteRepeatable(
            animation = tween(1100, easing = LinearEasing),
            repeatMode = RepeatMode.Reverse
        ),
        label = "tally_alpha"
    )

    Column(verticalArrangement = Arrangement.spacedBy(18.dp)) {
        // Editorial Cinema Hero Card
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(184.dp)
                .clip(RoundedCornerShape(16.dp))
        ) {
            Image(
                painter = painterResource(id = R.drawable.img_studio_hero),
                contentDescription = "CutSync mobile editing workspace",
                modifier = Modifier.fillMaxSize(),
                contentScale = ContentScale.Crop
            )
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(
                        Brush.verticalGradient(
                            colors = listOf(
                                Color.Transparent,
                                CinemaBlack.copy(alpha = 0.78f)
                            )
                        )
                    )
            )
            Row(
                modifier = Modifier
                    .align(Alignment.BottomStart)
                    .padding(14.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Box(
                    modifier = Modifier
                        .size(7.dp)
                        .alpha(tallyAlpha)
                        .background(palette.primaryAccent, CircleShape)
                )
                Text(
                    text = "9:16 · BEAT-SYNC ENGINE READY",
                    style = MonoTimecodeStyle,
                    color = Color.White.copy(alpha = 0.90f)
                )
            }
        }

        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Text(
                text = stringResource(R.string.auth_headline),
                style = MaterialTheme.typography.displaySmall,
                color = palette.textPrimary,
            )
            Text(
                text = stringResource(R.string.auth_subheadline),
                style = MaterialTheme.typography.bodyLarge,
                color = palette.textSecondary,
            )
        }

        Surface(
            color = palette.surface,
            border = BorderStroke(1.dp, palette.hairline),
            shape = RoundedCornerShape(14.dp),
            modifier = Modifier.fillMaxWidth()
        ) {
            Column {
                SpecIndexRow(
                    index = "01",
                    title = "Extract Shot Rhythm",
                    detail = "Deconstruct cuts, hook timing, camera motion, and captions from any Short or Reel clip."
                )
                HorizontalDivider(color = palette.hairline)
                SpecIndexRow(
                    index = "02",
                    title = "Auto-Cut Timeline",
                    detail = "Map your clips onto the blueprint beats, trim frame-by-frame, and export 9:16 MP4."
                )
                HorizontalDivider(color = palette.hairline)
                SpecIndexRow(
                    index = "03",
                    title = "Kin OpenRouter + Cloud Sync",
                    detail = "Route with built-in Gemini or your own OpenRouter key and sync blueprints across devices."
                )
            }
        }

        Button(
            onClick = onLoginClick,
            enabled = !isLoading,
            shape = RoundedCornerShape(12.dp),
            colors = ButtonDefaults.buttonColors(
                containerColor = palette.inkButton,
                contentColor = palette.onInkButton
            ),
            interactionSource = signInInteraction,
            modifier = Modifier
                .fillMaxWidth()
                .height(52.dp)
                .bouncyPress(signInInteraction)
                .testTag("google_sign_in_button")
        ) {
            if (isLoading) {
                CircularProgressIndicator(
                    modifier = Modifier.size(20.dp),
                    color = palette.onInkButton,
                    strokeWidth = 2.dp
                )
                Spacer(modifier = Modifier.width(10.dp))
                Text(
                    text = "Signing in...",
                    style = MaterialTheme.typography.titleMedium
                )
            } else {
                Icon(
                    imageVector = Icons.Outlined.VerifiedUser,
                    contentDescription = null,
                    modifier = Modifier.size(18.dp)
                )
                Spacer(modifier = Modifier.width(8.dp))
                Text(
                    text = stringResource(R.string.sign_in_google),
                    style = MaterialTheme.typography.titleMedium
                )
            }
        }

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.Center,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = "New to CutSync?",
                style = MaterialTheme.typography.bodySmall,
                color = palette.textSecondary
            )
            TextButton(
                onClick = onSwitchToSignUp,
                enabled = !isLoading,
                modifier = Modifier.testTag("switch_to_signup_button")
            ) {
                Text(
                    text = "Create creator account",
                    style = MaterialTheme.typography.labelLarge,
                    color = palette.primaryAccent,
                    fontWeight = FontWeight.SemiBold
                )
                Spacer(modifier = Modifier.width(4.dp))
                Icon(
                    imageVector = Icons.AutoMirrored.Filled.ArrowForward,
                    contentDescription = null,
                    tint = palette.primaryAccent,
                    modifier = Modifier.size(15.dp)
                )
            }
        }
    }
}

@Composable
private fun SpecIndexRow(
    index: String,
    title: String,
    detail: String,
) {
    val palette = StudioTheme.colors
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp, vertical = 14.dp),
        horizontalArrangement = Arrangement.spacedBy(14.dp),
        verticalAlignment = Alignment.Top
    ) {
        Text(
            text = index,
            style = MonoTimecodeStyle,
            color = palette.primaryAccent,
            modifier = Modifier.padding(top = 2.dp)
        )
        Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
            Text(
                text = title,
                style = MaterialTheme.typography.titleSmall,
                color = palette.textPrimary
            )
            Text(
                text = detail,
                style = MaterialTheme.typography.bodySmall,
                color = palette.textSecondary
            )
        }
    }
}
