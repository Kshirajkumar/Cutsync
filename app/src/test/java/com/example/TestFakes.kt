package com.example

import android.content.Context
import android.graphics.Bitmap
import android.net.Uri
import com.example.data.AiReelRepository
import com.example.data.AiReelService
import com.example.data.CutSyncDataRepository
import com.example.data.OpenRouterInferenceConfig
import com.example.data.ParsedReferenceLink
import com.example.data.SettingsStore
import com.example.data.YoutubeRequiresLocalClipOrGeminiException
import com.example.media.ClipMetadata
import com.example.model.BlueprintShot
import com.example.model.CaptionPlacement
import com.example.model.ColorMood
import com.example.model.KinApiKeyProfile
import com.example.model.KinSettingsState
import com.example.model.OpenRouterModelOption
import com.example.model.ProjectStatus
import com.example.model.RemixProject
import com.example.model.SourcePlatform
import com.example.model.StyleBlueprint
import com.example.model.ThemePreference
import com.example.model.TimelineSlot
import com.example.model.ZoomEffect
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.map
import java.util.UUID

class FakeCutSyncDataRepository : CutSyncDataRepository {
    private val blueprints = MutableStateFlow<List<StyleBlueprint>>(emptyList())
    private val projects = MutableStateFlow<List<RemixProject>>(emptyList())

    override fun observeBlueprints(userId: String): Flow<List<StyleBlueprint>> =
        blueprints.map { list -> list.filter { it.userId == userId } }

    override fun observeProjects(userId: String): Flow<List<RemixProject>> =
        projects.map { list -> list.filter { it.userId == userId } }

    override suspend fun saveBlueprint(blueprint: StyleBlueprint): Result<String> {
        val assignedId = blueprint.id.ifBlank { "bp_${UUID.randomUUID().toString().take(8)}" }
        val owner = blueprint.userId.ifBlank { "test_user_1" }
        val stored = blueprint.copy(id = assignedId, userId = owner)
        blueprints.value = listOf(stored) + blueprints.value.filterNot { it.id == assignedId }
        return Result.success(assignedId)
    }

    override suspend fun deleteBlueprint(userId: String, blueprintId: String): Result<Unit> {
        blueprints.value = blueprints.value.filterNot { it.userId == userId && it.id == blueprintId }
        return Result.success(Unit)
    }

    override suspend fun createProject(project: RemixProject): Result<String> {
        val assignedId = project.id.ifBlank { "proj_${UUID.randomUUID().toString().take(8)}" }
        val owner = project.userId.ifBlank { "test_user_1" }
        val stored = project.copy(id = assignedId, userId = owner)
        projects.value = listOf(stored) + projects.value.filterNot { it.id == assignedId }
        return Result.success(assignedId)
    }

    override suspend fun updateProjectTimeline(
        userId: String,
        projectId: String,
        title: String,
        slots: List<TimelineSlot>,
        colorMood: ColorMood,
        captionPlacement: CaptionPlacement,
        status: ProjectStatus,
    ): Result<Unit> {
        projects.value = projects.value.map { proj ->
            if (proj.id == projectId && proj.userId == userId) {
                proj.copy(
                    title = title,
                    slots = slots,
                    colorMood = colorMood.name,
                    captionPlacement = captionPlacement.name,
                    status = status.name
                )
            } else proj
        }
        return Result.success(Unit)
    }

    override suspend fun markProjectExported(
        userId: String,
        projectId: String,
        exportedUri: String,
    ): Result<Unit> {
        projects.value = projects.value.map { proj ->
            if (proj.id == projectId && proj.userId == userId) {
                proj.copy(status = ProjectStatus.EXPORTED.name, lastExportedUri = exportedUri)
            } else proj
        }
        return Result.success(Unit)
    }

    override suspend fun deleteProject(userId: String, projectId: String): Result<Unit> {
        projects.value = projects.value.filterNot { it.userId == userId && it.id == projectId }
        return Result.success(Unit)
    }

