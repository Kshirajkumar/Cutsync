package com.example.data

import android.graphics.Bitmap
import android.util.Base64
import com.example.model.OpenRouterModelOption
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import org.json.JSONArray
import org.json.JSONObject
import java.io.ByteArrayOutputStream
import java.io.IOException
import java.net.SocketTimeoutException
import java.util.concurrent.TimeUnit

class OpenRouterApiException(
    val statusCode: Int,
    override val message: String,
    val isTransient: Boolean = false,
) : Exception(message)

object OpenRouterClient {

    private const val BASE_URL = "https://openrouter.ai/api/v1"
    private const val REFERER = "https://cutsync.studio"
    private const val APP_TITLE = "CutSync Studio"

    private val client: OkHttpClient by lazy {
        OkHttpClient.Builder()
            .connectTimeout(15, TimeUnit.SECONDS)
            .readTimeout(45, TimeUnit.SECONDS)
            .writeTimeout(30, TimeUnit.SECONDS)
            .build()
    }

    private val CURATED_TOP_VISION_TEXT_MODELS = listOf(
        OpenRouterModelOption(
            id = "google/gemini-2.5-flash",
            displayName = "Gemini 2.5 Flash",
            provider = "Google",
            contextLength = 1_000_000,
            suitabilityNote = "Fast multimodal frames + JSON"
        ),
        OpenRouterModelOption(
            id = "openai/gpt-4o",
            displayName = "GPT-4o",
            provider = "OpenAI",
            contextLength = 128_000,
            suitabilityNote = "High-precision visual pacing"
        ),
        OpenRouterModelOption(
            id = "anthropic/claude-3.7-sonnet",
            displayName = "Claude 3.7 Sonnet",
            provider = "Anthropic",
            contextLength = 200_000,
            suitabilityNote = "Nuanced hook & caption direction"
        ),
        OpenRouterModelOption(
            id = "qwen/qwen2.5-vl-72b-instruct",
            displayName = "Qwen 2.5 VL 72B",
            provider = "Qwen",
            contextLength = 131_072,
            suitabilityNote = "Open-weight dense visual DNA"
        ),
        OpenRouterModelOption(
            id = "openai/gpt-4o-mini",
            displayName = "GPT-4o Mini",
            provider = "OpenAI",
            contextLength = 128_000,
            suitabilityNote = "Low-latency vision + text"
        ),
    )

    private val PRIORITY_RANKING_IDS = listOf(
        "google/gemini-2.5-pro",
        "google/gemini-2.5-flash",
        "anthropic/claude-sonnet-4",
        "anthropic/claude-3.7-sonnet",
        "openai/gpt-4o",
        "openai/gpt-4.1",
        "anthropic/claude-3.5-sonnet",
        "qwen/qwen2.5-vl-72b-instruct",
        "openai/gpt-4o-mini",
        "google/gemini-2.0-flash-001",
    )

