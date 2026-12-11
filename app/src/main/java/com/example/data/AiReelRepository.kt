package com.example.data

import android.content.Context
import android.net.Uri
import android.util.Log
import com.example.media.ClipMetadata
import com.example.media.VideoMetadataHelper
import com.example.model.BlueprintShot
import com.example.model.CaptionPlacement
import com.example.model.ColorMood
import com.example.model.OpenRouterModelOption
import com.example.model.ProjectStatus
import com.example.model.RemixProject
import com.example.model.SourcePlatform
import com.example.model.StyleBlueprint
import com.example.model.TimelineSlot
import com.example.model.ZoomEffect
import com.google.firebase.Firebase
import com.google.firebase.ai.GenerativeModel
import com.google.firebase.ai.ai
import com.google.firebase.ai.type.Content
import com.google.firebase.ai.type.QuotaExceededException
import com.google.firebase.ai.type.RequestTimeoutException
import com.google.firebase.ai.type.Schema
import com.google.firebase.ai.type.ServerException
import com.google.firebase.ai.type.ThinkingLevel
import com.google.firebase.ai.type.content
import com.google.firebase.ai.type.generationConfig
import com.google.firebase.ai.type.thinkingConfig
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.TimeoutCancellationException
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.withTimeout
import kotlinx.coroutines.delay
import org.json.JSONObject

private const val TAG = "AiReelRepository"
private const val PRIMARY_TIMEOUT_MS = 25_000L
private const val FALLBACK_TIMEOUT_MS = 35_000L

private val TRANSIENT_HTTP_STATUS_REGEX = Regex("\\b(?:429|503|504)\\b")
private val NON_TRANSIENT_HTTP_STATUS_REGEX = Regex("\\b(?:400|401|403)\\b")
private val TRANSIENT_SERVER_ERROR_PHRASES = listOf(
    "unavailable",
    "overloaded",
    "high demand",
    "resource exhausted",
    "resource_exhausted",
    "quota",
    "rate limit",
    "too many requests",
    "deadline exceeded",
)

enum class ReferenceInputType {
    YOUTUBE_URL,
    INSTAGRAM_REEL_URL,
    LOCAL_CLIP,
    UNKNOWN_URL,
}

data class ParsedReferenceLink(
    val type: ReferenceInputType,
    val normalizedYoutubeUrl: String? = null,
    val originalUrl: String = "",
)

data class OpenRouterInferenceConfig(
    val apiKey: String,
    val primaryModelId: String,
    val fallbackModels: List<OpenRouterModelOption>,
)

class YoutubeRequiresLocalClipOrGeminiException(
    override val message: String = "OpenRouter models analyze uploaded video keyframes rather than direct YouTube URLs. Pick a local clip or tap 'Use Built-in Gemini' for YouTube Shorts links."
) : Exception(message)

interface AiReelService {
    fun parseReferenceUrl(rawInput: String): ParsedReferenceLink
    suspend fun analyzeReference(
        context: Context,
        pastedUrl: String,
        localVideoUri: Uri?,
        openRouterConfig: OpenRouterInferenceConfig? = null,
        preferFastFallback: Boolean = false,
        onStepEvent: (stepIndex: Int, message: String, chars: Int) -> Unit,
    ): StyleBlueprint

    suspend fun generateRemixPlan(
        blueprint: StyleBlueprint,
        clips: List<ClipMetadata>,
        userTopic: String,
        openRouterConfig: OpenRouterInferenceConfig? = null,
        preferFastFallback: Boolean = false,
        onStepEvent: (stepIndex: Int, message: String, chars: Int) -> Unit,
    ): RemixProject
}

class AiReelRepository : AiReelService {

