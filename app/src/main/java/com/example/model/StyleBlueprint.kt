package com.example.model

import androidx.annotation.Keep
import com.google.firebase.Timestamp
import com.google.firebase.firestore.DocumentId
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.IgnoreExtraProperties
import com.google.firebase.firestore.ServerTimestamp

enum class SourcePlatform(val label: String) {
    YOUTUBE_SHORTS("YouTube Shorts"),
    INSTAGRAM_REEL("Instagram Reel"),
    UPLOADED_CLIP("Uploaded Clip");

    companion object {
        fun fromRaw(raw: String?): SourcePlatform =
            entries.firstOrNull { it.name == raw } ?: UPLOADED_CLIP
    }
}

@Keep
@IgnoreExtraProperties
data class BlueprintShot(
    val index: Int = 0,
    val durationMs: Long = 1500L,
    val shotType: String = "",
    val cameraMotion: String = "",
    val transitionType: String = "",
    val speedMultiplier: Double = 1.0,
    val captionHint: String = "",
    val visualDescription: String = "",
) {
    fun toMap(): Map<String, Any> = mapOf(
        "index" to index,
        "durationMs" to durationMs.coerceIn(300L, 60_000L),
        "shotType" to shotType.take(80).ifBlank { "Cut ${index + 1}" },
        "cameraMotion" to cameraMotion.take(80).ifBlank { "Static" },
        "transitionType" to transitionType.take(60).ifBlank { "Hard Cut" },
        "speedMultiplier" to speedMultiplier.coerceIn(0.25, 4.0),
        "captionHint" to captionHint.take(160),
        "visualDescription" to visualDescription.take(240),
    )
}

@Keep
@IgnoreExtraProperties
data class StyleBlueprint(
    @DocumentId val id: String = "",
    val userId: String = "",
    val title: String = "",
    val sourcePlatform: String = SourcePlatform.UPLOADED_CLIP.name,
    val sourceUrl: String? = null,
    val totalDurationMs: Long = 15_000L,
    val aspectRatio: String = "9:16",
    val pacingStyle: String = "",
    val estimatedBpm: Long = 120L,
    val hookStrategy: String = "",
    val colorGradingProfile: String = "",
    val audioCueSummary: String = "",
    val captionStyle: String = "",
    val overallSummary: String = "",
    val shots: List<BlueprintShot> = emptyList(),
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null,
) {
    val platformEnum: SourcePlatform
        get() = SourcePlatform.fromRaw(sourcePlatform)

    fun toCreateMap(ownerUid: String): Map<String, Any> {
        val safeShots = (if (shots.isEmpty()) listOf(BlueprintShot()) else shots)
            .take(30)
            .mapIndexed { idx, shot -> shot.copy(index = idx).toMap() }
        val cleanUrl = sourceUrl?.trim()?.take(500)?.takeIf { it.isNotEmpty() }
        return buildMap {
            put("userId", ownerUid)
            put("title", title.trim().take(120).ifBlank { "Untitled Style DNA" })
            put("sourcePlatform", SourcePlatform.fromRaw(sourcePlatform).name)
            if (cleanUrl != null) {
                put("sourceUrl", cleanUrl)
            }
            put("totalDurationMs", totalDurationMs.coerceIn(500L, 300_000L))
            put("aspectRatio", aspectRatio.trim().take(20).ifBlank { "9:16" })
            put("pacingStyle", pacingStyle.trim().take(80).ifBlank { "Dynamic Punch-Cut" })
            put("estimatedBpm", estimatedBpm.coerceIn(40L, 240L))
            put("hookStrategy", hookStrategy.trim().take(400).ifBlank { "Immediate visual hook in first 1.5s" })
            put("colorGradingProfile", colorGradingProfile.trim().take(240).ifBlank { "Crisp high-contrast studio grade" })
            put("audioCueSummary", audioCueSummary.trim().take(300).ifBlank { "Beat-aligned transitions" })
            put("captionStyle", captionStyle.trim().take(240).ifBlank { "Bold centered kinetic captions" })
            put("overallSummary", overallSummary.trim().take(800).ifBlank { "Short-form editing blueprint" })
            put("shots", safeShots)
            put("createdAt", FieldValue.serverTimestamp())
            put("updatedAt", FieldValue.serverTimestamp())
        }
    }
}
