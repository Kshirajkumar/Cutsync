package com.example.model

import androidx.annotation.Keep
import com.google.firebase.Timestamp
import com.google.firebase.firestore.DocumentId
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.IgnoreExtraProperties
import com.google.firebase.firestore.ServerTimestamp

enum class ProjectStatus(val label: String) {
    DRAFT("Draft"),
    READY("Ready"),
    EXPORTED("Exported");

    companion object {
        fun fromRaw(raw: String?): ProjectStatus =
            entries.firstOrNull { it.name == raw } ?: DRAFT
    }
}

enum class ColorMood(val label: String) {
    NEUTRAL("Studio Clean"),
    WARM_POP("Warm Pop"),
    COOL_CINEMA("Cool Cinema"),
    HIGH_CONTRAST("Punch Contrast");

    companion object {
        fun fromRaw(raw: String?): ColorMood =
            entries.firstOrNull { it.name == raw } ?: NEUTRAL
    }
}

enum class CaptionPlacement(val label: String) {
    TOP("Top"),
    CENTER("Center"),
    BOTTOM("Bottom");

    companion object {
        fun fromRaw(raw: String?): CaptionPlacement =
            entries.firstOrNull { it.name == raw } ?: CENTER
    }
}

enum class ZoomEffect(val label: String) {
    NONE("Static"),
    ZOOM_IN("Zoom In"),
    PUNCH_PULSE("Punch Pulse"),
    SLOW_PAN("Slow Drift");

    companion object {
        fun fromRaw(raw: String?): ZoomEffect =
            entries.firstOrNull { it.name == raw } ?: NONE
    }
}

@Keep
@IgnoreExtraProperties
data class TimelineSlot(
    val slotIndex: Int = 0,
    val blueprintShotLabel: String = "",
    val sourceUriString: String = "",
    val sourceLabel: String = "",
    val clipDurationMs: Long = 5000L,
    val trimStartMs: Long = 0L,
    val trimEndMs: Long = 1500L,
    val speedMultiplier: Double = 1.0,
    val zoomEffect: String = ZoomEffect.NONE.name,
    val transitionLabel: String = "Hard Cut",
    val overlayCaption: String = "",
) {
    val zoomEnum: ZoomEffect
        get() = ZoomEffect.fromRaw(zoomEffect)

    val effectiveDurationMs: Long
        get() {
            val rawSpan = (trimEndMs - trimStartMs).coerceAtLeast(300L)
            return (rawSpan / speedMultiplier.coerceIn(0.5, 2.0)).toLong().coerceAtLeast(300L)
        }

    fun toMap(): Map<String, Any> = mapOf(
        "slotIndex" to slotIndex,
        "blueprintShotLabel" to blueprintShotLabel.take(80).ifBlank { "Shot ${slotIndex + 1}" },
        "sourceUriString" to sourceUriString.take(500),
        "sourceLabel" to sourceLabel.take(80).ifBlank { "Clip ${slotIndex + 1}" },
        "clipDurationMs" to clipDurationMs.coerceAtLeast(300L),
        "trimStartMs" to trimStartMs.coerceAtLeast(0L),
        "trimEndMs" to trimEndMs.coerceAtLeast(trimStartMs + 300L),
        "speedMultiplier" to speedMultiplier.coerceIn(0.5, 2.0),
        "zoomEffect" to ZoomEffect.fromRaw(zoomEffect).name,
        "transitionLabel" to transitionLabel.take(60).ifBlank { "Hard Cut" },
        "overlayCaption" to overlayCaption.take(140),
    )
}

@Keep
@IgnoreExtraProperties
data class RemixProject(
    @DocumentId val id: String = "",
    val userId: String = "",
    val blueprintId: String = "",
    val blueprintTitle: String = "",
    val title: String = "",
    val userTopic: String = "",
    val status: String = ProjectStatus.READY.name,
    val colorMood: String = ColorMood.NEUTRAL.name,
    val captionPlacement: String = CaptionPlacement.CENTER.name,
    val slots: List<TimelineSlot> = emptyList(),
    val lastExportedUri: String? = null,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null,
) {
    val statusEnum: ProjectStatus
        get() = ProjectStatus.fromRaw(status)

    val colorMoodEnum: ColorMood
        get() = ColorMood.fromRaw(colorMood)

    val captionPlacementEnum: CaptionPlacement
        get() = CaptionPlacement.fromRaw(captionPlacement)

    val totalDurationMs: Long
        get() = slots.sumOf { it.effectiveDurationMs }

    fun toCreateMap(ownerUid: String): Map<String, Any> {
        val safeSlots = (if (slots.isEmpty()) listOf(TimelineSlot()) else slots)
            .take(30)
            .mapIndexed { idx, slot -> slot.copy(slotIndex = idx).toMap() }
        val cleanExportUri = lastExportedUri?.trim()?.take(500)?.takeIf { it.isNotEmpty() }
        return buildMap {
            put("userId", ownerUid)
            put("blueprintId", blueprintId.trim().take(128).ifBlank { "local_blueprint" })
            put("blueprintTitle", blueprintTitle.trim().take(120).ifBlank { "Style Blueprint" })
            put("title", title.trim().take(120).ifBlank { "Untitled Remix" })
            put("userTopic", userTopic.trim().take(300))
            put("status", ProjectStatus.fromRaw(status).name)
            put("colorMood", ColorMood.fromRaw(colorMood).name)
            put("captionPlacement", CaptionPlacement.fromRaw(captionPlacement).name)
            put("slots", safeSlots)
            if (cleanExportUri != null) {
                put("lastExportedUri", cleanExportUri)
            }
            put("createdAt", FieldValue.serverTimestamp())
            put("updatedAt", FieldValue.serverTimestamp())
        }
    }
}