    private val blueprintSchema = Schema.obj(
        properties = mapOf(
            "title" to Schema.string(description = "Catchy descriptive name for this editing style"),
            "totalDurationMs" to Schema.integer(description = "Total video duration in milliseconds"),
            "aspectRatio" to Schema.string(description = "Aspect ratio e.g. 9:16"),
            "pacingStyle" to Schema.string(description = "Pacing description e.g. Fast Punch-Cut, Rhythmic Montage"),
            "estimatedBpm" to Schema.integer(description = "Estimated editing cadence BPM between 60 and 200"),
            "hookStrategy" to Schema.string(description = "Detailed breakdown of how the first 1-3 seconds hook attention"),
            "colorGradingProfile" to Schema.string(description = "Color temperature, contrast, saturation, and lighting mood"),
            "audioCueSummary" to Schema.string(description = "Music beat-sync cues, SFX whooshes, or voiceover cadence"),
            "captionStyle" to Schema.string(description = "On-screen text placement, typography feel, and animation pacing"),
            "overallSummary" to Schema.string(description = "Concise director summary of the editing style"),
            "shots" to Schema.array(
                items = Schema.obj(
                    properties = mapOf(
                        "durationMs" to Schema.integer(description = "Duration of this shot in milliseconds"),
                        "shotType" to Schema.string(description = "Shot framing e.g. Hook Close-Up, POV B-Roll, Reveal"),
                        "cameraMotion" to Schema.string(description = "Camera movement e.g. Fast Zoom-In, Handheld Pan, Static"),
                        "transitionType" to Schema.string(description = "Cut or transition e.g. Whip Cut, Beat Cut, Match Cut"),
                        "speedMultiplier" to Schema.double(description = "Playback speed e.g. 1.0, 1.5, 0.75"),
                        "captionHint" to Schema.string(description = "Type of overlay text shown during this beat"),
                        "visualDescription" to Schema.string(description = "What happens visually in this shot"),
                    )
                ),
                description = "Ordered list of 3 to 10 key shot beats in the video"
            ),
        )
    )

    private val remixSchema = Schema.obj(
        properties = mapOf(
            "projectTitle" to Schema.string(description = "Concise title for the creator's remixed Reel"),
            "colorMood" to Schema.enumeration(
                values = listOf("NEUTRAL", "WARM_POP", "COOL_CINEMA", "HIGH_CONTRAST"),
                description = "Best color grade preset matching the analyzed blueprint"
            ),
            "captionPlacement" to Schema.enumeration(
                values = listOf("TOP", "CENTER", "BOTTOM"),
                description = "Vertical placement for burned-in captions"
            ),
            "slots" to Schema.array(
                items = Schema.obj(
                    properties = mapOf(
                        "clipIndex" to Schema.integer(description = "0-based index into user's supplied clips"),
                        "trimStartMs" to Schema.integer(description = "Start position inside the chosen clip in ms"),
                        "trimEndMs" to Schema.integer(description = "End position inside the chosen clip in ms"),
                        "speedMultiplier" to Schema.double(description = "Playback speed between 0.5 and 2.0"),
                        "zoomEffect" to Schema.enumeration(
                            values = listOf("NONE", "ZOOM_IN", "PUNCH_PULSE", "SLOW_PAN"),
                            description = "Motion effect matching blueprint camera movement"
                        ),
                        "transitionLabel" to Schema.string(description = "Transition cue name"),
                        "overlayCaption" to Schema.string(description = "Short punchy on-screen caption tailored to user's topic"),
                    )
                ),
                description = "Ordered timeline slots matching the blueprint's pacing"
            ),
        )
    )

    private fun blueprintConfig(level: ThinkingLevel) = generationConfig {
        responseMimeType = "application/json"
        responseSchema = blueprintSchema
        maxOutputTokens = 8192
        thinkingConfig = thinkingConfig { thinkingLevel = level }
    }

    private fun remixConfig(level: ThinkingLevel) = generationConfig {
        responseMimeType = "application/json"
        responseSchema = remixSchema
        maxOutputTokens = 8192
        thinkingConfig = thinkingConfig { thinkingLevel = level }
    }

    private val primaryBlueprintModel by lazy {
        Firebase.ai.generativeModel(
            modelName = "gemini-4-hydrogen",
            generationConfig = blueprintConfig(ThinkingLevel.LOW),
            systemInstruction = content {
                text(
                    "You are an expert short-form video editor and creative director specializing in Instagram Reels and YouTube Shorts. " +
                        "Deconstruct videos into precise, actionable editing DNA: exact cut timings, hook mechanics, camera motion, speed ramps, color grading, audio beat cues, and kinetic captions."
                )
            }
        )
    }

