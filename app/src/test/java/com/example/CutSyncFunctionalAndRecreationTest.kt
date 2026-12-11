package com.example

import android.content.Context
import android.net.Uri
import androidx.test.core.app.ApplicationProvider
import com.example.core.NetworkCondition
import com.example.core.NetworkMonitor
import com.example.data.AiReelRepository
import com.example.data.OpenRouterApiException
import com.example.data.OpenRouterClient
import com.example.data.ReferenceInputType
import com.example.media.ClipMetadata
import com.example.media.Media3CompositionEngine
import com.example.model.BlueprintShot
import com.example.model.CaptionPlacement
import com.example.model.ColorMood
import com.example.model.ErrorKind
import com.example.model.SourcePlatform
import com.example.model.StepStatus
import com.example.model.StyleBlueprint
import com.example.model.UiState
import com.example.model.ZoomEffect
import com.example.viewmodel.CutSyncViewModel
import com.example.viewmodel.SettingsViewModel
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.setMain
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import kotlin.random.Random

@OptIn(ExperimentalCoroutinesApi::class)
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class CutSyncFunctionalAndRecreationTest {

    private val testDispatcher = StandardTestDispatcher()
    private lateinit var context: Context
    private lateinit var fakeRepo: FakeCutSyncDataRepository
    private lateinit var fakeAi: FakeAiReelService
    private lateinit var fakeSettings: FakeSettingsStore

    @Before
    fun setup() {
        Dispatchers.setMain(testDispatcher)
        NetworkMonitor.forceOnlineForTests = true
        NetworkMonitor.forceFastNetworkForTests = true
        context = ApplicationProvider.getApplicationContext()
        fakeRepo = FakeCutSyncDataRepository()
        fakeAi = FakeAiReelService()
        fakeSettings = FakeSettingsStore()
    }

    @After
    fun tearDown() {
        NetworkMonitor.forceOnlineForTests = null
        NetworkMonitor.forceFastNetworkForTests = null
        Dispatchers.resetMain()
    }

    @Test
    fun `functional - reference URL parser handles Shorts, Watch, YoutuBe, Instagram and unknown links`() {
        val parser = AiReelRepository()

        val shorts = parser.parseReferenceUrl("https://www.youtube.com/shorts/dQw4w9WgXcQ?feature=share")
        assertEquals(ReferenceInputType.YOUTUBE_URL, shorts.type)
        assertEquals("https://www.youtube.com/watch?v=dQw4w9WgXcQ", shorts.normalizedYoutubeUrl)

        val shortUrl = parser.parseReferenceUrl("https://youtu.be/abc123XYZ")
        assertEquals(ReferenceInputType.YOUTUBE_URL, shortUrl.type)
        assertEquals("https://www.youtube.com/watch?v=abc123XYZ", shortUrl.normalizedYoutubeUrl)

        val watchUrl = parser.parseReferenceUrl("https://m.youtube.com/watch?v=xyz987LMN&t=3s")
        assertEquals(ReferenceInputType.YOUTUBE_URL, watchUrl.type)
        assertEquals("https://www.youtube.com/watch?v=xyz987LMN", watchUrl.normalizedYoutubeUrl)

        val igUrl = parser.parseReferenceUrl("https://www.instagram.com/reel/C8xYz99AbCd/")
        assertEquals(ReferenceInputType.INSTAGRAM_REEL_URL, igUrl.type)

        val unknown = parser.parseReferenceUrl("not a link")
        assertEquals(ReferenceInputType.UNKNOWN_URL, unknown.type)
    }

    @Test
    fun `functional - OpenRouter curates strictly top 5 vision plus text models and ignores free or text-only`() {
        val rawModelsJson = """
            {
              "data": [
                {"id": "meta-llama/llama-3.1-8b-instruct", "name": "Llama 3.1 8B", "context_length": 128000, "architecture": {"input_modalities": ["text"], "output_modalities": ["text"]}},
                {"id": "google/gemini-2.5-flash:free", "name": "Gemini Free", "context_length": 1000000, "architecture": {"input_modalities": ["text", "image"], "output_modalities": ["text"]}},
                {"id": "google/gemini-2.5-flash", "name": "Google: Gemini 2.5 Flash", "context_length": 1000000, "architecture": {"input_modalities": ["text", "image", "video"], "output_modalities": ["text"]}},
                {"id": "openai/gpt-4o", "name": "OpenAI: GPT-4o", "context_length": 128000, "architecture": {"input_modalities": ["text", "image"], "output_modalities": ["text"]}},
                {"id": "anthropic/claude-3.7-sonnet", "name": "Anthropic: Claude 3.7 Sonnet", "context_length": 200000, "architecture": {"input_modalities": ["text", "image"], "output_modalities": ["text"]}},
                {"id": "qwen/qwen2.5-vl-72b-instruct", "name": "Qwen: Qwen 2.5 VL 72B", "context_length": 131072, "architecture": {"input_modalities": ["text", "image"], "output_modalities": ["text"]}},
                {"id": "openai/gpt-4o-mini", "name": "OpenAI: GPT-4o Mini", "context_length": 128000, "architecture": {"input_modalities": ["text", "image"], "output_modalities": ["text"]}},
                {"id": "openai/gpt-4.1", "name": "OpenAI: GPT-4.1", "context_length": 1000000, "architecture": {"input_modalities": ["text", "image"], "output_modalities": ["text"]}}
              ]
            }
        """.trimIndent()

        val topFive = OpenRouterClient.extractTopFiveVisionTextModels(rawModelsJson)
        assertEquals(5, topFive.size)
        assertTrue(topFive.none { it.id == "meta-llama/llama-3.1-8b-instruct" })
        assertTrue(topFive.none { it.id.endsWith(":free") })
        assertTrue(topFive.all { it.supportsVision && it.supportsText })
        assertEquals("google/gemini-2.5-flash", topFive.first().id)
    }

    @Test
    fun `functional - JSON parsers clamp out-of-range trim bounds and fallback cleanly`() {
        val ai = AiReelRepository()
        val bpJson = """
            ```json
            {
              "title": "Test Rhythm",
              "totalDurationMs": 7200,
              "aspectRatio": "9:16",
              "pacingStyle": "Whip Cuts",
              "estimatedBpm": 144,
              "hookStrategy": "Bold question",
              "colorGradingProfile": "Warm",
              "audioCueSummary": "Beat drops",
              "captionStyle": "Center bold",
              "overallSummary": "Fast opener",
              "shots": [
                {"durationMs": 2200, "shotType": "Hook", "cameraMotion": "Zoom In", "transitionType": "Whip Cut", "speedMultiplier": 1.25, "captionHint": "Wait", "visualDescription": "Reveal"}
              ]
            }
            ```
        """.trimIndent()
        val blueprint = ai.parseBlueprintJson(bpJson, SourcePlatform.UPLOADED_CLIP, null)
        assertEquals("Test Rhythm", blueprint.title)
        assertEquals(144L, blueprint.estimatedBpm)
        assertEquals(1, blueprint.shots.size)

        val clips = listOf(testClipMeta("clip_a.mp4", durationMs = 3000L))
        val remixJson = """
            {
              "projectTitle": "Coffee Remix",
              "colorMood": "COOL_CINEMA",
              "captionPlacement": "TOP",
              "slots": [
                {"clipIndex": 99, "trimStartMs": 100, "trimEndMs": 99000, "speedMultiplier": 1.5, "zoomEffect": "PUNCH_PULSE", "transitionLabel": "Whip", "overlayCaption": "Morning Ritual"}
              ]
            }
        """.trimIndent()
        val project = ai.parseRemixJson(remixJson, blueprint, clips, "Coffee")
        assertEquals(ColorMood.COOL_CINEMA, project.colorMoodEnum)
        assertEquals(CaptionPlacement.TOP, project.captionPlacementEnum)
        val slot = project.slots.single()
        assertTrue(slot.trimStartMs >= 0L)
        assertTrue(slot.trimEndMs <= 3000L)
        assertEquals(ZoomEffect.PUNCH_PULSE, slot.zoomEnum)
    }

    @Test
    fun `new test - user uploads reference video and system analyzes style end to end`() = runBlocking {
        val uploadedClip = testClipMeta("viral_reference_reel.mp4", durationMs = 9600L, width = 1080, height = 1920)
        val vm = CutSyncViewModel(
            repository = fakeRepo,
            aiRepository = fakeAi,
            settingsRepository = fakeSettings,
            currentUserId = "test_user_1",
            clipInspector = { _, _, _ -> uploadedClip }
        )

        // 1. User picks local reference video from device
        vm.onReferenceClipSelected(context, uploadedClip.uri)
        testDispatcher.scheduler.advanceUntilIdle()
        assertNotNull(vm.pickedReferenceClip.value)
        assertEquals("viral_reference_reel.mp4", vm.pickedReferenceClip.value?.displayName)

        // 2. Analyze via built-in Gemini first
        vm.analyzeReference(context)
        testDispatcher.scheduler.advanceUntilIdle()

        val analysisState = vm.analysisState.value
        assertTrue("Expected Success state after uploading reference clip, got $analysisState", analysisState is UiState.Success)
        val blueprint = vm.activeBlueprint.value!!
        assertEquals(SourcePlatform.UPLOADED_CLIP.name, blueprint.sourcePlatform)
        assertEquals(4, blueprint.shots.size)
        assertEquals(128L, blueprint.estimatedBpm)
        assertNull(fakeAi.lastOpenRouterConfigUsed)
        assertTrue(vm.analysisProgress.value.steps.all { it.status == StepStatus.COMPLETED && it.progressPercent == 100 })

        // 3. Enroll user in Kin with OpenRouter key + top 5 models, then re-analyze uploaded clip automatically via Kin!
        val settingsVm = SettingsViewModel(
            settingsRepository = fakeSettings,
            openRouterValidator = { Result.success(sampleTopFiveModels()) }
        )
        settingsVm.addOpenRouterKey(context, "Creator Studio Key", "sk-or-v1-testkey1234567890")
        testDispatcher.scheduler.advanceUntilIdle()

        val activeKey = fakeSettings.getCurrentSettings().activeProfile!!
        settingsVm.selectModelForKey(activeKey.id, "anthropic/claude-3.7-sonnet")
        testDispatcher.scheduler.advanceUntilIdle()

        vm.analyzeReference(context)
        testDispatcher.scheduler.advanceUntilIdle()
        assertEquals("anthropic/claude-3.7-sonnet", fakeAi.lastOpenRouterConfigUsed?.primaryModelId)
        assertEquals(5, fakeAi.lastOpenRouterConfigUsed?.fallbackModels?.size)

        // 4. Save analyzed blueprint to cloud
        vm.saveActiveBlueprintToCloud()
        testDispatcher.scheduler.advanceUntilIdle()
        assertEquals(1, fakeRepo.currentBlueprints().size)
        assertTrue(vm.activeBlueprint.value!!.id.isNotBlank())
    }

    @Test
    fun `recreate test - random Reels creation testing across various topics and clip pools`() = runBlocking {
        // Seed user into Kin with OpenRouter key
        val topModels = sampleTopFiveModels()
        fakeSettings.addKinOpenRouterKey("Kin Key", "sk-or-v1-recreatekey123456", topModels)

        val clipMetaByUri = mutableMapOf<Uri, ClipMetadata>()
        val vm = CutSyncViewModel(
            repository = fakeRepo,
            aiRepository = fakeAi,
            settingsRepository = fakeSettings,
            currentUserId = "test_user_1",
            clipInspector = { _, uri, _ ->
                clipMetaByUri[uri] ?: testClipMeta(uri.lastPathSegment ?: "clip.mp4", durationMs = 5200L)
            }
        )

        val topics = listOf(
            "Espresso Pour-Over Morning Workflow",
            "Minimalist Desk Setup Tour",
            "Streetwear Sneaker Unboxing",
            "Midnight Spicy Ramen Recipe",
            "Alpine Drone FPV Reveal",
            "Heavy Bag Boxing Conditioning"
        )

        val random = Random(seed = 42)

        topics.forEachIndexed { runIndex, topic ->
            // Create randomized reference blueprint per topic
            val shotCount = random.nextInt(from = 3, until = 8)
            val randomizedBlueprint = StyleBlueprint(
                id = "bp_rand_$runIndex",
                userId = "test_user_1",
                title = "Blueprint #$runIndex",
                sourcePlatform = if (runIndex % 2 == 0) SourcePlatform.YOUTUBE_SHORTS.name else SourcePlatform.UPLOADED_CLIP.name,
                pacingStyle = if (runIndex % 2 == 0) "Whip Punch-Cut" else "Rhythmic Flow",
                estimatedBpm = random.nextLong(from = 92L, until = 172L),
                shots = List(shotCount) { sIdx ->
                    BlueprintShot(
                        index = sIdx,
                        durationMs = random.nextLong(from = 800L, until = 2900L),
                        shotType = "Beat ${sIdx + 1}",
                        cameraMotion = ZoomEffect.entries[sIdx % ZoomEffect.entries.size].label,
                        transitionType = listOf("Whip Cut", "Beat Cut", "Match Cut")[sIdx % 3],
                        speedMultiplier = listOf(0.75, 1.0, 1.25, 1.5)[sIdx % 4],
                        captionHint = "Step ${sIdx + 1}"
                    )
                }
            )
            vm.selectBlueprintForRemix(randomizedBlueprint)

            // Supply randomized pool of 1..6 user clips with varied lengths
            val clipCount = random.nextInt(from = 1, until = 7)
            val clipPool = List(clipCount) { cIdx ->
                val meta = testClipMeta(
                    name = "topic_${runIndex}_clip_${cIdx}.mp4",
                    durationMs = random.nextLong(from = 900L, until = 11_000L)
                )
                clipMetaByUri[meta.uri] = meta
                meta
            }
            vm.onUserClipsPicked(context, clipPool.map { it.uri })
            testDispatcher.scheduler.advanceUntilIdle()
            vm.onRemixTopicChanged(topic)

            var onReadyCalled = false
            vm.buildAiRemix(context = context, onProjectReady = { onReadyCalled = true })
            testDispatcher.scheduler.advanceUntilIdle()

            assertTrue("Expected onProjectReady callback for topic '$topic'", onReadyCalled)
            val project = vm.activeProject.value!!
            assertEquals(shotCount, project.slots.size)
            assertEquals(topic, project.userTopic)
            assertTrue(project.title.contains(topic.take(15)))

            // Assert trim invariants & topic caption mapping for every timeline slot
            project.slots.forEach { slot ->
                assertTrue("trimStartMs must be >= 0", slot.trimStartMs >= 0L)
                assertTrue("trimEndMs must exceed trimStartMs", slot.trimEndMs > slot.trimStartMs)
                assertTrue("trimEndMs must stay inside clipDurationMs", slot.trimEndMs <= slot.clipDurationMs)
                assertTrue("Caption should reflect topic", slot.overlayCaption.isNotBlank())
            }

            // Mutate timeline (trim, move, speed, zoom, mood, caption placement) & verify Media3 composition builds!
            if (project.slots.size >= 2) {
                vm.moveSlot(0, 1)
                assertEquals(0, vm.activeProject.value!!.slots[0].slotIndex)
            }
            vm.updateProjectColorMood(ColorMood.entries[runIndex % ColorMood.entries.size])
            vm.updateProjectCaptionPlacement(CaptionPlacement.entries[runIndex % CaptionPlacement.entries.size])
            vm.updateSlot(0) { it.copy(speedMultiplier = 1.25, zoomEffect = ZoomEffect.ZOOM_IN.name) }
            vm.saveActiveProjectChanges()
            testDispatcher.scheduler.advanceUntilIdle()

            val updatedProject = vm.activeProject.value!!
            val composition = Media3CompositionEngine.buildComposition(updatedProject)
            assertNotNull("Media3 Composition must assemble for topic '$topic'", composition)

            // Clear clips before next random run
            vm.userClips.value.forEach { vm.removeUserClip(it.uri) }
            clipMetaByUri.clear()
        }

        assertEquals(topics.size, fakeRepo.currentProjects().size)
    }

    @Test
    fun `functional - resilient error states, offline, slow network, and fallback paths work cleanly`() = runBlocking {
        val vm = CutSyncViewModel(
            repository = fakeRepo,
            aiRepository = fakeAi,
            settingsRepository = fakeSettings,
            currentUserId = "test_user_1",
        )

        // 0. Offline network immediately emits NETWORK_OFFLINE error
        NetworkMonitor.forceOnlineForTests = false
        vm.onReferenceUrlChanged("https://youtube.com/shorts/dQw4w9WgXcQ")
        vm.analyzeReference(context)
        val offlineErr = vm.analysisState.value as UiState.Error
        assertEquals(ErrorKind.NETWORK_OFFLINE, offlineErr.richError.kind)
        NetworkMonitor.forceOnlineForTests = true

        // 1. Instagram Reel link without local clip triggers actionable INSTAGRAM_BLOCKED error
        vm.onReferenceUrlChanged("https://www.instagram.com/reel/C8xYz99AbCd/")
        vm.analyzeReference(context)
        val igErr = vm.analysisState.value as UiState.Error
        assertEquals(ErrorKind.INSTAGRAM_BLOCKED, igErr.richError.kind)
        assertTrue(igErr.richError.canPickLocalClip)

        // 2. YouTube Shorts link while Kin OpenRouter is active returns clear fallback action
        fakeSettings.addKinOpenRouterKey("Test", "sk-or-v1-1234567890abcdef", sampleTopFiveModels())
        vm.onReferenceUrlChanged("https://youtube.com/shorts/dQw4w9WgXcQ")
        vm.analyzeReference(context)
        testDispatcher.scheduler.advanceUntilIdle()
        val ytOrErr = vm.analysisState.value as UiState.Error
        assertEquals(ErrorKind.YOUTUBE_OPENROUTER_UNSUPPORTED, ytOrErr.richError.kind)
        assertTrue(ytOrErr.richError.canUseGeminiFallback)

        // Slow network flag surfaces inside progress state during Gemini fallback
        NetworkMonitor.forceFastNetworkForTests = false
        vm.analyzeReference(context, forceBuiltInGemini = true)
        testDispatcher.scheduler.advanceUntilIdle()
        assertTrue(vm.analysisState.value is UiState.Success)
        assertEquals(NetworkCondition.SLOW, vm.analysisProgress.value.networkCondition)
        NetworkMonitor.forceFastNetworkForTests = true

        // 3. 401 Auth error surfaces Kin Settings CTA
        fakeAi.nextAnalysisError = OpenRouterApiException(401, "OpenRouter key unauthorized (401).")
        val uploaded = testClipMeta("clip_auth.mp4")
        val vmWithClip = CutSyncViewModel(
            repository = fakeRepo,
            aiRepository = fakeAi,
            settingsRepository = fakeSettings,
            currentUserId = "test_user_1",
            clipInspector = { _, _, _ -> uploaded }
        )
        vmWithClip.onReferenceClipSelected(context, uploaded.uri)
        testDispatcher.scheduler.advanceUntilIdle()
        vmWithClip.analyzeReference(context)
        testDispatcher.scheduler.advanceUntilIdle()
        val authErr = vmWithClip.analysisState.value as UiState.Error
        assertEquals(ErrorKind.AUTH_OR_CREDITS, authErr.richError.kind)
        assertTrue(authErr.richError.canOpenKinSettings)
    }
}
