package com.example

import android.content.Context
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsEnabled
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.test.printToString
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performScrollToNode
import androidx.compose.ui.test.performTextInput
import androidx.compose.ui.test.performTextReplacement
import androidx.test.core.app.ApplicationProvider
import com.example.core.NetworkMonitor
import com.example.data.OpenRouterApiException
import com.example.model.CaptionPlacement
import com.example.model.ColorMood
import com.example.model.ThemePreference
import com.example.model.UiState
import com.example.model.ZoomEffect
import com.example.ui.auth.AuthScreen
import com.example.ui.auth.SignUpOnboardingData
import com.example.ui.components.CinemaLaunchOverlay
import com.example.ui.navigation.AuthenticatedStudioHost
import com.example.ui.theme.CutSyncTheme
import com.example.viewmodel.CutSyncViewModel
import com.example.viewmodel.SettingsViewModel
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36], qualifiers = "w411dp-h915dp-xxhdpi")
class CutSyncWholeAppUiButtonPressTest {

    @get:Rule
    val composeRule = createComposeRule()

    private val context: Context
        get() = ApplicationProvider.getApplicationContext()

    @Before
    fun setup() {
        NetworkMonitor.forceOnlineForTests = true
        NetworkMonitor.forceFastNetworkForTests = true
    }

    @After
    fun tearDown() {
        NetworkMonitor.forceOnlineForTests = null
        NetworkMonitor.forceFastNetworkForTests = null
    }

    private fun scrollLazyAndClick(listTag: String, nodeTag: String) {
        runCatching {
            composeRule.onNodeWithTag(listTag).performScrollToNode(hasTestTag(nodeTag))
        }
        composeRule.waitForIdle()
        composeRule.onNodeWithTag(nodeTag).performClick()
        composeRule.waitForIdle()
    }

    private fun scrollLazyAndType(listTag: String, nodeTag: String, text: String) {
        runCatching {
            composeRule.onNodeWithTag(listTag).performScrollToNode(hasTestTag(nodeTag))
        }
        composeRule.waitForIdle()
        composeRule.onNodeWithTag(nodeTag).performTextInput(text)
        composeRule.waitForIdle()
    }

    @Test
    fun `startup launch overlay animates and dismisses cleanly on tap`() {
        var dismissed = false
        composeRule.setContent {
            CutSyncTheme(themePreference = ThemePreference.DARK) {
                CinemaLaunchOverlay(onFinished = { dismissed = true })
            }
        }
        composeRule.waitForIdle()
        composeRule.onNodeWithText("CutSync").assertIsDisplayed().performClick()
        assertTrue(dismissed)
    }

    @Test
    fun `auth screen button presses - theme toggle and Google sign-in button`() {
        var themePref = ThemePreference.DARK
        composeRule.setContent {
            CutSyncTheme(themePreference = themePref) {
                AuthScreen(
                    themePreference = themePref,
                    onToggleTheme = { themePref = it },
                    onAuthSuccess = {}
                )
            }
        }
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("auth_theme_toggle").performClick()
        composeRule.waitForIdle()
        assertEquals(ThemePreference.LIGHT, themePref)

        composeRule.onNodeWithTag("google_sign_in_button")
            .performScrollTo()
            .assertIsDisplayed()
            .performClick()
        composeRule.waitForIdle()
    }

    @Test
    fun `auth screen login signup toggle, onboarding validation, and post-logout receipt`() {
        var capturedOnboarding: SignUpOnboardingData? = null
        var dismissedReceipt = false

        composeRule.setContent {
            CutSyncTheme(themePreference = ThemePreference.DARK) {
                AuthScreen(
                    themePreference = ThemePreference.DARK,
                    onToggleTheme = {},
                    onAuthSuccess = {},
                    onSignUpProfileReady = { capturedOnboarding = it },
                    justLoggedOutMessage = "Signed out safely — your blueprints & projects remain synced.",
                    onDismissLoggedOutMessage = { dismissedReceipt = true }
                )
            }
        }
        composeRule.waitForIdle()

        // Verify post-logout receipt card & dismiss button
        composeRule.onNodeWithTag("logged_out_receipt_card").assertIsDisplayed()
        composeRule.onNodeWithTag("dismiss_logged_out_button").performClick()
        composeRule.waitForIdle()
        assertTrue(dismissedReceipt)

        // Switch from Login -> Sign Up via CTA, then back via Login link, and via segmented tabs
        composeRule.onNodeWithTag("switch_to_signup_button").performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("google_sign_up_button").assertIsDisplayed()

        composeRule.onNodeWithTag("switch_to_login_button").performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("google_sign_in_button").assertIsDisplayed()

        composeRule.onNodeWithTag("auth_mode_signup").performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("auth_mode_login").performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("auth_mode_signup").performClick()
        composeRule.waitForIdle()

        // Tapping Create Account without accepting sync terms shows validation feedback
        composeRule.onNodeWithTag("google_sign_up_button").performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithText(
            "Please confirm private CutSync Cloud sync above before creating your account."
        ).assertIsDisplayed()

        // Fill Creator Handle, choose niche 1 ("Tech & Desk"), enable Kin, accept terms, and submit
        composeRule.onNodeWithTag("signup_name_input").performTextInput("Maya Cuts")
        composeRule.onNodeWithTag("signup_niche_1").performClick()
        composeRule.onNodeWithTag("signup_kin_toggle").performClick()
        composeRule.onNodeWithTag("signup_terms_checkbox").performClick()
        composeRule.onNodeWithTag("google_sign_up_button").performClick()
        composeRule.waitForIdle()

        assertEquals(
            SignUpOnboardingData(
                creatorHandle = "Maya Cuts",
                preferredNiche = "Tech & Desk",
                enrollInKin = true
            ),
            capturedOnboarding
        )
    }