    private val fallbackBlueprintModel by lazy {
        Firebase.ai.generativeModel(
            modelName = "gemini-3.5-flash-lite",
            generationConfig = blueprintConfig(ThinkingLevel.MINIMAL),
            systemInstruction = content {
                text(
                    "You are an expert short-form video editor and creative director specializing in Instagram Reels and YouTube Shorts. " +
                        "Deconstruct videos into precise, actionable editing DNA."
                )
            }
        )
    }

    private val primaryRemixModel by lazy {
        Firebase.ai.generativeModel(
            modelName = "gemini-4-hydrogen",
            generationConfig = remixConfig(ThinkingLevel.LOW),
            systemInstruction = content {
                text(
                    "You are an automated Reel editor. Map the creator's raw video clips onto the target StyleBlueprint shots with exact trim bounds inside each clip's actual duration, matching speed, zoom motion, color mood, and punchy niche-adapted captions."
                )
            }
        )
    }

    private val fallbackRemixModel by lazy {
        Firebase.ai.generativeModel(
            modelName = "gemini-3.5-flash-lite",
            generationConfig = remixConfig(ThinkingLevel.MINIMAL),
            systemInstruction = content {
                text(
                    "You are an automated Reel editor. Map the creator's raw video clips onto the target StyleBlueprint shots with exact trim bounds inside each clip's duration."
                )
            }
        )
    }

    override fun parseReferenceUrl(rawInput: String): ParsedReferenceLink {
        val trimmed = rawInput.trim()
        if (trimmed.isBlank()) return ParsedReferenceLink(ReferenceInputType.UNKNOWN_URL)

        val lower = trimmed.lowercase()
        if ("instagram.com" in lower || "instagr.am" in lower) {
            return ParsedReferenceLink(
                type = ReferenceInputType.INSTAGRAM_REEL_URL,
                originalUrl = trimmed
            )
        }

        val shortsMatch = Regex("""(?:youtube\.com|m\.youtube\.com)/shorts/([a-zA-Z0-9_-]{6,})""").find(trimmed)
        if (shortsMatch != null) {
            val videoId = shortsMatch.groupValues[1]
            return ParsedReferenceLink(
                type = ReferenceInputType.YOUTUBE_URL,
                normalizedYoutubeUrl = "https://www.youtube.com/watch?v=$videoId",
                originalUrl = trimmed
            )
        }

        val shortLinkMatch = Regex("""youtu\.be/([a-zA-Z0-9_-]{6,})""").find(trimmed)
        if (shortLinkMatch != null) {
            val videoId = shortLinkMatch.groupValues[1]
            return ParsedReferenceLink(
                type = ReferenceInputType.YOUTUBE_URL,
                normalizedYoutubeUrl = "https://www.youtube.com/watch?v=$videoId",
                originalUrl = trimmed
            )
        }

        val watchMatch = Regex("""(?:youtube\.com|m\.youtube\.com)/watch\?(?:.*&)?v=([a-zA-Z0-9_-]{6,})""").find(trimmed)
        if (watchMatch != null) {
            val videoId = watchMatch.groupValues[1]
            return ParsedReferenceLink(
                type = ReferenceInputType.YOUTUBE_URL,
                normalizedYoutubeUrl = "https://www.youtube.com/watch?v=$videoId",
                originalUrl = trimmed
            )
        }

        return ParsedReferenceLink(ReferenceInputType.UNKNOWN_URL, originalUrl = trimmed)
    }