    suspend fun validateAndFetchTopFiveVisionModels(
        rawApiKey: String,
    ): Result<List<OpenRouterModelOption>> = withContext(Dispatchers.IO) {
        val apiKey = rawApiKey.trim()
        if (apiKey.length < 16 || apiKey.contains(" ")) {
            return@withContext Result.failure(
                OpenRouterApiException(400, "Enter a valid OpenRouter API key (e.g. sk-or-v1-...).")
            )
        }

        try {
            // 1. Validate key authentication
            val authReq = Request.Builder()
                .url("$BASE_URL/auth/key")
                .addHeader("Authorization", "Bearer $apiKey")
                .addHeader("HTTP-Referer", REFERER)
                .addHeader("X-Title", APP_TITLE)
                .get()
                .build()

            client.newCall(authReq).execute().use { resp ->
                if (resp.code == 401 || resp.code == 403) {
                    return@withContext Result.failure(
                        OpenRouterApiException(
                            resp.code,
                            "OpenRouter rejected this API key (${resp.code}). Please verify the key and try again."
                        )
                    )
                }
                if (!resp.isSuccessful && resp.code >= 500) {
                    return@withContext Result.failure(
                        OpenRouterApiException(
                            resp.code,
                            "OpenRouter auth service is temporarily busy (${resp.code}).",
                            isTransient = true
                        )
                    )
                }
            }

            // 2. Fetch catalog and filter strictly to Vision-Input + Text-Output models (Top 5)
            val modelsReq = Request.Builder()
                .url("$BASE_URL/models")
                .addHeader("Authorization", "Bearer $apiKey")
                .addHeader("HTTP-Referer", REFERER)
                .addHeader("X-Title", APP_TITLE)
                .get()
                .build()

            client.newCall(modelsReq).execute().use { resp ->
                if (!resp.isSuccessful) {
                    if (resp.code == 401 || resp.code == 403) {
                        return@withContext Result.failure(
                            OpenRouterApiException(resp.code, "Invalid OpenRouter API key.")
                        )
                    }
                    // Fall back to curated top 5 if models list is temporarily unreachable after auth passed
                    return@withContext Result.success(CURATED_TOP_VISION_TEXT_MODELS.take(5))
                }

                val body = resp.body?.string().orEmpty()
                val parsedTopFive = extractTopFiveVisionTextModels(body)
                Result.success(parsedTopFive.ifEmpty { CURATED_TOP_VISION_TEXT_MODELS }.take(5))
            }
        } catch (e: SocketTimeoutException) {
            Result.failure(
                OpenRouterApiException(408, "OpenRouter validation timed out. Check your network speed.", isTransient = true)
            )
        } catch (e: IOException) {
            Result.failure(
                OpenRouterApiException(0, "Network error reaching OpenRouter: ${e.localizedMessage ?: "offline"}", isTransient = true)
            )
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    internal fun extractTopFiveVisionTextModels(modelsJsonBody: String): List<OpenRouterModelOption> {
        if (modelsJsonBody.isBlank()) return CURATED_TOP_VISION_TEXT_MODELS.take(5)
        val root = JSONObject(modelsJsonBody)
        val data = root.optJSONArray("data") ?: return CURATED_TOP_VISION_TEXT_MODELS.take(5)

        val candidates = mutableListOf<Pair<Int, OpenRouterModelOption>>()
        for (i in 0 until data.length()) {
            val item = data.optJSONObject(i) ?: continue
            val id = item.optString("id").trim()
            if (id.isBlank() || id.endsWith(":free")) continue

            val arch = item.optJSONObject("architecture")
            val inputModalities = arch?.optJSONArray("input_modalities")
            val outputModalities = arch?.optJSONArray("output_modalities")
            val modalityString = arch?.optString("modality").orEmpty().lowercase()

            val supportsImageIn = jsonArrayContains(inputModalities, "image") ||
                ("image" in modalityString && "->" in modalityString)
            val supportsTextOut = jsonArrayContains(outputModalities, "text") ||
                modalityString.endsWith("->text")

            if (!supportsImageIn || !supportsTextOut) continue

            val rawName = item.optString("name").ifBlank { id.substringAfter('/') }
            val cleanName = rawName.substringAfter(": ").trim()
            val provider = id.substringBefore('/').replaceFirstChar { it.uppercase() }
            val contextLen = item.optInt("context_length", 128_000)

            val priorityIdx = PRIORITY_RANKING_IDS.indexOf(id)
            val score = if (priorityIdx >= 0) {
                10_000 - priorityIdx * 100
            } else {
                var s = 0
                val lowerId = id.lowercase()
                if ("gpt-4o" in lowerId || "gpt-4.1" in lowerId) s += 800
                if ("gemini-2.5" in lowerId || "gemini-2.0" in lowerId) s += 780
                if ("claude-3.7" in lowerId || "claude-sonnet-4" in lowerId || "claude-3.5" in lowerId) s += 760
                if ("qwen2.5-vl" in lowerId || "qwen-vl" in lowerId) s += 680
                if ("llama-4" in lowerId) s += 650
                s += (contextLen / 10_000).coerceAtMost(100)
                s
            }

            val note = when {
                "flash" in id.lowercase() || "mini" in id.lowercase() -> "Fast vision + JSON"
                "claude" in id.lowercase() -> "Deep hook & copy reasoning"
                "gemini" in id.lowercase() -> "Long-context multimodal"
                "qwen" in id.lowercase() -> "Dense open-weight vision"
                else -> "Flagship vision + text"
            }

            candidates.add(
                score to OpenRouterModelOption(
                    id = id,
                    displayName = cleanName,
                    provider = provider,
                    contextLength = contextLen,
                    supportsVision = true,
                    supportsText = true,
                    suitabilityNote = note
                )
            )
        }

        val sorted = candidates
            .sortedByDescending { it.first }
            .map { it.second }
            .distinctBy { it.id }
            .take(5)

        return if (sorted.size >= 5) {
            sorted
        } else {
            (sorted + CURATED_TOP_VISION_TEXT_MODELS).distinctBy { it.id }.take(5)
        }
    }

    suspend fun generateVisionJson(
        apiKey: String,
        modelId: String,
        systemPrompt: String,
        userPrompt: String,
        frames: List<Bitmap>,
    ): String = withContext(Dispatchers.IO) {
        val cleanKey = apiKey.trim()
        require(cleanKey.isNotBlank()) { "OpenRouter API key is missing." }

        val contentParts = JSONArray().apply {
            put(
                JSONObject().apply {
                    put("type", "text")
                    put("text", userPrompt)
                }
            )
            frames.take(8).forEach { bitmap ->
                val dataUri = bitmapToJpegDataUri(bitmap)
                put(
                    JSONObject().apply {
                        put("type", "image_url")
                        put("image_url", JSONObject().apply {
                            put("url", dataUri)
                        })
                    }
                )
            }
        }

        val messages = JSONArray().apply {
            put(
                JSONObject().apply {
                    put("role", "system")
                    put("content", systemPrompt)
                }
            )
            put(
                JSONObject().apply {
                    put("role", "user")
                    put("content", contentParts)
                }
            )
        }

        val payloadWithJsonFormat = JSONObject().apply {
            put("model", modelId)
            put("messages", messages)
            put("temperature", 0.3)
            put("max_tokens", 4096)
            put("response_format", JSONObject().apply { put("type", "json_object") })
        }

        try {
            return@withContext executeChatRequest(cleanKey, payloadWithJsonFormat)
        } catch (e: OpenRouterApiException) {
            // Some third-party OpenRouter vision endpoints reject response_format; retry once without it
            if (e.statusCode == 400 && "response_format" in e.message.lowercase()) {
                val plainPayload = JSONObject().apply {
                    put("model", modelId)
                    put("messages", messages)
                    put("temperature", 0.3)
                    put("max_tokens", 4096)
                }
                return@withContext executeChatRequest(cleanKey, plainPayload)
            }
            throw e
        }
    }

    private fun executeChatRequest(apiKey: String, payload: JSONObject): String {
        val mediaType = "application/json; charset=utf-8".toMediaType()
        val request = Request.Builder()
            .url("$BASE_URL/chat/completions")
            .addHeader("Authorization", "Bearer $apiKey")
            .addHeader("HTTP-Referer", REFERER)
            .addHeader("X-Title", APP_TITLE)
            .post(payload.toString().toRequestBody(mediaType))
            .build()

        try {
            client.newCall(request).execute().use { response ->
                val rawBody = response.body?.string().orEmpty()
                if (!response.isSuccessful) {
                    val serverMsg = extractErrorMessage(rawBody)
                    val isTransient = response.code in setOf(408, 429, 500, 502, 503, 504)
                    val friendly = when (response.code) {
                        401, 403 -> "OpenRouter key unauthorized (${response.code}). Check your Kin Settings."
                        402 -> "OpenRouter account has insufficient credits (402). Top up credits or switch to Gemini."
                        429 -> "OpenRouter rate limit reached (429). Retrying with fallback model..."
                        else -> "OpenRouter error (${response.code}): ${serverMsg.ifBlank { response.message }}"
                    }
                    throw OpenRouterApiException(response.code, friendly, isTransient = isTransient)
                }

                val root = JSONObject(rawBody)
                val choices = root.optJSONArray("choices")
                val firstChoice = choices?.optJSONObject(0)
                val message = firstChoice?.optJSONObject("message")
                val content = message?.optString("content").orEmpty()
                return stripMarkdownJsonFences(content)
            }
        } catch (e: SocketTimeoutException) {
            throw OpenRouterApiException(408, "OpenRouter request timed out on slow network.", isTransient = true)
        } catch (e: IOException) {
            throw OpenRouterApiException(0, "Network interruption contacting OpenRouter.", isTransient = true)
        }
    }

    private fun extractErrorMessage(rawBody: String): String {
        return try {
            val obj = JSONObject(rawBody)
            obj.optJSONObject("error")?.optString("message") ?: obj.optString("message")
        } catch (_: Exception) {
            ""
        }
    }

    private fun stripMarkdownJsonFences(raw: String): String {
        val trimmed = raw.trim()
        if (!trimmed.startsWith("```")) return trimmed
        val firstNewline = trimmed.indexOf('\n')
        val withoutStart = if (firstNewline >= 0) trimmed.substring(firstNewline + 1) else trimmed.removePrefix("```json").removePrefix("```")
        return withoutStart.removeSuffix("```").trim()
    }

    private fun bitmapToJpegDataUri(bitmap: Bitmap): String {
        val out = ByteArrayOutputStream()
        bitmap.compress(Bitmap.CompressFormat.JPEG, 76, out)
        val b64 = Base64.encodeToString(out.toByteArray(), Base64.NO_WRAP)
        return "data:image/jpeg;base64,$b64"
    }

    private fun jsonArrayContains(array: JSONArray?, target: String): Boolean {
        if (array == null) return false
        for (i in 0 until array.length()) {
            if (array.optString(i).equals(target, ignoreCase = true)) return true
        }
        return false
    }
}