    fun currentBlueprints(): List<StyleBlueprint> = blueprints.value
    fun currentProjects(): List<RemixProject> = projects.value
}

class FakeSettingsStore : SettingsStore {
    private val _state = MutableStateFlow(KinSettingsState())
    override val settingsFlow: Flow<KinSettingsState> = _state
    private val plainKeys = mutableMapOf<String, String>()

    override suspend fun getCurrentSettings(): KinSettingsState = _state.value

    override suspend fun setThemePreference(preference: ThemePreference) {
        _state.value = _state.value.copy(themePreference = preference)
    }

    override suspend fun setUserInKin(inKin: Boolean) {
        _state.value = _state.value.copy(isUserInKin = inKin)
    }

    override suspend fun setAutoUseKinOpenRouter(autoUse: Boolean) {
        _state.value = _state.value.copy(autoUseKinOpenRouter = autoUse)
    }

    override suspend fun addKinOpenRouterKey(
        label: String,
        rawApiKey: String,
        topFiveModels: List<OpenRouterModelOption>,
    ): KinApiKeyProfile {
        val id = "key_${UUID.randomUUID().toString().take(8)}"
        val capped = topFiveModels.take(5)
        plainKeys[id] = rawApiKey.trim()
        val profile = KinApiKeyProfile(
            id = id,
            label = label.ifBlank { "OpenRouter Key" },
            maskedKey = "${rawApiKey.take(6)}••••${rawApiKey.takeLast(4)}",
            encryptedKey = "enc_$id",
            topFiveModels = capped,
            selectedModelId = capped.firstOrNull()?.id ?: "google/gemini-2.5-flash"
        )
        _state.value = _state.value.copy(
            isUserInKin = true,
            autoUseKinOpenRouter = true,
            keyProfiles = listOf(profile) + _state.value.keyProfiles,
            activeKeyId = id
        )
        return profile
    }

    override suspend fun selectActiveKey(keyId: String) {
        _state.value = _state.value.copy(
            activeKeyId = keyId,
            isUserInKin = true,
            autoUseKinOpenRouter = true
        )
    }

    override suspend fun selectModelForKey(keyId: String, modelId: String) {
        _state.value = _state.value.copy(
            keyProfiles = _state.value.keyProfiles.map { profile ->
                if (profile.id == keyId) profile.copy(selectedModelId = modelId) else profile
            }
        )
    }

    override suspend fun updateTopFiveModelsForKey(keyId: String, topFiveModels: List<OpenRouterModelOption>) {
        val capped = topFiveModels.take(5)
        _state.value = _state.value.copy(
            keyProfiles = _state.value.keyProfiles.map { profile ->
                if (profile.id == keyId) {
                    val selected = if (capped.any { it.id == profile.selectedModelId }) {
                        profile.selectedModelId
                    } else {
                        capped.firstOrNull()?.id ?: profile.selectedModelId
                    }
                    profile.copy(topFiveModels = capped, selectedModelId = selected)
                } else profile
            }
        )
    }

    override suspend fun removeKey(keyId: String) {
        plainKeys.remove(keyId)
        val remaining = _state.value.keyProfiles.filterNot { it.id == keyId }
        val nextActive = if (_state.value.activeKeyId == keyId) remaining.firstOrNull()?.id else _state.value.activeKeyId
        _state.value = _state.value.copy(keyProfiles = remaining, activeKeyId = nextActive)
    }

    override suspend fun saveCreatorOnboardingProfile(
        displayName: String,
        niche: String,
        enrollInKin: Boolean,
    ) {
        _state.value = _state.value.copy(
            creatorDisplayName = displayName.trim().ifBlank { _state.value.creatorDisplayName },
            preferredNiche = niche.trim().ifBlank { _state.value.preferredNiche },
            isUserInKin = if (enrollInKin) true else _state.value.isUserInKin,
            hasCompletedSignUpOnboarding = true
        )
    }