    override suspend fun analyzeReference(
        context: Context,
        pastedUrl: String,
        localVideoUri: Uri?,
        openRouterConfig: OpenRouterInferenceConfig?,
        preferFastFallback: Boolean,
        onStepEvent: (stepIndex: Int, message: String, chars: Int) -> Unit,
    ): StyleBlueprint {
        val parsed = parseReferenceUrl(pastedUrl)
        val platform: SourcePlatform

        if (localVideoUri != null) {
            platform = if (parsed.type == ReferenceInputType.INSTAGRAM_REEL_URL) {
                SourcePlatform.INSTAGRAM_REEL
            } else {
                SourcePlatform.UPLOADED_CLIP
            }

            onStepEvent(0, "Inspecting video frames & metadata...", 0)
            val clipMeta = VideoMetadataHelper.inspectClip(context, localVideoUri, maxFrames = 8)

            if (openRouterConfig != null) {
                onStepEvent(1, "Routing via Kin OpenRouter (${openRouterConfig.primaryModelId.substringAfter('/')})...", 0)
                val systemPrompt = "You are an expert Instagram Reels and YouTube Shorts video editor. " +
                    "Return ONLY valid JSON with keys: title, totalDurationMs, aspectRatio, pacingStyle, estimatedBpm (int 60..200), " +
                    "hookStrategy, colorGradingProfile, audioCueSummary, captionStyle, overallSummary, and shots (array of objects with " +
                    "durationMs, shotType, cameraMotion, transitionType, speedMultiplier, captionHint, visualDescription)."
                val userPrompt = buildString {
                    append("Analyze these sequential frames from a short-form reference clip (${clipMeta.durationMs}ms, ${clipMeta.width}x${clipMeta.height}). ")
                    if (parsed.originalUrl.isNotBlank()) {
                        append("Reference link: ${parsed.originalUrl}. ")
                    }
                    append(
                        "Break down its exact editing techniques into 4 to 8 sequential shot beats whose durations add up to roughly ${clipMeta.durationMs}ms. " +
                            "Output pure JSON matching the required keys."
                    )
                }

                onStepEvent(2, "Decoding cuts, hook & pacing DNA...", 0)
                val jsonText = runOpenRouterWithFallback(
                    config = openRouterConfig,
                    preferFastFallback = preferFastFallback,
                    systemPrompt = systemPrompt,
                    userPrompt = userPrompt,
                    frames = clipMeta.sampleFrames
                )
                onStepEvent(3, "Structuring transitions, color & caption cues...", jsonText.length)
                require(jsonText.isNotBlank()) { "OpenRouter model returned an empty analysis." }
                return parseBlueprintJson(jsonText, platform, parsed.originalUrl.ifBlank { null })
            }

            // Built-in Firebase AI Logic Gemini route
            onStepEvent(1, "Connecting to built-in Gemini studio...", 0)
            val inlineVideo = VideoMetadataHelper.readInlineVideoIfSmall(context, localVideoUri)
            val promptContent = content {
                if (inlineVideo != null) {
                    inlineData(inlineVideo.first, inlineVideo.second)
                } else {
                    clipMeta.sampleFrames.forEach { bitmap ->
                        image(bitmap)
                    }
                }
                text(
                    buildString {
                        append("Analyze this short-form reference video (${clipMeta.durationMs}ms, ${clipMeta.width}x${clipMeta.height}). ")
                        if (parsed.originalUrl.isNotBlank()) {
                            append("Reference link: ${parsed.originalUrl}. ")
                        }
                        append(
                            "Break down its exact editing techniques into 4 to 8 sequential shot beats whose durations add up to roughly ${clipMeta.durationMs}ms. " +
                                "Describe hook strategy, pacing, camera motion, transitions, color grading, audio beat cues, and caption style."
                        )
                    }
                )
            }

            onStepEvent(2, "Decoding cuts, hook & pacing DNA...", 0)
            val jsonText = runGeminiWithFallback(
                primary = primaryBlueprintModel,
                fallback = fallbackBlueprintModel,
                preferFastFallback = preferFastFallback
            ) { model ->
                val buffer = StringBuilder()
                model.generateContentStream(promptContent).collect { chunk ->
                    val delta = chunk.text
                    if (!delta.isNullOrEmpty()) {
                        buffer.append(delta)
                        onStepEvent(2, "Decoding editing DNA...", buffer.length)
                    }
                }
                buffer.toString()
            }

            onStepEvent(3, "Structuring transitions, color & caption cues...", jsonText.length)
            require(jsonText.isNotBlank()) { "AI returned an empty analysis." }
            return parseBlueprintJson(jsonText, platform, parsed.originalUrl.ifBlank { null })
        } else {
            require(parsed.type == ReferenceInputType.YOUTUBE_URL && !parsed.normalizedYoutubeUrl.isNullOrBlank()) {
                "Please paste a valid YouTube Shorts link or pick a reference video clip."
            }
            if (openRouterConfig != null) {
                throw YoutubeRequiresLocalClipOrGeminiException()
            }

            platform = SourcePlatform.YOUTUBE_SHORTS
            onStepEvent(0, "Inspecting YouTube Short metadata...", 0)
            onStepEvent(1, "Streaming YouTube Short to Gemini...", 0)
            val promptContent = content {
                fileData(uri = parsed.normalizedYoutubeUrl, mimeType = "video/mp4")
                text(
                    "Analyze this YouTube Short thoroughly and extract its complete editing DNA into 4 to 8 sequential shot beats. " +
                        "Capture exact pacing, hook technique in the first 1-3 seconds, transitions, speed changes, camera motion, color mood, audio cues, and on-screen caption style."
                )
            }

            onStepEvent(2, "Decoding cuts, hook & pacing DNA...", 0)
            val jsonText = runGeminiWithFallback(
                primary = primaryBlueprintModel,
                fallback = fallbackBlueprintModel,
                preferFastFallback = preferFastFallback
            ) { model ->
                val buffer = StringBuilder()
                model.generateContentStream(promptContent).collect { chunk ->
                    val delta = chunk.text
                    if (!delta.isNullOrEmpty()) {
                        buffer.append(delta)
                        onStepEvent(2, "Decoding editing DNA...", buffer.length)
                    }
                }
                buffer.toString()
            }

            onStepEvent(3, "Structuring transitions, color & caption cues...", jsonText.length)
            require(jsonText.isNotBlank()) { "AI returned an empty analysis." }
            return parseBlueprintJson(jsonText, platform, parsed.originalUrl.ifBlank { null })
        }
    }