    @Test
    fun `whole app and every single button press test - upload, analyze, recreate, studio edit, library, and Kin settings`() {
        val fakeRepo = FakeCutSyncDataRepository()
        val fakeAi = FakeAiReelService().apply { stepDelayMs = 0L }
        val fakeSettings = FakeSettingsStore()

        val uploadedRefClip = testClipMeta("reference_streetwear.mp4", durationMs = 8200L)
        val userClip1 = testClipMeta("user_hook.mp4", durationMs = 4500L)
        val userClip2 = testClipMeta("user_broll.mp4", durationMs = 5000L)

        val cutSyncVm = CutSyncViewModel(
            repository = fakeRepo,
            aiRepository = fakeAi,
            settingsRepository = fakeSettings,
            currentUserId = "test_user_1",
            clipInspector = { _, uri, _ ->
                when (uri) {
                    uploadedRefClip.uri -> uploadedRefClip
                    userClip2.uri -> userClip2
                    else -> userClip1
                }
            }
        )
        val settingsVm = SettingsViewModel(
            settingsRepository = fakeSettings,
            openRouterValidator = { key ->
                if ("invalid" in key) {
                    Result.failure(OpenRouterApiException(401, "Invalid OpenRouter key"))
                } else {
                    Result.success(sampleTopFiveModels())
                }
            }
        )

        var signedOutTriggered = false

        composeRule.setContent {
            CutSyncTheme(themePreference = ThemePreference.DARK) {
                AuthenticatedStudioHost(
                    currentUser = null,
                    settingsViewModel = settingsVm,
                    onSignOut = { signedOutTriggered = true },
                    overrideViewModel = cutSyncVm,
                    userDisplayNameOverride = "Alex Creator",
                    userEmailOverride = "alex@cutsync.studio",
                    userPhotoUrlOverride = null,
                    skipLogoutAnimationDelay = true
                )
            }
        }
        composeRule.waitForIdle()

        // --- 0. HOME HERO, QUICK-JUMP, STARTER PRESET + STUDIO EMPTY CTA ---
        composeRule.onNodeWithText("Ready to cut, Alex").assertIsDisplayed()
        composeRule.onNodeWithTag("home_jump_library").assertIsDisplayed().performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("nav_analyze").performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("home_jump_studio").assertIsDisplayed().performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("empty_studio_cta").assertIsDisplayed().performClick()
        composeRule.waitForIdle()

        // Load a 1-tap Home Quick-Start Style Starter and verify Blueprint Spec Sheet appears
        scrollLazyAndClick("analyze_list", "home_preset_0")
        assertEquals("Coffee Match-Cut", cutSyncVm.activeBlueprint.value?.title)

        scrollLazyAndClick("analyze_list", "active_engine_pill")
        scrollLazyAndClick("settings_list", "settings_back_button")

        // --- 1. TOP BAR + ACCOUNT MENU + SETTINGS SCREEN (EVERY BUTTON PRESS) ---
        composeRule.onNodeWithTag("account_menu_button").performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithText("Kin & OpenRouter Keys").assertIsDisplayed().performClick()
        composeRule.waitForIdle()

        // Toggle all 3 appearance segments
        scrollLazyAndClick("settings_list", "theme_light")
        assertEquals(ThemePreference.LIGHT, runBlocking { fakeSettings.getCurrentSettings().themePreference })

        scrollLazyAndClick("settings_list", "theme_dark")
        assertEquals(ThemePreference.DARK, runBlocking { fakeSettings.getCurrentSettings().themePreference })

        scrollLazyAndClick("settings_list", "theme_system")
        assertEquals(ThemePreference.SYSTEM, runBlocking { fakeSettings.getCurrentSettings().themePreference })

        // Toggle Kin membership switch & key visibility, then add an OpenRouter key
        scrollLazyAndClick("settings_list", "kin_membership_switch")
        assertTrue(runBlocking { fakeSettings.getCurrentSettings().isUserInKin })

        scrollLazyAndType("settings_list", "key_label_input", "Primary Studio Key")
        scrollLazyAndType("settings_list", "openrouter_api_key_input", "sk-or-v1-validkey9876543210")
        scrollLazyAndClick("settings_list", "toggle_key_visibility_button")
        scrollLazyAndClick("settings_list", "add_openrouter_key_button")

        composeRule.waitUntil(timeoutMillis = 5_000L) {
            runBlocking { fakeSettings.getCurrentSettings().keyProfiles.isNotEmpty() }
        }
        composeRule.waitForIdle()

        // Verify Top 5 Vision+Text model rows appeared and select a different model + refresh
        val firstProfile = runBlocking { fakeSettings.getCurrentSettings().activeProfile!! }
        assertEquals(5, firstProfile.topFiveModels.size)

        scrollLazyAndClick("settings_list", "select_model_openai/gpt-4o")
        assertEquals("openai/gpt-4o", runBlocking { fakeSettings.getCurrentSettings().activeProfile?.selectedModelId })

        scrollLazyAndClick("settings_list", "refresh_models_${firstProfile.id}")

        // Add a 2nd key and press "Use" on the 1st key to verify multi-key switching
        scrollLazyAndType("settings_list", "key_label_input", "Backup Studio Key")
        scrollLazyAndType("settings_list", "openrouter_api_key_input", "sk-or-v1-secondkey1234567890")
        scrollLazyAndClick("settings_list", "add_openrouter_key_button")
        composeRule.waitUntil(timeoutMillis = 5_000L) {
            runBlocking { fakeSettings.getCurrentSettings().keyProfiles.size == 2 }
        }
        composeRule.waitForIdle()
        scrollLazyAndClick("settings_list", "use_key_${firstProfile.id}")
        assertEquals(firstProfile.id, runBlocking { fakeSettings.getCurrentSettings().activeKeyId })
        val secondProfile = runBlocking { fakeSettings.getCurrentSettings().keyProfiles.first { it.id != firstProfile.id } }
        scrollLazyAndClick("settings_list", "delete_key_${secondProfile.id}")

        // Toggle auto-use OpenRouter switch off and back on
        scrollLazyAndClick("settings_list", "kin_auto_switch")
        assertFalse(runBlocking { fakeSettings.getCurrentSettings().autoUseKinOpenRouter })
        scrollLazyAndClick("settings_list", "kin_auto_switch")
        assertTrue(runBlocking { fakeSettings.getCurrentSettings().autoUseKinOpenRouter })

        // Navigate back to Analyze
        scrollLazyAndClick("settings_list", "settings_back_button")

        // --- 2. ANALYZE SCREEN: PASTE + REFERENCE URL + ERROR FALLBACK BUTTONS + UPLOADED VIDEO ---
        composeRule.onNodeWithTag("active_engine_pill").assertIsDisplayed()
        val clipboardMgr = context.getSystemService(Context.CLIPBOARD_SERVICE) as android.content.ClipboardManager
        clipboardMgr.setPrimaryClip(android.content.ClipData.newPlainText("url", "https://youtube.com/shorts/dQw4w9WgXcQ"))
        scrollLazyAndClick("analyze_list", "paste_ref_url_button")
        assertEquals("https://youtube.com/shorts/dQw4w9WgXcQ", cutSyncVm.referenceUrlInput.value)

        // Trigger YouTube-on-OpenRouter fallback error card & exercise its recovery buttons
        scrollLazyAndClick("analyze_list", "analyze_button")
        composeRule.waitUntil(timeoutMillis = 5_000L) {
            cutSyncVm.analysisState.value is UiState.Error
        }
        composeRule.waitForIdle()
        scrollLazyAndClick("analyze_list", "error_kin_settings_button")
        scrollLazyAndClick("settings_list", "settings_back_button")
        scrollLazyAndClick("analyze_list", "error_gemini_fallback_button")
        composeRule.waitUntil(timeoutMillis = 5_000L) {
            cutSyncVm.analysisState.value is UiState.Success
        }
        composeRule.waitForIdle()

        scrollLazyAndClick("analyze_list", "clear_ref_url_button")
        assertEquals("", cutSyncVm.referenceUrlInput.value)

        // Simulate user uploading a reference clip (e.g. saved Instagram Reel)
        cutSyncVm.onReferenceClipSelected(context, uploadedRefClip.uri)
        composeRule.waitForIdle()
        scrollLazyAndClick("analyze_list", "clear_ref_clip_button")
        assertEquals(null, cutSyncVm.pickedReferenceClip.value)

        // Re-upload reference clip & run Analyze Style!
        cutSyncVm.onReferenceClipSelected(context, uploadedRefClip.uri)
        composeRule.waitForIdle()
        scrollLazyAndClick("analyze_list", "analyze_button")
        composeRule.waitUntil(timeoutMillis = 5_000L) {
            cutSyncVm.analysisState.value is UiState.Success
        }
        composeRule.waitForIdle()

        // Save analyzed blueprint to cloud & proceed to Recreate
        scrollLazyAndClick("analyze_list", "save_blueprint_button")
        assertEquals(1, fakeRepo.currentBlueprints().size)

        scrollLazyAndClick("analyze_list", "recreate_cta")

        // --- 3. REMIX SETUP SCREEN: TOPIC + MEDIA BIN + BACK + AUTO-EDIT ---
        scrollLazyAndClick("remix_list", "remix_back_button")
        scrollLazyAndClick("analyze_list", "recreate_cta")

        scrollLazyAndType("remix_list", "remix_topic_input", "Minimalist Coffee Desk Setup")
        cutSyncVm.onUserClipsPicked(context, listOf(userClip1.uri, userClip2.uri))
        composeRule.waitUntil(timeoutMillis = 3_000L) {
            cutSyncVm.userClips.value.size == 2
        }
        composeRule.waitForIdle()

        // Remove clip 0 and add back, then trigger Auto-Edit My Reel!
        scrollLazyAndClick("remix_list", "remove_user_clip_0")
        cutSyncVm.onUserClipsPicked(context, listOf(userClip1.uri))
        composeRule.waitUntil(timeoutMillis = 3_000L) {
            cutSyncVm.userClips.value.size == 2
        }
        composeRule.waitForIdle()

        composeRule.onNodeWithTag("remix_list").performScrollToNode(hasTestTag("build_remix_button"))
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("build_remix_button").assertIsEnabled().performClick()
        composeRule.waitForIdle()
        try {
            composeRule.waitUntil(timeoutMillis = 5_000L) {
                cutSyncVm.remixBuildState.value is UiState.Success
            }
        } catch (t: Throwable) {
            throw AssertionError(
                "Remix did not complete: remixBuildState=${cutSyncVm.remixBuildState.value}, " +
                    "userClips=${cutSyncVm.userClips.value.size}, activeBp=${cutSyncVm.activeBlueprint.value?.id}, " +
                    "activeProject=${cutSyncVm.activeProject.value?.id}",
                t
            )
        }
        composeRule.waitForIdle()

        // --- 4. STUDIO EDITOR SCREEN: EVERY SINGLE BUTTON PRESS ---
        assertNotNull(cutSyncVm.activeProject.value)

        // Preview transport buttons
        composeRule.onNodeWithTag("preview_play_pause_button").performClick()
        composeRule.onNodeWithTag("preview_restart_button").performClick()

        // Select timeline slot 1 and reorder
        composeRule.onNodeWithTag("timeline_slot_1").performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("move_slot_left_button").performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("move_slot_right_button").performClick()
        composeRule.waitForIdle()

        // Tab 0: Trim & Speed chips (press ALL 4 speed chips)
        composeRule.onNodeWithTag("inspector_tab_0").performScrollTo().performClick()
        listOf(0.75, 1.0, 1.25, 1.5).forEach { spd ->
            composeRule.onNodeWithTag("speed_chip_$spd").performScrollTo().performClick()
            composeRule.waitForIdle()
        }

        // Tab 1: Motion presets (press ALL 4 zoom chips)
        composeRule.onNodeWithTag("inspector_tab_1").performScrollTo().performClick()
        ZoomEffect.entries.forEach { zoom ->
            composeRule.onNodeWithTag("zoom_chip_${zoom.name}").performScrollTo().performClick()
            composeRule.waitForIdle()
        }

        // Tab 2: Color Grade (press ALL 4 mood chips)
        composeRule.onNodeWithTag("inspector_tab_2").performScrollTo().performClick()
        ColorMood.entries.forEach { mood ->
            composeRule.onNodeWithTag("mood_chip_${mood.name}").performScrollTo().performClick()
            composeRule.waitForIdle()
        }
        assertEquals(ColorMood.HIGH_CONTRAST, cutSyncVm.activeProject.value!!.colorMoodEnum)

        // Tab 3: Captions + Vertical placement (press ALL 3 placement chips)
        composeRule.onNodeWithTag("inspector_tab_3").performScrollTo().performClick()
        composeRule.onNodeWithTag("slot_caption_input").performScrollTo().performTextReplacement("Clean Desk Ritual")
        CaptionPlacement.entries.forEach { pos ->
            composeRule.onNodeWithTag("caption_pos_${pos.name}").performScrollTo().performClick()
            composeRule.waitForIdle()
        }
        assertEquals(CaptionPlacement.BOTTOM, cutSyncVm.activeProject.value!!.captionPlacementEnum)

        // Remove 1 slot (4 -> 3) and save project to cloud
        val initialSlots = cutSyncVm.activeProject.value!!.slots.size
        composeRule.onNodeWithTag("remove_slot_button").performScrollTo().performClick()
        composeRule.waitForIdle()
        assertEquals(initialSlots - 1, cutSyncVm.activeProject.value!!.slots.size)

        composeRule.onNodeWithTag("save_project_button").performScrollTo().performClick()
        composeRule.waitForIdle()

        // Press Export MP4 and close/cancel the export dialog cleanly
        composeRule.onNodeWithTag("export_mp4_button").performScrollTo().performClick()
        composeRule.waitForIdle()
        runCatching { composeRule.onNodeWithText("Cancel").performClick() }
        runCatching { composeRule.onNodeWithText("Close").performClick() }
        composeRule.waitForIdle()

        // --- 5. LIBRARY SCREEN: SWITCH TABS, OPEN, RECREATE, DELETE, EMPTY CTA ---
        composeRule.onNodeWithTag("nav_library").performClick()
        composeRule.waitForIdle()

        // Projects tab
        composeRule.onNodeWithTag("library_tab_1").performClick()
        composeRule.waitForIdle()
        val savedProj = fakeRepo.currentProjects().first()
        scrollLazyAndClick("library_list", "open_project_${savedProj.id}")

        // Returned to Studio cleanly
        composeRule.onNodeWithTag("export_mp4_button").assertIsDisplayed()

        // Back to Library -> delete project -> verify empty Projects CTA -> Blueprints tab -> recreate & delete blueprint
        composeRule.onNodeWithTag("nav_library").performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("library_tab_1").performClick()
        composeRule.waitForIdle()
        scrollLazyAndClick("library_list", "delete_project_${savedProj.id}")
        composeRule.onNodeWithTag("empty_library_cta").assertIsDisplayed()

        composeRule.onNodeWithTag("library_tab_0").performClick()
        composeRule.waitForIdle()
        val savedBp = fakeRepo.currentBlueprints().first()
        scrollLazyAndClick("library_list", "recreate_blueprint_${savedBp.id}")
        scrollLazyAndClick("remix_list", "remix_back_button")

        composeRule.onNodeWithTag("nav_library").performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("library_tab_0").performClick()
        composeRule.waitForIdle()
        scrollLazyAndClick("library_list", "delete_blueprint_${savedBp.id}")
        composeRule.onNodeWithTag("empty_library_cta").performClick()
        composeRule.waitForIdle()

        // --- 6. NAV BAR HOME TAB + SETTINGS LOGOUT CANCEL + ACCOUNT MENU DEDICATED LOGOUT ---
        composeRule.onNodeWithTag("nav_studio").performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("nav_analyze").performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("open_settings_button").performClick()
        composeRule.waitForIdle()
        scrollLazyAndClick("settings_list", "delete_key_${firstProfile.id}")
        assertTrue(runBlocking { fakeSettings.getCurrentSettings().keyProfiles.isEmpty() })

        // Open LogoutScreen from Settings and tap "Stay in Studio"
        scrollLazyAndClick("settings_list", "settings_logout_button")
        composeRule.onNodeWithTag("cancel_logout_button").performClick()
        composeRule.waitForIdle()
        assertFalse(signedOutTriggered)
        scrollLazyAndClick("settings_list", "settings_back_button")

        // Open ProfileScreen and test Logout
        composeRule.onNodeWithTag("open_profile_button").performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("profile_sign_out_button").performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("confirm_logout_button").performClick()
        composeRule.waitForIdle()
        assertTrue(signedOutTriggered)
    }
}