    override fun decryptProfileKey(profile: KinApiKeyProfile): String =
        plainKeys[profile.id].orEmpty()
}

class FakeAiReelService : AiReelService {
    private val realParser = AiReelRepository()
    var stepDelayMs: Long = 15L
    var nextAnalysisError: Exception? = null
    var nextRemixError: Exception? = null
    var lastOpenRouterConfigUsed: OpenRouterInferenceConfig? = null
    var analyzeCallCount = 0
    var remixCallCount = 0

    override fun parseReferenceUrl(rawInput: String): ParsedReferenceLink =
        realParser.parseReferenceUrl(rawInput)

    override suspend fun analyzeReference(
        context: Context,
        pastedUrl: String,
        localVideoUri: Uri?,
        openRouterConfig: OpenRouterInferenceConfig?,
        preferFastFallback: Boolean,
        onStepEvent: (stepIndex: Int, message: String, chars: Int) -> Unit,
    ): StyleBlueprint {
        analyzeCallCount++
        lastOpenRouterConfigUsed = openRouterConfig
        nextAnalysisError?.let { err ->
            nextAnalysisError = null
            throw err
        }

        val parsed = parseReferenceUrl(pastedUrl)
        if (localVideoUri == null && openRouterConfig != null && parsed.type == com.example.data.ReferenceInputType.YOUTUBE_URL) {
            throw YoutubeRequiresLocalClipOrGeminiException()
        }

        onStepEvent(0, "Inspecting video keyframes...", 40)
        delay(stepDelayMs)
        onStepEvent(1, if (openRouterConfig != null) "Routing via Kin (${openRouterConfig.primaryModelId})..." else "Connecting Gemini...", 180)
        delay(stepDelayMs)
        onStepEvent(2, "Decoding cuts, hook & BPM...", 620)
        delay(stepDelayMs)
        onStepEvent(3, "Structuring StyleBlueprint...", 1140)

        val platform = when {
            localVideoUri != null && parsed.type == com.example.data.ReferenceInputType.INSTAGRAM_REEL_URL -> SourcePlatform.INSTAGRAM_REEL
            localVideoUri != null -> SourcePlatform.UPLOADED_CLIP
            else -> SourcePlatform.YOUTUBE_SHORTS
        }

        return StyleBlueprint(
            title = if (localVideoUri != null) "Kinetic Match-Cut Reel DNA" else "Punch-Cut Shorts Formula",
            sourcePlatform = platform.name,
            sourceUrl = pastedUrl.ifBlank { null },
            totalDurationMs = 9_600L,
            aspectRatio = "9:16",
            pacingStyle = "Beat-Synced Match Cut",
            estimatedBpm = 128L,
            hookStrategy = "Immediate 0.8s movement whip + bold top-third question hook",
            colorGradingProfile = "Warm Studio Contrast (+10% contrast, warm midtones)",
            audioCueSummary = "Downbeat snap transitions every 1.2s–2.4s",
            captionStyle = "Centered bold kinetic captions (4 words max)",
            overallSummary = "High-retention 9:16 creator edit driven by crisp action match-cuts.",
            shots = listOf(
                BlueprintShot(0, 1400L, "Hook Close-Up", "Punch Pulse", "Beat Cut", 1.25, "Wait for this...", "Tight opener moving toward lens"),
                BlueprintShot(1, 2200L, "Process Mid-Shot", "Zoom In", "Match Cut", 1.0, "Here is the trick", "Hands or main action in center frame"),
                BlueprintShot(2, 2600L, "Detail B-Roll", "Slow Drift", "Whip Cut", 1.5, "Watch the texture", "Accelerated B-roll transition"),
                BlueprintShot(3, 3400L, "Final Payoff", "Static", "Hard Cut", 1.0, "Save this method", "Clean wide hero reveal")
            )
        )
    }