    override suspend fun generateRemixPlan(
        blueprint: StyleBlueprint,
        clips: List<ClipMetadata>,
        userTopic: String,
        openRouterConfig: OpenRouterInferenceConfig?,
        preferFastFallback: Boolean,
        onStepEvent: (stepIndex: Int, message: String, chars: Int) -> Unit,
    ): RemixProject {
        require(clips.isNotEmpty()) { "Select at least one video clip to recreate this Reel." }

        onStepEvent(0, "Analyzing ${clips.size} selected clips...", 0)

        val shotsSummary = blueprint.shots.joinToString("\n") { shot ->
            "Shot ${shot.index}: duration=${shot.durationMs}ms, type=${shot.shotType}, motion=${shot.cameraMotion}, transition=${shot.transitionType}, speed=${shot.speedMultiplier}x, captionHint=${shot.captionHint}"
        }
        val clipsSummary = clips.take(6).mapIndexed { idx, clip ->
            "User Clip #$idx: '${clip.displayName}', duration=${clip.durationMs}ms, resolution=${clip.width}x${clip.height}."
        }.joinToString("\n")

        val sharedInstructions = """
            Target Blueprint: "${blueprint.title}"
            Pacing Style: ${blueprint.pacingStyle} (${blueprint.estimatedBpm} BPM)
            Hook Strategy: ${blueprint.hookStrategy}
            Color Profile: ${blueprint.colorGradingProfile}
            Caption Style: ${blueprint.captionStyle}
            Creator's Topic / Account Niche: ${userTopic.ifBlank { "General creator highlight" }}

            Supplied Clips:
            $clipsSummary

            Blueprint Shots:
            $shotsSummary

            Create an editable timeline matching these exact blueprint techniques using ONLY clipIndex 0..${clips.lastIndex}.
            IMPORTANT: For every slot, trimStartMs MUST be >= 0 and trimEndMs MUST be <= the chosen clip's durationMs, with (trimEndMs - trimStartMs) >= 600ms.
            Write punchy, short on-screen overlayCaption lines (max 6 words per slot) tailored to the creator's topic.
        """.trimIndent()

        val jsonText = if (openRouterConfig != null) {
            onStepEvent(1, "Mapping clips via Kin OpenRouter (${openRouterConfig.primaryModelId.substringAfter('/')})...", 0)
            val systemPrompt = "You are an automated Reel editor. Return ONLY valid JSON with keys: projectTitle, " +
                "colorMood (one of NEUTRAL, WARM_POP, COOL_CINEMA, HIGH_CONTRAST), captionPlacement (one of TOP, CENTER, BOTTOM), " +
                "and slots (array of objects with clipIndex, trimStartMs, trimEndMs, speedMultiplier, zoomEffect [NONE|ZOOM_IN|PUNCH_PULSE|SLOW_PAN], transitionLabel, overlayCaption)."
            val frames = clips.take(6).mapNotNull { it.sampleFrames.firstOrNull() }
            runOpenRouterWithFallback(
                config = openRouterConfig,
                preferFastFallback = preferFastFallback,
                systemPrompt = systemPrompt,
                userPrompt = sharedInstructions,
                frames = frames
            )
        } else {
            onStepEvent(1, "Mapping clips to ${blueprint.title} via Gemini...", 0)
            val promptContent = content {
                clips.take(6).forEachIndexed { idx, clip ->
                    clip.sampleFrames.firstOrNull()?.let { frame ->
                        image(frame)
                    }
                    text("User Clip #$idx: '${clip.displayName}', duration=${clip.durationMs}ms, resolution=${clip.width}x${clip.height}.")
                }
                text(sharedInstructions)
            }

            runGeminiWithFallback(
                primary = primaryRemixModel,
                fallback = fallbackRemixModel,
                preferFastFallback = preferFastFallback
            ) { model ->
                val buffer = StringBuilder()
                model.generateContentStream(promptContent).collect { chunk ->
                    val delta = chunk.text
                    if (!delta.isNullOrEmpty()) {
                        buffer.append(delta)
                        onStepEvent(1, "Assembling AI timeline...", buffer.length)
                    }
                }
                buffer.toString()
            }
        }

        onStepEvent(2, "Compiling trims, zoom cues & captions...", jsonText.length)
        require(jsonText.isNotBlank()) { "AI returned an empty remix plan." }
        return parseRemixJson(jsonText, blueprint, clips, userTopic)
    }

