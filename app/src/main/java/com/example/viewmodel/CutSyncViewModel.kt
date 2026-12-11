package com.example.viewmodel

import android.content.Context
import android.net.Uri
import android.util.Log
import androidx.annotation.OptIn
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import androidx.media3.common.util.UnstableApi
import androidx.media3.transformer.Transformer
import com.example.core.NetworkCondition
import com.example.core.NetworkMonitor
import com.example.data.AiReelService
import com.example.data.CutSyncDataRepository
import com.example.data.OpenRouterApiException
import com.example.data.OpenRouterInferenceConfig
import com.example.data.ParsedReferenceLink
import com.example.data.ReferenceInputType
import com.example.data.SettingsStore
import com.example.data.YoutubeRequiresLocalClipOrGeminiException
import com.example.media.ClipMetadata
import com.example.media.Media3CompositionEngine
import com.example.media.VideoMetadataHelper
import com.example.model.CaptionPlacement
import com.example.model.ColorMood
import com.example.model.ErrorKind
import com.example.model.ExportState
import com.example.model.PipelineProgressState
import com.example.model.PipelineStepItem
import com.example.model.ProjectStatus
import com.example.model.RemixProject
import com.example.model.RichErrorInfo
import com.example.model.StepStatus
import com.example.model.StyleBlueprint
import com.example.model.TimelineSlot
import com.example.model.UiState
import com.example.model.ZoomEffect
import com.google.firebase.firestore.FirebaseFirestoreException
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Job
import kotlinx.coroutines.TimeoutCancellationException
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

private const val TAG = "CutSyncViewModel"
private const val SLOW_NETWORK_THRESHOLD_MS = 6_500L