    override suspend fun generateRemixPlan(
        blueprint: StyleBlueprint,
        clips: List<ClipMetadata>,
        userTopic: String,
        openRouterConfig: OpenRouterInferenceConfig?,
        preferFastFallback: Boolean,
        onStepEvent: (stepIndex: Int, message: String, chars: Int) -> Unit,
    ): RemixProject {
        remixCallCount++
        lastOpenRouterConfigUsed = openRouterConfig
        nextRemixError?.let { err ->
            nextRemixError = null
            throw err
        }
        require(clips.isNotEmpty()) { "At least one clip required" }

        onStepEvent(0, "Inspecting ${clips.size} clips...", 90)
        delay(stepDelayMs)
        onStepEvent(1, "Mapping beats for ${userTopic.ifBlank { "Creator Reel" }}...", 540)
        delay(stepDelayMs)
        onStepEvent(2, "Assembling editable 9:16 timeline...", 1020)

        val topicWord = userTopic.trim().ifBlank { "Studio Highlight" }
        val slots = blueprint.shots.mapIndexed { idx, shot ->
            val clip = clips[idx % clips.size]
            val maxDur = clip.durationMs.coerceAtLeast(600L)
            val windowEnd = minOf(shot.durationMs.coerceAtLeast(600L), maxDur)
            val zoom = when (idx % 4) {
                0 -> ZoomEffect.PUNCH_PULSE
                1 -> ZoomEffect.ZOOM_IN
                2 -> ZoomEffect.SLOW_PAN
                else -> ZoomEffect.NONE
            }
            TimelineSlot(
                slotIndex = idx,
                blueprintShotLabel = shot.shotType,
                sourceUriString = clip.uri.toString(),
                sourceLabel = clip.displayName,
                clipDurationMs = maxDur,
                trimStartMs = 0L,
                trimEndMs = windowEnd,
                speedMultiplier = shot.speedMultiplier.coerceIn(0.5, 2.0),
                zoomEffect = zoom.name,
                transitionLabel = shot.transitionType.ifBlank { "Beat Cut" },
                overlayCaption = "${shot.shotType}: ${topicWord.take(22)}"
            )
        }

        return RemixProject(
            blueprintId = blueprint.id.ifBlank { "bp_local" },
            blueprintTitle = blueprint.title,
            title = "${topicWord.take(28)} — Remix",
            userTopic = userTopic,
            status = ProjectStatus.READY.name,
            colorMood = ColorMood.WARM_POP.name,
            captionPlacement = CaptionPlacement.CENTER.name,
            slots = slots
        )
    }
}

fun testClipMeta(
    name: String,
    durationMs: Long = 4_500L,
    width: Int = 1080,
    height: Int = 1920,
): ClipMetadata {
    val bmp = Bitmap.createBitmap(16, 28, Bitmap.Config.ARGB_8888)
    return ClipMetadata(
        uri = Uri.parse("content://media/external/video/media/${name.hashCode()}"),
        displayName = name,
        durationMs = durationMs,
        width = width,
        height = height,
        sampleFrames = listOf(bmp)
    )
}

fun sampleTopFiveModels(): List<OpenRouterModelOption> = listOf(
    OpenRouterModelOption("google/gemini-2.5-flash", "Gemini 2.5 Flash", "Google", 1_000_000, suitabilityNote = "Fast vision + JSON"),
    OpenRouterModelOption("openai/gpt-4o", "GPT-4o", "OpenAI", 128_000, suitabilityNote = "High-precision pacing"),
    OpenRouterModelOption("anthropic/claude-3.7-sonnet", "Claude 3.7 Sonnet", "Anthropic", 200_000, suitabilityNote = "Nuanced hook copy"),
    OpenRouterModelOption("qwen/qwen2.5-vl-72b-instruct", "Qwen 2.5 VL 72B", "Qwen", 131_072, suitabilityNote = "Dense vision frames"),
    OpenRouterModelOption("openai/gpt-4o-mini", "GPT-4o Mini", "OpenAI", 128_000, suitabilityNote = "Low latency"),
)