    private suspend fun runOpenRouterWithFallback(
        config: OpenRouterInferenceConfig,
        preferFastFallback: Boolean,
        systemPrompt: String,
        userPrompt: String,
        frames: List<android.graphics.Bitmap>,
    ): String {
        val orderedCandidates = buildList {
            if (preferFastFallback) {
                val fastOne = config.fallbackModels.firstOrNull {
                    "flash" in it.id.lowercase() || "mini" in it.id.lowercase()
                }
                if (fastOne != null) add(fastOne.id)
            }
            add(config.primaryModelId)
            config.fallbackModels.forEach { if (it.id !in this) add(it.id) }
        }.distinct().take(4)

        var lastError: Exception? = null
        for ((modelIdx, modelId) in orderedCandidates.withIndex()) {
            val maxRetriesPerModel = 2
            for (attempt in 0..maxRetriesPerModel) {
                try {
                    return withTimeout(if (modelIdx == 0 && attempt == 0) 30_000L else 38_000L) {
                        OpenRouterClient.generateVisionJson(
                            apiKey = config.apiKey,
                            modelId = modelId,
                            systemPrompt = systemPrompt,
                            userPrompt = userPrompt,
                            frames = frames
                        )
                    }
                } catch (e: TimeoutCancellationException) {
                    currentCoroutineContext().ensureActive()
                    lastError = OpenRouterApiException(408, "Model $modelId timed out on attempt ${attempt + 1}.", isTransient = true)
                    Log.w(TAG, "OpenRouter model $modelId timed out (attempt ${attempt + 1})")
                } catch (e: CancellationException) {
                    throw e
                } catch (e: OpenRouterApiException) {
                    lastError = e
                    if (e.statusCode in setOf(401, 402, 403) || !e.isTransient) {
                        throw e
                    }
                    Log.w(TAG, "OpenRouter model $modelId hit transient status ${e.statusCode} on attempt ${attempt + 1}; retrying or falling back")
                } catch (e: Exception) {
                    lastError = e
                    if (attempt == maxRetriesPerModel) {
                        break
                    }
                }
                if (attempt < maxRetriesPerModel) {
                    delay(700L * (attempt + 1))
                }
            }
        }
        throw (lastError ?: OpenRouterApiException(503, "All OpenRouter retry and model fallback attempts failed. Please wait for cooldown and try again."))
    }