class CutSyncViewModel(
    private val repository: CutSyncDataRepository,
    private val aiRepository: AiReelService,
    private val settingsRepository: SettingsStore,
    private val currentUserId: String,
    private val clipInspector: suspend (Context, Uri, Int) -> ClipMetadata = { ctx, uri, maxFrames ->
        VideoMetadataHelper.inspectClip(ctx, uri, maxFrames = maxFrames)
    },
) : ViewModel() {

    val blueprintsState: StateFlow<UiState<List<StyleBlueprint>>> = repository
        .observeBlueprints(currentUserId)
        .map<List<StyleBlueprint>, UiState<List<StyleBlueprint>>> { UiState.Success(it) }
        .catch { error ->
            val firestoreError = generateSequence(error) { it.cause }
                .filterIsInstance<FirebaseFirestoreException>()
                .firstOrNull()
            if (firestoreError == null && error is CancellationException) throw error
            val rootError = firestoreError ?: error
            Log.w(TAG, "Error observing blueprints", rootError)
            emit(UiState.Error(rootError.message ?: "Failed to load saved blueprints."))
        }
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5000L),
            initialValue = UiState.Loading
        )

    val projectsState: StateFlow<UiState<List<RemixProject>>> = repository
        .observeProjects(currentUserId)
        .map<List<RemixProject>, UiState<List<RemixProject>>> { UiState.Success(it) }
        .catch { error ->
            val firestoreError = generateSequence(error) { it.cause }
                .filterIsInstance<FirebaseFirestoreException>()
                .firstOrNull()
            if (firestoreError == null && error is CancellationException) throw error
            val rootError = firestoreError ?: error
            Log.w(TAG, "Error observing projects", rootError)
            emit(UiState.Error(rootError.message ?: "Failed to load saved projects."))
        }
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5000L),
            initialValue = UiState.Loading
        )

    private val _referenceUrlInput = MutableStateFlow("")
    val referenceUrlInput: StateFlow<String> = _referenceUrlInput.asStateFlow()

    private val _parsedLink = MutableStateFlow(ParsedReferenceLink(ReferenceInputType.UNKNOWN_URL))
    val parsedLink: StateFlow<ParsedReferenceLink> = _parsedLink.asStateFlow()

    private val _pickedReferenceClip = MutableStateFlow<ClipMetadata?>(null)
    val pickedReferenceClip: StateFlow<ClipMetadata?> = _pickedReferenceClip.asStateFlow()

    private val _analysisState = MutableStateFlow<UiState<StyleBlueprint>>(UiState.Idle)
    val analysisState: StateFlow<UiState<StyleBlueprint>> = _analysisState.asStateFlow()

    private val _analysisProgress = MutableStateFlow(PipelineProgressState())
    val analysisProgress: StateFlow<PipelineProgressState> = _analysisProgress.asStateFlow()

    private val _activeBlueprint = MutableStateFlow<StyleBlueprint?>(null)
    val activeBlueprint: StateFlow<StyleBlueprint?> = _activeBlueprint.asStateFlow()

    private val _userClips = MutableStateFlow<List<ClipMetadata>>(emptyList())
    val userClips: StateFlow<List<ClipMetadata>> = _userClips.asStateFlow()

    private val _remixTopic = MutableStateFlow("")
    val remixTopic: StateFlow<String> = _remixTopic.asStateFlow()

    private val _remixBuildState = MutableStateFlow<UiState<RemixProject>>(UiState.Idle)
    val remixBuildState: StateFlow<UiState<RemixProject>> = _remixBuildState.asStateFlow()

    private val _remixProgress = MutableStateFlow(PipelineProgressState())
    val remixProgress: StateFlow<PipelineProgressState> = _remixProgress.asStateFlow()

    private val _activeProject = MutableStateFlow<RemixProject?>(null)
    val activeProject: StateFlow<RemixProject?> = _activeProject.asStateFlow()

    private val _exportState = MutableStateFlow<ExportState>(ExportState.Idle)
    val exportState: StateFlow<ExportState> = _exportState.asStateFlow()

    private val _statusBanner = MutableStateFlow<String?>(null)
    val statusBanner: StateFlow<String?> = _statusBanner.asStateFlow()

    private var activeTransformer: Transformer? = null
    private var activeAnalyzeJob: Job? = null
    private var activeRemixJob: Job? = null

    fun onReferenceUrlChanged(url: String) {
        _referenceUrlInput.value = url
        _parsedLink.value = aiRepository.parseReferenceUrl(url)
    }

    fun onReferenceClipSelected(context: Context, uri: Uri) {
        viewModelScope.launch {
            try {
                val meta = clipInspector(context, uri, 2)
                _pickedReferenceClip.value = meta
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                _statusBanner.value = "Could not read selected video: ${e.localizedMessage}"
            }
        }
    }

    fun clearReferenceClip() {
        _pickedReferenceClip.value = null
    }

    fun cancelActiveAnalysis() {
        activeAnalyzeJob?.cancel()
        activeAnalyzeJob = null
        _analysisState.value = UiState.Idle
    }

    fun analyzeReference(
        context: Context,
        forceBuiltInGemini: Boolean = false,
        preferFastFallback: Boolean = false,
    ) {
        val url = _referenceUrlInput.value.trim()
        val localUri = _pickedReferenceClip.value?.uri
        val parsed = aiRepository.parseReferenceUrl(url)

        if (!NetworkMonitor.isOnline(context)) {
            val msg = "You appear to be offline. Reconnect to Wi-Fi or cellular data to run AI Reel analysis."
            _analysisState.value = UiState.Error(
                message = msg,
                richError = RichErrorInfo(message = msg, kind = ErrorKind.NETWORK_OFFLINE)
            )
            return
        }

        if (localUri == null && parsed.type == ReferenceInputType.INSTAGRAM_REEL_URL) {
            val msg = "Instagram blocks direct link fetching. Tap 'Pick Reference Video' to attach a saved Reel or screen recording for frame-by-frame analysis."
            _analysisState.value = UiState.Error(
                message = msg,
                richError = RichErrorInfo(
                    message = msg,
                    kind = ErrorKind.INSTAGRAM_BLOCKED,
                    canPickLocalClip = true
                )
            )
            return
        }
        if (localUri == null && parsed.type != ReferenceInputType.YOUTUBE_URL) {
            val msg = "Paste a valid YouTube Shorts link or pick a local video clip to analyze."
            _analysisState.value = UiState.Error(
                message = msg,
                richError = RichErrorInfo(
                    message = msg,
                    kind = ErrorKind.VALIDATION,
                    canPickLocalClip = true
                )
            )
            return
        }

        activeAnalyzeJob?.cancel()
        activeAnalyzeJob = viewModelScope.launch {
            val settings = settingsRepository.getCurrentSettings()
            val openRouterConfig = if (!forceBuiltInGemini && settings.isUsingOpenRouter) {
                val activeProfile = settings.activeProfile
                val decrypted = activeProfile?.let { settingsRepository.decryptProfileKey(it) }.orEmpty()
                if (activeProfile != null && decrypted.isNotBlank()) {
                    OpenRouterInferenceConfig(
                        apiKey = decrypted,
                        primaryModelId = activeProfile.selectedModel?.id ?: "google/gemini-2.5-flash",
                        fallbackModels = activeProfile.topFiveModels
                    )
                } else null
            } else null

            val engineLabel = if (openRouterConfig != null) {
                "Kin • ${openRouterConfig.primaryModelId.substringAfter('/')}"
            } else {
                if (preferFastFallback) "Gemini Flash Lite" else "Built-in Gemini"
            }

            val initialSteps = listOf(
                PipelineStepItem(
                    id = "extract",
                    title = if (localUri != null) "Inspecting Clip & Keyframes" else "Resolving Video Stream",
                    subtitle = "Reading frame cadence, duration & resolution",
                    avgEstimatedSec = 3,
                    status = StepStatus.IN_PROGRESS,
                    progressPercent = 8
                ),
                PipelineStepItem(
                    id = "engine",
                    title = if (openRouterConfig != null) "Routing via Kin OpenRouter" else "Connecting Creator Studio Engine",
                    subtitle = "Authenticating $engineLabel",
                    avgEstimatedSec = 2,
                    status = StepStatus.PENDING
                ),
                PipelineStepItem(
                    id = "decode",
                    title = "Decoding Cuts, Hook & Pacing",
                    subtitle = "Extracting hook timing, BPM & shot motion",
                    avgEstimatedSec = if (preferFastFallback) 5 else 8,
                    status = StepStatus.PENDING
                ),
                PipelineStepItem(
                    id = "structure",
                    title = "Structuring Blueprint & Captions",
                    subtitle = "Building color grade, audio & beat cues",
                    avgEstimatedSec = 3,
                    status = StepStatus.PENDING
                ),
            )

            val initialNet = if (NetworkMonitor.isUnmeteredOrFast(context)) {
                NetworkCondition.NORMAL
            } else {
                NetworkCondition.SLOW
            }
            _analysisProgress.value = PipelineProgressState(
                activeEngineLabel = engineLabel,
                steps = initialSteps,
                networkCondition = initialNet,
            )
            _analysisState.value = UiState.Streaming("Starting analysis...", 0)

            var currentStepIdx = 0
            var stepStartedAtMs = System.currentTimeMillis()
            val overallStartedAtMs = stepStartedAtMs

            val tickerJob = launch {
                while (true) {
                    delay(150L)
                    val now = System.currentTimeMillis()
                    val stepElapsed = now - stepStartedAtMs
                    val totalElapsedSec = ((now - overallStartedAtMs) / 1000L).toInt()
                    val currentState = _analysisProgress.value
                    val activeStep = currentState.steps.getOrNull(currentStepIdx) ?: continue
                    val avgMs = (activeStep.avgEstimatedSec * 1000L).coerceAtLeast(1000L)
                    val pct = ((stepElapsed.toDouble() / avgMs.toDouble()) * 92.0).toInt().coerceIn(8, 95)
                    val remSec = if (stepElapsed >= avgMs) {
                        1
                    } else {
                        ((avgMs - stepElapsed + 900L) / 1000L).toInt().coerceAtLeast(1)
                    }
                    val slowDetected = currentState.networkCondition == NetworkCondition.SLOW ||
                        stepElapsed > SLOW_NETWORK_THRESHOLD_MS

                    val updatedSteps = currentState.steps.mapIndexed { idx, step ->
                        when {
                            idx < currentStepIdx -> step.copy(
                                status = StepStatus.COMPLETED,
                                progressPercent = 100,
                                remainingSec = 0
                            )
                            idx == currentStepIdx -> step.copy(
                                status = StepStatus.IN_PROGRESS,
                                progressPercent = maxOf(step.progressPercent, pct),
                                remainingSec = remSec
                            )
                            else -> step
                        }
                    }
                    _analysisProgress.value = currentState.copy(
                        steps = updatedSteps,
                        elapsedSec = totalElapsedSec,
                        networkCondition = if (slowDetected) NetworkCondition.SLOW else currentState.networkCondition
                    )
                }
            }

            try {
                val blueprint = aiRepository.analyzeReference(
                    context = context,
                    pastedUrl = url,
                    localVideoUri = localUri,
                    openRouterConfig = openRouterConfig,
                    preferFastFallback = preferFastFallback,
                    onStepEvent = { stepIdx, stageMessage, chars ->
                        if (stepIdx > currentStepIdx) {
                            currentStepIdx = stepIdx.coerceIn(0, 3)
                            stepStartedAtMs = System.currentTimeMillis()
                        }
                        val curr = _analysisProgress.value
                        val updatedSteps = curr.steps.mapIndexed { idx, step ->
                            when {
                                idx < currentStepIdx -> step.copy(
                                    status = StepStatus.COMPLETED,
                                    progressPercent = 100,
                                    remainingSec = 0
                                )
                                idx == currentStepIdx -> step.copy(
                                    status = StepStatus.IN_PROGRESS,
                                    subtitle = stageMessage
                                )
                                else -> step
                            }
                        }
                        _analysisProgress.value = curr.copy(
                            steps = updatedSteps,
                            streamedBytes = chars
                        )
                        _analysisState.value = UiState.Streaming(stageMessage, chars)
                    }
                )
                tickerJob.cancel()
                _analysisProgress.value = _analysisProgress.value.copy(
                    steps = _analysisProgress.value.steps.map {
                        it.copy(status = StepStatus.COMPLETED, progressPercent = 100, remainingSec = 0)
                    }
                )
                _activeBlueprint.value = blueprint
                _analysisState.value = UiState.Success(blueprint)
            } catch (e: YoutubeRequiresLocalClipOrGeminiException) {
                tickerJob.cancel()
                markCurrentStepFailed(_analysisProgress, currentStepIdx)
                _analysisState.value = UiState.Error(
                    message = e.message,
                    richError = RichErrorInfo(
                        message = e.message,
                        kind = ErrorKind.YOUTUBE_OPENROUTER_UNSUPPORTED,
                        canUseGeminiFallback = true,
                        canPickLocalClip = true,
                        canOpenKinSettings = true
                    )
                )
            } catch (e: TimeoutCancellationException) {
                tickerJob.cancel()
                markCurrentStepFailed(_analysisProgress, currentStepIdx)
                Log.e(TAG, "Analysis timed out", e)
                val msg = "AI analysis timed out on a slow connection. Try switching to a faster model or retrying."
                _analysisState.value = UiState.Error(
                    message = msg,
                    richError = RichErrorInfo(
                        message = msg,
                        kind = ErrorKind.SLOW_TIMEOUT,
                        canSwitchFastModel = true,
                        canUseGeminiFallback = openRouterConfig != null
                    )
                )
            } catch (e: CancellationException) {
                tickerJob.cancel()
                throw e
            } catch (e: OpenRouterApiException) {
                tickerJob.cancel()
                markCurrentStepFailed(_analysisProgress, currentStepIdx)
                val kind = when (e.statusCode) {
                    401, 402, 403 -> ErrorKind.AUTH_OR_CREDITS
                    408, 0 -> ErrorKind.SLOW_TIMEOUT
                    else -> ErrorKind.GENERAL
                }
                _analysisState.value = UiState.Error(
                    message = e.message,
                    richError = RichErrorInfo(
                        message = e.message,
                        kind = kind,
                        canOpenKinSettings = kind == ErrorKind.AUTH_OR_CREDITS,
                        canUseGeminiFallback = true,
                        canSwitchFastModel = kind == ErrorKind.SLOW_TIMEOUT
                    )
                )
            } catch (e: Exception) {
                tickerJob.cancel()
                markCurrentStepFailed(_analysisProgress, currentStepIdx)
                Log.e(TAG, "Analysis failed", e)
                val msg = e.localizedMessage ?: "Failed to analyze reference video."
                _analysisState.value = UiState.Error(
                    message = msg,
                    richError = RichErrorInfo(
                        message = msg,
                        kind = ErrorKind.GENERAL,
                        canSwitchFastModel = true,
                        canUseGeminiFallback = openRouterConfig != null
                    )
                )
            }
        }
    }

    fun saveActiveBlueprintToCloud() {
        val bp = _activeBlueprint.value ?: return
        viewModelScope.launch {
            repository.saveBlueprint(bp)
                .onSuccess { newId ->
                    _activeBlueprint.value = bp.copy(id = newId, userId = currentUserId)
                    _statusBanner.value = "Saved '${bp.title}' to your cloud library."
                }
                .onFailure { err ->
                    _statusBanner.value = err.localizedMessage ?: "Failed to save blueprint."
                }
        }
    }

    fun selectBlueprintForRemix(blueprint: StyleBlueprint) {
        _activeBlueprint.value = blueprint
        _analysisState.value = UiState.Success(blueprint)
        _remixBuildState.value = UiState.Idle
    }

    fun selectPresetBlueprint(blueprint: StyleBlueprint, defaultTopic: String = "") {
        _activeBlueprint.value = blueprint
        _analysisState.value = UiState.Success(blueprint)
        _remixBuildState.value = UiState.Idle
        if (_remixTopic.value.isBlank() && defaultTopic.isNotBlank()) {
            _remixTopic.value = defaultTopic.take(300)
        }
    }

    fun deleteBlueprint(blueprintId: String) {
        viewModelScope.launch {
            repository.deleteBlueprint(currentUserId, blueprintId)
                .onFailure { err ->
                    _statusBanner.value = err.localizedMessage ?: "Failed to delete blueprint."
                }
        }
    }

    fun onUserClipsPicked(context: Context, uris: List<Uri>) {
        if (uris.isEmpty()) return
        viewModelScope.launch {
            try {
                val inspected = uris.take(12).map { uri ->
                    clipInspector(context, uri, 1)
                }
                _userClips.value = (_userClips.value + inspected).distinctBy { it.uri }.take(12)
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                _statusBanner.value = "Failed to inspect clips: ${e.localizedMessage}"
            }
        }
    }

    fun removeUserClip(uri: Uri) {
        _userClips.value = _userClips.value.filterNot { it.uri == uri }
    }

    fun onRemixTopicChanged(topic: String) {
        _remixTopic.value = topic.take(300)
    }

    fun cancelActiveRemix() {
        activeRemixJob?.cancel()
        activeRemixJob = null
        _remixBuildState.value = UiState.Idle
    }

    fun buildAiRemix(
        context: Context,
        forceBuiltInGemini: Boolean = false,
        preferFastFallback: Boolean = false,
        onProjectReady: () -> Unit,
    ) {
        val blueprint = _activeBlueprint.value
        val clips = _userClips.value
        if (blueprint == null) {
            _remixBuildState.value = UiState.Error("Analyze or select a Style Blueprint first.")
            return
        }
        if (clips.isEmpty()) {
            _remixBuildState.value = UiState.Error("Pick at least one video clip from your device.")
            return
        }
        if (!NetworkMonitor.isOnline(context)) {
            val msg = "No internet connection. Reconnect to generate your AI remix timeline."
            _remixBuildState.value = UiState.Error(
                message = msg,
                richError = RichErrorInfo(message = msg, kind = ErrorKind.NETWORK_OFFLINE)
            )
            return
        }

        activeRemixJob?.cancel()
        activeRemixJob = viewModelScope.launch {
            val settings = settingsRepository.getCurrentSettings()
            val openRouterConfig = if (!forceBuiltInGemini && settings.isUsingOpenRouter) {
                val activeProfile = settings.activeProfile
                val decrypted = activeProfile?.let { settingsRepository.decryptProfileKey(it) }.orEmpty()
                if (activeProfile != null && decrypted.isNotBlank()) {
                    OpenRouterInferenceConfig(
                        apiKey = decrypted,
                        primaryModelId = activeProfile.selectedModel?.id ?: "google/gemini-2.5-flash",
                        fallbackModels = activeProfile.topFiveModels
                    )
                } else null
            } else null

            val engineLabel = if (openRouterConfig != null) {
                "Kin • ${openRouterConfig.primaryModelId.substringAfter('/')}"
            } else {
                if (preferFastFallback) "Gemini Flash Lite" else "Built-in Gemini"
            }

            val initialSteps = listOf(
                PipelineStepItem(
                    id = "inspect",
                    title = "Preparing ${clips.size} Footage Clips",
                    subtitle = "Syncing blueprint & clip bounds",
                    avgEstimatedSec = 2,
                    status = StepStatus.IN_PROGRESS,
                    progressPercent = 12
                ),
                PipelineStepItem(
                    id = "map",
                    title = "AI Beat Mapping ($engineLabel)",
                    subtitle = "Matching clips, zoom & speed ramps",
                    avgEstimatedSec = if (preferFastFallback) 4 else 6,
                    status = StepStatus.PENDING
                ),
                PipelineStepItem(
                    id = "compile",
                    title = "Assembling Editable Timeline",
                    subtitle = "Saving project & preparing Studio preview",
                    avgEstimatedSec = 3,
                    status = StepStatus.PENDING
                ),
            )

            _remixProgress.value = PipelineProgressState(
                activeEngineLabel = engineLabel,
                steps = initialSteps,
                networkCondition = if (NetworkMonitor.isUnmeteredOrFast(context)) NetworkCondition.NORMAL else NetworkCondition.SLOW
            )
            _remixBuildState.value = UiState.Streaming("Preparing AI remix...", 0)

            var currentStepIdx = 0
            var stepStartedAtMs = System.currentTimeMillis()
            val overallStartedAtMs = stepStartedAtMs

            val tickerJob = launch {
                while (true) {
                    delay(150L)
                    val now = System.currentTimeMillis()
                    val stepElapsed = now - stepStartedAtMs
                    val totalElapsedSec = ((now - overallStartedAtMs) / 1000L).toInt()
                    val curr = _remixProgress.value
                    val activeStep = curr.steps.getOrNull(currentStepIdx) ?: continue
                    val avgMs = (activeStep.avgEstimatedSec * 1000L).coerceAtLeast(1000L)
                    val pct = ((stepElapsed.toDouble() / avgMs.toDouble()) * 92.0).toInt().coerceIn(8, 95)
                    val remSec = if (stepElapsed >= avgMs) 1 else ((avgMs - stepElapsed + 900L) / 1000L).toInt().coerceAtLeast(1)
                    val slowDetected = curr.networkCondition == NetworkCondition.SLOW || stepElapsed > SLOW_NETWORK_THRESHOLD_MS

                    _remixProgress.value = curr.copy(
                        steps = curr.steps.mapIndexed { idx, step ->
                            when {
                                idx < currentStepIdx -> step.copy(status = StepStatus.COMPLETED, progressPercent = 100, remainingSec = 0)
                                idx == currentStepIdx -> step.copy(status = StepStatus.IN_PROGRESS, progressPercent = maxOf(step.progressPercent, pct), remainingSec = remSec)
                                else -> step
                            }
                        },
                        elapsedSec = totalElapsedSec,
                        networkCondition = if (slowDetected) NetworkCondition.SLOW else curr.networkCondition
                    )
                }
            }

            try {
                val ensuredBlueprint = if (blueprint.id.isBlank()) {
                    val savedId = repository.saveBlueprint(blueprint).getOrNull()
                    if (savedId != null) blueprint.copy(id = savedId, userId = currentUserId) else blueprint
                } else blueprint
                _activeBlueprint.value = ensuredBlueprint

                val generatedProject = aiRepository.generateRemixPlan(
                    blueprint = ensuredBlueprint,
                    clips = clips,
                    userTopic = _remixTopic.value,
                    openRouterConfig = openRouterConfig,
                    preferFastFallback = preferFastFallback,
                    onStepEvent = { stepIdx, stage, chars ->
                        if (stepIdx > currentStepIdx) {
                            currentStepIdx = stepIdx.coerceIn(0, 2)
                            stepStartedAtMs = System.currentTimeMillis()
                        }
                        val curr = _remixProgress.value
                        _remixProgress.value = curr.copy(
                            steps = curr.steps.mapIndexed { idx, step ->
                                when {
                                    idx < currentStepIdx -> step.copy(status = StepStatus.COMPLETED, progressPercent = 100, remainingSec = 0)
                                    idx == currentStepIdx -> step.copy(status = StepStatus.IN_PROGRESS, subtitle = stage)
                                    else -> step
                                }
                            },
                            streamedBytes = chars
                        )
                        _remixBuildState.value = UiState.Streaming(stage, chars)
                    }
                )

                val savedProjectId = repository.createProject(generatedProject).getOrNull()
                val finalProject = if (savedProjectId != null) {
                    generatedProject.copy(id = savedProjectId, userId = currentUserId)
                } else {
                    generatedProject
                }

                tickerJob.cancel()
                _remixProgress.value = _remixProgress.value.copy(
                    steps = _remixProgress.value.steps.map {
                        it.copy(status = StepStatus.COMPLETED, progressPercent = 100, remainingSec = 0)
                    }
                )
                _activeProject.value = finalProject
                _remixBuildState.value = UiState.Success(finalProject)
                _exportState.value = ExportState.Idle
                onProjectReady()
            } catch (e: TimeoutCancellationException) {
                tickerJob.cancel()
                markCurrentStepFailed(_remixProgress, currentStepIdx)
                Log.e(TAG, "Remix generation timed out", e)
                val msg = "AI remix timed out on slow connection. Switch to Fast Model or retry."
                _remixBuildState.value = UiState.Error(
                    message = msg,
                    richError = RichErrorInfo(
                        message = msg,
                        kind = ErrorKind.SLOW_TIMEOUT,
                        canSwitchFastModel = true,
                        canUseGeminiFallback = openRouterConfig != null
                    )
                )
            } catch (e: CancellationException) {
                tickerJob.cancel()
                throw e
            } catch (e: OpenRouterApiException) {
                tickerJob.cancel()
                markCurrentStepFailed(_remixProgress, currentStepIdx)
                val kind = when (e.statusCode) {
                    401, 402, 403 -> ErrorKind.AUTH_OR_CREDITS
                    408, 0 -> ErrorKind.SLOW_TIMEOUT
                    else -> ErrorKind.GENERAL
                }
                _remixBuildState.value = UiState.Error(
                    message = e.message,
                    richError = RichErrorInfo(
                        message = e.message,
                        kind = kind,
                        canOpenKinSettings = kind == ErrorKind.AUTH_OR_CREDITS,
                        canUseGeminiFallback = true,
                        canSwitchFastModel = kind == ErrorKind.SLOW_TIMEOUT
                    )
                )
            } catch (e: Exception) {
                tickerJob.cancel()
                markCurrentStepFailed(_remixProgress, currentStepIdx)
                Log.e(TAG, "Remix generation failed", e)
                val msg = e.localizedMessage ?: "Could not generate AI remix."
                _remixBuildState.value = UiState.Error(
                    message = msg,
                    richError = RichErrorInfo(
                        message = msg,
                        kind = ErrorKind.GENERAL,
                        canSwitchFastModel = true,
                        canUseGeminiFallback = openRouterConfig != null
                    )
                )
            }
        }
    }

    private fun markCurrentStepFailed(
        flow: MutableStateFlow<PipelineProgressState>,
        failedIndex: Int,
    ) {
        val curr = flow.value
        flow.value = curr.copy(
            steps = curr.steps.mapIndexed { idx, step ->
                if (idx == failedIndex) step.copy(status = StepStatus.FAILED) else step
            }
        )
    }

    fun openProjectInStudio(project: RemixProject) {
        _activeProject.value = project
        _exportState.value = ExportState.Idle
    }

    fun updateSlot(index: Int, transform: (TimelineSlot) -> TimelineSlot) {
        val project = _activeProject.value ?: return
        val updatedSlots = project.slots.mapIndexed { idx, slot ->
            if (idx == index) transform(slot).copy(slotIndex = idx) else slot.copy(slotIndex = idx)
        }
        _activeProject.value = project.copy(slots = updatedSlots)
    }

    fun moveSlot(fromIndex: Int, toIndex: Int) {
        val project = _activeProject.value ?: return
        if (fromIndex !in project.slots.indices || toIndex !in project.slots.indices || fromIndex == toIndex) {
            return
        }
        val mutable = project.slots.toMutableList()
        val moved = mutable.removeAt(fromIndex)
        mutable.add(toIndex, moved)
        val reindexed = mutable.mapIndexed { idx, slot -> slot.copy(slotIndex = idx) }
        _activeProject.value = project.copy(slots = reindexed)
    }

    fun removeSlot(index: Int) {
        val project = _activeProject.value ?: return
        if (project.slots.size <= 1) {
            _statusBanner.value = "Timeline must keep at least one clip."
            return
        }
        val reindexed = project.slots
            .filterIndexed { idx, _ -> idx != index }
            .mapIndexed { idx, slot -> slot.copy(slotIndex = idx) }
        _activeProject.value = project.copy(slots = reindexed)
    }

    fun relinkSlotClip(context: Context, index: Int, newUri: Uri) {
        viewModelScope.launch {
            try {
                val meta = clipInspector(context, newUri, 1)
                updateSlot(index) { slot ->
                    val clampedEnd = minOf(slot.trimEndMs, meta.durationMs).coerceAtLeast(400L)
                    val clampedStart = slot.trimStartMs.coerceIn(0L, (clampedEnd - 350L).coerceAtLeast(0L))
                    slot.copy(
                        sourceUriString = meta.uri.toString(),
                        sourceLabel = meta.displayName.take(40),
                        clipDurationMs = meta.durationMs,
                        trimStartMs = clampedStart,
                        trimEndMs = clampedEnd,
                    )
                }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                _statusBanner.value = "Failed to replace clip: ${e.localizedMessage}"
            }
        }
    }

    fun updateProjectColorMood(mood: ColorMood) {
        val project = _activeProject.value ?: return
        _activeProject.value = project.copy(colorMood = mood.name)
    }

    fun updateProjectCaptionPlacement(placement: CaptionPlacement) {
        val project = _activeProject.value ?: return
        _activeProject.value = project.copy(captionPlacement = placement.name)
    }

    fun updateProjectTitle(newTitle: String) {
        val project = _activeProject.value ?: return
        _activeProject.value = project.copy(title = newTitle.take(120))
    }

    fun saveActiveProjectChanges() {
        val project = _activeProject.value ?: return
        viewModelScope.launch {
            if (project.id.isBlank()) {
                repository.createProject(project)
                    .onSuccess { newId ->
                        _activeProject.value = project.copy(id = newId, userId = currentUserId)
                        _statusBanner.value = "Project saved to cloud."
                    }
                    .onFailure { _statusBanner.value = it.localizedMessage ?: "Save failed." }
            } else {
                repository.updateProjectTimeline(
                    userId = currentUserId,
                    projectId = project.id,
                    title = project.title,
                    slots = project.slots,
                    colorMood = project.colorMoodEnum,
                    captionPlacement = project.captionPlacementEnum,
                    status = ProjectStatus.READY,
                ).onSuccess {
                    _statusBanner.value = "Timeline synced to cloud."
                }.onFailure {
                    _statusBanner.value = it.localizedMessage ?: "Sync failed."
                }
            }
        }
    }

    fun deleteProject(projectId: String) {
        viewModelScope.launch {
            repository.deleteProject(currentUserId, projectId)
                .onFailure { _statusBanner.value = it.localizedMessage ?: "Delete failed." }
        }
    }

    @OptIn(UnstableApi::class)
    fun exportActiveProject(context: Context) {
        val project = _activeProject.value ?: return
        if (project.slots.any { it.sourceUriString.isBlank() }) {
            _exportState.value = ExportState.Failed("All timeline slots must be linked to a video clip before export.")
            return
        }
        cancelExport()
        _exportState.value = ExportState.Exporting(0)
        activeTransformer = Media3CompositionEngine.exportProjectToMp4(
            context = context,
            project = project,
            onProgress = { pct ->
                _exportState.value = ExportState.Exporting(pct)
            },
            onComplete = { contentUri, displayName ->
                activeTransformer = null
                _exportState.value = ExportState.Completed(contentUri, displayName)
                _activeProject.value = project.copy(
                    status = ProjectStatus.EXPORTED.name,
                    lastExportedUri = contentUri
                )
                if (project.id.isNotBlank()) {
                    viewModelScope.launch {
                        repository.markProjectExported(currentUserId, project.id, contentUri)
                    }
                }
            },
            onError = { message ->
                activeTransformer = null
                _exportState.value = ExportState.Failed(message)
            }
        )
    }

    @OptIn(UnstableApi::class)
    fun cancelExport() {
        try {
            activeTransformer?.cancel()
        } catch (_: Exception) {
        }
        activeTransformer = null
    }

    fun dismissExportState() {
        _exportState.value = ExportState.Idle
    }

    fun dismissBanner() {
        _statusBanner.value = null
    }

    override fun onCleared() {
        super.onCleared()
        activeAnalyzeJob?.cancel()
        activeRemixJob?.cancel()
        cancelExport()
    }
}