    internal fun parseBlueprintJson(
        jsonString: String,
        platform: SourcePlatform,
        sourceUrl: String?,
    ): StyleBlueprint {
        val json = extractJsonObject(jsonString)
        val shotsJson = json.optJSONArray("shots")
        val shots = mutableListOf<BlueprintShot>()
        if (shotsJson != null) {
            for (i in 0 until minOf(shotsJson.length(), 30)) {
                val obj = shotsJson.optJSONObject(i) ?: continue
                shots.add(
                    BlueprintShot(
                        index = i,
                        durationMs = obj.optLong("durationMs", 1500L).coerceIn(400L, 30_000L),
                        shotType = obj.optString("shotType", "Cut ${i + 1}"),
                        cameraMotion = obj.optString("cameraMotion", "Static"),
                        transitionType = obj.optString("transitionType", "Hard Cut"),
                        speedMultiplier = obj.optDouble("speedMultiplier", 1.0).coerceIn(0.5, 2.0),
                        captionHint = obj.optString("captionHint", ""),
                        visualDescription = obj.optString("visualDescription", ""),
                    )
                )
            }
        }
        val safeShots = shots.ifEmpty {
            listOf(
                BlueprintShot(0, 2000L, "Hook", "Fast Zoom-In", "Beat Cut", 1.0, "Hook text", "Opening attention grabber"),
                BlueprintShot(1, 3000L, "Body", "Slow Drift", "Whip Cut", 1.25, "Key takeaway", "Main subject sequence"),
                BlueprintShot(2, 2500L, "Payoff", "Static", "Hard Cut", 1.0, "Final reveal", "Closing call to action"),
            )
        }
        val computedTotal = safeShots.sumOf { it.durationMs }
        return StyleBlueprint(
            title = json.optString("title", "Decoded Reel Style").take(120),
            sourcePlatform = platform.name,
            sourceUrl = sourceUrl,
            totalDurationMs = json.optLong("totalDurationMs", computedTotal).coerceIn(1000L, 300_000L),
            aspectRatio = json.optString("aspectRatio", "9:16").take(20),
            pacingStyle = json.optString("pacingStyle", "Dynamic Punch-Cut").take(80),
            estimatedBpm = json.optLong("estimatedBpm", 120L).coerceIn(40L, 240L),
            hookStrategy = json.optString("hookStrategy", "Immediate motion hook in first 1.5s").take(400),
            colorGradingProfile = json.optString("colorGradingProfile", "Crisp high-contrast studio look").take(240),
            audioCueSummary = json.optString("audioCueSummary", "Cuts aligned to main downbeats").take(300),
            captionStyle = json.optString("captionStyle", "Bold kinetic captions").take(240),
            overallSummary = json.optString("overallSummary", "Fast-paced vertical short-form edit").take(800),
            shots = safeShots,
        )
    }

    internal fun parseRemixJson(
        jsonString: String,
        blueprint: StyleBlueprint,
        clips: List<ClipMetadata>,
        userTopic: String,
    ): RemixProject {
        val json = extractJsonObject(jsonString)
        val slotsJson = json.optJSONArray("slots")
        val slots = mutableListOf<TimelineSlot>()

        if (slotsJson != null) {
            for (i in 0 until minOf(slotsJson.length(), 30)) {
                val obj = slotsJson.optJSONObject(i) ?: continue
                val clipIdx = obj.optInt("clipIndex", i % clips.size).coerceIn(0, clips.lastIndex)
                val clip = clips[clipIdx]
                val maxClipDur = clip.durationMs.coerceAtLeast(600L)
                var startMs = obj.optLong("trimStartMs", 0L).coerceIn(0L, (maxClipDur - 500L).coerceAtLeast(0L))
                var endMs = obj.optLong("trimEndMs", minOf(startMs + 1800L, maxClipDur))
                    .coerceIn(startMs + 400L, maxClipDur)
                if (endMs <= startMs) {
                    startMs = 0L
                    endMs = maxClipDur
                }
                val blueprintShot = blueprint.shots.getOrNull(i)
                slots.add(
                    TimelineSlot(
                        slotIndex = i,
                        blueprintShotLabel = blueprintShot?.shotType ?: "Cut ${i + 1}",
                        sourceUriString = clip.uri.toString(),
                        sourceLabel = clip.displayName.take(40),
                        clipDurationMs = maxClipDur,
                        trimStartMs = startMs,
                        trimEndMs = endMs,
                        speedMultiplier = obj.optDouble("speedMultiplier", 1.0).coerceIn(0.5, 2.0),
                        zoomEffect = ZoomEffect.fromRaw(obj.optString("zoomEffect")).name,
                        transitionLabel = obj.optString("transitionLabel", blueprintShot?.transitionType ?: "Hard Cut").take(60),
                        overlayCaption = obj.optString("overlayCaption", blueprintShot?.captionHint ?: "").take(140),
                    )
                )
            }
        }

        val safeSlots = slots.ifEmpty {
            clips.mapIndexed { idx, clip ->
                val endMs = minOf(clip.durationMs, 2500L).coerceAtLeast(600L)
                TimelineSlot(
                    slotIndex = idx,
                    blueprintShotLabel = blueprint.shots.getOrNull(idx)?.shotType ?: "Shot ${idx + 1}",
                    sourceUriString = clip.uri.toString(),
                    sourceLabel = clip.displayName.take(40),
                    clipDurationMs = clip.durationMs,
                    trimStartMs = 0L,
                    trimEndMs = endMs,
                    speedMultiplier = 1.0,
                    zoomEffect = ZoomEffect.ZOOM_IN.name,
                    transitionLabel = "Beat Cut",
                    overlayCaption = userTopic.take(36),
                )
            }
        }

        return RemixProject(
            blueprintId = blueprint.id.ifBlank { "temp_bp" },
            blueprintTitle = blueprint.title,
            title = json.optString("projectTitle", "${blueprint.title} Remix").take(120),
            userTopic = userTopic.take(300),
            status = ProjectStatus.READY.name,
            colorMood = ColorMood.fromRaw(json.optString("colorMood")).name,
            captionPlacement = CaptionPlacement.fromRaw(json.optString("captionPlacement")).name,
            slots = safeSlots,
        )
    }

    private fun extractJsonObject(raw: String): JSONObject {
        val trimmed = raw.trim()
        val start = trimmed.indexOf('{')
        val end = trimmed.lastIndexOf('}')
        val slice = if (start >= 0 && end > start) trimmed.substring(start, end + 1) else trimmed
        return JSONObject(slice)
    }

    private fun isTransientAiFailure(e: Exception): Boolean {
        if (e is RequestTimeoutException || e is QuotaExceededException) {
            return true
        }
        if (e is ServerException) {
            val message = e.message.orEmpty().lowercase()
            if ("app check" in message || NON_TRANSIENT_HTTP_STATUS_REGEX.containsMatchIn(message)) {
                return false
            }
            return TRANSIENT_HTTP_STATUS_REGEX.containsMatchIn(message) ||
                TRANSIENT_SERVER_ERROR_PHRASES.any { phrase -> phrase in message }
        }
        return false
    }

    private suspend fun <T> runGeminiWithFallback(
        primary: GenerativeModel,
        fallback: GenerativeModel,
        preferFastFallback: Boolean,
        block: suspend (GenerativeModel) -> T,
    ): T {
        if (preferFastFallback) {
            return withTimeout(FALLBACK_TIMEOUT_MS) { block(fallback) }
        }
        try {
            return withTimeout(PRIMARY_TIMEOUT_MS) { block(primary) }
        } catch (e: TimeoutCancellationException) {
            currentCoroutineContext().ensureActive()
            Log.w(TAG, "Primary model timed out after ${PRIMARY_TIMEOUT_MS}ms; falling back", e)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            if (!isTransientAiFailure(e)) {
                throw e
            }
            Log.w(TAG, "Primary model hit transient error; falling back", e)
        }
        return withTimeout(FALLBACK_TIMEOUT_MS) { block(fallback) }
    }
}
